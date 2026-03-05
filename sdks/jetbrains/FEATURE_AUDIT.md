# JetBrains Plugin Feature Audit

Comparison of the JetBrains plugin against the VS Code extension and the CLI server (opencode) API surface.

---

## Platform Overview

| Platform | Architecture | UI Approach |
|----------|-------------|-------------|
| **CLI server** | Node.js HTTP server (`packages/opencode`) | Exposes full REST + SSE API |
| **VS Code extension** | TypeScript extension (`sdks/vscode`) | Thin wrapper — launches CLI in a terminal, bridges file context via HTTP |
| **JetBrains plugin** | Kotlin/Swing plugin (`sdks/jetbrains`) | Native panel with full chat UI, calls CLI server over HTTP |

### VS Code vs JetBrains — Architecture gap

The VS Code extension is intentionally minimal: it opens a terminal running the TUI and sends file-path context via HTTP. All chat rendering, session management, and tool interaction happens inside the CLI's built-in TUI. The JetBrains plugin takes the opposite approach — it builds a complete native Swing UI that drives the server API directly.

This means the "VS Code feature set" is essentially the full TUI feature set (which in turn mirrors the CLI server), whereas the JetBrains feature set is whatever the plugin has explicitly implemented.

---

## What the JetBrains Plugin Currently Has

### Core Chat
- [x] Multi-line prompt input with send / abort
- [x] Streaming text rendering (delta append, markdown + syntax highlighting)
- [x] Message history per session (load on select)
- [x] All message part types rendered: `text`, `reasoning`, `tool`, `file`, `agent`, `subtask`, `snapshot`, `patch`, `retry`, `compaction`
- [x] Collapsible tool-call panels with status (pending / running / complete / error), auto-expand on error
- [x] Inline permission prompts (once / always / reject)
- [x] Inline question prompts (multiple choice)
- [x] Token-usage display on last assistant message (input, output, reasoning, cache)
- [x] Typing indicator while streaming
- [x] Empty-state label
- [x] Drag-and-drop files into chat window

### Session Management
- [x] Session list panel (toggle via toolbar)
- [x] Create new session
- [x] Select / switch sessions
- [x] Archive / unarchive session (context menu)
- [x] Fork session at a specific message
- [x] Revert session to a specific message
- [x] Delete session
- [x] Clear all sessions (with confirmation)
- [x] Session status badges (idle / busy / retry with attempt count)
- [x] Todo panel (checklist with priority colors, delete per item)

### Context & File Attachment
- [x] Add current file to context (action + keyboard shortcut `Ctrl/Cmd+Alt+K`)
- [x] Add editor selection to context (with line range)
- [x] Attached-files badge panel (remove per file, click to open)
- [x] File autocomplete in prompt (`@filename` with frecency scoring)
- [x] VCS branch indicator

### Model & Agent
- [x] Model selector (grouped by provider, searchable)
- [x] Agent / mode selector (searchable)

### Providers & Auth
- [x] Provider list with connection status
- [x] OAuth device-authorization flow (browser + polling)
- [x] Partial: share URL read-only display in session header

### Settings
- [x] CLI binary path (auto-detect or manual)
- [x] Auto-start server toggle
- [x] Server port override
- [x] Default agent setting
- [x] Mock / debug mode toggles

### Server Management
- [x] Auto-spawn CLI server on project open
- [x] Cross-platform binary discovery (Windows, macOS, Linux, WSL)
- [x] Health-check polling with retry
- [x] SSE event stream (auto-reconnect with backoff)
- [x] Server info dialog (version, health, paths)
- [x] Keyboard shortcuts: `Ctrl/Cmd+Escape` (open), `Ctrl/Cmd+Shift+K` (new session), `Ctrl/Cmd+L` (focus input)

---

## Missing Features — Compared to CLI Server API

These are capabilities the CLI server exposes that the JetBrains plugin does not yet surface.

### 1. Provider API Key Authentication
**Severity: High**

OAuth flow is implemented, but API key authentication is explicitly `TODO` in `ProvidersAction.kt:222-230` with a comment directing users to use the CLI command `kilo auth login`. Every provider that doesn't support OAuth (e.g. custom/self-hosted models) is blocked from being configured inside the plugin.

