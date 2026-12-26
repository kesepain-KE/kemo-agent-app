# kemo-agent-app

<p align="center">
  <img src="kemo-agent-app.png" alt="kemo-agent-app logo" width="200">
</p>

<p align="center">
  <a href="readme.md">简体中文</a> · <strong>English</strong>
</p>

<p align="center">
  <strong>An Android companion that puts kemo-agent in your pocket.</strong>
</p>

<p align="center">
  Built for deployed kemo-agent instances and the Kemo gateway, kemo-agent-app brings connection, chat, tasks, files,<br>
  extensions, perception, and agent configuration to your phone, so your agent is no longer confined to the computer.
</p>

<p align="center">
<a href="https://github.com/kesepain-KE/kemo-agent-app"><img src="https://img.shields.io/badge/version-2.2.1-blue" alt="version"></a>
  <a href="https://github.com/kesepain-KE/kemo-agent-app/actions/workflows/android-ci.yml"><img src="https://github.com/kesepain-KE/kemo-agent-app/actions/workflows/android-ci.yml/badge.svg" alt="Android CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-green.svg" alt="license"></a>
</p>

---

## When the agent leaves the computer

kemo-agent can already keep working on the server: remembering what matters to you, moving complex plans forward, and waking at an agreed time to finish what was entrusted to it.

But it has always lived inside the computer.

Once you step out the door, only a small screen stands between you and it. Checking how a task is progressing, continuing a conversation, or confirming that the service is healthy all require finding a device with a browser.

kemo-agent-app is an attempt to make this relationship portable.

It is the Android companion of the kemo ecosystem. After connecting to your deployed kemo-agent and Kemo gateway, conversations, tasks, files, extensions, perception, runtime status, and agent configuration can all continue on your phone.

---

## One entry point, one Kemo ecosystem

| Scenario | What kemo-agent-app provides |
|---|---|
| On the go | Keep streaming conversations with your agent and inspect its reasoning and tool results without returning to the computer |
| Task progress | Review plan progress and scheduled tasks; pause running plans for the current app conversation on tablets |
| Quick checks | See whether the Kemo service is online, along with metrics such as sessions, queue, cache, and context |
| File exchange | Browse the workspace, upload files, download agent-generated results, and preview common formats |
| Capability management | Inspect registered extensions, perception sources, and injected data |
| Configuration | Edit agent configuration on the phone, consistent with the web interface: models, provider, whitelists, and injection policies |
| Account switching | Save multiple connection accounts and switch between different agents or gateways at any time |
| Security | Unlock with biometrics or device credentials; an App password and automatic background lock protect your sessions |

These capabilities are not scattered features. They are different sides of the same goal: no matter where you are, your agent remains within reach.

---

## Connection: a reliable bridge

kemo-agent-app uses the Kemo Bridge 2.1.0 mobile binding protocol. Each account uses a bridge URL, phone binding UUID, and connection key. The bridge assigns the bound user. Legacy logins and older exported account files are no longer supported.

- Android Keystore protects the saved connection key. The app revalidates it at launch and after switching accounts. If you rotate the key for a binding, edit the saved account and reconnect.
- Accounts without a new binding stay in the list. Edit the original account with a phone binding for the same bridge and user to keep its chats. A different address or UUID is saved as a separate account.
- The local unlock password under Security is separate from bridge authentication. Encrypted exports contain the binding key, not chats or the unlock password. Issue separate bindings for different phones.

---

## Assistant: keep the conversation going

The chat screen is organized around real conversations rather than a single input box:

- Streaming output that reveals the agent's reply word by word;
- An active reply uses a visible background-running notification while the process remains online. If Android later reclaims the process or the App is swiped from Recents, the bridge continues owning the framework run; reopening the App restores the account-scoped snapshot without submitting the request twice;
- Markdown rendering with clear code blocks, lists, and quotes;
- Reasoning and tool calls (arguments, results, success or failure) are shown so the agent's actions stay understandable;
- Token usage, cache hits, and response time are displayed;
- Search, paginate, rename, and delete app conversations with confirmation. Pins and favorites are stored per account on this device only, not synced to the web or another device;
- Attachments can be added and handed to the agent;
- On phones, type `/` in the message field to show the command picker above it. Choose `/new`, `/save`, `/clear`, `/compress`, or `/retry`. Clearing requires confirmation; recognized commands are not sent to the model.
- On phones and tablets, the composer shows the current conversation’s cumulative cache hit rate and context usage, including updates during generation. Tap for the token breakdown, dynamic context, effective input limit, auto-compaction threshold, and card history stats.
- Reasoning, tools, and interim replies follow the framework’s web ordering. After successful completion, tap the assistant avatar to expand the process; the final reply stays separate.

---

## Tablet workspace

