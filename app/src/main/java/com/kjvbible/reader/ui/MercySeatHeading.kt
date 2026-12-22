package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.data.Verse

// Canonical verse IDs are shared by the Bible translations, including downloaded ones.
internal fun Verse.hasMercySeatHeading(): Boolean = when (bookId) {
    2 -> chapter == 20 && verse == 1 // Exodus: the Ten Commandments
    5 -> chapter == 5 && verse == 6 // Deuteronomy: Moses repeats the commandments
    66 -> chapter == 11 && verse == 19 // Revelation: the ark appears in the temple
    else -> false
}

@Composable
internal fun MercySeatHeading() {
    val night = MaterialTheme.colorScheme.background.luminance() < .5f
    val gold = remember(night) { MercySeatGold(night) }
    Canvas(
        Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 2.dp)
            .height(57.dp).testTag("mercySeat"),
    ) {
        val unit = minOf(size.height / 120f, size.width / 248f)
        translate(size.width / 2f - 120f * unit, 0f) {
            scale(unit, unit, Offset.Zero) {
                cherub(gold)
                scale(-1f, 1f, Offset(120f, 0f)) { cherub(gold) }
                relief(MercySeatPaths.lid, gold.seat, gold.dark)
                stroke(MercySeatPaths.lip, gold.light, 1.6f)
                stroke(MercySeatPaths.base, gold.mid)
                finial(gold)
                scale(-1f, 1f, Offset(120f, 0f)) { finial(gold) }
            }
        }
    }
}

private class MercySeatGold(night: Boolean) {
    val dark = if (night) Color(0xFF784017) else Color(0xFF754514)
    val mid = if (night) Color(0xFFD5A75B) else Color(0xFFB5833E)
    val light = if (night) Color(0xFFFFE5A0) else Color(0xFFFFD37A)
    val edge = if (night) Color(0xFFF4C878) else Color(0xFF916022)
    val metal = Brush.linearGradient(
        0f to dark, .16f to mid, .33f to light, .51f to mid, .73f to Color(0xFF935420),
        .91f to mid, 1f to light, start = Offset(40f, 56f), end = Offset(77f, 101f),
    )
    val wing = Brush.linearGradient(
        0f to Color(0xFF90531B), .19f to mid, .37f to light, .51f to mid,
        .65f to Color(0xFFB07933), .82f to light, 1f to mid,
        start = Offset(25f, 50f), end = Offset(103f, 12f),
    )
    val mantle = Brush.linearGradient(
        0f to dark, .16f to mid, .34f to light, .55f to mid,
        .71f to Color(0xFF9E621E), .9f to mid, 1f to light,
        start = Offset(64f, 19f), end = Offset(99f, 68f),
    )
    val seat = Brush.verticalGradient(listOf(light, mid, dark, mid), 109f, 119f)
    val rule = Brush.horizontalGradient(listOf(Color.Transparent, edge), -124f, 14f)
}