**Server API:** `POST /auth` with `type: "api_key"`

---

### 2. Session Sharing (create / revoke)
**Severity: Medium**

The `Session.share` data model exists and the shared URL is displayed read-only in the session header when a session is already shared. However there is no button or action to:
- Create a share link
- Revoke an existing share

**Server API:** `POST /session/{id}/share`, `DELETE /session/{id}/share`

---

### 3. Session File Diff Viewer
**Severity: Medium**

The plugin already receives `session.diff` SSE events, stores them in `ChatUiStateManager`, and the `getSessionDiff` API call exists in `KiloApiClient`. However, no UI component renders the diff. The `SessionDiffUpdated` store event is emitted but never consumed by any panel.

A natural integration point would be a collapsible "Changed Files" section at the bottom of the chat, or IntelliJ's native diff viewer triggered from a link in the chat header.

**Server API:** `GET /session/{id}/diff`
**Existing infra:** `ServerEvent.SessionDiff`, `StoreEvent.SessionDiffUpdated`, `KiloApiClient.getSessionDiff`

---

### 4. Manual Session Compaction
**Severity: Low–Medium**

Auto-compaction events are displayed as a `compaction` message part. There is no button to manually trigger compaction, which is useful when approaching context limits before the server auto-compacts.

**Server API:** `POST /session/{id}/summarize`

---

### 5. Session Unrevert
**Severity: Low**

`KiloApiClient.unrevertSession()` exists but is not exposed anywhere in the UI. After reverting to a message, the user has no way to undo the revert from inside the plugin.

**Server API:** `DELETE /session/{id}/revert`
**Existing infra:** `KiloApiClient.unrevertSession()`

---

### 6. Session Search / Filter
**Severity: Medium**

The session list has no search box or filter controls. The server's `listSessions` endpoint accepts `search`, `limit`, and timestamp-range parameters — none of which are used. For users with many sessions this makes navigation difficult.

**Server API:** `GET /session?search=...`

---

### 7. MCP Server Management
**Severity: Medium**

There is no UI to view, add, connect, disconnect, or authenticate MCP (Model Context Protocol) servers. The CLI and TUI expose full MCP lifecycle management. Plugin users must fall back to editing config files manually.

**Server API:** `GET/POST/DELETE /mcp/*`

---

### 8. Worktrees / Sandboxes
**Severity: Low–Medium**

Git worktrees (isolated sandboxes for AI work) are not surfaced at all. No create/list/reset/remove UI exists.

**Server API:** `GET/POST/DELETE /experimental/worktree/*`

---

### 9. Plan Mode Toggle
**Severity: Low–Medium**

The CLI server supports an experimental plan mode (`plan_enter` / `plan_exit` tools, `OPENCODE_EXPERIMENTAL_PLAN_MODE` flag). The JetBrains plugin's `ModeSelector` could expose this, but currently the mode list comes from the server's agent list rather than offering a dedicated plan-mode toggle. Users cannot enter plan mode from the plugin UI.

---

### 10. Configuration Viewer / Editor
**Severity: Medium**

There is no way to view or edit the opencode `config.json` from inside the plugin. This covers:
- Global and project-level instructions (system prompts)
- Custom commands
- Model defaults per provider
- Permission rules
- Disabled providers list

Power users must edit these files manually outside the IDE.

**Server API:** `GET/PUT /config`

---

### 11. Skills Browser
**Severity: Low**

The server discovers and serves available skills (markdown-based tool definitions from `.opencode/`, `.claude/`, `.kilocode/`). There is no panel in the plugin that lists available skills or lets users invoke them directly.

**Server API:** `GET /skill`

---

### 12. Custom Commands Panel
**Severity: Low**

The server exposes project-level custom commands (`GET /app/command`). These cannot be viewed or triggered from the plugin.

---

### 13. Project Settings
**Severity: Low**

No UI to update project name, icon, or commands via `PUT /project/{id}`.

---

### 14. LSP / Formatter Status
**Severity: Low**

The server tracks LSP server status and active formatters. The plugin has no status indicators for these, which can make it hard to diagnose why certain tools (symbol search, auto-format) are not working.

