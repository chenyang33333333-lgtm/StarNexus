# StarNexus（星枢）重构计划

## 2026-12-29 第一百二十四批 | 第 09 项软件源、共享层和 Windows 交付 | 2.5.1（80）不变

第 09 项 Windows 与共享层本轮范围已完成。按用户决定，Android 缺 SDK、Web 缺 Wasm 目标，分别列为后续专项。认证和翻译仍有 JVM 依赖。

- 无兼容包或加载成功但没有发布版本时，桌面详情提供多源搜索、替代品、沙盒和源码预检入口。仅匹配架构且大小有效的 HTTPS 便携 ZIP 提示本地解压。加载失败保留重试，不自动安装或执行源码。
- 将本地文件、代理异常和 AI 配置摘要移至 JVM 与 Android 共用的 jvmSharedMain，保留已有配置键。验证器通过注入读取文件摘要。
- Windows 11 x64，Temurin 21.0.13.1+2，Gradle 9.8.1，Kotlin 2.4.20，Compose 1.12.2。JVM 测试 954 项通过，沙盒模拟检查 19 项通过。未做真实第三方安装或联网端到端测试。
- 最终目录 D:/Projects/StarNexus/build/windows/StarNexus-2.5.1-20261229-082506。隔离离线启动至窗口响应，目录版 3.11 秒，仅含一个 EXE 的目录冷启动 11.89 秒、复用缓存 2.65 秒，均正常退出。两种启动器均能提取图标。
- SHA256SUMS.txt 记录单文件、目录版启动器和全目录清单 work/files.sha256 的 SHA256。单文件 199746048 字节，SHA256 为 3B5DA77120F2EA818BF2D04906B10C32B744E1261F78E5A8EA128430CD3E75EC。未签名、未发布。

## 2026-12-29 第一百二十三批 | 第 08 项品牌和使用引导 | 2.5.1（80）不变

桌面标题、发现页、应用信息与 Android 中英文显示名称统一为 StarNexus。登录页与应用信息复用翡翠星核，标题栏与托盘共用简化标志，托盘提供 16 至 64 像素六档。等待外观设置期间，完整模式播放最长 620 毫秒的时间线汇聚，轻量和关闭模式显示静态图标，设置就绪直接进入主页。保留上游署名、许可、旧目录和历史版本号。

英、简中、繁中区分本地收藏和 GitHub 星标，纠正繁中导入按钮，兼容含下划线的中文语言标签。反馈表单原先指向上游仓库和邮箱，现与项目页共用 StarNexus Issues 地址，邮件不预填收件人，诊断信息默认不附加。打开应用信息页链接失败时可复制网址。未提交反馈或邮件。

首次托盘图标测试遇到抗锯齿边角透明度 1/255，调整容差后重跑，949 项通过，失败、错误、跳过均为 0。覆盖启动页渲染、通知点击、反馈草稿和历史加载。5 份 XML、三语各 51 条已索引记录共 153 份 JSON、Windows ICO 的 10 档尺寸及 git diff --check 已核对。

待核对实际浏览器和邮件客户端跳转、安装后任务栏及托盘显示。Android 原生图标、启动屏和自更新来源仍需复核，未构建 Android 或 Web。未升版、打包或推送。下一项为第 09 项软件源、跨平台和交付。

## 2026-12-29 第一百二十二批 | 第 07 项子窗口、主题与性能 | 2.5.1（80）不变

通知、装机队列、工具结果和表单共用有高度上限的列表，滚动条跟随设置，悬停或滚动时显示，离开后延迟 850 毫秒淡出。超过 10 个选项时改为按需绘制，保留禁用状态。轻量弹层跳过高光，关闭和纯黑主题使用不透明底色。托盘退出遇到后台任务时先唤回主窗，用主题弹层确认，取消不退出。托盘菜单支持上下、Home、End、Enter，保留 Esc。文件选择器仍沿用系统交互。

独立 620×400 Compose 窗口，KomiScaffold 和 ToolResults，开启滚动条，每组预热 20 帧后逐条滚动。每格依次为 100 次 Compose 帧间隔的中位数和 P95（毫秒）、测试进程工作集（MiB）及 3D 引擎使用率（%）。工作集和 GPU 使用 Windows 进程与 GPU 性能计数器约每 0.5 秒采样，取组内最高样本。

| 主题 | 完整 | 轻量 | 关闭 |
| --- | --- | --- | --- |
| 浅色 | 5.87 / 6.98 / 443 / 1 | 5.88 / 6.13 / 440 / 0 | 5.89 / 6.23 / 445 / 0 |
| 深色 | 5.85 / 6.19 / 453 / 1 | 5.87 / 6.09 / 452 / 1 | 5.89 / 6.11 / 422 / 1 |
| 纯黑 | 5.89 / 6.06 / 426 / 1 | 5.88 / 6.17 / 434 / 1 | 5.89 / 6.18 / 429 / 1 |
| 模拟壁纸 | 5.88 / 6.10 / 435 / 1 | 5.88 / 6.44 / 438 / 1 | 5.89 / 6.21 / 417 / 1 |

完整模式使用 10 dp 壁纸模糊，轻量跳过模糊，关闭时不绘制壁纸。每组只有 1 至 2 个进程资源样本，包含测试运行时及垃圾回收影响。帧间隔来自 withFrameNanos，不能据此推断整机帧率或各档能耗。测试报告 DesktopSheetsTest.xml 的 SN122 行末记录的是 JVM 堆占用。

两轮通过，最终 945 项，失败、错误、跳过均为 0。git diff --check 及涉及源码行尾空格检查通过。未改依赖，未打包或推送。

100 条模拟结果在 12 组组合中均滚到最后一条。需实机复查系统文件选择器、隐藏到托盘后带真实任务退出的焦点、全键盘导航和低端显卡长时间运行。下一项为第 08 项品牌和使用引导。

## 2026-12-29 第一百二十一批 | 第 06 项窗口与布局稳定性 | 2.5.1（80）不变

四角与侧边拖动合并同一轮鼠标事件中的尺寸请求，延后更新窗口，卸载时丢弃待处理请求。Windows 启动按屏幕工作区修正位置和尺寸，保留最大化状态，最小化期间不保存窗口尺寸。托盘唤回时将标题栏离屏的普通窗口移回主屏。

隔离 Compose 窗口四角各发送 32 次连续拖动，检查对角固定及最大化还原。分栏在 480 和 1280 宽度往返三轮，清除选择后铺满列表。模拟四档密度下两种卡片宽度、负坐标副屏和断开副屏，覆盖托盘恢复与后台退出策略。

第二轮登录测试遍历日志时遇到并发写入，改用线程安全集合并等待测试协程结束，最终 943 项通过，失败、错误、跳过均为 0。

待实机核对不同 DPI 显示器间拖动、长列表滚动与焦点、实际托盘菜单和带任务退出。下一项为第 07 项子窗口、主题与性能。

## 2026-12-29 第一百二十批 | 第 05 项下载、安装与更新恢复 | 2.5.1（80）不变

下载与续传检查磁盘、目录、文件可写性和 Windows 文件名。历史任务恢复按当前架构重新筛选，单项异常加入失败清单，取消继续向上传递。备份确认前展示大小和摘要前缀，复制后比对完整摘要，分块响应取消。完整恢复和设置恢复均禁止写入备份目录及其子目录。

新增 5 项测试，937 项 JVM 测试通过。已有用例覆盖选择取消、旧目录查找、清缓存、续传、签名与摘要异常、更新绑定和回退限制。

使用临时目录、未挂载盘符、只读分片、本机 HTTP 服务和模拟安装包。尚未实测传输中物理拔盘、目录 ACL 拒绝写入和桌面弹窗完整操作。未对个人软件执行纳管、安装或回退。下一项为第 06 项窗口与布局稳定性。

## 2026-12-29 第一百一十九批 | 第 04 项启动与 GitHub 登录 | 2.5.1（80）不变

已补离线首页回退与重试、登录取消、单任务轮询、错误恢复和日志脱敏。隔离冷启动和重启通过，932 项 JVM 测试通过。[登录流程](agents/sign-in.md) 已更新。

待验收：真实 GitHub 浏览器授权及登录后重启、跨日离线内容实机核对。下一项为第 05 项下载、安装与更新恢复。

## 2026-12-29 第一百一十八批 | 第 03 项内置 AI 接入 | 2.5.1（80）不变

