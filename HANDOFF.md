# 交接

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

### 下一轮验收方法

- 从“调整”左列和顶部菜单分别打开同一工具，核对输入、确认、取消、Esc、Tab 顺序及关闭后的焦点恢复。进度窗口关闭时核对任务状态，使用隔离样本，避免改动个人软件。
- 检查边缘缩放、拖动贴边、双击标题栏、最大化与还原图标。普通窗口核对内外圆角，最大化核对四边无缝。对照浅色和深色，在 100%、125%、150%、200% 缩放下检查长文本、按钮和滚动区域。
- 分别模拟冷缓存、已有缓存、网络超时和翻译失败。用相同的 100 条结果对比完整、轻量和关闭三档的帧耗时、内存及 GPU 占用，记录机器配置与实测结果。现有 JVM 测试未覆盖上述视觉验收。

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

详情页智能分析会提示本机缺少的项目运行库。RuntimeRequirements 按附件名和 README 推断 .NET、Java、Python、Visual C++、WebView2 需求，RuntimeStatusRepository 在 Windows 上读取注册表给出已安装类别，未知时不产生结论；缺口显示为 RUNTIME_MISSING 需复核项并附推断依据。实现分布在 core/domain 的 system/RuntimeRequirements.kt 与 repository/RuntimeStatusRepository.kt、core/data 的 DesktopRuntimeStatusRepository.kt 与 AndroidRuntimeStatusRepository.kt、详情页的 DetailsViewModel 与 sections/ProjectAnalysis.kt。三语各新增 7 条，补登 whatsnew 41。

桌面 JVM 编译通过，JVM 测试 823 项通过，spotlessApply 通过，调整页与详情页模块 detekt 通过。未实测详情页真实显示与真实项目的推断准确度；composeApp、core:domain、core:presentation、core:data 的 detekt 历史欠账未处理；Android 侧、konsist-test、lint 与 stabilityCheck 未验证。下一步由用户在详情页验收，再按误报情况收紧推断规则。

本机工具：Git 在 D://DevEnv//Git//cmd//git.exe（已加入用户 PATH，2026-12-25 由 D://GIT 迁入），JDK 与 Gradle 在 D://DevEnv//KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 73 批已本地提交，第 73 批提交为 ed2c6691。本地 main 领先跟踪分支 origin/main，是否推送由用户决定。
## 2026-12-25 功能第七十三批 | 2.1.1（40） | 设置页 AI 解读入口

调整页「网络连接」分组新增「AI 解读」入口，进入子页配置 OpenAI 兼容接口地址、模型和可选密钥，可清除已保存的密钥。子页与详情页的 AI 对话框共用 AiAnalysisRepository。实现位于 feature/tweaks 的 aisettings 包，路由为 AiSettingsScreen。三语各新增 4 条，补登 whatsnew 40。

桌面 JVM 编译通过，JVM 测试 812 项通过，spotlessApply 通过，调整页模块 detekt 通过。未实测子页真实显示与 KSafe 本机读写，本批未新增 ViewModel 测试。detekt 在四个模块仍有历史欠账，本批文件无发现；Android 侧、konsist-test、lint 与 stabilityCheck 未验证。下一步由用户在设置页验收，再做运行依赖缺口并入分析结论。

本机工具：Git 在 D://DevEnv//Git//cmd//git.exe（已加入用户 PATH，2026-12-25 由 D://GIT 迁入），JDK 与 Gradle 在 D://DevEnv//KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 72 批已本地提交，第 72 批提交为 9c0f05fd。本地 main 领先跟踪分支 origin/main，是否推送由用户决定。

## 2026-12-25 功能第七十二批 | 2.1.0（39） | 发布者记录查看与清除

Windows 菜单新增「发布者记录」，可查看 publishers-v1.tsv 的全部记录并多选清除，确认框列出将被清除的来源。清除后同一来源的证书变化不再阻止安装，下次安装重新按首次出现处理。实现在 composeApp 的 PublisherRecordsDialog.kt，数据层沿用 PublisherLedger，仅把记录文件位置公开为 file。三语各新增 9 条，补登 whatsnew 39。

桌面 JVM 编译通过，JVM 测试 812 项通过，spotlessApply 通过。未实测对话框真实显示与真实记录文件的清除。detekt 的历史欠账未处理，本批新文件无发现；Android 侧、konsist-test、lint 与 stabilityCheck 未验证。下一步由用户在产生记录后验收此入口，再做运行依赖缺口并入分析结论，或设置页的统一 AI 入口。

本机工具：Git 在 D://DevEnv//Git//cmd//git.exe（已加入用户 PATH，2026-12-25 由 D://GIT 迁入），JDK 与 Gradle 在 D://DevEnv//KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 71 批已本地提交，第 71 批提交为 3bc17e52。本地 main 领先跟踪分支 origin/main 两个提交，是否推送由用户决定。

## 2026-12-25 功能第七十一批 | 2.0.9（38） | 智能分析扩展证据与可选 AI 解读

详情页智能分析的本地证据已扩展，并加入可选的 AI 解读。ProjectEvidence 把归档、复刻、许可证、最近推送、最新正式发布、预发布、空发布和校验文件纳入 ProjectAnalysis，结论仍由本地规则给出，风险优先。AI 解读通过 AiAnalysisRepository 调用 OpenAI 兼容接口，地址限 https 或本机 http，发送前预览出站内容并经确认，出站内容只有公开项目事实，密钥经 KSafe 存入 tokens 实例，设置存入 prefs 实例。AI 结果只作参考，不改变本地结论，无权安装。UI 在 sections/ProjectAnalysis.kt、AiInterpretationDialogs.kt 与 AiInterpretationDialogContent.kt，三语各新增 31 条，补登 whatsnew 38。

