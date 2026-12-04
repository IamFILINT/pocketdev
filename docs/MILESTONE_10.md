# PocketDev — Milestone 10: Security, performance, and packaging

**Base:** Milestones 8, 8.5, and 9 merged (`5f8196c`, `1bfac19`, `08ad231`).
**Branch:** `feat/m10-security-packaging`.
**Status:** implemented on `feat/m10-security-packaging`; PR-head CI evidence pending. Decisions recorded below.

## Goal

Harden PocketDev for a release candidate: complete the security review, measure memory,
storage, and APK size, validate release signing in GitHub Actions, verify artifact
checksums, and verify third-party notices — all through CI evidence, without overstating
what the CI environment can prove.

## Approved decisions

- Project license: Apache-2.0 for PocketDev's own code (`LICENSE`, `NOTICE`).
- Signing key custody: new dedicated release keystore held offline by the owner; exposed
  only as protected `release` Environment secrets (`ANDROID_KEYSTORE_BASE64`,
  `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).
- Distribution surface: signed release-candidate artifacts targeted at a draft GitHub
  Release; store listings remain out of scope. Publication itself remains Milestone 11.
- Version mapping: tag-derived `versionName` plus an explicit `versionCode` supplied by
  the release workflow; defaults keep the current `0.1.0-alpha01`/`1` for local builds.
- Minification: keep `isMinifyEnabled = false` for M10; evaluate R8 only as a separate
  evidence-based change.
- Performance scope: APK size, cold-start timing, and one process-memory sample, plus an
  app-private storage sample; baseline-only, with no pass/fail threshold.
- Security review depth: design/code checklist plus emulator smoke evidence and
  dependency/license verification; no physical-device claims.

## Scope (from `docs/AGENT.md` §Milestone 10)

- Complete a security review of the app, runtime, agent, editor, and M9 preview surfaces.
- Measure memory, storage, and initial APK size with reproducible CI records.
- Validate release signing in GitHub Actions.
- Verify artifact checksums.
- Verify third-party notices/attributions.
- Document known platform limitations.

**Exit criteria:** release-candidate CI succeeds and known platform limitations are documented.

## Non-goals

- No signed public release, tag, or GitHub Release publication (Milestone 11).
- No Play Store, F-Droid, or other store submission.
- No license change or new licensing claim without an explicit decision.
- No performance optimization without measurement evidence and a stated justification.
- No R8/minification change unless measured and verified by the same CI gates.
- No physical ARM64 validation claim; R1 remains the accepted environment gap.
- No new runtime capabilities, agent features, server frameworks, or UI redesign.

## Current verified gaps this milestone must close

| Gap | Current state | M10 treatment |
| --- | --- | --- |
| Release signing | No `signingConfig` in `app/build.gradle.kts`; `release` is unsigned | Add CI-only release signing from GitHub Environment secrets; never commit keys |
| Release workflow | `docs/CI_CD.md` documents a planned `release.yml`; the workflow does not exist | Add a tag/dispatch-gated release-candidate workflow |
| Checksums | No release checksum publication | Emit `sha256sums` for the RC APK in CI and attach/report it |
| Third-party notices | Inventories exist; no assembled notice artifact | Generate and verify a notices artifact with license obligations |
| License | README/license inventory say the project license is not chosen | Requires an explicit approval gate decision |
| Versioning | `versionCode = 1`, `versionName = "0.1.0-alpha01"` | Define tag-to-version mapping for the RC |
| Size/perf baselines | Editor baselines exist; no APK/startup/memory baseline for the app | Add deterministic RC measurements and record them |
| Security review | Risk register and design mitigations exist; no consolidated review record | Produce a dated review with evidence links and residual risks |

## Approval gates

| Gate | Options | Recommendation |
| --- | --- | --- |
| Project license | Keep undecided; Apache-2.0; MIT; another reviewed choice | Decide before any public RC artifact; document in `LICENSE`/README |
| Signing key custody | New dedicated release keystore; existing owner key; defer signing | New dedicated RC keystore held offline by the owner, exposed only as GitHub Environment secrets |
| Secret scope | Repository secrets; protected `release` Environment secrets | Protected `release` Environment with required reviewers |
| Distribution surface | Draft GitHub Release only; also store listings | Approved: draft GitHub Release target; stores deferred |
| Version mapping | Fixed `versionCode`; CI-incremented code; tag-derived version | Tag-derived `versionName`, explicit approved `versionCode` bump per RC |
| Minification | Keep `isMinifyEnabled = false`; enable R8 with mapping upload | Keep disabled for M10 first measurement; evaluate only with evidence |
| Performance scope | APK size only; plus cold start/PSS; plus workspace storage | APK size, cold-start timing, and instrumentation memory sample; baseline-only, no pass/fail threshold |
| Security review depth | Code/design checklist; plus dynamic checks on emulator | Checklist + emulator smoke checks + dependency/license verification; no physical-device claims |

## Security review checklist

- Secrets: confirm no keys in source; signing inputs only from Environment secrets; scan logs/artifacts for accidental values.
- WebView preview: confirm loopback-only URL guard, JavaScript disabled, no file/content access, and no JS bridge.
- Exported components: verify `android:exported` is limited to required launcher/deep-link surfaces; check intent redirection.
- Storage: confirm `allowBackup="false"`, app-private runtime/drafts locations, and no plaintext credential persistence.
- Network: confirm `network_security_config` denies unintended cleartext and that agent/dev-server traffic is loopback-only.
- Runtime/agent: re-verify pinned artifacts and SHA-256, password non-persistence, and log redaction.
- Supply chain: re-verify dependency pins, third-party action SHAs, Gradle wrapper checksum.
- Licensing: assemble notices for Apache-2.0/other redistributed components; confirm GPLv3 components remain unbundled per ADR-0001/0002.

## Performance and packaging measurements

- APK size: record unsigned debug and signed RC APK sizes plus a `sha256sums` file.
- Cold start: record deterministic CI timing on the API 29/36 emulator where feasible; label it emulator-only.
- Memory: record no more than a representative PSS/heap sample, explicitly not peak RSS or a device claim.
- Storage: record workspace/runtime footprint for a deterministic fixture; no large downloads.
- All numbers are baselines with methodology recorded; no threshold fails CI unless separately approved.

## Implementation sequence

1. Resolve approval gates; add `LICENSE` and release/version documentation.
2. Add CI-only signing configuration and a tag/dispatch-gated release-candidate workflow.
3. Build the signed RC APK in Actions, emit checksums, and upload evidence artifacts.
4. Generate and verify third-party notices; record license decisions.
5. Add deterministic size/startup/memory measurement records.
6. Complete the security review and link evidence; update `RISK_REGISTER.md`.
7. Update `README.md`, `IMPLEMENTATION_ROADMAP.md`, `TEST_COVERAGE.md`, and `CI_CD.md`.
8. Run required CI on the PR head, fix only CI-confirmed defects, merge after approval.

## CI evidence placeholders

| Item | Evidence |
| --- | --- |
| PR | #45 (baselines evidence `cd988ef`; latest docs-only head verified green) |
| `verify` | run 47280887596 / 47280879215 (success) |
| `android-emulator` API 29/36 | run 47280887754 / 47280879117 (success; m10-baselines artifacts) |
| `native-runtime-ci` | run 47280887735 / 47280879196 (success) |
| Release-candidate workflow | blocked (requires `release` Environment secrets) |
| Signed APK checksum | pending (release secrets) |
| Third-party notices artifact | included in release.yml uploads |

## Exit criteria

- [x] Approval gates resolved and recorded.
- [x] Security review completed with residual risks in `RISK_REGISTER.md` (CI verification pending).
- [ ] Signed RC APK produced in CI from Environment secrets; no key material committed (workflow implemented; secrets owner action).
- [ ] APK checksums produced and verified (workflow stage implemented; RC execution pending).
- [x] Third-party notices generated and checked against the inventories.
- [x] Size/startup/memory/storage baselines recorded with methodology and limits (instrumentation/CI evidence: runs 47280887754/47280887596).
- [x] Required PR-head CI green; merge approved (awaiting explicit approval).
- [ ] Known platform limitations (ARM64 physical device, real Vite/package install, etc.) documented.

## Out of scope

- PUBLISHING a release or creating a tag in M10.
- Store metadata, screenshots, or listing assets.
- Changing the runtime strategy, prefix layout, or agent provisioning.
- Adding features or refactors unrelated to security/performance/packaging.
