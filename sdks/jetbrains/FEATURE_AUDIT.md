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

---

## UI Polish & Incomplete Implementations Audit

This section covers what is built but not finished, not polished, or silently broken.

---

### Critical: Message Part Types Not Rendered

`ChatComponentBuilder.createPartContent()` handles `"text"`, `"tool"`, and `"reasoning"` explicitly. Every other part type falls to an `else` branch that renders a grey `JBLabel("Unknown part data")`.

**Affected part types** — all confirmed in `Part.kt` with full data models and boolean helpers (`isAgentPart`, etc.):

| Part type | What it carries | What is shown |
|-----------|----------------|---------------|
| `agent` | agent name switch | `"Unknown part data"` |
| `subtask` | prompt, description, agent, model | `"Unknown part data"` |
| `snapshot` | `snapshot` string (commit hash) | `"Unknown part data"` |
| `patch` | hash, list of changed files | `"Unknown part data"` |
| `retry` | attempt number, error, timing | `"Unknown part data"` |
| `compaction` | `auto` boolean | `"Unknown part data"` |

The data models, boolean helpers, `SessionEntityType` subclasses, and mock renderers for all of these exist — the only thing missing is the `when` branches in `createPartContent()` and corresponding view components.

**`file` part type** is also unhandled (not in the `when` block), so file-attachment parts sent by the server fall to the same `"Unknown part data"` label.

---

### Critical: Per-Message Footer Disabled

`ChatComponentBuilder.buildFooterInfo()` correctly builds token counts (input, output, cache read/write) and copyable text for every assistant message. `ChatContentBlock` has a complete `createFooterPanel()` implementation with token labels and a "Copy" button.

However the footer is explicitly commented out (`ChatContentBlock.kt:300-308`):
```kotlin
// Footer block (disabled for now)
footerBlock = null
```

Result: token usage is never shown per message, and there is no "Copy" response button anywhere in the UI.

---

### High: Reasoning Part Truncated at 500 Characters

The `"reasoning"` part handler hard-truncates content:
```kotlin
// ChatComponentBuilder.kt:176
JBLabel("<html>${reasoningText.take(500)}${if (reasoningText.length > 500) "..." else ""}</html>")
```