桌面 JVM 编译通过，JVM 测试 811 项通过，spotlessApply 通过。未验收：对话框真实渲染、真实 AI 服务请求、KSafe 本机读写、Android 侧、konsist-test、lint 与 stabilityCheck。detekt 在四个模块因历史欠账不通过，本批文件无发现。下一步由用户验收详情页并提供密钥验证真实服务，再考虑设置页的 AI 入口与 detekt 历史欠账。

本机工具：Git 在 D://DevEnv//Git//cmd//git.exe（已加入用户 PATH，2026-12-25 由 D://GIT 迁入），JDK 与 Gradle 在 D://DevEnv//KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 70 批已本地提交，第 70 批功能提交为 d5e8afc7。本地 main 与跟踪分支 origin/main 指向同一提交（2e2276ff），未联网 fetch 核实；是否推送由用户决定。

## 2026-12-24 功能第七十批 | 2.0.8（37） | AI 智能中心最小版

详情页在来源证据与可运行性之后新增「智能分析」。core:domain 的 ProjectAnalysis 以 SourceEvidence、Runnability 和星标数生成四级结论与类型化发现：异常发布证据为风险，维护停滞、低关注度和无匹配包需复核，至少两项正面证据且无警示才显示未见明显异常，其余为证据不足。逐条展示依据并声明本地规则不构成安全保证、不自动决定安装。无外部 AI 服务、凭证或新增请求。

状态经 DetailsViewModel.observeProjectAnalysis、RawDetailsState、RawDetailsStateMapper 到 DetailsState，UI 为 sections/ProjectAnalysis.kt。三语各新增 15 条，补登 whatsnew 37。

桌面 JVM 编译通过，domain 374、data 341 项通过，spotlessApply 通过。新增七项领域测试。已重新启动应用并加载 RustDesk、OpenCode 详情，进程正常退出，启动日志无错误；智能分析区块的实际显示尚未获得用户视觉确认，本机无 Android SDK。下一步由用户验收详情页，再做发布者记录查看/清除，或扩展本地分析证据。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 70 批已本地提交，第 70 批功能提交为 d5e8afc7。本次仅修订交接与开发日志，不升版。

## 2026-12-24 功能第六十九批 | 2.0.7（36） | 运行依赖检测独立入口

Windows 菜单新增「运行依赖检测」（showRuntimeInventory，RuntimeDialog.kt），直接扫描注册表列出五类运行时，未检测到的明确标注，并附便携版不写注册表的说明。RuntimeInventory 新增 missing()。三语各新增 2 条，补登 whatsnew 36。

起因是用户以为本机没有任何运行依赖；实测 .NET 8.0.21、.NET Framework 4.8.1、WebView2 159、VC++ 14.42 都在，PATH 的 python 是商店占位符，Java 未入 PATH。识别规则无需修改，问题是入口太隐蔽。

桌面 JVM 编译通过，domain 367、data 341 项通过，spotlessApply 通过。用户已实测运行依赖检测对话框与详情页区块，结果正常。下一步可做发布者记录查看/清除，或 AI 智能中心最小范围。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 68 批已本地提交，第 69 批未提交，远端 origin 未推送。

## 2026-12-24 功能第六十八批 | 2.0.6（35） | 统一可运行性判断

详情页新增「可运行性」区块：本机可安装（含建议包名）、无匹配安装包（区分平台不匹配与架构不匹配）、暂无法判断；未选中发布时隐藏。判定在 core:domain 的 Runnability.assess，输入复用 DetailsViewModel 的 installableAssets、primaryAsset、releasePlatforms、devicePlatform，observeRunnability 负责写状态，UI 为 sections/Runnability.kt。三语各新增 7 条，补登 whatsnew 35。

桌面 JVM 编译通过，domain 367、data 340 项通过，spotlessApply 通过。未实测真实渲染；运行依赖缺口未并入结论。下一步可做发布者记录的查看/清除界面，或评估 AI 智能中心最小范围。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 67 批已本地提交，第 68 批未提交，远端 origin 未推送。

## 2026-12-24 功能第六十七批 | 2.0.5（34） | 自建 Forgejo 来源键

WindowsSource.parse 支持 forgejo:主机/所有者/仓库（可带端口、支持 localhost），主机须含点号或为 localhost，所有者与仓库沿用段校验。WindowsInstallSourceBinder.sourceFor 对其他主机生成 forgejo 键，自建实例的安装可以绑定来源。既有 provider 行为不变，联合搜索的来源合法性检查也随之通过。

桌面 JVM 编译通过，domain 362、data 340 项通过，spotlessApply 通过。补登 whatsnew 34。未实测真实自建 Forgejo 的查询、安装与绑定。下一步可开始统一可运行性判断，或评估 AI 智能中心的最小可用范围。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 66 批已本地提交，第 67 批未提交，远端 origin 未推送。

## 2026-12-24 功能第六十六批 | 2.0.4（33） | WinGet 与 Scoop 的来源证据

SourceEvidence.catalog(sourceKey) 支持 winget:、scoop: 键，归属 CATALOG、host 为目录名、发布者为包标识、维护状态未知；非法键返回 null。Windows 目录批量安装的逐包复核（WinGetInstallDialog.reviewWinGetBatch）新增来源证据行，详情页归属文案支持目录类型。三语各新增 1 条，补登 whatsnew 33。

