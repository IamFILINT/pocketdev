# PocketDev — Test Coverage Matrix

Maintained per the mandatory testing policy ([section 10](TESTING_POLICY.md#10-test-coverage-and-traceability)). Every row points at a real file and a real test. Status reflects the last verified GitHub Actions run, not intent. `Verified` = the test exists and passed in CI on the current `main` or the current PR head. `Pending` = planned/missing; see `docs/TEST_AUDIT.md`. M8.5 rows are verified on PR #43 head `df4b800`, post-merge `main` head `93b02ab`, and final docs-only verification `a8b1502`; PR #42 evidence is retained only where no M8.5 code changed in that area.

## Core (`:core`)

| Component | Expected behavior | Test type | Test location | Workflow | Status |
| --- | --- | --- | --- | --- | --- |
| BootstrapPins | validated metadata, https, digest shape | unit | `core/.../runtime/BootstrapPinsTest.kt` | verify | Verified |
| BootstrapArtifact | validation, supports() | unit | `core/.../runtime/BootstrapArtifactTest.kt` | verify | Verified |
| BootstrapChecksums | digest verification | unit | `core/.../runtime/BootstrapChecksumsTest.kt` | verify | Verified |
| BootstrapArchive | zip-slip/symlink/traversal/caps | unit | `core/.../runtime/BootstrapArchiveTest.kt` | verify | Verified |
| BootstrapJournal | resumable state | unit | `core/.../runtime/BootstrapJournalTest.kt` | verify | Verified |
| BootstrapManager | install/resume/rollback | unit | `core/.../runtime/BootstrapManagerTest.kt` | verify | Verified |
| BootstrapHealth | structural checks | unit | `core/.../runtime/BootstrapHealthTest.kt` | verify | Verified |
| HttpBootstrapDownloader | HTTPS-only, ranges | unit | `core/.../runtime/HttpBootstrapDownloaderTest.kt` | verify | Verified |
| RuntimePaths | layout, ensure dirs | unit | `core/.../runtime/RuntimePathsTest.kt` | verify | Verified |
| RuntimeState machine | transitions | unit | `core/.../runtime/RuntimeStateMachineTest.kt` | verify | Verified |
| OpenCodePins | validated metadata | unit | `core/.../agent/OpenCodePinsTest.kt` | verify | Verified |
| AgentSettings | non-secret provider/model validation and `modelSelection` | unit | `core/.../settings/AgentSettingsTest.kt` | verify | Verified (PR #39) |
| AgentInstaller | checksum/resume/fail-closed | unit | `core/.../agent/AgentInstallerTest.kt` | verify | Verified |
| OpenCodeServeOutputParser | readiness lines, ANSI, loopback | unit | `core/.../agent/OpenCodeServeOutputParserTest.kt` | verify | Verified |
| Json | parse/escapes/numbers | unit | `core/.../json/JsonTest.kt` | verify | Verified |
| OpenCodeApiClient | auth, body, path escape, real server | unit | `core/.../agent/OpenCodeApiClientTest.kt` | verify | Verified (PR #39) |
| AgentModelSelection + model endpoints | create-session `model` object and `POST /api/session/{id}/model` | unit | `core/.../agent/OpenCodeApiClientTest.kt` | verify | Verified (PR #39) |
| OpenCodeApiClient.replyPermission | POST decision to session permission endpoint | unit | `core/.../agent/OpenCodeApiClientTest.kt` | verify | Verified (PR #36) |
| PermissionRequest + PermissionDecision | parse `permission.asked`, reply enum values | unit | `core/.../agent/PermissionRequestTest.kt` | verify | Verified (PR #36) |
| ServerSentEvent + parser | SSE parsing edge cases | unit | `core/.../agent/ServerSentEventTest.kt` | verify | Verified (PR #24) |
| ServerSentEvent.type | SSE event name / JSON payload fallback | unit | `core/.../agent/ServerSentEventTest.kt` | verify | Verified (PR #36) |
| OpenCodeApiClient.streamEvents | streaming delivery + early stop | unit | `core/.../agent/OpenCodeApiClientTest.kt` | verify | Verified (PR #24) |
| OpenCodeSessionApi | seam implemented by client, faked in VM tests | unit | (interface; client verified above) | verify | Verified (PR #32) |
| PathSafety | traversal/NUL/segments, `resolveWithin`, `resolveWithinNoFollow` symlink file/directory rejection | unit | `core/.../workspace/PathSafetyTest.kt` | verify | Verified (run 46076579464) |
| WorkspaceFiles | list/create/rename/copy/move/delete/search/preview, symlink escape, recursive progress, cancellation, partial failure | unit | `core/.../workspace/WorkspaceFilesTest.kt` | verify | Verified (run 45353953532) |
| FileEntry | kind detection and hidden flag | unit | `core/.../workspace/WorkspaceFilesTest.kt` | verify | Verified (PR #37) |
| TextFileCodec | strict UTF-8/BOM decode, LF/CRLF/CR normalization and byte-for-byte mixed-newline fidelity, binary/NUL rejection, truncation flag | unit | `core/.../editor/TextFileCodecTest.kt` | verify | Verified (run 46076579464) |
| EditorBuffer | replace, incremental line map, undo/redo, exact `markSaved(revision, text)` dirty guard, line/column helpers | unit | `core/.../editor/EditorBufferTest.kt` | verify | Verified (run 46076579464) |
| TextSearch | find all/next, replace all, ignore-case, whole-word, supplementary Unicode offsets | unit | `core/.../editor/TextSearchTest.kt` | verify | Verified (run 46076579464) |
| SyntaxHighlighter | Kotlin/JSON/Python keywords, comments, strings, numbers, annotations, punctuation, token bounds | unit | `core/.../editor/SyntaxHighlighterTest.kt` | verify | Verified (run 46076579464) |
| EditorFormatter | language-aware whitespace, tabs, newline normalization; Markdown hard breaks and string/comment preservation | unit | `core/.../editor/EditorFormatterTest.kt` | verify | Verified (run 46076579464) |
| EditorDraftStore | versioned round-trip, stable hashed names, oversize rejection, unreadable raw-byte retention | unit | `core/.../editor/EditorDraftStoreTest.kt` | verify | Verified (run 46076579464) |
| EditorPerformanceBaselineTest | deterministic 10 KiB–1 MiB JVM fixtures, nine operations, p50/p95 records, correctness assertions | unit/benchmark | `core/.../editor/EditorPerformanceBaselineTest.kt` | verify | Verified (run 46076579464) |
| WorkspaceFiles editor text IO | encoding/newline round-trip, content-signature stale guard, same-size/timestamp replacement detection, atomic staging/commit failure cleanup, serialized writes, symlink refusal, binary/large files | unit | `core/.../workspace/WorkspaceFilesEditorTest.kt` | verify | Verified (run 46076579464) |
| AnsiBuffer | ANSI SGR, cursor, erase, scrollback, resize, OSC, plain text | unit | `core/.../terminal/AnsiBufferTest.kt` | verify | Verified (PR #38) |
| ProjectStore | CRUD/registry | unit | `core/.../workspace/ProjectStoreTest.kt` | verify | Verified |
| ProjectNameValidator | name rules | unit | `core/.../validation/ProjectNameValidatorTest.kt` | verify | Verified |
| SecretRedaction | redaction | unit | `core/.../security/SecretRedactionTest.kt` | verify | Verified |
| TaskState machine | transitions | unit | `core/.../ai/TaskStateMachineTest.kt` | verify | Verified |
| TaskStateMapper | SSE event -> TaskState, JSON payload event type | unit | `core/.../ai/TaskStateMapperTest.kt` | verify | Verified (PR #36) |
| OpenCodeServeOutput (data) | URL/password model | unit | (covered by parser test) | verify | Verified |
| Project (data) | model | unit | (covered by ProjectStore test) | verify | Verified |
| RuntimeState (data) | model | unit | (covered by state-machine test) | verify | Verified |
| HttpAgentDownloader | delegator | unit | (covered transitively by HttpBootstrapDownloaderTest) | verify | Verified |
| TermuxPackageClient | package search/inventory/update/install/remove argv, validation, failure tail | unit | `core/.../packages/TermuxPackageClientTest.kt` | verify | Verified (PR #42) |
| PackageOutputParser | noisy/deduplicated search output, installed-version lines | unit | `core/.../packages/PackageOutputParserTest.kt` | verify | Verified (PR #42) |
| GitClient | status probe/branch/NUL porcelain argv, branch listing, diff cap/path guard, stage-all commit argv, ref validation | unit | `core/.../git/GitClientTest.kt` | verify | Verified (PR #43, run 46255470665; main, runs 46277195127/46278410571) |
| GitStatusParser | NUL records, rename/copy source paths, spaces/tabs/newlines/quotes/non-ASCII, mixed staged/unstaged, malformed records, branch current marker | unit | `core/.../git/GitStatusParserTest.kt` | verify | Verified (PR #43, run 46255470665; main, runs 46277195127/46278410571) |
| DevServerCore | command validation, readiness parsing, loopback URL validation, state machine, bounded/redacted log tail | unit | `core/.../devserver/DevServerCoreTest.kt` | verify | Verified (PR #44, head a285017; verify 46735245901/46735234377) |

## Runtime (`:runtime`)

| Component | Expected behavior | Test type | Test location | Workflow | Status |
| --- | --- | --- | --- | --- | --- |
| RuntimeController.abiFor | ABI selection | unit | `runtime/.../RuntimeControllerAbiTest.kt` | verify | Verified |
| AgentRuntime | seam implemented by OpenCodeController, faked in workspace tests | unit | (interface; controller covered indirectly) | verify | Verified (PR #39) |
| RuntimeAgentConfig | selected model -> `OPENCODE_CONFIG_CONTENT`, `{env:POCKETDEV_API_KEY}` placeholder, credential env | unit | `runtime/.../RuntimeAgentConfigTest.kt` | verify | Verified (PR #39) |
| RuntimeEnvBuilder | env overrides and agent config/credential injection | unit | `runtime/.../RuntimeEnvBuilderTest.kt` | verify | Verified (PR #39) |
| RuntimeLauncher | linker-hop spawn and redacted launch-plan reporting | unit | `runtime/.../RuntimeLauncherTest.kt` | verify | Verified (PR #39) |
| RuntimePreloadDeployer | preload deploy | unit | `runtime/.../RuntimePreloadDeployerTest.kt` | verify | Verified |
| OpenCodeServer | supervision state machine | unit | `runtime/.../OpenCodeServerTest.kt` | verify | Verified |
| ProcessLauncher | interface | unit | (trivial; covered by OpenCodeServerTest) | verify | Verified |
| OpenCodeController | provision fail-closed below min API; start refuses missing binary | instrumentation | `app/src/androidTest/.../OpenCodeControllerTest.kt` | android-emulator | Verified |
| RuntimeExecutionHealthCheck | real Bionic exec | integration | missing (device-bound) | - | Pending |
| RuntimeController (full) | provisioning orchestration | unit | missing (Android-bound) | - | Pending |
| RuntimeCommandExecutor | injected launcher cwd/argv, concurrent stdout/stderr drain, bounded/truncated output, immediate deadline with open stdout, graceful/forced kill, reader failure, missing program fail-closed | unit | `runtime/.../command/RuntimeCommandExecutorTest.kt` | verify | Verified (PR #43, run 46255470665; main, runs 46277195127/46278410571) |
| AndroidDevServerSessionController | listening detection, stop/terminate, workspace-root containment, non-loopback fail-closed | unit | `runtime/.../devserver/AndroidDevServerSessionControllerTest.kt` | verify | Verified (PR #44, head a285017; verify 46735245901/46735234377) |

## App (`:app`)

| Component | Expected behavior | Test type | Test location | Workflow | Status |
| --- | --- | --- | --- | --- | --- |
| Navigation | launch + nav | instrumentation | `app/src/androidTest/.../NavigationTest.kt` | android-emulator | Verified |
| Runtime spike | Bionic exec on x86_64 | instrumentation | `app/src/androidTest/.../RuntimeSpikeTest.kt` | runtime-spike | Verified (runs 45329524820, 45336872176, 45347183919) |
| DashboardViewModel | provisioning guards | instrumentation | `app/src/androidTest/.../DashboardViewModelTest.kt` | android-emulator | Verified (PR #22) |
| ProjectsViewModel | create/delete/validate | instrumentation | `app/src/androidTest/.../ProjectsViewModelTest.kt` | android-emulator | Verified (PR #19) |
| SettingsViewModel | theme/API key status, keystore save/clear, blank rejection | instrumentation | `app/src/androidTest/.../SettingsViewModelTest.kt` | android-emulator | Verified (PR #39) |
| SettingsViewModel provider/model | persistence + invalid rejection | instrumentation | `app/src/androidTest/.../SettingsViewModelTest.kt` | android-emulator | Verified (PR #39) |
| SettingsScreen provider/model and key controls | fields rendered, secure key status/save/clear | instrumentation | `app/src/androidTest/.../NavigationTest.kt` | android-emulator | Verified (PR #39) |
| AgentSessionViewModel | event mapping | instrumentation | `app/src/androidTest/.../AgentSessionViewModelTest.kt` | android-emulator | Verified (PR #28) |
| AgentSessionViewModel streaming | real API stream -> TaskState, error, stop | instrumentation | `app/src/androidTest/.../AgentSessionViewModelTest.kt` | android-emulator | Verified (PR #32) |
| AgentSessionViewModel permission | pending request exposed, reply sent, `permission.replied` clears | instrumentation | `app/src/androidTest/.../AgentSessionViewModelTest.kt` | android-emulator | Verified (PR #36) |
| AgentWorkspaceViewModel | install, server attach/detach, sessions | instrumentation | `app/src/androidTest/.../AgentWorkspaceViewModelTest.kt` | android-emulator | Verified (run 45341647148) |
| AgentWorkspaceViewModel project context | server stays bound until restart; mismatch after selection change | instrumentation | `app/src/androidTest/.../AgentWorkspaceViewModelTest.kt` | android-emulator | Verified (run 45341647148) |
| AgentWorkspaceViewModel permission | expose pending request and forward reply decision | instrumentation | `app/src/androidTest/.../AgentWorkspaceViewModelTest.kt` | android-emulator | Verified (PR #36) |
| AgentWorkspaceViewModel selected model | create-session `model` object, prompting uses selected model, settings change switches active session | instrumentation | `app/src/androidTest/.../AgentWorkspaceViewModelTest.kt` | android-emulator | Verified (PR #39) |
| AgentScreen + nav | Agent tab renders task/server cards | instrumentation | `app/src/androidTest/.../NavigationTest.kt` | android-emulator | Verified (PR #39) |
| AgentScreen chat-first UI | empty state; session drawer open/close; new-session and select-session callbacks; message bubbles; streaming typing indicator; composer send; server stopped/failed banners; permission decision forwarding; action error; install action; session title in top bar | instrumentation | `app/src/androidTest/.../ui/agent/AgentScreenTest.kt` | android-emulator | Pending (new tests; awaiting CI evidence) |
| FilesViewModel | selected-project file ops, search, preview | instrumentation | `app/src/androidTest/.../FilesViewModelTest.kt` | android-emulator | Verified (runs 45353945512, 45353953646) |
| FilesViewModel async filesystem/SAF | IO-dispatcher operations, progress/cancel state, explicit failure and partial failure | instrumentation | `app/src/androidTest/.../FilesViewModelTest.kt` | android-emulator | Verified (runs 45353945512, 45353953646) |
| FilesViewModel displayed-root stability | external project switch does not retarget active file operations | instrumentation | `app/src/androidTest/.../FilesViewModelTest.kt` | android-emulator | Verified (run 45341647148) |
| FilesScreen + nav | Files tab renders explorer controls | instrumentation | `app/src/androidTest/.../NavigationTest.kt` | android-emulator | Verified (PR #37) |
| EditorViewModel | stable workspace-bound tabs, late save does not clear newer dirty state, content-digest conflicts, same-size replacement conflict, clean reload, format undo step, Unicode/selection bounds, draft recovery/restore/keep/discard/unreadable/app-private storage, same relative path in two workspaces isolated for tabs/buffers/drafts/saves/external changes | instrumentation | `app/src/androidTest/.../EditorViewModelTest.kt` | android-emulator | Verified (PR #43, run 46255470638; main, runs 46277195118/46278410503; API 29 + 36) |
| EditorScreen + nav | Files → editor, syntax editor UI, line/cursor status, editor route | instrumentation | `app/src/androidTest/.../EditorUiTest.kt`, `NavigationTest.kt` | android-emulator | Verified (run 46076579398) |
| EditorInputUiTest | IME composition survives syntax updates, Unicode/Persian input and selection bounds, 100 KiB recomposition/frame baseline records | instrumentation | `app/src/androidTest/.../EditorInputUiTest.kt` | android-emulator (API 29 and 36) | Verified (run 46076579398) |
| TerminalSession state | exit decoding, input normalization, listener races, idempotent close, project context | unit | `app/src/test/.../terminal/TerminalSessionTest.kt` | verify | Verified (runs 45336260899, 45341646980) |
| TerminalViewModel + native PTY | session start, command output, cwd, resize, multi-session, shutdown | instrumentation (opt-in) | `app/src/androidTest/.../TerminalViewModelTest.kt` | runtime-spike | Verified (runs 45336872176, 45347183919) |
| TerminalViewModel project context | sessions retain launch root; new sessions use selected root | instrumentation (opt-in) | `app/src/androidTest/.../TerminalViewModelTest.kt` | runtime-spike | Verified (run 45347183919) |
| PtyReliabilityTest | normal/non-zero/signal exit, launch failure, rapid lifecycle, concurrent listeners | instrumentation (opt-in) | `app/src/androidTest/.../PtyReliabilityTest.kt` | runtime-spike | Verified (run 45336872176) |
| TerminalScreen + nav | Terminal tab renders terminal controls | instrumentation | `app/src/androidTest/.../NavigationTest.kt` | android-emulator | Verified (PR #38) |
| AppContainer shared project selection | agent/explorer share one root | instrumentation | `app/src/androidTest/.../FilesViewModelTest.kt` | android-emulator | Verified (runs 45336260899, 45341647148) |
| AppContainer | object graph | unit | missing (Context-bound) | - | Pending |
| Compose screens | rendering | instrumentation | `app/src/androidTest/.../NavigationTest.kt` | android-emulator | Partial (navigation/Files/Terminal smoke) |
| PackageViewModel | search results, install refresh/success, blank-query validation | instrumentation | `app/src/androidTest/.../packages/PackageViewModelTest.kt` | android-emulator | Verified (PR #42) |
| GitViewModel | initial status/branches, diff, commit-all message trimming, checkout, stage-all confirmation text and confirmed action | instrumentation | `app/src/androidTest/.../git/GitViewModelTest.kt` | android-emulator | Verified (PR #43, run 46255470638; main, runs 46277195118/46278410503; API 29 + 36) |
| DevServerViewModel | blank program validation, preview guard rejects missing/non-loopback URL, start tracks controller session | instrumentation | `app/src/androidTest/.../DevServerViewModelTest.kt` | android-emulator | Verified (PR #44, head a285017; android-emulator 46735245960/46735234337, API 29+36) |
| DevServerScreen + nav | dashboard shortcut opens Servers screen; start/stop/preview controls render | instrumentation | `app/src/androidTest/.../NavigationTest.kt`, `DevServerLoopbackIntegrationTest.kt` | android-emulator | Verified (PR #44, head a285017; android-emulator 46735245960/46735234337, API 29+36) |
| DevServerLoopbackIntegrationTest | deterministic loopback server detected, preview URL validated, HTTP reachable, stop transitions state, non-loopback preview rejected | instrumentation | `app/src/androidTest/.../DevServerLoopbackIntegrationTest.kt` | android-emulator | Verified (PR #44, head a285017; android-emulator 46735245960/46735234337, API 29+36) |
| Dashboard → Packages/Git navigation | both hidden dashboard shortcuts open their routes | instrumentation | `app/src/androidTest/.../NavigationTest.kt` | android-emulator | Verified (PR #42) |
| M10PerformanceBaselineTest | instrumentation launch-to-resumed timing and PSS memory records; no threshold assertions; clean-install app-data size recorded by the workflow | instrumentation + CI | `app/src/androidTest/.../M10PerformanceBaselineTest.kt`, `scripts/ci/emulator-tests.sh` | android-emulator | Verified (PR #45 head `cd988ef`; API 29: launch 260ms, PSS 131 MB; API 36: launch 451ms, PSS 178 MB; clean-install storage 8 KB; runs 47280887754/47280879117) |

## Packaging and release (`release-candidate`)

| Item | Expected behavior | Test type | Location | Workflow | Status |
| --- | --- | --- | --- | --- | --- |
| CI release signing | signed release APK from protected `release` Environment secrets; fails closed when secrets are absent | CI build | `.github/workflows/release.yml`, `app/build.gradle.kts` | release-candidate | Verified (run 47500018324) |
| APK checksums | `sha256sums.txt` produced for the signed RC APK | CI packaging | `.github/workflows/release.yml` | release-candidate | Verified (run 47500018324) |
| Signature verification | `apksigner verify` accepts the RC APK and prints certificate evidence | CI packaging | `.github/workflows/release.yml` | release-candidate | Verified (run 47500018324; V2 signature, certificate printed) |
| Third-party notices | `THIRD_PARTY_NOTICES.md`, `NOTICE`, and `LICENSE` attached with RC artifacts | CI packaging | `.github/workflows/release.yml` | release-candidate | Verified (run 47500018324) |
| Debug APK size | debug APK byte size recorded in `apk-size-debug.txt` | CI packaging | `.github/workflows/verify.yml` | verify | Verified (37.6 MB debug; runs 47280887754/47280879117) |

## Native payloads (static, x86_64 runner)

| Artifact | Expected | Test type | Location | Workflow | Status |
| --- | --- | --- | --- | --- | --- |
| OpenCode Bionic opencode (aarch64) | size, SHA-256, ELF64 AArch64 | static | `native-runtime-ci.yml` | native-runtime-ci | Verified (PR #43, run 46255470615; main, runs 46277195208/46278410500) |
| Termux bootstrap-aarch64.zip | size, SHA-256, zip integrity | static | `native-runtime-ci.yml` | native-runtime-ci | Verified (PR #43, run 46255470615; main, runs 46277195208/46278410500) |

## Known unverified (honest)

- ARM64 device execution of the Bionic runtime (risk R1) — no runner available.
- OpenCode server end-to-end on a device — supervision/client tested against scripts/loopback server only.
- Remaining App ViewModels and Compose screens — depend on Android Context; only the new editor flows are instrumented in this milestone.
- `OpenCodeController` and `RuntimeController` orchestration — Android-bound; covered indirectly by `:core`/`:runtime` unit tests and manual device runs.
- Real OpenCode env-auth handshake on ARM64 with a saved provider key — config/env and redaction contracts are proven on x86_64, not a device provider response (risk R1).
- Custom OpenAI-compatible provider endpoints — current UI has no `package`/`baseURL` fields; only provider/model/key are covered.
- Real `pkg`/`git` execution under the relocated ARM64 prefix — M8 tests prove argv/parsing/state/navigation with injected seams only; repository availability stays open under R13/R28.
- M8.5 fixes are CI-verified on PR #43 head `df4b800`, post-merge `main` head `93b02ab`, and final docs-only verification `a8b1502`; PR #42 evidence predates them and is not reused for changed areas.
- Overlapping editor opens of two documents with the same relative path are not covered; editor operations remain single-flight (R32).
- Git status output beyond the bounded per-stream cap is not fixture-tested; truncation is reported but large working trees may omit trailing paths (R33).
- The stage-all confirmation assertion is emulator/JVM Compose evidence, not real-device evidence.
