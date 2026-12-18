#!/usr/bin/env python3
"""Transcribe CACHE/mp3/{source}/01_001.mp3 to CACHE/result/{source}/01_001.json.

Python 3.11+, numpy, miniaudio, kaldi-native-fbank, onnx and onnxruntime-directml
(or onnxruntime for CPU). Supply model.int8.onnx and tokens.txt from
https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17
in CACHE or --model-dir. Audio, weights and transcripts stay on the local machine.
"""
import argparse
import hashlib
import json
from collections import deque
from concurrent.futures import ProcessPoolExecutor
from itertools import islice
from pathlib import Path
from tempfile import TemporaryDirectory

import kaldi_native_fbank as knf
import miniaudio
import numpy as np

MODEL_SHA = "c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51"
TOKENS_SHA = "f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc"
LANGUAGE = {"rock": 3, "shepherd": 3, "music": 3, "kjv_music": 4}
BATCH, FRAMES, MARGIN = 8, 500, 25  # 30 seconds with 1.5 s of context on each side


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def prepare(model, dest):
    """Expand this export's dynamic INT8 weights for DirectML. Return only token IDs."""
    import onnx
    from onnx import helper, numpy_helper

    net = onnx.load(model)
    graph = net.graph
    weights = {w.name: w for w in graph.initializer}
    nodes = []
    for node in graph.node:
        if node.op_type == "MatMulInteger":
            x, w = [name.removesuffix("_quantized") for name in node.input[:2]]
            matrix = numpy_helper.to_array(weights.pop(w + "_quantized")).astype(np.float32)
            matrix -= numpy_helper.to_array(weights.pop(w + "_zero_point"))
            matrix *= numpy_helper.to_array(weights.pop(w + "_scale"))
            weights[w] = numpy_helper.from_array(matrix, w)
            out = node.output[0].removesuffix("_output_quantized")
            nodes.append(helper.make_node("MatMul", [x, w], [out], name=node.name))
        elif node.op_type != "DynamicQuantizeLinear" and not node.name.endswith(
            ("_quant_scales_mul", "_quant_output_scale_mul", "_output_quantized_cast")
        ):
            nodes.append(node)
    for field in ("initializer", "node", "value_info", "output"):
        graph.ClearField(field)
    graph.initializer.extend(weights.values())
    graph.node.extend(nodes)
    del weights, nodes
    graph.node.append(helper.make_node("ArgMax", ["logits"], ["ids"], axis=2, keepdims=0))
    graph.output.append(helper.make_tensor_value_info("ids", onnx.TensorProto.INT64, ["N", "L"]))
    onnx.save(net, dest)
    onnx.checker.check_model(str(dest))


def features(path):
    raw = path.read_bytes()
    pcm = miniaudio.decode(raw, output_format=miniaudio.SampleFormat.SIGNED16,
                           nchannels=1, sample_rate=16000)
    samples = np.frombuffer(pcm.samples, np.int16).astype(np.float32)
    opts = knf.FbankOptions()
    opts.frame_opts.dither = 0
    opts.frame_opts.window_type = "hamming"
    opts.mel_opts.num_bins = 80
    opts.mel_opts.high_freq = 0
    bank = knf.OnlineFbank(opts)
    bank.accept_waveform(16000, samples)
    bank.input_finished()
    frames = np.array([bank.get_frame(i) for i in range(bank.num_frames_ready)])
    # SenseVoice stacks seven 10 ms frames, advancing six frames per token.
    padded = np.pad(frames, ((3, 3), (0, 0)), mode="edge")
    stacked = np.lib.stride_tricks.sliding_window_view(padded, (7, 80))[::6]
    data = {"duration": round(len(samples) / 16), "hash": hashlib.sha256(raw).hexdigest(), "tokens": []}
    return stacked.reshape(-1, 560), data