桌面 JVM 编译通过，domain 362、data 336 项通过，spotlessApply 通过。未实测真实目录复核界面；目录维护状态固定未知（清单无上游推送时间）。下一步可扩展 WindowsSource 支持自建 Forgejo，或开始统一可运行性判断。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例，本机无 Android SDK。第 57 至 65 批已本地提交，第 66 批未提交，远端 origin 未推送。

## 2026-12-24 功能第六十五批 | 2.0.3（32） | 普通下载安装的来源绑定

桌面端从详情页安装成功后自动绑定来源：github/codeberg/gitlab 生成来源键，本机清单按规范化名称唯一匹配后写入，重名、无匹配、来源冲突都跳过。绑定后软件进入更新中心并关联发布者记录。

接口在 core:domain 的 InstallSourceBinder，实现为 WindowsInstallSourceBinder（core:data jvmMain），WindowsInventory 新增 bind/bindTo；Android 在 PlatformModule.android.kt 注册空实现，DetailsViewModel 增加 installSourceBinder 参数并在非 Android 安装成功后调用，ViewModelsModule 同步加 get()。补登 whatsnew 32。

桌面 JVM 编译通过，domain 360、data 336 项通过，spotlessApply 通过。本机无 Android SDK，Android 编译未验证；自建 Forgejo 无来源键格式，仍跳过。未实测真实安装绑定与名称匹配准确率。下一步可扩展 WindowsSource 支持自建 Forgejo，或把 WinGet、Scoop 目录纳入来源证据模型。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例。第 57 至 64 批已本地提交，第 65 批未提交，远端 origin 未推送。

## 2026-12-24 功能第六十四批 | 2.0.2（31） | 详情页并入异常发布证据

来源证据区块新增三类异常提示：发布者与所有者不一致、发布时间在未来、全部发布里重复版本标签，逐行以错误色显示。判定在 SourceEvidence.Notice（PUBLISHER_MISMATCH / FUTURE_RELEASE / DUPLICATE_TAG），DetailsViewModel 的监听输入扩展为仓库、选中发布、全部发布标签，发布时间用 kotlin.time.Instant 解析，失败按无证据。三语各新增 3 条，补登 whatsnew 31。

桌面 JVM 编译通过，domain 360、data 331 项通过，spotlessApply 通过。未实测真实异常仓库渲染；Windows 更新链路的 ReleaseEvidence 保留独立实现用于更新前复核。下一步可做普通下载安装的来源绑定（消除发布者恒为未知），或把 WinGet、Scoop 目录纳入同一证据模型。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例。第 57 至 62 批已本地提交，第 63、64 批未提交，远端 origin 未推送。

## 2026-12-24 功能第六十三批 | 2.0.1（30） | 详情页统一来源证据

详情页新增「来源证据」区块：托管平台、发布归属、维护状态、发布者。官方/第三方只在 GitHub、Codeberg、GitLab 上按发布者与所有者是否一致判定，其他 Forge 主机记为自建，缺证据显示未知；维护状态按最近推送，超过一年未提交为停滞，缺时间或未来时间为未知。

模型在 core:domain 的 SourceEvidence，DetailsViewModel.observeSourceEvidence 监听仓库与选中发布后写入 RawDetailsState，经 RawDetailsStateMapper 到 DetailsState，UI 为 sections/SourceEvidence.kt，在 DetailsRoot 统计区之前。三语各新增 12 条，补登 whatsnew 30。

桌面 JVM 编译通过，domain 358、data 331 项通过，spotlessApply 通过（Compose 函数命名已修正）。未实测真实渲染与多来源判定；WinGet、Scoop 目录证据未纳入同一模型。下一步可把 Windows 侧的 ReleaseEvidence 异常提示（发布者变更、重复 tag、未来日期）并入同一区块，或回到普通下载安装的来源绑定。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射；构建前需关闭运行中的桌面实例。第 57 至 62 批已本地提交，第 63 批未提交，远端 origin 未推送。

## 2026-12-24 功能第六十二批 | 2.0.0（29） | 更新失败后的上一版恢复

托管 MSI 更新失败时核验备份清单，存在完整旧版安装包则提供「恢复上一版」，提示旧版安装程序可能拒绝降级，确认后以 msiexec /i /qn /norestart 重装并核对注册表版本。结果为已恢复、失败、未核实、无法恢复四种，备份损坏或无旧版安装包不提供入口。原有设置文件恢复不变。

逻辑在 core:data 的 UpdateRecovery，界面在 ManagedUpdatesDialog 的 offerMsiRecovery（reviewManagedUpdate 失败分支调用）。三语各新增 6 条，补登 whatsnew 29。版本由 1.9.9 进位到 2.0.0。

桌面 JVM 编译通过，domain 352、data 331 项通过，无失败或跳过，已执行 spotlessApply。未实测真实 MSI 更新失败与降级。下一步可做详情页统一来源证据，或处理普通下载安装缺少来源绑定导致发布者永远显示未知的问题。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射。第 57 至 61 批已本地提交，第 62 批未提交，远端 origin 未推送。构建前需关闭正在运行的桌面实例，否则类文件被替换会让旧进程崩溃。

## 2026-12-24 功能第六十一批 | 1.9.9（28） | 系统级全局搜索热键

Windows 下用 JNA 注册系统级热键（默认 Ctrl+Shift+Z），任意窗口或托盘状态触发都会唤回主窗口并跳到搜索页。注册在独立守护线程的消息循环中，退出或更换组合时注销旧热键。