Long reasoning chains (common with Claude's extended thinking) are silently cut. The text is also rendered as a plain `JBLabel` with no expand/collapse toggle, no copy button, and no monospace treatment.

---

### High: Provider API Key Auth — Explicitly TODO

`ProvidersAction.kt:222-229`:
```kotlin
// TODO: Add API endpoint to set API key
Messages.showInfoMessage(
    "API key auth is not yet implemented in the plugin.\n\nUse CLI: kilo auth login",
    "Not Yet Implemented"
)
```

Every non-OAuth provider (custom endpoints, self-hosted models, most API-key-only providers) is unreachable from the plugin UI.

---

### Medium: Session Search Not Implemented

The sessions list panel has no search field. The server's `GET /session?search=` parameter is unused. With a long session history, there is no way to find a specific session without scrolling.

---

### Medium: Session Diff Viewer Has Data but No UI

`ChatUiStateManager` tracks `SessionDiff` events, `KiloApiClient.getSessionDiff()` is implemented, and `StoreEvent.SessionDiffUpdated` is emitted — but no panel or component consumes it. The list of files changed by the AI in a session is invisble to the user.

---

### Medium: WSL Binary Discovery — `findViaWhich` Stubbed Out

`KiloCliDiscovery.kt:156-165`:
```kotlin
/* TODO: Not implemented due to complexity:
 - executeOnWsl doesn't load user's shell environment (fnm, nvm, etc.)
 - Interactive shell (-i) causes "screen size bogus" warnings
 - ...
 For now, rely on findInKnownPaths which covers common installation locations
 */
return null
```

On WSL, the plugin only checks a hardcoded list of known paths. Users who install the CLI via a version manager (nvm, fnm, volta) to a non-standard path will hit "binary not found" with no actionable error.

---

### Medium: File Open Fails Silently

`AttachedFilesPanel.kt:177-188` — clicking an attached file that has since been deleted or moved silently does nothing:
```kotlin
if (virtualFile == null || !virtualFile.isValid) {
    return  // Silent failure
}
```
No toast, no banner, no tooltip explaining why the click did nothing.

---

### Medium: File Autocomplete Swallows Errors Silently

`FileAutocomplete.kt:239-244`:
```kotlin
} catch (e: Exception) {
    // Ignore errors during search
}
```
If the server is unreachable or the search API returns an error, the autocomplete dropdown simply stays empty with no user feedback.

---

### Medium: Model/Agent Selectors Have No Loading State

The model and agent selector popups (`ModelAgentSelector.kt`) populate asynchronously but show no loading indicator. During slow API calls the list appears frozen or empty until data arrives, with no spinner or "Loading…" placeholder.

---

### Low: Reasoning Parts Rendered as Plain Label, Not Collapsible

Beyond truncation, reasoning content uses a `JBLabel` with HTML — meaning it does not wrap properly for long lines, cannot be copied, and lacks the collapsible treatment that tool panels get. A `CollapsibleToolPanel`-style component would be more appropriate.

---

### Low: `fnm` Binary Discovery Leaks into Production

`KiloCliDiscovery.kt:134`:
```kotlin
// TODO: Remove fnm support once proper binary distribution is available
private fun findInFnmPaths(binaryName: String): String?
```
This is a temporary shim that was supposed to be removed once proper binary packaging exists. It adds maintenance surface and runs `find` commands in the user's home directory on startup.

---

### Low: Hardcoded Collapsed / Expanded Heights

`PromptInputPanel.kt:45-46`:
```kotlin
private val collapsedHeight = 120
private val expandedHeight = 300
```
Pixel heights are not scaled for HiDPI/4K displays or for users with enlarged IDE fonts. On HiDPI, the input area appears proportionally smaller than intended.

---

### Low: Custom LayoutManager in Input Panel

`PromptInputPanel.kt:119-132` uses a hand-rolled anonymous `LayoutManager` to position the placeholder label, and `doLayout()` override (lines 240-252) with a hardcoded 14 px offset to position the expand button. This is fragile across look-and-feels and IDE scaling.

---

### Low: No Session Unrevert in UI

`KiloApiClient.unrevertSession()` is implemented server-side and in the API client, but no button or menu item exposes it. Once a user reverts to a past message, they cannot undo the revert from the plugin.

---

### Low: No Manual Compact Action

Auto-compaction is displayed as a `compaction` message part (once the rendering gap above is fixed). But there is no "Compact now" toolbar action for users who want to manually reclaim context before the auto-threshold is hit (`POST /session/{id}/summarize`).

---

### Low: Session Share — Display Only, No Actions

When a session already has a share URL, the `ChatHeaderPanel` displays it read-only. There is no button to create a share link for unshared sessions, and no revoke button for shared ones.

---

## UI Polish Summary

| Issue | Severity | File |
|-------|----------|------|
| `agent`/`subtask`/`snapshot`/`patch`/`retry`/`compaction`/`file` parts show "Unknown part data" | **Critical** | `ChatComponentBuilder.kt:181-186` |
| Per-message footer (token counts + Copy button) disabled | **Critical** | `ChatContentBlock.kt:300-308` |
| Reasoning content truncated at 500 chars, no expand | **High** | `ChatComponentBuilder.kt:176` |
| Provider API key auth shows "not implemented" dialog | **High** | `ProvidersAction.kt:222` |
| Session search not implemented | **Medium** | `SessionListPanel.kt` |
| Session diff data tracked but never displayed | **Medium** | `ChatUiStateManager.kt` |
| WSL `findViaWhich` stubbed — version-manager installs not found | **Medium** | `KiloCliDiscovery.kt:157` |
| Clicking invalid attached file does nothing silently | **Medium** | `AttachedFilesPanel.kt:181` |
| File autocomplete swallows search errors silently | **Medium** | `FileAutocomplete.kt:241` |
| Model/agent selector has no loading state | **Medium** | `ModelAgentSelector.kt` |
| Reasoning rendered as plain JBLabel, not collapsible | **Low** | `ChatComponentBuilder.kt:174-179` |
| `fnm` temp shim runs `find` on startup | **Low** | `KiloCliDiscovery.kt:134` |
| Input area heights are hardcoded pixels (not HiDPI-aware) | **Low** | `PromptInputPanel.kt:45-46` |
| Hand-rolled LayoutManager with magic pixel offsets | **Low** | `PromptInputPanel.kt:119-252` |
| No session unrevert UI (API method exists) | **Low** | `KiloApiClient.kt` |
| No manual compact action | **Low** | — |
| Session share is display-only (no create/revoke actions) | **Low** | `ChatHeaderPanel.kt` |
