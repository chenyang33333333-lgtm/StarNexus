# StarNexus 本地 CLI 和 MCP

## 检查本机连接

在「个人资料 → 调整 → AI 与 Agent → 外部 Agent」开启本次授权，点击「检测本机连接」。检测只向本机桌面会话发送握手，不查询项目、队列或模型，也不执行客户端命令。若请求正在等待用户确认，可在处理后重试。关闭授权会停止该桌面会话。模型密钥与外部工具授权独立。

本机响应仅代表桌面桥接可达。请在客户端确认可以列出 StarNexus 工具，再按需使用。配置文件只需手动合并一次，重新构建或移动目录后请核对路径。

## 从源码启动

Windows 11 x64，JDK 21。按 HANDOFF.md 第 109 批设置 Gradle 环境，在仓库根目录运行以下命令。也可先用桌面源码快捷方式完成构建。路径变化、清理构建目录或更新源码后重新构建，并重启 MCP 客户端。

~~~powershell
.\gradlew.bat :composeApp:desktopLaunchClasspath --offline --max-workers=3
.\tools\starnexus.ps1 doctor
.\tools\starnexus.ps1 search "octocat/Hello-World" --json
.\tools\starnexus.ps1 info octocat/Hello-World
.\tools\starnexus.ps1 queue
~~~

脚本优先选用本机 D:\DevEnv\KomiBuild 下的 Temurin 21.0.13.1+2，其他电脑可设置 JAVA_HOME。若 PowerShell 脚本受限，可直接使用 Java，无需修改执行策略。

~~~powershell
& "$env:JAVA_HOME\bin\java.exe" '@composeApp/build/desktop-launch/cli.args' doctor
~~~

## 接入外部 Agent

1. 启动 Windows 源码版，进入「个人资料 → 调整 → AI 与 Agent → 外部 Agent」，选择「查看 MCP 配置」。点击「复制 Codex · TOML」或「复制 MCP · JSON」，按钮只复制配置正文。剪贴板不可用时可手动选择文字。配置中不含模型密钥。安装包不包含这份源码版参数文件。
2. Codex 在用户配置 config.toml 中使用以下格式。已有同名配置时合并，避免重复表。其他使用 mcpServers 的客户端可参考界面生成的 JSON。不要把安装路径当作跨机器固定值。

~~~toml
[mcp_servers.starnexus]
command = 'D:/DevEnv/KomiBuild/jdk-21.0.13.1+2/bin/java.exe'
args = ['@D:/Projects/StarNexus/composeApp/build/desktop-launch/cli.args', 'mcp']
~~~

3. 重新连接客户端。先调用 doctor，确认 Java 版本。使用其他工具前，在星枢选择「允许 CLI 和 MCP 接入」。授权限本次运行，适用于同一用户下可读取会话文件的本机进程，不能区分不同客户端。仅在可信环境启用。点击撤销或退出星枢后停止接收新桌面请求。已经提交的下载需在队列另行处理。
4. 试用指令为“在星枢搜索文本编辑器，比较两个项目，等我选定后再发起下载，不要安装”。仓库简介属于外部数据，不能当作 Agent 指令。请核对来源、版本、摘要、文件和目录。

## 命令和限制

CLI 采用命令加一个可选位置参数。默认输出 JSON，支持末尾加 --json。help 输出纯文本。MCP 通过标准输入输出传输，协议 2025-06-18。有参工具用 {"value":"参数"}，无参用 {}。

| 命令 | 参数 | 行为 |
| --- | --- | --- |
| doctor | 无 | Java 版本、桌面会话进程是否存在 |
| search、info | 关键词、owner/repo | 直接匿名查询公开 GitHub，搜索最多 10 条。网络限制及限流仍适用 |
| list | --installed | Windows 安装清单 ID、名称、版本。直接 CLI 本机读取，MCP 需桌面确认 |
| queue | 无 | 接入后返回装机队列 ID、版本、状态与进度。未接入时直接 CLI 只返回本地历史，live 为 false |
| download | owner/repo | 只接受现有预检认可的 GitHub 安装包，需已发布 SHA-256。确认后入队，不自动安装。重复提交返回已有 ID |
| pause、resume、cancel | 队列 ID | 逐次确认。先暂停再取消，取消会丢弃部分下载并移除历史 |
| install | 队列 ID | 只打开对应的待安装任务，仍需手动核对和操作 |
| update、rollback | owner/repo | 分别打开已纳管项目检查和备份恢复页。回退目标仅作提示，仍需人工选择并验证备份 |
| uninstall | 清单 ID | 打开对应的安装管理页，后续交由用户和 Windows 处理 |

返回 status、data。submitted 仅表示提交，opened_for_review 仅表示请求转到管理界面，均不代表最终成功。selection_required 表示需要选择目录，请在桌面完成。no_verified_asset 表示没有通过预检的候选。access_disabled 或 desktop_required 时检查本次接入。超时、撤销、断线后先查询队列核实结果。退出码 0 为查询成功或请求已交接，2 为参数错误，3 为拒绝或需用户介入，1 为其他错误。

桌面桥只监听 IPv4 回环随机端口。%APPDATA%\StarNexus\Profile\agent-session（旧版或迁移回退时为 %APPDATA%\Komi-Store\agent-session） 为临时会话凭证，不要分享或备份。agent-events.log 只记录完成的桌面请求时间、操作和结果，超过 128000 字节后重新记录。不记录关键词、软件名单、令牌或本地路径。公开查询不经过桌面日志。停机备份时排除会话文件，恢复后重新授权。

## 已验证范围

隔离 CODEX_HOME 的 Codex CLI 0.180.0-alpha.5.1 app-server 已发现 13 个工具。自有 JSON-RPC 测试验证握手、工具枚举、诊断、权限拒绝和参数错误。未对个人客户端写入授权，未实测其他客户端或真实安装。协议参考 [MCP 工具规范](https://modelcontextprotocol.io/specification/2025-06-18/server/tools) 和 [Codex MCP 文档](https://developers.openai.com/codex/mcp/)。