Windows 菜单新增「全局搜索热键」对话框：启停、预设组合选择、占用时提示冲突。配置写入 global-hotkey.properties（DesktopAppDataPaths.appDataDir()）。解析与修饰键位在 core:domain 的 GlobalHotkey，持久化在 GlobalHotkeyStore，注册在 desktop/WindowsGlobalHotkey.kt。三语各新增 4 条，补登 whatsnew 28。

桌面 JVM 编译通过，domain 352、data 325 项通过，无失败或跳过，已执行 spotlessApply。未实测真实热键注册与占用冲突，需重启应用人工验收。下一步回到更新闭环的自动备份与失败恢复，或开始详情页的统一来源证据。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射。第 57 至 59 批已本地提交，第 60、61 批按用户要求暂未提交，远端 origin 未推送。

## 2026-12-24 功能第六十批 | 1.9.8（27） | Windows 托盘与关闭闭环

Windows 下注册系统托盘图标（打开主窗口、退出、双击唤回，提示文字带进行中任务数）。关闭窗口或退出时按 DownloadOrchestrator 阶段判断：有任务进行中会给出转到托盘继续、取消任务并退出、返回；无任务直接退出。转到托盘只隐藏窗口，任务继续；取消并退出先逐个取消活动任务。不支持托盘的系统只给取消并退出与返回。

核心逻辑在 core:domain 的 TrayExitPolicy（计数、关闭判断、可选项、活动键清单），托盘实现为 composeApp 的 desktop/TraySupport.kt，关闭确认在 TrayExitDialog.kt，接入点在 DesktopApp.kt。三语各新增 6 条，补登 whatsnew 26 与 27。

桌面 JVM 编译通过，domain 348、data 322 项通过，无失败或跳过，已执行 spotlessApply。未实测真实托盘与关闭对话框，需重启应用人工验收。下一步做系统级全局热键唤起搜索，或回到更新闭环的自动备份与失败恢复。

本机工具：Git 在 D:\DevEnv\Git\cmd\git.exe（已加入用户 PATH，2026-12-25 由 D:\GIT 迁入），JDK 与 Gradle 在 D:\DevEnv\KomiBuild，项目路径已为纯英文（D:\Projects\Zentra，2026-12-25 由 D:\工具\Zentra 改名而来），无需创建 subst Z: 映射。第 57 至 60 批已本地提交，远端 origin 未推送。

## 2026-12-23 功能第五十九批 | 1.9.7（26） | 分段下载与发布者记录

已知大小且不低于 8 MiB、服务器声明支持 Range 的下载改为最多四段并发拉取，写满后原子改名；任一段偏移、长度或响应码不符即删除临时文件并回退单流，不拼接残缺内容。分段临时文件纳入残留清理，取消会同时中止全部分段请求。调用方接口未变。

新增 publishers-v1.tsv（Zentra-Publishers/1，位于 DesktopAppDataPaths.appDataDir()）按来源记录首次通过复核的签名证书 SHA-256 与主体。安装复核区分一致、首次记录、已变更、未签名、无效与无记录；证书变更即使调用方同意也拒绝，无记录只显示未知。托管 MSI 更新确认安装后写入记录，普通下载安装因缺少来源标识仍显示未知。账本尚无界面，需手工删除文件才能清除记录。

桌面 JVM 编译通过，domain 344、data 322 项通过，无失败或跳过。新增分段与发布者判定测试共十四项，托管安装增加授权前拦截。未联网验证真实 CDN 分段与重定向，未实测窗口、真实证书或真实安装。下一步在真实下载环境复核分段速率与回退，并补齐普通安装的来源绑定，随后继续计划中的托盘与全局搜索。

## 2026-12-23 功能第五十八批 | 1.9.6（25） | Windows 沙盒试用

Windows 文件菜单 → Windows 沙盒试用。共用只读 PowerShell 探针，新增系统版本类型与启动器检查。九项须全部通过。选择本地 EXE/MSI 后只复制单个文件，复核副本签名和 SHA-256，用户确认后重查环境和摘要。仅请求 WindowsSandbox.exe 打开 .wsb，禁用网络、剪贴板等，启用受保护客户端。手动在沙盒 C:\Trial 打开文件。取消或启动报错时清理，启动请求成功后由用户关闭沙盒并确认清理，取消清理会留存副本。无宿主安装回退路径。三语各新增 21 条。

桌面 JVM 编译通过，domain 344、data 307 项通过，无失败或跳过。新增 4 项覆盖预检缺失与冲突、只读配置、摘要及配置篡改、取消和启动失败清理。PowerShell 7 模拟判定 19 项通过。修复 Kotlin 调用 PowerShell 时查询引号丢失。本机沙盒功能未启用且启动器缺失，其他七项通过。未启用系统功能，未实测窗口、真实启动、隔离效果或安装。下一步在已启用沙盒的受控环境复核窗口、策略生效与关闭清理。

新机 D:\DevEnv\KomiBuild 已配置官方 Temurin 21.0.13.1+2 ZIP 和 Gradle 9.8.1，分别核对官方与包装器 SHA-256。首次下载超时后使用官方分发地址。中文项目路径触发 AGP 路径检查，单独跳过检查后 Kover 仍读错路径。复现时沿用末尾环境变量，在空闲盘符执行 subst.exe Z: "D:\工具\Zentra"，切到 Z:\ 运行 .\gradlew.bat :composeApp:compileKotlinJvm :core:data:jvmTest :core:domain:jvmTest --offline --max-workers=4，返回原目录后执行 subst.exe Z: /D。本次映射已解除。

