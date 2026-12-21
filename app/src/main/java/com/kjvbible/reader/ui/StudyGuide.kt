package com.kjvbible.reader.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kjvbible.reader.R

internal data class GuideEntry(val text: String, val ref: Passage)

internal fun guideEntries(locale: String, series: String): List<GuideEntry> {
    val records =
        when (series) {
            "route" ->
                """
2 12 37|Leaving Rameses|离开兰塞|離開蘭塞|الرحيل من رعمسيس
2 13 20|Succoth to Etham|从疏割到以倘|從疏割到以倘|من سكوت إلى إيثام
2 14 21|Crossing the sea|过海|過海|عبور البحر
2 15 23|Marah|玛拉|瑪拉|مارة
2 15 27|Elim|以琳|以琳|إيليم
2 16 1|Wilderness of Sin|汛的旷野|汛的曠野|برية سين
2 17 1|Rephidim|利非订|利非訂|رفيديم
2 19 2|Encampment at Sinai|在西奈山下安营|在西奈山下安營|التخييم عند سيناء
"""
            "tent" ->
                """
2 40 3|Ark of the Covenant|约柜|約櫃|تابوت العهد
2 26 33|Veil between the holy places|隔开至圣所的幔子|隔開至聖所的幔子|الحجاب
2 40 5|Altar of incense|金香坛|金香壇|مذبح البخور
2 26 35|Table to the north|北面的陈设饼桌|北面的陳設餅桌|المائدة شمالًا
2 25 37|Seven lamps to the south|南面的七盏灯|南面的七盞燈|المصابيح السبعة جنوبًا
2 40 7|Basin|洗濯盆|洗濯盆|المرحضة
2 40 6|Altar of burnt offering|燔祭坛|燔祭壇|مذبح المحرقة
"""
            "family" ->
                """
1 4 1|Adam and Eve · Cain and Abel|亚当与夏娃 · 该隐和亚伯|亞當與夏娃 · 該隱和亞伯|آدم وحواء · قايين وهابيل
1 6 10|Noah · Shem, Ham and Japheth|挪亚的三个儿子|挪亞的三個兒子|نوح وبنوه الثلاثة
1 11 27|Terah · Abram, Nahor and Haran|他拉 · 亚伯兰、拿鹤、哈兰|他拉 · 亞伯蘭、拿鶴、哈蘭|تارح · أبرام وناحور وهاران
1 21 3|Abraham and Sarah · Isaac|亚伯拉罕与撒拉 · 以撒|亞伯拉罕與撒拉 · 以撒|إبراهيم وسارة · إسحاق
1 25 24|Isaac and Rebekah · Esau and Jacob|以撒与利百加 · 以扫和雅各|以撒與利百加 · 以掃和雅各|إسحاق ورفقة · عيسو ويعقوب
1 35 23|The sons of Jacob|雅各的儿子们|雅各的兒子們|أبناء يعقوب
4 26 59|Jochebed and Amram · Aaron, Moses and Miriam|约基别与暗兰 · 亚伦、摩西、米利暗|約基別與暗蘭 · 亞倫、摩西、米利暗|يوكابد وعمرام · هارون وموسى ومريم
2 6 23|Aaron and Elisheba · four sons|亚伦与以利沙巴的四个儿子|亞倫與以利沙巴的四個兒子|هارون وأليشابع وبنوهما
8 4 17|Obed · Jesse · David|俄备得 · 耶西 · 大卫|俄備得 · 耶西 · 大衛|عوبيد · يسى · داود
40 1 1|The genealogy of Jesus|耶稣基督的家谱|耶穌基督的家譜|نسب يسوع المسيح
"""
            "quran" ->
                """
1001 1 1|Opening|开端|開端|الفاتحة
1002 1 30|Adam|亚当|亞當|آدم
1002 1 127|Abraham and Ishmael|亚伯拉罕与以实玛利|亞伯拉罕與以實瑪利|إبراهيم وإسماعيل
1002 1 255|Verse of the Throne|宝座经文|寶座經文|آية الكرسي
1003 1 35|The family of Imran|仪姆兰一家|儀姆蘭一家|آل عمران
1012 1 4|Joseph and his father|约瑟与父亲|約瑟與父親|يوسف وأبوه
1019 1 16|Mary|马利亚|馬利亞|مريم
1020 1 9|Moses|摩西|摩西|موسى
1071 1 1|Noah|挪亚|挪亞|نوح
1112 1 1|Oneness|独一|獨一|الإخلاص
"""
            else ->
                """
1 1 1|Creation|创造|創造|الخلق
1 6 9|Noah and the ark|挪亚与方舟|挪亞與方舟|نوح والفلك
1 12 1|The call of Abram|亚伯兰蒙召|亞伯蘭蒙召|دعوة أبرام
1 37 3|Joseph and his brothers|约瑟与兄弟|約瑟與兄弟|يوسف وإخوته
2 3 2|The burning bush|燃烧的荆棘|燃燒的荊棘|العليقة المشتعلة
2 12 37|Leaving Egypt|出埃及|出埃及|الخروج من مصر
2 19 2|Mount Sinai|西奈山|西奈山|جبل سيناء
2 20 1|The Ten Commandments|十诫|十誡|الوصايا العشر
2 40 17|The tabernacle|立起会幕|立起會幕|إقامة المسكن
6 3 17|Crossing the Jordan|过约旦河|過約旦河|عبور الأردن
10 5 3|David becomes king|大卫作王|大衛作王|مُلك داود
11 6 1|Building the Temple|建造圣殿|建造聖殿|بناء الهيكل
12 25 8|Fall of Jerusalem|耶路撒冷陷落|耶路撒冷陷落|سقوط أورشليم
15 1 1|Return from exile|被掳归回|被擄歸回|العودة من السبي
42 2 7|Birth of Jesus|耶稣降生|耶穌降生|ميلاد يسوع
40 5 1|Sermon on the Mount|登山宝训|登山寶訓|الموعظة على الجبل
43 19 17|Crucifixion|耶稣被钉十字架|耶穌被釘十字架|صلب يسوع
43 20 1|The empty tomb|空坟墓|空墳墓|القبر الفارغ
44 2 1|Pentecost|五旬节|五旬節|يوم الخمسين
44 13 4|Paul and Barnabas set out|保罗与巴拿巴出发|保羅與巴拿巴出發|انطلاق بولس وبرنابا
"""
        }
    val column =
        when {
            locale.startsWith("ar") -> 4
            locale.startsWith("zh") && (locale.contains("TW") || locale.contains("Hant")) -> 3
            locale.startsWith("zh") -> 2
            else -> 1
        }
    return records.trim().lines().map {
        val fields = it.split('|')
        val (b, c, v) = fields.first().split(' ').map(String::toInt)
        GuideEntry(fields[column], Passage(b, c, v))
    }
}

