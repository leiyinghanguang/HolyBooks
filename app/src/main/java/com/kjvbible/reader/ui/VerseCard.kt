package com.kjvbible.reader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as Ink
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Verse
import java.io.File
import kotlinx.coroutines.*

internal val markerPalette =
    listOf(0xffe5b03c, 0xff4cb780, 0xff609ee1, 0xffda6288, 0xffa779d2).map { Ink(it) }

internal fun markerColor(id: Int) = markerPalette.getOrNull(id - 1)?.copy(alpha = .33f) ?: Ink.Transparent

@Composable
internal fun MarkDialog(vm: BibleViewModel, ui: ReaderUi, first: Verse, close: () -> Unit) {
    val context = LocalContext.current
    val available = remember(ui.primary, first) { ui.primary.filter { it.verse >= first.verse } }
    if (available.isEmpty()) return
    var end by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    val chosen = available.take(end + 1)
    val ref =
        vm.reference(first.bookId, first.chapter, first.verse) +
            if (end == 0) "" else "–" + chosen.last().verse
    val passage =
        chosen
            .filter { it.text.isNotBlank() }
            .joinToString("\n") { if (end == 0) it.text else it.verse.toString() + "  " + it.text }
    val caption = ref + "  ·  " + ui.edition.shortName
    val text = passage + "\n\n— " + caption
    if (sharing) {
        CardPreview(ui, passage, caption) { sharing = false }
        return
    }
    ToolDialog(stringResource(R.string.mark_range), close) {
        Caption(ref)
        Box {
            OutlinedButton({ menu = true }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.hb_range_end, chosen.last().verse))
                Icon(Icons.Default.ArrowDropDown, null)
            }
            DropdownMenu(menu, { menu = false }, modifier = Modifier.heightIn(max = 330.dp)) {
                available.forEachIndexed { i, v ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.hb_range_end, v.verse)) },
                        onClick = {
                            end = i
                            menu = false
                        },
                    )
                }
            }
        }
        Text(
            passage,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 5,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            markerPalette.forEachIndexed { n, color ->
                IconButton({
                    vm.tools.highlight(ui.edition, chosen, n + 1)
                    close()
                }) {
                    Box(
                        Modifier.background(color, CircleShape).size(31.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Check,
                            stringResource(R.string.color_label, n + 1),
                            tint =
                                if (chosen.all { vm.tools.color(ui.edition.code, it) == n + 1 })
                                    Ink.Black
                                else Ink.Transparent,
                        )
                    }
                }
            }
        }
        TextButton({
            vm.tools.highlight(ui.edition, chosen, 0)
            close()
        }) {
            Text(stringResource(R.string.clear_color))
        }
        HorizontalDivider()
        if (passage.isNotBlank()) {
            OptionRow(stringResource(R.string.picture), icon = Icons.Default.Image) {
                sharing = true
            }
            OptionRow(stringResource(R.string.copy), icon = Icons.Default.ContentCopy) {
                context
                    .getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText(ref, text))
                Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                close()
            }
            OptionRow(stringResource(R.string.share), icon = Icons.Default.Share) {
                context.startActivity(
                    shareChooser(
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, text)
                    )
                )
            }
        }
    }
}

@Composable
private fun CardPreview(ui: ReaderUi, body: String, caption: String, back: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val story = remember(ui.book.id, ui.chapter) { storiesAt(ui.book.id, ui.chapter).firstOrNull() }
    val themes =
        if (ui.edition.isQuran) listOf(R.string.pattern, R.string.paper)
        else
            listOfNotNull(
                R.string.paper,
                R.string.veil,
                R.string.lamp,
                R.string.painting.takeIf { story != null },
            )
    var choice by remember { mutableIntStateOf(0) }
    val theme = themes[choice]
    val preview by
        key(theme) {
            produceState<Result<Bitmap?>?>(null, body, caption) {
                value =
                    withContext(Dispatchers.Default) {
                        runCatching { verseBitmap(ctx, body, caption, theme, story?.assetPath) }
                    }
            }
        }
    ToolDialog(stringResource(R.string.picture), back) {
        Chips(themes.map { stringResource(it) }, choice) { choice = it }
        val image = preview?.getOrNull()
        when {
            preview == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            image == null -> Hint(stringResource(R.string.shorter))
            else -> {
                Image(
                    image.asImageBitmap(),
                    caption,
                    Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height),
                )
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val uri =
                                    withContext(Dispatchers.IO) {
                                        val dir =
                                            File(ctx.cacheDir, "verse_cards").apply { mkdirs() }
                                        dir.listFiles()
                                            ?.filter {
                                                it.lastModified() <
                                                    System.currentTimeMillis() - 86400000L
                                            }
                                            ?.forEach { it.delete() }
                                        val out = File.createTempFile("HolyBooks-", ".png", dir)
                                        out.outputStream().use {
                                            check(
                                                image.compress(Bitmap.CompressFormat.PNG, 100, it)
                                            )
                                        }
                                        FileProvider.getUriForFile(
                                            ctx,
                                            ctx.packageName + ".cards",
                                            out,
                                        )
                                    }
                                ctx.startActivity(
                                    shareChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            clipData =
                                                ClipData.newUri(ctx.contentResolver, caption, uri)
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                        }
                                    )
                                )
                            } catch (ex: Exception) {
                                Toast.makeText(ctx, R.string.backup_error, Toast.LENGTH_SHORT)
                                    .show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.share))
                }
            }
        }
    }
}

