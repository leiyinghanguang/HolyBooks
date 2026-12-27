# 经典版本资源 / Scripture texts

这些 UTF-8 纯文本可直接在 GitHub 网页中打开、搜索、下载。以下 Bible 文件中的经文保留为 eBible VPL 原始格式；应用导入时仅去掉 VPL 的段落标记和英文方括号标记，不改动正文。

## 圣经

| 文件 | 版本 | 来源及权利说明 |
|---|---|---|
| [kjv.txt](kjv.txt) | King James Version, 1769 | eBible.org；公有领域；英国另有永久皇家版权规定 |
| [asv.txt](asv.txt) | American Standard Version, 1901 | eBible.org；公有领域 |
| [web.txt](web.txt) | World English Bible | eBible.org；公有领域 |
| [ylt.txt](ylt.txt) | Young's Literal Translation, 1898 | eBible.org；公有领域 |
| [cuv-simplified.txt](cuv-simplified.txt) | 和合本简体，1919 | eBible.org `cmn-cu89s`；eBible 标注为公有领域 |

VPL 经文行格式：`书卷缩写 章:节 正文`。段落符号 `¶` 和 `[...]` 是 eBible 的排版／补足词标记，不是经文内容。

## 古兰经

| 文件 | 版本 | 来源及权利说明 |
|---|---|---|
| [quran-arabic-uthmani.txt](quran-arabic-uthmani.txt) | 阿拉伯语 Uthmani 原文，6,236 节 | Tanzil Project v1.1，[CC BY 3.0](https://creativecommons.org/licenses/by/3.0/)，[tanzil.net](https://tanzil.net)；逐字保留，不添加括号注释 |
| [quran-deepseek-flash-2-zh.txt](quran-deepseek-flash-2-zh.txt) | DeepSeek Flash 2 中文，6,236 节 | r7 修订 39 章中的 134 节，调整「另立别神」等措辞，9:30 采用「以斯拉」。[查看 r6](history/quran-deepseek-flash-2-zh-r6.txt) · [查看 r5](history/quran-deepseek-flash-2-zh-r5.txt) · [查看 r4](history/quran-deepseek-flash-2-zh-r4.txt) · [查看 r3](history/quran-deepseek-flash-2-zh-r3.txt) · [查看 r2](history/quran-deepseek-flash-2-zh-r2.txt)。来源及再分发许可未注明 |
| [quran-literal-zh.txt](quran-literal-zh.txt) | 古兰经 · 中文直译稿（r1），6,236 节 | AI 依据 [Tanzil](https://tanzil.net) Uthmani 1.1 阿拉伯语原文，参考原有 DeepSeek Flash 2 中文译本重新翻译。初稿待审校，建议与原文对照阅读。 |
| [quran-literal-en.txt](quran-literal-en.txt) | Quran · English Literal Draft (r1), 6,236 verses | AI-assisted translation from [Tanzil](https://tanzil.net) Uthmani 1.1, checked against existing texts. Pending independent review. |
| [quran-ds-v4-pro-en.txt](quran-ds-v4-pro-en.txt) | DS V4 Pro English, 6,236 verses | r2 仅修订 2:61、2:108、20:77 和 38:14。[历史记录](history/)保留四节的 r1 原文。项目所有者提供英文原稿，来源及再分发许可未注明 |

Android 0.8.18 新增独立版本 `quran_literal_en`，与 DS V4 Pro 英文版 r2 并列。新稿从阿拉伯语译为现代英语，参考项目已有译文。名称相同的人物尽量采用英文圣经的常用写法。译义、代词指向及多义词仍需进一步审校。新稿的英文朗读使用设备语音。Aiden、Ryan、Serena 的现有英文录音对应 DS V4 Pro。

Android 0.8.17 新增独立版本 `quran_literal_zh`，与 `quran_deepseek_zh`（DeepSeek Flash 2 中文版 r7）并列。直译稿的中文朗读使用系统文字转语音（TTS），暂无专属录音。Serena 和 Uncle_Fu 的中文录音仍对应 r7。

`history/quran-ds-v4-pro-zh.txt` 是 0.5.3 之前曾以 `quran_ds_zh` 标识、后来被 DeepSeek Flash 2 替换的 DS V4 Pro 中文历史译本。它仅用于识别旧书签来源和核对文本。`history/quran-deepseek-flash-2-zh-r1-2-30.txt` 保存 DeepSeek Flash 2 中文版修订前的 2:30 文本。应用升级元数据会为这两类历史内容生成逐节指纹，用户保存的原文快照则始终留在用户库中。

阿拉伯语文件使用 `章号|节号|原文`；`##` 是章标题，`#` 是来源或章首太思米说明。第 1 章第 1 节保留在经文中；其他章的太思米按 Tanzil 原始 `bismillah` 属性单独展示，不混入第 1 节；第 9 章不添加太思米。原文没有正文括号，因此没有删除任何阿拉伯语字母或经文内容。

两份中文译文和两份英文译文的文件均使用制表符分隔的 `章号<TAB>节号<TAB>正文`。导入时保留正文中的文字、数字和标点。逐节比对源文件只能确认文字导入是否一致，译义仍需另行审校。

### 公开说明

经文各自的许可不因本项目的代码而发生变化。项目所有者提供的 DeepSeek Flash 2 中文和 DS V4 Pro 英文原稿未附来源或授权信息。公开再分发前，请逐一核实各版本的授权。
