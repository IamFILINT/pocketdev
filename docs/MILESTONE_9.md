# PocketDev — Milestone 9: Preview and development servers

**Base:** Milestones 8 and 8.5 merged (`5f8196c`, `1bfac19`), post-merge test-race fix `93b02ab`, final verified `main` at `561a1ca`.
**Branch:** proposed `feat/m9-dev-server-preview`; no branch created by this plan.
**Status:** planned only. No M9 implementation, PR, CI run, or product claim exists yet.

## Goal

Let the user start, inspect, preview, and stop compatible local development servers inside PocketDev, with every session bound to the selected project identity and on-disk root.

This milestone implements the requirements in `docs/AGENT.md` §16 and the roadmap item in `docs/IMPLEMENTATION_ROADMAP.md`: process/session management, port detection, and local preview. The formal exit criterion is that localhost/server integration tests pass in the configured Android CI environment (`docs/AGENT.md:1341-1347`).

## Requirements trace

| Requirement | Source | Planned treatment |
| --- | --- | --- |
| Start a compatible development server | `docs/AGENT.md:1027-1033` | Explicit start action with a validated command spec; no implicit or silent process launch. |
| See output and state | `docs/AGENT.md:1030` | Supervised session state and bounded, redacted output tail exposed through a tested controller seam. |
| Detect the listening port | `docs/AGENT.md:1031`, `docs/TESTING_POLICY.md:344` | Pure parser for listen URLs plus optional loopback probe; fail closed on ambiguity or non-loopback bind. |
| Open a preview inside PocketDev | `docs/AGENT.md:1032`, `docs/IMPLEMENTATION_ROADMAP.md:190` | In-app preview surface restricted to validated loopback URLs. |
| Stop the server | `docs/AGENT.md:1033`, `docs/TESTING_POLICY.md:346` | Explicit stop action with graceful termination, forced fallback, process/thread cleanup, and terminal state. |
| Multiple sessions | `docs/TESTING_POLICY.md:347` | Project-bound session map with stable session ids, independent logs/state, and cleanup on project switch policy. |
| Preview availability | `docs/TESTING_POLICY.md:348` | Instrumentation coverage proving preview state is reachable for a validated loopback URL. |
| Tested compatibility matrix | `docs/AGENT.md:1017-1037` | Document only commands actually exercised in CI; never claim universal desktop-framework support. |

## Non-goals

- No LAN exposure by default; loopback only (`docs/AGENT.md:1035`).
- No claim that every desktop framework works on Android.
- No physical ARM64 or real-device proof from x86_64 emulator/JVM evidence; R1 remains open.
- No local Gradle, Android SDK, emulator, packaging, lint, benchmark, or test run on the phone.
- No silent package installation, destructive command, or unattended framework setup.
- No editor rewrite or WebView-based editor; WebView, if used, is a preview surface only.
- No remote/SSH workflow, production hosting, tunnel, reverse proxy, or public URL.
- No planned or mocked behavior described as implemented.

## Architecture plan

### `:core` — pure Kotlin/JVM

Keep Android APIs out of `:core` (`docs/ARCHITECTURE.md:12-21`). Add pure models and validators for:

- `DevServerSessionId`, project-bound identity, and session metadata.
- `DevServerState`: `Stopped`, `Starting`, `Listening`, `Failed`, `Exited`.
- `DevServerCommandSpec`: executable, argv, cwd, environment allowlist, and project root.
- `DetectedPort` and loopback URL validation.
- Listen-output parsing for common framework formats, with no network calls.
- Compatibility matrix metadata used only to describe tested commands.

### `:runtime` — Android-only process work

Follow the existing process-boundary rule that UI never starts processes directly (`docs/MILESTONE_8.md:5-8`, `docs/ARCHITECTURE.md:44-51`). Add a long-lived session controller rather than reusing `RuntimeCommandExecutor` as-is:

- `RuntimeCommandExecutor` is one-shot and kills on deadline with exit `124`; it is not a long-lived server supervisor.
- `OpenCodeServer` is the pattern to follow: injected launcher, real process supervision, state transitions, output draining, readiness parsing, and terminal state on process death.
- Reuse the established `ProcessLauncher` seam for deterministic tests.
- Supervise multiple sessions with bounded log retention and redaction.
- Terminate gracefully first, then force-kill; join reader/waiter threads; clear stale sessions.
- Bind and probe only loopback addresses; reject non-loopback URLs and ambiguous port detection.

### `:app` — Compose UI and navigation

Insert the new surface into the existing navigation pattern in `PocketDevApp.kt` without exposing runtime internals to Compose:

- A Servers/Preview destination and route.
- ViewModel backed by a fakeable controller interface.
- Start/stop actions, session list, state, detected port, bounded output tail, and preview action.
- Dashboard shortcut only after the main destination is proven.
- Preview surface decision is an approval gate: embedded Android WebView restricted to validated loopback URLs is the leading option because it stays in-app and needs no new dependency, but it must be justified and tested like any other UI component.

## Security and safety decisions

- Accept only `127.0.0.1`, `localhost`, and `::1`; mirror `network_security_config.xml` and the loopback rule in `docs/adr/0004-opencode-server-supervision.md`.
- Fail closed on non-loopback bind output, unknown host formats, ambiguous ports, and malformed URLs.
- Validate command specs; no shell string interpolation, arbitrary shell execution, or workspace path escape.
- Keep server logs bounded and redact tokens, passwords, signing material, and API keys.
- Do not start servers automatically; any agent integration must remain explicit and policy-gated.
- Treat package installation and framework dependency setup as out of scope unless separately approved.
- Clean up processes and listeners when sessions stop, the app is explicitly closed, or the project context changes according to the chosen lifecycle policy.
- Record any new risk in `docs/RISK_REGISTER.md` before implementation begins.

## Compatibility matrix plan

The matrix will be added to this document or a dedicated companion file once evidence exists. Initial candidates from `docs/AGENT.md:1019-1025` are:

| Candidate | Status | Evidence required |
| --- | --- | --- |
| Vite | Not started | CI command, loopback URL output, port detection, preview assertion, teardown. |
| Node.js HTTP server | Not started | Same as above; only if runtime/package availability is proven. |
| Python HTTP server | Not started | Same as above; only if runtime/package availability is proven. |
| PHP development server | Not started | Same as above; only if runtime/package availability is proven. |
| Other compatible local servers | Not started | Explicit command and CI evidence before any compatibility claim. |

No row may be marked supported from source inspection alone. R13/R27/R28 remain relevant because package repository entitlement and real command output are unresolved.

## Testing strategy

Testing is mandatory before implementation (`docs/TESTING_POLICY.md:3-18`, `:112-124`). Required categories from `docs/TESTING_POLICY.md:341-348` are startup, port detection, localhost connectivity, termination, multiple sessions, and preview availability.

### Unit tests (`:core`)

- State transitions: start, listening, failure, exit, stop, restart.
- Command-spec validation: cwd under selected root, argv shape, forbidden shell constructs, env allowlist.
- Listen-output parsing for valid, noisy, ANSI-contaminated, malformed, non-loopback, and ambiguous cases.
- URL/port validation for IPv4, IPv6, hostname aliases, invalid ports, and non-loopback hosts.
- Compatibility metadata parsing and fail-closed behavior for unknown entries.

### Runtime tests (`:runtime`)

- Injected launcher captures executable, argv, cwd, and environment.
- Fake process emits listen output and bounded logs.
- Graceful stop, forced kill after timeout, and thread cleanup.
- Multiple independent sessions with isolated state and logs.
- Stale-session cleanup and process-death transition to `Exited`/`Failed`.
- Loopback probe behavior with a deterministic local HTTP fixture; no external network.

### Instrumentation tests (`:app`)

- Navigation to Servers/Preview destination.
- ViewModel state with a fake controller: empty, starting, listening, failed, multiple sessions.
- Start/stop/preview actions emit the expected intents and disabled states.
- Preview URL guard rejects non-loopback values.
- Loopback connectivity test in `android-emulator.yml` API 29 and 36 using an in-app or deterministic local fixture, not a claimed real framework binary.