private fun DrawScope.stroke(path: Path, ink: Color, width: Float = 1.25f) {
    drawPath(path, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.relief(path: Path, gold: Brush, ink: Color, width: Float = 1.25f) {
    drawPath(path, gold)
    stroke(path, ink, width)
}

private fun DrawScope.finial(gold: MercySeatGold) {
    drawLine(gold.rule, Offset(-124f, 113f), Offset(11f, 113f), 1.35f)
    drawPath(MercySeatPaths.diamond, gold.edge)
}

private fun DrawScope.cherub(gold: MercySeatGold) = with(MercySeatPaths) {
    relief(robe, gold.metal, gold.dark)
    stroke(folds, gold.dark, 1.3f)
    stroke(kneeLight, gold.light, 1.7f)
    stroke(hem, gold.mid, 2f)

    // The overlapping wings arch over the seat and conceal the bowed face.
    relief(arch, gold.mantle, gold.edge, 1.3f)
    stroke(primaries, gold.dark, 1.35f)
    stroke(primaryLight, gold.light)
    relief(coverts, gold.wing, gold.dark, 1.05f)
    stroke(secondary, gold.dark)
    stroke(secondaryLight, gold.light, 1.2f)
    relief(nearWing, gold.wing, gold.edge, 1.35f)
    stroke(leadingEdge, gold.dark, 1.5f)
    stroke(barbs, gold.dark)
    stroke(barbLight, gold.light, 1.1f)
    stroke(featherEdge, gold.light, 1.6f)
}

// Parse the paths once even when scrolling repeatedly through an illustrated passage.
private object MercySeatPaths {
    private fun path(data: String) = PathParser().parsePathString(data).toPath()

    val robe = path(
        "M48 62 Q51 73 45 83 Q41 90 48 97 L36 105 Q32 110 42 110 H88 Q95 109 90 101 Q86 96 67 87 " +
            "L72 63Z",
    )
    val folds = path(
        "M47 97 Q60 97 69 103 Q73 107 68 109 M49 101 L42 106 M49 80 Q54 84 67 83 M47 84 Q54 88 66 86",
    )
    val kneeLight = path("M40 107 L54 104 M48 93 Q56 96 68 100 M48 82 Q54 86 66 85 M67 90 Q88 100 87 106")
    val hem = path("M50 90 Q60 91 76 102 M56 77 L58 82 M56 96 Q75 102 74 108")
    val arch = path(
        "M44 74 C36 55 46 34 65 24 Q85 14 118.5 3 Q119 8 115 11 Q120 13 116 18 Q120 20 116 25 " +
            "Q118 28 111 32 Q111 37 106 40 Q107 46 103 48 Q104 53 100 56 Q100 61 95 63 Q94 68 88 69 " +
            "Q85 74 70 75 L53 79Z",
    )
    val primaries = path(
        "M115 11 Q100 14 84 28 M116 18 Q102 19 91 32 M116 25 Q102 24 91 39 M111 32 Q99 31 89 45 M106 40 " +
            "Q96 38 85 51 M103 48 Q94 46 83 57 M100 56 Q90 54 80 63 M95 63 Q88 61 75 69 M88 69 Q80 67 70 73",
    )
    val primaryLight = path(
        "M115 7 Q114 10 104 12 M116 13 Q116 16 106 18 M116 20 Q116 23 105 24 M112 27 Q111 31 101 31 " +
            "M108 34 Q106 38 97 38 M104 42 Q103 46 92 47 M101 50 Q100 54 88 55 M97 57 Q95 62 85 62 M91 64 " +
            "Q89 68 80 68",
    )
    val coverts = path(
        "M53 78 Q67 35 109 9 Q106 19 99 23 Q104 23 92 35 Q98 34 86 46 Q91 46 80 56 Q85 56 73 67 " +
            "Q76 68 58 78Z",
    )
    val secondary = path(
        "M100 19 Q95 20 83 30 M94 30 Q86 33 74 43 M87 42 Q76 44 68 53 M81 52 Q70 54 64 63 M75 62 " +
            "Q68 63 60 72",
    )
    val secondaryLight = path("M104 16 L94 21 M97 27 L88 31 M89 39 L81 42 M83 49 L75 52 M76 59 L69 62")
    val nearWing = path("M48 81 Q34 73 42 48 Q48 29 68 21 Q91 11 118 3 Q96 16 85 26 C67 40 77 68 48 81Z")
    val leadingEdge = path("M45 75 C38 36 71 29 102 11 M48 77 C44 43 73 32 89 22")
    val barbs = path(
        "M53 75 Q50 74 47 64 M58 72 Q51 69 49 56 M63 66 Q55 64 53 50 M67 59 Q59 57 57 44 M70 51 " +
            "Q63 50 62 39 M72 44 Q66 43 67 34 M75 36 Q72 35 74 29 M80 30 Q78 28 81 24",
    )
    val barbLight = path(
        "M54 72 Q50 69 49 65 M59 69 Q54 66 52 58 M64 63 Q59 61 56 51 M68 56 Q62 53 60 45 M71 48 " +
            "Q66 46 65 39 M74 40 Q71 37 70 34",
    )
    val featherEdge = path("M41 68 Q38 40 63 26 Q78 18 117 4 M48 80 C78 64 65 34 94 19")
    val lid = path("M19 109 H221 L224 112 L221 115 V118 H19 V115 L16 112Z")
    val lip = path("M18 111 H222")
    val base = path("M20 117 H220")
    val diamond = path("M-4 113 L3 109.5 L10 113 L3 116.5Z")
}