private val links =
    listOf(
            "1.1.1 43.1.1 51.1.16 58.11.3",
            "1.2.24 40.19.5 49.5.31",
            "1.6.9 58.11.7 60.3.20",
            "1.12.3 48.3.8 44.3.25",
            "1.22.2 58.11.17 59.2.21",
            "2.3.2 44.7.30 41.12.26",
            "2.12.13 46.5.7 58.11.28",
            "2.14.21 58.11.29 46.10.1",
            "2.16.4 43.6.31 46.10.3",
            "2.17.6 46.10.4 19.78.15",
            "2.19.2 5.4.10 58.12.18",
            "2.20.1 5.5.6 40.22.37",
            "2.25.10 2.26.33 2.40.3 58.9.3",
            "2.25.31 2.37.17 38.4.2 58.9.2",
            "2.26.31 40.27.51 58.10.20",
            "3.19.18 40.22.39 45.13.9",
            "19.23.1 43.10.11 26.34.11",
            "19.22.1 40.27.46 41.15.34",
            "20.3.11 58.12.5",
            "23.7.14 40.1.23",
            "23.53.5 60.2.24 44.8.32",
            "40.5.3 42.6.20",
            "40.6.9 42.11.2",
            "43.3.16 62.4.9 45.5.8",
            "40.28.6 43.20.1 46.15.4",
            "44.2.16 29.2.28",
            "46.13.4 62.4.7",
            "66.21.1 23.65.17 61.3.13",
            "1002.1.30 1007.1.11 1020.1.115",
            "1002.1.127 1014.1.37 1022.1.26",
            "1003.1.45 1019.1.16",
            "1020.1.9 1028.1.29 1079.1.15",
            "1071.1.1 1011.1.25 1026.1.105",
            "1112.1.1 1002.1.255 1059.1.22",
            "1001.1.6 1002.1.2",
        )
        .map { line ->
            line.split(' ').map { triple ->
                val (b, c, v) = triple.split('.').map(String::toInt)
                Passage(b, c, v)
            }
        }

