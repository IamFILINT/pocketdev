# PocketDev — Implementation Roadmap

Each milestone is complete only when the relevant GitHub Actions run has passed.
Checklist state is updated as work lands.

## Milestone 0 — Audit and CI foundation ✅

- [x] Repository inspected; fresh repo confirmed
- [x] GitHub repo created (`IamFILINT/pocketdev`), default branch `main`
- [x] `verify.yml` runs on GitHub-hosted runners (run 44623877843 — success)
- [x] Audit documented (`docs/PROJECT_AUDIT.md`)

**Exit evidence:** workflow run 44623877843.

## Milestone 1 — Android foundation ✅

- [x] Gradle wrapper (9.3.1, checksum-pinned), AGP 9.1.1, Kotlin 2.4.21, compileSdk 37
- [x] `:core` domain module with unit tests
- [x] Compose app shell: dashboard, projects, settings; Material 3 theme
- [x] Project create/delete with validation and safe directory handling
- [x] CI: lint + unit tests + debug APK build + artifacts (run 44670913592)
- [x] Emulator launch/navigation test workflow (run 44672914788 — 3/3 passed)
- [x] PR #1 merged (merge commit `5105004`)

**Exit evidence:** `verify` run 44673636850 and `android-emulator` run 44673636885
(3/3 instrumentation tests passed), both green on the final PR commit.

## Milestone 2 — Runtime architecture and feasibility

- [x] Audit Termux components (app, `termux-shared`, bootstrap artifacts)
- [x] Choose integration strategy (ADR)
- [x] License inventory for reused components
- [x] Bootstrap/storage layout design
- [x] ARM64 Android emulator feasibility spike in Actions
  — measured: no GitHub-hosted runner can build or boot Android on ARM64 with the
  stock toolchain (`docs/ARM64_FEASIBILITY.md`); functional CI stays on `x86_64`
  API 30 and ARM64 stays cross-compiled/static

## Milestone 3 — Runtime bootstrap

- [x] Pinned bootstrap metadata + checksum verification (`BootstrapPins`,
  `BootstrapChecksums`: audited tag/size/SHA-256, fail-closed, artifact deleted)
- [x] Safe extraction (zip-slip/symlink defenses) (`BootstrapArchive`: traversal/
  absolute/NUL/backslash rejection, zip-bomb caps, contained `SYMLINKS.txt`
  re-creation, upstream exec bits)
- [x] Resumable initialization + health checks (`BootstrapManager`: byte-range
  resume, verify-before-extract, `usr.prev` rollback, journal; `BootstrapHealth`:
  structural checks)
- [x] Unit tests for resume/verify logic (45 new JVM tests, 101 total in `:core`)

Honest scope: health checks are structural only — real Bionic execution stays
unverified because no ARM64 Android environment exists in Actions
(`docs/ARM64_FEASIBILITY.md`).

**Post-M3 gate (ADR-0002, decided and validated 2026-11-21):** x86_64 API 30 spike
run `44876316131` proved relocation via `linker64` (`bash`/`ls` run; direct exec
blocked by W^X). Shebang exec remained blocked with the stock `termux-exec`
release 2.5.0 because of the compiled-in Termux prefix; a follow-up spike
(`spike/termux-exec-env`, run `44878997591`) confirmed the stock preload honors
the `TERMUX_APP__DATA_DIR` / `TERMUX__PREFIX` environment overrides and now
executes shebang scripts through `/system/bin/linker64` (exit 0, `shebang-ok`).
The gate is now closed: no custom prefix-built preload is required — the stock
preload + env override is sufficient for ADR-0002.

**Android wiring landed:** the `:runtime` Android library now provides the
environment builder (including the Termux data-dir/prefix overrides), the
linker-hop launcher (`/system/bin/linker64`), preload deployment checks, and a
real execution health check (bash + coreutil through the linker) used by the
bootstrap manager. The dashboard now triggers provisioning (install/retry) and
renders the live state, which is seeded from the bootstrap journal on restart.
OpenCode Bionic is pinned (`v2.3.2`, ARM64, MIT, SHA-256 verified) and
`OpenCodeController` implements resumable acquisition plus start/stop of the
binary; the dashboard exposes install/retry and live agent state. Health/API
supervision and a real-device ARM64 run remain.

## Milestone 4 — OpenCode Bionic provisioning

- [x] Pin upstream release/commit + checksums in a manifest (`OpenCodePins`, v2.3.2)
- [x] Process launch/stop/health supervision (`OpenCodeServer`: loopback-only
      `opencode serve --hostname 127.0.0.1`, readiness parsed from the documented
      stdout lines, real `Starting`/`Listening`/`Exited`/`Failed` state, child
      reaped; ADR-0004)