### CI gates

Required gates remain `verify.yml`, `android-emulator.yml` API 29 + 36, and `native-runtime-ci.yml`. Every commit must be pushed and verified on GitHub Actions; no local fallback is allowed. Reruns are permitted only for proven infrastructure flakes.

## Implementation sequence

Each step should be a small, reviewable commit with CI evidence before the next step:

1. Planning approval and doc baseline — this document is the only M9 artifact so far.
2. Core models, validators, and tests — no Android APIs, no behavior claims beyond unit tests.
3. Runtime session controller with injected process seam and tests — no UI.
4. Port detection and loopback probe with tests — no UI.
5. ViewModel/controller contract and instrumentation with fakes.
6. Servers/Preview screen, navigation, and preview surface guard.
7. Deterministic loopback integration test in `android-emulator.yml`.
8. Compatibility matrix entries only after CI evidence.
9. Documentation, risk register, coverage matrix, and test audit reconciliation.
10. PR closeout, merge only after explicit approval, then post-merge verification on `main`.

## Evidence table

No M9 evidence exists yet. This table is intentionally empty until CI runs.

| Check | Run | Result |
| --- | --- | --- |
| `verify.yml` | TBD | Not started |
| `android-emulator.yml` API 29 + 36 | TBD | Not started |
| `native-runtime-ci.yml` | TBD | Not started |
| PR head SHA | TBD | Not started |
| Merge commit / post-merge SHA | TBD | Not started |

## Exit criteria

- [ ] Server session management supports start, state, output visibility, stop/termination, and multiple sessions.
- [ ] Sessions are bound to the selected project identity/root path.
- [ ] UI does not start processes directly; all runtime access goes through tested controller seams.
- [ ] Port detection is implemented with documented, fail-closed rules.
- [ ] Preview URLs are validated as loopback only; non-loopback hosts are rejected.
- [ ] Local preview inside PocketDev is verified in x86_64 Android instrumentation.
- [ ] Startup, localhost connectivity, termination, multiple sessions, and preview availability are covered by tests.
- [ ] Tested compatibility matrix is documented; unsupported frameworks are not claimed.
- [ ] Security decisions cover binding, auth expectations, log redaction, bounded logs, and package-install consent.
- [ ] Required GitHub Actions checks pass on PR head and merged commit.
- [ ] Evidence table records run IDs and exact SHAs.
- [ ] Documentation, risk register, coverage matrix, and test audit reflect actual implementation and remaining limitations.
- [ ] No known Critical/High dev-server/preview data-integrity or security defect remains open.
- [ ] ARM64 physical-device evidence is not claimed; R1 remains explicit.
- [ ] No planned or mocked behavior is described as implemented.

## Approval gates before coding

1. Confirm the preview surface choice, including whether embedded WebView is acceptable for preview only.
2. Confirm the initial compatibility candidates and whether package installation/dependency setup is in scope.
3. Confirm whether agent-initiated start/stop is in M9 or deferred behind an explicit separate approval.
4. Confirm session lifecycle on project switch and app backgrounding, considering R6 background-process limits.

## Documentation updates required during implementation

- `README.md`: live milestone status and capability summary.
- `docs/IMPLEMENTATION_ROADMAP.md`: M9 checklist and evidence.
- `docs/ARCHITECTURE.md`: server/session/preview data flow and module boundaries.
- `docs/RISK_REGISTER.md`: new and updated risks.
- `docs/TEST_COVERAGE.md` and `docs/TEST_AUDIT.md`: real tests and CI evidence.
- `docs/TESTING.md` and `docs/CI_CD.md`: any new workflow steps or recorded gates.
- `SESSION_NOTES.md`: implementation, CI closeout, and post-merge verification.

## Out of scope

- LAN exposure, tunnels, reverse proxies, public hosting, remote computers, and SSH.
- Production deployment tooling.
- Arbitrary desktop frameworks without evidence.
- Full package repository entitlement or silent dependency installation.
- Editor replacement, WebView editor, or heavy desktop-editor dependency.
- Pretending x86_64 emulator evidence proves ARM64 behavior.
