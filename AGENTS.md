# Zentra（臻途）维护约定

- 从第 57 批起，按完整功能或独立修复划分批次，连续完成实现、界面、测试与记录，不在每个小步骤停下。仅在用户明确要求更新版本时，才在 gradle/libs.versions.toml 将 projectVersionName 按 x.x.x 十进制加一，低两位逢十归零进位（1.9.9 → 2.0.0），projectVersionCode 同步加一。日常改动不升版、不新增独立的应用内更新卡片。用户要求升版时汇总自上次升版以来的改动，统一维护三语更新记录和索引。DEVLOG.md 每批单列日期、批次、版本与构建号、改动、验证结果、失败原因、未验收项和下一步。保留历史真实版本。
- 接手先读 [HANDOFF.md](HANDOFF.md) 最新状态、[重构计划](docs/REFACTOR_PLAN.md) 与 [开发日志](DEVLOG.md)。交接、说明、必要的新注释和本项目 Git 提交用中文。上游规范见下文和 [代码风格](docs/code-style.md)。
- 用户与 Codex 共同维护。先盘点已有模块，再按缺口评估官方接口、CLI、设计借鉴和自研。引入依赖前记录许可与再分发、维护状态、平台、凭证边界和最小验证。沿用 Kotlin + Compose，Web 用 Compose/Wasm。Windows 首发，功能优先，保留现有视觉改动，最后统一液态玻璃。
- 变更前核对目标、直接依赖与配置。Windows 依赖默认放在 `D:\DevEnv`，使用官方来源并校验。新增界面文本同步英文、简体、繁体资源。已有上游名称、包标识、签名、数据路径和许可信息不得随意替换。
- 以临时目录、模拟清单和受控安装包验证。开发授权不包括实际接管个人软件、安装、回退、上传数据、付费或发布。AI 只提供建议。用户确认与文件复核由管理层执行。不得提交凭证、个人数据库或本机构建缓存。
- 每批完成后复测受影响入口，共享逻辑扩大验证。更新 DEVLOG、HANDOFF 与计划中的已验收范围、未验收项、失败原因和下一步。不要把编译成功写成端到端验收。提交或推送需用户授权，核对目标分支和远端，禁用强推。多机并行用独立分支。
- Windows 正式交付时制作并核对图标，常规包之外另交付单文件 EXE，从仅含该文件的目录验证启动、记录 SHA-256、临时解包位置与运行环境。用户要求发布时将单文件 EXE 作为 Release 附件上传并核对大小和摘要。源码提交不带发行二进制。

# Komi Store

Open-source app store for apps released on GitHub, Codeberg and other Forgejo forges. Kotlin Multiplatform and Compose Multiplatform: one codebase for Android (min API 26) and Desktop (Windows, macOS, Linux). Package `zed.rainxch.githubstore`.

## Map

- `composeApp/`: shared app code and the Desktop entry point: navigation (`GithubStoreGraph`, `AppNavigation`), DI wiring (`ViewModelsModule`, `initKoin`)
- `androidApp/`: the Android application: `MainActivity`, `GithubStoreApp`, manifest, resources, R8 rules
- `core/domain`: interfaces, models and pure logic, no framework imports
- `core/data`: repositories, Ktor clients, Room, Koin modules, Android and Desktop implementations
- `core/presentation`: the `Personality` design system, `Komi*` components, strings for 14 locales
- `feature/<name>/{domain,data,presentation}`: one folder per feature; some have only `presentation`
- `konsist-test/`: architecture rules; `build-logic/convention/`: convention plugins; versions in `gradle/libs.versions.toml`

## Build and run

```bash
./gradlew :androidApp:assembleDebug     # Android APK
./gradlew :composeApp:run               # Desktop
```

JDK 21+ and the Android SDK. Sign-in uses `GITHUB_CLIENT_ID` from `local.properties` when set.

## Before you push

CI runs these on every pull request. Existing findings live in committed baselines, so only new ones fail.

```bash
./gradlew spotlessApply                  # formats the files you changed
./gradlew compileKotlinJvm compileAndroidMain :androidApp:compileDebugKotlin jvmTest detekt :konsist-test:test
./gradlew lintDebug lintAndroidMain
./gradlew stabilityCheck                 # its own invocation, after compileKotlinJvm compileAndroidMain
```

In Claude Code, `/verify` runs the same steps. CI also lints agent docs with agnix. Details and baseline rules: `docs/agents/checks.md`.

## Rules the tools don't check

The full rule set, with examples, is `docs/code-style.md`. These apply to almost every change:

- A screen is a `FooRoot` that collects state and events, calling a stateless `FooScreen(state, onAction, modifier)`.
- A ViewModel exposes one `state: StateFlow`, takes one `onAction(FooAction)` with a sealed `FooAction`, and sends one-off effects through a `Channel`.
- Errors are typed and become string resources in the UI. Never show `Throwable.message`, and never wrap suspend calls in `runCatching`.
- Use `Komi*` components and `LocalPersonality` tokens, not `MaterialTheme` or color literals.
- All user-visible text, content descriptions included, comes from `Res.string`.
- No KDoc and no comments that restate the code; comment only non-obvious invariants and workarounds. No em-dashes.
- Don't guess APIs, versions or flags. Read the code or the docs first.

## Read when relevant

- `docs/agents/architecture.md`: layers, navigation, DI, core repositories, adding a feature
- `docs/agents/checks.md`: CI checks, baselines, warnings as errors, the stability analyzer
- `docs/agents/sign-in.md`: OAuth handoff, device flow, personal access tokens, the `X-GitHub-Token` header
- `docs/agents/forges.md`: Codeberg and Forgejo clients, per-host tokens, `RepoIdCodec`
- `docs/agents/releases-and-assets.md`: how releases, assets and installed apps are matched
- `docs/agents/platform.md`: silent installs, local network access, Desktop logs, encrypted storage, Gradle memory
- `docs/agents/translation.md`: translation providers
- `docs/agents/reviews.md`: ratings and reviews, the API contract with the backend
- `docs/agents/distribution.md`: installers, signing, Homebrew and WinGet (maintainers)
- `feature/<name>/CLAUDE.md`: notes for one feature
- `docs/quality/findings.md`: the research behind the rules