已实现模型列表与手动推理分离、Claude 原生请求、取消、手填、密钥隔离及写入失败恢复。922 项 JVM 测试通过。[交接文档](../HANDOFF.md) 记录 11 家预设的无密钥探测，付费和真实密钥链路未验收。

下一项为第 04 项启动与 GitHub 登录。保留第 01 项在线翻译、第 02 项客户端实机流程及第 03 项各服务商真实推理和桌面布局验收。

## 2026-12-29 第一百一十七批 | 第 02 项已接通基础流程，待客户端与实机验收 | 2.5.1（80）不变

[CLI 与 MCP 接入手册](AGENT.md)。Windows 源码版共享 13 个命令及工具。Codex 已发现工具，公开 GitHub 查询实测通过，队列控制使用模拟数据，917 项 JVM 测试通过。安装等敏感流程只进入人工复核。

待验收：真实客户端授权、受控下载与摘要回查、四类管理页交接、其他客户端兼容性、分发包入口。第 01 项在线翻译仍待复测。下一开发项为第 03 项内置 AI 助手。

## 2026-12-29 第一百一十六批 | 第 01 项已实现，待实机验收 | 2.5.1（80）不变

已补简介重试、部分失败回退、服务状态、缓存管理及中文地区识别。桌面构建和 913 项 JVM 测试通过。Google 探测连接超时，线上新内容及实机流程待验，详见开发日志。

下一步复测未缓存译文、简繁切换、关闭后重启及断网恢复。第 02 项尚未开始。

## 2026-12-28 第一百一十五批 | 2.5.1（80）不变 | 九项执行计划

本表为当前顺序，后文构建 71 的清单保留详细场景。勾选代表整项通过验收。每个模块连续完成实现、测试和文档后集中汇报，受阻时明确未验收范围。日常不升版。

| 顺序 | 模块 | 已有基础与剩余验收条件 |
| --- | --- | --- |
| 01 P0 | 翻译稳定性 | 已有缓存和备用服务。先验证未缓存简介跟随系统、简繁切换和关闭后重启，再覆盖详情、README、发布说明。显示服务状态，支持失败片段重试和缓存管理。模拟验证页、404、限流、超时和断网，按启用顺序回退，全部失败保留原文，恢复后能重试。不得自动转发给未授权服务。 |
| 02 P1 | CLI、MCP 与外部 Agent | 目前只能检测本机工具。按下文六步完成无界面查询、共享下载队列、权限与审计、MCP 标准输入输出、客户端配置和端到端演练。先验证 Codex，拒绝或撤权后不得执行变更。 |
| 03 P1 | 内置 AI 助手 | 已有 11 个预设和自定义接口。逐家区分模型发现与推理结果，覆盖无列表、手填、切换、密钥隔离和限流。发送前预览并确认，未配置时可用本地分析。 |
| 04 P0 | 启动和 GitHub 登录 | 已有浏览器授权。复测冷启动、离线缓存、批准、拒绝、过期、取消、重启和超时重试。无无限加载，日志无凭证。 |
| 05 P0 | 下载、安装与更新恢复 | 用受控样本验证项目目录、权限、重名、移动盘、断点续传和重启恢复。校验异常时阻断，复查纳管、备份和回退，不影响无关文件。 |
| 06 P0 | 窗口和布局稳定性 | 连续拖动四角，跨屏切换 DPI、最大化还原、窄窗、分栏和列表网格切换。无重绘崩溃、负边距或空白占位，托盘恢复及退出行为正常。 |
| 07 P2 | 子窗口、主题与性能 | 以通知中心为参照逐项复查剩余弹窗、菜单和键盘操作，覆盖深浅色、纯黑、壁纸和三档玻璃。对比 100 条结果的帧耗时、内存和 GPU。 |
| 08 P2 | 品牌和使用引导 | 复查 StarNexus 名称、图标、启动动画与低功耗静态版，保留署名和旧数据。区分本地收藏与 GitHub Star，核对三语历史页、通知和反馈跳转。 |
| 09 P3 | 软件源、跨平台和交付 | 复核无兼容包时的替代方案、便携版及预检。分别记录 Android、桌面和 Web 验证结果。正式交付时验证 Windows 常规包及独立目录单文件 EXE，记录 SHA256。 |

第 01 项优先，随后集中推进第 02 项。P0 表示发布前必须复查的关键流程。离线模型、AI 翻译和源码构建试点先评估，计划不代表授权付费、安装、上传或发布。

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

## 2026-12-28 第一百零九批 | 2.4.6（75）→ 2.4.7（76） | 快捷方式单实例唤醒

原脚本重复启动竞争 star-source.log 并弹出记事本。旧实例同时报 NoClassDefFoundError，获用户确认后仅结束 PID 30600。新入口先发本机 47632 唤醒消息，互斥量保护启动期，取消最小化、显示窗口并请求前置，错误只记日志。运行时复制项目 JAR，避免编译时替换。桌面与核心 JVM 测试通过。桌面快捷方式启动后窗口响应，再执行两次退出码均为 0、PID 14792 不变、构建日志未重写、未打开记事本。唤醒 ACK 通过，171 条类路径不再引用项目构建目录。尚未手动验证隐藏到托盘再恢复和前台焦点。未打包。

## 2026-12-28 第一百零八批 | 2.4.5（74）→ 2.4.6（75） | Windows 托盘中文菜单

原 AWT PopupMenu 中文显示为方框。改用 Swing 自绘圆角浮窗，优先微软雅黑并按实际标签检查字形，跟随深浅色、强调色及玻璃透明度，保留打开、恢复询问与退出。支持失焦及 Esc 关闭，按当前屏幕可用区定位。首轮测试因多余 Unit 表达式触发 -Werror，移除后复测 412 项通过，失败、错误和跳过均为零。已检查深浅两版离屏 PNG、字形、文字宽度、点击回调和副屏边界。下一步完全退出后重开星枢，实测 Windows 托盘右键、失焦、混合缩放及三项操作。未打包。

## 2026-12-28 第一百零七批 | 2.4.4（73）→ 2.4.5（74） | Windows 关闭窗口选择

原先空闲时关闭即退出。托盘安装成功后，关闭窗口显示 420 dp 宽度上限的居中主题弹窗，可最小化到托盘或直接退出。默认不记忆，勾选后保存操作，取消不写入。托盘菜单可恢复关闭询问。显式退出绕过偏好，有下载或安装任务时保留保护确认。Windows 桌面与核心领域共 410 项测试通过，无失败、错误或跳过，包含勾选框与文字点击、记忆策略及托盘不可用分支。英简繁 XML 解析和新增键核对通过。下一步实机复测窗口关闭、托盘还原、跨启动记忆与有任务退出，未打包。

## 2026-12-28 第一百零六批 | 2.4.3（72）→ 2.4.4（73） | 关于与更新页按需翻译

原关于页依赖外部传入语种，更新页仅手动处理第一条。两页现跟随卡片翻译开关与语种，进入并取得正文后发起请求。明确指定的语种优先，中文区分简繁。正文首个请求期间暂停排队卡片，不中断在途请求。更新先处理首条非空说明，显示译文后历史版本按列表加载，最多并行两项。切换语言或取消会停止旧任务。原详情预览独立自动翻译设置不变。桌面编译和三模块 JVM 测试通过，52 项无失败、错误或跳过。未连接真实翻译服务，截图中的服务失败原因未复现。下一步用 RustDesk 核对两页、历史版本、断网重试和原文切换。

## 2026-12-28 第一百零五批 | 2.4.2（71）→ 2.4.3（72） | Windows 启动与图标

原快捷方式直接运行 cmd，主窗口和托盘仍读取旧图标。桌面 StarNexus.lnk 改用 wscript.exe //Nologo 调用 tools\StartStarNexus.vbs，隐藏命令行，保留离线 Gradle 启动和日志。窗口与托盘使用翡翠星光 v2 的 256 像素 PNG，Windows 打包配置使用同源 ICO。:composeApp:jvmJar 构建通过，核对 JAR 资源、ICO 哈希和快捷方式。替换为短命令的独立启动测试中 cmd 主窗口句柄为 0，退出码 0。未重启用户实例，未打包。下一步完全退出星枢后双击桌面入口，核对任务栏和托盘。

## 2026-12-28 当前计划清单（基线 2.4.2，构建 71）

以下为后续建议顺序。勾选表示已有实现，实机验收另列。旧批次和早期源码盘点保留作历史依据。Agent 接入按功能验收，只有用户要求升版时才按十进制递增。

### 已有基础

