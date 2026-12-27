# <img src="docs/holy-books.png" alt="" width="44" height="44" align="absmiddle"> Holy Books · 圣经与古兰经阅读朗读版

**[English README](README.en.md)** · [经典经文文本](texts/) · [Android APK 下载](https://github.com/leiyinghanguang/HolyBooks/releases/latest)

纯 Kotlin + Jetpack Compose 的 Android 经文阅读器。**5 个圣经版本 + 5 个古兰经独立版本**。经文、搜索、书签和离线 TTS 完全离线。五种内置圣经译本均可选 GitHub 在线章节音频，古兰经可选 MP3Quran 的 Saad Al-Ghamdi 阿拉伯语诵读。无广告、无统计、无账号。

**Android 0.8.18 新增「Quran · English Literal Draft」**。在古兰经版本列表中选择英文直译稿后，可与阿拉伯语原文、中文直译稿或 DS V4 Pro 英文版逐节对照。各版本单独记录书签、笔记和阅读位置。

[安卓使用指南](docs/reading-listening.md)涵盖可关闭的对照阅读、听经进度、离线录音、阅读计划、研读、经文图片及备份。调试版可与正式版并存，两者数据独立。

首次安装时，启动格言下方的铜坛会燃起火焰，坛下显示解压进度和全文搜索索引的准备状态，全程无需联网。从旧版经文库升级时，会在本机重新建立索引，阅读位置、书签和笔记保留。234 张故事插图均可离线查看。《新耶路撒冷》保留 1106 × 1422 像素的原图尺寸，其余插图长边最多 512 像素。

## 版本与资源

### 圣经

- King James Version (KJV, 1769)
- American Standard Version (ASV, 1901)
- World English Bible (WEB)
- Young's Literal Translation (YLT, 1898)
- 和合本简体 (1919)

### 古兰经

- **阿拉伯语 Uthmani 原文**：Tanzil v1.1，114 章 / 6,236 节。逐字保留，无括号注释；不再默认附带马坚中文译本。
- **DeepSeek Flash 2 中文**：114 章，共 6,236 节。中文修订版 r7 调整了 39 章中的 134 节，包括「另立别神」的相关表述和 9:30 的人名「以斯拉」。详见[译文](texts/quran-deepseek-flash-2-zh.txt)及[旧版](texts/history/quran-deepseek-flash-2-zh-r6.txt)。
- **[古兰经 · 中文直译稿](texts/quran-literal-zh.txt)**（`quran_literal_zh`，r1）共 114 章、6,236 节。AI 以 Tanzil Uthmani 1.1 阿拉伯语原文为底本，参考原有中文译本重新翻译。**这是待审校的初稿**，请对照原文阅读。中文朗读使用系统文字转语音（TTS），暂无专属录音。
- **[古兰经 · 英文直译稿](texts/quran-literal-en.txt)**（`quran_literal_en`，r1）共 114 章、6,236 节。依据 Tanzil Uthmani 1.1 阿拉伯文重新翻译，共有的人名尽量沿用英文圣经的常用拼写。AI 初稿仍待审校，建议与原文对读。英文朗读使用设备语音，暂无专属录音。
- **DS V4 Pro English**：114 章，共 6,236 节。[英文修订版 r2](texts/quran-ds-v4-pro-en.txt) 仅调整 2:61、2:108、20:77 和 38:14。这四节的英文录音已更新。若已下载旧录音，请删除并重新下载第 2、20、38 章的对应音色。

五个古兰经版本均可独立阅读、检索、收藏和朗读。对照阅读可随时开关。

**[在 GitHub 直接查看经典经文文本](texts/)**，包括 KJV、ASV、WEB、YLT、和合本及五种古兰经文本。格式、来源和权利说明见 **[texts/README.md](texts/README.md)**。

**[下载已签名的 Android APK](https://github.com/leiyinghanguang/HolyBooks/releases/latest)**（Android 8.0+）。

## 功能

- 每次冷启动都显示版本选择页，并高亮上次选中的版本。阅读时可以切换版本，从后台回到应用时保留当前页面。
- 支持英文、中文逐字及阿拉伯语全文检索。阿拉伯语检索忽略变音符号与 alef 变体。打开经文再返回，可从原来的位置继续浏览搜索结果。
- **设备离线朗读**：整章连续朗读、单节朗读、暂停／继续、停止
- **圣经朗读**　五个内置译本都能按节高亮。[ASV 的 Aiden 和 YLT 的 Ryan](https://github.com/leiyinghanguang/bibletext-audio/releases/tag/asv-aiden-ylt-ryan-v1)使用 Qwen3-TTS 合成，也可切换到设备朗读。
- **古兰经朗读**　四个译本默认使用设备朗读，也可选择阿拉伯语诵读。DeepSeek Flash 2 中文版另有 Serena、Uncle_Fu，DS V4 Pro 英文版另有 Aiden、Ryan、Serena。五套[译文配音](https://github.com/leiyinghanguang/quran-audio)的逐节时间表已内置，每套覆盖 114 章、6,236 节。
- 书签、纯文本笔记、字号及正文字体调节、日间／夜间主题；首页「阅读设置」可持久保存选择
- 内置思源宋体、思源黑体、霞鹜文楷阅读裁剪版，中文不再依赖不同手机对系统字体族的实现
- 点击「管理版本」可在原列表编辑。版本名称、语言标记和当前版本的微光保持原位，右侧图标显示可见、隐藏或锁定状态
- 点按卡片切换显示状态，编辑时卡片不会移动。「完成」或返回后收起已隐藏的版本，再次进入管理可在列表下方恢复
- 顶栏可搜索已安装版本及 141 个远程版本。下载成功的版本在原位高亮，从搜索或下载列表退出管理时回到原来的浏览位置
- 用户选择的远程版本显示下载／导入动画，安装后可离线阅读、搜索、收藏及 TTS 朗读
- 新约-only、旧约-only及缺卷资源在下载前明确标记；远程文本权利归各出版方所有
- 节号随正文字号同步放大；Quran 首页显示 1–114 章序号，阅读标题明确显示「第 N 章 · 章名」
- Quran 中文人名有明确圣经对应时采用和合本用名，如约拿、约瑟、亚伯拉罕、马利亚、挪亚
- 点击经文可朗读、收藏、记笔记、复制、分享
- 上一章／下一章；阅读界面随版本语言切换（英文、简体中文、繁体中文、阿拉伯语），阿拉伯语为 RTL 布局
- 主页使用「翻译」图标和明确的文字按钮切换版本／界面语言
- 自动语言模式下，冷启动后的版本选择页跟随手机系统默认语言（英文、简体中文、繁体中文、阿拉伯语；其他系统语言回退英文）；选择某个语言的版本后，版本页与阅读界面一起跟随该版本语言切换。分组标题只显示当前界面语言、不再中英并排，标题前不显示地球图标；各版本名称保留原文，不显示版权／来源副标题或底部说明
- 播放时顶栏最右侧提供「跟随朗读」开关（高亮并定位当前播放节，RTL 布局下位于末端）；不再显示独立的停止按钮，可用暂停、返回或返回手势停止播放
- 英文古兰经使用英文含义章名，中文版本不显示阿拉伯语副标题

### 音频与离线朗读说明

五种内置圣经译本默认按章从 GitHub 获取录音。ASV 和 YLT 只取当前章所需的 MP3 数据，校验通过后播放。古兰经阿拉伯语原文默认从 MP3Quran 播放 Saad Al-Ghamdi 的诵读。APK 只内置索引和时间表。播放时无需调用 GitHub 或 MP3Quran API。可从底部菜单切换到设备朗读，在线播放失败时将尝试从当前经节接续。

在线音源：

- [ASV · Aiden 和 YLT · Ryan](https://github.com/leiyinghanguang/bibletext-audio/releases/tag/asv-aiden-ylt-ryan-v1) 使用 Qwen3-TTS 合成，每版覆盖 66 卷、1,189 章。ASV 有 31,086 节录音，原文空白的 16 节不补读。YLT 有 31,102 节录音。
- [古兰经译文配音](https://github.com/leiyinghanguang/quran-audio)包括中文两种、英文三种合成声音。中文录音及时间表仅对应 DeepSeek Flash 2 修订版 r7。
- KJV：[upverse-audio](https://github.com/leiyinghanguang/upverse-audio)，使用 `current.json` 所指的 `kjv3b`，清单一并保存逐节起始时间；另有[轻音乐朗读版](https://github.com/leiyinghanguang/kjv-music-audio)，共 1,189 章，单独对齐轻音乐版录音。
- WEB：[bibletext-audio](https://github.com/leiyinghanguang/bibletext-audio)，David Williams 公有领域真人朗读，按 `web-williams-ot-v1` / `web-williams-nt-v1` 两个 Release 提供 1,189 章；逐节时间取自同一批录音的 [BibleText 数据](app/src/main/assets/WEB_TIMINGS_NOTICE.txt)，按应用经文核对。
- 和合本：[bible-mp3-cn](https://github.com/leiyinghanguang/bible-mp3-cn)，提供磐石版、好牧人版和音乐版。
- 古兰经：[MP3Quran](https://mp3quran.net)，Saad Al-Ghamdi 阿拉伯语逐章诵读（`server7.mp3quran.net/s_gmd/`），114 章 6,236 节起始时间随应用打包；录音不随 APK 分发。

逐节高亮使用随应用打包的[时间表](app/src/main/assets/verse_timings/)，古兰经阿拉伯语诵读使用 `quran_audio_manifest.json`，DeepSeek Flash 2 中文及 DS V4 Pro 英文配音使用 `quran_voices/`。章节仍然连续播放，片头报幕和前奏结束后再开始高亮。2026-12-19 补回了 255 个缺失起始时间并修正 62 个邻近时间（和合本三个音源及 KJV 轻音乐版）；原始章节文件中剩余 48 处缺口。播放器用同译本完整录音补上 33 处，从其他章节文件接回 12 处，另有 3 处 WEB 缺录需要已安装的英语离线语音补读。补读后自动回到原音源。生成和校验步骤见[音频时间表说明](docs/verse-timings.md)。

联网功能包括获取选定译本、查找音色、试听、播放和下载音频。在线播放会直接连接 `raw.githubusercontent.com`，ASV、YLT、WEB 和古兰经中英文在线朗读还会连接 `github.com` 和 `release-assets.githubusercontent.com`，古兰经诵读连接 `server7.mp3quran.net`，不需要账号；GitHub 与 MP3Quran 可能按其各自政策记录网络请求。圣经其他版本及古兰经中英文译本的默认朗读由 Android 本机 `TextToSpeech` 引擎和设备上**已安装的离线语音**完成。

- 英文、中文能否朗读，取决于设备是否安装对应离线语音。
- 阿拉伯语需要设备已安装阿拉伯语离线语音；普通手机可能只有英文或中文。
- 若缺少离线语音，应用会明确提示。
- 请在设备的 **系统设置 → 文字转语音（TTS）** 中安装或启用对应离线语音。不同厂商菜单名称略有差异。

## 构建与安装

**Android Studio**：打开本目录，等待 Gradle 同步后运行 `app`。

**命令行**（JDK 17+，Android SDK Platform 36）：

```powershell
$env:ANDROID_HOME = "C:\path\to\Android\Sdk"
.\gradlew.bat assembleDebug
# 产物：app\build\outputs\apk\debug\app-debug.apk
```

当前版本为 `0.8.18`（`versionCode = 71`），使用 `compileSdk = 36`、`targetSdk = 36`、`minSdk = 26`（Android 8.0+）。

### Release 出包签名

Release 包统一使用私有仓库 **[HolyBooks-signing-backup](https://github.com/leiyinghanguang/HolyBooks-signing-backup)** 中的 `upload-keystore.jks`。授权维护者出包时从该仓库取得密钥、签名参数及公开证书 `upload_certificate.pem`，配置到本机被 Git 忽略的 `signing/` 和 `keystore.properties`，再运行 `.\gradlew.bat assembleRelease`。

该私有仓库就是本项目的出包密钥存放位置。私钥、密码及本地配置不得提交到 `HolyBooks` 主仓库或写入公开文档。每次出包后应使用 `apksigner verify --print-certs` 核对 APK 证书与备份仓库中的 `upload_certificate.pem` 一致。

## iPhone / iOS

[`ios/`](ios/) 提供原生 SwiftUI 工程，使用同一份经文库，支持搜索、书签、笔记和系统语音。详细构建及签名说明见 [`ios/README.md`](ios/README.md)（[English](ios/README.en.md)）。

**当前不是可直接安装的 IPA。** Windows 无法运行 Xcode；可安装到 iPhone 的包需要 macOS/Xcode 构建和 Apple 签名，或通过 TestFlight 分发。模拟器 `.app` 和未签名 Archive 不能当作可安装 IPA。

> Gradle wrapper 使用腾讯云镜像。在海外网络下，可改为 `https://services.gradle.org/distributions/gradle-8.14.3-bin.zip`。当前 Windows 项目路径含中文，已在 `gradle.properties` 设置 `android.overridePathCheck=true`；建议把项目复制到纯英文路径再构建。

## 项目结构

```text
app/src/main/
  assets/library.db.xz               安卓离线经文库（首次启动在本地建立搜索索引）
  assets/library.db.bin              供 iOS 和内容工具使用的完整 gzip 库，安卓打包时排除
  assets/cuv_audio_manifest.json     固定提交的和合本章节 URL 清单
  assets/kjv_audio_manifest.json     固定提交的 KJV 章节 URL 与逐节时间清单
  assets/web_audio_manifest.json     已完整核验的 WEB Release 章节 URL 清单
  assets/quran_audio_manifest.json   MP3Quran Saad Al-Ghamdi 古兰经章节 URL 基准与逐节起始时间
  assets/verse_timings/              五种后续音源（WEB、和合本三种、KJV 轻音乐）的逐节时间表
  java/com/kjvbible/reader/
    MainActivity.kt
    data/BibleRepository.kt          只读经文库 + 书签／笔记数据库
    data/Models.kt
    tts/OfflineSpeaker.kt            本机离线 TTS、连续朗读、暂停／继续
    data/VerseTimings.kt            按音源加载本地逐节时间表
    data/QuranAudioCatalog.kt       读取古兰经 114 章音频与逐节时间清单
    tts/OnlineChapterSpeaker.kt      在线章节流式播放、逐节进度与失败回调
    ui/PickerLocale.kt               版本选择页的手机系统语言匹配
    ui/BibleViewModel.kt             版本、导航、阅读、搜索、朗读状态
    ui/EditionPickerScreen.kt        十个内置版本的选择
    ui/HomeScreen.kt                 阅读／搜索／书签
    ui/ChaptersScreen.kt
    ui/ReaderScreen.kt
    ui/SearchTab.kt
    ui/BookmarksTab.kt
    ui/Common.kt
    ui/theme/Theme.kt
texts/                              可直接在 GitHub 阅读／下载的十个文本
tools/build_library_db.py           从原始文本重建离线数据库
tools/validate_library.py           逐节核对阿拉伯语原文和四份译文与源文件是否一致
tools/build_cuv_audio_manifest.py    生成并完整核对和合本三个音源清单
tools/build_kjv_audio_manifest.py    生成并逐章核对 KJV URL 和逐节时间
tools/prepare_kjv_music_audio.py     下载并逐章核验 KJV 轻音乐 ZIP
tools/build_kjv_music_audio_manifest.py 生成固定提交的 KJV 音乐版清单
tools/build_web_audio_manifest.py    核对 WEB 1,189 个 Release 资产并生成清单
tools/import_web_timings.py          转换并校验 WEB 的 BibleText 逐节时间
tools/cache_chapter_audio.py         下载／校验用于本地对齐的固定版本章节 MP3
tools/transcribe_audio.py            用 SenseVoice 在本地生成带时间戳的章节转写
tools/align_verse_timings.py         将章节转写对齐为逐节起始时间并输出时间表
tools/apply_recovered_timings.py     补回并校验复查得到的和合本及 KJV 轻音乐版逐节时间
tools/recovered_timings.json         复查时间覆盖表
tools/build_quran_audio_manifest.py  从 MP3Quran 核对并生成古兰经诵读时间清单
docs/                               隐私政策、商店素材、上架清单与音频时间表说明
.sources/                           本地原始输入，不上传 GitHub
signing/                            本地签名配置，不进入主仓库；私有备份位置见出包说明
```

## 重建与验证

`.sources/` 保留构建输入：五个 eBible VPL 文本、`tanzil.xml`、Tanzil 来源自带的章名信息以及供完整校验使用的英文原稿 `DS V4 Pro-english.txt`。中英文译本均从仓库的 `texts/` 目录构建。注意：`sura_*.json` 仅提供辅助元数据，应用使用内置的中文意译章名和 Tanzil 阿拉伯文章名。

**不需要也不使用 `chinese_makin.sqlite`。** 旧的马坚译本和「阿拉伯文 + 马坚译本」对照版本已从新版移除。

```powershell
python tools/build_library_db.py .sources app/src/main/assets
python tools/validate_library.py .
```

构建器验证 66 卷 / 1,189 章圣经、古兰经 114 章、每版 6,236 节、节号一一对应、阿拉伯语正文无括号，并生成可阅读的阿拉伯语文本。验证脚本还会：

- 对 6,236 节阿拉伯语与 Tanzil XML 逐字比对；
- 将两个中文译本和两个英文译本共 24,944 节与各自的源文件逐节比对。此项检查只核对导入内容，译义仍需人工审校。
- 检查十个内置版本、永久停用的内部版本号 7、历史译本指纹和修订元数据；
- 验证三种语言的全文检索索引，并将每页 50 条的翻页结果与完整排序结果逐项比对；
- 检查 SQLite 完整性。

重建经文库需要 Python 3.11 或以上版本，构建器会同时生成 gzip 和 XZ 两份文件。没有 `.sources/` 时可以运行 `python tools/validate_library.py . --packaged-only`，逐行比对两份库并校验重建后的搜索结果。

如果经文内容改变，请同步修改构建器的 `user_version` 和 `content_version`、Android 的 `LibraryInstaller.VERSION` 和 iOS 的 `bundledVersion`，以便已安装用户获取更新。经文库保存稳定的译本标识、修订号、修订日期和说明。内部版本号 7 只属于已停用的 `quran_ds_zh`，不再复用。DeepSeek Flash 2 中文版使用内部版本号 9，中文直译稿使用 10，英文直译稿使用 11。`texts/history/` 只用于核对历史指纹，不增加可选译本。

用户数据库独立迁移：书签收藏状态、笔记和保存时经文快照分别保留。Android 的 `SQLiteOpenHelper` 与 iOS 的 `BEGIN IMMEDIATE` 事务在失败时回滚；重复启动不会再次写入。旧的数字译本 7 会按当前文本、历史指纹和保存时间核实来源，不能核实时显示“历史译本 · 来源待确认”。旧库不会被清空、卸载或重建。

## 数据版权

| 文本 | 来源及许可 |
|---|---|
| KJV 1769 / ASV 1901 / WEB / YLT | 公有领域；KJV 在英国受永久皇家版权限制 |
| 和合本 1919（简体，eBible `cmn-cu89s`） | eBible 标注公有领域 |
| 古兰经阿拉伯语（Tanzil Uthmani v1.1） | CC BY 3.0；逐字复制、须署名并链接 tanzil.net |
| DeepSeek Flash 2 中文 / DS V4 Pro English | 项目所有者提供，来源及公开再分发许可未注明，见 `texts/README.md` |
| Quran · English Literal Draft（r1） | 基于 Tanzil Uthmani 1.1 的英文直译稿，AI 翻译，待审校。参见 [文本说明](texts/README.md) |
| 古兰经 · 中文直译稿（r1） | AI 依据 Tanzil Uthmani 1.1 阿拉伯语原文并参考旧中文译本重译，待审校。来源说明见 [texts/README.md](texts/README.md) |

经文内容的许可与应用代码相互独立。上架或公开传播前，请逐一核实各译本的来源和授权。

音频不随主仓库或 APK 分发。KJV 在线音频来自上述 UpVerse 仓库的 Kokoro-82M AI 语音（Kokoro 模型代码为 Apache-2.0，并非真人录音）；WEB 为 David Williams 的公有领域朗读；和合本音源来自上述 `bible-mp3-cn` 仓库；古兰经阿拉伯语诵读来自 MP3Quran 的 Saad Al-Ghamdi 录音，权利归诵读者及 MP3Quran 相关权利人所有，使用时须遵守 MP3Quran 的条款。Fork 不会自动改变录音权利或许可，公开商业分发前仍需确认上游音频授权。

KJV 轻音乐版重新整理自 [UniqueBible_MP3_KJV_soft_music](https://github.com/otseng/UniqueBible_MP3_KJV_soft_music)。上游没有 LICENSE，也没有标明录音和配乐的原始权利人，因此再分发授权仍未确认；应用只链接该实验性音源，不将音频打入安装包。

阅读字体采用 Noto Serif SC、Noto Sans SC（Google Fonts）及霞鹜文楷 v1.530，均为 SIL OFL 1.1。应用内字体只保留当前经文与界面所需字符；霞鹜文楷裁剪版按其保留字体名称条款改名为 `HolyBooks Reading Kai`。原始来源、固定版本及重建方式见 `tools/build_reading_fonts.py`，完整许可证见 `docs/font-licenses/`。

远程版本目录来自用户 Fork 的 [thiagobodruk/bible](https://github.com/leiyinghanguang/bible)，固定于提交 `4df01c77a3d91e261db756e9230a77ad0f0bb582`。目录和书卷缩写经构建校验；下载的 JSON 导入独立 `downloaded_bibles.db` 与 FTS4 索引，不修改内置经文库或书签数据库。MIT 许可证只覆盖上游结构工具，各经文仍须逐版本确认使用许可。

## 发布前必须处理

1. **妥善备份签名密钥**：`signing/upload-keystore.jks` 和 `signing/signing-info.json` 不进入 `HolyBooks` 主仓库。授权备份位于私有仓库 [HolyBooks-signing-backup](https://github.com/leiyinghanguang/HolyBooks-signing-backup)，出包时使用该仓库中的密钥并核对证书。
2. 用于 Google Play 时上传 AAB（`.\gradlew.bat bundleRelease`），而不是 APK；确保发布密钥已配置。
3. `app/build.gradle.kts` 已为 release 启用 R8 混淆与资源压缩。
4. `docs/play-assets/` 已含图标和特色图，另需 2–8 张实际截图。
5. 托管 `docs/privacy-policy.md`，并将其中已确认的公开联系邮箱填入 Play Console。
6. 若提交商店，使用你自己拥有的唯一 `applicationId`。
7. 详见 `docs/PLAY_STORE_CHECKLIST.md`。

## 测试范围与限制

- 数据库完整性、经文逐字一致性和搜索可在构建机上验证。
- 离线朗读需要在实际设备上安装目标语言语音后验证；无语音的设备会显示提示，不承诺任意设备都能朗读阿拉伯语。
- 可按章、按卷或按整个版本下载选定的录音。普通播放优先使用本地已下载的文件，缺少录音时仍可能联网。
- 高亮单位是经文的一节。音乐、特殊人名、跨章朗读和原文差异可能影响精度。没有可靠时间的节会跳过，从该节起播会改用设备 TTS。古兰经阿拉伯语诵读使用 MP3Quran 逐章时间表，仍需真机抽查同步精度。
- 书签、笔记和颜色标记支持手动导入、导出与共享文件合并。备份包含可读的个人笔记，请妥善保管。
- 首次启动会在本机解压经文库并建立搜索索引。
- 和合本采用 eBible 的 1919 文本，个别书卷节号与 KJV 不同（源文本如此）。
- 原 `user.db` 为版本 2；本次无需新增用户表字段。
