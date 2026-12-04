# PocketDev — Milestone 10 Security Review

**Date:** 2026-12-04
**Scope:** app, runtime, core, agent provisioning, editor, filesystem, terminal, M9 dev-server preview, CI/release packaging.
**Method:** source/manifest/config inspection, existing risk-register cross-check, and CI evidence. No physical ARM64 device was used; R1 remains the accepted environment gap.

## Summary

No Critical or High defect was found in the reviewed surfaces. Two defense-in-depth
hardening changes were applied during this review: explicit WebView file/content access
denial plus mixed-content blocking, and an explicit cleartext-deny base network config.
Release signing is implemented but its CI evidence depends on the protected `release`
Environment secrets being configured by the owner; that is an open operational item, not
a code finding.

## Findings

| # | Area | Finding | Severity | Status |
| --- | --- | --- | --- | --- |
| S1 | Secrets at rest | Provider API keys are AES/GCM encrypted with an Android Keystore key and randomized IV; no plaintext preference is written | High if broken | Mitigated — `KeystoreApiKeyStore` |
| S2 | Secret exposure | Agent config embeds only the `{env:POCKETDEV_API_KEY}` placeholder; `RuntimeLaunchPlan.toString()` prints environment key names, not values | High if broken | Mitigated — `RuntimeAgentConfig`, `RuntimeLaunchPlan` |
| S3 | Logs | Dev-server output uses bounded redaction before display/tail retention | Medium | Mitigated — `SecretRedaction`, `BoundedLogTail` |
| S4 | WebView preview | Preview accepts only validated loopback URLs; JavaScript, DOM storage, file access, content access, and mixed content are disabled; navigation outside loopback is blocked | High if broken | Mitigated and hardened in M10 — `DevServerScreen`, `DevServerUrlValidator` |
| S5 | Cleartext network | Base config denies cleartext; exceptions are limited to `127.0.0.1`, `localhost`, and `::1` | Medium | Mitigated and made explicit in M10 — `network_security_config.xml` |
| S6 | Backup | Android backup is disabled, keeping Keystore-wrapped secrets and drafts off backup transports | Medium | Mitigated — `android:allowBackup="false"` |
| S7 | Exported components | Only the launcher `MainActivity` is exported; no other activities, services, receivers, or providers are declared | Medium | Accept — verify on manifest changes |
| S8 | JSON injection | Model/provider identifiers used in agent config JSON are restricted to `[A-Za-z0-9._/-]` with a 128-character cap | Medium | Mitigated — `AgentModelSelection` |
| S9 | Command construction | Dev-server commands are validated argv lists with no shell interpolation; workspace-root containment is enforced | High if broken | Mitigated — M9 validator/tests |
| S10 | Supply chain | Gradle wrapper checksum, pinned CI action SHAs, and pinned runtime artifact SHA-256 digests are in use | High if broken | Mitigated — wrapper/CI/pins |
| S11 | Release signing | CI signing exists, but the protected `release` Environment secrets are not yet configured by the owner | High until configured | Open — operational action |
| S12 | Third-party notices | Apache-2.0 selected for PocketDev code; notices and license inventory updated; GPLv3-only components remain excluded | Medium | Mitigated — `LICENSE`, `NOTICE`, `THIRD_PARTY_NOTICES.md` |
| S13 | Vulnerability scanning | No automated dependency-CVE scanner is configured; review relies on pinned versions and manual pin review | Low | Open — documented limitation |

## Permission and component review

- Permissions: `android.permission.INTERNET` only.
- Components: one exported `MainActivity` (launcher intent filter); no services, receivers, or providers.
- Network: cleartext denied by base config; loopback exceptions only.
- WebView: no JavaScript bridge, JS disabled, `allowFileAccess = false`, `allowContentAccess = false`, mixed content denied, loopback-only navigation.

## License and notices verification

- PocketDev code: Apache-2.0 (`LICENSE`), attribution in `NOTICE`.
- Redistributed dependencies: AndroidX/Jetpack, Kotlin, coroutines — Apache-2.0 notices recorded.
- Downloaded runtime artifacts: Termux bootstrap, `termux-exec`, OpenCode Bionic — not bundled; pin/license notes in `THIRD_PARTY_NOTICES.md` and `docs/LICENSE_INVENTORY.md`.
- GPLv3-only Termux application/shared components remain excluded per ADR-0001/ADR-0002.

## Residual risks and follow-ups

- R1: no physical ARM64 validation; all runtime claims remain CI/x86_64-scoped.
- R34: WebView and process-lifetime behavior can vary by device/OS.
- S11: configure `release` Environment protection and the four signing secrets before relying on the release-candidate workflow.
- S13: consider a pinned dependency-vulnerability scan in a later milestone; not added here to avoid an unreviewed dependency/network change.