- [x] Windows 已有多源搜索、来源证据、安装包匹配、依赖检查、下载队列、校验、纳管更新及备份恢复入口。
- [x] 已有浏览器设备授权、通知中心、详情分栏、桌面工具和主题弹层。简介默认跟随界面语言，支持缓存、重试、可选备用服务和原文回看。
- [x] 下载可选根目录、按项目建子目录、按次询问和断点续传。桌面源码快捷方式已使用翡翠星核精修版。
- [x] 已有本地事实分析、可选模型解读、两项目对比、更新摘要、安装排查和替代品推荐。当前桌面参数处理用于深链，尚无通用 CLI 或 MCP 服务。

### P0 先验证已有流程

- [ ] 启动与登录。复测冷启动、离线缓存、超时与重试，避免无限加载。实测浏览器授权批准、拒绝、过期、取消与重启，日志不得记录设备码、令牌。
- [ ] 下载与安装。用受控样本实测目录选择、取消、移动盘断开、无权限、同名文件、断网续传、重启恢复和清缓存。确认其他文件不受影响，旧目录可查找。验证架构不匹配、签名或摘要异常时阻断，复查纳管、更新、备份及回退。
- [ ] 翻译。实测简繁切换、跟随系统、手动关闭后重启、代理断网、备用顺序与失败恢复。覆盖简介、README、发布说明，确认未授权时不向备用服务转发。
- [ ] 窗口。连续拖动四角，跨屏缩放、最大化还原、窄窗与分栏切换，检查无重绘崩溃、负边距或空白详情占位。复查长列表、焦点、托盘恢复及有后台任务时退出。

### P1 Agent 接入（待完成）

建议分工为外部 Agent 负责自然语言和任务编排，星枢负责事实查询、权限、执行和记录。保留现有一键 AI 解读与发送预览，暂缓另建聊天助手。不删除现有接口、密钥配置或功能。未配置模型时仍可查询和下载。以下各步共用业务逻辑，不从外部模拟点击界面。

| 顺序 | 待办 | 验收条件 |
| --- | --- | --- |
| 1 | [ ] 独立 CLI 和无界面启动，先做 search、info、list --installed、queue、doctor | 无桌面窗口也可运行。提供帮助、稳定 JSON、退出码及超时，日志走标准错误；同名项目返回来源和仓库标识供选择 |
| 2 | [ ] 接入 download、状态查询、暂停、继续和取消 | GUI 与 CLI 共用任务编号和队列，重复请求不重复下载。沿用项目目录与校验，需询问时无界面返回待选择状态，不悬挂 |
| 3 | [ ] 权限、预览、审计及 install、update、uninstall、回退 | 本机只读优先，下载可配置。变更前列出来源、版本、路径、风险和影响；批量更新逐项可查。仅用户确认后执行，系统变更另行授权，拒绝或过期不执行。审计脱敏 |
| 4 | [ ] 本地 MCP Server，优先标准输入输出传输 | 与 CLI 复用同一工具清单和授权规则。限定参数及可访问范围，不开放任意命令。断开、重连、取消、重复调用均可验证 |
| 5 | [ ] 调整 → AI 与 Agent → 外部 Agent，配置生成、权限撤销、调用记录与接入文档 | 默认关闭，配置示例不含密钥。先验证 Codex，再逐一验证 Claude Code、Cursor、OpenCode、OpenClaw 和自研 JSON 客户端，未验证不宣称兼容 |
| 6 | [ ] 端到端演练和回归 | 从搜索、比较、确认目标到下载、校验、回查，用受控样本覆盖拒绝安装、离线、错误输入及进程重启。未授权不安装个人软件 |

### P1 简化内置 AI 接入（第 111 批已实现基础配置，逐家验收和 Agent 授权待完成）

入口统一为「调整 → AI 与 Agent」。常规接入只需手动输入 API Key，服务商、接口地址和模型均用下拉选择。保留现有一键解读和发送预览，模型配置可独立于 CLI、MCP 使用。

- [ ] 选择服务商后自动填入官方默认地址，有多个官方端点时可下拉切换。自定义兼容地址、代理放在高级设置。沿用液态玻璃样式，提供英文、简体和繁体文案。
- [ ] 候选预设包括 OpenAI、DeepSeek、Claude、Gemini、通义千问、智谱 GLM、Kimi、硅基流动、OpenRouter、Ollama、LM Studio 和自定义兼容接口。开发前逐家核实官方地址、认证、列举模型接口及限制，单独记录实测结果。
- [ ] 输入或粘贴密钥完成后自动检测所选端点并拉取模型，避免逐字符请求。显示连接状态、耗时和错误原因，保留手动测试按钮。不自动发送项目内容或发起付费生成。允许无需密钥的本地服务直接获取模型。
- [ ] 模型下拉支持搜索、自动及手动刷新，优先恢复仍有效的上次选择。区分已获取列表和已验证推理能力。接口不支持、无权限、空列表、限流或超时时给出重试和手动填写入口。不覆盖已有有效配置。
- [ ] 服务商配置独立保存，密钥隐藏并使用加密存储，可清除，不写日志。切换服务商或地址时隔离密钥、模型和缓存，取消旧请求并忽略迟到响应。保存后立即生效，兼容已有配置。
- [ ] 外部 Agent 单列安装检测与连接入口。仅在官方支持时复用授权，不读取其他应用的凭证。模型配置与 Agent 操作权限分开管理。

验收时用模拟端点覆盖新建、切换、失效、重试和重启回读。重点验证预设接入无需手填地址或模型名，快速切换后不会串用密钥或显示旧列表。真实服务另行验证。

### P2 体验与品牌收尾

- [ ] 统一 StarNexus 英文名称与翡翠星核，覆盖程序标题栏、任务栏、托盘简化图标、应用信息页和安装包。启动页采用时间线汇聚动画，保留低功耗静态版。保留上游署名、许可和旧数据读取。
- [ ] 以通知中心为参照逐窗复查下载队列、桌面工具、确认窗与仍保留的 Swing 界面。检查圆角、菜单、键盘、滚动条、深浅色、AMOLED、壁纸和三档玻璃。用 100 条结果比较帧耗时、内存和 GPU 占用。
- [ ] 翻译增强。补服务可用性展示、失败片段手动重试和缓存管理，评估按段复用、长期缓存、可选本地离线模型和经确认的 AI 翻译。沿用当前容量限制，未经选择不启用新服务。
- [ ] 整理收藏和 GitHub Star 的入口说明，区分本地收藏与账号操作。复核三语文案、更新历史、反馈和通知跳转。

### P3 后续专项

- [x] 对照下方原始盘点复核多源覆盖、无兼容包时的替代品、便携版、沙盒与源码构建预检。源码构建试点另行确认，默认不执行第三方源码或上传数据。
- [x] 分离核心文件、异常及摘要依赖，复测 Windows 和共享层 JVM 测试。
- [ ] Android 专项：配置 SDK，验证构建、离线收藏和下载。
- [ ] Web 专项：新增 Wasm 目标，适配认证和翻译，验证跨域、离线收藏与下载。随后评估 iPhone、iPad 实机验证。
- [x] 正式交付时验证 Windows 常规包及单文件 EXE，记录独立目录启动结果和 SHA256。发布、推送另行授权。

## 2026-12-28 功能第一百零四批 | 2.4.1（70）→ 2.4.2（71） | Windows 按项目保存下载

- 调整 → 应用支持选择、打开和恢复下载目录，按次询问默认关闭。新下载在所选目录下按项目名称建子目录，默认使用 %USERPROFILE%\Downloads\StarNexus Downloads。普通下载、装机队列和纳管更新接入，保留原文件命名。选择取消时普通任务暂停。旧 Komi Store Downloads 内容不迁移；按存档查找，已有部分文件沿用原位置。清缓存不再递归删除用户下载目录，Windows 不在自选目录按后缀扫除孤立临时文件，可能保留旧残片。
- 备份与恢复时退出程序，保留下载文件及 %LOCALAPPDATA%\GithubStore\download-folders.properties，其中记录根目录、询问偏好与文件路径。恢复到相同路径，更换电脑后重新选择可用目录。该本机文件不提交。
- Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1、Compose 1.12.2。沿用 JAVA_HOME、GRADLE_USER_HOME、gradle/libs.versions.toml 和既有锁文件、打包步骤，未新增依赖。测试进程设置 STARNEXUS_WINDOW_TEST=1 运行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=3，895 项通过，失败、错误、跳过均为零。临时目录与本机 HTTP 测试覆盖项目落盘、重新加载、取消与续传、保护用户文件。三语 XML、更新 JSON 和 git diff --check 通过。桌面 StarNexus.lnk 执行 .\gradlew.bat :composeApp:run --offline --max-workers=3 后窗口响应。下一步手测真实系统目录选择器、移动磁盘及联网下载。未安装、打包、提交或推送。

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