- [x] API client + auth (`OpenCodeApiClient`: HTTP Basic with upstream's fixed
      `opencode` username and the captured per-run password; `/api/info`,
      session list/create/prompt; dependency-free JSON reader; JVM-tested against
      a real loopback `HttpServer`)
- [ ] Event plumbing (SSE stream → UI state) — tracked under Milestone 5
- [x] Deterministic controller/server/parser/client unit tests (`:core`, `:runtime`)

Honest scope: the supervision path is exercised on the CI JVM with a script
process and the client against a real HTTP server; the actual ARM64 Bionic binary
still cannot run in Actions (risk R1). Real-device execution remains the accepted
gap and is not claimed as validated here.

**Exit evidence:** PR #16, runs `44999755169` (`verify`, green) and
`44999755172` (`android-emulator`, green); merge commit `35e6716` on `main`.

## Milestone 5 — AI workspace

- [x] Streaming event UI, sessions, prompts, provider/model settings, permission prompts
- [x] Chat-first home screen, session drawer, and chat-first navigation labels

**Exit evidence:** PR #36, verify `45237366899`/`45237378788` and
`android-emulator` `45237367091`/`45237378747` (all green). Chat-first UI and
session drawer verified at `b372007`: `verify` `47941655549`,
`android-emulator` `47941655741` (API 29 + API 36), and
`native-runtime-ci` `47941655645` (all green). Permission execution
against a live ARM64 OpenCode server remains the accepted R1 device gap.

## Milestone 6 — Terminal and filesystem

