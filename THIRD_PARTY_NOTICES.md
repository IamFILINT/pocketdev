# PocketDev — Third-Party Notices

PocketDev's own code is licensed under the Apache License, Version 2.0 (`LICENSE`).
This file records third-party components, their licenses, and whether they are
redistributed in the APK. It is an engineering inventory, not legal advice.

> Verify every item against the exact pinned version before publishing a release
> artifact. Keep `docs/LICENSE_INVENTORY.md` and `docs/DEPENDENCY_INVENTORY.md` in
> sync when pins change.

## Redistributed in the APK

| Component | Version | License | Obligation |
| --- | --- | --- | --- |
| AndroidX / Jetpack (core, lifecycle, activity, navigation, Compose, Material 3) | See `gradle/libs.versions.toml` | Apache-2.0 | Include this notice and the Apache-2.0 license with release artifacts |
| Kotlin standard library and coroutines (`kotlinx-coroutines-core`) | See pins | Apache-2.0 | Include notice/license |
| PocketDev in-house code (`:core`, `:runtime`, `:app`) | repository revision | Apache-2.0 | Include `LICENSE` and `NOTICE` |

## Downloaded at first run (not bundled in the APK)

| Component | Pin | License | Notes |
| --- | --- | --- | --- |
| Termux bootstrap archive | `BootstrapPins` | Per-package licenses; see `docs/TERMUX_AUDIT.md` | Downloaded and SHA-256 verified; never redistributed by PocketDev |
| `termux-exec` (`libtermux-exec.so`) | Pinned bootstrap | Apache-2.0 (verify at pin) | Loaded from the downloaded bootstrap via `LD_PRELOAD` |
| OpenCode Bionic | `v2.3.2` (211,486,984 B, SHA-256 pinned) | MIT | Downloaded and SHA-256 verified; never bundled; minimum API 29 |

## Build and test only (not redistributed)

| Component | License | Notes |
| --- | --- | --- |
| Gradle wrapper and Android Gradle Plugin | Apache-2.0 | Build-time only |
| JUnit 4 | Eclipse Public License 1.0 | Unit tests only; excluded from APK |
| AndroidX Compose UI test / AndroidX Test | Apache-2.0 | Instrumentation tests only; excluded from release APK |
| GitHub Actions used by CI | Per-action licenses | Pinned to full commit SHAs in `.github/workflows/` |

## Excluded copyleft components

Per ADR-0001 and ADR-0002, GPLv3-only Termux application/shared components are not
copied into PocketDev. Only individually licensed pieces proven necessary are used.
See `docs/LICENSE_INVENTORY.md` for the current audit.