## 2026-12-23 功能第五十七批 | 1.9.5（24） | Windows 沙盒只读预检

当前 main 开发版，未发布。新增 tools/SandboxPreflight.ps1，按微软先决条件检查客户端系统版本、架构、内存、系统盘空间、核心数、虚拟化和可选功能。未确认系统授权版本、重启状态或实际隔离能力，即使七项通过也仅提示待核实，始终禁止启动。未启用功能或运行安装包。

PowerShell 7 下 tools/SandboxPreflight.Tests.ps1 的 17 个模拟判定用例通过。本机只读检测为 Blocked，沙盒功能未启用，其余六项通过。Windows PowerShell 5.1 的脚本执行策略阻止运行，未改策略。新机 PATH 未找到 Java，未编译桌面端。下一步配置构建环境，接入 Kotlin 桌面入口及三语提示，复测未知状态与窗口交互。

## 2026-12-23 换机接手入口（截至第五十六批）

本次交接覆盖第十六至五十六批，前一提交为 fb4b3ada。当前是开发版 1.9.4（23），未发布。以下按时间倒序记录，历史条目中的下一步和测试计数仅对应当时的进度。旧机定时开发已暂停，换机后不要同时恢复两台机器的写入任务。

1. 新机登录有权限的 GitHub 账号。在空目录的父目录运行 `git clone --branch main https://github.com/chenyang3333333/Zentra.git z`，再进入 z。若已有副本，先检查 `git status -sb`、`git remote -v`，工作区干净且分支正确时再执行 `git pull --ff-only origin main`。用 `git log -1 --oneline` 核对交接提交。
2. 读取 AGENTS.md、本文、DEVLOG.md 和 docs/REFACTOR_PLAN.md。按本文末尾「复现」配置独立 JDK、Gradle 缓存和预览目录。新机首次构建需要联网补齐依赖。不要把本机 local.properties、凭证、数据库或旧机绝对路径直接提交。只继续 z 内的开发。
3. 旧机验证为桌面 JVM 编译成功、domain 344 项和 data 303 项测试通过，无跳过。主要覆盖模拟来源、临时样例和文件流程。多源搜索、清单、更新、备份、便携管理、依赖检测、替代品和合集已有 Windows 入口。未验收真实安装、回退、完整窗口交互和其他平台，不代表整体验收完成。
4. 接下来先做 Windows 沙盒试用预检，目前只查阅了微软文档，尚未编码。再对照总计划补齐其余功能，包括隔离构建、AI、同步及其他平台。功能优先，最后统一液态玻璃。用户希望连续开发、最终集中审查，勿自动发布或操作个人软件。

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

正式产品名为 Zentra，中文名为「臻途」，双语展示用「Zentra（臻途）」，不加 Store。工程标识和界面仍可见上游名称。模块命名、包名、签名及数据目录待单独确认。保留上游 Komi Store 归属和 Apache-2.0 许可。功能优先，UI 最后。

## 2026-12-22 接手入口

