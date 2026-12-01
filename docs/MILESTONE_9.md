# PocketDev — Milestone 9: Preview and development servers

**Base:** Milestones 8 and 8.5 merged (`5f8196c`, `1bfac19`), post-merge test-race fix `93b02ab`, final verified `main` at `561a1ca`.
**Branch:** planned in docs; implementation is delivered on `main` as small commits after approval gates were resolved.
**Status:** merged to `main` via PR #44 (`08ad231`). CI evidence recorded below; claims remain limited to CI-evidenced loopback/fixture behavior.

## Goal

Let the user start, inspect, preview, and stop compatible local development servers inside PocketDev, with every session bound to the selected project identity and on-disk root.

## Approved decisions

- Preview surface: in-app Android WebView restricted to validated loopback URLs.
- Initial compatibility target: Vite first, with deterministic CI loopback coverage; no unsupported framework claims.
- Package installation/framework dependency setup: out of scope for M9.
- Agent-initiated server start/stop: deferred to later milestone.
- Session lifecycle: keep sessions until explicit stop or process death; document Android background-process limits.

## Requirements trace

| Requirement | Source | Treatment |
| --- | --- | --- |
| Start a compatible development server | `docs/AGENT.md` | Explicit start with validated argv command spec; no shell interpolation. |
| See output and state | `docs/AGENT.md`, `docs/TESTING_POLICY.md` | Supervised session state and bounded redacted output tail. |
| Detect listening port | `docs/AGENT.md`, `docs/TESTING_POLICY.md` | Pure parser for loopback readiness lines; fail closed on ambiguity/non-loopback. |
| Open preview inside PocketDev | `docs/AGENT.md` | WebView preview only for validated `http://127.0.0.1|localhost|::1:<port>` URLs. |
| Stop server | `docs/AGENT.md`, `docs/TESTING_POLICY.md` | Explicit stop, graceful terminate, forced fallback, thread join. |
| Multiple sessions | `docs/TESTING_POLICY.md` | Controller keeps independent session snapshots and logs. |
| Preview availability | `docs/TESTING_POLICY.md` | Instrumentation coverage in android-emulator API 29/36. |

## Non-goals

- No LAN exposure, tunnels, public URLs, reverse proxy, or remote hosting.
- No package install or dependency setup.
- No agent-initiated server control.
- No physical ARM64 or real-device claims from x86_64 emulator/JVM evidence.
- No claim that every desktop framework works on Android.

## Architecture

### `:core`

- `DevServerSessionId`, `DevServerProjectContext`, `DevServerCommandSpec`, `DevServerState`, `DevServerSessionSnapshot`.
- `DevServerCommandSpecValidator`: direct argv only, forbidden shell programs, control chars rejected, env allowlist.
- `DevServerOutputParser`: ANSI-tolerant readiness parsing, loopback-only, ambiguous-port fail closed.
- `DevServerUrlValidator`: preview URLs must be http loopback with explicit port.
- `BoundedLogTail`: bounded output with secret query redaction.

### `:runtime`

- `DevServerSessionController` contract for UI tests/fakes.
- `AndroidDevServerSessionController`: injected process launcher, reader/waiter daemon threads, bounded logs, state flow, graceful stop then force-kill.
- `RuntimeLauncher.execIn(..., extraEnvironment)` supports explicit env additions while preserving runtime env.

### `:app`

- `DevServerViewModel` backed by controller contract.
- `Servers` destination and Dashboard shortcut.
- WebView preview with loopback-only URL loading guard.
- AppContainer wires controller to workspace root.

## Testing

- Core JVM: parser, URL validator, command validator, state machine, bounded tail.
- Runtime JVM: controller start/listen/stop/fail-closed behavior with fake processes.
- Instrumentation: ViewModel validation, navigation, deterministic loopback fixture + WebView preview availability, non-loopback rejection.

## Evidence table

| Check | Run | Result |
| --- | --- | --- |
| `verify.yml` | [46735245901](https://github.com/IamFILINT/pocketdev/actions/runs/46735245901), [46735234377](https://github.com/IamFILINT/pocketdev/actions/runs/46735234377) | Pass (PR #44 head `a285017`) |
| `android-emulator.yml` API 29 + 36 | [46735245960](https://github.com/IamFILINT/pocketdev/actions/runs/46735245960), [46735234337](https://github.com/IamFILINT/pocketdev/actions/runs/46735234337) | Pass (PR #44 head `a285017`) |
| `native-runtime-ci.yml` | [46735245926](https://github.com/IamFILINT/pocketdev/actions/runs/46735245926), [46735234208](https://github.com/IamFILINT/pocketdev/actions/runs/46735234208) | Pass (PR #44 head `a285017`) |

## Exit criteria

- [x] Session start/output/state/stop/multiple sessions implemented and tested (fixture/controller/UI CI evidence).
- [x] Project-bound session identity enforced in command spec/session snapshot and workspace-root validation.
- [x] UI uses controller seam; no direct process start from Compose.
- [x] Port detection and loopback preview URL validation are fail-closed.
- [x] Loopback integration and preview availability pass in Android CI (deterministic fixture).
- [x] Compatibility claims limited to CI-evidenced cases.
- [x] Docs/risk/coverage/test audit updated with real evidence.
- [x] No known Critical/High M9 defect remains open.