## 2026-12-27 深色模式优化计划（第九十批已实施，待视觉验收）

以 2.2.7（56）“调整 → 外观与显示”的深色截图为基线。目标是让背景保持中性，保留用户选择的强调色，用局部光晕、玻璃边缘和文字对比区分层级。

1. **优先修复导航白边和发白渐变。** 检查窗口底色、侧栏外层留白和透明合成。左侧导航从顶部到底部保持深色，圆角外不露白。标题栏、调整侧栏与主背景衔接，限制暖色晕染范围。
2. **统一玻璃和控件。** 设置卡片、菜单、子窗口和弹层使用一致的深色材质。减弱分割线和选中色块，保留可辨认的选中、悬停、键盘焦点和禁用状态。区分标题、正文及辅助文字的亮度和字重。
3. **完善主题联动。** Classic 预览随深浅模式更新。保留手动强调色、跟随系统和 AMOLED 选项。纯黑模式保持底色纯黑，关闭特效时避免残留光晕。

### 候选色值

以下数值用于首轮对照，可根据实际背景与可读性调整。主背景用 `#101114`，卡片用 `#25262B`（65% 不透明度），悬停和高光边框分别用 8% 和 12% 不透明度的白色。主次文字分别用 `#F5F5F7` 和 `#A1A1AA`。默认强调色候选为 `#0A84FF`，不覆盖已保存的选择。

### 验收方法

- 在相同窗口尺寸和缩放下对照截图，覆盖首页、调整页、下拉菜单、搜索弹层及传统子窗口。检查圆角外缘、侧栏底部和标题栏，确认无白边、发白渐变和大面积偏色。
- 分别使用暖色与蓝色强调色、有无壁纸、完整／轻量／关闭三档，检查文字、选中状态和键盘焦点。对照浅色模式，确认原有配色未受影响。
- 切换系统深浅色、手动模式及 AMOLED，核对预览、已打开的窗口和重启后的偏好。记录未通过项及对应截图。

## 2026-12-27 功能第八十九批 | 2.2.6（55）→ 2.2.7（56） | 三个桌面工具迁入 Compose

复用 KomiSheet，将多源聚合搜索、运行依赖检测、开源替代品中心的首屏迁入主题弹层。覆盖搜索源、可取消进度、结果多选、GitLab 预览、清单写入前确认、运行库核对、替代品过滤与 AI 发送确认和结果。两个入口继续共用业务函数。弹层按顺序显示，取消返回值为 0。部分错误提示、外部链接确认和安装审核仍使用原有窗口。未改用户数据格式、备份恢复、启动与打包配置。

Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 JAVA_HOME 和 GRADLE_USER_HOME，gradle/libs.versions.toml 仅更新版本，无新增依赖或锁文件改动。关闭旧实例后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，868 项通过，无失败、错误或跳过。composeApp 无 JVM 测试用例。执行 .\gradlew.bat :composeApp:run --offline --max-workers=4 主窗口响应。未实测全部弹层、真实发送或安装。下一步从调整左列和文件菜单验证选择状态、取消、焦点及深色高 DPI，再迁移剩余队列与确认窗口。未打包。

## 2026-12-27 功能第八十八批 | 2.2.5（54）→ 2.2.6（55） | Windows 桌面与弹窗

合并标题及菜单，常规窗口与侧栏 14 像素逻辑圆角，最大化贴边，监听窗口状态切换单框和还原双框。移除顶部硬描边，悬停显示按钮底色。调整左列直达 18 项工具，保留顶部快捷入口。外观与显示共用玻璃档位及 PNG/JPEG 背景设置。更新经典卡片、按钮、输入、提示、表单、进度和队列窗口。自绘渐变与主题色，不具备系统级背景折射。退出后备份应用数据目录 wallpaper.properties、glass-mode.txt 及原图，在相同路径恢复，换机可重新选图。

Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 gradle/libs.versions.toml、锁文件、打包及数据恢复流程。关闭旧实例后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，868 项通过。三语 XML、55.json、18 项映射、git diff --check 通过。.\gradlew.bat :composeApp:run --offline --max-workers=4 已启动。电脑操作辅助进程因目录无效未能截图，公告请求超时。下一步实测最大化还原、缩放、键盘、各类模态窗、背景性能及深色主题；未验收全部窗口，未打包。

## 2026-12-27 功能第八十七批 | 2.2.4（53）→ 2.2.5（54） | Windows 窗口外观

标题栏请求系统背景材质，菜单、标准 JOptionPane 子窗口和按钮按明暗主题与玻璃档位绘制。Windows 11 x64，D:\Projects\StarNexus，D:\DevEnv\KomiBuild 下 Temurin 21.0.13.1+2、Gradle 9.8.1，沿用 gradle/libs.versions.toml、锁文件、打包和数据备份流程。关闭旧版后执行 .\gradlew.bat :composeApp:compileKotlinJvm jvmTest --offline --max-workers=4，868 项通过，无失败或跳过。运行 .\gradlew.bat :composeApp:run --offline --max-workers=4 主窗口响应，公告请求超时。下一步实测菜单、弹窗、深色模式与高 DPI，继续完善系统控件与内容区。未验证最终视觉效果，未实现真实背景折射。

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

详情页智能分析加入运行依赖缺口：按附件名和 README 推断项目所需的 .NET、Java、Python、Visual C++ 或 WebView2，与本机已安装类别比对，缺口列为需复核项并附依据，无法确定时不产生结论。三语各新增 7 条，补登 whatsnew 41。桌面 JVM 编译通过，JVM 测试 823 项通过，spotlessApply 通过；未实测真实项目的推断准确度，detekt 在四个模块仍有历史欠账。
## 2026-12-25 功能第七十三批 | 2.1.1（40） | 设置页 AI 解读入口

调整页「网络连接」分组新增「AI 解读」入口，子页可配置 OpenAI 兼容接口地址、模型和可选密钥并清除已保存密钥，与详情页共用同一份设置。三语各新增 4 条，补登 whatsnew 40。桌面 JVM 编译通过，JVM 测试 812 项通过，spotlessApply 通过；未实测子页真实显示，本批未新增 ViewModel 测试，detekt 在四个模块仍有历史欠账。

## 2026-12-25 功能第七十二批 | 2.1.0（39） | 发布者记录查看与清除

Windows 菜单新增「发布者记录」入口，可查看已记录的签名证书并多选清除，清除后同一来源重新按首次出现处理。数据层沿用第五十九批的 PublisherLedger，三语各新增 9 条，补登 whatsnew 39。桌面 JVM 编译通过，JVM 测试 812 项通过，spotlessApply 通过；未实测对话框真实显示与真实记录文件的清除，detekt 历史欠账未处理。

## 2026-12-25 功能第七十一批 | 2.0.9（38） | 智能分析扩展证据与可选 AI 解读

智能分析的本地证据从发布证据扩展到仓库与发布完整性：ProjectEvidence 纳入归档、复刻、许可证、最近推送、最新正式发布、预发布、空发布和校验文件，归档、复刻、无许可证、预发布、空发布、有提交但超一年未发版列为需复核，近一年有正式发布和带校验列为正面项，结论仍由本地规则给出。新增可选的 AI 解读：自配 OpenAI 兼容接口，地址限 https 或本机 http，预览出站内容并确认后才发送，出站内容只有公开项目事实，密钥经 KSafe 存入 tokens 实例，结果只作参考且不改变本地结论。三语各新增 31 条，补登 whatsnew 38。桌面 JVM 编译通过，JVM 测试 811 项通过，spotlessApply 通过；未实测对话框真实渲染与真实 AI 服务，KSafe 本机读写、Android 侧、konsist-test、lint 与 stabilityCheck 未验证，detekt 存在历史欠账。

## 2026-12-24 功能第七十批 | 2.0.8（37） | AI 智能中心最小版

详情页新增「智能分析」区块，ProjectAnalysis 复用来源证据、可运行性与星标数，输出四级本地规则结论和可解释发现。异常发布证据优先标为风险，停滞、低关注度与无匹配包需复核，证据不足时不作良好判断；不接外部 AI 服务，不自动决定安装。状态链路沿用 RawDetailsState 到 DetailsState，三语各新增 15 条，补登 whatsnew 37。桌面 JVM 编译通过，domain 374、data 341 项通过，spotlessApply 通过；未实测新区块真实渲染，Android 侧未验证。