The same APK adapts to the available window. In landscape, tablets show a narrow rail, a centered chat column, and a workbench on the right. In portrait or a narrow window, the workbench opens as a side panel. The rail opens plans, usage, files and artifacts, read-only references, and settings.

Hiding the workbench raises the chat column’s width limit from 640 dp to 752 dp. Account settings, task and module details, and file previews open in the right pane without losing the chat draft.

- Use `Ctrl+K` / `⌘K` to search conversations and knowledge. Citing a document adds its framework-relative path to the current draft without sending it.
- On a physical keyboard, Enter sends and Shift+Enter inserts a line break. Enter does not send while the input method is composing text.
- Type `/` or `\` in the composer to show commands above it. Use `/compress` to compact context, `/undo` to withdraw the last round, or `/workbench` to toggle the workbench.
- The model and reasoning controls sit below the message field, to the left of the cache hit rate.
- The tablet follows the bridge’s write boundaries. Change protected knowledge, skill, expansion, perception, and plugin settings in the framework’s web interface.

## Tasks: every step stays visible

The tasks screen covers both task plans and scheduled tasks:

- Review plan status and step progress. On tablets, pause approved or running plans in the current app conversation;
- Scheduled tasks are read-only on the mobile workbench. Open a user task to read its instructions; system maintenance tasks show only a summary;
- A home-screen widget shows pending approvals and the latest task, tapping through to the tasks screen;
- The `kemo://task` deep link opens the task screen from any entry point.

---

## Files: the workspace in your pocket

The files screen separates uploaded files from agent-generated files:

- Browse server workspace directories at any depth;
- Upload to the server's upload root. The file menu copies workspace-relative paths and downloads original files. Personal knowledge, uploaded files, and device-authorized artifacts can be copied, renamed, or moved to trash;
- Common formats are previewed inside the app; files that cannot be parsed are downloaded and opened by compatible system apps;
- The download location can be customized or reset to the system default.

---

## Extensions and perception: inspect sources and injection

The extensions screen lists the currently available extension and perception modules:

- Registered modules stay visible even when their data is not injected;
- Open a card to see available health, collection interval, and injected content. The app does not change module configuration here.

---

## Status and configuration: everything under control

- The status screen shows the Kemo service online state and the latest runtime snapshot, including version, upstream connection, health, sessions, message queue, cache, context, congestion, and model service metrics;
- The configuration screen stays consistent with the current user configuration on the web: model and provider (base URL, API key, reasoning effort, streaming, multimodal inputs), subagent models, multimodal models, knowledge scope, shared skill/extension/perception/plugin whitelists, extension and perception injection policies, and automatic task-plan acceptance;
- The model list is fetched securely by the bridge service using saved Kemo credentials; provider keys are not stored on the phone.

---

## Security and privacy

- Connection credentials are encrypted with the Android Keystore;
- Unlock with biometrics or device credentials, or set an App password;
- The app locks automatically after 5 minutes in the background, and security settings require identity verification before changes;
- Sensitive operations such as model lists and configuration changes are authorized server-side; the app acts only as a trusted entry point.

---

## Getting started

### Requirements

- Android Studio (latest stable)
- JDK 17
- Android SDK 36 (compileSdk / targetSdk)

### Clone and build

```bash
git clone https://github.com/kesepain-KE/kemo-agent-app.git
cd kemo-agent-app
```

Open the project in Android Studio and run it on a device, or build from the command line:

```bash
./gradlew assembleDebug
```

The APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

CI verifies that Gradle, the localized version resources, both READMEs, the GitHub Release tag, and the APK
manifest all report the same version. See [`docs/RELEASING.md`](docs/RELEASING.md) for the complete
release contract.

### Phone workbench

Under Settings & status, open Manage accounts to check the connection or to switch, add, edit, delete, import, or export an account. Theme, notifications, security, app configuration, and version information open directly from the tab.

Once the framework confirms a final reply, the app folds the turn's reasoning, interim text, and tool calls. Tap the Kemo avatar at the left of the reply to expand the process, or tap the up chevron to fold it again. The final reply stays visible.

Use the chat drawer to open scheduled tasks, runtime status, extensions and perception, or knowledge. Registered extensions and perception sources stay visible whether or not they have injected content.

Browse personal, shared, and global knowledge roots. Shared and global knowledge are read-only. Knowledge and file screens share in-app previews for paged PDFs, Markdown, text, images, audio, and video. Word, PowerPoint, and Excel require LibreOffice on the framework host to produce PDF previews. Download still saves the original file.

Framework version details, scheduled task instructions, perception, history renaming, and file operations require Kemo Bridge to expose the corresponding routes. The account form and current instance card can verify bridge binding and upstream reachability separately. The phone channel does not read memory.

### Connect your agent

1. Install and open the app;
2. In the Kemo Bridge console, open Local bindings → Mobile channel → Bind phone and issue a phone binding UUID and connection key for the target user;
3. Enter the bridge URL and matching credentials in the app, then tap Connect and save. Use HTTPS for connections over the public internet.

