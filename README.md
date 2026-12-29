<img src="core/presentation/src/commonMain/composeResources/drawable/starnexus.png" width="96" alt="StarNexus 图标" />

# StarNexus（星枢）

在 Windows 上发现开源软件、管理下载和检查更新。支持从 GitHub、Codeberg 等来源查找项目，也可以通过本地 CLI 或 MCP 接入 Agent。

[下载 Windows x64 单文件版](https://github.com/chenyang33333333-lgtm/StarNexus/releases/latest/download/StarNexus.exe) · [版本记录](https://github.com/chenyang33333333-lgtm/StarNexus/releases) · [反馈问题](https://github.com/chenyang33333333-lgtm/StarNexus/issues) · [CLI 与 MCP](docs/AGENT.md)

下载后双击 `StarNexus.exe`。应用自带 Java 运行时，首次启动需要解包。公开版 2.5.1 未签名。

## macOS 测试版

[双架构构建记录](https://github.com/chenyang33333333-lgtm/StarNexus/actions/workflows/starnexus-macos.yml)中，只有通过镜像挂载和窗口启动检查的任务才提供测试附件。Apple Silicon 选择 arm64，Intel 选择 x86_64。解压附件后在所在目录运行 `shasum -a 256 -c *.dmg.sha256` 核对镜像。测试包未做 Developer ID 签名或公证，系统可能阻止打开。下方上游 Komi Store 的下载与 Homebrew 说明不适用于 StarNexus。

在对应架构的 Mac 上用 JDK 21 运行 `./gradlew :composeApp:packageDmg`。若要复测镜像，在独立且已登录图形桌面的测试机上运行 `bash tools/TestMacPackage.sh "$(uname -m)"`。测试脚本只挂载镜像，不复制到应用程序目录。保留历史数据路径，首次体验建议使用独立测试账户，避免同时打开旧版和新版。

## Windows 数据迁移（当前源码版）

首次运行前，请完全退出旧版（包括托盘），并备份旧配置。新版复制并逐文件核对配置，保留旧目录。新目录已经存在时优先使用新目录，两个版本之后的更改不会自动同步。

| 用途 | 新目录 | 旧目录 |
| --- | --- | --- |
| 设置、收藏、数据库 | `%APPDATA%\StarNexus\Profile` | `%APPDATA%\Komi-Store` |
| 下载位置记录、翻译缓存 | `%LOCALAPPDATA%\StarNexus\Storage` | `%LOCALAPPDATA%\GithubStore` |
| 新运行日志 | `%LOCALAPPDATA%\StarNexus\logs` | `%LOCALAPPDATA%\Komi-Store\logs` |

已下载文件和旧日志留在原处。备份时排除临时凭证文件 `agent-session`。如果旧文件被锁定，请退出占用程序后重启星枢。恢复旧版时使用保留的旧目录。

## 开发与来源

StarNexus 基于 [Komi Store](https://github.com/komi-store/komi-store) 开发，原项目名为 Zentra。请保留[许可信息](LICENSE)。开发说明见[交接文档](HANDOFF.md)、[开发约定](AGENTS.md)、[计划](docs/REFACTOR_PLAN.md)和[开发日志](DEVLOG.md)。

<details>
<summary>上游 Komi Store 原始介绍、贡献者及下载说明（仅适用于上游项目）</summary>

<div align="center">
  <br/>
  <img src="media-resources/app_icon.png" width="200" alt="Komi Store app icon" />

# Komi Store

</div>

<p align="center">
 <a href="https://github.com/komi-store/komi-store/releases/latest">
  <img src="https://api.github-store.org/v1/badge/komi-store/komi-store/downloads/5/2?label=Downloads%20:" alt="Downloads"/>
</a>
<a href="https://github.com/komi-store/komi-store/stargazers">
  <img src="https://m3-markdown-badges.vercel.app/stars/3/2/komi-store/komi-store" alt="Stars"/>
</a>
<a href="https://github.com/komi-store/komi-store/releases/latest">
  <img src="https://api.github-store.org/v1/badge/komi-store/komi-store/release/9/1?label=Latest%20version%20:" alt="Latest release"/>
</a>
</p>

<table align="center">
  <tr>
    <td>
      <a href="https://trendshift.io/repositories/22313" target="_blank"><img src="https://trendshift.io/api/badge/repositories/22313" alt="komi-store%2Fkomi-store | Trendshift" width="250" height="55" /></a>
    </td>
    <td>
      <a href="https://hellogithub.com/en/repository/kurikomi-labs/komi-store" target="_blank"><img src="https://abroad.hellogithub.com/v1/widgets/recommend.svg?rid=a95f4a4830bc4a69b56f96ac7efaacf8&claim_uid=sOz1lfiG4ARQYIK&theme=dark" alt="Featured｜HelloGitHub" width="250" height="54" /></a>
    </td>
  </tr>
</table>

<div align="center">

## Project Overview 🗺️

Komi Store is a cross-platform app store for releases on GitHub, Codeberg and other Forgejo or Gitea forges, designed to simplify discovering and installing open-source software.

</div>

---

<div align="center">
  <a href="https://github.com/Safouene1/support-palestine-banner/blob/master/Markdown-pages/Support.md">
    <img src="https://raw.githubusercontent.com/Safouene1/support-palestine-banner/master/banner-project.svg" alt="Support Palestine" style="width: 100%;" />
  </a>
</div>

> [!CAUTION]
> Free and Open-Source Android is under threat. Google will turn Android into a locked-down platform, restricting your essential freedom to install apps of your choice. Make your voice heard – [keepandroidopen.org](https://keepandroidopen.org/).

<p align="center">
  <img src="media-resources/banner.jpeg" width="99%" />
</p>

| 1 | 2 | 3 | 4 | 5 | 6 |
| --- | --- | --- | --- | --- | --- |
| ![](media-resources/screenshots/mobile/01.jpg) | ![](media-resources/screenshots/mobile/02.jpg) | ![](media-resources/screenshots/mobile/03.jpg) | ![](media-resources/screenshots/mobile/04.jpg) | ![](media-resources/screenshots/mobile/05.jpg) | ![](media-resources/screenshots/mobile/06.jpg) |

---

### Download

<p>
  <a href="https://github.com/komi-store/komi-store/releases">
    <img src="https://i.ibb.co/q0mdc4Z/get-it-on-github.png" height="80" alt="Get it on GitHub" />
  </a>
  <a href="https://f-droid.org/en/packages/zed.rainxch.githubstore/">
    <img src="https://f-droid.org/badge/get-it-on.png" height="80" alt="Get it on F-Droid" />
  </a>
</p>

> [!IMPORTANT]
> **macOS Users:** You may see a warning that Apple cannot verify Komi Store. This happens because the app is distributed outside the App Store and is not notarized yet. Allow it via System Settings → Privacy & Security → Open Anyway, or run `xattr -dr com.apple.quarantine /Applications/Komi-Store.app` after installing.

**Scoop**

```powershell
scoop bucket add komi-store https://github.com/komi-store/komi-store-scoop-bucket
scoop install komi-store/komi-store
```

**WinGet**

```powershell
winget install zed.rainxch.githubstore
```

> [!TIP]
> **macOS Users:** Install Komi Store with Homebrew.

**Homebrew**

```bash
brew tap komi-store/komi-store
brew install --cask komi-store
```
---

### Features

- **Smart discovery**
- **Recently Released**
- **Release browser & installs**
- **Download mirror system**
- **Rich details screen**
- **App management**
- **Collections**
- **Tweaks**
- **Localization** (Available in 14 languages)
- **Network & performance**

---

### Team

<table align="center">
  <tr>
    <td align="center">
      <a href="https://github.com/rainxchzed">
        <picture>
          <source media="(prefers-color-scheme: dark)" srcset="https://wsrv.nl/?url=github.com%2Frainxchzed.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=0d1117&maxage=7d" />
          <img src="https://wsrv.nl/?url=github.com%2Frainxchzed.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=ffffff&maxage=7d" width="110" alt="rainxchzed" />
        </picture>
      </a>
      <br />
      <a href="https://github.com/rainxchzed"><b>rainxchzed</b></a>
      <br />
      <img src="https://img.shields.io/badge/Creator-3D4654?style=flat-square" alt="Creator" />
    </td>
    <td align="center">
      <a href="https://github.com/illumiat">
        <picture>
          <source media="(prefers-color-scheme: dark)" srcset="https://wsrv.nl/?url=github.com%2Fillumiat.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=0d1117&maxage=7d" />
          <img src="https://wsrv.nl/?url=github.com%2Fillumiat.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=ffffff&maxage=7d" width="110" alt="illumiat" />
        </picture>
      </a>
      <br />
      <a href="https://github.com/illumiat"><b>illumiat</b></a>
      <br />
      <img src="https://img.shields.io/badge/Maintainer-3D4654?style=flat-square" alt="Maintainer" />
    </td>
    <td align="center">
      <a href="https://github.com/KelvinCrag">
        <picture>
          <source media="(prefers-color-scheme: dark)" srcset="https://wsrv.nl/?url=github.com%2FKelvinCrag.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=0d1117&maxage=7d" />
          <img src="https://wsrv.nl/?url=github.com%2FKelvinCrag.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=ffffff&maxage=7d" width="110" alt="KelvinCrag" />
        </picture>
      </a>
      <br />
      <a href="https://github.com/KelvinCrag"><b>KelvinCrag</b></a>
      <br />
      <img src="https://img.shields.io/badge/Maintainer-3D4654?style=flat-square" alt="Maintainer" />
    </td>
    <td align="center">
      <a href="https://github.com/YumeYuka">
        <picture>
          <source media="(prefers-color-scheme: dark)" srcset="https://wsrv.nl/?url=github.com%2FYumeYuka.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=0d1117&maxage=7d" />
          <img src="https://wsrv.nl/?url=github.com%2FYumeYuka.png%3Fsize%3D400&precrop=true&cx=32&cy=32&cw=336&ch=336&w=220&h=220&fit=cover&mask=circle&mbg=ffffff&maxage=7d" width="110" alt="YumeYuka" />
        </picture>
      </a>
      <br />
      <a href="https://github.com/YumeYuka"><b>YumeYuka</b></a>
      <br />
      <img src="https://img.shields.io/badge/Maintainer-3D4654?style=flat-square" alt="Maintainer" />
    </td>
  </tr>
</table>

<p align="center">
  <sub>Maintainers are listed in alphabetical order.</sub>
</p>

---

### Join Community

<p align="center">
  <a href="https://discord.komistore.app"><img src="https://img.shields.io/badge/Discord-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord" /></a>
  <a href="https://t.me/komistoreapp"><img src="https://img.shields.io/badge/Telegram%20Channel-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram Channel" /></a>
  <a href="https://t.me/komistore_discussion"><img src="https://img.shields.io/badge/Telegram%20Group-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram Group" /></a>
</p>

---


### APK Signing Certificate

SHA-256:
`B7:F2:8E:19:8E:48:C1:93:B0:38:C6:5D:92:DD:F7:BC:07:7B:0D:B5:9E:BC:9B:25:0A:6D:AC:48:C1:18:03:CA`

---

### Business Inquiries

Komi Store is open to partnerships, sponsorships, and integrations.

If you're interested in working together, reach out:

📧 **Email:** hello@komistore.app
💬 **Discord:** [Join our community](https://discord.komistore.app)

---

### Disclaimer

Komi Store only helps you discover and download release assets that are already published on
GitHub, Codeberg and other forges by third‑party developers.
The contents, safety, and behavior of those downloads are entirely the responsibility of their
respective authors and distributors, not this project.

By using Komi Store, you understand and agree that you install and run any downloaded software at
your own risk.
This project does not review, validate, or guarantee that any installer is safe, free of malware, or
fit for any particular purpose.

</details>
