# iPhone / iOS

**English:** [iOS build and signing](README.en.md)

## 当前交付状态

这里是 **原生 SwiftUI 工程**，与 Android 共用经文内容。支持独立版本、按版本语言显示界面、全文搜索、书签、笔记和系统语音朗读。

**当前没有可直接安装的 IPA。** Windows 不能运行 Xcode；仓库也没有 Apple 签名材料。未签名 `.app`、模拟器构建和 `.xcarchive` 都不能安装到普通 iPhone。

版本为 **0.5.3（构建号 8）**，最低 iOS 16，仅 iPhone。英文译本不加入阿拉伯语太思米；英文界面使用英文含义章名，中文译本不显示阿拉伯语副标题。

## 在 Mac 上安装到自己的 iPhone

要求：macOS、Xcode 16+、Apple ID。免费个人签名通常只有 7 天有效期；长期安装或分发需要 Apple Developer Program。

1. 安装 XcodeGen：`brew install xcodegen`。
2. 在项目根目录执行 `python3 tools/prepare_ios_library.py`，从已提交的压缩经文库生成 iOS 资源；此文件是构建产物，不单独提交。
3. 在本目录执行 `xcodegen generate`，打开生成的 `HolyBooks.xcodeproj`。
3. 选择 `HolyBooks` target → **Signing & Capabilities** → 启用 **Automatically manage signing**，选择自己的 Team。
4. 若 `com.kjvbible.reader` 已被占用，改成账号下唯一的 Bundle ID。
5. 连接 iPhone，信任 Mac，在 iPhone 设置中开启开发者模式，选择设备并 Run。
6. 首次安装后，如果系统要求信任开发者，请按 iPhone 的提示操作。

也可在 Xcode 新建 iOS App，将 `HolyBooks/` 中的 Swift、Info.plist 和 Resources 加入 App target；不要把 `project.yml` 加入应用资源。

## 编译验证

GitHub Actions 的 `Android and iOS builds` 在 macOS 上执行：

```bash
cd ios
xcodegen generate
xcodebuild -project HolyBooks.xcodeproj -scheme HolyBooks \
  -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
  -configuration Debug CODE_SIGNING_ALLOWED=NO build
xcodebuild -project HolyBooks.xcodeproj -scheme HolyBooks \
  -destination 'platform=iOS Simulator,name=iPhone 16' test
xcodebuild -project HolyBooks.xcodeproj -scheme HolyBooks \
  -sdk iphoneos -configuration Release -archivePath "$RUNNER_TEMP/HolyBooks.xcarchive" \
  CODE_SIGNING_ALLOWED=NO archive
```

这只验证工程能编译，**不提供安装签名，也不等于已实机测试**。

当前 Windows 环境没有 Xcode，因此 `HolyBooksTests`（目标一次性定位、缺失目标回退和切章清理）只完成了源码与静态检查，须在 Mac 或 CI 模拟器上执行上面的 `xcodebuild test`。

## 可安装 Ad Hoc IPA

`.github/workflows/ios-ipa.yml` 提供手动触发的 Ad Hoc IPA 构建模板，**尚未启用或实跑**。Apple 设备注册、证书和描述文件必须由项目所有者在 Apple Developer 账户中准备。

GitHub 仓库 Variables：

- `IOS_SIGNING_ENABLED=true`：确认配置完成，显式启用。
- `IOS_BUNDLE_ID`：与描述文件匹配的 Bundle ID。
- `IOS_DEVELOPMENT_TEAM`：Apple Team ID。
- `IOS_PROFILE_NAME`：Ad Hoc 描述文件名称。
- `IOS_CERTIFICATE_NAME`：钥匙串中的证书名称，例如 `Apple Distribution: …`。

GitHub 仓库 Secrets：

- `IOS_CERTIFICATES_P12`：签名证书及私钥导出的 P12 文件的 Base64。
- `IOS_CERTIFICATES_PASSWORD`：P12 导出密码。

证书使用 `apple-actions/import-codesign-certs` 导入临时 macOS runner 的钥匙串；不要把 P12、私钥或密码写入仓库、Issue 或聊天。使用完成后可以在 GitHub 删除这些 Secrets。

准备步骤：

1. 注册 Apple Developer Program，创建 App ID。
2. 在 **Certificates, Identifiers & Profiles → Devices** 注册目标 iPhone 的 UDID。
3. 创建 Apple Distribution 证书和包含该设备的 **Ad Hoc provisioning profile**，下载到一台 Mac。
4. 将证书及私钥从 Mac 钥匙串导出为 P12，再安全地上传到上述 GitHub Secrets。
5. 设置 Variables，手动运行 **iOS ad-hoc IPA** 工作流，从 Artifacts 下载 IPA。
6. 用 Xcode Devices、Apple Configurator 等签名安装工具安装到已注册设备；IPA 不是 App Store 包，不能随意安装到未注册设备。

TestFlight／App Store 分发需要另行配置 App Store Connect、App Store 描述文件与上传流程。Ad Hoc 构建不会自动发布 TestFlight。

## 内容与数据

- `HolyBooks/Resources/library.db` 使用与 Android 相同的八个版本。
- 阿拉伯语：阿拉伯语界面、RTL 布局和阿拉伯语章名。
- DeepSeek Flash 2 中文：中文界面和中文章名，不显示阿拉伯语副标题。
- DS V4 Pro English：英文界面和英文含义章名，不使用音译章名。
- 书签、笔记数据库与经文库分开；收藏状态和笔记独立更新，保存时经文快照随用户记录保留。旧库以单事务迁移，历史版本 7 无法核实来源时标为“历史译本 · 来源待确认”。
- 搜索结果每页 50 条并显示真实总数；搜索结果和保存条目都会传递目标节号，等章节列表就绪后按经节行 ID 定位一次。
- 正文不因平台切换而改写。朗读使用系统已安装语音，阿拉伯语语音需要设备支持。