> Deploy and start [kemo-agent](https://github.com/kesepain-KE/kemo-agent) and the Kemo Bridge extension first. Do not use the instance UUID from Overview or credentials for external agents.

---

## What we want it to become

kemo-agent-app is not trying to replace the web interface or the command line.

It aims to be a natural extension of the Kemo ecosystem:

- when you need a full workspace, return to the web;
- when you need quick operations, open the command line;
- when you need something portable, reach for your phone.

No matter which entry point you use, it connects to the same agent, the same history, and the same trust. The goal is to let your agent become a companion you can talk to at any time, rather than a program living inside one computer.

---

## Current status

Current version: `2.2.1` (versionCode 14)

`2.2.1` fixes an issue that left the Send button disabled in older conversations. When you tap Send in an archived conversation, the app asks the Bridge to reopen the original conversation and waits for confirmation before sending your message. This requires the Bridge to support the `reopen` route. If an older Bridge lacks this route, the app tells you it could not reopen the conversation and keeps your draft. This update also improves app startup and loading for new conversations, and refines chat animations.

`2.2.0` reorganizes the phone interface into My workspace, with grouped activity, resources, capabilities, and preferences. It adds account usage, read-only memory with source lookup, pending decision cards, and turn checklists. Chat history can be filtered by date and tag, loaded by earlier turn, and restored with the full process. Scheduled tasks show recent attempts, and a failed withdrawal keeps the original draft and attachments for review instead of overwriting them. The interface also adopts themed neutral cards and refines context snapshots and history-card statistics.

`2.1.0` makes About a dedicated phone and tablet workbench section, bringing project information, maintainer details, and framework/App version links together. It adds project-license and Android third-party notice pages with readable and exportable license texts, alongside refinements to icons, status presentation, and date selection.

`2.0.0` redesigns the phone workbench and uses the phone binding UUID and connection key issued by Kemo Bridge 2.1.0. Legacy sign-in and account export files are no longer supported. Tap the assistant avatar to expand a completed reply’s folded process, or type `/` to open chat commands. Conversation history gains renaming and deletion, with favorites and pins stored on the device. Knowledge is browsed by folder and shares document and media previews with Files. Scheduled tasks show their instructions, and extensions and perception sources show whether they injected content.

`1.1.8` focuses on offline multi-account switching and run isolation. When a LAN account still owns a remote run but the phone has left that network, the App now explains the state and lets the user force-switch to another account; confirmation detaches only the local viewer and never cancels the bridge-owned run. Chat history, session IDs, active run IDs, streaming requests, run snapshots, WebSockets, and media caches are account-scoped, so late callbacks from the old account cannot contaminate the new one; returning to the old account can resume the run from the bridge snapshot. This release also scopes queued guidance per account, protects rapid consecutive switches, and adds offline-switch contract coverage.

`1.1.7` focuses on Android permissions, device actions, and foreground rendering stability. A new Permissions & background operation center under Profile → App configuration consolidates notification access, battery-optimization exemption, ColorOS autostart guidance, update installation, and system-handler capability checks. Android 11+ package-visibility declarations now cover alarm, timer, calendar-event, and to-do Intents, fixing `timer.start` being misreported as `system_handler_unavailable` on ColorOS. The release also fixes a streaming Markdown crash caused by repeated blank lines and removes real-time blur composition from custom image and video backgrounds.

`1.1.6` introduces managed run recovery: chat runs are now owned by the bridge independently, so a reply survives Android reclaiming the App process or the App being swiped away from Recents. Reopening the App restores the account-scoped run snapshot, replays any missed events, and resumes the streaming reply without submitting the request twice. The background keep-alive foreground service is now scoped to guarding the local subscription only, instead of pinning the process in memory until the reply finishes.

`1.1.5` strengthens account recovery and chat input behavior after long idle periods. When the App starts or returns to the foreground, it validates the selected account; if the session was invalidated, encrypted saved credentials are used to reconnect automatically and resynchronize that account's chat history, context window, and runtime status. WebSocket authentication failures use the same recovery path. Sending a message now dismisses the IME, tapping empty chat space hides it, and the running-task hint above the composer has been removed.

`1.1.4` strengthens multi-account and device collaboration. Switching accounts now restores the target account's own App conversation and chat progress, while WebSockets, background notifications, and pending result reports remain account-scoped. The global `kemo_app` extension gains a single targetable device-action protocol, and the App initially supports system alarms, timers, calendar events, and to-dos through a strict action allowlist, TTLs, an idempotent state machine, and explicit user confirmation instead of arbitrary Intents or silent system writes. This release also adds OnePlus/ColorOS calendar compatibility, offline result recovery, and per-device capability reporting.

`1.1.3` focuses on the in-App update pipeline: it fixes `kemo-v` Release tags being mistaken for the installed version, adds a five-minute check cache with an official GitHub Release-page fallback when the API is rate-limited, and provides GitHub-first downloads with four built-in mirrors for manual selection and automatic failover. Before installation, every APK must pass the official GitHub SHA-256, package-name, version, and app-signature checks, while the UI reports the active source, progress, and verification result.

`1.1.2` adds password-encrypted `.kemoaccount` file import and export to account management. Exported files use PBKDF2-HMAC-SHA256 key derivation and AES-256-GCM authenticated encryption and are read or written only through Android's system file picker. The account action dialog gains an export entry, an import entry appears below Add account, imported credentials are re-encrypted through Android Keystore, and regression tests cover incorrect passwords, file tampering, and plaintext leakage.

`1.1.1` is a small stability update: once an account has been saved, the local App UI remains accessible even if the remote session has expired, with an additional direct-entry action on the connection screen; a successful connect-and-save operation now returns to the main screen automatically; accounts support independent display names and local renaming; replacing a custom image or video background takes effect immediately; and empty file or perception collections from a clean framework no longer turn response-envelope metadata into phantom blank cards. This release also adds parser regression tests and keeps release-version consistency checks aligned.

`1.1.0` brings a round of experience upgrades on top of 1.0: the chat screen now renders math formulas and media cards, lets you stop generation, regenerate the previous reply, and send guidance while the agent is responding; a background poller pushes a notification when the reply completes; the settings screen lets you pick an image or video as the global background; task and module cards open a full detail sheet on tap; file previews extend to audio, video, and PDF; the model picker in the configuration screen becomes searchable; and a new About page checks GitHub Releases and installs new versions right inside the app.

`1.0` is the first official release of kemo-agent-app, covering the mobile foundation of the Kemo ecosystem: connection with two-level authentication, streaming chat, task plans and scheduled tasks, file management, extension and perception toggles, runtime status, agent configuration, secure unlock, and a home-screen widget.

Available today:

- five main tabs: Assistant, Tasks, Files, Extensions, Profile;
- streaming chat with Markdown rendering, showing reasoning and tool-call details;
- conversation history with save, switch, delete, and context compression;
- task plans with status filters and approve/pause/resume/abort, plus scheduled task review and editing;
- a home-screen task widget and `kemo://task` deep links;
- separated management of uploaded and generated files, previews, and a customizable download directory;
- extension and perception module toggles (whitelists) with injected-data inspection;
- service health and runtime metric snapshots;
- agent configuration editing consistent with the web interface (provider, subagent models, multimodal models, whitelists, injection policies);
- secure model-list fetching and selection through the Kemo protocol;
- Chinese and English UI, light/dark/system themes, accent colors, and dynamic color;
- biometric unlock, App password, and automatic background lock;
- multiple saved accounts with quick switching.

Areas still being refined:

- adaptation for more device form factors and foldables;
- push notification completeness and reliability;
- preview support for more file types;
- ongoing performance and battery optimization.

If you are trying an early release, reports about problems and usability feedback are all welcome.

---

## The Kemo ecosystem

kemo-agent-app is not an island. It is the mobile entrance to the Kemo ecosystem, connecting several independently maintained projects that cooperate through stable protocols:

- [kemo-agent](https://github.com/kesepain-KE/kemo-agent)
  The core agent framework this app connects to: a local multi-user Agent Runtime with conversation, memory, tasks, knowledge, extensions, and perception.

- [kemo-adapter-api](https://github.com/kesepain-KE/kemo-adapter-api)
  Kemo Provider Gateway: unified multi-provider model discovery, streaming responses, tool calls, capability declarations, multimodal assets, and token metering; Mobile clients connect through the Kemo Bridge extension in the framework.

- [kemo-graph](https://github.com/kesepain-KE/kemo-graph)
  A knowledge-graph and RAG retrieval project that can be attached to kemo-agent as an external document station: after registering a document library, you query, sync, and maintain it on demand through `expand_call`, without replacing the framework's built-in knowledge base or memory.

- [kemo-agent-doc](https://github.com/kesepain-KE/kemo-agent-doc)
  The VitePress documentation site for kemo-agent: installation, configuration, usage, and extension development guides, deployed as [online documentation](https://kesepain-ke.github.io/kemo-agent-doc/).

---

## Maintainer

[@kesepain](https://github.com/kesepain-KE)

---

## Contributing

kemo-agent-app is still at a very early stage. Bug reports, usability feedback, documentation improvements, and code contributions are all welcome.

Recommended workflow:

1. Fork this repository.
2. Create a feature branch.
3. Make the change and perform the necessary verification.
4. Open a Pull Request explaining what changed and why.

---

## License

This project is licensed under the [Apache License 2.0](LICENSE).