## 2026-12-24 功能第六十九批 | 2.0.7（36） | 运行依赖检测独立入口

Windows 菜单新增独立「运行依赖检测」，不再依赖本机软件清单是否保存；五类运行时列出已装条目或未检测到，附便携版说明。RuntimeInventory 新增 missing()，三语各新增 2 条，补登 whatsnew 36。桌面 JVM 编译通过，domain 367、data 341 项通过，spotlessApply 通过，未实测对话框渲染。

## 2026-12-24 功能第六十八批 | 2.0.6（35） | 统一可运行性判断

详情页新增「可运行性」区块，统一给出可安装与建议包名、平台不匹配、架构不匹配、暂无法判断四种结论。判定在 core:domain 的 Runnability，复用既有平台分类结果，UI 为 sections/Runnability.kt。三语各新增 7 条，补登 whatsnew 35。桌面 JVM 编译通过，domain 367、data 340 项通过，spotlessApply 通过。未实测真实渲染，运行依赖缺口未并入结论。

## 2026-12-24 功能第六十七批 | 2.0.5（34） | 自建 Forgejo 来源键

WindowsSource.parse 支持 forgejo:主机/所有者/仓库（可带端口、localhost），自建 Forgejo 安装可绑定来源；既有 provider 不变。桌面 JVM 编译通过，domain 362、data 340 项通过，spotlessApply 通过，补登 whatsnew 34。未实测真实自建实例。绑定与来源证据对 GitHub、Codeberg、GitLab、自建 Forgejo、WinGet、Scoop 均已覆盖代码侧。

## 2026-12-24 功能第六十六批 | 2.0.4（33） | WinGet 与 Scoop 的来源证据

SourceEvidence.catalog 支持 winget:/scoop: 键，归属社区目录、发布者为包标识、维护状态未知；Windows 目录逐包复核显示来源证据行，详情页归属文案支持目录。三语各新增 1 条，补登 whatsnew 33。桌面 JVM 编译通过，domain 362、data 336 项通过，spotlessApply 通过。未实测真实目录复核界面，目录维护状态固定未知。

## 2026-12-24 功能第六十五批 | 2.0.3（32） | 普通下载安装的来源绑定

详情页安装成功后自动把安装结果绑定回仓库来源：按托管平台生成来源键，本机清单规范化名称唯一匹配才写入，重名、无匹配、冲突均跳过。接口在 core:domain 的 InstallSourceBinder，JVM 实现 WindowsInstallSourceBinder，WindowsInventory 新增 bind/bindTo，Android 空实现。桌面 JVM 编译通过，domain 360、data 336 项通过，spotlessApply 通过。Android 编译因本机无 SDK 未验证，自建 Forgejo 不支持来源键，真实安装绑定未实测。

## 2026-12-24 功能第六十四批 | 2.0.2（31） | 详情页并入异常发布证据

来源证据区块新增发布者不一致、未来发布时间、重复版本标签三类异常提示，判定在 SourceEvidence.Notice，DetailsViewModel 监听全部发布标签与选中发布时间。三语各新增 3 条，补登 whatsnew 31。桌面 JVM 编译通过，domain 360、data 331 项通过，spotlessApply 通过。未实测真实异常仓库渲染；Windows 更新链路的 ReleaseEvidence 保持独立用于更新前复核。「详情与风险」的异常发布证据已进入详情页。

## 2026-12-24 功能第六十三批 | 2.0.1（30） | 详情页统一来源证据

详情页新增「来源证据」区块，统一展示托管平台、发布归属（官方/第三方/自建/未知）、维护状态与发布者。模型与判定在 core:domain 的 SourceEvidence，经 DetailsViewModel、RawDetailsState、RawDetailsStateMapper 进入 DetailsState，UI 为 sections/SourceEvidence.kt。三语各新增 12 条，补登 whatsnew 30。

桌面 JVM 编译通过，domain 358、data 331 项通过，spotlessApply 通过。未实测真实渲染与多来源判定，WinGet、Scoop 目录证据未纳入同一模型。「详情与风险」的统一来源与维护状态已完成代码侧，异常发布证据仍主要在 Windows 更新链路。

## 2026-12-24 功能第六十二批 | 2.0.0（29） | 更新失败后的上一版恢复

托管 MSI 更新失败时核验备份清单，存在完整旧版安装包则提供「恢复上一版」，提示降级可能被拒绝，确认后以 msiexec /i /qn /norestart 重装并核对注册表版本。结果分已恢复、失败、未核实、无法恢复四种。逻辑在 UpdateRecovery，界面在 ManagedUpdatesDialog。三语各新增 6 条，补登 whatsnew 29，版本进位到 2.0.0。

桌面 JVM 编译通过，domain 352、data 331 项通过，已执行 spotlessApply。未实测真实 MSI 更新失败与降级。「更新与恢复」的失败恢复已完成代码侧，仍缺真实场景验收。

## 2026-12-24 功能第六十一批 | 1.9.9（28） | 系统级全局搜索热键

Windows 下通过 JNA 注册系统级热键（默认 Ctrl+Shift+Z），任意窗口或托盘状态触发都会唤回主窗口并跳到搜索页；退出或更换组合时注销旧热键。Windows 菜单新增热键对话框，可启停、选择预设组合，占用时提示冲突；配置写入 global-hotkey.properties。

解析、修饰键位与虚拟键码在 core:domain 的 GlobalHotkey，持久化在 GlobalHotkeyStore，注册在 desktop/WindowsGlobalHotkey.kt。三语各新增 4 条，补登 whatsnew 28。

桌面 JVM 编译通过，domain 352、data 325 项通过，已执行 spotlessApply。未实测真实热键与冲突。「日常使用」的全局搜索已完成代码侧，跨设备同步仍未做。

## 2026-12-24 功能第六十批 | 1.9.8（27） | Windows 托盘与关闭闭环

Windows 下注册系统托盘图标，支持打开主窗口、退出与双击唤回，提示文字显示进行中任务数。关闭窗口或退出时按 DownloadOrchestrator 阶段判断：有任务进行中可转到托盘继续、取消任务并退出或返回，无任务直接退出。取消并退出会先逐个取消活动任务。

任务计数、关闭判断、可选项与活动键清单在 core:domain 的 TrayExitPolicy，托盘实现为 desktop/TraySupport.kt，确认对话框为 TrayExitDialog.kt。三语各新增 6 条，补登 whatsnew 26 与 27。

桌面 JVM 编译通过，domain 348、data 322 项通过，已执行 spotlessApply。未实测真实托盘与关闭对话框。计划表中「日常使用」的托盘后台闭环已完成代码侧，全局热键与跨设备同步仍未做。

## 2026-12-23 功能第五十九批 | 1.9.7（26） | 分段下载与发布者记录

已知大小且不低于 8 MiB、服务器声明支持 Range 的下载改为最多四段并发拉取，写满后原子改名；任一段偏移、长度或响应码不符即删除临时文件并回退单流。分段临时文件纳入残留清理，取消会同时中止全部分段请求。

新增 publishers-v1.tsv（Zentra-Publishers/1）按来源记录首次通过复核的签名证书 SHA-256 与主体，安装复核区分一致、首次、变更、未签名、无效与无记录，证书变更阻止安装。托管 MSI 更新确认安装后写入，普通下载安装因缺少来源标识仍显示未知。

桌面 JVM 编译通过，domain 344、data 322 项通过。新增测试覆盖分段计划与合并、Range 不支持回退、偏移不符、资源消失、判定矩阵、账本往返与损坏文件、授权前拦截。未联网验证真实 CDN 行为，未实测窗口与真实证书。计划表中「可信下载」的分段并发与统一发布者核对已完成代码侧，仍缺真实下载与签名验收；「详情与风险」的统一来源证据与「安装与纳管」的普通安装来源绑定待补。

## 2026-12-23 功能第五十八批 | 1.9.6（25） | Windows 沙盒试用

Windows 文件菜单 → Windows 沙盒试用。共用只读 PowerShell 探针，新增系统版本类型与启动器检查。九项须全部通过。选择本地 EXE/MSI 后只复制单个文件，复核副本签名和 SHA-256，用户确认后重查环境和摘要。仅请求 WindowsSandbox.exe 打开 .wsb，禁用网络、剪贴板等，启用受保护客户端。手动在沙盒 C:\Trial 打开文件。取消或启动报错时清理，启动请求成功后由用户关闭沙盒并确认清理，取消清理会留存副本。无宿主安装回退路径。三语各新增 21 条。