def windows(jobs, workers, mean, scale):
    # Bound pending chapter arrays even for a complete Bible.
    jobs = iter(jobs)
    with ProcessPoolExecutor(workers) as pool:
        pending = deque((p, dst, pool.submit(features, p)) for p, dst in islice(jobs, 2 * workers))
        while pending:
            path, dst, future = pending.popleft()
            for p, target in islice(jobs, 1):
                pending.append((p, target, pool.submit(features, p)))
            stacked, data = future.result()
            frames = (stacked + mean) * scale
            offsets = range(0, max(1, len(frames) - MARGIN), FRAMES - 2 * MARGIN)
            for prior in offsets:
                # Back up the final window to keep real audio as context for the last words.
                offset = min(prior, max(0, len(frames) - FRAMES))
                left = MARGIN + prior - offset if prior else 0
                segment = frames[offset:offset + FRAMES]
                yield segment, LANGUAGE[path.parent.name], offset, left, prior == offsets[-1], dst, data


def transcribe(args, jobs, model, vocab):
    import onnxruntime as ort

    use_gpu = not args.cpu and "DmlExecutionProvider" in ort.get_available_providers()
    provider = "DmlExecutionProvider" if use_gpu else "CPUExecutionProvider"
    opts = ort.SessionOptions()
    opts.enable_mem_pattern = False
    opts.intra_op_num_threads = 1 if use_gpu else 4
    opts.add_free_dimension_override_by_name("N", BATCH)
    opts.add_free_dimension_override_by_name("T", FRAMES)
    with TemporaryDirectory(dir=args.cache) as tmp:
        prepared = Path(tmp) / "sensevoice.onnx"
        prepare(model, prepared)
        session = ort.InferenceSession(str(prepared), opts, providers=[provider])
    print(session.get_providers()[0], flush=True)
    meta = session.get_modelmeta().custom_metadata_map
    mean, scale = (np.fromstring(meta[k], np.float32, sep=",") for k in ("neg_mean", "inv_stddev"))
    stream = windows(jobs, args.workers, mean, scale)
    while rows := list(islice(stream, BATCH)):
        x = np.zeros((BATCH, FRAMES, 560), np.float32)
        languages = np.full(BATCH, 3, np.int32)
        for index, (segment, language, *_) in enumerate(rows):
            x[index, :len(segment)] = segment
            languages[index] = language
        ids = session.run(None, {"x": x, "x_length": np.full(BATCH, FRAMES, np.int32),
                                 "language": languages, "text_norm": np.full(BATCH, 15, np.int32)})[0]
        for row, (segment, _, offset, left, last, dst, data) in zip(ids, rows):
            # Skip four metadata tokens, discard overlapping margins and collapse CTC repeats.
            right = len(segment) if last else FRAMES - MARGIN
            tokens = row[4 + left:4 + right]
            data["tokens"].extend([(offset + left + i) * 60, vocab[token]]
                                  for i, token in enumerate(tokens)
                                  if token > 2 and (not i or tokens[i - 1] != token))
            if last:
                dst.parent.mkdir(parents=True, exist_ok=True)
                tmp = dst.with_suffix(".part")
                tmp.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf8")
                tmp.replace(dst)
                print(dst, len(data["tokens"]), flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cache", type=Path)
    parser.add_argument("--model-dir", type=Path)
    parser.add_argument("--workers", type=int, default=4)
    parser.add_argument("--cpu", action="store_true")
    args = parser.parse_args()
    if args.workers < 1:
        parser.error("--workers must be positive")
    args.cache = args.cache.resolve()
    folder = args.model_dir or args.cache
    model, tokens = folder / "model.int8.onnx", folder / "tokens.txt"
    if digest(model) != MODEL_SHA or digest(tokens) != TOKENS_SHA:
        parser.error("Unexpected SenseVoice model or vocabulary SHA-256")
    vocab = [line.rsplit(" ", 1)[0] for line in tokens.read_text(encoding="utf8").splitlines()]
    jobs = []
    for source in LANGUAGE:
        for path in sorted((args.cache / "mp3" / source).glob("??_???.mp3")):
            dst = args.cache / "result" / source / (path.stem + ".json")
            if not dst.exists() or json.loads(dst.read_bytes()).get("hash") != digest(path):
                jobs.append((path, dst))
    print(f"{len(jobs)} chapters to transcribe", flush=True)
    if jobs:
        transcribe(args, jobs, model, vocab)


if __name__ == "__main__":
    main()
