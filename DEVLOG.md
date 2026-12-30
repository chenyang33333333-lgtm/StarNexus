# 开发日志

## 2026-12-31 第一百三十四批 | Windows 单文件重打包与 Release 发布 | 2.5.1（80）不变

- 基于 `verify-macos` 分支（提交 `b46c5617`）运行 `tools/BuildWindows.ps1` 重新打包 Windows x64 目录版与单文件版（包含第 133 批下载后打开 EXE 备用启动与失败保留提示），依赖与锁文件不变。
- 目录版 `StarNexus.exe` SHA256 为 `BDF9C6C574CB3F806819373F4B57621728FFB7829E2DD761F1BF8CAA983C3FC8`；单文件 `StarNexus.exe` 共 `199243776` 字节，SHA256 为 `CA45C77F28731E1DFF0C1DD36A3774CFB777B05F8CCEF512A6629A46583550FA`。未签名。
- 运行 `tools/TestWindowsPackage.ps1 -TestRepair` 在独立隔离环境完成离线验证：目录版 `3.71` 秒、仅含单文件 EXE 的目录首次启动 `12.58` 秒、缓存复用 `2.59` 秒、损坏缓存修复 `5.29` 秒（保留隔离副本），窗口均正常响应并退出。
- 已将单文件 `StarNexus.exe` 上传至 `2.5.1` GitHub Release 并更新中文说明，核对远端附件大小 `199243776` 字节及 SHA256 一致。文档已脱敏，未包含个人目录、数据库或凭证。

## 2026-12-30 第一百三十三批 | Windows 下载后打开 EXE | 2.5.1（80）不变

- 09:55:30 会话日志显示 LenoMusic 已下载，Desktop.open 报 Unsupported URI content。仅此类错误会在复核 SHA256 后用文件绝对路径和所在目录直接启动，不拼接命令。拒绝访问、校验异常及未确认不走备用方式。打开失败时保留任务及复核摘要，通知中心可再次打开或进入目录，队列无需重新下载。显式标注 portable 的 EXE 提示运行便携版，其余 EXE 使用中性打开文案，不假定已安装。
- Windows 11 x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，依赖与锁文件不变。沿用第 129 批隔离环境及命令，983 项 JVM 测试通过，无跳过。三语资源、差异检查通过。通过桌面源码快捷方式重启，窗口响应正常。用系统 .NET Framework 4 的 csc 在临时目录生成仅写标记文件的 EXE，模拟 URI 错误后通过实际备用路径启动成功。未运行用户的 LenoMusic，未人工点击新通知。
- 用户指定的 GitHub 项目 Emily2040/seedance-2.0 的 v6.7.0 无发布附件。通过临时 Java 驱动调用实际 DesktopDownloader，独立配置 D:/Projects/skill，按提交 8802978eb17bea7b1fa4e8bd230d9edfbe58e0dd 下载源码，子目录 seedance-2.0。ZIP 为 20097270 字节，323 个条目可读取，269 个文件逐项匹配 GitHub 树，含根 SKILL.md。未安装或执行。测试目录 D:/DevEnv/KomiBuild/tmp/sn133-209b6912d7bd4fb1924c5ea27febe1a4，无需修改真实下载偏好。
- 本次改动已提交并推送至 `origin/verify-macos` 分支，未发布。不改变 Mac 构建暂停跟进的状态。后续复核真实通知交互。Windows 构建、备份恢复步骤见第 131、128 批。

## 2026-12-30 第一百三十二批 | macOS 双架构适配 | 2.5.1（80）不变

- verify-macos 分支使用 StarNexus 名称及从现有 ICO 无损封装的五档 ICNS。保留包标识和数据路径。修复 Darwin 误判，接入 Mac 设置与退出菜单，隐藏装机清单，跳过 Windows 自动更新和 EXE 探测。
- 本机 Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，依赖与锁文件不变。沿用第 129 批隔离运行 jvmTest 和 :composeApp:desktopLaunchClasspath，980 项通过无跳过。Git Bash 语法和 SnakeYAML 解析通过。
- macOS 15 的 arm64 和 x86_64 图形桌面，使用 Temurin 21 和系统 Xcode 工具，设置 JAVA_HOME 后运行 ./gradlew :composeApp:run 或 ./gradlew :composeApp:packageDmg，再在独立测试机执行 bash tools/TestMacPackage.sh "$(uname -m)"。输出 build/mac-verified。退出程序后备份 ~/Library/Application Support/Komi-Store，恢复前先保留当前副本，再还原原路径。未提供开发者签名和公证，不发布正式版。
- 第二轮将玻璃档位、壁纸、详情栏从 Windows 工具集合拆分给两个系统共用，增加无 Windows 命令时的分栏回归检查。重复运行 980 项全部通过。构建机若允许则仅保存已识别的应用窗口预览。macOS 15 两任务排队超过 8 分钟，保留此次运行，改用 macOS 26 标准构建机追加同样的双架构检查。macOS 15 未获得构建机。26 首轮 arm64 因容量不足取消，Intel 合并步骤触发 45 分钟超时，未取得步骤日志。将 verify-macos 工作流分为环境、平台测试、编译、应用、DMG 和窗口验证，限制 Gradle 并发为 2，作业上限 90 分钟，分别跟踪各步。分步构建中 Intel 已生成 DMG 并挂载，Info.plist 校验通过，lipo 将文件名当作架构参数而中止。已将启动器及 JVM 文件参数置于 -verify_arch 之前，bash -n 复查。重跑通过 DMG、图标和架构检查，Java 已启动，系统在 60 秒内未枚举到窗口。arm64 未取得机器。
- 第三轮使用 STARNEXUS_MAC_WINDOW_TEST=1 检查主窗口可见、尺寸、连续三帧后仍可显示和启用，CoreGraphics 用于补充验证与预览。超时摘录线程栈。Windows 隔离 JVM 980 项通过，bash -n 通过。等待 Mac 重跑。

## 2026-12-30 第一百三十一批 | Windows 重新打包与源码同步 | 2.5.1（80）不变

- 汇总第 125 至 130 批，含并排升级、下载恢复、网络和登录、旧资料迁移、菜单弹窗及 Agent 自检。沿用第 129 批 Windows 11 x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2 环境，依赖与锁文件不变。第 130 批 979 项 JVM 测试通过。
- 仓库根目录运行 `.\tools\BuildWindows.ps1`，输出 D:/Projects/StarNexus/build/windows/StarNexus-2.5.1-20261230-042427。两种启动器图标及目录版 545 文件清单核对通过。单文件 single/StarNexus.exe 共 199818752 字节，SHA256 00C17E3A5254A0A6AF2A86201225CAB11C8FFC7D96D6C7D9B1F1EB30B59B30F6。目录版和清单摘要见 SHA256SUMS.txt。未签名。
- 首次验证因源码实例占用 47632 停止。退出旧程序后运行 `.\tools\TestWindowsPackage.ps1 -PackageRoot $out -TestRepair`，$out 为上方输出目录。单文件运行时缓存位于 %LOCALAPPDATA%\StarNexus\Runtime。资料备份还原见第 128 批。正常退出源码实例后，隔离离线复测通过。目录版 4.15 秒，仅含 EXE 的目录首次启动 13.65 秒，缓存复用 2.91 秒，损坏后修复 6.06 秒且保留隔离副本。外网解析失败符合隔离预期。发布标签 2.5.1，保留旧 v2.5.1，同版本需手动下载。

## 2026-12-30 第一百三十批 | AI 与 Agent 接入自检 | 2.5.1（80）不变

- Windows 源码版「调整 → AI 与 Agent → 外部 Agent」可单独复制 Codex TOML 或 MCP JSON，剪贴板异常时仍可手选，缺启动参数或 Java 时提示构建步骤。新增仅限本次授权的本机握手，区分关闭、待测、检测中、正常和无响应，不调用模型、业务工具或读取队列，不写入操作历史。英文、简体、繁体与 docs/AGENT.md 已同步。
- Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，依赖与锁文件不变。沿用第 129 批隔离环境和命令，jvmTest 与 :composeApp:desktopLaunchClasspath 通过，979 项零失败零跳过，覆盖中文空格路径、缺文件、撤权重连及审计。三语 XML 解析通过。隔离目录内使用生成的 cli.args 启动独立 Java 进程，完成 MCP 初始化及 tools/list，返回 13 个工具。
- 忙碌时握手可能超时，待当前操作结束后重试。未操作真实客户端配置、剪贴板或模型密钥，未打包发布。下一步在真实客户端复核复制与重载，并评估安装包独立提供 MCP 入口。安装包仍不含源码版 cli.args。

## 2026-12-30 第一百二十九批 | 桌面弹窗与菜单精修 | 2.5.1（80）不变

- Classic 居中弹窗和分组下拉菜单共用玻璃透明度。完整模式浅色 92%、深色 96%，轻量 98%，纯黑或关闭时底色不透明。菜单由组件按分组形状绘制边缘。弹窗底部操作区增加分隔线，仅完整玻璃、完整动效且非纯黑时启用轻微缩放和位移。Windows 标题栏保留小圆角，区分悬停、按下和键盘焦点。
- Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，依赖及锁文件不变。隔离运行 JVM 测试 978 项通过，无跳过，覆盖透明度、实际 Compose 窗口四角拖动、弹窗取消及队列操作。桌面启动类路径生成成功。未重新打包、未发布，上一批 EXE 不含本次改动。
- 待人工检查多屏不同缩放下的菜单边缘及动画观感。下一项为 AI 与 Agent 深度整合。

## 2026-12-30 第一百二十八批 | Windows 品牌统一与旧数据迁移 | 2.5.1（80）不变

- Windows 首次桌面启动在单实例检查后、Koin 初始化前处理旧资料。%APPDATA%\Komi-Store → StarNexus\Profile，%LOCALAPPDATA%\GithubStore 的下载位置配置和翻译缓存 → StarNexus\Storage。配置和缓存分别暂存，逐文件比对、复核源目录后改名。已有目标优先，不合并。复制失败沿用原目录，下次启动重试。忽略 agent-session 和 SQLite 共享内存，保留 WAL。旧日志和下载文件不搬移，新日志位于 %LOCALAPPDATA%\StarNexus\logs。
- 新备份、恢复和更新文件使用 StarNexus 前缀，保留订阅协议、旧清单格式、续传标识、包名及上游署名。四处分享改为项目原页，移除参数和片段。README 主入口、图标、发行链接和 docs/AGENT.md 已更新。
- Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无依赖变化。JVM 977 项通过，零失败、零跳过。覆盖并存、旧数据库锁定回退、会话排除及分享链接。核对第 124 批目录包清单后，隔离离线运行旧程序生成数据库及 WAL，再运行新目录版、仅有 EXE 的单文件版、缓存复用和损坏恢复，窗口均响应并正常退出，旧文件摘要不变。隔离期间外网解析失败符合预期。
- 测试包 D:/Projects/StarNexus/build/windows/StarNexus-2.5.1-20261230-040045，单文件 SHA256 0436A014BE39B0E2666702EDD5253B46BC0BAC27F4E0393B69A2E3196681F5DA，目录启动器和清单摘要见同目录 SHA256SUMS.txt。两种图标已核对。未签名、未发布，不修改真实用户数据。未实测真实账户解密、跨设备及非 Windows 迁移。下一项为 UI 精修。

## 2026-12-30 第一百二十七批 | 登录、翻译和网络稳定性 | 2.5.1（80）不变

- 移除设备授权重复重试，区分拒绝、过期、限流与网络失败。取消时中止旧任务，过期提示不能重新打开浏览器。授权 HTTP 错误不拼接响应正文或服务端描述。
- 修复启动时代理配置变化可能被忽略的问题。共享 GitHub 客户端每次请求限时 60 秒，套接字超时 30 秒，自动重试限 GET、HEAD，最多两次。
- 翻译每段网络请求共用 20 秒，按可用且已选的服务分配。拒绝空白、HTML 网关页和损坏的此类缓存。取消不转发，未增加默认备用服务。
- Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，依赖不变。修复 JSON 重复构造警告和测试替身同名函数编译错误后，JVM 972 项通过，零失败、零跳过。模拟登录批准、拒绝、取消、过期、界面重建，回环代理 503 仅一次请求。验证翻译超时切换、缓存修复和简繁隔离。
- 未使用真实账号、在线翻译凭证或操作系统重启实测。下一步保留真实网络验收，并进入品牌统一与旧数据迁移盘点。未打包、未发布。

## 2026-12-30 第一百二十六批 | 下载、安装与异常恢复 | 2.5.1（80）不变

- 桌面下载检查剩余空间、发布大小及写入上限，确定性目录错误停止重复请求。Windows 项目目录提交时保留同名文件，无摘要时仅逐字节一致才复用。临时文件已完整且任务身份、大小、摘要一致时可不联网完成改名。
- 待安装任务取得安装位置后再次校验已有摘要，发现变化即释放位置并阻断。装机下载队列增加三语失败处理提示，不直接展示异常中的路径或地址。
- Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，依赖不变。JVM 962 项通过，失败、跳过均为 0。回环服务器发送 1024 字节后断连，验证请求从偏移 1024 恢复且结果一致。覆盖空间不足模拟、大小错误、同名冲突、重启恢复、安装等待期替换、失败行按钮与原有签名及备份测试。
- 未实拔移动盘、填满物理磁盘或运行第三方安装与回退。下一步用隔离 Windows 环境验证真实设备中断和安装回退。

## 2026-12-30 第一百二十五批 | 启动恢复与星枢自身更新 | 2.5.1（80）不变

- 单文件启动显示校验、解包、修复和启动阶段。文件缺失或摘要异常时先解包验证，保留原目录为 .damaged-随机标识。修正 jpackage 主窗口属于子进程造成启动提示不消失的问题。
- 调整 → 更新与恢复 → 检查星枢更新。默认手动，可开启启动检查、包含测试版或跳过版本。读取 StarNexus 仓库最近 30 条 Release，支持 v数字.数字.数字 标签。Windows x64 确认下载后校验大小和 SHA256，按用户选择并排保存，打开目录由用户完全退出旧版再双击启动。无同名覆盖、自动执行或快捷方式替换。
- Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，依赖未变。修复检查函数重名和版本解析返回类型编译问题后 JVM 957 项通过，无跳过。模拟 2.5.0 经实际更新代码下载公开 2.5.1 至隔离目录，SHA256 与原发布一致，当前版本无误报。未执行下载物。
- 隔离离线验证目录版 3.62 秒、单文件独立目录首次 13.99 秒、缓存复用 3.17 秒、损坏恢复 6.34 秒（到窗口出现）。均响应并正常退出，启动提示已关闭，损坏样本保留。两包已核对图标。未证明启动速度提升。
- 本地未签名测试包 D:/Projects/StarNexus/build/windows/StarNexus-2.5.1-20261230-024817，单文件 SHA256 C8127A466885A9FFF02DF0E8A0EECBEEB38F9F11EC78D87C620D7E4A012F5C73。未覆盖已发布的 2.5.1。
- 下一步验证真实更高版本、测试版提示、代理及磁盘空间不足，评估冷启动耗时及旧缓存管理。回退需手动打开旧版，共用数据未做跨版本回退测试。

## 2026-12-29 第一百二十四批 | 第 09 项软件源、共享层和 Windows 交付 | 2.5.1（80）不变

- 无兼容包或加载成功但没有发布版本时，桌面详情提供多源搜索、替代品、沙盒和源码预检入口。仅匹配架构且大小有效的 HTTPS 便携 ZIP 提示本地解压。加载失败保留重试，不自动安装或执行源码。
- 将本地文件、代理异常和 AI 配置摘要移至 JVM 与 Android 共用的 jvmSharedMain，保留已有配置键。验证器通过注入读取文件摘要。
- Windows 11 x64，Temurin 21.0.13.1+2，Gradle 9.8.1，Kotlin 2.4.20，Compose 1.12.2。JVM 测试 954 项通过，沙盒模拟检查 19 项通过。未做真实第三方安装或联网端到端测试。
- 最终目录 D:/Projects/StarNexus/build/windows/StarNexus-2.5.1-20261229-082506。隔离离线启动至窗口响应，目录版 3.11 秒，仅含一个 EXE 的目录冷启动 11.89 秒、复用缓存 2.65 秒，均正常退出。两种启动器均能提取图标。
- SHA256SUMS.txt 记录单文件、目录版启动器和全目录清单 work/files.sha256 的 SHA256。单文件 199746048 字节，SHA256 为 3B5DA77120F2EA818BF2D04906B10C32B744E1261F78E5A8EA128430CD3E75EC。未签名、未发布。
- 按用户决定，Android 缺 SDK、Web 缺 Wasm 目标，分别列为后续专项。认证和翻译仍有 JVM 依赖。

## 2026-12-29 第一百二十三批 | 第 08 项品牌和使用引导 | 2.5.1（80）不变

桌面标题、发现页、应用信息与 Android 中英文显示名称统一为 StarNexus。登录页与应用信息复用翡翠星核，标题栏与托盘共用简化标志，托盘提供 16 至 64 像素六档。等待外观设置期间，完整模式播放最长 620 毫秒的时间线汇聚，轻量和关闭模式显示静态图标，设置就绪直接进入主页。保留上游署名、许可、旧目录和历史版本号。