internal fun references(book: Int, chapter: Int) =
    links
        .filter { group -> group.any { it.book == book && it.chapter == chapter } }
        .flatten()
        .filterNot { it.book == book && it.chapter == chapter }
        .distinct()

@Composable
internal fun StudyPanel(vm: BibleViewModel, close: () -> Unit, exit: () -> Unit) {
    val ui = vm.reader
    val q = vm.activeEdition?.isQuran == true
    val tag = LocalConfiguration.current.locales[0].toLanguageTag()
    val current = ui?.let { references(it.book.id, it.chapter) }.orEmpty()
    val stories = if (q || ui == null) emptyList() else storiesAt(ui.book.id, ui.chapter)
    val labels =
        if (q) listOf(R.string.related)
        else
            listOf(
                R.string.related,
                R.string.places,
                R.string.tabernacle,
                R.string.lineage,
                R.string.timeline,
            )
    var which by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf<BibleStory?>(null) }
    var missing by remember { mutableStateOf(false) }
    fun go(p: Passage) {
        if (vm.books.none { it.id == p.book && p.chapter <= it.chapters }) {
            missing = true
            return
        }
        vm.jump(p, exit) { missing = true }
    }
    if (zoom != null) {
        StoryFullScreen(zoom!!, tag) { zoom = null }
        return
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.study),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(close) { Icon(Icons.Default.Close, stringResource(R.string.close)) }
                }
                if (!q)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        labels.forEachIndexed { i, id ->
                            FilterChip(
                                which == i,
                                {
                                    which = i
                                    missing = false
                                },
                                { Text(stringResource(id)) },
                            )
                        }
                    }
                if (missing) Hint(stringResource(R.string.not_found))
                key(which) {
                    val series =
                        if (q) "quran"
                        else listOf("history", "route", "tent", "family", "history")[which]
                    val records = remember(series, tag) { guideEntries(tag, series) }
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (which == 0 && ui != null) {
                            item {
                                Caption(
                                    vm.reference(ui.book.id, ui.chapter, 1).substringBeforeLast(":")
                                )
                            }
                            items(current) { p ->
                                OptionRow(
                                    vm.reference(p.book, p.chapter, p.verse),
                                    icon = Icons.Default.Link,
                                ) {
                                    go(p)
                                }
                            }
                            items(stories) { story ->
                                BibleStoryCard(
                                    story,
                                    tag,
                                    { zoom = story },
                                    Modifier.fillMaxWidth(),
                                )
                            }
                            if (stories.isEmpty() && current.isEmpty())
                                item { Hint(stringResource(R.string.guide_empty)) }
                            item { HorizontalDivider() }
                        }
                        if (which == 1 || which == 2) {
                            item {
                                GuideDrawing(which == 2)
                                Hint(
                                    stringResource(
                                        if (which == 1) R.string.diagram else R.string.tent_caption
                                    )
                                )
                            }
                        }
                        if (which == 0 || which == 4)
                            item {
                                Caption(
                                    stringResource(
                                        if (q) R.string.quran_topics else R.string.timeline
                                    )
                                )
                            }
                        itemsIndexed(records) { i, row ->
                            val p = row.ref
                            val ref = vm.reference(p.book, p.chapter, p.verse)
                            OptionRow(
                                if (which == 1 || which == 2) (i + 1).toString() + "   " + row.text
                                else row.text,
                                selected = ui?.book?.id == p.book && ui.chapter == p.chapter,
                                icon =
                                    if (which == 3) Icons.Default.AccountTree
                                    else Icons.AutoMirrored.Filled.MenuBook,
                                tip = ref,
                            ) {
                                go(p)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Numbered stations, no historic coordinates asserted. North is up in both diagrams. */
@Composable
private fun GuideDrawing(tent: Boolean) {
    val points =
        if (tent)
            listOf(
                115 to 170,
                191 to 120,
                255 to 170,
                335 to 105,
                335 to 230,
                460 to 170,
                575 to 170,
            )
        else
            listOf(
                76 to 95,
                166 to 77,
                217 to 126,
                267 to 157,
                296 to 216,
                356 to 239,
                370 to 298,
                429 to 266,
            )
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(680f / 365)
            .background(Color(0xfff1e1be), RoundedCornerShape(12.dp))
    ) {
        scale(size.width / 680f, size.height / 365f, Offset.Zero) {
            val brown = Color(0xff70432b)
            val water = Color(0xff70a39e)
            if (tent) {
                drawRect(brown, Offset(26f, 36f), Size(628f, 270f), style = Stroke(3f))
                drawRect(Color(0xffac7a42), Offset(52f, 68f), Size(352f, 204f), style = Stroke(9f))
                drawLine(Color(0xff8f3355), Offset(191f, 68f), Offset(191f, 272f), 10f)
                drawRect(Color(0xffd9ae57), Offset(66f, 128f), Size(96f, 78f))
                drawCircle(water, 37f, Offset(460f, 170f))
                drawRect(brown, Offset(534f, 129f), Size(82f, 82f), style = Stroke(5f))
            } else {
                drawPath(
                    Path().apply {
                        moveTo(12f, 10f)
                        lineTo(668f, 10f)
                        lineTo(550f, 38f)
                        lineTo(295f, 50f)
                        lineTo(105f, 42f)
                        lineTo(12f, 56f)
                        close()
                    },
                    water,
                )
                drawPath(
                    Path().apply {
                        moveTo(199f, 118f)
                        lineTo(382f, 365f)
                        lineTo(502f, 365f)
                        lineTo(552f, 127f)
                        lineTo(454f, 337f)
                        lineTo(234f, 126f)
                        close()
                    },
                    water,
                )
                drawLine(water, Offset(31f, 290f), Offset(59f, 47f), 10f)
                for ((x, y) in listOf(409f to 194f, 453f to 208f, 473f to 166f, 489f to 105f)) {
                    drawPath(
                        Path().apply {
                            moveTo(x - 19, y)
                            lineTo(x, y - 29)
                            lineTo(x + 19, y)
                            close()
                        },
                        Color(0xffc99d69),
                    )
                }
                for ((a, b) in points.zipWithNext()) drawLine(
                    brown,
                    Offset(a.first.toFloat(), a.second.toFloat()),
                    Offset(b.first.toFloat(), b.second.toFloat()),
                    4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
            }
            val paint =
                android.graphics.Paint(1).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = 24f
                    color = android.graphics.Color.WHITE
                    isFakeBoldText = true
                }
            points.forEachIndexed { i, (x, y) ->
                drawCircle(brown, 20f, Offset(x.toFloat(), y.toFloat()))
                drawContext.canvas.nativeCanvas.drawText(
                    (i + 1).toString(),
                    x.toFloat(),
                    y + 8f,
                    paint,
                )
            }
            paint.color = brown.toArgb()
            drawContext.canvas.nativeCanvas.drawText("↑ N", 606f, 87f, paint)
        }
    }
}