私有仓库 [chenyang3333333/Zentra](https://github.com/chenyang3333333/Zentra) 的 main 为开发主线。上游基线为 komi-store/komi-store 的 efda5302c9c4cdf164c0a95a2420e238aaa739bb。版本沿用 1.9.4（23），未发布 Zentra 安装包。本机只在 `D:\Komi Store\z` 开发，旁边的原始源码和旧版预览不属于交付范围。

1. 新电脑先用有权限的账号登录 GitHub，在空目标路径执行 `gh repo clone chenyang3333333/Zentra z`，进入 z。已有副本先看 `git status -sb`、`git remote -v` 和 `git branch -vv`，确认干净且跟踪 origin/main 后执行 `git pull --ff-only`。发现分叉或本地改动先保留，禁止覆盖。
2. 新克隆如需跟踪上游，用 `git remote add upstream https://github.com/komi-store/komi-store.git`。不要向 upstream 推送。读取 [项目规则](AGENTS.md)、[架构和逐项验收](docs/REFACTOR_PLAN.md)、[日志](DEVLOG.md)。README 下半部分是上游说明。
3. 按本文末尾「复现」配置进程环境，再运行验证命令。私有 GitHub 仓库不含 SDK、凭证、用户数据或桌面预览环境。依赖由版本目录与模块脚本声明，未发现提交的 Gradle 依赖锁文件。构建前核对 Wrapper 和版本目录，勿自行升级。

## 第二十九批后的工作清单

下表按接手顺序排列。已有能力包括上游复用和本地实现，未实际验收的环节单独列出。历史批次内的“下一步”只反映当时状态。

| 范围 | 已有能力 | 继续开发与验收 |
| --- | --- | --- |
| Windows 恢复 | 手动文件备份、校验、恢复到新目录，绑定、架构、摘要、签名、产品名和版本检查 | 优先核对稳定产品标识、来源及降级支持。未知或冲突时仅提示。用受控样例验证换证、同名不同产品、取消和执行前替换。独立授权后才可执行，失败保留备份及恢复路径 |
| 更新中心 | 纳管批量检测、忽略、逐项备份下载、部分 GitHub MSI 授权安装、跨会话复核、重新绑定预览、配置提取、批次重试及跨会话分片复用 | 批次列表恢复、真实联网与窗口验收 |
| 装机与纳管 | Windows 自选纳管、分类清单导入导出、预检、GitHub 队列及手动恢复历史 | 走查真实窗口和重启恢复，补跨机重选、批量安装、目录自选、便携应用、快捷方式和数据目录。未选项目不动 |
| 搜索与下载 | Windows 多源聚合、清单分组与多选添加、GitLab 发布链接预检、架构筛选、续传、镜像测速 | 扩展分页和其他来源的清单支持。补分段下载、镜像切换及摘要失败测试 |
| 可信详情 | SHA-256、签名及发布者检查基础 | 展示来源、官方包、可构建性、中文、便携、安装难度、签名、更新日期、维护状态、归档、异常、权限、许可与商用依据。缺证显示未知 |
| 源码构建 | 规划阶段 | 优先官方兼容包。确认缺包才分析固定提交，验证许可、依赖、隔离、凭证隔离、打包、签名和复验。标明非官方、单独授权安装、记录更新和失败路径。本地或云端选型待验证 |
| 替代品和运行环境 | 待开发 | 开源替代品中心、符合条件的沙盒试用、.NET、Java、Python、VC++、WebView2 检测和经确认补齐 |
| AI 与日常功能 | 收藏、自动翻译、窗口内搜索已有基础 | 自配 API 或本地模型、介绍、语义搜索、对比、推荐、中文更新摘要、健康分析和构建建议。补全局快捷键、合集、同步冲突处理、托盘和翻译降级 |
| 平台与 UI | Windows JVM 验证，已有部分玻璃效果 | 复测 macOS、Linux、Android，补 iOS、iPadOS 和 Web Compose/Wasm，共七端，暂缓鸿蒙。最后统一 Nollie Client 风格卡片和内容区，补强度、低功耗、主题、背景、强调色及性能对比 |

## 代码入口

- `composeApp/src/jvmMain` 的 DesktopApp、WindowsActions、SetupListDialog、SetupCheckDialog、SetupQueueDialog、UpdateBackupDialog 负责桌面入口和交互。
- `core/data/src/jvmMain` 的 services/external 下，WindowsInventory、WindowsSource 和 BoundVersion 处理纳管与来源。SetupList、SetupCheck、SetupHistory 处理装机。UpdateBackup、BackupAssessment、BackupSigner、BackupProduct 处理恢复检查。相应测试在 jvmTest。
- 下载调度查看 DefaultDownloadOrchestrator、DownloadSpec 和 DesktopInstaller。匹配规则查看 AssetSelector 与 AssetPlatform。资源在 core/presentation/src/commonMain/composeResources。修改前核对 [检查规范](docs/agents/checks.md)。

## 历史进度（2026-12-23 功能第二十九批）

Windows 文件 → 多源聚合搜索 → 单选 GitLab 项目 → 检查 GitLab 发布包。只查最新一条发布记录的 HTTPS 链接，显示标签、主机和候选文件名。源码压缩包、需要重定向或不含文件名的链接可能不显示。未判断是否为稳定版，不自动访问附件。下一步推进分页、GitLab 清单标识兼容和下载验证。尚未走查联网和窗口。

## 历史进度（2026-12-23 功能第二十八批）

Windows 文件 → 多源聚合搜索 → 多选结果 → 加入装机清单。输入分类后只预览新条目，确认才保存，重复项保留原分类与主备关系。GitHub、Codeberg、WinGet 和 Scoop 使用现有清单标识。若选择含不支持的来源则整批不保存。清单编辑器和搜索确认框均检查原内容是否变化，冲突时可先导出编辑器草稿再重新打开。

下一步推进 GitLab 发布包识别及分页，扩展清单格式时保留旧文件兼容性。未手测桌面窗口，未修改个人装机清单。

## 历史进度（2026-12-23 功能第二十七批）

Windows 文件 → 多源聚合搜索。新增 WinGet、Scoop Main 和设置中有效的自定义 Forgejo 域名，新增项默认关闭。最多选择 12 个来源，每源最多 30 条。WinGet 依赖本机 WindowsApps 的 winget.exe，按 ID 查询，截断或无法识别的行不采信，非零退出可能显示为失败。Scoop 通过匿名 GitHub Trees 请求目录，在本机按清单名称过滤，不依赖安装 Scoop。自定义主机复用 ForgejoClientRegistry，只支持不带端口与路径的域名。包目录结果打开清单页，不执行安装。

已单独核对 WinGet 公开样例和 Scoop 目录，未走查桌面端完整交互或连接自定义主机。下一步推进 GitLab 发布资产预检、聚合分页和来源选入装机清单。

## 历史进度（2026-12-23 功能第二十六批）

Windows 文件 → 多源聚合搜索。FederatedSearchDialog 提供来源选择与项目页入口，保留原搜索页。首批复用 SearchRepository 和 ForgejoClientRegistry，GitLabProjects 使用独立的匿名 OkHttp 客户端，仅查 GitLab.com 公开项目。每源第一页最多 30 项，来源失败单独显示。相同来源按路径去重，跨来源只合并装机清单已有的明确关联。搜索结果不证明可安装。

下一步评估 WinGet 与 Scoop 目录检索、自定义 Forgejo、GitLab 详情及分页。GitLab 尚未接入应用内安装、绑定和更新。未手测真实联网与窗口。关闭进度窗口会放弃显示结果，在途请求可能继续至超时。

## 历史进度（2026-12-23 功能第二十五批）

Windows 更新中心重新检查并选择同一更新，选择备份文件后确认页会提示可续传字节数。仍需重新确认和备份。保留原下载目录的 Zentra-update-v1-*.pending.part 和配套 .part.meta，未保存旧授权。旧版随机名称无法自动关联。变更来源、版本、发布资源或下载目录后不复用旧分片。服务端不支持 Range 时可能从头下载。

已用回环 HTTP 模拟新检查及启动清理，尚未真实重启或访问线上发布包。此功能不重建原批次列表。下一步按计划推进多源聚合搜索与去重。

## 历史进度（2026-12-23 功能第二十四批）

Windows 更新中心 → 多选检查结果 → 备份并下载更新。逐项选择处理、跳过或停止。授权范围与单项相同，安装另行确认。批次汇总允许只选未开始项及备份或下载失败项继续，每次重新备份和核对。已安装、待复核和已下载项不能从汇总重复运行。系统忙或重启时结束当前批次，之后重新检查。

同批同一检查结果复用随机临时名，DesktopDownloader 依据资源标识判断能否续传，最终文件名仍独立。关闭后不会恢复下载批次。下一步验证跨会话恢复及真实界面；不自动执行重试或安装。

## 历史进度（2026-12-22 功能第二十三批）

Windows 更新中心打开时列出待复核记录。选择复核后才读取本机清单。若旧标识已消失且目标标识无其他绑定，显示来源、产品代码、旧新标识和发布者，用户确认后再次核对并借助 WindowsInventory 保存。若未匹配可保留或移除提醒，移除不修改安装和绑定。相同来源有待复核记录时先处理记录再重试安装。

应用数据目录 pending-updates-v1.json 包含来源、本地记录散列、名称、目标版本、产品代码及任务编号，不含安装路径或凭证。关闭应用后与 windows-selection.txt 一并备份，仅在同一电脑恢复。损坏时先保留原文件再排查。不会重放安装指令。下一步评估批量更新预检与单项重试。实机与跨进程并发未验收。

## 历史进度（2026-12-22 功能第二十二批）

Windows 更新中心的 MSI 安装确认包含成功后读取本机清单的说明。等待安装进程退出并区分取消、并发安装、重启、失败与已核实成功。产品标识改变时提示重新绑定，不写入绑定。失败或版本未核实时，如备份含配置可复核后提取到新目录。授权后退出旧结果列表，重新检查更新获取最新状态。

结果只跟踪当前会话，关闭应用或重启后需手动核对。下一步记录待复核任务并在用户确认后重新检查，支持来源重新绑定预览。未实测真实安装与窗口，未实现自动降级。

## 历史进度（2026-12-22 功能第二十一批）

Windows 更新中心 → 备份并下载更新 → 核验更新包。备份需恰含一个当前安装版本的可信 MSI。ManagedInstall 使用 BackupSigner 检查新旧包证书、产品和版本。符合条件才显示独立启动确认，默认取消。确认后重新查询版本和来源、检查备份及签名信息，再通过 DesktopInstaller 启动 Windows Installer。EXE 只核验，不启动。证书轮换或标识不全时无法自动放行。

下一步跟踪安装进程结果与安装后版本，处理取消、失败和重启要求，必要时提示恢复配置。当前仅可确认已交给系统，未验证真实安装、联网和窗口交互。请用隔离的受控样例继续验证。

## 历史进度（2026-12-22 功能第二十批）

Windows 文件 → 更新中心 · 已纳管软件 → 单选未忽略的 GitHub 更新 → 备份并下载更新。需稳定版 EXE 或 MSI，具备仓库、发布及文件标识，下载地址匹配且发布方提供 SHA-256。选择配置或旧包与备份目标，确认后自动备份并复核。ManagedDownload 复用 Downloader 写入下载目录，校验通过后生成唯一文件名。下载失败时保留备份并展示路径，可在更新备份与恢复中校验和提取。失败可能保留 .pending 或分片，当前不会跨会话恢复任务。手动备份入口继续保留。

下一步验证下载包签名与产品归属、安装前重检和独立授权、失败恢复。当前未启动安装程序，未验证真实联网和窗口操作，未将本轮授权用于后续执行。

## 历史进度（2026-12-22 功能第十九批）

Windows 文件 → 更新中心 · 已纳管软件 → 选择一个未忽略的更新 → 更新前备份。选配置或旧包和私有目标目录，核对本机版本、目标版本、路径和摘要后确认。UpdatePreparation 重新检查清单与来源后复用 UpdateBackup 写入，保存目录可通过更新备份与恢复菜单校验和提取。备份未加密，不证明所选文件属于该产品。失败可回到列表重选，版本或来源变化需重新查询。

下一步将备份与具体更新任务关联，接入独立的下载和安装授权，失败时保留备份并提供恢复入口。当前仅手动触发备份，未自动更新或执行降级。联网及窗口走查待验。

## 历史进度（2026-12-22 功能第十八批）

Windows 文件 → 更新中心 · 已纳管软件。先绑定来源，选择 1 至 20 项并确认读取清单。ManagedUpdatesDialog 复用 inspectSource，WindowsUpdates 复用 BoundVersion，支持 GitHub 与 Codeberg，WinGet 和 Scoop 暂不检查版本。结果中多选可忽略或恢复当前版本。外部来源不共用上游包名记录，windows-skipped.tsv 随本地数据目录备份，退出应用后与 windows-selection.txt 一起恢复。实机联网、清单与窗口交互尚未验收。

下一步在检查结果中加入更新前配置及旧包备份，重新核对绑定、远端资产、版本和摘要，单独授权更新并验证失败恢复。勿将装机队列作为已纳管更新入口。

## 历史进度（2026-12-22 功能第十七批）

Windows 文件菜单 → 更新备份与恢复 → 校验备份 → 提取完好的配置到新目录。仅在有合格文件时显示操作，确认摘要和目标后重新检查。备份索引必须可读，不能用索引内摘要证明来源可信。回退检查新增阻止原因，尚不执行降级。下一步接入独立更新预检、更新前配置和旧包备份及失败后的恢复入口，使用受控样例验证。手动走查弹窗待办。

## 历史进度（2026-12-22 功能第十六批）

Windows 回退检查已增加 MSI ProductCode 与 UpgradeCode 比对。参考文件选择当前安装版本的可信 MSI。安装记录仍按原键散列绑定，无需迁移。只读提示不会执行安装。下一步明确可降级依据与拒绝条件，补独立授权和失败恢复。上次交接的扩展检查在依赖解析阶段长时间占锁，已停止，需在依赖可用时重新执行。核心验证见 DEVLOG。

## 历史进度（2026-12-22 功能第十五批）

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

沿用下方环境及测试命令，日志 D:\DevEnv\KomiBuild\source.log。495 项通过。文件菜单可输入 WinGet ID 精确查询，不自动接受源协议。清单每行兼容旧标识，可附加制表符和手动来源。清空来源解除绑定，重复来源拒绝写入。来源未经核实，不授权安装。文件现在可能含仓库名称，需按私有数据备份。WinGet 别名缺失或路径重定向时会反馈不可用。

继续按 docs/REFACTOR_PLAN.md 的模块与验收条件逐项开发。下一步补全跨源归属与可恢复的分类装机清单，再覆盖下载、更新与回退，不能将局部测试视作整体验收。旧预览未重启。用户要求全部完成再审查。

## 历史进度（2026-12-22 功能第二批）

遵循“取百家之长，补自身短板，避免重复造轮子”。每个模块先盘点，再比较接入、借鉴和自研。候选工具需查维护、许可、平台、凭证和隔离条件，先做最小验证。统一应用中心与 AI 智能中心共用应用管理层，AI 仅建议，官方兼容包优先，缺包时由管理层评估隔离构建。Windows 首发，功能优先，UI 最后。详见 [目标架构及调研队列](docs/REFACTOR_PLAN.md)。

Windows EXE/MSI 安装走 WindowsPackageReview，摘要由支持该能力的下载入口传递，未提供时仅展示本地值。签名查询使用 Windows PowerShell 5.1 自带模块，仅调整子进程 PSModulePath。签名有效仍需核对证书主体与目标项目是否对应。未签名必须明确确认，异常及摘要冲突禁止启动。检查与系统打开之间仍有文件竞争窗口。

在“文件”菜单选择已安装的 Windows 软件，确认后才查询当前用户和本机卸载项。选择记录存入开发环境 APPDATA 下 Komi-Store/windows-selection.txt，备份恢复同数据目录。文件仅含注册表项路径的 SHA-256 标识。取消不写入，取消勾选可移出本次可见项。尚未接入软件库的仓库归属和更新绑定，不能识别所有便携版或商店程序。不要将原有自动扫描接口直接连接到手动清单。

验证命令为 .\gradlew.bat :core:domain:jvmTest :core:data:jvmTest :composeApp:compileKotlinJvm --max-workers=4。最新日志为 D:\DevEnv\KomiBuild\win3.log。491 项通过，未实测真实软件扫描、安装与对话框。下一步用受控清单验证跨源身份匹配和手动绑定，继续补全可信来源与更新归属。

## 历史进度（2026-12-22 功能第一批）

先补功能，最后打磨界面。Windows 默认选包、显式便携 ZIP 分类、发布摘要提示已接入。日常验证命令见下，最新结果为桌面编译通过、344 项领域测试通过。已打开的旧窗口需重启才能加载改动。验收时在文件列表比对提供与缺失 SHA-256 的条目，验证只有便携 ZIP 的项目在本地平台筛选中的表现。后端索引是否收录此类项目仍待核对。

未授权操作个人软件、上传或发布。DesktopExternalAppScanner 为占位实现。ZIP 仅作为发布资源，不自动运行。自动构建见计划，暂未执行。

## 当前范围

在 D:\Komi Store\z 开发。原始源码目录为独立仓库，禁止用开发版覆盖。当前是 Windows 玻璃样式的第一轮改造，沿用原有应用图标和标识。其余平台与无包构建见 [重构计划](docs/REFACTOR_PLAN.md)。真实背景模糊、低功耗切换、性能及七端验收仍待完成。

## 复现

首轮开发窗口启动成功。项目没有跟踪 Gradle 依赖锁文件，升级前检查版本目录与各模块配置。构建日志位于 D:\DevEnv\KomiBuild 下的 build.log、run.log 和 batch2.log。

Windows x64，使用 [Adoptium Temurin 21](https://adoptium.net/temurin/releases/?version=21) 的 Windows x64 JDK 21.0.13.1+2 ZIP，按官方摘要校验后解压。Gradle 9.8.1 由 gradle/wrapper/gradle-wrapper.properties 固定，使用项目包装器。Kotlin 2.4.20、Compose 1.12.2、AGP 9.4.1 和其他版本见 gradle/libs.versions.toml。仓库源见 settings.gradle.kts，依赖见各模块 build.gradle.kts 与 build-logic/convention。Android 构建另需通过 Android Studio SDK Manager 准备 API 37。可选 GitHub 登录配置 GITHUB_CLIENT_ID 写入未跟踪的 local.properties，勿提交凭证。

在项目根目录以 PowerShell 运行，环境变量仅限当前进程。

```powershell
$d = 'D:\DevEnv\KomiBuild'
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