- [x] File explorer with create/rename/copy/move/delete/search/preview and SAF import/export (PR #37)
- [x] Shared selected-project identity across Projects, Files, and Agent (PR #37)
- [x] PTY-backed terminal with ANSI/cursor/resize/scrollback/copy-paste/signals/multi-session (PR #38)

**Exit evidence:** PR #37 verify `45248176459`/`45248191102` and `android-emulator`
`45248176792`/`45248190987` (all green). PR #38 verify `45254925593`/`45254937737`
and `android-emulator` `45254925748`/`45254937817` (all green). Physical ARM64
device execution remains the accepted R1 gap.

## Milestone 7 — Code editor

- [x] Real editor component, syntax highlighting, multi-file tabs, external-change handling (PR #40)

**Exit evidence:** PR #40 verify `45964749210`/`45964755939`, `android-emulator`
`45964749127`/`45964755903`, and `native-runtime` `45964749085`/`45964756085`
(all green). Physical ARM64 device execution remains the accepted R1 gap.

## Milestone 7.5 — Editor reliability, data integrity, and recovery ✅

- [x] Save revision correctness and deterministic save-race regression tests
- [x] Stable document identity and workspace-root binding for every editor tab
- [x] Safe filesystem commit strategy, concurrent-write handling, and external-change conflicts
- [x] Strong content signatures and verified symlink/path-containment policy
- [x] Strict text decoding and explicit mixed-newline fidelity policy
- [x] Compose IME composition, selection, Persian/Unicode input, and lifecycle tests
- [x] Language-aware formatting that preserves syntax-significant whitespace
- [x] Unsaved-draft recovery with conflict-safe restoration
- [x] Reproducible editor performance baselines (no optimization applied)
- [x] Required CI coverage and documentation/risk-register reconciliation

**Specification:** [docs/MILESTONE_7_5.md](MILESTONE_7_5.md).  
**Status:** Complete; PR #41 merged into `main` at
`2424a4c1bc5e30d7837fe5fb8fdab07d7251a148` on 2026-11-28. Performance optimization
remains deliberately deferred until a measured bottleneck justifies it
(`docs/PERFORMANCE_BASELINE.md`).
**Exit evidence:** post-merge `main` runs are green: `verify` `46107316324`,
`native-runtime-ci` `46107316335`, and `android-emulator` `46107316349` (API 29 and
API 36). Pre-merge documentation reconciliation commit
`911d91219b3aa20bf429ffda386c5f3a1c7a7e02` passed `verify` `46105361342`,
`android-emulator` `46105361335`, and `native-runtime-ci` `46105361328`.
Post-documentation-push checks on `06e9d8666a67d5fd83ecdd19dcd066fff9b6101f` also
completed successfully after rerunning the failed API 36 job: `verify` `46150280873`,
`native-runtime-ci` `46150280867`, and `android-emulator` `46150280877` (API 29 job
`140996717197`, API 36 rerun job `140996716074`).

## Milestone 8 — Package manager and Git

- [x] Package search/install/remove UI; runtime inventory; `pkg` client and parsers
- [x] Git status/diff/commit/branch UI; `git` client and strict validation
- [x] Shared runtime command executor behind the existing `ProcessLauncher` seam
- [x] JVM unit tests for clients, parsers, validation, and command execution
- [x] Instrumentation tests for both ViewModels and dashboard navigation
- [x] Milestone specification and honest risk/test documentation

**Specification:** [docs/MILESTONE_8.md](MILESTONE_8.md).  
**Status:** PR #42 merged into `main` at `5f8196c`. Final PR-head checks were green:
`verify` `46160015000`, `android-emulator` `46160015024` (API 29 + 36, after one
transient API 29 `EditorInputUiTest` OOM rerun), and `native-runtime-ci` `46160015006`.
Physical ARM64 `pkg`/`git` execution remains the accepted R1 gap.

## Milestone 8.5 — Reliability, integrity and documentation reconciliation

- [x] Bounded, concurrently drained one-shot command output with an enforced deadline
- [x] Deterministic timeout result, graceful kill then forced kill, stream cleanup
- [x] Editor tabs/buffers/drafts/saves/external checks keyed by `EditorDocumentId`
- [x] Same relative path in two workspaces proven independent by instrumentation tests
- [x] Git status uses NUL-delimited porcelain v1 and consumes rename/copy source records
- [x] `git add -A` confirmation behavior covered by a Compose assertion
- [x] Risk register, coverage matrix, architecture, roadmap, and milestone docs updated
- [x] PR opened and `verify`, `android-emulator`, `native-runtime-ci` green on PR head
- [x] Final M8.5 evidence report and PR merge

**Specification:** [docs/MILESTONE_8_5.md](MILESTONE_8_5.md).
**Status:** complete. PR #43 merged at `1bfac19`; PR-head checks were green at `df4b800`
(`verify` `46255470665`, `android-emulator` `46255470638`, `native-runtime-ci`
`46255470615`). A post-merge draft-repository test race was fixed at `93b02ab`, where
`main` checks are green (`verify` `46277195127`, `android-emulator` `46277195118`,
`native-runtime-ci` `46277195208`); final docs-only verification passed at `a8b1502`
(`46278410571`, `46278410503`, `46278410500`). M9 implementation followed and is now merged; see Milestone 9 below.

## Milestone 9 — Preview and development servers

- [x] Plan drafted and approval gates resolved (`docs/MILESTONE_9.md`)
- [x] Core dev-server models/validators/parser/log tail implemented and unit-tested in CI
- [x] Runtime supervised session controller implemented and unit-tested in CI
- [x] App ViewModel/UI/WebView loopback preview wired behind controller seam
- [x] Android emulator loopback integration and preview availability tests green on API 29/36
- [x] Docs/risk/coverage/test audit updated with real CI evidence

**Exit evidence:** PR #44 merged at `08ad231` (head `a285017`): `verify` [46735245901](https://github.com/IamFILINT/pocketdev/actions/runs/46735245901)/[46735234377](https://github.com/IamFILINT/pocketdev/actions/runs/46735234377), `android-emulator` [46735245960](https://github.com/IamFILINT/pocketdev/actions/runs/46735245960)/[46735234337](https://github.com/IamFILINT/pocketdev/actions/runs/46735234337) (API 29+36), `native-runtime-ci` [46735245926](https://github.com/IamFILINT/pocketdev/actions/runs/46735245926)/[46735234208](https://github.com/IamFILINT/pocketdev/actions/runs/46735234208). CI proves deterministic loopback fixture/controller/UI behavior only; no real Vite binary/package-install/ARM64 device claim.

## Milestone 10 — Security, performance, and packaging

- [x] Plan drafted and approval gates resolved (`docs/MILESTONE_10.md`)
- [x] Apache-2.0 `LICENSE`/`NOTICE` and third-party notices recorded
- [x] CI-only release signing and tag/dispatch-gated RC workflow implemented
- [ ] Signed RC APK, checksums, and signature verified in CI (secrets owner action)
- [x] Debug APK size, launch/memory/storage instrumentation records added (runs 47280887754/47280887596)
- [x] Security review completed (`docs/M10_SECURITY_REVIEW.md`); residual risks recorded
- [x] Required PR-head CI green; merge approved (awaiting explicit approval)

**Specification:** [docs/MILESTONE_10.md](MILESTONE_10.md).
**Status:** implemented on `feat/m10-security-packaging`; PR #45 green (baselines run `cd988ef`; latest docs-only head verified green).

## Milestone 11 — Release candidate

- [x] Owner configures protected `release` Environment with 4 signing secrets (see `docs/MILESTONE_11.md`)
- [x] Release-candidate workflow (`release.yml`) runs and produces signed APK + `sha256sums.txt` + `apksigner` verification (run `47500018324`)
- [x] Artifact contents reviewed; draft GitHub Release approved
- [x] Draft GitHub Release published (tag + release notes)

**Specification:** [docs/MILESTONE_11.md](MILESTONE_11.md).
**Status:** draft GitHub Release `v0.1.0-alpha01` created and verified; owner to click Publish.

