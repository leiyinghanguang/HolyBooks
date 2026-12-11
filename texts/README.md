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
| [quran-deepseek-flash-2-zh.txt](quran-deepseek-flash-2-zh.txt) | DeepSeek Flash 2 中文，6,236 节 | 项目所有者提供的 `deepseek-flash-quran2.txt`，原样导入；来源及再分发许可未注明 |
| [quran-ds-v4-pro-en.txt](quran-ds-v4-pro-en.txt) | DS V4 Pro English, 6,236 verses | 项目所有者提供的 `DS V4 Pro-english.txt`，原样导入；来源及再分发许可未注明 |

阿拉伯语文件使用 `章号|节号|原文`；`##` 是章标题，`#` 是来源或章首太思米说明。第 1 章第 1 节保留在经文中；其他章的太思米按 Tanzil 原始 `bismillah` 属性单独展示，不混入第 1 节；第 9 章不添加太思米。原文没有正文括号，因此没有删除任何阿拉伯语字母或经文内容。

中文与英文译本文件使用制表符分隔的 `章号<TAB>节号<TAB>正文`。导入时保留正文中的文字、数字和标点。译本不是古兰经阿拉伯语原文；版本命名保留提供者所用名称，不表示其来源已经核实。

### 公开说明

经文各自的许可不因本项目的代码而发生变化。两份译本文件未附来源或授权信息，此处收录是基于项目所有者要求；若你并非权利人，请先核实公开再分发权限。
