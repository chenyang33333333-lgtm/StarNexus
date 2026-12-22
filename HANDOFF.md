# 交接

正式产品名为 Zentra，中文名为「臻途」，双语展示用「Zentra（臻途）」，不加 Store。工程标识和界面仍可见上游名称。模块命名、包名、签名及数据目录待单独确认。保留上游 Komi Store 归属和 Apache-2.0 许可。功能优先，UI 最后。

## 2026-12-22 接手入口

私有仓库 [chenyang3333333/Zentra](https://github.com/chenyang3333333/Zentra) 的 main 为开发主线。上游基线为 komi-store/komi-store 的 efda5302c9c4cdf164c0a95a2420e238aaa739bb。版本沿用 1.9.4（23），未发布 Zentra 安装包。本机只在 `D:\Komi Store\z` 开发，旁边的原始源码和旧版预览不属于交付范围。

1. 新电脑先用有权限的账号登录 GitHub，在空目标路径执行 `gh repo clone chenyang3333333/Zentra z`，进入 z。已有副本先看 `git status -sb`、`git remote -v` 和 `git branch -vv`，确认干净且跟踪 origin/main 后执行 `git pull --ff-only`。发现分叉或本地改动先保留，禁止覆盖。
2. 新克隆如需跟踪上游，用 `git remote add upstream https://github.com/komi-store/komi-store.git`。不要向 upstream 推送。读取 [项目规则](AGENTS.md)、[架构和逐项验收](docs/REFACTOR_PLAN.md)、[日志](DEVLOG.md)。README 下半部分是上游说明。
3. 按本文末尾「复现」配置进程环境，再运行验证命令。私有 GitHub 仓库不含 SDK、凭证、用户数据或桌面预览环境。依赖由版本目录与模块脚本声明，未发现提交的 Gradle 依赖锁文件。构建前核对 Wrapper 和版本目录，勿自行升级。

## 第十五批后的工作清单

下表按接手顺序排列。已有能力包括上游复用和本地实现，未实际验收的环节单独列出。历史批次内的“下一步”只反映当时状态。

| 范围 | 已有能力 | 继续开发与验收 |
| --- | --- | --- |
| Windows 恢复 | 手动文件备份、校验、恢复到新目录，绑定、架构、摘要、签名、产品名和版本检查 | 优先核对稳定产品标识、来源及降级支持。未知或冲突时仅提示。用受控样例验证换证、同名不同产品、取消和执行前替换。独立授权后才可执行，失败保留备份及恢复路径 |
| 更新中心 | 绑定版本比较、上游忽略版本和更新入口 | 明确更新归属，接通更新前配置与旧包备份、批量检测、一键更新、忽略与失败恢复。验证部分失败可单独重试 |
| 装机与纳管 | Windows 自选纳管、分类清单导入导出、预检、GitHub 队列及手动恢复历史 | 走查真实窗口和重启恢复，补跨机重选、批量安装、目录自选、便携应用、快捷方式和数据目录。未选项目不动 |
| 搜索与下载 | GitHub、Codeberg、Forgejo 基础，WinGet 查询，架构筛选、续传、镜像测速 | 接入 GitLab、Scoop，验证 Gitea 和 WinGet，统一搜索去重与跨源冲突处理。补分段下载、镜像切换及摘要失败测试 |
| 可信详情 | SHA-256、签名及发布者检查基础 | 展示来源、官方包、可构建性、中文、便携、安装难度、签名、更新日期、维护状态、归档、异常、权限、许可与商用依据。缺证显示未知 |
| 源码构建 | 规划阶段 | 优先官方兼容包。确认缺包才分析固定提交，验证许可、依赖、隔离、凭证隔离、打包、签名和复验。标明非官方、单独授权安装、记录更新和失败路径。本地或云端选型待验证 |
| 替代品和运行环境 | 待开发 | 开源替代品中心、符合条件的沙盒试用、.NET、Java、Python、VC++、WebView2 检测和经确认补齐 |
| AI 与日常功能 | 收藏、自动翻译、窗口内搜索已有基础 | 自配 API 或本地模型、介绍、语义搜索、对比、推荐、中文更新摘要、健康分析和构建建议。补全局快捷键、合集、同步冲突处理、托盘和翻译降级 |
| 平台与 UI | Windows JVM 验证，已有部分玻璃效果 | 复测 macOS、Linux、Android，补 iOS、iPadOS 和 Web Compose/Wasm，共七端，暂缓鸿蒙。最后统一 Nollie Client 风格卡片和内容区，补强度、低功耗、主题、背景、强调色及性能对比 |

## 代码入口

- `composeApp/src/jvmMain` 的 DesktopApp、WindowsActions、SetupListDialog、SetupCheckDialog、SetupQueueDialog、UpdateBackupDialog 负责桌面入口和交互。
- `core/data/src/jvmMain` 的 services/external 下，WindowsInventory、WindowsSource 和 BoundVersion 处理纳管与来源。SetupList、SetupCheck、SetupHistory 处理装机。UpdateBackup、BackupAssessment、BackupSigner、BackupProduct 处理恢复检查。相应测试在 jvmTest。
- 下载调度查看 DefaultDownloadOrchestrator、DownloadSpec 和 DesktopInstaller。匹配规则查看 AssetSelector 与 AssetPlatform。资源在 core/presentation/src/commonMain/composeResources。修改前核对 [检查规范](docs/agents/checks.md)。

## 最新进度（2026-12-22 功能第十五批）

回退检查在签名有效时只读提取 EXE/MSI 产品名和版本，与本地显示名及备份版本比对。沿用第二批环境与验证命令，日志 rollback-product.log，536 项 JVM 测试和桌面编译通过。未手动验收窗口。下一步验证稳定产品标识、明确降级支持条件及独立授权。名称相符不能授权执行。

## 历史进度（2026-12-22 功能第十四批）

Windows 更新备份与恢复 → 检查回退条件，有候选包时可选可信 EXE/MSI，取消仅检查候选。使用 Authenticode 和签名证书 SHA-256，不依据注册表名称认定发布者。仅做只读诊断。沿用第二批环境与命令，日志 rollback-signature.log，532 项 JVM 测试通过，桌面编译通过。未手动走查弹窗。

下一步用受控样例验证产品与版本归属、降级支持及独立授权。执行前仍须重新校验文件，不能复用本次诊断作为执行许可。

## 历史进度（2026-12-22 功能第十三批）

Windows 文件菜单 → 更新备份与恢复 → 检查回退条件。用户确认读取后，只有本地文件校验通过且来源唯一绑定时才查询卸载记录。按本机绑定 ID 核对版本，区分同版、旧版候选、过新或无法判断。候选仅按名称、架构及大小筛选，不保证身份和可降级性，不运行旧包。

沿用第二批验证命令，日志 rollback-check.log，529 项 JVM 测试通过。下一步用受控样例实现候选包签名与可信发布者关联、独立更新授权，保留更新失败的恢复路径。预览窗口已经退出，尚未实测新增对话框。

## 历史进度（2026-12-22 功能第十二批）

开发版 Windows 文件菜单 → 更新备份与恢复。手动指定来源、版本和最多 128 个名称不重复的普通文件，保存至用户指定目录下的 Zentra-backup-随机标识。备份包含明文副本及 zentra-backup-v1.json，可能含敏感配置，应保存在私有目录。校验仅比较本地清单，无法证明发布者身份。恢复选择备份目录和目标父目录，确认后生成 Zentra-restored-随机标识，不覆盖现用配置，不执行旧包。

第二批验证命令已通过，日志 update-backup.log，525 项 JVM 测试通过。下一步核对受控更新的独立授权、已绑定来源和备份关联，再验证旧版本可用性与回退限制。不要使用个人软件做实验。官方便携版与开发副本分离。

## 历史进度（2026-12-22 功能第十、十一批）

Windows 装机清单预检新增默认关闭的本地版本比较选项。按已保存的来源匹配，仅比较清晰的数字版本，备用来源不继承归属。新装任务入队时检查草稿和已保存的关联，恢复、重试及安装前复核已保存绑定。已有绑定暂不从新装队列更新。

修改软件绑定时会保留 windows-selection.txt.bak，位于与原文件相同的应用数据目录。备份含来源标识，须按私有数据处理。通过本地软件选择窗口预览上一版，仅影响可见项，保存后生效。发生并发修改时重新打开窗口。该备份仅涵盖绑定，不包含第三方软件或其配置。

验证日志 bound.log 和 binding-backup.log，第二批命令执行成功，520 项 JVM 测试通过。下一步独立实现受控更新预案和配置备份、恢复校验，明确区分更新授权和新装授权。继续按计划推进桌面交互验证及其他功能。旧预览进程已退出。

## 历史进度（2026-12-22 功能第九批）

Windows 文件 → 装机下载队列 → 恢复下载记录。当前只保留最近 200 个清单任务的项目及发布资源元数据，位置为应用数据目录 setup-history-v1.json。文件可能含私有项目名，应与其他本地数据一并加密备份。恢复时退出程序后先备份现有文件再还原。记录不包含用户下载目录绝对路径。只恢复用户选择的任务，按当前下载目录重建文件名，文件存在时复核大小和 SHA-256，文件缺失时保持暂停。不会自动安装。历史记录仅为本地参考，不能代替发布者核实。移除当前任务会同步移除相应历史项，保留磁盘文件。

使用第二批命令，restore.log 记录编译成功；344 + 170 共 514 项测试通过。旧窗口未重启。下一步验证 Windows 桌面窗口操作，完善已安装软件和仓库身份绑定及更新归属、备份与回退，继续推进计划其他模块。不要扫描或改动用户个人软件。

## 历史进度（2026-12-22 功能第七、八批）

使用第二批验证命令，日志 lifecycle.log 与 setupqueue.log。桌面编译及 512 项 JVM 测试通过。Windows 文件菜单新增装机下载队列，仅显示当前会话经清单确认的任务。选中行后可暂停、继续、重试或安装，移除保留磁盘文件。交给 Windows 后不推断安装成功。遇到发布资源失效应回清单重新预检，不能将原确认沿用至替换包。

原版 Apps 软件库仅 Android 可见，Windows 尚未持久化所有未纳管的新任务。数据库中已有待安装记录可复核保存的摘要。下一步补齐清单队列断点持久化和恢复时的路径及身份核对，再以受控样例验证菜单操作及重复启动。未重启旧开发窗口，未进行实际安装。继续按重构计划推进，功能优先。

## 历史进度（2026-12-22 功能第六批）

预检结果支持多选后逐项确认。仅接入带有效格式 SHA-256、正式发布地址和明确 ID 的 GitHub 安装包。按仓库检查已纳管记录和已有任务，使用 DeferUntilUserAction。跳过只影响当前项，取消停止后续确认，已入队项目保持原状。清单自身不执行安装。实际联网、下载后待安装入口与失败重试仍需端到端验收。

验证日志 queue.log，桌面编译通过，共 506 项 JVM 测试通过。下一步优先通过模拟下载验证延迟安装入口和重试、同名不同源冲突及已下载文件被替换的处理，再推进剩余模块。

## 历史进度（2026-12-22 功能第五批）

Windows 文件菜单 → 装机清单 → 检查安装包，选择 1 至 20 个来源后才查询。使用本地已保存的手动绑定，不触发系统扫描。结果可跳转 GitHub 项目，未保存的编辑仍留在清单窗口。关闭进度窗口可停止后续查询，当前网络请求可能继续至返回或超时。Codeberg 复用现有缓存，空响应显示未知。预检不代表通过签名或项目归属认证。

按第二批命令复测，日志 preflight.log，504 项 JVM 测试通过。未进行真实联网和界面交互验收。后续衔接逐项确认和下载队列，优先复用 DefaultDownloadOrchestrator，核对失败重试、跨源归属和现有跳过版本功能。保留其他模块的验收范围。

## 历史进度（2026-12-22 功能第四批）

桌面“文件 → 装机清单”按行编辑分类、首选来源与备用来源，例如「工具 | winget:Microsoft.PowerToys | github:microsoft/PowerToys」。从文件或 Windows 已保存的来源合并时先预览，确认保存才替换本地清单。导出采用 Zentra-Setup-List/1 格式，仅新建文件。导出前检查分类和私有仓库名称。没有绑定的软件不会随来源导入。

数据放在 DesktopAppDataPaths.appDataDir() 的 setup-list.zentra 及其 .bak 文件，按原数据目录一并备份。正常时可预览备份后保存恢复。主文件损坏时先退出并另存故障文件，复制备份为主文件后再启动。该清单与旧版 ExportedAppList 分离，未改变原导入导出接口。

沿用第二批验证命令，setup.log 对应桌面编译及 499 项 JVM 测试通过。未实测桌面菜单。后续优先补齐跨源身份核实、装机预检与逐项确认，保留现有下载校验和授权，不根据清单静默安装。继续推进计划中的剩余模块。

## 历史进度（2026-12-22 功能第三批）

沿用下方环境及测试命令，日志 D:\开发环境\KomiBuild\source.log。495 项通过。文件菜单可输入 WinGet ID 精确查询，不自动接受源协议。清单每行兼容旧标识，可附加制表符和手动来源。清空来源解除绑定，重复来源拒绝写入。来源未经核实，不授权安装。文件现在可能含仓库名称，需按私有数据备份。WinGet 别名缺失或路径重定向时会反馈不可用。

继续按 docs/REFACTOR_PLAN.md 的模块与验收条件逐项开发。下一步补全跨源归属与可恢复的分类装机清单，再覆盖下载、更新与回退，不能将局部测试视作整体验收。旧预览未重启。用户要求全部完成再审查。

## 历史进度（2026-12-22 功能第二批）

遵循“取百家之长，补自身短板，避免重复造轮子”。每个模块先盘点，再比较接入、借鉴和自研。候选工具需查维护、许可、平台、凭证和隔离条件，先做最小验证。统一应用中心与 AI 智能中心共用应用管理层，AI 仅建议，官方兼容包优先，缺包时由管理层评估隔离构建。Windows 首发，功能优先，UI 最后。详见 [目标架构及调研队列](docs/REFACTOR_PLAN.md)。

Windows EXE/MSI 安装走 WindowsPackageReview，摘要由支持该能力的下载入口传递，未提供时仅展示本地值。签名查询使用 Windows PowerShell 5.1 自带模块，仅调整子进程 PSModulePath。签名有效仍需核对证书主体与目标项目是否对应。未签名必须明确确认，异常及摘要冲突禁止启动。检查与系统打开之间仍有文件竞争窗口。

在“文件”菜单选择已安装的 Windows 软件，确认后才查询当前用户和本机卸载项。选择记录存入开发环境 APPDATA 下 Komi-Store/windows-selection.txt，备份恢复同数据目录。文件仅含注册表项路径的 SHA-256 标识。取消不写入，取消勾选可移出本次可见项。尚未接入软件库的仓库归属和更新绑定，不能识别所有便携版或商店程序。不要将原有自动扫描接口直接连接到手动清单。

验证命令为 .\gradlew.bat :core:domain:jvmTest :core:data:jvmTest :composeApp:compileKotlinJvm --max-workers=4。最新日志为 D:\开发环境\KomiBuild\win3.log。491 项通过，未实测真实软件扫描、安装与对话框。下一步用受控清单验证跨源身份匹配和手动绑定，继续补全可信来源与更新归属。

## 历史进度（2026-12-22 功能第一批）

先补功能，最后打磨界面。Windows 默认选包、显式便携 ZIP 分类、发布摘要提示已接入。日常验证命令见下，最新结果为桌面编译通过、344 项领域测试通过。已打开的旧窗口需重启才能加载改动。验收时在文件列表比对提供与缺失 SHA-256 的条目，验证只有便携 ZIP 的项目在本地平台筛选中的表现。后端索引是否收录此类项目仍待核对。

未授权操作个人软件、上传或发布。DesktopExternalAppScanner 为占位实现。ZIP 仅作为发布资源，不自动运行。自动构建见计划，暂未执行。

## 当前范围

在 D:\Komi Store\z 开发。原始源码目录为独立仓库，禁止用开发版覆盖。当前是 Windows 玻璃样式的第一轮改造，沿用原有应用图标和标识。其余平台与无包构建见 [重构计划](docs/REFACTOR_PLAN.md)。真实背景模糊、低功耗切换、性能及七端验收仍待完成。

## 复现

首轮开发窗口启动成功。项目没有跟踪 Gradle 依赖锁文件，升级前检查版本目录与各模块配置。构建日志位于 D:\开发环境\KomiBuild 下的 build.log、run.log 和 batch2.log。

Windows x64，使用 [Adoptium Temurin 21](https://adoptium.net/temurin/releases/?version=21) 的 Windows x64 JDK 21.0.13.1+2 ZIP，按官方摘要校验后解压。Gradle 9.8.1 由 gradle/wrapper/gradle-wrapper.properties 固定，使用项目包装器。Kotlin 2.4.20、Compose 1.12.2、AGP 9.4.1 和其他版本见 gradle/libs.versions.toml。仓库源见 settings.gradle.kts，依赖见各模块 build.gradle.kts 与 build-logic/convention。Android 构建另需通过 Android Studio SDK Manager 准备 API 37。可选 GitHub 登录配置 GITHUB_CLIENT_ID 写入未跟踪的 local.properties，勿提交凭证。

在项目根目录以 PowerShell 运行，环境变量仅限当前进程。

```powershell
$d = 'D:\开发环境\KomiBuild'
$env:JAVA_HOME = "$d\jdk-21.0.13.1+2"
$env:GRADLE_USER_HOME = "$d\gradle"
$env:ANDROID_HOME = "$d\android"
$env:ANDROID_USER_HOME = "$d\android-user"
$env:TEMP = "$d\tmp"
$env:TMP = $env:TEMP
New-Item -ItemType Directory -Force -Path $env:TEMP | Out-Null
.\gradlew.bat :composeApp:compileKotlinJvm :core:domain:jvmTest :core:data:jvmTest --max-workers=4
$env:APPDATA = "$d\preview\roaming"
$env:LOCALAPPDATA = "$d\preview\local"
.\gradlew.bat :composeApp:run --max-workers=4
```

Windows 常规打包任务为 :composeApp:packageMsi 与 :composeApp:packageExe，需另备兼容 jpackage 的 WiX 工具链。未验证打包与单文件 EXE。关闭应用后将开发环境 APPDATA 下的 Komi-Store 整目录加密备份，恢复前保存现有目录，使用同一用户和兼容版本恢复。不要在版本库中保存数据库和登录信息。源码与未提交变更需独立备份。
