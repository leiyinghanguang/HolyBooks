#!/usr/bin/env python3
"""
Generate placeholder Play Store art without any third-party libraries:
    docs/play-assets/icon-512.png            512x512, 32-bit PNG
    docs/play-assets/feature-graphic-1024x500.png

The design mirrors res/drawable/ic_launcher_foreground.xml (open book + cross).
Replace with real artwork before publishing if you like.
"""
import os
import struct
import zlib

BROWN = (78, 52, 46)
BROWN_DARK = (60, 39, 34)
CREAM = (245, 231, 200)
CREAM_DARK = (233, 211, 168)
GOLD = (201, 168, 118)
INK = (107, 74, 47)
PAPER = (251, 246, 236)


class Canvas:
    def __init__(self, width, height, background):
        self.width = width
        self.height = height
        self.buf = bytearray(background * (width * height))

    def polygon(self, points, color):
        n = len(points)
        ys = [p[1] for p in points]
        y0, y1 = max(0, int(min(ys))), min(self.height - 1, int(max(ys)) + 1)
        for y in range(y0, y1 + 1):
            xs = []
            for i in range(n):
                x1, y1p = points[i]
                x2, y2p = points[(i + 1) % n]
                if y1p == y2p or not (min(y1p, y2p) <= y < max(y1p, y2p)):
                    continue
                t = (y - y1p) / (y2p - y1p)
                xs.append(x1 + t * (x2 - x1))
            xs.sort()
            for i in range(0, len(xs) - 1, 2):
                self._span(y, xs[i], xs[i + 1], color)

    def _span(self, y, xa, xb, color):
        x0 = max(0, int(round(xa)))
        x1 = min(self.width - 1, int(round(xb)))
        if x1 < x0:
            return
        row = y * self.width
        for x in range(x0, x1 + 1):
            self.buf[(row + x) * 3:(row + x) * 3 + 3] = color

    def downscale(self, factor):
        w, h = self.width // factor, self.height // factor
        out = bytearray(w * h * 3)
        area = factor * factor
        for y in range(h):
            for x in range(w):
                r = g = b = 0
                for dy in range(factor):
                    base = ((y * factor + dy) * self.width + x * factor) * 3
                    for dx in range(factor):
                        i = base + dx * 3
                        r += self.buf[i]
                        g += self.buf[i + 1]
                        b += self.buf[i + 2]
                o = (y * w + x) * 3
                out[o] = r // area
                out[o + 1] = g // area
                out[o + 2] = b // area
        self.width, self.height, self.buf = w, h, out

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        raw = bytearray()
        stride = self.width * 3
        for y in range(self.height):
            raw.append(0)
            raw += self.buf[y * stride:(y + 1) * stride]

        def chunk(tag, data):
            return (
                struct.pack(">I", len(data))
                + tag
                + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
            )

        png = b"\x89PNG\r\n\x1a\n"
        png += chunk(b"IHDR", struct.pack(">IIBBBBB", self.width, self.height, 8, 2, 0, 0, 0))
        png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        png += chunk(b"IEND", b"")
        with open(path, "wb") as fh:
            fh.write(png)


def draw_book(canvas, cx, cy, size, palette):
    """Open book + cross, centred on (cx, cy), total width roughly `size`."""
    left, right = cx - size / 2, cx + size / 2
    top, bottom = cy - size * 0.42, cy + size * 0.42
    mid = size * 0.02

    canvas.polygon(
        [(left, top), (cx - mid, top + size * 0.05), (cx - mid, bottom), (left, bottom - size * 0.05)],
        palette["page_left"],
    )
    canvas.polygon(
        [(right, top), (cx + mid, top + size * 0.05), (cx + mid, bottom), (right, bottom - size * 0.05)],
        palette["page_right"],
    )
    canvas.polygon(
        [(cx - mid, top + size * 0.05), (cx + mid, top + size * 0.05), (cx + mid, bottom), (cx - mid, bottom)],
        palette["spine"],
    )
    # ribbon bookmark on the right page
    canvas.polygon(
        [(cx + size * 0.10, top + size * 0.05), (cx + size * 0.17, top + size * 0.05),
         (cx + size * 0.17, top + size * 0.24), (cx + size * 0.135, top + size * 0.19),
         (cx + size * 0.10, top + size * 0.24)],
        palette["ink"],
    )


def main():
    root = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "docs", "play-assets")

    icon_palette = {"page_left": CREAM, "page_right": CREAM_DARK, "spine": GOLD, "ink": BROWN_DARK}
    c = Canvas(1024, 1024, BROWN)
    draw_book(c, 512, 512, 420, icon_palette)
    c.downscale(2)
    c.save(os.path.join(root, "icon-512.png"))

    feature_palette = {"page_left": BROWN, "page_right": BROWN_DARK, "spine": GOLD, "ink": CREAM}
    f = Canvas(2048, 1000, PAPER)
    draw_book(f, 470, 500, 380, feature_palette)
    for i, width in enumerate((560, 470, 520, 360)):
        y = 300 + i * 90
        f.polygon([(1100, y), (1100 + width, y), (1100 + width, y + 26), (1100, y + 26)], GOLD if i == 1 else BROWN)
    f.downscale(2)
    f.save(os.path.join(root, "feature-graphic-1024x500.png"))

    print("wrote", root)


if __name__ == "__main__":
    main()