桌面 JVM 编译通过，domain 344、data 307 项通过，无失败或跳过。新增 4 项覆盖预检缺失与冲突、只读配置、摘要及配置篡改、取消和启动失败清理。PowerShell 7 模拟判定 19 项通过。修复 Kotlin 调用 PowerShell 时查询引号丢失。本机沙盒功能未启用且启动器缺失，其他七项通过。未启用系统功能，未实测窗口、真实启动、隔离效果或安装。下一步在已启用沙盒的受控环境复核窗口、策略生效与关闭清理。

## 2026-12-23 功能第五十七批 | 1.9.5（24） | Windows 沙盒只读预检

新增 tools/SandboxPreflight.ps1，按微软先决条件检查客户端系统版本、架构、内存、系统盘空间、核心数、虚拟化和可选功能。未确认系统授权版本、重启状态或实际隔离能力，即使七项通过也仅提示待核实，始终禁止启动。未启用功能或运行安装包。

PowerShell 7 下 tools/SandboxPreflight.Tests.ps1 的 17 个模拟判定用例通过。本机只读检测为 Blocked，沙盒功能未启用，其余六项通过。Windows PowerShell 5.1 的脚本执行策略阻止运行，未改策略。新机 PATH 未找到 Java，未编译桌面端。下一步配置构建环境，接入 Kotlin 桌面入口及三语提示，复测未知状态与窗口交互。

## 2026-12-23 换机检查点