/** Rasterize the same layout used for the preview. Never truncate scripture. */
internal fun verseBitmap(
    ctx: Context,
    body: String,
    caption: String,
    theme: Int,
    story: String?,
): Bitmap? {
    if (body.length > 2200) return null
    val page = theme == R.string.paper
    val painting = theme == R.string.painting && story != null
    val green = theme == R.string.pattern
    val lamp = theme == R.string.lamp
    val top =
        when {
            painting -> 605
            lamp -> 338
            else -> 185
        }
    val bg =
        when {
            page -> 0xfff5e6c8
            green -> 0xff103f40
            theme == R.string.veil -> 0xff4a1722
            else -> 0xff28201b
        }.toInt()
    val accent = if (page) 0xff86582c.toInt() else 0xffefcb86.toInt()
    val ink = if (page) 0xff382515.toInt() else 0xfffff2dc.toInt()
    val type =
        if (body.any { it.code in 0x3400..0x9fff }) ctx.resources.getFont(R.font.holybooks_serif_sc)
        else Typeface.SERIF
    fun layout(s: String, sz: Int, col: Int) =
        StaticLayout.Builder.obtain(
                s,
                0,
                s.length,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = sz.toFloat()
                    color = col
                    typeface = type
                },
                812,
            )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .apply {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED)
                }
            }
            .setLineSpacing(0f, 1.20f)
            .setIncludePad(true)
            .build()
    val signature = layout(caption, 35, accent)
    val options =
        (67 downTo 37 step 2)
            .asSequence()
            .map { layout(body, it, ink) }
            .filter { it.height + signature.height + top + 245 <= 1920 }
    val largest = options.firstOrNull() ?: return null
    val content =
        if (largest.lineCount > 1 && largest.getLineWidth(largest.lineCount - 1) < 185f) {
            options.take(4).firstOrNull { it.getLineWidth(it.lineCount - 1) >= 185f } ?: largest
        } else largest
    val height = maxOf(1350, top + content.height + signature.height + 245)
    val bmp = Bitmap.createBitmap(1080, height, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(bg)
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    if (page) {
        val paper = BitmapFactory.decodeResource(ctx.resources, R.drawable.picker_linen)
        p.shader = BitmapShader(paper, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        p.alpha = 20
        c.drawPaint(p)
        p.shader = null
        p.alpha = 255
    }
    if (theme == R.string.veil) {
        val fabric = BitmapFactory.decodeResource(ctx.resources, R.drawable.bible_curtain)
        for (x in listOf(32, 972)) {
            var y = 32
            val h = (76 * fabric.height / fabric.width).coerceAtLeast(40)
            c.save()
            c.clipRect(x, 32, x + 76, height - 32)
            while (y < height) {
                c.drawBitmap(fabric, null, Rect(x, y, x + 76, y + h), p)
                y += h
            }
            c.restore()
        }
    }
    p.color = accent
    p.style = Paint.Style.STROKE
    for (inset in listOf(28f, 40f)) {
        p.strokeWidth = if (inset == 28f) 3f else 1.3f
        c.drawRect(inset, inset, 1080 - inset, height - inset, p)
    }
    fun star(x: Float, y: Float, r: Float) {
        c.save()
        c.translate(x, y)
        repeat(3) {
            c.drawRect(-r, -r, r, r, p)
            c.rotate(30f)
        }
        c.restore()
    }
    if (green) {
        p.alpha = 170
        for (x in 90..990 step 60) {
            star(x.toFloat(), 86f, 25f)
            star(x.toFloat(), height - 86f, 25f)
        }
        p.alpha = 255
    }
    if (painting) {
        val art = ctx.assets.open(requireNotNull(story)).use { BitmapFactory.decodeStream(it) }
        val w = (495f * art.width / art.height).toInt()
        c.drawBitmap(art, null, Rect(540 - w / 2, 70, 540 + w / 2, 565), p)
        c.drawRect(534f - w / 2, 64f, 546f + w / 2, 571f, p)
    } else if (lamp) {
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(bmp.asImageBitmap()),
            androidx.compose.ui.geometry.Size(1080f, height.toFloat()),
        ) {
            translate(540f, 58f) {
                scale(2.8f, 2.8f, androidx.compose.ui.geometry.Offset.Zero) { drawSevenLamps() }
            }
        }
    } else if (!green) star(540f, 118f, 25f)
    val mid = top + (height - top - content.height - signature.height - 225) / 2
    fun text(block: StaticLayout, y: Int) {
        c.save()
        c.translate(134f, y.toFloat())
        block.draw(c)
        c.restore()
    }
    text(content, mid)
    val rule = mid + content.height + 42f
    p.strokeWidth = 2f
    c.drawLine(382f, rule, 508f, rule, p)
    star(540f, rule, 11f)
    c.drawLine(572f, rule, 698f, rule, p)
    text(signature, rule.toInt() + 31)
    p.style = Paint.Style.FILL
    p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    p.textAlign = Paint.Align.CENTER
    p.textSize = 29f
    c.drawText("Holy Books", 540f, height - (if (green) 145f else 83f), p)
    return bmp
}
