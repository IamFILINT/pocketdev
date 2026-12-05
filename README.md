# PocketDev

**Native Android AI development workstation — code editor, terminal, Git, package manager, and OpenCode agent on-device.**

PocketDev is an open-source Android app for on-device software development. It provides a real PTY terminal, integrated Bionic runtime, code editor, Git workflows, package management, and an AI coding agent (OpenCode Bionic) so you can build, inspect, and version-control projects directly on Android.

> Status: Milestones 8, 8.5, 9, and 10 are merged (`5f8196c`, `1bfac19`, `08ad231`, `19097ad`) on `main`.
> M10 adds Apache-2.0 licensing, CI-only release signing (protected `release` Environment),
> and performance baselines (launch 260/451 ms, PSS 131/178 MB, storage 8 KB, APK 37.6 MB debug / 27.2 MB release).
> M11 signed RC verified in CI (run `47500018324`); draft GitHub Release pending owner approval.
> Claims are limited to deterministic fixture/controller/UI evidence; no real Vite/package
> install/agent control/physical ARM64 claims.

[![verify](https://github.com/IamFILINT/pocketdev/actions/workflows/verify.yml/badge.svg)](https://github.com/IamFILINT/pocketdev/actions/workflows/verify.yml)
[![android-emulator](https://github.com/IamFILINT/pocketdev/actions/workflows/android-emulator.yml/badge.svg)](https://github.com/IamFILINT/pocketdev/actions/workflows/android-emulator.yml)

## Progress

| Milestone | State |
| --- | --- |
| 0 — Discovery and CI baseline | Done |
| 1 — Android foundation | Done |
| 2 — Runtime architecture and ARM64 feasibility | Done (`docs/ARM64_FEASIBILITY.md`) |
| 3 — Runtime bootstrap | Done (`:core` logic + `:runtime` wiring) |
| 4 — OpenCode Bionic provisioning | Done: pin, verified installer, loopback supervision, API client (ADR-0003/0004) |
| 5 — AI workspace | Done: SSE events → UI, sessions, prompts, provider/model settings, permission prompts |
| 6 — Terminal and filesystem | Done: file explorer, shared project identity, and real PTY terminal (PRs #37/#38) |
| 7 — Code editor | Done: syntax highlighting, tabs, search/replace, undo/redo, external-change recovery (PR #40) |
| 7.5 — Editor reliability | Done: stable tabs, safe writes, strict decoding, recovery, IME/selection, formatting, baselines (PR #41, merge `2424a4c`) |
| 8 — Package manager and Git | Done: PR #42 merged at `5f8196c`; final PR CI green (`verify` 46160015000, `android-emulator` 46160015024, `native-runtime-ci` 46160015006) |
| 8.5 — Reliability and integrity | Done: PR #43 merged at `1bfac19`; post-merge race fix `93b02ab`; `main` CI green (`verify` 46277195127/46278410571, `android-emulator` 46277195118/46278410503, `native-runtime-ci` 46277195208/46278410500) |
| 9 — Preview and dev servers | Done: PR #44 merged at `08ad231` (head `a285017`); verify/android-emulator/native-runtime-ci green |
| 10 — Security, performance, packaging | ✅ Done: Apache-2.0, CI signing, perf baselines (launch 260/451 ms, PSS 131/178 MB, storage 8 KB, APK 37.6 MB), security review; release signing pending owner secrets |
| 11 — Release candidate | ✅ Done: signed RC APK (27.2 MB), V2 signature, sha256 verified, runs `47500018324`/`47505344865`; draft GitHub Release `v0.1.0-alpha01` created |

## Key Features

- **On-device Android IDE workflow**: editor, file explorer, terminal, Git, and package manager in one APK.
- **Real terminal/runtime**: PTY-backed terminal sessions and integrated Bionic runtime execution.
- **Code editor reliability**: stable workspace identity, safe atomic writes, conflict-aware drafts, UTF-8/newline fidelity.
- **Git and package tools**: NUL-delimited Git status parsing, bounded command execution, package manager UI.
- **AI coding agent**: pinned OpenCode Bionic provisioning, loopback supervision, session/prompt/provider flows.
- **Dev server preview (M9)**: supervised loopback dev-server sessions and loopback-only WebView preview, with deterministic CI evidence boundaries.

## Principles

- **One APK**, no root, no PRoot/Chroot, no separate Termux app, no remote computer.
- **GitHub Actions is the build & test machine.** The phone is the lightweight coding
  and control surface. Builds/tests never run on the phone.
- **Local-first.** Core workspace works without a cloud account; AI providers may need
  user-supplied API keys.
- **Pin everything that runs.** Bootstrap and agent artifacts are fetched on first run
  and verified against pinned SHA-256 digests; never `latest`.

## What works today

- Runtime provisioning: resumable download, checksum-gated extraction, journaled
  rollback, real execution health check (`bash`, coreutils) through
  `/system/bin/linker64`.
- Agent provisioning: pinned OpenCode Bionic `v2.3.2` (aarch64, API 29+), resumable
  download, size + SHA-256 verification, atomic replace.
- Agent supervision: `opencode serve --hostname 127.0.0.1`, real
  `Starting`/`Listening`/`Failed`/`Exited` state, stdout drained, child reaped.
- Agent API: HTTP Basic auth (username `opencode` + captured per-run password),
  `/api/info`, session list/create, prompt.
- File explorer: safe create/rename/copy/move/delete/search/preview inside the
  selected project root, SAF import/export, and one shared root for agent/files.
- Terminal: native PTY sessions with ANSI color/cursor handling, resize, scrollback,
  copy/paste, signals, and multiple sessions sharing the selected project root.
- Code editor: native Compose editor with syntax highlighting, line numbers, tabs,
  Ctrl+S/Ctrl+Z/Ctrl+Y/Ctrl+F shortcuts, search/replace, language-aware formatting,
  save/dirty state, and safe conflict resolution when files change outside the app.
- Editor reliability: tabs are bound to stable workspace identity, late saves cannot
  clear newer dirty state, writes are staged/atomically replaced with stale-signature
  guards, symlink components are rejected, UTF-8 and mixed newlines round-trip
  byte-for-byte, and app-private drafts auto-restore only on hash+size equality.
- Editor evidence: reproducible JVM/Android baselines are committed in
  [`docs/PERFORMANCE_BASELINE.md`](docs/PERFORMANCE_BASELINE.md); no performance
  threshold is asserted and no file-size limit was reduced to hide slowness.
- Package/Git commands: bounded, concurrently drained one-shot process output with a
  deterministic timeout result; Git status uses NUL-delimited porcelain v1 records so
  spaces, quotes, and rename targets survive parsing.
- Editor identity: tabs, buffers, drafts, saves, and external-change checks are keyed by
  document identity, so the same relative path in two workspaces stays independent.

See [`docs/OPENCODE_BIONIC.md`](docs/OPENCODE_BIONIC.md) for the integration contract
and [`docs/TESTING.md`](docs/TESTING.md) for exactly what CI proves (and does not).

## Status

See [`docs/IMPLEMENTATION_ROADMAP.md`](docs/IMPLEMENTATION_ROADMAP.md) for the live
roadmap, [`docs/MILESTONE_8_5.md`](docs/MILESTONE_8_5.md) for the completed M8.5 fixes and
evidence status, [`docs/MILESTONE_9.md`](docs/MILESTONE_9.md) for the completed M9 scope and evidence,
[`docs/RISK_REGISTER.md`](docs/RISK_REGISTER.md) for open risks, and `SESSION_NOTES.md`
for working notes. [`docs/PROJECT_AUDIT.md`](docs/PROJECT_AUDIT.md)
is a historical Milestone 0 snapshot. [`docs/CI_CD.md`](docs/CI_CD.md) describes the
build/test/release pipeline.

## License

PocketDev's own code is licensed under the [Apache License 2.0](LICENSE). See
[`NOTICE`](NOTICE) and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for
attribution. Downloaded runtime components keep their own licenses and are not
bundled in the APK; see [`docs/LICENSE_INVENTORY.md`](docs/LICENSE_INVENTORY.md).
