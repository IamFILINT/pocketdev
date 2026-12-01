# PocketDev — Milestone 8.5

## Reliability, Integrity & Documentation Reconciliation

**Base:** Milestone 8 (`PR #42`, merge commit `5f8196c`)
**Branch:** `feat/m8-5-reliability-integrity`
**Status:** complete. PR #43 merged at `1bfac19`; a post-merge draft-repository test race was fixed at `93b02ab`, and final docs-only `main` verification passed at `a8b1502`. Milestone 9 has since been implemented and merged; see [`docs/MILESTONE_9.md`](MILESTONE_9.md).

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
- `e17eb52` — `docs: reconcile milestone 8.5 status and risks`
- `df4b800` — `test: correct CI compile and project selection assumptions`
- `c7a0794` — `docs: record M8.5 PR #43 CI evidence`
- `1bfac19` — `Merge pull request #43 from IamFILINT/feat/m8-5-reliability-integrity`
- `93b02ab` — `test(editor): close draft repository wait race`
- `a8b1502` — `docs: refresh M8.5 merged status and post-merge evidence`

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

| Check | Run | Result |
| --- | --- | --- |
| JVM unit tests | `verify.yml` PR-head run `46255470665` ([link](https://github.com/IamFILINT/pocketdev/actions/runs/46255470665)) | Pass (`gh run watch 46255470665 --repo IamFILINT/pocketdev --exit-status`) |
| Android instrumentation (API 29 + 36) | `android-emulator.yml` PR-head run `46255470638` ([link](https://github.com/IamFILINT/pocketdev/actions/runs/46255470638)) | Pass (`gh run watch 46255470638 --repo IamFILINT/pocketdev --exit-status`) |
| Native payload static checks | `native-runtime-ci.yml` PR-head run `46255470615` ([link](https://github.com/IamFILINT/pocketdev/actions/runs/46255470615)) | Pass (`gh run view 46255470615 --repo IamFILINT/pocketdev`) |
| All PR checks | `gh pr checks https://github.com/IamFILINT/pocketdev/pull/43` | All pass on head `df4b8008a2ac6ad554da744b93adc43d72bcec76` |
| Post-merge JVM unit tests | `verify.yml` main run `46277195127` ([link](https://github.com/IamFILINT/pocketdev/actions/runs/46277195127)) | Pass on `93b02ab` |
| Post-merge Android instrumentation | `android-emulator.yml` main run `46277195118` ([link](https://github.com/IamFILINT/pocketdev/actions/runs/46277195118)) | Pass on `93b02ab` (API 29 + 36) |
| Post-merge native checks | `native-runtime-ci.yml` main run `46277195208` ([link](https://github.com/IamFILINT/pocketdev/actions/runs/46277195208)) | Pass on `93b02ab` |
| Final docs-only verification | `verify` `46278410571`, `android-emulator` `46278410503`, native `46278410500` | Pass on `a8b1502` |

CI exposed three real test-only defects, fixed in `df4b800` and `93b02ab` without weakening assertions:
`RuntimeCommandExecutorTest` used Kotlin `Byte.code` (only valid for `Char`) in two
custom `InputStream.read()` implementations, now replaced with `toInt() and 0xFF`; and
three editor regressions assumed `createProject` did not auto-select the new project,
so their first open landed in the second workspace, now corrected by reselecting
`editor-test` before the first open; and post-merge API 36 exposed a fake-repository race
where `hasDraft()` could observe the in-memory draft before its serialized copy existed,
now fixed by writing the raw copy first and requiring both maps in `hasDraft()`. No local
Gradle build, Android SDK build, emulator run, skipped test, or deleted test was used to
obtain the green gate.

## Risk and documentation reconciliation

- `docs/RISK_REGISTER.md`: R20 and R26 record identity-keyed editor state with M8.5 regressions CI-green; R29 records the executor behavior with M8.5 CI evidence; R30 keeps the open UX limitation while noting the stage-all assertion is CI-green; R31 records NUL porcelain parsing with the real-device gap; R32 and R33 document newly identified limitations.
- `docs/TEST_COVERAGE.md`: changed rows are marked `Verified (PR #43, ...)` and include post-merge `main` run IDs, rather than reusing PR #42 evidence for new code.
- `docs/ARCHITECTURE.md`: documents the executor deadline, editor identity, and Git NUL parsing data flows plus trade-offs.
- `docs/IMPLEMENTATION_ROADMAP.md`: M8 and M8.5 are marked merged; required PR-head and post-merge checks are checked/green.
- `docs/MILESTONE_8.md`: M8 evidence now states the PR merge and final green checks.

## Remaining limitations and unresolved risks

- R1: no physical ARM64 device run; emulator and JVM evidence is not device proof.
- R13/R27/R28: repository availability and real `pkg`/`git` output under the relocated prefix remain unverified.
- R30: `git add -A` still stages every changed file; the confirmation is explicit but the UX limitation is open.
- R32: editor operations remain single-flight; overlapping opens of the same relative path in two workspaces are not regression-tested.
- R33: bounded command output can truncate an extremely large Git status working tree; truncation is explicit but trailing paths may be omitted.
- All required M8.5 PR-head and post-merge checks passed; physical-device evidence remains the accepted limitation. M9 has since been implemented and merged; see `docs/MILESTONE_9.md`.
