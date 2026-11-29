# PocketDev — Milestone 8.5

## Reliability, Integrity & Documentation Reconciliation

**Base:** Milestone 8 (`PR #42`, merge commit `5f8196c`)
**Branch:** `feat/m8-5-reliability-integrity`
**Status:** implementation complete; CI verification and PR evidence pending. No M8.5 completion is claimed until `verify`, `android-emulator`, and `native-runtime-ci` pass on the PR head. No M9 work has started.

## Scope

This milestone addresses reliability and data-integrity defects found after the M8 merge. It adds no new product capability: no development servers, preview, ports, terminal features, package-manager capabilities, OpenCode features, UI redesign, unrelated refactoring, or packaging changes.

## Defect audit and fixes

| Defect | Verified root cause | Fix |
| --- | --- | --- |
| A — one-shot command timeout can be bypassed | `RuntimeCommandExecutor` called `readText()` before `waitFor(timeoutMs, ...)`, so a process holding stdout open blocked until EOF and deadline accounting never started | Deadline starts immediately after launch; stdout/stderr are drained concurrently on daemon threads; timeout kills gracefully then forcibly, closes/joins streams, and returns exit 124 with captured stderr and a timeout message |
| A — unbounded output can exhaust memory or deadlock | A single synchronous read accumulated all output and could fill a pipe while the parent waited for EOF | Per-stream `BoundedOutput` cap (`DEFAULT_MAX_OUTPUT_CHARS = 256 * 1024`, configurable positive limit) with an explicit truncation marker; both streams drain independently |
| B — editor state aliased across workspaces | Tabs survived project switches, but buffers, snapshots, selections, drafts, save mutexes, pending opens, and external-change checks were keyed by bare relative paths or a single bound document id | All document-scoped state keyed by `EditorDocumentId(workspaceId, rootPath, relativePath)`; results carry `documentId`; `EditorScreen` callbacks use identity; paths remain display-only |
| C — Git status misparsed legitimate filenames | `GitStatusParser` split porcelain v1 output into lines, then substring/trim/unquote paths, losing spaces, tabs, newlines, quotes, non-ASCII names, and rename/copy source records | `GitClient.status()` requests `status --porcelain=v1 -z --untracked-files=all`; parser splits NUL records, consumes rename/copy source records, and preserves literal paths |
| D — stage-all confirmation had no regression assertion | `GitClient.commitAll()` and `GitScreen` already used `git add -A` with an explicit dialog, but no test tied the dialog text to the confirmed action | Added a Compose assertion for the confirmation text and `onCommitAll` invocation; existing argv test still proves `add -A` precedes commit |

## Changed files

Implementation commits:

- `eedcdf7` — `fix(runtime): bound command timeout, output and stream draining`
- `c57df1c` — `fix(editor): key editor state by document identity`
- `ad478cf` — `fix(git): parse NUL-delimited status and cover stage-all confirmation`

Code and test files:

- `runtime/src/main/kotlin/dev/pocketdev/runtime/command/RuntimeCommandExecutor.kt`
- `runtime/src/test/kotlin/dev/pocketdev/runtime/command/RuntimeCommandExecutorTest.kt`
- `app/src/main/java/dev/pocketdev/ui/editor/EditorViewModel.kt`
- `app/src/main/java/dev/pocketdev/ui/editor/EditorScreen.kt`
- `app/src/androidTest/java/dev/pocketdev/EditorViewModelTest.kt`
- `app/src/androidTest/java/dev/pocketdev/EditorInputUiTest.kt`
- `core/src/main/kotlin/dev/pocketdev/core/git/GitClient.kt`
- `core/src/main/kotlin/dev/pocketdev/core/git/GitStatusParser.kt`
- `core/src/test/kotlin/dev/pocketdev/core/git/GitClientTest.kt`
- `core/src/test/kotlin/dev/pocketdev/core/git/GitStatusParserTest.kt`
- `app/src/androidTest/java/dev/pocketdev/ui/git/GitViewModelTest.kt`

Documentation reconciled in this milestone: `README.md`, `docs/ARCHITECTURE.md`, `docs/IMPLEMENTATION_ROADMAP.md`, `docs/MILESTONE_8.md`, `docs/RISK_REGISTER.md`, `docs/TEST_COVERAGE.md`, `docs/TEST_AUDIT.md`, `SESSION_NOTES.md`, and this file.

## Regression tests

- `RuntimeCommandExecutorTest`: normal completion, timeout while stdout stays open, stubborn process forced kill, stderr retained on timeout, default/configurable truncation, continuous output, concurrent stdout/stderr drain, reader failure.
- `EditorViewModelTest`: same relative path in two workspaces creates independent tabs and buffers; drafts are workspace-specific; external-change results are attributed to the correct `EditorDocumentId`; existing M7.5 save/conflict/recovery regressions retained.
- `EditorInputUiTest`: updated for identity-keyed tab/state constructors; existing IME, Unicode, and baseline tests unchanged.
- `GitStatusParserTest`: modified/added/deleted/untracked, rename/copy source records, spaces/tabs/newlines/quotes/non-ASCII, mixed staged/unstaged, malformed/empty records, branches.
- `GitClientTest`: NUL porcelain argv and fixture; existing `commitAllStagesThenCommits` retained.
- `GitViewModelTest.commitConfirmationExplainsThatAllChangesAreStaged`: stage-all confirmation text and confirmed action.

## Verification

No local Gradle build, Android SDK build, or emulator run was performed; CI is the only build/test environment for this repository.

| Check | Command/source | Result |
| --- | --- | --- |
| JVM unit tests | `verify.yml` | Pending M8.5 PR run |
| Android instrumentation (API 29 + 36) | `android-emulator.yml` | Pending M8.5 PR run |
| Native payload static checks | `native-runtime-ci.yml` | Pending M8.5 PR run |

CI links and statuses will be recorded here after the actual runs complete. Known API 29 emulator OOM/device-offline flakes must be rerun with `gh run rerun <run-id> --failed`; no test may be skipped, weakened, or deleted to obtain a green gate.

## Risk and documentation reconciliation

- `docs/RISK_REGISTER.md`: R20 and R26 note identity-keyed editor state with M8.5 regressions pending CI; R29 records the new executor behavior; R30 records the stage-all assertion but remains an open UX limitation; R31 records NUL porcelain parsing with the real-device gap; R32 and R33 document newly identified limitations.
- `docs/TEST_COVERAGE.md`: changed rows are marked pending until M8.5 CI, rather than reusing PR #42 evidence for new code.
- `docs/ARCHITECTURE.md`: documents the executor deadline, editor identity, and Git NUL parsing data flows plus trade-offs.
- `docs/IMPLEMENTATION_ROADMAP.md`: M8 is marked merged; M8.5 is implementation-complete with CI unchecked.
- `docs/MILESTONE_8.md`: M8 evidence now states the PR merge and final green checks.

## Remaining limitations and unresolved risks

- R1: no physical ARM64 device run; emulator and JVM evidence is not device proof.
- R13/R27/R28: repository availability and real `pkg`/`git` output under the relocated prefix remain unverified.
- R30: `git add -A` still stages every changed file; the confirmation is explicit but the UX limitation is open.
- R32: editor operations remain single-flight; overlapping opens of the same relative path in two workspaces are not regression-tested.
- R33: bounded command output can truncate an extremely large Git status working tree; truncation is explicit but trailing paths may be omitted.
- M8.5 implementation and new tests are not CI-verified at the time of this document update.