**Server API:** `GET /lsp`, `GET /formatter`

---

### 15. Aggregate Session Stats
**Severity: Low**

Individual message token counts are displayed (input / output / reasoning / cache). However, there is no session-level rollup of total tokens or estimated cost. The server returns `Session.summaryStats` which includes this data.

---

### 16. Well-Known / Organizational Provider Endpoints
**Severity: Low**

The server supports fetching provider configuration from well-known URLs (for enterprise deployments). There is no UI to configure these endpoints in the plugin.

---

## Summary Table

| Feature | CLI Server | VS Code | JetBrains |
|---------|-----------|---------|-----------|
| Chat UI (streaming, markdown, tools) | TUI | TUI (terminal) | ✅ Native |
| Session list / switch | TUI | TUI | ✅ |
| Fork / revert session | TUI | TUI | ✅ |
| Archive / delete session | TUI | TUI | ✅ |
| **Session unrevert** | ✅ | TUI | ⚠️ API exists, no UI |
| **Session search / filter** | ✅ | TUI | ❌ |
| **Session share (create/revoke)** | ✅ | TUI | ⚠️ Display only |
| **Session diff viewer** | ✅ | TUI | ⚠️ Data tracked, no UI |
| **Manual session compact** | ✅ | TUI | ❌ |
| **Aggregate session stats** | ✅ | TUI | ❌ |
| Inline permission prompts | ✅ | TUI | ✅ |
| Inline question prompts | ✅ | TUI | ✅ |
| Todo panel | ✅ | TUI | ✅ |
| Model / agent selector | ✅ | TUI | ✅ |
| File attachment + context | ✅ | ⚠️ At-mention only | ✅ |
| File autocomplete | ✅ | ❌ | ✅ |
| Provider OAuth login | ✅ | TUI | ✅ |
| **Provider API key login** | ✅ | TUI | ❌ (TODO) |
| **MCP server management** | ✅ | TUI | ❌ |
| **Worktrees / sandboxes** | ✅ (exp) | TUI | ❌ |
| **Plan mode toggle** | ✅ (exp) | TUI | ❌ |
| **Config viewer / editor** | ✅ | TUI | ❌ |
| **Skills browser** | ✅ | TUI | ❌ |
| **Custom commands panel** | ✅ | TUI | ❌ |
| **Project settings** | ✅ | TUI | ❌ |
| **LSP / formatter status** | ✅ | TUI | ❌ |
| **Well-known provider endpoints** | ✅ | TUI | ❌ |
| VCS branch indicator | ✅ | ❌ | ✅ |
| Server auto-start & discovery | N/A | ✅ | ✅ |
| Native keyboard shortcuts | N/A | ✅ | ✅ |
| Editor context menu integration | N/A | ✅ | ✅ |

> **TUI** = feature exists inside the CLI's terminal UI (so VS Code users get it indirectly via the terminal).
> **⚠️** = partial implementation.
> **❌** = not implemented.

---

## Prioritized Recommendations

### High Priority (blocks common workflows)
1. **Provider API key authentication** — Large set of providers (non-OAuth) are unusable without CLI fallback.
2. **Session search / filter** — Essential UX for users with many sessions.
3. **Session file diff viewer** — Infrastructure already in place; just needs a UI component. A collapsible "Changed Files" list in the chat header would be a quick win.

### Medium Priority (important but has workarounds)
4. **Session share (create/revoke)** — Small addition; data model already exists.
5. **Session unrevert** — API and client method already exist; just needs a toolbar button.
6. **Manual session compaction** — Single API call; could be a toolbar action.
7. **MCP server management** — Increasingly important as MCP adoption grows.
8. **Configuration viewer** — Read-only view first, editable later.

### Low Priority (power-user / experimental)
9. **Aggregate session stats** — Data available in `Session.summaryStats`.
10. **Worktrees / sandboxes** — Experimental; wait for API stability.
11. **Plan mode toggle** — Experimental flag; simple UI addition once stabilized.
12. **Skills / commands browser** — Quality-of-life improvement.
13. **LSP / formatter status indicators** — Diagnostic aids.
14. **Project settings** — Rarely changed; config file editing is acceptable.
