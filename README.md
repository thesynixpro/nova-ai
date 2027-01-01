# NOVA AI — Advanced Mobile AI Coding Agent

NOVA AI is a professional Android AI coding agent: a private, OpenAI-compatible
client with a workspace file agent that can list, read, create, edit, rename,
search and delete files inside a user-selected project folder.

It is **not a UI mockup** — every feature is implemented against real
repositories, a Room database, the Storage Access Framework and live
OpenAI-compatible API calls (JSON + SSE streaming).

## Features

- **Custom providers** — unlimited OpenAI-compatible endpoints
  (base URL, API key, model, custom headers, temperature, max tokens,
  timeout, streaming toggle, enable/disable, test connection).
- **Agent engine** — multi-step tool loop with 9 file tools
  (`list_files`, `read_file`, `create_file`, `edit_file`, `delete_file`,
  `create_directory`, `rename_file`, `search_files`, `search_in_files`),
  native function-calling *and* a `{{nova_tool:{…}}}` fallback format,
  step limits, cancellation, and honest failure reporting.
- **Safe workspace** — SAF tree with persisted permissions, path-traversal
  blocking, confirmation before destructive operations, backup snapshots
  before edits/deletes.
- **Code editor** — Sora editor with a custom analyzer: syntax highlighting
  for 20+ languages, line numbers, bracket matching, undo/redo,
  find/replace, word wrap, font scaling, tabs.
- **Chat** — streaming markdown, syntax-highlighted copyable code blocks,
  conversation history in Room, regenerate/retry/stop, per-conversation
  workspace + provider.
- **Agent activity panel** — live timeline of what the agent is doing.
- **Security** — API keys encrypted with Android Keystore (AES-256-GCM),
  never logged, keys only sent in the Authorization header.
- **Premium dark UI** — glassmorphism panels, animated gradients,
  neon accents, reduced-animation mode for low-end devices.

## Architecture (Clean-ish, MVVM, Koin DI)

| Module | Responsibility |
|---|---|
| `:core` | errors, path safety, keystore crypto, models |
| `:network` | OkHttp OpenAI client, SSE parsing, typed errors |
| `:database` | Room: providers, conversations, messages |
| `:providers` | provider CRUD + test connection |
| `:settings` | DataStore-backed preferences |
| `:workspace` | SAF file operations, search, size limits |
| `:agenttools` | 9 tools, schemas, backups, safe execution |
| `:engine` | agent loop, activity events, cancellation |
| `:chat` | conversation persistence |
| `:editor` | Sora editor wrapper + NOVA languages |
| `:ui` | Compose screens, markdown renderer, highlighter |
| `:app` | Koin wiring, MainActivity, manifest |

## Building the APK

Requirements: JDK 17+, Android SDK (platform 36, build-tools 36.0.0).

```bash
# 1. point Gradle at your SDK
echo "sdk.dir=$ANDROID_HOME" > local.properties

# 2. build
./gradlew :app:assembleDebug          # or assembleRelease
```

The debug APK lands at `app/build/outputs/apk/debug/app-debug.apk`.

Install on a device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Min Android 8.0 (API 26). ARM64 + 32-bit compatible (pure JVM, no native code).

## Using it

1. **Settings → AI Providers → add a provider**
   - Base URL `https://your-api/v1`, API key, model name → *Test connection*.
2. **Chat tab** → tap the folder chip → pick your project folder (SAF).
3. Ask NOVA to build/edit/explain. In agent mode it will inspect the
   workspace, plan, apply tools and report what actually changed.
4. Delete/rename actions ask for confirmation in-app.

## Verifying the API layer (no device needed)

The network module has JVM tests against a mock OpenAI server:

```bash
./gradlew :network:test :core:test :agenttools:test :providers:test
```

They cover JSON + SSE streaming, tool-call deltas, error mapping (400/401/404/
429/5xx), timeouts and path-traversal rejection.

There is also a standalone mock server for trying the app end-to-end:
`tools/mock-openai-server.py` (run with Python 3, then point a provider at
`http://<phone-ip>:8787/v1`, any key, model `mock`).

## Security notes

- API keys never appear in logs; the OkHttp client has no logging interceptor.
- Keys are stored encrypted (Android Keystore AES-GCM); the plaintext exists
  only in memory at call time.
- Workspace access is confined to the SAF tree the user selected; every tool
  path is validated to block `..`/absolute escapes.