英、简中、繁中区分本地收藏和 GitHub 星标，纠正繁中导入按钮，兼容含下划线的中文语言标签。反馈表单原先指向上游仓库和邮箱，现与项目页共用 StarNexus Issues 地址，邮件不预填收件人，诊断信息默认不附加。打开应用信息页链接失败时可复制网址。未提交反馈或邮件。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用第 109、115 批环境、依赖与锁文件、启动打包和数据恢复方式及第 117 批排除项。设置 STARNEXUS_WINDOW_TEST=1 和 STARNEXUS_SHEET_BENCH=1，执行 .\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3，日志 D:\DevEnv\KomiBuild\sn123b.log。首次托盘图标测试遇到抗锯齿边角透明度 1/255，调整容差后重跑，949 项通过，失败、错误、跳过均为 0。覆盖启动页渲染、通知点击、反馈草稿和历史加载。5 份 XML、三语各 51 条已索引记录共 153 份 JSON、Windows ICO 的 10 档尺寸及 git diff --check 已核对。

待核对实际浏览器和邮件客户端跳转、安装后任务栏及托盘显示。Android 原生图标、启动屏和自更新来源仍需复核，未构建 Android 或 Web。未升版、打包或推送。下一项为第 09 项软件源、跨平台和交付。

## 2026-12-29 第一百二十二批 | 第 07 项子窗口、主题与性能 | 2.5.1（80）不变

通知、装机队列、工具结果和表单共用有高度上限的列表，滚动条跟随设置，悬停或滚动时显示，离开后延迟 850 毫秒淡出。超过 10 个选项时改为按需绘制，保留禁用状态。轻量弹层跳过高光，关闭和纯黑主题使用不透明底色。托盘退出遇到后台任务时先唤回主窗，用主题弹层确认，取消不退出。托盘菜单支持上下、Home、End、Enter，保留 Esc。文件选择器仍沿用系统交互。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用第 109、115 批的环境、依赖锁定、启动打包与数据恢复方式和第 117 批排除项。设置 STARNEXUS_WINDOW_TEST=1、STARNEXUS_SHEET_BENCH=1，执行 .\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3，日志 D:\DevEnv\KomiBuild\sn122b.log。两轮通过，最终 945 项，失败、错误、跳过均为 0。git diff --check 及涉及源码行尾空格检查通过。未改依赖，未打包或推送。

100 条模拟结果在 12 组组合中均滚到最后一条。读数见重构计划第 122 批。需实机复查系统文件选择器、隐藏到托盘后带真实任务退出的焦点、全键盘导航和低端显卡长时间运行。下一项为第 08 项品牌和使用引导。

## 2026-12-29 第一百二十一批 | 第 06 项窗口与布局稳定性 | 2.5.1（80）不变

四角与侧边拖动合并同一轮鼠标事件中的尺寸请求，延后更新窗口，卸载时丢弃待处理请求。Windows 启动按屏幕工作区修正位置和尺寸，保留最大化状态，最小化期间不保存窗口尺寸。托盘唤回时将标题栏离屏的普通窗口移回主屏。

隔离 Compose 窗口四角各发送 32 次连续拖动，检查对角固定及最大化还原。分栏在 480 和 1280 宽度往返三轮，清除选择后铺满列表。模拟四档密度下两种卡片宽度、负坐标副屏和断开副屏，覆盖托盘恢复与后台退出策略。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 成功。日志 D:\DevEnv\KomiBuild\sn121c.log。第二轮登录测试遍历日志时遇到并发写入，改用线程安全集合并等待测试协程结束，最终 943 项通过，失败、错误、跳过均为 0。

待实机核对不同 DPI 显示器间拖动、长列表滚动与焦点、实际托盘菜单和带任务退出。下一项为第 07 项子窗口、主题与性能。

## 2026-12-29 第一百二十批 | 第 05 项下载、安装与更新恢复 | 2.5.1（80）不变

下载与续传检查磁盘、目录、文件可写性和 Windows 文件名。历史任务恢复按当前架构重新筛选，单项异常加入失败清单，取消继续向上传递。备份确认前展示大小和摘要前缀，复制后比对完整摘要，分块响应取消。完整恢复和设置恢复均禁止写入备份目录及其子目录。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。STARNEXUS_WINDOW_TEST=1，执行 .\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 成功。最终 937 项通过，失败、错误、跳过均为 0，日志 D:\DevEnv\KomiBuild\sn120b.log。

使用临时目录、未挂载盘符、只读分片、本机 HTTP 服务和模拟安装包。尚未实测传输中物理拔盘、目录 ACL 拒绝写入和桌面弹窗完整操作。未对个人软件执行纳管、安装或回退。下一项为第 06 项窗口与布局稳定性。 首轮 935 项通过，补充只读分片、离线盘符及预览后同大小替换测试后再次通过。

## 2026-12-29 第一百一十九批 | 2.5.1（80）不变 | 启动与 GitHub 登录

发现页优先读取当天缓存，后端请求等待 7 秒后回退，按平台保存最近一次非空在线首页 7 天。无缓存时保留原有镜像尝试，页面整体等待上限 20 秒。离线提示提供重试，切换平台清空上一平台内容。设备登录可在申请中或等待授权时取消。空令牌不再覆盖恢复的授权页，浏览器启动移出桌面 UI 线程，手动检查与后台共用单个轮询任务。直连轮询取消 HTTP 层自动重试，限流延长间隔，连续三次网络异常返回可重试错误。清理授权日志中的原始错误内容。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。feature/feed/data/build.gradle.kts 增加已有 Kotlin test 测试依赖，版本清单和锁文件未改。STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 通过。932 项，失败、错误、跳过均为零，含 8 项桌面登录及 3 项信息流回退测试。首次异常对象同一性断言失败，改为核对类型与消息。中途限流间隔测试读到旧值 1，重新编译授权模块后通过，最终日志 D:\DevEnv\KomiBuild\sn119d.log。三语 XML、git diff --check 通过。

以独立用户数据目录和仅含 localhost 的 JVM hosts 文件模拟断网。新数据冷启动约 2.92 秒、同目录重启约 2.35 秒出现星枢窗口，均响应且退出码 0。计时仅到窗口出现。批准、拒绝、过期、取消、限流、断网恢复与已有会话采用模拟数据，未操作真实账号。未打包或推送。

待验收：真实 GitHub 浏览器授权及登录后重启、跨日离线内容实机核对。下一项为第 05 项下载、安装与更新恢复。

## 2026-12-29 第一百一十八批 | 2.5.1（80）不变 | 内置 AI 接入与推理验证