进度截至第五十六批，细节按下方倒序增量记录及 HANDOFF.md 顶部交接入口核对。后文早期功能盘点为历史基线。下一步按 [Windows Sandbox 先决条件](https://learn.microsoft.com/en-us/windows/security/application-security/application-isolation/windows-sandbox/windows-sandbox-install) 与 [配置说明](https://learn.microsoft.com/en-us/windows/security/application-security/application-isolation/windows-sandbox/windows-sandbox-configure-using-wsb-file) 设计只读预检，未确认隔离能力时禁止执行，不自动启用系统功能。尚未实现或实测沙盒试用。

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

2026-12-22 确认正式产品名为 Zentra，中文名为「臻途」，双语统一写作「Zentra（臻途）」。正式名称不加 Store。保留上游 Komi Store 的归属和许可信息。

代码托管于 [chenyang3333333/Zentra](https://github.com/chenyang3333333/Zentra)，保留 Komi Store 上游历史。模块命名、包名、签名、数据目录待单独确认。先补全功能，最后统一调整界面。最新完成边界与待办见 [交接清单](../HANDOFF.md)，下方源码盘点表记录重构起点。

2026-12-22 · Windows 优先，保留现有发现、搜索、下载、收藏、安装和更新流程。Kotlin Multiplatform 与 Compose 用于 Windows、macOS、Linux、Android、iOS、iPadOS，Web 使用 Compose/Wasm。鸿蒙暂缓。

## 目标架构与复用原则

长期遵循“取百家之长，补自身短板，避免重复造轮子”。保留 Kotlin + Compose 与 Web Compose/Wasm。先盘点 Komi Store 已有实现，再针对缺口选择直接接入、借鉴设计或自行实现，按模块渐进落地。

- 统一应用中心通过来源适配器连接 GitHub、Codeberg、Forgejo、WinGet、Scoop 等，复用已有搜索、下载和镜像接口。
- AI 智能中心负责项目分析、智能搜索和构建建议，无权审批或执行安装。
- 两个中心共用统一应用管理层，集中处理跨源身份去重、版本与更新来源归属、安装、更新、备份、回退及授权。应用身份与来源记录分开，同名仅作候选。
- 管理层优先选择兼容的官方产物。确认缺包后才评估可构建性，隔离构建与打包按需调用 Rust、Python、Node.js 等工具链。构建物仍须经过同一校验及授权流程。

### 复用调研队列

下表均为调研候选，尚未逐项验证或引入。优先官方接口与 CLI，接入前逐项记录维护状态、许可证与再分发条件、平台范围、凭证与隔离边界，完成最小样例并记录失败回退方式。不得据此复制代码、安装工具或外发数据。

| 模块 | 已有基础与候选 | 最小验证 |
| --- | --- | --- |
| 下载、匹配与识别 | 保留 Range、AssetSelector、DesktopDigestVerifier，比较 [komi-go](https://github.com/Destroyer236/komi-go) 和 [Obtainium](https://github.com/ImranR98/Obtainium) | 用固定发布清单和模拟本地记录验证断点、架构和同名冲突 |
| Windows 与便携管理 | 参考 [UniGetUI](https://github.com/Devolutions/UniGetUI) 的多源、批量与备份流程，评估 [WinGet CLI](https://github.com/microsoft/winget-cli)、[包目录](https://github.com/microsoft/winget-pkgs) 和 [Scoop](https://github.com/ScoopInstaller/Scoop) | 只读解析清单，核对包标识、版本、架构与发布者，禁止按名称自动绑定 |
| 工具链和构建 | 评估 [mise](https://github.com/jdx/mise)、[cargo-binstall](https://github.com/cargo-bins/cargo-binstall)、[open-source-store](https://github.com/marlon-agents/open-source-store) 及 [F-Droid 可复现构建](https://f-droid.org/docs/Reproducible_Builds/) | 样例覆盖优先取发布包、缺包回退、环境隔离、构建记录与重复校验 |
| 按需扩展 | Python 的 uv、pipx，Node.js 的 npm、pnpm，macOS 的 Homebrew，Linux 的 Flatpak | 在相应目标平台先验证只读查询与缺少工具时的降级 |

自主研发集中在跨源去重与更新归属、可构建性判断、隔离构建调度、统一装机清单和交互体验。第二批 Windows 工作沿用原有下载摘要与安装接口，借助系统 Authenticode 查询，清单先本地选择，后续再接入来源映射。

## 交付顺序

1. Windows 先补全搜索、下载校验、安装、选择纳管、更新与恢复。保留已有视觉改动，暂停非必要打磨。
2. 把共享层的 Java 网络、代理、凭证和文件操作拆到平台适配层。尽早验证 Web 跨域、离线收藏和下载，复测 Android 与桌面三端，再用 Xcode 验证 iPhone 和 iPad。
3. 独立安排 Windows 源码构建试点。当前仅做规划，技术选型、运行第三方代码和云端上传均未启动。
4. 最后统一 Nollie Client 风格液态玻璃，覆盖卡片、导航与内容区，加入强度、低功耗、主题、背景、强调色设置。以 100 条结果对比默认、低功耗和原版的帧耗时、内存及 GPU 占用，确认键盘和触控可用。

## 按源码盘点与验收

以下以 efda5302c 为基线。已有指找到实现入口，部分指缺少目标链路，缺失指未发现可用的完整实现。每行依次列出依赖和验收条件。

| 能力 | 基线和缺口 | 依赖与验收 |
| --- | --- | --- |
| 多源检索 | 部分。SearchSource、SearchRepositoryImpl 支持 GitHub、Codeberg 和 Forgejo 主机。Gitea 兼容性待逐站验证，缺 GitLab、WinGet 和跨源聚合 | 统一仓库及包标识，适配各源分页、限流与授权。跨源去重保留来源，单源断线可重试且不丢其他结果 |
| Windows 包匹配 | 部分。AssetSelector、DesktopInstaller 已识别扩展名及 CPU。无匹配时可能回退到错误架构，显式便携 ZIP 在搜索漏报 | 先筛系统与 CPU，再按稳定性、原生架构与格式选包。验证 ARM64、x64、x86、无匹配、便携和源码压缩包。后续提供安装版和便携版偏好 |
| 可信下载 | 部分。DesktopDownloader 已有 Range 续传，第五十九批加入四段并发与回退单流；MirrorLatencyProbeImpl 已测速，DesktopDigestVerifier 支持 SHA256；发布者按来源写入 publishers-v1.tsv 并在证书变更时阻止安装，第七十二批加入查看与清除入口 | 验证重启续传、服务器拒绝 Range、资源变化、镜像超时和分段重组。核对来源摘要、系统数字签名与发布者，冲突阻止安装，缺证据显示未知。真实 CDN、证书轮换与普通安装来源绑定仍待验收 |
| 详情与风险 | 部分。已有仓库详情、版本及资产列表；第六十三批加入统一来源证据（托管平台、官方/第三方/自建、维护状态、发布者），第六十四批并入异常发布提示（发布者不一致、未来日期、重复标签），第六十六批把 WinGet、Scoop 目录纳入同一模型并在逐包复核显示，第六十八批补上统一可运行性判断，第七十四批把运行依赖缺口并入分析结论（按附件名和 README 推断，与本机已安装运行库比对，未知时不产生结论）。剩余为可识别权限、停更等维护信号扩充 | 区分官方、第三方、自建。显示可构建性、中文、便携、签名、更新日、安装难度、维护状态、归档、停更、异常发布及可识别权限。许可证及商用条件附原文依据，无法判定时显示未知 |
| 安装与纳管 | 部分。DesktopInstaller 有安装入口，DesktopExternalAppScanner 是空实现。缺完整便携管理、批量安装与自选目录 | Windows 先用模拟清单验证去重、冲突与用户勾选，未选项目不写入。自定义下载目录和允许的安装目录，管理快捷方式及数据目录。批量操作逐项展示目标、失败和取消，不删除个人数据 |
| 更新与恢复 | 部分。AppsAction 有 OnUpdateAll 和取消，UpdateVerdict 已做匹配。AppsViewModel 与 DetailsViewModel 已接入 setSkippedReleaseTag，需验证跨源行为。第六十二批补上 MSI 更新失败后的旧版恢复与降级提示，真实失败场景仍待验收 | 依赖准确安装绑定和包来源。批量检测、忽略当前版本后可发现下一版。更新前保存配置及可用旧包，验证失败恢复；无法降级时预先说明，回退需单独确认 |
| 装机清单 | 部分。已有 ExportedAppList、Obtainium 导入导出和收藏。缺分类清单与换机批量恢复 | 版本化清单不含密钥，导入预览、合并去重、按目标平台重选安装包，逐项确认后执行并可重试 |
| 替代品、试用及依赖 | 缺失。建设可按用途浏览的开源替代品中心、条件式沙盒试用和运行库检查 | 标明替代关系及证据。检查 .NET、Java、Python、VC++ Runtime、WebView2 的架构和版本，提示后经确认从官方补齐。隔离环境缺失不执行试用，退出可清理试用数据 |
| AI | 部分。第七十批在详情页加入基于本地规则的智能分析，第七十一批扩展仓库与发布证据并加入可选的 AI 解读（自配接口、预览确认、密钥安全存储、不改变本地结论），第七十三批在设置页加入统一的 AI 入口。缺通俗介绍、自然语言检索、软件对比、替代推荐、中文更新摘要、健康分析和构建助手 | 自配 API 或本地模型。默认不上传，预览出站内容，密钥由平台安全存储。输出附依据，离线或拒绝授权仍能手动操作，构建助手遵守下文隔离规则 |
| 日常使用 | 部分。DesktopApp 有窗口内 Ctrl+F，已有 Favourites、AutoTranslate；第六十批补齐托盘与关闭窗口的任务取消/退出闭环，第六十一批加入系统级全局搜索热键与冲突提示。跨设备同步未做，自定义合集能力待扩充 | 验证热键冲突及解除、收藏分组、同步冲突与撤销授权、翻译失败保留原文、托盘退出与后台任务取消 |

### 平台边界

- Windows 优先验证签名、WinGet 与本地清单。macOS 需独立签名、公证和应用包适配，Linux 按发行版、包管理器及沙盒权限分流。各端均需独立测试。
- Android 复用已有安装与扫描能力，按系统授权确认，测试包可见性。iOS 与 iPadOS 用 Xcode 和签名设备分别验收手机、平板布局，默认仅提供允许的分发跳转与导出。
- Web 需验证 Wasm、跨域、浏览器存储与文件授权。浏览器不承诺本机扫描、后台常驻、全局热键或直接安装。各端不支持的操作展示原因及可用替代入口。

## 第二十九批实施进度

Windows GitLab 发布包预检使用 [Releases API](https://docs.gitlab.com/api/releases/) 读取最新发布的 assets.links，按系统架构及文件名筛选 EXE、MSI 和明确标注的便携 ZIP。区别没有发布、无候选、架构未知及请求失败。仅展示候选，不据此判定可信或允许安装。未接入资产下载、清单绑定及更新。

## 第二十八批实施进度

聚合结果支持将多个兼容来源加入装机清单。分类与来源标识分别验证，禁止将分类解析为额外来源。保留已有来源的归属，确认前只预览新增条目，保存时比对原始清单，保留上一份备份。暂不接受 GitLab 与自定义 Forgejo，未触发下载、绑定或安装。

## 第二十七批实施进度

Windows 搜索扩展到 [WinGet search](https://learn.microsoft.com/en-us/windows/package-manager/winget/search)、[Scoop Main](https://github.com/ScoopInstaller/Main) 和配置内的 Forgejo 域名。目录 ID 与 main/名称对应清单既有来源键，跨源只采用用户关联。Scoop 使用 [Git Trees](https://docs.github.com/en/rest/git/trees)，拒绝截断响应。新增来源默认不勾选，未检测到 WinGet 时禁用。尚未提供目录包直接安装与更新。

## 第二十六批实施进度

Windows 新增独立聚合入口，同时检索 GitHub、Codeberg 与 [GitLab 公开项目](https://docs.gitlab.com/api/projects/)。限定来源和项目路径，优先完全匹配，按用户明确关联分组，同名保留独立结果。可选来源打开浏览器，不写绑定。不推断官方身份或安装条件。待接入 Windows 软件包目录及自定义主机，补联网验收。

## 第二十五批实施进度

Windows 纳管下载使用绑定标识、本机版本、来源、仓库、发布、文件及摘要信息生成稳定的临时文件名。重新检查后可定位历史分片，只有资源 ID、大小、摘要一致且分片长度有效时才尝试续传。仍按现有流程重新确认、备份和校验完整文件，不重放授权或安装。以本机回环服务验证匹配时的 Range 偏移和不匹配时的完整下载。

## 第二十四批实施进度

Windows 纳管更新批次沿用现有 20 项限制，按次序确认。已忽略、不支持或待复核的项目跳过。结果按项目保留，允许选择未开始或备份下载失败项重试。安装结果不确定时先复核，系统繁忙或需要重启则停止。仅同一会话同一检查结果复用下载临时名，不保存执行授权。跨会话下载恢复及联网走查待验证。

## 第二十三批实施进度

Windows 纳管 MSI 在安装授权及复核通过后、交接系统前保存待复核记录。已核实成功、用户退出或系统繁忙会清除记录，其他结果留待重新打开更新中心复核。不自动扫描或重新安装。旧版残留、重复产品代码、版本不符和目标已绑定均不迁移。预览确认后复查来源与本机清单，并备份旧绑定。当前仅处理安装后的复核，不恢复下载进度。

## 第二十二批实施进度

Windows 纳管 MSI 使用 [msiexec /norestart](https://learn.microsoft.com/en-us/windows-server/administration/windows-commands/msiexec)，按 [Installer 返回码](https://learn.microsoft.com/en-us/windows/win32/msi/error-codes) 区分 1602、1618、1641、3010 和其他失败。返回 0 后查找唯一匹配的 MSI 产品代码，比对产品名及目标版本。无法确认时不报已更新。配置提取需要单独确认，原文件保持不动。跨进程恢复与重启后复核仍待做。

## 第二十一批实施进度

Windows 纳管更新可选择核验下载包。仅支持对具有当前版本可信 MSI 备份、签名证书相同、名称与版本匹配、已安装产品代码匹配参考包且新包产品代码或升级系列一致的 MSI 请求单独授权。确认后重新验证，取消或证据变化均不启动。启动系统安装程序不代表安装完成。待补退出结果、重启提示、重新识别及失败恢复。

## 第二十批实施进度

Windows 纳管单项更新可选择备份并下载。沿用 GitHub 发布资源匹配、下载器和摘要校验，先备份，再重新核对绑定、忽略状态、仓库 ID、版本和发布资产。下载前后验证备份，文件大小及摘要通过后才将临时文件重命名。备份路径在本次操作结束时展示。安装授权、签名、任务持久化、失败自动恢复和其他来源待做。

## 第十九批实施进度

纳管更新支持单项手动备份。自动带入来源和本机版本，检查忽略状态、版本、绑定和发布资产的标识、路径、大小及摘要字段是否变化。没有上游摘要时只允许按本地文件清单备份，不授予安装权限。文件复制后按预览摘要校验，再原子移动到新目录。后续仍需执行前自动备份、更新任务失败后的恢复与逐项重试。

## 第十八批实施进度

Windows 独立更新中心只查询用户选择且唯一绑定到本机记录的 GitHub、Codeberg 来源。最多 20 项，区分查询失败、不支持、相同、本地较新、版本未知、无兼容包及可用更新。忽略按本地记录、来源、精确版本隔离，仍可查看并取消，新版不继承。更新前备份、下载交接、安装授权与失败重试仍待实现。

## 第十七批实施进度

回退检查区分版本、签名、产品信息、参考包、身份与缺少降级依据。即使同一产品也不自动执行。校验备份后可单独提取摘要符合清单的 ini、json、toml、yaml、yml、xml、cfg、conf、properties 文件，仅复制到新目录。缺失、变更、清单外及其他扩展名不提取。确认后合格列表改变则中止。扩展名只用于筛选，未验证内容语义，禁止自动导入。

## 第十六批实施进度

Windows 回退诊断增加 MSI 产品代码核对。仅取 WindowsInstaller 标记为 1 且卸载键为有效 GUID 的记录。跨产品代码时需用户提供当前安装版本的 MSI，参考包的签名证书、本机产品代码、名称、版本与候选包的升级代码分别满足比对条件才提示同系列。不同代码本身不表示不兼容。证据冲突、缺失及 EXE 不能由此推断可降级。下一步验证安装器明确支持的恢复路径与拒绝原因，继续保持诊断和执行授权分离。

## 第十五批实施进度

Windows 只读核对签名有效的 EXE 和 MSI 的 ProductName 与 ProductVersion，分别提示名称差异、版本差异、未知和相符。只比较完整名称和数字版本，允许尾部零差异。打包器名称、语言差异可能引起不匹配。尚需稳定产品标识与可降级依据，不能据此自动执行。

## 第十四批实施进度

Windows 已接入回退候选签名检查。双方签名有效且证书 SHA-256 相同才显示匹配，检查前后摘要不一致时不采信结果。证书轮换会显示不同。同证书不能证明产品相同或允许降级。产品归属、降级能力及执行授权待验证，其他端需另接平台验签能力。

## 第十三批实施进度

回退前检查覆盖文件完整性、唯一来源绑定、当前版本比较和单个安装包候选。未核实证书归属、软件是否支持降级及配置兼容性，不执行降级。

## 第十二批实施进度

Windows 已具备手动文件级备份、校验和恢复到新目录的能力。仅处理用户明确选择的文件，备份不加密。尚未接入自动更新前的备份流程，恢复副本不表示系统软件已降级。

## 第十、十一批实施进度

Windows 预检可主动选择按本地绑定比较版本。明确区分无记录、未授权读取、来源不同、无法比较、相同、本地较新与存在新版。已绑定项目不能通过清单新装功能代替更新流程。绑定数据已支持上一版预览恢复，尚需对受控的软件配置及旧包实施备份恢复，验证独立的更新操作。

## 第九批实施进度

装机队列可手动恢复下载历史。重新解析已选 GitHub 来源和发布资源，检查兼容性、已有应用、命名冲突、文件大小和摘要。缺少文件时由用户决定是否继续下载。尚未验证跨设备迁移和真实窗口操作。

## 第七、八批实施进度

清单下载确认绑定到具体发布资源，拒绝活动任务的跨源覆盖，失效时重新预检。待安装文件在交接前复核，已持久化摘要可用于恢复检查。Windows 文件菜单提供当前会话的清单下载队列，复用下载调度器。暂停、继续、失败重试、取消及模拟文件被替换已覆盖自动测试，真实桌面交互、重启后的完整队列恢复与安装结果识别待验收。

## 第六批实施进度

GitHub 清单下载要求用户逐项确认，复用下载队列和摘要校验，并延迟到用户单独授权才安装。队列入口核对仓库、版本、文件名、HTTPS 来源、摘要格式及既有任务。其他来源仍限预检。新增测试覆盖下载规格与来源不符，完整交互、失败重试及批量恢复尚待验收。

## 第五批实施进度

Windows 装机清单已支持手动选择最多 20 个来源预检。本地关联冲突时不请求该组来源。GitHub 和 Codeberg 复用详情仓库查询，核对项目名称，检查最新稳定版 EXE、MSI、便携 ZIP 和 SHA-256 提供状态。WinGet 仅确认目录查询成功，Scoop 暂无查询实现。未知、请求失败、未找到兼容包分开展示，均不自动启动构建或安装。

## 第四批实施进度

桌面分类清单可保存、合并、导出、恢复上一份备份。使用 WindowsSource 的格式校验和来源标识，按用户明确填写的首选与备用来源去重，拒绝互相冲突的归属。未将手动归属视作官方认证，尚需做目标平台资产预检、用户逐项授权、安装队列与失败重试。

## Windows 第三批实施进度

复用 [WinGet show](https://learn.microsoft.com/en-us/windows/package-manager/winget/show) 精确查询与已安装的官方 CLI，不随应用再分发。通过版本和参数检查，实际源可用性待验。支持手动标记 GitHub、Codeberg、WinGet 与 Scoop 来源，拒绝同一来源绑定多条本机记录。不同来源的同名软件仍按独立记录处理。尚未完成自动跨源识别和基于绑定的更新。

## Windows 第二批实施进度

已接入安装前 SHA-256 反馈、系统签名状态、证书主体和确认后文件复核。证书主体尚未与项目预期发布者绑定。Windows 本机清单为显式授权后读取、按注册表键去重、本地选择保存。后续按软件标识、发布者和来源交叉验证，再由用户确认绑定；当前仅保存选择，未启用自动更新。测试使用模拟清单，未操作个人软件。

## 缺少官方兼容安装包时的处理

沿用 [现有资产匹配规则](agents/releases-and-assets.md)，详情页和更新检查共用同一判断。先识别仓库、产品线、版本、操作系统和架构。请求失败、限流或无权限时显示查询失败并允许重试，不能据此认定没有官方包。

| 状态 | 判断条件 | 用户可执行的操作 |
| --- | --- | --- |
| 官方包 | 发布者提供匹配当前产品及平台的可安装资产 | 优先进入原有下载与校验流程。校验失败时阻止安装 |
| 可自动构建 | 确认没有兼容资产，且静态分析找到已验证的构建模板，许可、工具链、依赖和签名条件都满足 | 展示来源、提交、预计资源和产物类型，用户选择构建 |
| 暂不支持 | 缺少可信构建路径、许可待确认、目标不明确、缺依赖或平台禁止安装 | 给出具体原因、项目链接和重新检查入口 |

### Windows 试点

1. 从公开、许可明确、依赖可锁定的单一桌面程序开始。固定仓库及完整提交 SHA，记录标签、子模块、锁文件、工具链与模板摘要。先静态读取清单和构建说明，分析阶段不执行仓库脚本。
2. 只在一次性隔离环境中构建。禁用宿主目录写入、宿主凭证、签名密钥和宿主服务访问。按清单限制依赖来源并校验摘要，执行阶段默认断网，限制 CPU、内存、磁盘和时长。隔离不可用时停止。
3. 分离构建与打包。仅导出预期的普通文件，检查目标架构、包内容、签名状态和 SHA256。记录构建环境、来源及脱敏日志。摘要用于核对完整性，不能替代官方签名。未获许可不再分发，不冒用上游签名。
4. 安装前明确显示“非官方源码构建”、提交、签名状态、目标目录、权限和覆盖影响。用户单独确认后交给系统安装流程。取消、超时、校验失败或签名不兼容时保留旧版本，不自动提权或降级。
5. 更新绑定仓库、产品线、平台、构建来源与提交，分开保存官方资产标识和自建产物记录。新版本重新评估并校验。若恢复官方发布，提示来源变化及迁移风险，确认后再切换。失败时展示脱敏原因、重试和恢复入口。

### 后续决策与验收

优先评估本地隔离环境的可用性与资源成本。云端或混合方案须另行确认上传范围、隐私、费用和留存策略。AI 仅辅助解释构建说明、提出待审核模板和分析失败原因，无权直接执行命令、审批安装或读取密钥。

用受控样例覆盖官方包优先、仅源码可构建、错误架构、子项目错配、缺许可、依赖摘要错误、隔离失败、超时、取消安装、签名变化及恢复官方包。通过条件包括失败不改变现有安装、日志无凭证、同一产物可追溯到提交和模板。其余平台逐端评估签名与分发能力，Web 只呈现允许的操作。
