# Milestone 8 — Package manager and Git

## Goal

Give PocketDev a practical on-device developer workflow: discover and manage Termux
packages inside the app-owned runtime, and inspect/commit/branch the selected project
with Git. All process work stays behind tested seams; no UI component starts a process
directly.

## Scope implemented

### Package manager

- `PackageOperations` interface with a `TermuxPackageClient` implementation in `:core`.
- Search, installed-package inventory, index refresh, install, and non-interactive remove.
- Strict package-name/query validation and tolerant parsing of `pkg search` /
  `pkg list-installed` output.
- Compose `PackageScreen` reachable from the dashboard, with confirmation before removal.
- `PackageViewModel` with IO-dispatcher operations, busy/error/message state, generation
  guards for stale results, and instrumentation tests using a fake operations client.

### Git

- `GitOperations` interface with a `GitClient` implementation in `:core`.
- Repository status, branch listing, per-file/full diff, `init`, `add -A` + commit,
  branch create, and branch checkout.
- Strict ref/commit-message validation, safe relative-path checks for diff targets,
  and diff output truncation.
- Compose `GitScreen` reachable from the dashboard, with explicit confirmation that
  commit-all stages every changed file.
- `GitViewModel` with the same async/state contract as `PackageViewModel` and
  instrumentation tests using a fake operations client.

### Runtime and wiring

- `CommandExecutor`/`CommandResult` contract in `:core`.
- `RuntimeCommandExecutor` in `:runtime` wraps the existing `ProcessLauncher`, checks
  that the program exists, captures output, and enforces a timeout.
- `RuntimeController.processLauncher()` exposes the linker-hop seam without exposing
  runtime internals to the UI.
- `AppContainer` creates the shared executor, package client, and a Git client bound to
  the selected project root.

## Non-goals and explicit limits

- No clone/fetch/push, credentials, SSH, merge, rebase, or conflict resolution UI.
- No automatic package-index refresh on app start; the user triggers it explicitly.
- No shell interpretation: all commands use argv arrays through `ProcessLauncher`.
- No claim that ARM64 `pkg`/`git` execution was tested on a physical device; CI proves
  argument construction/parsing/state behavior and x86_64 UI navigation only.
- Real `pkg` behavior depends on the repository configuration of the pinned bootstrap;
  risk R13 remains open.
- Commit-all stages all changes (`git add -A`); the UI states this before confirmation.

## Security and safety decisions

- Package names and search queries allow only lowercase alphanumerics plus `.`, `+`,
  `_`, and `-`, with a length cap.
- Git branch names reject leading `-`, control characters, `..`, `@{`, `HEAD`, `.lock`,
  trailing `/`/`.`, and whitespace.
- Commit messages reject blank content, NUL, and oversized input.
- Diff paths reuse `PathSafety.isSafeRelativePath` so `..` and absolute paths are
  rejected before argv construction.
- Diff output is capped at `GitClient.MAX_DIFF_CHARS` and marked `truncated`.
- `RuntimeCommandExecutor` returns exit code 127 when the program is missing and 124 on
  timeout; failures never silently become success.

## Testing strategy

- `:core` JVM tests: package parsing, package validation/argv construction, Git status
  parsing, branch parsing, Git validation/argv construction, diff truncation.
- `:runtime` JVM tests: executor uses the injected launcher, captures cwd/argv, returns
  output, and fails closed for missing programs.
- Instrumentation tests: package and Git ViewModels with fake operations; dashboard
  navigation to both new screens.
- CI gates: `verify.yml`, `android-emulator.yml` (API 29 + 36), and
  `native-runtime-ci.yml`. No local Gradle/SDK/emulator run was performed.

## Evidence

Implementation is on branch `feat/m8-package-manager-git` behind PR #42. All required
checks passed on implementation head `4c998bc`: `verify` `46159185536`,
`android-emulator` `46159185591` (API 29 + 36), and `native-runtime-ci` `46159185502`.
Post-implementation docs push `54a063c` also passed all required checks after one
transient `EditorInputUiTest` API 29 OOM rerun: `verify` `46160015000`,
`android-emulator` `46160015024` (API 29 + 36), and `native-runtime-ci` `46160015006`.
No merge was performed without explicit user approval. Physical ARM64 execution remains
the accepted R1 gap.