「调整 → AI 与 Agent」分开显示模型获取和推理验证结果。列表可刷新，已有列表也可手填模型 ID。输入密钥防抖，切换地址取消旧请求，手动刷新失败保留已有列表。OpenRouter 支持无密钥查询公开列表。验证推理需预览地址、模型、固定提示词 Reply with OK. 及费用提示，再点击确认。可以取消等待，已送达服务商的请求仍可能计费。收到非空回复只表示推理链路可用，不验证解读质量。更换密钥、地址或模型时清除测试状态。测试不写入配置、不发送项目资料，正式解读沿用独立预览。Claude 原生地址使用 [Messages](https://platform.claude.com/docs/en/api/messages/create)，其他地址走兼容接口。推理禁用自动重定向。清除非当前端点密钥不再切换生效配置，密钥写入失败尝试恢复原配置。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2，依赖、锁文件、构建号不变。STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 通过。922 项，失败、错误和跳过均为零。含 18 项 AI 仓库测试和 1 项快速切换流程测试，覆盖迟到响应、清除、回读、密钥写入失败、Claude 请求与解析、限流、无效回复和手动触发。三语 XML 和差异空白检查通过。日志 D:\DevEnv\KomiBuild\sn118c.log。未使用真实密钥或产生付费推理，未打包、提交或推送。

下一项为第 04 项启动与 GitHub 登录。保留第 01 项在线翻译、第 02 项客户端实机流程及第 03 项各服务商真实推理和桌面布局验收。

## 2026-12-29 第一百一十七批 | 2.5.1（80）不变 | CLI、MCP 与本机 Agent

新增 [接入手册](docs/AGENT.md)、tools/starnexus.ps1、StarCli.kt 和 AgentBridge.kt。Windows 源码版提供 13 个命令和同名 MCP 工具。CLI 可独立查询公开 GitHub、Windows 清单及历史。桌面会话默认关闭，开启后共享预检和装机队列，支持确认、暂停、恢复、取消、脱敏记录和撤权。安装、更新、卸载、回退交给管理界面复核，禁止以交接状态冒充执行成功。AI 与 Agent 页生成 TOML 和 JSON，三语文案已补。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用第 109 批环境，依赖清单、锁文件与版本不变。STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 通过，917 项无失败、错误或跳过。构建日志 D:\DevEnv\KomiBuild\sn117d.log。GitHub 实测搜索返回 10 项，info 返回 octocat/Hello-World。独立 stdio 进程验证握手、诊断、关闭状态拒绝与非法参数。使用 composeApp/build 下独立 CODEX_HOME，已安装的 Codex CLI 0.180.0-alpha.5.1 app-server 发现 13 个工具。临时会话及模拟队列覆盖撤销、重连、拒绝、去重、暂停、恢复和取消。未改个人客户端配置，未安装软件、打包或推送。

待验收：真实客户端授权、受控下载与摘要回查、四类管理页交接、其他客户端兼容性、分发包入口。第 01 项在线翻译仍待复测。下一开发项为第 03 项内置 AI 助手。

## 2026-12-29 第一百一十六批 | 2.5.1（80）不变 | 翻译稳定性

仓库简介可手动重试。README、Markdown 与发布说明部分失败时保留原文，重试复用已有缓存。请求单次限时 12 秒，IO 异常重试一次，仅按已启用服务回退，手动重试可提前探测暂停中的服务。中文目标保留地区差异。翻译卡展开“翻译服务”可查看最近请求状态、缓存段数，二次确认清除译文缓存。清除仅匹配缓存目录内的哈希文本文件。未新增服务或启用 AI 转发。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2，版本、依赖和锁文件未变。首次构建期间提取分段函数，测试编译未识别新函数。改动完成后重新运行两次通过。STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 成功，913 项无失败、错误或跳过，含翻译管线 10 项和语言 3 项。三语 XML 解析和差异空白检查通过。Google 合成短句探测 8 秒连接超时，未确认线上新译文。未打包或推送。

下一步复测未缓存译文、简繁切换、关闭后重启及断网恢复。第 02 项尚未开始。

## 2026-12-28 第一百一十五批 | 2.5.1（80）→ 2.5.1（80） | 九项计划整理

将已有待办归入[九项执行计划](docs/REFACTOR_PLAN.md)，补充已有基础、验收条件和优先顺序，更新[交接入口](HANDOFF.md)。先完成翻译稳定性，再接入 CLI、MCP 和外部 Agent。历史批次保留。翻译服务曾返回验证页和 404，未缓存内容在线恢复仍待验证。

Windows 11 x64，沿用 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。仅修改文档，依赖和版本配置未改。核对九项编号、三份文档批次、版本配置和差异空白。未运行应用测试，未新增功能验收结论。

## 2026-12-28 第一百一十四批 | 2.5.1（80）不变 | 手动升版和历史汇总

按用户要求修改项目 AGENTS.md，仅在用户明确要求时升版并汇总三语更新。日常只记开发日志和交接。更新历史页将构建 53–58、59–62、63–65、66–68、69–70、79–80 按组汇总，同类内容去重。原始版本、资源、发布索引和新版本提示不变。未来发布独立展示。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2，沿用 tools\StartStarNexus.ps1 环境、依赖、备份与打包方式。STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath :composeApp:jvmTest --offline --max-workers=3 成功，应用模块 9 项通过，无失败、错误或跳过。下一步复查历史页三语排版。未打包或推送。

## 2026-12-28 第一百一十三批 | 2.5.0（79）→ 2.5.1（80） | 桌面调整页分类

左栏直接进入语言与翻译、下载目录、AI 与 Agent 和反馈；网络与软件源、隐私与缓存分别归组。18 项工具按用途分六组，搜索覆盖分类、原名与常用词。切换分类回到内容顶部，Windows 缓存名称改为应用缓存。GitHub 登录保留在个人资料。三语资源及更新记录已同步。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 tools\StartStarNexus.ps1 的 D:\DevEnv\KomiBuild 环境和原备份打包流程，gradle/libs.versions.toml 仅升版本，依赖及锁文件不变。STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 通过 908 项，失败、错误、跳过均为零。核对 18 个工具标识互不重复且都有回调，三语 XML、80.json 和 git diff --check 通过。桌面快捷方式重启后窗口响应。下一步实机逐项复查搜索、返回和高缩放长文案。未打包或推送。

## 2026-12-28 第一百一十二批 | 2.4.9（78）→ 2.5.0（79） | AI 下拉菜单对齐

按十进制进位，本版仅调整 AI 设置，Agent 完整接入仍待开发。表单居中限宽 720 dp，服务商、地址和模型菜单按实际控件宽度展开，当前项置顶勾选，长列表固定搜索框。首次交互测试发现动态列表无法提供菜单要求的固有尺寸，改为按数量明确高度，最多六行。320 和 660 两种宽度、500 项列表右侧点击均通过。下一步手测跨屏 DPI、深色模式及键盘导航。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 tools\StartStarNexus.ps1 的 D:\DevEnv\KomiBuild 环境，STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:desktopLaunchClasspath jvmTest --offline --max-workers=3 成功，908 项通过，无失败、错误或跳过。三语资源、79.json 和差异检查通过，桌面快捷方式重启后窗口响应。gradle/libs.versions.toml 仅升版本，依赖、锁文件、备份恢复和打包流程不变。未打包或推送。

## 2026-12-28 第一百一十一批 | 2.4.8（77）→ 2.4.9（78） | AI 服务商和模型选择

调整 → 连接 → AI 与 Agent 新增 11 个预设及自定义兼容地址。密钥输入停顿后自动查询模型，支持搜索、刷新、手填、接口独立保存及历史配置回读。仅查询列表，未验证推理。沿用加密存储，备份恢复沿用既有本机流程，不导出凭证。Windows 外部 Agent 检测 PATH 中的 codex、claude、opencode、openclaw EXE，仅点击后执行版本检查。未接通授权、MCP 或任务执行。

Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。按 tools\StartStarNexus.ps1 设置环境，STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=3 成功，907 项通过，未失败或跳过。模拟验证密钥隔离、切换回读、列表去重、异常响应和限流。三语 XML、78.json 校验通过，桌面快捷方式启动窗口响应。沿用第 109 批构建和打包流程，gradle/libs.versions.toml 只升版本，锁文件不变。未使用真实密钥、未打包或推送。下一步逐家验证列表与推理能力，复查快速切换、长列表和外部 Agent 授权。部分端点可能不提供兼容列表。

## 2026-12-28 第一百一十批 | 2.4.7（76）→ 2.4.8（77） | 卡片翻译缓存

备用列表变化导致旧缓存失配。保留旧整组缓存读取，按启用顺序复用单服务缓存，新译文按实际服务保存。未配置密钥的异常不再覆盖上游请求错误。54 项测试全部通过，禁用网络回调后 Codex、Tailwind CSS、yt-dlp 三条简介均命中中文。桌面启动成功，运行副本与构建 JAR 哈希一致。独立探测 Google 返回验证页、默认 LibreTranslate 地址返回 404，未改变服务配置，未验收未缓存新内容在线翻译及界面。下一步在服务恢复后复测新简介。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用第 109 批启动环境和备份打包步骤，gradle/libs.versions.toml 仅升版本，锁文件不变。按 tools\StartStarNexus.ps1 设置 D:\DevEnv\KomiBuild 环境，测试进程 STARNEXUS_WINDOW_TEST=1，运行 .\gradlew.bat :feature:details:data:jvmTest :core:presentation:jvmTest :feature:details:presentation:jvmTest :composeApp:desktopLaunchClasspath --offline --max-workers=3。退出后可备份 %LOCALAPPDATA%\GithubStore\translations-v1 并原位恢复。

## 2026-12-28 第一百零九批 | 2.4.6（75）→ 2.4.7（76） | 快捷方式单实例唤醒

原脚本重复启动竞争 star-source.log 并弹出记事本。旧实例同时报 NoClassDefFoundError，获用户确认后仅结束 PID 30600。新入口先发本机 47632 唤醒消息，互斥量保护启动期，取消最小化、显示窗口并请求前置，错误只记日志。运行时复制项目 JAR，避免编译时替换。桌面与核心 JVM 测试通过。桌面快捷方式启动后窗口响应，再执行两次退出码均为 0、PID 14792 不变、构建日志未重写、未打开记事本。唤醒 ACK 通过，171 条类路径不再引用项目构建目录。尚未手动验证隐藏到托盘再恢复和前台焦点。未打包。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2，无新增依赖，gradle/libs.versions.toml 仅升版本，锁文件和数据备份沿用前批。D:\Projects\StarNexus 下 tools\StartStarNexus.vbs 调用 tools\StartStarNexus.ps1。本机 Windows PowerShell 默认 Restricted，初次未执行，现仅该进程指定 RemoteSigned，系统策略未改。脚本设置 JAVA_HOME、GRADLE_USER_HOME、ANDROID_USER_HOME、TEMP、TMP 后运行 .\gradlew.bat :composeApp:desktopLaunchClasspath --offline --max-workers=3。D:\DevEnv\KomiBuild\StarNexusRuntime 是独立运行副本，日志见其 session.log 和上一级 star-source.log、star-launch.log。验证进程设置 STARNEXUS_WINDOW_TEST=1 后执行 .\gradlew.bat :core:domain:jvmTest :composeApp:jvmTest --offline --max-workers=3。桌面入口仍为 StarNexus.lnk。

## 2026-12-28 第一百零八批 | 2.4.5（74）→ 2.4.6（75） | Windows 托盘中文菜单

原 AWT PopupMenu 中文显示为方框。改用 Swing 自绘圆角浮窗，优先微软雅黑并按实际标签检查字形，跟随深浅色、强调色及玻璃透明度，保留打开、恢复询问与退出。支持失焦及 Esc 关闭，按当前屏幕可用区定位。首轮测试因多余 Unit 表达式触发 -Werror，移除后复测 412 项通过，失败、错误和跳过均为零。已检查深浅两版离屏 PNG、字形、文字宽度、点击回调和副屏边界。下一步完全退出后重开星枢，实测 Windows 托盘右键、失焦、混合缩放及三项操作。未打包。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用第 105 批 D:\DevEnv\KomiBuild 环境、桌面入口及第 104 批打包备份说明，gradle/libs.versions.toml 仅升项目版本，锁文件和用户数据不变。D:\Projects\StarNexus 下测试进程设置 STARNEXUS_WINDOW_TEST=1，STARNEXUS_TRAY_PREVIEW 指向 D:\DevEnv\KomiBuild 可生成 tray-108-false.png 和 tray-108-true.png。执行 .\gradlew.bat :core:domain:jvmTest :composeApp:jvmTest --offline --max-workers=3。

## 2026-12-28 第一百零七批 | 2.4.4（73）→ 2.4.5（74） | Windows 关闭窗口选择

原先空闲时关闭即退出。托盘安装成功后，关闭窗口显示 420 dp 宽度上限的居中主题弹窗，可最小化到托盘或直接退出。默认不记忆，勾选后保存操作，取消不写入。托盘菜单可恢复关闭询问。显式退出绕过偏好，有下载或安装任务时保留保护确认。Windows 桌面与核心领域共 410 项测试通过，无失败、错误或跳过，包含勾选框与文字点击、记忆策略及托盘不可用分支。英简繁 XML 解析和新增键核对通过。下一步实机复测窗口关闭、托盘还原、跨启动记忆与有任务退出，未打包。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。依赖版本清单 gradle/libs.versions.toml，锁文件未改，无新增依赖。沿用第 105 批 D:\DevEnv\KomiBuild 环境和桌面入口、第 104 批打包步骤。在 D:\Projects\StarNexus 仅为测试进程设置 STARNEXUS_WINDOW_TEST=1，运行 .\gradlew.bat :core:domain:jvmTest :composeApp:jvmTest --offline --max-workers=3。退出后备份 %APPDATA%\Komi-Store\window-close.txt，恢复至原处。TRAY 表示隐藏，EXIT 表示退出，ASK 或文件缺失表示询问。

## 2026-12-28 第一百零六批 | 2.4.3（72）→ 2.4.4（73） | 关于与更新页按需翻译

原关于页依赖外部传入语种，更新页仅手动处理第一条。两页现跟随卡片翻译开关与语种，进入并取得正文后发起请求。明确指定的语种优先，中文区分简繁。正文首个请求期间暂停排队卡片，不中断在途请求。更新先处理首条非空说明，显示译文后历史版本按列表加载，最多并行两项。切换语言或取消会停止旧任务。原详情预览独立自动翻译设置不变。桌面编译和三模块 JVM 测试通过，52 项无失败、错误或跳过。未连接真实翻译服务，截图中的服务失败原因未复现。下一步用 RustDesk 核对两页、历史版本、断网重试和原文切换。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。依赖及锁文件未变，版本见 gradle/libs.versions.toml。沿用第 105 批 D:\DevEnv\KomiBuild 环境及桌面入口、第 104 批备份与打包说明。仅在验证进程设置 STARNEXUS_WINDOW_TEST=1，运行 .\gradlew.bat :core:presentation:jvmTest :feature:details:presentation:jvmTest :feature:details:data:jvmTest :composeApp:compileKotlinJvm --offline --max-workers=3。未打包、提交或推送。

## 2026-12-28 第一百零五批 | 2.4.2（71）→ 2.4.3（72） | Windows 启动与图标

原快捷方式直接运行 cmd，主窗口和托盘仍读取旧图标。桌面 StarNexus.lnk 改用 wscript.exe //Nologo 调用 tools\StartStarNexus.vbs，隐藏命令行，保留离线 Gradle 启动和日志。窗口与托盘使用翡翠星光 v2 的 256 像素 PNG，Windows 打包配置使用同源 ICO。:composeApp:jvmJar 构建通过，核对 JAR 资源、ICO 哈希和快捷方式。替换为短命令的独立启动测试中 cmd 主窗口句柄为 0，退出码 0。未重启用户实例，未打包。下一步完全退出星枢后双击桌面入口，核对任务栏和托盘。

Windows 11 x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2，依赖清单 gradle/libs.versions.toml，锁文件与打包流程沿用第 104 批。使用系统 Windows Script Host 和 VBScript。按 tools\StartStarNexus.vbs 设置 D:\DevEnv\KomiBuild 下的进程环境，在 D:\Projects\StarNexus 运行 .\gradlew.bat :composeApp:jvmJar --offline --max-workers=3 验证，双击快捷方式运行 :composeApp:run。失败查看 D:\DevEnv\KomiBuild\star-source.log。需恢复原入口时将 D:\DevEnv\KomiBuild\StarNexus-before-105.lnk 复制到桌面并命名为 StarNexus.lnk。用户数据路径及备份方式未变。

## 2026-12-28 简化内置 AI 接入计划 | 2.4.2（71）版本不变

将服务商与地址联动、输入密钥后自动获取模型、搜索与刷新、失败回退、密钥隔离和外部 Agent 连接列入 P1。仅修改文档，未调用真实接口或运行构建测试。 详见[重构计划](docs/REFACTOR_PLAN.md)。沿用第 104 批环境、依赖及交付步骤。

## 2026-12-28 计划整理 | 2.4.2（71）版本不变

已在[重构计划](docs/REFACTOR_PLAN.md)顶部汇总既有能力、实机待验收项、Agent 接入、品牌与跨平台待办。建议保留一键 AI 解读，暂缓独立聊天助手。CLI、MCP 和权限页面尚未实现。下一步按 P0 复测，再从只读 CLI 开始。仅更新文档，核对本地桌面入口、AI 仓库接口及文档链接，未运行构建或测试。Windows 11 x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2 和构建、打包、备份方式沿用第 104 批。

## 2026-12-28 功能第一百零四批 | 2.4.1（70）→ 2.4.2（71） | Windows 按项目保存下载

- 调整 → 应用支持选择、打开和恢复下载目录，按次询问默认关闭。新下载在所选目录下按项目名称建子目录，默认使用 %USERPROFILE%\Downloads\StarNexus Downloads。普通下载、装机队列和纳管更新接入，保留原文件命名。选择取消时普通任务暂停。旧 Komi Store Downloads 内容不迁移；按存档查找，已有部分文件沿用原位置。清缓存不再递归删除用户下载目录，Windows 不在自选目录按后缀扫除孤立临时文件，可能保留旧残片。
- 备份与恢复时退出程序，保留下载文件及 %LOCALAPPDATA%\GithubStore\download-folders.properties，其中记录根目录、询问偏好与文件路径。恢复到相同路径，更换电脑后重新选择可用目录。该本机文件不提交。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml 和既有锁文件、打包步骤，未新增依赖。测试进程设置 STARNEXUS_WINDOW_TEST=1 运行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=3，895 项通过，失败、错误、跳过均为零。临时目录与本机 HTTP 测试覆盖项目落盘、重新加载、取消与续传、保护用户文件。三语 XML、更新 JSON 和 git diff --check 通过。桌面 StarNexus.lnk 执行 .\gradlew.bat :composeApp:run --offline --max-workers=3 后窗口响应。下一步手测真实系统目录选择器、移动磁盘及联网下载。未安装、打包、提交或推送。

## 2026-12-28 本机桌面启动配置 | 2.4.1（70）版本不变

同日更新：桌面快捷方式已改名为 StarNexus.lnk，采用用户选定的翡翠星光图标 D:\DevEnv\KomiBuild\StarNexus-Emerald.ico。已解码检查图标并回读核对启动目标、参数、目录和窗口模式不变，未重复启动。程序内图标及版本未改。 随后换用同目录的 StarNexus-Emerald-v2.ico 精修版，逐帧解码核对 10 种尺寸并确认快捷方式启动参数不变，原图标保留。

Windows 11 x64 桌面新增“星枢（源码启动）.lnk”，工作目录 D:\Projects\StarNexus，图标 D:\DevEnv\KomiBuild\StarNexus-Source.ico。快捷方式用 cmd /d /c 在子进程设置 JAVA_HOME、GRADLE_USER_HOME、ANDROID_USER_HOME、TEMP、TMP，分别指向该工具目录的 jdk-21.0.13.1+2、gradle、android-user、tmp、tmp，再运行 gradlew.bat :composeApp:run --offline --max-workers=3，日志 star-source.log。沿用 Gradle 9.8.1、既有依赖和缓存，未改源码、打包及数据。已通过快捷方式启动并确认窗口响应。更换电脑需重建快捷方式和预备离线依赖。

## 2026-12-27 功能第一百零三批 | 2.4.0（69）→ 2.4.1（70） | 简介翻译默认开启

- 未设置 translate_summaries 时默认开启，保留手动关闭的选择。读取偏好前不发起翻译，备用服务仍需主动选择。已同步三语更新记录。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 JAVA_HOME、GRADLE_USER_HOME 和 gradle/libs.versions.toml，依赖、锁文件、打包与备份恢复步骤不变。测试进程 STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=3 成功，893 项通过，无失败、错误或跳过。三语 JSON 解析通过。.\gradlew.bat :composeApp:run --offline --max-workers=3 正常结束。下一步实测新用户默认值、已关闭用户重启和在线翻译效果。未打包、提交或推送。

## 2026-12-27 功能第一百零二批 | 2.3.9（68）→ 2.4.0（69） | 仓库简介跟随界面语言

- 在调整 → 连接中增加“翻译仓库简介”，默认关闭以避免自动发送简介。开启后发现、排行、分类、搜索、收藏、开发者仓库和详情共用翻译服务。跟随系统或选定界面语言，区分简繁。原文先显示，短暂停留后最多三项并发，详情可切回原文或失败重试。README 和发布说明沿用各自自动翻译设置。
- 共享分段流程按原文、语言和服务顺序匹配缓存。桌面在应用下载缓存的同级 translations-v1 保存明文译文，最多约 1024 项，纳入清缓存，不需要备份。I/O 异常同服务重试一次，随后仅向用户开启的备用服务按开启顺序转发失败段。连续三次失败暂停 30 秒，后续请求再试。保留原文。新增三语界面和更新记录。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml，依赖、锁文件、打包与原数据备份恢复步骤不变。测试进程 STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=3 成功，893 项通过，无失败、错误或跳过。模拟服务覆盖重试、暂停、取消、跨实例缓存和语言隔离，Compose 场景覆盖简繁切换和关闭。三语 XML、JSON 解析通过。.\gradlew.bat :composeApp:run --offline --max-workers=3 主窗口响应。
- 下一步在用户开启后验收真实服务可达性、混排简介质量与代理断网恢复。未实测外部翻译和 Android，未新增 AI 或离线模型，未打包、提交或推送。

## 2026-12-27 功能第一百零一批 | 2.3.8（67）→ 2.3.9（68） | 桌面 GitHub 浏览器登录

- 原网页注册接口返回 HTTP 502 backend_register_failed。桌面登录及重试改为直接请求 GitHub 设备授权，15 秒获取超时，显示设备码并自动调用默认浏览器打开 GitHub 官方页面，按返回间隔轮询，无需本地协议回调。保留手动设备码及令牌入口。避免重复点击、自动覆盖剪贴板和记录设备码前缀。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml、依赖、锁文件、打包及备份恢复流程。继续使用现有 OAuth 客户端配置及设备流程 repo 权限，若要独立品牌需在 local.properties 配置已启用设备授权的 GITHUB_CLIENT_ID 后重建。
- GitHub 设备接口独立连通性探测成功，未授权。自动审批拦截包含在线轮询测试的组合命令，改用模拟仓库与浏览器验证主按钮、重复点击及直接轮询。STARNEXUS_WINDOW_TEST=1 下 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=3 通过，887 项，失败、错误、跳过均为 0。三份 68.json 读回通过。 .\gradlew.bat :composeApp:run --offline --max-workers=3 启动响应正常。
- 下一步由用户在官方页面核对应用名称、设备码与权限，实测批准、拒绝和重启后登录状态。尚未验证真实账号完整授权流程。

## 2026-12-27 功能第一百批 | 2.3.7（66）→ 2.3.8（67） | 下载队列与桌面工具统一弹层

- 装机下载队列改用通知中心同款 ToolSheets。空状态按内容收起，任务卡片订阅下载状态，提供进度和相应操作。移除前确认，操作前复核任务 ID、状态、来源和绑定。进入安装复查前释放弹层。恢复记录沿用文件复核和兼容性检查。
- DesktopForms 将工具原有表单数据映射为 Compose 输入、选择、预览和确认控件，DesktopProgress 统一进度弹层。覆盖装机、收藏、便携应用、更新、备份、运行库、WinGet、来源检查、Windows 应用绑定等。外部系统文件选择器保持原生，主窗口隐藏时从托盘退出保留独立确认。关闭选项弹层返回取消，保留原操作序号。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。composeApp/build.gradle.kts 增加 jvmTest 的 kotlin("test")，复用项目版本，应用运行依赖及锁文件未变。JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml、打包和备份恢复流程沿用下文。
- 测试进程设置 STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=2 通过，886 项，失败、错误、跳过均为 0。新增空队列与卡片按钮、单选与多选、确认结果映射三项测试。三份 67.json 读回通过。 .\gradlew.bat :composeApp:run --offline --max-workers=2 已启动，窗口响应正常。
- 未操作真实安装包、移除任务或恢复用户备份。下一步逐窗复查长列表、输入焦点、缩放、后台任务切换及托盘隐藏时的退出确认。

## 2026-12-27 功能第九十九批 | 2.3.6（65）→ 2.3.7（66） | Windows 一体化标题栏

- Windows 取消文件、前往、帮助三个文字菜单。左侧星标菜单保留应用信息、调整、收藏、最近浏览和退出。中心显示品牌和本地化名称，窄窗让出按钮空间。右侧新增搜索、装机下载队列、带未读数量的通知按钮，保留拖动、双击及原窗口控制。桌面工具留在调整，反馈、许可和隐私可从应用信息进入。非 Windows 沿用原菜单。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml、锁文件及下文打包与备份恢复流程。未引入依赖。
- 首次构建因下载回调冗余表达式被 -Werror 拒绝，改用原下载队列命令。重跑时测试临时结果文件缺失，待构建结束后降低并发。STARNEXUS_WINDOW_TEST=1 下 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=2 通过，883 项，失败、错误、跳过均为 0。三份 66.json 读回成功。独立 Swing 检查浅色、深色和 480～1440 宽度下的布局、三个快捷按钮回调与未读数。 .\gradlew.bat :composeApp:run --offline --max-workers=4 启动正常。
- 下一步实机核对星标菜单点击、搜索跳转、托盘恢复、跨屏高 DPI 和弹层焦点。未在主窗口逐项点击验收。

## 2026-12-27 功能第九十八批 | 2.3.5（64）→ 2.3.6（65） | 详情栏与导航边距

- 崩溃日志定位到 DesktopSidebar.kt:372。选中动画回弹产生负 padding，现采用临界阻尼并将起始边距限制在 0～4 dp。
- Windows 调整 → 外观与显示 → 右侧详情栏新增选中展开（默认）、常开、关闭。原仓库布局仍控制列表和网格。自动模式无选择时使用全宽，返回后收起，分栏按比例调整并给卡片区保留至少 580 dp。内容区不足 1190 dp 时单页导航。偏好保存在应用数据目录 glass-mode.txt 同级的 detail-pane.txt，退出后可随设置备份恢复，缺省自动模式。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2，JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml、依赖、锁文件及打包方法沿用下文。
- 首次编译发现嵌套布局访问 maxWidth 的作用域错误，已改用外层测量值。测试进程 STARNEXUS_WINDOW_TEST=1，.\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 通过，883 项，失败、错误、跳过均为 0。新增四个 Compose 测试覆盖自动展开和收起、常开、关闭、窄窗。三份 65.json 读回成功。 .\gradlew.bat :composeApp:run --offline --max-workers=4 已启动，星枢窗口响应正常。
- 下一步实机验证快速切换侧栏、设置重启保留、跨分栏阈值缩放与滚动位置，尚未人工逐项验收。

## 2026-12-27 功能第九十七批 | 2.3.4（63）→ 2.3.5（64） | 修复底角缩放重绘崩溃

- 2.3.4 的 BottomResizeHandles 在指针回调中同步调用 DesktopApp.kt:555 的 validate，触发 SkiaLayer.reshape 和 Direct3DRedrawer.renderImmediately，导致 Reentry into ignoringRedrawRequests。移除强制同步布局，底角拖动通过 EventQueue.invokeLater 合并到下一轮事件，丢弃已销毁窗口的请求，跳过无原生坐标的合成移动。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml、依赖锁定、打包和备份恢复沿用下文。测试进程设置 STARNEXUS_WINDOW_TEST=1 以启用独立 ComposeWindow 测试，需要桌面会话。
- .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 通过，879 项，失败、错误、跳过均为 0。离屏场景每角 40 次移动合并为一次更新，验证释放后取消排队请求。独立真实窗口向左右下角各分发 32 次模拟拖动后校验布局，专项与全量各通过一次。三份 64.json 读回正常。 .\gradlew.bat :composeApp:run --offline --max-workers=4 已启动，窗口响应正常。
- 测试使用程序分发事件，尚未验证物理鼠标在完整应用中持续拖动、跨屏切换 DPI。下一步复查长时间连续拖动及最大化往返。

## 2026-12-27 功能第九十六批 | 2.3.3（62）→ 2.3.4（63） | 左右下角双轴拖动

- 上批 Swing 模拟未覆盖 Compose 内容区，用户反馈两个下角仍不能斜拖。Windows 普通窗口在 Compose 左右下角各设 26 dp 拖动区，按起点和屏幕位移更新宽高。Swing 层让出这两个角，关闭内置拖动区，保留上角及边缘处理。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。首次编译因 WindowDecoration 实验 API 需显式启用而失败，已启用。离屏测试初次缺少 Skiko 本地库，在 core/presentation/build.gradle.kts 的 jvmTest 复用应用已有 compose.desktop.currentOs 运行时，未改变应用依赖或锁文件。JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml、打包与备份恢复沿用下文。
- .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 成功，877 项，失败、错误、跳过均为 0。新增 ImageComposeScene 测试，在两个下角分别模拟按下、移动和松开，核对 1000×800 → 1050×830 和固定对角。三份 63.json 读回成功。 .\gradlew.bat :composeApp:run --offline --max-workers=4 已启动，普通窗口响应正常。
- 离屏测试不覆盖实际系统鼠标分发。下一步实机核对底角持续斜拖、跨屏缩放、最大化还原与四边回归。

## 2026-12-27 功能第九十五批 | 2.3.2（61）→ 2.3.3（62） | 四角斜向拖动

- 上批仅测尺寸计算，用户反馈对角拖动仍无效。扩大圆角内侧斜向命中范围，主窗口按事件来源统一换算菜单、玻璃层和画布坐标，窗口销毁时解除监听。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml、锁文件、打包及备份恢复按下文，未改依赖。
- .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 通过，876 项，失败、错误、跳过均为 0。新增 JFrame 菜单和 Canvas 四角模拟按下、拖动、释放及释放后停止的事件测试。三份 62.json 均读回。 .\gradlew.bat :composeApp:run --offline --max-workers=4 启动，窗口响应正常。
- 尚未用真实鼠标验证运行中的 Skia 画布。下一步在普通窗口核对四角光标和双轴变化、跨屏缩放及关闭按钮。

## 2026-12-27 功能第九十四批 | 2.3.1（60）→ 2.3.2（61） | 修复 Windows 窗口拖动缩放

- 自绘窗口补齐外圈四边与四角缩放。用 Swing 逻辑坐标计算相对按下点的位移，固定对边，最小 480×600，最大化时禁用。仅外圈接收拖动，内部交给菜单和 Compose。
- 普通窗口尺寸与最大化状态分开保存。旧记录同时保存 Maximized 和整屏尺寸，可能导致还原后看不出变化。首次识别这种记录时以普通窗口打开。此修复占用 2.3.2，启动及离线容错顺延。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml，依赖、锁文件、打包、备份恢复步骤沿用下文。窗口状态仍在 %APPDATA%\Komi-Store\window-state.json。
- .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 成功，875 项，失败、错误、跳过均为 0。新增八方向命中与位移、最小尺寸锚点测试。三份 61.json 读回成功。.\gradlew.bat :composeApp:run --offline --max-workers=4 启动正常，窗口状态从最大化 2560×1440 变为普通 1280×840。
- 桌面自动化工具工作目录失效（错误 267），未实测鼠标拖动。下一步复查各边角、菜单、滚动条、跨屏 DPI 和最大化往返。

## 2026-12-27 功能第九十三批 | 2.3.0（59）→ 2.3.1（60） | Windows 通知中心与异常反馈

- 文件 → 通知中心。菜单显示未读计数，普通结果浮动提示 5 秒，可点击进入。进度与通知分开，保留本次运行最近 100 条，打开标记已读，清空仅影响通知。装机下载队列入口沿用原有范围。初始下载快照及重复状态不触发提醒，交给 Windows 不视为安装成功。
- 多源搜索在结果页重试失败来源，保留成功来源与已加载页。同步、更新备份接入结果通知，保留路径展示、部分写入警告与操作确认。历史不保存搜索词、备份路径或原始异常。新增英文、简繁中文资源和 60 号更新说明。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1。沿用 JAVA_HOME、GRADLE_USER_HOME 和 gradle/libs.versions.toml，依赖、锁文件、打包与备份恢复步骤未变，详见下文。
- .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 成功，873 项，失败、错误、跳过均为 0。新增历史容量与已读、状态去重与重试、失败页定向重试 3 项测试。三份 JSON 读回成功。.\gradlew.bat :composeApp:run --offline --max-workers=4 启动，星枢窗口响应正常。开发启动未解析 EXE 路径，跳过深链注册。
- 未逐项验收浮层点击、托盘恢复、实际断网和备份换机写入。下一步核对高缩放与深浅色显示、批量下载期间的通知和焦点，再处理启动超时与离线缓存。未安装、卸载或回退个人软件。

## 2026-12-27 功能第九十二批 | 2.2.9（58）→ 2.3.0（59） | 桌面导航与主题弹层

- 调整页支持搜索桌面工具、折叠分类和空结果提示。更新标题栏高光、顶层菜单悬停、侧栏选中反馈、经典卡片分隔线与菜单边框。桌面滚动条空闲淡出。
- 13 个工具的 41 处提示接入共用弹层，迁移背景图片设置、安装复查、发布者记录、沙盒提示、全局热键、同步与换机及发布证据相关交互。保留系统文件选择和敏感操作确认。登记 59 号更新内容并读回英语、简繁中文 JSON。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1。沿用 JAVA_HOME、GRADLE_USER_HOME 和 gradle/libs.versions.toml，依赖、锁文件、打包及备份恢复步骤沿用下文。
- 关闭旧实例后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 成功，JVM 报告 870 项，失败、错误和跳过均为 0。执行 .\gradlew.bat :composeApp:run --offline --max-workers=4，星枢窗口响应正常。开发启动未解析 EXE 路径，跳过深链注册。
- 界面自动化工作目录不可用，未逐窗验收。下一步核对深浅色、高缩放、键盘菜单、选图返回、取消及焦点恢复，再处理下载队列等剩余 Swing 窗口。未实测安装、卸载或删除记录。

## 2026-12-27 功能第九十一批 | 2.2.8（57）→ 2.2.9（58） | 星枢应用信息与更新历史

更新内容保留卡片与分类，KnownWhatsNewVersionCodes 从上游 15–23 改为本项目 24–58，补录 1.9.5、1.9.6 和简繁中文摘要，后续发布同步维护索引与三语资源。应用信息改为星枢星形标记、项目简介、GitHub Issues、源码和在线服务说明，保留上游署名与许可。在线服务说明不代替正式隐私政策。卡片 Read、New 已本地化。仓库自动翻译范围仍是 README 和发行说明，现有 30 分钟内存缓存之外，连接超时对当前分段在同一服务重试一次。仓库简介仍显示原文，未增加第三方传输。

Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml，依赖和锁文件、打包、数据备份恢复方式未改。关闭旧实例后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，870 项通过，无失败、错误或跳过。105 份 JSON 编号和非空内容校验通过。执行 .\gradlew.bat :composeApp:run --offline --max-workers=4 主窗口响应。下一步实测语言切换、历史卡片、反馈跳转和断网重试，评估独立的简介翻译授权开关。未打包。

## 2026-12-27 功能第九十批 | 2.2.7（56）→ 2.2.8（57） | Classic 深色主题

侧栏在留白前铺设主题底色，深色渐变改用不透明中性色。统一深色表面、主次文字、分割线、列表卡片、选中项及 Windows 菜单与弹窗色调。降低光晕与壁纸强度，AMOLED 纯黑底跳过壁纸与光晕。Classic 预览跟随深浅主题。保留已选强调色及默认值，未强制切换蓝色。

Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml，依赖和锁文件、打包、备份恢复方式均未变。关闭旧实例后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，870 项通过，无失败、错误或跳过。新增两项测试检查中性色、主次文字对比、强调色区分和 AMOLED 底色。57.json 读回及差异检查通过。执行 .\gradlew.bat :composeApp:run --offline --max-workers=4，主窗口响应。未逐屏验收，下一步对比深浅模式、系统切换、壁纸和三档玻璃下的侧栏边缘与弹窗，检查高 DPI 和重启回读。未打包。

## 2026-12-27 功能第八十九批 | 2.2.6（55）→ 2.2.7（56） | 三个桌面工具迁入 Compose

复用 KomiSheet，将多源聚合搜索、运行依赖检测、开源替代品中心的首屏迁入主题弹层。覆盖搜索源、可取消进度、结果多选、GitLab 预览、清单写入前确认、运行库核对、替代品过滤与 AI 发送确认和结果。两个入口继续共用业务函数。弹层按顺序显示，取消返回值为 0。部分错误提示、外部链接确认和安装审核仍使用原有窗口。未改用户数据格式、备份恢复、启动与打包配置。

Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 JAVA_HOME 和 GRADLE_USER_HOME，gradle/libs.versions.toml 仅更新版本，无新增依赖或锁文件改动。关闭旧实例后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，868 项通过，无失败、错误或跳过。composeApp 无 JVM 测试用例。执行 .\gradlew.bat :composeApp:run --offline --max-workers=4 主窗口响应。未实测全部弹层、真实发送或安装。下一步从调整左列和文件菜单验证选择状态、取消、焦点及深色高 DPI，再迁移剩余队列与确认窗口。未打包。

### 2026-12-27 文档补记 | 2.2.7（56）版本不变

根据深色模式截图，将导航白边、背景偏色、玻璃层次、文字对比和主题联动加入[重构计划](docs/REFACTOR_PLAN.md)，同步交接优先级。仅更新文档，未修改程序或依赖，未执行界面验收。

## 2026-12-27 功能第八十八批 | 2.2.5（54）→ 2.2.6（55） | Windows 桌面与弹窗

合并标题及菜单，常规窗口与侧栏 14 像素逻辑圆角，最大化贴边，监听窗口状态切换单框和还原双框。移除顶部硬描边，悬停显示按钮底色。调整左列直达 18 项工具，保留顶部快捷入口。外观与显示共用玻璃档位及 PNG/JPEG 背景设置。更新经典卡片、按钮、输入、提示、表单、进度和队列窗口。自绘渐变与主题色，不具备系统级背景折射。退出后备份应用数据目录 wallpaper.properties、glass-mode.txt 及原图，在相同路径恢复，换机可重新选图。

Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 gradle/libs.versions.toml、锁文件、打包及数据恢复流程。关闭旧实例后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，868 项通过。三语 XML、55.json、18 项映射、git diff --check 通过。.\gradlew.bat :composeApp:run --offline --max-workers=4 已启动。电脑操作辅助进程因目录无效未能截图，公告请求超时。下一步实测最大化还原、缩放、键盘、各类模态窗、背景性能及深色主题；未验收全部窗口，未打包。

## 2026-12-27 功能第八十七批 | 2.2.4（53）→ 2.2.5（54） | Windows 窗口外观

标题栏请求系统背景材质，菜单、标准 JOptionPane 子窗口和按钮按明暗主题与玻璃档位绘制。Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 gradle/libs.versions.toml、锁文件、打包和数据备份流程。关闭旧版后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，868 项通过，无失败或跳过。运行 .\gradlew.bat :composeApp:run --offline --max-workers=4 主窗口响应，公告请求超时。下一步实测菜单、弹窗、深色模式与高 DPI，继续完善系统控件与内容区。未验证最终视觉效果，未实现真实背景折射。

### 2026-12-27 界面复盘与后续建议

以下为待办，未计入 2.2.6（55）的已完成功能。本次补记不升版。

1. **优先统一子窗口。** 当前 Swing 表单已跟随主题色，仍有原生控件与主界面不协调。先以多源聚合搜索、运行依赖检测、开源替代品中心为样板，将应用自有表单逐步迁到主窗口内的 Compose 浮层，统一标题、输入框、勾选、间距和操作区。覆盖确认、进度、队列及错误提示，保留系统文件选择与权限窗口。
2. **统一玻璃效果。** 融合顶部栏和背景，优化侧栏图标、悬浮层次和选中滑动动画。下拉菜单增加局部模糊、圆角与悬停高光，搜索框采用悬浮样式。弱化卡片分隔线，统一间距、圆角和阴影。评估动态渐变、壁纸取色及透明度调节，保持正文对比度，轻量和关闭档减少特效。
3. **改善加载体验。** 排查 GitHub 回退、公告超时和自动翻译失败。详情页优先显示缓存，加载时显示骨架屏，失败时提供重试，避免无限转圈。突出版本信息和安装入口，翻译失败时保留原文。
4. **打磨交互。** 统一页面过渡、按钮按压回弹与局部折射。滚动条变细，空闲时淡出，悬停和键盘操作时保持可见。

具体验收步骤见 [交接文档](HANDOFF.md) 的“下一轮验收方法”。

## 2026-12-27 修复第八十六批 | 2.2.3（52）→ 2.2.4（53） | 详情页加载

DetailsViewModel 在 init 订阅前初始化运行环境状态，避免 combine 收到空流。Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，依赖清单 gradle/libs.versions.toml，仅版本更新，锁文件、备份及打包流程不变。运行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，868 项通过。旧窗口退出遇旧类缺失，结束残留进程后执行 .\gradlew.bat :composeApp:run --args=githubstore://repo/rustdesk/rustdesk --offline --max-workers=4，日志确认 GitHub 回退和缓存加载成功，未重现空指针。未核验页面全部控件，下一步排查后端超时并测试冷缓存。重编前先退出旧实例。

## 2026-12-26 功能第八十五批 | 2.2.2（51）→ 2.2.3（52） | StarNexus（星枢）更名

统一应用显示名、窗口与首页、Android 启动器、Windows 包名和开始菜单组、Windows 便携构建路径及 README。繁体为星樞。保留应用 ID、签名、数据目录、历史文件格式、上游归属和非 Windows 桌面包名。备份恢复仍使用原路径。两轮桌面构建通过，17 份名称资源 XML、52.json 和差异检查通过，无构建失败。下一步核验 Windows 新安装与旧版升级、Android 启动器和 CI 产物。本次未打包或发布。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1。沿用既有启动、打包和备份流程及 gradle/libs.versions.toml 依赖，无新增依赖或锁文件变更。验证命令 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue，868 项通过，失败、错误、跳过均为 0。

## 2026-12-26 功能第八十四批 | 2.2.1（50）→ 2.2.2（51） | 液态玻璃分档

文件 → 液态玻璃特效。经典主题完整档保留背景光晕、卡片透镜、弹簧与标签边缘；轻量档提高不透明度，去掉背景光晕和卡片透镜、弹簧；关闭档使用实色。应用数据目录 glass-mode.txt 记录档位，退出后可复制备份并原位恢复。同步补上纳管更新批量操作前的忽略及锁定检查。英文、简繁中文 XML、50/51 版本 JSON 与 git diff --check 通过，构建无失败。尚未实测窗口、性能与重启回读。下一步统一导航、主题、背景和强调色设置，使用 100 条结果对比帧耗时、内存和 GPU，验收键盘与触控。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1。沿用既有启动、打包和备份流程及 gradle/libs.versions.toml 依赖，无新增依赖或锁文件变更。验证命令 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue，868 项通过，失败、错误、跳过均为 0。

## 2026-12-26 功能第八十三批 | 2.2.0（49）→ 2.2.1（50） | Windows 安装复查与锁定

文件 → 安装与卸载管理。根据登记目录、进程路径和同发布者名称提示运行与疑似多版本。多选后打开系统设置，由用户逐项卸载，确认后复查登记和目录。记录为应用数据目录 removal-checks.txt，锁定写入 windows-skipped.tsv，退出后一起备份或恢复。仅限制纳管更新，旧版无法读取 LOCK 标记，降级前解锁。首次编译因在非挂起转换中读取资源失败，改用 map 后通过。新增路径和跨版本锁定测试。未实测系统窗口、真实卸载、特殊包和下载中断。下一步用隔离样本验收，不自动删除目录。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1。沿用既有启动、打包和备份流程及 gradle/libs.versions.toml 依赖，无新增依赖或锁文件变更。验证命令 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue，868 项通过，失败、错误、跳过均为 0。

## 2026-12-26 功能第八十二批 | 2.1.9（48）→ 2.2.0（49） | Windows 离线同步与换机

文件 → 同步与换机。导出新建明文快照（含隐藏合集成员，限 4 MiB、10000 条，SHA-256 仅用于检错）。支持 GitHub 和 Codeberg 收藏标识、合集、装机清单，可选把纳管来源加入清单、迁移主题字体语言。导入先预览，只补新增项，身份与分类冲突保留本机，设置另行勾选覆盖。确认时重读文件与本机状态，分存储写入并复核，部分写入后可重新导入。换机前保留原机快照，在新机预览合并，再反向导出合并。只用可信文件。不上传、不自动安装、不传播删除，不含凭证或安装状态。三语各新增 24 项，补记 whatsnew/49.json。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2 和 Gradle 9.8.1，沿用既有 JAVA_HOME、GRADLE_USER_HOME，无依赖或锁文件变更。首次混合 Swing 组件数组类型推断警告导致编译失败，显式指定元素类型后 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue 成功。JVM 866 项通过，无失败、错误或跳过。新增 6 项临时文件及模拟存储测试。三语 XML、版本 JSON 与差异检查通过。

未操作个人数据库。未实测双机窗口、真实 Room 与偏好存储、Android。下一步使用隔离配置和临时数据库验证双向交换与清单恢复。无后台云同步，快照不加密，分存储合并不保证整体回滚。

## 2026-12-26 功能第八十一批 | 2.1.8（47）→ 2.1.9（48） | Windows 运行库核对与补齐

文件菜单和本机清单共用运行依赖窗口，扫描注册表，可刷新、核对 .NET 配置文件或选择七类目标。按同一条记录的数字版本前缀与 x86、x64、ARM64 检查，不按最低版本推断。只有位数时不猜 CPU 架构。提供经确认的厂商页面，部分版本组合提供 WinGet 复核，显式架构仅支持带架构标识的 VC 包。仅放行三种固定 VC 目录标识的加号。复用原有二次确认，核对包标识与版本，WinGet 报告成功后重扫，无法确认时显示未验证。新增三语各 18 项及 whatsnew/48.json。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用第 75 批环境，依赖及锁文件不变。执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest :feature:details:presentation:detekt :feature:tweaks:presentation:detekt --offline --max-workers=4 --continue 成功。860 项 JVM 测试零失败、错误或跳过，新增 9 项。三语 XML、版本 JSON 与差异检查通过。

模拟清单与目录样例验证，未安装运行库或操作个人软件。未实测窗口、各厂商版本命名与实际 WinGet 安装。便携版可能漏检，版本前缀不保证兼容。详情页仍为类别提示。下一步在隔离环境验证不同架构的安装与重扫。

## 2026-12-26 功能第八十批 | 2.1.7（46）→ 2.1.8（47） | AI 分析与替代品推荐

详情页 AI 解读增加综合、用途、更新摘要、健康度、运行依赖、构建可行性、安装排查与双项目对比。先暂存项目再打开另一项目或版本，暂存快照仅在进程内，可清除。按任务筛选事实，预览后确认发送。设置变化后拦截旧预览，更换接口地址保存时清除旧接口密钥，同接口改模型可保留。Windows 替代品支持截图、录屏、编辑和密码管理四类用途短语及可选 AI 推荐，候选限内置六项，结果仅供阅读。三语各新增 17 项，更新密钥及预览提示，补记 whatsnew/47.json。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，依赖和锁文件未变。沿用第 75 批环境运行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest :feature:details:presentation:detekt :feature:tweaks:presentation:detekt --offline --max-workers=4 --continue。首次详情页 detekt 两处行长超限，换行后通过。JVM 851 项通过，零失败、错误或跳过，新增 8 项。三语 XML、版本 JSON 与差异检查通过。

使用模拟网络与存储，未连接真实模型或发送用户数据。未验证真实窗口、密钥存储、Android 及全项目静态检查。安装排查和构建建议只依据项目资料，不读取故障日志或执行命令。用途搜索限本地目录，未实现全网自然语言检索。下一步实测双项目切换、长文本预览和接口变更，按授权验证真实模型。

## 2026-12-26 功能第七十九批 | 2.1.6（45）→ 2.1.7（46） | 源码构建流程演练与 JAR 样例校验

文件菜单 → 源码构建预检。由用户选择官方包状态，有兼容包时结束预检，未知时保留阻止提示。离线检查 ZIP 中根目录 Gradle 清单、锁文件、许可、子模块和提交号线索。可另存新的 TXT 预检报告，含样例模板摘要和文件摘要，长列表只展示前 20 项。三语各新增 14 项及 whatsnew/46.json。

模拟执行接口仅由测试调用，核对模拟审批的仓库、提交、ZIP、锁文件、许可和模板摘要，缺少执行端时停止。测试用 JDK 编译固定空 Java 程序并封装 app.jar，检查文件类型、大小、摘要、条目、CRC、入口和类文件头。不加载产物，不运行用户源码。覆盖超时、异常、错配、额外文件等。初次编译出现数据类构造可见性警告及跨模块属性访问错误，已修复。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用第 75 批环境，依赖和锁文件不变。执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue 成功。843 项通过，零失败、错误或跳过，含新增 5 项。三语 XML、版本 JSON 与差异检查通过。未实测界面及导出。尚无真实隔离执行端，未自动查询官方包或验证远端来源、实际许可和依赖，未运行真实 Gradle 源码构建、Windows 打包与安装。下一步在受控隔离环境实现并验证执行、断网、资源限制与产物交接。

## 2026-12-26 功能第七十八批 | 2.1.5（44）→ 2.1.6（45） | Windows 源码构建预检

文件菜单 → 源码构建预检。离线读取用户选择的 ZIP，复用 PortableZip 路径检查，限制 256 MiB、2 万项、声明展开体积 1 GiB、核验元数据 32 MiB。识别构建清单、锁文件、顶层许可文件、说明文件与子模块配置。核对清单、锁文件和顶层许可条目大小与 CRC，显示 SHA-256，读取前后复核整个 ZIP 摘要。ZIP 注释中的提交号仅作未验证线索。三语各 14 项，whatsnew/45.json。未写出源码或执行脚本。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，无依赖和锁文件变更。沿用第 75 批环境执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue 成功。838 项通过，零失败、错误或跳过，含 5 项源码 ZIP 测试。三语 XML 与版本 JSON 解析通过。未实测窗口。本机 Windows 沙盒和 Hyper-V 均未启用，未变更系统，待确认隔离执行环境。官方包自动分流、仓库与提交绑定、许可审核、构建模板、隔离编译、产物检查和打包仍未完成。

## 2026-12-26 功能第七十七批 | 2.1.4（43）→ 2.1.5（44） | 恢复前复核 MSI 身份

更新窗口保留本次用户确认的签名报告。恢复确认后通过 BackupSigner 重新检查旧包摘要、签名、证书指纹和旧版产品元数据，要求与已确认的旧包一致且产品代码精确匹配。未知或不匹配时停止，三语提示原因。补充 whatsnew/44.json，无新增依赖。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，依赖和锁文件不变。沿用第 75 批环境执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue 成功。JVM 833 项通过，零失败、错误和跳过，含恢复 13 项（新增 3 项）。三语 XML、版本 JSON 和差异检查通过。沙盒未启用，未改系统设置。仅临时文件及模拟签名、安装结果，未验收真实签名、界面与回退。下一步在已启用的隔离环境验证受控签名 MSI 和失败恢复。

## 2026-12-26 功能第七十六批 | 2.1.3（42）→ 2.1.4（43） | Windows MSI 失败恢复

统一恢复入口和执行检查，要求备份仅含一个 MSI、旧版本一致、原产品代码可用。确认框显示软件名、版本和备份目录。执行前复核备份，区分取消、安装忙、重启、启动异常与失败，仅零退出码读取清单，按唯一记录、原标识、产品代码与版本确认恢复。清单读取失败列为未验证。三语更新，补充 whatsnew/43.json。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，依赖和锁文件不变。沿用第 75 批环境，执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue 成功。JVM 830 项无失败、错误或跳过，含恢复 10 项（新增 4 项）。XML、版本 JSON 和差异检查通过。临时文件和模拟退出码验证，未运行真实安装包或实测窗口、重启和回退。下一步在隔离环境用受控 MSI 核对真实版本恢复与交互。

## 2026-12-26 功能第七十五批 | 2.1.2（41）→ 2.1.3（42） | Windows 更新与运行库识别修复

修复未提交重构中的 Compose 布局作用域与颜色类型、便携文件复制取消检查、下载地址来源传递、WinGet 选择和回调、MSI 复核与更新窗口调用。测试发现 MSI 非零退出仍读取软件清单，现先处理退出码，仅成功后复核。详情页与 AI 共用的运行库推断跳过常见校验附件、自包含命名和否定或可选分句，新增 3 项测试。补充 whatsnew/42.json。

Windows x64，D:\Projects\Zentra，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用现有依赖和锁文件。设置 JAVA_HOME 与 GRADLE_USER_HOME 后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4 --continue 成功。JVM 报告 826 项，失败、错误、跳过均为 0。未操作个人软件。未验证真实安装、回退、窗口交互、Android 和完整静态检查。下一步用受控安装包复核更新和失败恢复，抽查真实 README 中多依赖混写的漏报。

## 2026-12-25 功能第七十四批 | 2.1.2（41） | 运行依赖缺口并入分析结论

详情页智能分析新增一项需复核：本机缺少项目可能需要的运行库。core:domain 新增 RuntimeRequirements，按所选发布的附件名和 README 前 6 万字符推断项目是否依赖 .NET、Java、Python、Visual C++ Redistributable 或 WebView2；附件名命中优先，否则取 README 中 requires、需要、prerequisite 等要求语句或版本写法。推断结果记入 ProjectEvidence.requiredRuntimes，并写入 AI 事实清单的 runtime_requirements。

本机已安装的运行库由 RuntimeStatusRepository 提供：Windows 上复用 RuntimeInventory 读取注册表卸载项，按类别映射到领域层 RuntimeFamily；非 Windows 平台与读取失败返回未知，此时不产生任何缺口结论。详情页只在检测到需求后扫描一次。缺口并入 ProjectAnalysis 的 RUNTIME_MISSING 需复核项，并在其下列出每个缺口及推断依据。三语各新增 7 条，补登 whatsnew 41。

验证：桌面 JVM 编译通过；JVM 测试 823 项通过，无失败或跳过，其中 domain 398、data 352。新增 RuntimeRequirementsTest 6 项、ProjectAnalysisTest 2 项、DesktopRuntimeStatusRepositoryTest 3 项，覆盖附件与 README 推断、无关文本不误报、已安装或未知时不产生缺口、扫描失败保持未知、非 Windows 不扫描。spotlessApply 与 git diff --check 通过，调整页与详情页模块 detekt 通过；composeApp、core:domain、core:presentation、core:data 的 detekt 仍有历史欠账，本批文件无发现。详情页基线里 DetailsViewModel 的签名按新增参数做单行更新。

失败原因与处理：RuntimeInventory.kt 与 ProjectAnalysis.kt 漏了导入导致编译失败，一度误判为构建缓存未刷新并尝试删除四个模块的 build 目录，删除被拒绝未执行；随后查明是导入缺失，补上后通过，未删除任何文件。该文件原有的两行超长正则因文件被改动而进入格式检查，已拆成拼接的原始字符串。

未验收：详情页的真实显示，真实项目上的推断准确度与误报率，本机注册表扫描在详情页中的实际结果，AI 服务对新增事实的取用，Android 侧（本机无 SDK），konsist-test、lint 与 stabilityCheck。下一步由用户在详情页验收，推断规则如有误报可再收紧。
## 2026-12-25 功能第七十三批 | 2.1.1（40） | 设置页 AI 解读入口

调整页「网络连接」分组在翻译设置之后新增「AI 解读」入口，点开后进入独立子页，可填写 OpenAI 兼容接口地址、模型名和可选密钥，已保存密钥时可单独清除。子页与详情页的 AI 对话框共用 AiAnalysisRepository，同一份设置和密钥，保存后详情页立即可用。

子页按既有下钻页的模式组织：feature/tweaks 的 aisettings 包含 AiSettingsViewModel（单一 StateFlow、onAction 与事件通道）、AiSettingsRoot 与无状态界面；路由为 GithubStoreGraph.AiSettingsScreen，由 TweaksRoot、桌面侧栏内容与导航图接入。保存与清除的校验沿用领域层的 AiSettingsResult，地址或模型不合法时错误显示在对应输入框下。三语各新增 4 条，补登 whatsnew 40。

验证：桌面 JVM 编译通过；JVM 测试 812 项通过，无失败或跳过；spotlessApply 与 git diff --check 通过。调整页模块 detekt 通过；TweaksRoot 的基线条目因新增一个导航参数按当前签名做单行更新。composeApp、core:domain、core:presentation、core:data 的 detekt 仍有历史欠账，本批文件无发现。未实测子页真实显示、保存后详情页的实际取用与 KSafe 本机读写；调整页模块没有 ViewModel 测试基础设施，本批未新增测试。Android 侧、konsist-test、lint 与 stabilityCheck 未验证。下一步由用户在设置页验收，再做运行依赖缺口并入分析结论。

## 2026-12-25 功能第七十二批 | 2.1.0（39） | 发布者记录查看与清除

Windows 菜单新增「发布者记录」（PublisherRecordsDialog.kt），列出 publishers-v1.tsv 里的全部记录，每条显示证书主体、指纹前 16 位和来源标识，并显示记录文件位置。可多选后点「清除所选」，确认框列出将被清除的来源并说明无法撤销，确认后逐条调用 PublisherLedger.forget。清除后同一来源的证书变化不再阻止安装，下次安装重新按首次出现处理。没有记录时显示空状态说明。

数据层沿用第五十九批的 PublisherLedger，entries 与 forget 已有测试，本批只把记录文件位置公开为 file 供界面显示，新增一项测试覆盖清除单条后其余记录保留、重复清除被拒绝以及新证书可重新记录。三语各新增 9 条，补登 whatsnew 39。

验证：桌面 JVM 编译通过；JVM 测试 812 项通过，无失败或跳过，其中 data 349 项。spotlessApply 与 git diff --check 通过。未实测对话框真实显示与真实记录文件的清除，本机无已记录的发布者可核对。detekt 仍在 composeApp、core:domain、core:presentation、core:data 因历史欠账不通过，本批新文件无发现；PublisherTrust.kt 的旧发现未处理。Android 侧、konsist-test、lint 与 stabilityCheck 未验证。下一步由用户在产生记录后验收此入口，再做运行依赖缺口并入分析结论，或设置页的统一 AI 入口。

## 2026-12-25 功能第七十一批 | 2.0.9（38） | 智能分析扩展证据与可选 AI 解读

详情页智能分析先扩展本地证据，再加入可选的 AI 解读，本地结论不因 AI 输出而改变。

本地证据：core:domain 新增 ProjectEvidence，记录仓库是否归档或复刻、是否有许可证、最近推送时间、最新正式发布时间、所选版本是否预发布、附件数量与名称、是否带官方摘要或校验文件。GitHub 仓库摘要新增 isArchived，DTO、映射与详情仓库同步。Finding 新增八项：归档、复刻、无许可证、所选版本为预发布、空发布、有提交但超过一年未发版列为需复核，近一年有正式发布和带校验列为正面项。assess 拆成来源、可运行性、提示、仓库、发布五组判断以控制复杂度，风险优先的规则不变。

AI 解读：AiAnalysisRepository 调用 OpenAI 兼容的 /chat/completions，不引入新依赖，复用翻译通道的代理配置。用户在详情页点「AI 解读」后先配置接口地址、模型和可选密钥。地址必须是 https，或本机 localhost、127.0.0.1 的 http，带账号密码、查询串或片段的地址一律拒绝。发送前展示完整出站内容，确认后才发送；出站内容只有公开项目事实，不含密钥、本地路径或已安装应用。密钥经 KSafe 存在 tokens 实例，设置存在 prefs 实例，密钥只随请求发往所填地址。结果分摘要、正面、风险和建议，仅作参考并附免责说明，AI 无权审批或执行安装。错误全部类型化为十种。三语各新增 31 条，补登 whatsnew 38。

验证：桌面 JVM 编译通过；JVM 测试 811 项通过，无失败或跳过，其中 domain 390、data 348、details presentation 8。新增 ProjectAnalysisTest 6 项、AiEndpointTest 3 项、AiInterpretationCodecTest 4 项、AiFactSheetTest 3 项、AiAnalysisRepositoryImplTest 7 项，后者用 MockEngine 核对请求地址、鉴权头、请求体与各类错误映射。spotlessApply 与 git diff --check 通过。

失败原因与处理：detekt 在 composeApp、core:domain、core:presentation、core:data 四个模块仍不通过，均为此前已有且未入基线的发现（AlternativeDialog、DotNetDialog、DefaultDownloadOrchestrator 等），本批改动文件无剩余发现，未重新生成基线。详情页基线里 DetailsViewModel 的签名原先就缺少 installSourceBinder，本批按当前签名做单行更新。重写响应解析时漏掉 choices 首项的 message 一层，被仓库测试发现后修正。

未验收：对话框与新区块的真实渲染，向云端或本地模型发起的真实请求，KSafe 在本机的实际读写，Android 侧（本机无 SDK），konsist-test、lint 与 stabilityCheck（离线缺依赖，未运行）。下一步由用户验收详情页并提供密钥做真实服务验证，再考虑设置页的统一 AI 入口与 detekt 历史欠账。

## 2026-12-24 功能第七十批 | 2.0.8（37） | AI 智能中心最小版

详情页在来源证据与可运行性之后新增「智能分析」区块。core:domain 的 ProjectAnalysis.assess 以既有 SourceEvidence、Runnability 和仓库星标数为输入，输出 GOOD、ATTENTION、RISK、UNKNOWN 四级结论及类型化发现列表，不发起新网络请求，不接外部 AI 服务或凭证。

本地规则把所有者发布、近一年活跃、存在匹配安装包记为正面证据；超过一年未提交、星标少于 10、无匹配安装包记为需复核；发布者与所有者不一致、发布时间在未来、重复版本标签记为异常风险。风险优先于需复核，至少两项正面证据且无警示才显示未见明显异常，其余保持证据不足。星标只用于低关注度提示，不作为可信证明。区块逐条列出依据，并明确不构成安全保证、不会自动决定安装。

DetailsViewModel 监听两类证据与星标变化后写入 RawDetailsState，经 RawDetailsStateMapper 进入 DetailsState，UI 为 sections/ProjectAnalysis.kt。三语各新增 15 条，补登 whatsnew 37。

桌面 JVM 编译通过，domain 374、data 341 项通过，无失败或跳过，spotlessApply 与 git diff --check 通过。ProjectAnalysisTest 七项覆盖良好、证据不足、维护停滞、星标边界、无匹配包、三类异常与风险优先级。已重新启动应用并加载 RustDesk、OpenCode 详情，进程正常退出，启动日志无错误；智能分析区块的实际显示尚未获得用户视觉确认。本机无 Android SDK，Android 侧未验证。本批功能提交为 d5e8afc7，本次文档修订不升版。下一步由用户验收详情页，再做发布者记录查看与清除，或扩展本地分析证据。

## 2026-12-24 功能第六十九批 | 2.0.7（36） | 运行依赖检测独立入口

用户反馈本机似乎没有任何运行依赖，实测注册表有 .NET 8.0.21、.NET Framework 4.8.1、WebView2 159、VC++ 14.42，PATH 里的 python 是商店占位符，Java 未入 PATH。核对 RuntimeInventory 的正则后发现识别规则本身覆盖这些命名，真正问题是报告藏在本机软件清单对话框里，未保存清单就看不到。

Windows 菜单新增「运行依赖检测」独立入口，直接扫描注册表并列出五类运行时的已装条目与版本，未检测到的类别明确标注，附说明：未检测到不代表未安装，便携版与手动解压的运行时不写注册表。RuntimeInventory 新增 missing() 便于渲染与测试，三语各新增 2 条，补登 whatsnew 36。

桌面 JVM 编译通过，domain 367、data 341 项通过，无失败或跳过，spotlessApply 通过。新增 missing 的测试覆盖混合检出与空清单。用户已实测运行依赖检测对话框与详情页来源证据、可运行性区块，结果正常。

## 2026-12-24 功能第六十八批 | 2.0.6（35） | 统一可运行性判断

详情页在来源证据之后新增「可运行性」区块，把散落的安装包匹配信息汇成一个结论：有匹配安装包时显示本机可安装并给出建议包名（优先主安装包）；没有匹配时区分该发布只提供其他平台的包、还是有包但不匹配本机平台或架构；未选中发布不显示区块，证据不足显示暂无法判断。

判定在 core:domain 的 Runnability，复用 DetailsViewModel 已有的 installableAssets、primaryAsset、releasePlatforms 与 devicePlatform，不重复实现平台分类。新增 observeRunnability 监听输入变化，经 RawDetailsState、RawDetailsStateMapper 到 DetailsState，UI 为 sections/Runnability.kt。三语各新增 7 条，补登 whatsnew 35。

桌面 JVM 编译通过，domain 367、data 340 项通过，无失败或跳过，spotlessApply 通过。新增 RunnabilityTest 五项覆盖就绪、无发布、平台不匹配、架构不匹配与证据不足。未实测详情页真实渲染；运行依赖（.NET、Java 等）缺口检测仍未并入该结论，本批只覆盖平台与安装包匹配。

## 2026-12-24 功能第六十七批 | 2.0.5（34） | 自建 Forgejo 来源键

WindowsSource.parse 新增 forgejo: 来源键，格式 forgejo:主机/所有者/仓库，主机支持域名、可选端口与 localhost；主机必须含点号或为 localhost，所有者与仓库沿用既有段校验，多段嵌套、空段、结尾点号一律拒绝。此前这类自建实例在绑定与联合搜索里都会被判为非法来源。

WindowsInstallSourceBinder.sourceFor 对非 github.com/codeberg.org/gitlab.com 的主机改为生成 forgejo 键，因此自建 Forgejo 的安装也能绑定来源，配合第六十三批的自建归属提示形成完整链路。既有五种 provider 的解析行为不变。

桌面 JVM 编译通过，domain 362、data 340 项通过，无失败或跳过，spotlessApply 通过。新增 ForgejoSourceTest 四项，更新来源绑定测试以覆盖 forgejo 键与非法主机。补登 whatsnew 34，本批无新增界面文本。未实测真实自建 Forgejo 实例的查询、安装与绑定。

## 2026-12-24 功能第六十六批 | 2.0.4（33） | WinGet 与 Scoop 的来源证据

SourceEvidence 新增目录来源：winget: 与 scoop: 来源键生成 CATALOG 归属，host 为目录名，发布者显示包标识，维护状态为未知；非目录键、空标识一律拒绝。Windows 目录批量安装的逐包复核对话框现在显示来源证据行（社区目录 · 目录名 · 包标识），详情页归属文案同步支持目录类型。

三语各新增 1 条 source_origin_catalog，补登 whatsnew 33。桌面 JVM 编译通过，domain 362、data 336 项通过，无失败或跳过，spotlessApply 通过。新增两项测试覆盖目录映射与非法键拒绝。未实测真实目录安装复核界面；目录的维护状态仍固定为未知，因为目录清单里没有上游推送时间。

## 2026-12-24 功能第六十五批 | 2.0.3（32） | 普通下载安装的来源绑定

桌面端从仓库详情页安装成功后，自动把安装结果绑定回该仓库来源：按托管平台生成 github/codeberg/gitlab 来源键，在本机软件清单里按规范化名称（忽略空格、连字符与大小写）找唯一匹配，命中才写入绑定，重名或无匹配一律跳过，同一来源已绑定到其他记录时按冲突拒绝。绑定成功后该软件进入更新中心并关联发布者记录，不再恒为未知。

接口在 core:domain 的 InstallSourceBinder，JVM 实现为 WindowsInstallSourceBinder，WindowsInventory 新增 bind/bindTo 保留既有绑定并做冲突检查，Android 注册空实现。DetailsViewModel 在非 Android 安装成功后调用，未绑定只记日志不打断安装。本批无新增界面文本，补登 whatsnew 32。

桌面 JVM 编译通过，domain 360、data 336 项通过，无失败或跳过，spotlessApply 通过。新增 WindowsInstallSourceBinderTest 五项覆盖平台映射、自建 Forge 与非法名称跳过、唯一匹配、绑定持久化与冲突。本机没有 Android SDK，Android 侧编译未验证；自建 Forgejo 实例暂不支持来源键，仍跳过。未实测真实安装后的绑定与名称匹配准确率。

## 2026-12-24 功能第六十四批 | 2.0.2（31） | 详情页并入异常发布证据

来源证据区块新增异常提示：发布者与仓库所有者不一致、选中发布时间在未来、全部发布里存在重复版本标签，三种各一行警示文案，用错误色显示在区块内。判定仍在 core:domain 的 SourceEvidence，新增 Notice 枚举与 notices 计算；DetailsViewModel 的监听输入扩展为仓库、选中发布与全部发布标签，发布时间用 kotlin.time.Instant 解析，解析失败按无证据处理。

三语各新增 3 条，补登 whatsnew 31。桌面 JVM 编译通过，domain 360、data 331 项通过，无失败或跳过，spotlessApply 通过。新增两项测试覆盖三类异常与干净发布无提示。未实测真实异常仓库的渲染；Windows 更新链路里的 ReleaseEvidence 仍保留独立实现，用于更新前复核，不与详情页共用。

## 2026-12-24 功能第六十三批 | 2.0.1（30） | 详情页统一来源证据

详情页新增「来源证据」区块，按同一套规则展示托管平台、发布归属、维护状态与发布者：GitHub、Codeberg、GitLab 上发布者与仓库所有者一致记为官方，不一致记为第三方，缺证据显示未知；其他 Forge 主机记为自建实例。维护状态按最近一次推送判断，超过一年未提交显示停滞，缺时间或未来时间显示未知。

模型与判定在 core:domain 的 SourceEvidence，DetailsViewModel 监听仓库与选中发布变化后写入 RawDetailsState，经 RawDetailsStateMapper 进入 DetailsState，界面为 components/sections/SourceEvidence.kt，位置在统计区之前。三语各新增 12 条，补登 whatsnew 30。

桌面 JVM 编译通过，domain 358、data 331 项通过，无失败或跳过。新增 SourceEvidenceTest 六项覆盖官方、第三方、未知、自建主机、维护窗口与发布者清洗。spotlessApply 通过（修正了 Compose 函数命名）。未实测详情页真实渲染与多来源仓库的判定，需人工验收；WinGet、Scoop 目录的来源证据尚未纳入同一模型。

## 2026-12-24 功能第六十二批 | 2.0.0（29） | 更新失败后的上一版恢复

托管 MSI 更新返回失败时，先核验备份清单完整性，确认存在旧版安装包后提供「恢复上一版」：明确提示旧版安装程序可能拒绝降级，确认后以 msiexec /i /qn /norestart 重装旧版，再按注册表项与版本号核对是否回到旧版。结果分为已恢复、恢复失败、已执行但未能核实、无法恢复四种；备份损坏或没有旧版安装包时不提供恢复入口。原有的设置文件恢复保持不变。

逻辑在 core:data 的 UpdateRecovery（可用性判断、msiexec 参数、版本核对、执行与核验），界面接在 ManagedUpdatesDialog 的失败分支。三语各新增 6 条，补登 whatsnew 29。版本号按规则由 1.9.9 进位到 2.0.0。

桌面 JVM 编译通过，domain 352、data 331 项通过，无失败或跳过。新增 UpdateRecoveryTest 六项覆盖可用性矩阵、msiexec 参数、同注册表项核对、真实备份上的成功与未核实、非零退出码与备份被篡改、无安装包拒绝恢复。已执行 spotlessApply。未在真实 MSI 更新失败场景实测，降级拒绝与版本核实需人工验收。

## 2026-12-24 功能第六十一批 | 1.9.9（28） | 系统级全局搜索热键

Windows 下通过 JNA 注册系统级热键（默认 Ctrl+Shift+Z），在任意窗口或托盘状态下触发都会唤回主窗口并跳到搜索页。注册在独立守护线程的消息循环里完成，退出或更换组合时注销旧热键。

Windows 菜单新增「全局搜索热键」对话框：可启停、在预设组合间选择，占用时给出冲突提示并保留当前可用组合。组合与启停写入 global-hotkey.properties，下次启动沿用。热键解析、修饰键位与虚拟键码在 core:domain 的 GlobalHotkey，持久化在 GlobalHotkeyStore，Windows 注册在 desktop/WindowsGlobalHotkey.kt。三语各新增 4 条，补登 whatsnew 28。

桌面 JVM 编译通过，domain 352、data 325 项通过，无失败或跳过。新增 GlobalHotkeyTest 四项与 GlobalHotkeyStoreTest 三项，覆盖解析往返、非法组合拒绝、Win32 修饰键位、默认与损坏文件回退。已执行 spotlessApply。未实测真实全局热键注册与占用冲突，需重启应用人工验收。

## 2026-12-24 功能第六十批 | 1.9.8（27） | Windows 托盘与关闭闭环

Windows 下启动时注册系统托盘图标，菜单含打开主窗口与退出，双击图标唤回窗口，提示文字附带进行中的任务数。关闭窗口或选择退出时按 DownloadOrchestrator 的阶段判断：有下载或安装在进行会给出转到托盘继续、取消任务并退出、返回三种选择，无任务直接退出。转到托盘只隐藏窗口，任务继续执行；取消并退出会先逐个取消活动任务再退出。不支持托盘的系统只提供取消并退出与返回。

任务计数、关闭判断、可选项与待取消键清单抽成 core:domain 的 TrayExitPolicy，托盘本身用 java.awt.SystemTray 实现。三语各新增 6 条，补登 whatsnew 的 26 与 27 两个构建号。

桌面 JVM 编译通过，domain 348、data 322 项通过，无失败或跳过。新增 TrayExitPolicyTest 四项覆盖阶段计数、空闲直接退出、托盘可用性决定选项与活动键筛选。已执行 spotlessApply。未实测真实托盘图标、双击唤回与关闭对话框，需要在重启应用后人工验收；系统级全局热键仍未做。

## 2026-12-23 功能第五十九批 | 1.9.7（26） | 分段下载与发布者记录

已知大小且不低于 8 MiB、服务器声明支持 Range 的下载改为最多四段并发拉取，写满后原子改名；任一段偏移、长度或响应码不符即删除临时文件并回退单流，不拼接残缺内容。分段临时文件纳入残留清理，取消会同时中止全部分段请求。探测、并发与合并均在下载器内部完成，调用方接口不变。

新增 publishers-v1.tsv（Zentra-Publishers/1）按来源记录首次通过复核的签名证书 SHA-256 与主体。安装复核区分一致、首次记录、已变更、未签名、无效与无记录；证书变更即使调用方同意也拒绝，无记录只显示未知，不下结论。托管 MSI 更新确认安装后写入记录，变更时返回新的阻断结果并显示独立提示。普通下载安装因缺少来源标识仍显示未知。三语各新增 5 条。

桌面 JVM 编译通过，domain 344、data 322 项通过，无失败或跳过。新增 SegmentedTransferTest 七项覆盖分段计划、并发拉取后整包一致、不支持 Range 回退、偏移不符失败、资源消失、小文件不分段与分段文件命名；PublisherTrustTest 七项覆盖判定矩阵、账本往返与拒绝改记录、损坏文件、复核阻止证书变更、首次记录、缺指纹与明文格式；ManagedInstallTest 增加发布者变更在授权前拦截。未联网验证真实 CDN 的分段与重定向行为，未实测窗口、真实证书或真实安装。已执行 spotlessApply；detekt 在 composeApp、core:data、core:domain 均报出存量告警（含此前既有的七参数函数），本批未以其作为验收门槛。

## 2026-12-23 功能第五十八批 | 1.9.6（25） | Windows 沙盒试用

Windows 文件菜单 → Windows 沙盒试用。共用只读 PowerShell 探针，新增系统版本类型与启动器检查。九项须全部通过。选择本地 EXE/MSI 后只复制单个文件，复核副本签名和 SHA-256，用户确认后重查环境和摘要。仅请求 WindowsSandbox.exe 打开 .wsb，禁用网络、剪贴板等，启用受保护客户端。手动在沙盒 C:\Trial 打开文件。取消或启动报错时清理，启动请求成功后由用户关闭沙盒并确认清理，取消清理会留存副本。无宿主安装回退路径。三语各新增 21 条。

桌面 JVM 编译通过，domain 344、data 307 项通过，无失败或跳过。新增 4 项覆盖预检缺失与冲突、只读配置、摘要及配置篡改、取消和启动失败清理。PowerShell 7 模拟判定 19 项通过。修复 Kotlin 调用 PowerShell 时查询引号丢失。本机沙盒功能未启用且启动器缺失，其他七项通过。未启用系统功能，未实测窗口、真实启动、隔离效果或安装。下一步在已启用沙盒的受控环境复核窗口、策略生效与关闭清理。

新机 D:\开发环境\KomiBuild 已配置官方 Temurin 21.0.13.1+2 ZIP 和 Gradle 9.8.1，分别核对官方与包装器 SHA-256。首次下载超时后使用官方分发地址。中文项目路径触发 AGP 路径检查，单独跳过检查后 Kover 仍读错路径。复现时沿用末尾环境变量，在空闲盘符执行 subst.exe Z: "D:\工具\Zentra"，切到 Z:\ 运行 .\gradlew.bat :composeApp:compileKotlinJvm :core:data:jvmTest :core:domain:jvmTest --offline --max-workers=4，返回原目录后执行 subst.exe Z: /D。本次映射已解除。

## 2026-12-23 功能第五十七批 | 1.9.5（24） | Windows 沙盒只读预检

新增 tools/SandboxPreflight.ps1，按微软先决条件检查客户端系统版本、架构、内存、系统盘空间、核心数、虚拟化和可选功能。未确认系统授权版本、重启状态或实际隔离能力，即使七项通过也仅提示待核实，始终禁止启动。未启用功能或运行安装包。

PowerShell 7 下 tools/SandboxPreflight.Tests.ps1 的 17 个模拟判定用例通过。本机只读检测为 Blocked，沙盒功能未启用，其余六项通过。Windows PowerShell 5.1 的脚本执行策略阻止运行，未改策略。新机 PATH 未找到 Java，未编译桌面端。下一步配置构建环境，接入 Kotlin 桌面入口及三语提示，复测未知状态与窗口交互。

历史核对：第 1 至 56 批共 54 条功能记录，第 7、8 批及第 10、11 批分别共用验证记录，保留原始批次和版本，不拆分推测测试结果。

## 2026-12-23 换机交接

汇总第十六至五十六批源码、资源、测试和文档。上次推送基线 fb4b3ada。项目版本保持 1.9.4（23），未变更依赖清单或锁文件。Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。最近一次桌面 JVM 编译成功，复核测试报告共 647 项通过。旧机定时开发已暂停，后续以 HANDOFF.md 顶部交接入口为准。此次只交接源码，不含安装包及个人运行数据。

## 2026-12-23 功能第五十六批

Windows 收藏合集 → 整理合集，支持重命名、单组或全部导出到新文件、预览并合并外部文件。同名合集按来源标识去重合并，不覆盖原收藏。Zentra-Collections/1 明文文件含隐藏条目和仓库标识，换机时仍需恢复原收藏数据库。导入不自动添加收藏、下载或联网。重名改名、错误格式、并发过期写入均拒绝。

版本仍为 1.9.4（23），沿用第三十批工具链与离线命令。桌面编译成功，JVM 测试 344 + 303 项零失败。FavoriteCollectionsTest 新增临时文件往返、重名合并、禁止覆盖及损坏文件校验。未读取真实收藏或实测窗口。下一步回到整体功能计划，推进符合条件的 Windows 应用沙盒试用预检。

## 2026-12-23 功能第五十五批

替代品中心新增跨分类本地搜索，可按用途、参考产品、仓库和说明组合筛选。Windows 文件菜单新增收藏合集，复用 FavouritesRepository，只显示网址与所有者、仓库名一致的 GitHub 和 Codeberg 收藏。支持多选加入或移出合集、加入装机清单。分组不修改原收藏；取消收藏后隐藏条目，重新收藏同一来源会恢复分组。退出后可备份并原位恢复 DesktopAppDataPaths.appDataDir() 下 collections-v1.tsv，需另行保留原收藏数据库。

版本仍为 1.9.4（23），沿用第三十批工具链与离线命令。桌面编译成功，JVM 测试 344 + 301 项零失败。新增模拟检索及临时文件测试覆盖多组归属、去重、重开、非法名称和过期保存。未读取实际收藏或实测窗口。下一步完善合集整理和导入导出，继续按整体计划推进。

## 2026-12-23 功能第五十四批

Windows 文件菜单新增开源替代品中心。按截图、录屏、代码编辑与密码管理浏览六个候选，提供用途说明、仓库地址、项目详情入口和装机清单预览确认。依据项目仓库核对用途，分别为 [ShareX](https://github.com/ShareX/ShareX)、[Flameshot](https://github.com/flameshot-org/flameshot)、[OBS Studio](https://github.com/obsproject/obs-studio)、[Notepad++](https://github.com/notepad-plus-plus/notepad-plus-plus)、[Geany](https://github.com/geany/geany)、[KeePassXC](https://github.com/keepassxreboot/keepassxc)。本地静态目录仅按用途推荐，不承诺完全替换、系统兼容或商用许可，不引入第三方代码。

版本仍为 1.9.4（23），沿用第三十批工具链与离线命令。桌面编译成功，JVM 测试 344 + 299 项零失败。AlternativeCatalogTest 两项覆盖项目地址、清单格式及保留已有首选来源。未实测窗口或安装候选软件。下一步拓展替代品检索与自定义收藏合集。

## 2026-12-23 功能第五十三批

Windows 装机预检按清单行统计本次会话已检查软件数，多个备用来源只计一次。超过 20 项时可选择前 20 个首选来源，结果页或入队汇总后可继续剩余软件或只重试查询失败的来源。每轮重新选择和确认。统计包含失败项，不代表已安装。退出预检即清空，不持久化或自动重放。

版本仍为 1.9.4（23），沿用第三十批工具链与离线命令。桌面编译成功，JVM 测试 344 + 297 项零失败。SetupProgressTest 使用 43 项模拟清单验证分批、顺序、备用去重及按来源重试。未联网或实测窗口。下一步按总体计划推进开源替代品中心与装机清单衔接。

## 2026-12-23 功能第五十二批

Windows 装机预检支持先选分类，标注首选和备用来源，可一次选中全部首选来源。每轮仍限 1 至 20 个，超限保留选择并提示调整。结果页单选项目可改选同一行的其他来源，重新确认查询，不自动切换或改写清单。已有绑定的 WinGet 行不再进入新装复核，改由更新中心处理。

版本仍为 1.9.4（23），沿用第三十批工具链及离线验证。桌面编译成功，JVM 测试 344 + 295 项零失败。新增测试覆盖分类隔离、首选和备用来源双向切换、顺序及原清单不变。未联网或实测窗口。下一步完善多批次装机进度和未处理项追踪。

## 2026-12-23 功能第五十一批

装机清单支持分类计数、批量重命名和按分类导出。合并文件或已绑定来源时可筛选分类，预览新增、已有及来源冲突项。来源顺序变化或关联不一致时并列展示双方，保留本地归属。确认仅将新增行写入编辑草稿，保存后才落盘。同名分类合并，不拆分首选和备用来源。沿用 Zentra-Setup-List/1 文件格式。

版本仍为 1.9.4（23），沿用第三十批工具链及离线验证。桌面编译成功，JVM 测试 344 + 294 项零失败。新增测试覆盖筛选、重命名、顺序冲突、已有备用来源与非法输入。未实际导入个人清单或验收窗口。下一步补充换机装机预检按分类选择及首选来源不可用时的手动切换。

## 2026-12-23 功能第五十批

Windows 纳管保存失败时列出格式错误或同组冲突的来源、应用与本地 ID。可手选清空一条草稿来源或定位修改，再次保存才生效。未检出软件的来源清空须另行确认，保留纳管记录和无关条目。保存前检查原记录是否变化，沿用 windows-selection.txt.bak 备份。

版本仍为 1.9.4（23），沿用第三十批工具链及离线验证。桌面编译成功，JVM 测试 344 + 292 项零失败。BindingConflictTest 三项临时文件测试覆盖冲突定位、未检出条目、备份、过期草稿和非法来源。未扫描个人软件或实测窗口。下一步按总体计划推进装机清单的分类与换机导入体验。

## 2026-12-23 功能第四十九批

搜索、Windows 纳管和更新复用装机清单中用户明确关联的来源。阻止同组绑定多条本机记录，已有冲突在更新查询前提示，不修改用户绑定。允许只绑定备用来源，不自动切换到主来源。忽略版本、更新准备及待复核任务检查关联冲突，未决任务阻止通过同组其他来源再次提交。仅以清单明确关联为准，同名不自动合并。

版本仍为 1.9.4（23），沿用第三十批工具链及离线验证。桌面编译成功，JVM 测试 344 + 289 项零失败。新增三个受控测试覆盖跨源冲突、拒绝写入、备用来源归属和重启后阻止重复提交。未操作个人软件或实测窗口。下一步继续处理来源绑定冲突的定位与手动修正，避免改动无关记录。

## 2026-12-23 功能第四十八批

装机清单入队、已纳管软件备份下载和安装确认复用发布风险提示。更新计划复核时发现发布账号、发布时间、上一发布账号、重复标签或归档状态变化则停止，仅仓库推送时间变化不阻止更新。沿用第三十批工具链和离线命令，版本 1.9.4（23）不变。扩展 UpdatePreparationTest，桌面编译和两个 JVM 测试模块通过，未实际安装。下一步按总体计划补充跨源项目身份与更新归属核验。

## 2026-12-23 功能第四十七批

更新中心复用 GitHub 与 Codeberg 发布及许可详情，按来源分别展示 GitLab 候选和发布证据。装机预检及更新中心均提示发布账号与上一个不同标签的正式发布不一致、相同标签存在不同发布 ID、发布时间超过本机时钟五分钟。以上是核对提示，不能据此判定恶意或可信。仅依据已取得的发布记录，未知账号不推断变更。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 286 项零失败。新增受控测试覆盖账号变化、重复标签、重复数据、预发布排除与时间边界。未实测联网和窗口。下一步继续将风险提示接到下载与安装确认，并核对多源更新流程。

## 2026-12-23 功能第四十六批

Windows 装机清单预检的 GitHub 和 Codeberg 行可查看发布与许可详情。复用 DetailsRepository.getRepoStats，用户打开详情后才查询许可，可能来自缓存或推断。展示非预发布记录的账号、发布时间及最近推送，按 365 天标记推送时间范围，只有收到明确归档异常才标归档。未知值不推断，账号不等同于签名者，商用条件仍需核对原文。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 285 项零失败。新增测试覆盖预发布排除、归档、未来推送、异常时间和许可字段清理。未联网或实测窗口。下一步在更新中心复用详情并完善异常发布提示。

## 2026-12-23 功能第四十五批

Windows 更新中心已接入 GitLab 发布标签与 Scoop Main 清单版本。仅对用户选择且唯一绑定的项目比对数字版本，支持按版本忽略及恢复。GitLab 在最近十条中跳过标记为未来的发布，允许查看候选主机与文件名。装机清单预检也支持 Scoop Main，限定 GitHub 固定路径和 256 KiB，只提取版本，不执行脚本。两种来源均不直接下载、备份或安装。版本高低不能证明发布者可信或安装包兼容。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 283 项零失败。新增模拟覆盖 GitLab 未来版本、子组版本忽略、Scoop 清单解析和非 Main 来源拦截，未联网或实测窗口。下一步完善发布者、许可证和维护状态展示，继续按总体计划推进。

## 2026-12-23 功能第四十四批

用户要求连续推进，常规阶段只记录到文档，全部完成后统一审查。仅在确需用户决定或授权且无独立工作可做时集中反馈。

WinGet 升级在执行前写入既有 pending-updates-v1.json。未核验成功时保留记录并阻止同一来源或本机 ID 重复提交。重启打开更新中心，用户选择复核后才读取清单及 WinGet 本机版本，同时核对名称、发布者、绑定和目标版本，不自动重放或改绑。手动移除记录会解除重试限制。退出后将该文件与 windows-selection.txt 一并备份和恢复。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 279 项零失败。模拟中断、重开、重复提交、归属变动和完成清理，未实测真实升级、断电或窗口。下一步按整体计划推进多源软件管理和可信来源核验，保留功能优先顺序。

## 2026-12-23 功能第四十三批

更新中心单选 WinGet 可更新项，先预览并备份所选文件，再选择复核升级。独立确认后核对备份、绑定、忽略记录及目录报告，按 [Microsoft 升级参数](https://learn.microsoft.com/en-us/windows/package-manager/winget/upgrade) 固定来源、ID 和目标版本。升级与安装共用进程互斥。执行后检查绑定、本机版本和登记发布者是否保持一致。发布者文本不代表数字签名，选定文件备份不保证完整回退。仍禁止从普通下载批次启动 WinGet 升级。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 278 项零失败。WinGetUpgradeTest 三项覆盖临时备份、模拟授权与参数及升级后归属校验。未实测窗口或实际升级。下一步补充 WinGet 升级后待复核记录和重启恢复，避免未知结果重复执行。

## 2026-12-23 功能第四十二批

Windows 更新中心支持用户选定的已绑定 WinGet 来源。唯一绑定、精确 ID 和 WinGet 本机版本与清单版本一致时才比较目录版本，支持按来源忽略和恢复。版本一致不能独立证明软件身份。缺失或冲突时不推断更新，单项查询失败不阻塞其他来源。现有下载和备份操作不接收 WinGet 项目，安装前重检也不会隐式触发 WinGet 查询。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 275 项零失败。新增模拟测试覆盖版本方向、ID 与版本不一致、查询失败隔离及禁用下载。未操作个人软件或真实目录。下一步补 WinGet 更新前备份与逐项授权升级，并核对升级后的版本与绑定。

## 2026-12-23 功能第四十一批

便携数据恢复可选读取当前数据目录并比较同名文件摘要，区分相同、变化、仅备份及仅本地。默认不读取当前数据。恢复列表默认全选，可按项选择，自动补齐父目录，单选目录仅生成目录本身。确认前展示实际清单与字节数。再次核验完整备份后仅向新目录写入所选内容，本地文件保持不变。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 273 项零失败。新增临时样例覆盖四类差异、嵌套文件选择、空目录、非法选择和不允许部分备份。未读取个人数据或实测窗口。下一步回到 Windows 更新中心，推进 WinGet 已纳管软件版本检测与更新归属核验。

## 2026-12-23 功能第四十批

便携应用窗口新增数据目录备份和恢复副本。关闭应用后选登记项，确认来源，预览文件及大小，再确认复制到私有目录。备份目录内的 portable-data-v1.tsv 与 data 必须一起保存。恢复时选择整份备份，按登记的 EXE 摘要与逐文件 SHA-256 校验，仅输出新目录，不覆盖或自动切换原数据。备份未加密，清单未签名，需信任来源。限 4096 项、2 GiB、31 层，不支持链接及空根目录。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 271 项零失败。PortableLibraryTest 十项通过，新增嵌套目录恢复、摘要异常、递归目标及过期预览拦截。仅临时样例，未读取个人软件数据或实测窗口。下一步补充备份与当前目录的差异预览和选择性恢复。

## 2026-12-23 功能第三十九批

Windows 便携 ZIP 解压后可选包内 EXE，手选已有数据目录并确认登记。取消不影响解压结果。便携应用窗口可为登记项选择目录，确认后通过系统 PowerShell 和 WScript.Shell 创建无附加参数的 .lnk。创建前后复核登记与 EXE 摘要，不覆盖已有文件，不启动目标。忘记登记不会删除快捷方式。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译和两模块 JVM 测试成功，PortableLibraryTest 七项通过，新增路径边界、拒绝覆盖、防文件变化及 Windows 临时目录纯文本样例快捷方式创建读回。未操作真实软件或验收窗口。下一步补便携应用数据目录备份与恢复预检。

## 2026-12-23 功能第三十八批

装机清单预检结果可多选 1 至 20 个有效 WinGet 来源逐项复核。拒绝混选、重复 ID 和同一清单行的多个来源。每项先确认查询，再单独确认安装。跳过安装继续下一项，取消查询或安装未获验证时停止后续操作。结束后汇总每项版本与状态，未开始项单独标记。仅当前窗口展示，不写入个人清单。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 264 项零失败。WinGetBatchTest 四项模拟选择校验、取消、安装结果与查询异常。未运行真实 WinGet 或窗口验收。下一步继续便携 ZIP 解压后的可选登记和快捷方式管理。

## 2026-12-23 功能第三十七批

WinGet 单项复核后，已知本机版本只展示。未知时可另行选择安装并二次确认，管理层重新查询并比对完整报告，变化即停止。按 [Microsoft 安装参数](https://learn.microsoft.com/en-us/windows/package-manager/winget/install) 固定源、ID 和版本，禁止升级，不自动同意协议。查询与执行统一使用 LOCALAPPDATA 下 Microsoft/WindowsApps/winget.exe。进程成功且本机复查版本一致才显示查到目标版本。15 分钟超时不强杀，结果未知时先人工核查。摘要和签名依赖 WinGet 自身机制，未独立核实发布者。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 260 项零失败。WinGetInstallTest 四项模拟授权、信息变化、已安装拦截、参数和结果复核。未执行实际安装、扫描或窗口验收。下一步补充多项逐个确认与汇总，真实安装仅限另行授权的隔离环境。

## 2026-12-23 功能第三十六批

装机清单预检成功的 WinGet 行可单选复核。用户逐项确认查询后，按唯一精确 ID 与目录版本调用 show，并以 list 复核本机版本，歧义、未匹配或本机查询失败显示未知。限制读取 128 KiB，超限拒绝。仅授权只读查询，不安装或绑定。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 256 项零失败。WinGetReviewTest 三项覆盖固定版本查询参数、异常版本拒绝与歧义结果。仅用模拟输出，未执行真实 WinGet 或窗口验收。下一步分离安装授权、提交前复核及安装后结果核验，不将查询许可用于安装。

## 2026-12-23 功能第三十五批

Windows 的 .NET 声明比对结果可按框架和主版本生成 WinGet 候选 ID。仅用户选择查询后调用现有 WinGet 搜索，唯一精确 ID 命中后可预览、分类并确认加入装机清单。候选规则仅覆盖三类框架的 5.0 及以上主版本（次版本为 0），不验证具体补丁、发布者或架构，不自动安装。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 253 项零失败。RuntimeCatalogTest 三项覆盖候选生成、近似和重复 ID 拒绝、模拟查询接入清单。未联网验证目录 ID 或操作个人软件。下一步完善清单中 WinGet 项目的逐项授权与执行结果复核。

## 2026-12-23 功能第三十四批

Windows 已安装软件 → 运行依赖检测 → 比对 .NET runtimeconfig.json。手选最多 128 KiB 的 *.runtimeconfig.json，读取 framework 或 frameworks，按 .NET Core、Windows Desktop、ASP.NET Core 和三段版本精确比对已有清单名称。未匹配显示未知，不推断缺失。未处理自包含应用、预览版本、架构及版本前滚策略。只读，不执行程序或补装。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 250 项零失败。DotNetRequirementsTest 三项验证版本边界、多框架及无效声明，未实测窗口和真实软件。下一步完善依赖候选来源和经确认补齐流程，不能根据名称未匹配直接安装。

## 2026-12-23 功能第三十三批

Windows 已安装软件选择窗口新增「运行依赖检测」。复用用户确认读取的清单，按名称列出 .NET、Java、Python、Visual C++、WebView2 的候选、版本和发布者，未匹配显示未知。查看报告不会保存纳管选择或再次扫描。便携运行时、隐藏组件及不同语言名称可能漏报，不能据此判断缺失或兼容。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 247 项零失败。RuntimeInventoryTest 三项通过，覆盖多架构、多版本、重复项、无关工具与空清单。未读取本机个人软件或实测窗口。下一步对接具体应用的依赖声明、兼容性提示和经确认的补齐流程。

## 2026-12-23 功能第三十二批

Windows 菜单「便携应用」可手选 EXE 和已有数据目录，确认后再次计算 SHA-256，支持查看、复核和仅移除登记。数据目录只记录路径，不改变应用行为。摘要不代表发布者可信。关闭应用后备份或原位恢复 DesktopAppDataPaths.appDataDir() 下的 portable-v1.tsv，程序和数据目录需另行备份。换机路径变化须重新登记。

版本仍为 1.9.4（23），沿用第三十批工具链和离线命令。桌面编译成功，JVM 测试 344 + 244 项零失败。PortableLibraryTest 三项通过，覆盖重开、重复登记、移除不删文件、确认前内容变化与损坏记录保护。未实测窗口或个人软件。下一步推进运行依赖检测，便携应用仍待快捷方式与解压后登记衔接。

## 2026-12-23 功能第三十一批

Windows 菜单新增便携 ZIP 解压。手选文件和父目录，显示 SHA-256、大小与 EXE 候选，经确认后复核副本、限制路径和容量、校验 CRC，完成后移入新目录，不覆盖或执行。摘要仅用于检查内容变化，未验证发布者。限 1 万条、压缩与展开各 2 GiB。下一步补便携应用登记、数据目录和运行依赖检查。

版本仍为 1.9.4（23），沿用第三十批工具链和离线验证命令。桌面编译和两模块 JVM 测试成功，PortableZipTest 三项受控测试覆盖解压、防覆盖、异常路径、文件变化和暂存清理。未操作真实软件或实测窗口。

## 2026-12-23 功能第三十批

Windows 聚合搜索支持分源加载更多、跨页去重和保留失败源已有结果，每源最多展示 600 条。GitLab 子组项目可加入清单并预检发布链接，兼容性与签名仍待核验，不自动下载。已补英、简中、繁中资源。

版本 1.9.4（23）不变。Windows 沿用 Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。离线执行 `gradlew.bat :core:domain:jvmTest :core:data:jvmTest :composeApp:compileKotlinJvm --offline` 成功，344 + 238 项测试零失败。新增 SearchSessionTest 覆盖分页、空页终止与部分失败。未实测联网和窗口操作。下一步继续便携软件管理与运行依赖检测。

## 2026-12-23 功能第二十九批

1.9.4（23）不变。Windows 搜索新增 GitLab 发布链接预检，三语各 5 条。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新增依赖。按第十六批离线命令验证，日志 gitlab-release.log。领域 344、数据 236 项通过，桌面编译成功。三项受控测试覆盖子组路径编码、来源与架构过滤、去重、无发布和未知架构。未请求真实发布附件或走查桌面窗口。

## 2026-12-23 功能第二十八批

1.9.4（23）不变。Windows 聚合搜索可多选加入分类装机清单，增加旧预览覆盖保护，三语各 7 条资源。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新依赖。沿用第十六批离线命令，日志 search-setup.log。领域 344、数据 233 项通过，桌面编译成功。新增三项临时样例覆盖去重与主备保留、无效输入、旧预览冲突和备份保护。未实际写入个人清单或手测窗口。

## 2026-12-23 功能第二十七批

1.9.4（23）保持不变。Windows 聚合搜索增加 WinGet、Scoop Main、自定义 Forgejo，三语各新增 3 条资源。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新依赖。沿用第十六批离线命令，日志 package-catalogs.log。领域 344、数据 230 项通过，桌面编译成功。新增 4 项模拟测试覆盖参数、目录截断、来源隔离与清单关联。另用本机 WinGet 查询 Microsoft.PowerToys 成功，匿名核对 Scoop Main 目录未截断且存在 bucket/git.json。未真实安装、连接自定义主机或手测窗口。

## 2026-12-23 功能第二十六批

1.9.4（23）保持不变。新增 Windows 三源聚合检索、清单关联分组及项目页入口，三语各 8 条。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，沿用现有依赖。按第十六批离线命令验证，日志 federated-search.log。领域 344、数据 226 项通过，桌面编译成功。新增 4 项模拟测试覆盖跨源同名、显式关联、局部失败、关键词编码、子组路径和取消。未进行真实联网或桌面交互验收。

## 2026-12-23 功能第二十五批

1.9.4（23）不变。Windows 纳管更新跨检查复用分片，确认页新增续传提示。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新依赖。沿用第十六批离线命令，日志 managed-resume.log。领域 344、数据 222 项通过，桌面编译成功。本机 HTTP 测试检查 500 字节偏移、资源 ID 不匹配时不发送 Range、完整字节内容。未实测线上发布包、跨进程重启和桌面交互。

## 2026-12-23 功能第二十四批

1.9.4（23）保持不变。Windows 纳管更新支持多选逐项处理、汇总重试与同次检查复用下载临时名，三语各新增 16 条资源。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新依赖。按第十六批离线命令构建并复跑，日志 update-batch.log。领域 344、数据 221 项全部通过，桌面编译成功。新增测试覆盖跳过、停止、定向重试、取消、重启与下载标识隔离。未真实下载、安装或手动走查窗口。

## 2026-12-22 功能第二十三批

1.9.4（23）不变。新增 MSI 待复核记录、重启后手动检查及来源重新绑定预览，三语各 9 条。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新增依赖。按第十六批离线命令验证，日志 pending-updates.log。首次编译遇到数据类复制可见性警告，修正后桌面编译通过，领域 344、数据 216 项全部通过。临时文件模拟重开、旧版本残留、目标冲突、绑定变化、备份与无效记录。未实测系统重启、真实软件清单或窗口操作。

## 2026-12-22 功能第二十二批

1.9.4（23）不变。Windows 纳管 MSI 增加结果跟踪、版本复核和配置提取入口。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新增依赖。沿用第十六批离线命令，日志 msi-outcome.log。领域 344、数据 213 项全部通过，桌面编译成功。模拟测试覆盖取消、安装繁忙、重启、未知错误、清单读取失败、旧版本残留及标识变化。未运行真实安装程序、扫描个人软件或重启设备。

## 2026-12-22 功能第二十一批

1.9.4（23）不变。新增 Windows 纳管更新包核验和 MSI 独立安装确认，三语各 8 条资源。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新增依赖。沿用第十六批离线命令，日志 managed-install.log。领域 344、数据 211 项通过，桌面编译成功。模拟执行器验证取消、证据冲突、确认后变化、刷新失败、成功时只交接一次。未运行真实安装程序，未扫描个人软件或手测窗口。

## 2026-12-22 功能第二十批

1.9.4（23）不变。新增 Windows 纳管单项更新备份与下载，三语各 5 条资源。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新依赖。按第十六批离线命令验证，日志 managed-download.log。领域 344、数据 208 项全部通过，桌面编译成功。新增 4 项受控测试覆盖仓库变更、无摘要、下载中断、摘要或大小错误、备份替换和同名文件保护。未进行真实下载、安装或窗口走查。

## 2026-12-22 功能第十九批

1.9.4（23）不变。Windows 更新中心新增单项备份与二次核对，三语各 4 条资源。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新增依赖。沿用第十六批离线命令，日志 update-preparation.log。领域 344、数据 204 项全部通过，桌面编译成功。受控样例验证绑定、版本、资产或忽略状态变化时中止，第二个文件被替换时清理暂存并可重试。未实测联网及桌面交互，未操作个人软件。

## 2026-12-22 功能第十八批

1.9.4（23）不变。Windows 已纳管更新中心支持批量检查、忽略和取消忽略，三语各新增 8 个资源。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新依赖。沿用第十六批离线命令，日志 managed-updates.log。领域 344、数据 201 项通过，桌面编译成功。模拟验证同名跨来源、版本变化、冲突、缺失、部分失败及忽略记录持久化。未查询真实软件、未安装、未手测窗口。

## 2026-12-22 功能第十七批

1.9.4（23）不变。Windows 新增回退阻止原因和配置单独提取，三语资源各 8 条。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新依赖。沿用第十六批离线命令，日志 rollback-settings.log。领域 344、数据 198 项测试通过，桌面编译通过。新增样例覆盖同证书与身份冲突、缺失证据、损坏备份、确认后变更和嵌套目标目录。未实际降级或手测窗口。

## 2026-12-22 功能第十六批

1.9.4（23）不变。Windows MSI 产品和升级代码交叉核对，支持英简繁三语。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新增依赖。交接扩展检查因依赖等待占锁已中止，按 HANDOFF 核心命令增加 --offline --continue，日志 rollback-msi.log。领域 344、数据 194 项全部通过，含临时 MSI、模拟安装记录和参考冲突。桌面编译通过，Gradle 10 兼容性警告待处理。未扫描个人软件、未执行降级、未手测窗口。

## 2026-12-22 首次私有仓库交接

汇总第 1 至 15 批源码、现有玻璃界面、测试及三语资源，保留上游 Git 历史。补充 README、AGENTS、HANDOFF 与重构计划。版本仍为 1.9.4（23），环境沿用第十五批，无新依赖。核心 536 项测试与桌面编译见下。暂存差异检查通过，新增内容未命中常见凭证模式。全项目 JVM、Detekt 与架构检查另行启动，未作为通过项。当前 D 盘构建目录缺 Android API 37，未验收 Android、全平台、安装与打包。首次推送前新仓库尚无 origin/main，Spotless 的差异基准不可用。

## 2026-12-22 功能第十五批

1.9.4（23）保持不变。Windows 回退检查增加产品与版本提示，修正 PowerShell 传递 MSI 查询时的引号问题。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。领域 344、数据 192 项 JVM 测试通过，含系统 EXE、临时 MSI 数据库、同证书不同产品及文件替换。桌面编译通过。未安装或降级。

## 2026-12-22 功能第十四批

1.9.4（23）保持不变。Windows 备份候选包新增签名与可选证书比对，英简繁反馈。Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。领域 344、数据 188 项 JVM 测试通过，含系统 PowerShell 签名指纹、模拟同名异证、无签名、文件替换，composeApp:compileKotlinJvm 成功。未执行安装或回退。

## 2026-12-22 功能第十三批

版本保持 1.9.4（23），沿用 Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。新增 Windows 回退条件检查，复用备份校验、来源绑定、版本及架构匹配。领域层 344 项与数据层 185 项通过，新增 4 项受控测试，桌面编译、三份 XML 解析和 git diff --check 通过。未扫描真实软件，未执行回退或窗口验收。

## 2026-12-22 功能第十二批

版本保持 1.9.4（23），Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。增加手动选择旧安装包和配置文件、备份、只读校验及恢复至新目录。复用已有校验器，不引入新依赖。桌面构建成功，领域 344 项和数据 181 项通过。新增 5 个临时文件测试覆盖中文文件名、相同长度篡改、缺失及额外文件、清单变更、路径穿越和重名拒绝。三份 XML 解析及 git diff --check 通过。未执行真实升级、降级或窗口验收。

## 2026-12-22 功能第十、十一批

版本维持 1.9.4（23），沿用 Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。利用 VersionMath 增加可选本地版本比较，按来源核对绑定，拦截把已绑定项目当作首次安装的操作。增加绑定表上一版备份、预览及过期编辑检查。未引入依赖。桌面编译通过，领域 344 项、数据 176 项通过，含 6 项新增测试。三份语言资源各新增 8 条，XML 解析及 git diff --check 通过。只用模拟清单，不读取真实安装记录。未实测窗口交互、第三方升级或回退。

## 2026-12-22 功能第九批

版本仍为 1.9.4（23），Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。复用序列化、下载目录和摘要校验，提供手动恢复装机任务。新增 2 项测试，覆盖记录去重及非法地址、文件缺失、摘要变化、重复恢复和恢复后继续下载。领域层 344 项、数据层 170 项通过，桌面编译成功。三份资源文件解析及 git diff --check 通过。未实际安装、访问个人软件清单或验证窗口交互。

## 2026-12-22 功能第七、八批

- 版本保持 1.9.4（23），沿用 Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，无新增依赖。
- 已审阅的清单下载固定来源、文件和摘要，重试保留延迟安装策略，原文件消失不自动换包。待安装时重新校验摘要，同键冲突及重复安装请求受限。核对原版桌面端没有软件库入口，增加 Windows 装机下载队列，支持进度、暂停、继续、重试、移除和交给系统安装。
- 修复两处 Kotlin 冗余空值检查警告后，桌面编译成功。领域 344 项、数据 168 项通过。新增 6 项测试覆盖文件替换、重试、冲突、确认策略、取消、恢复校验及失效资源。三份语言资源 XML 和 git diff --check 通过。尚未验证真实联网下载、窗口交互或系统安装。

## 2026-12-22 功能第六批

版本保持 1.9.4（23），沿用第五批 Windows x64 环境及工具链。复用 DefaultDownloadOrchestrator，为符合条件的 GitHub EXE/MSI 增加逐项确认、跳过、取消和延迟安装队列。修复桌面确认框缺少 JTextArea 导入后编译通过。领域层 344 项、数据层 162 项通过，新增 2 项验证延迟安装策略、来源与摘要。三份资源 XML 均可解析。未实际下载或安装清单软件。

## 2026-12-22 功能第五批

版本保持 1.9.4（23），Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2。复用现有来源查询、架构识别及安装包排序，增加 Windows 清单预检、归属冲突检查和 GitHub 详情跳转。更正原计划中对跳过版本能力的判断。桌面编译通过，领域层 344 项和数据层 160 项全部通过，含 5 项新增测试。三份 XML 各新增 12 条资源，解析与 git diff --check 通过。未发送个人清单或运行安装。

## 2026-12-22 功能第四批

版本保持 1.9.4（23），沿用 Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，未增加依赖。桌面加入分类装机清单、显式备用来源、冲突检查、合并预览、非覆盖导出及上次备份恢复。桌面编译通过，领域层 344 项、数据层 155 项均通过，含 4 项新增测试。三份语言资源各新增 9 条，XML 解析及 git diff --check 通过。未运行实际安装和交互验收。

## 2026-12-22 功能第三批

版本保持 1.9.4（23），沿用第二批工具链。已核对本机 WinGet v1.30.320 的版本与 show 帮助，未引入二进制或第三方代码。文件菜单增加精确 ID 只读查询；清单支持来源手动指定、冲突拒绝、旧格式读取和原子保存。增加 4 项测试，领域层 344 项、数据层 151 项全部通过，桌面编译、三份 XML 解析和 git diff --check 通过。未查询个人软件、联网查询包或验收交互。

## 2026-12-22 功能第二批

- 1.9.4（23）保持不变。Windows x64、Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2，复用系统 Windows PowerShell 与已有摘要校验器，未安装额外依赖。
- 增加 Windows 签名、证书主体与摘要确认，安装前复查文件。先前默认接口方法绕过委托类的安装覆盖，改用可选能力接口。子进程限定系统模块目录，修复签名模块自动加载失败。
- 独立实现用户触发的 Windows 本地清单入口和勾选标识持久化，未关联到自动更新。补充两个中心共用管理层的目标架构与复用调研队列。
- 桌面编译通过，领域层 344 项与数据层 147 项通过，包括新增 8 项。系统签名读取及模拟清单验证通过。三份资源 XML 可解析。未扫描用户软件、运行安装包或验收窗口交互。

## 2026-12-22 产品命名

确认 Zentra（臻途），更新重构计划与交接说明。仅修改文档，版本仍为 1.9.4（23），Windows x64 环境与依赖不变。已读回核对命名及变更范围。

## 2026-12-22 功能第一批

- 1.9.4（23）未变更，环境和依赖同下。调整为先补功能、最后统一界面。按源码补齐重构计划及验收条件。
- Windows 默认选择先过滤格式与架构，再比较发布稳定性、架构和 MSI 优先级。搜索的本地资产筛选和发布平台识别纳入明确标注 Windows 与 portable 的 ZIP。文件选择器显示便携类型和 SHA-256 提供状态，新增中英文资源。
- :core:domain:jvmTest 和 :composeApp:compileKotlinJvm 成功，344 项通过，含新增 7 项。三份 XML 解析及 git diff --check 通过。未重启旧预览窗口，未实测远端搜索、安装或更新。

## 2026-12-22

- 基线 efda5302c，版本 1.9.4（23）保持不变。仅修改 z 中的开发副本。
- Classic 共享页面增加渐变背景、卡片透光与边缘高光、按压局部放大和弹簧回弹，底部导航增加描边。未设置主题时默认 Classic，保留已保存的 Manga 和 Classic。新增偏好解析测试。
- 七端路线及无官方包时的 Windows 隔离构建试点见 [重构计划](docs/REFACTOR_PLAN.md)。未实现自动构建或安装第三方项目。
- Windows x64，Temurin 21.0.13.1+2、Gradle 9.8.1、Kotlin 2.4.20、Compose 1.12.2、Ktor 3.6.0、Room 2.8.4。已核对 JDK、Gradle 包与包装器 SHA256，git diff --check 通过。
- :composeApp:compileKotlinJvm 首次构建成功，226 项任务。:core:domain:jvmTest 共 337 项通过，无失败、错误或跳过。:composeApp:run 启动后窗口响应正常，日志确认加载了仓库信息。未验证逐屏效果、性能与完整安装流程。
