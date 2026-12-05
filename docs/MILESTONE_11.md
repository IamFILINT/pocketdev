# Milestone 11 — Release-candidate setup and runbook

This file is the handoff for owner setup and agent execution of the release
candidate. It was originally written before signing secrets existed; the setup
section remains as the record of what was configured.

## Status

- Owner configured the protected `release` Environment with all four required
  secrets on 2026-12-05.
- Signed release candidate built in CI and verified: runs `47500018324` (manual dispatch)
  and `47505344865` (tag `v0.1.0-alpha01`), both success.
- Draft GitHub Release created: `v0.1.0-alpha01` with all seven assets uploaded.
  Owner must click Publish in the browser to make it visible.
- Do **not** build the APK on the phone or any local machine. CI is the build and
  verification environment for this milestone.

## Verified evidence

Run `47500018324` (workflow_dispatch, `main`, 2026-12-05), all jobs success:

| Evidence | Value |
| --- | --- |
| Signed APK | `app-release.apk`, 28,523,613 bytes (27.2 MB) |
| SHA-256 | `2cc0df02f406db099432b9385ac07d12f952ae1cccf66434eda313e17d5f7794` |
| Signature scheme | V2 |
| Certificate DN | `CN=PocketDev Release, OU=Release, O=PocketDev, C=IR` |
| Certificate SHA-256 | `66798da9efda4a107747f7ad1658e03218d8b87c84b372abb189efbcb6e7264f` |
| Certificate SHA-1 | `c4a33b6cfe9c3c9b86cab11d248b290b95bbc434` |
| Local re-verification | `sha256sum -c sha256sums.txt` → OK |

Artifact `pocketdev-release-candidate` contains the APK, `sha256sums.txt`,
`apksigner.txt`, `apk-size.txt`, `THIRD_PARTY_NOTICES.md`, `NOTICE`, `LICENSE`.

## Current state

- Milestone 10 is merged on `main` at `19097ad`.
- `.github/workflows/release.yml` builds a signed release APK in GitHub Actions,
  verifies it with `apksigner`, writes `sha256sums.txt`, records APK size, and
  uploads the APK plus `LICENSE`, `NOTICE`, and `THIRD_PARTY_NOTICES.md`.
- The job uses `environment: release` and **fails closed** if secrets are absent,
  which is how it behaved before the secrets were configured.

## One-time owner setup

### 1. Create a dedicated release keystore

Do this on a computer that already has a JDK (`keytool`). Do not use a personal
or Play Store signing key.

```sh
keytool -genkeypair -v \
  -keystore pocketdev-release.jks \
  -storetype JKS \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -alias pocketdev
```

Record the **store password**, **alias**, and **key password**. Back up the
`.jks` file and passwords somewhere private and durable, outside this repository.
If this key is lost, future updates cannot be signed with the same app identity.

### 2. Base64-encode the keystore

Linux:

```sh
base64 -w0 pocketdev-release.jks > pocketdev-release.jks.b64
```

macOS:

```sh
base64 < pocketdev-release.jks | tr -d '\n' > pocketdev-release.jks.b64
```

The encoded file and the original `.jks` are both secret material. Never commit
either one.

### 3. Create the protected `release` Environment

GitHub UI: repository **Settings → Environments → New environment**, name it
exactly `release`. Optional hardening: require reviewers and restrict deployment
branches/tags to `main` and `v*`.

Equivalent CLI:

```sh
gh api -X PUT /repos/IamFILINT/pocketdev/environments/release -f wait_timer=0
```

### 4. Add exactly these four Environment secrets

Add them under **Settings → Environments → release → Environment secrets**, not
as plain repository secrets:

| Secret name | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Contents of `pocketdev-release.jks.b64` |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore store password |
| `ANDROID_KEY_ALIAS` | `pocketdev` (or the alias actually used) |
| `ANDROID_KEY_PASSWORD` | Key password |

CLI equivalent, run from the directory containing the encoded file:

```sh
gh secret set ANDROID_KEYSTORE_BASE64 \
  --repo IamFILINT/pocketdev --env release \
  --body-file pocketdev-release.jks.b64

# Prefer --body-file or stdin for passwords too; literal --body values can end
# up in shell history.
gh secret set ANDROID_KEYSTORE_PASSWORD --repo IamFILINT/pocketdev --env release
gh secret set ANDROID_KEY_ALIAS --repo IamFILINT/pocketdev --env release --body 'pocketdev'
gh secret set ANDROID_KEY_PASSWORD --repo IamFILINT/pocketdev --env release
```

Verify names only (never print values):

```sh
gh secret list --repo IamFILINT/pocketdev --env release
```

Optional: set repository variable `POCKETDEV_VERSION_CODE` if a default other
than `1` is wanted.

## Run the release candidate in CI

Choose **one** trigger after the four secrets exist.

### Option A: manual dispatch (no tag)

```sh
gh workflow run release-candidate \
  --repo IamFILINT/pocketdev \
  --field version_name=0.1.0-alpha01 \
  --field version_code=1

gh run list --repo IamFILINT/pocketdev --workflow release.yml --limit 1
gh run watch <run-id> --repo IamFILINT/pocketdev
```

### Option B: tag trigger

Use this only when the tag name is approved; it determines `versionName`.

```sh
git tag v0.1.0-alpha01 19097ad
git push origin v0.1.0-alpha01
```

A tag push is not the same as publishing a GitHub Release. Draft Release
publication still needs separate approval.

## Verify the result

Expected artifact: `pocketdev-release-candidate`, containing:

- release APK
- `sha256sums.txt`
- `apksigner.txt`
- `apk-size.txt`
- `THIRD_PARTY_NOTICES.md`, `NOTICE`, `LICENSE`

Download and check:

```sh
gh run download <run-id> --repo IamFILINT/pocketdev \
  -n pocketdev-release-candidate -D /tmp/pocketdev-rc

cd /tmp/pocketdev-rc
sha256sum -c sha256sums.txt
cat apksigner.txt apk-size.txt
```

CI already runs `apksigner verify --print-certs`; `apksigner.txt` is the stored
evidence. Do not install Android build-tools locally just to repeat that check.

## What remains (next owner action)

Draft GitHub Release publication. Everything up to and including the signed,
verified APK is complete. To finish the milestone, the owner approves the exact
tag and release notes; the agent then creates and uploads the draft Release.
No new workflow is required — the already-verified artifact can be attached.

## Troubleshooting

- `ANDROID_KEYSTORE_BASE64 is not set`: the Environment name is not exactly
  `release`, or the secret was added at repository level instead of Environment
  level.
- Missing password/alias error: one of the other three Environment secrets is
  absent or empty.
- Keystore decode/signature failure: the base64 contains line wrapping, wrong
  file contents, or the alias/password does not match the keystore.
- Workflow waits for approval: the Environment has required reviewers; approve
  the deployment in the Actions run.

## Safety boundaries

- Never commit keystores, base64 keystores, passwords, or printed secret values.
- Never weaken the workflow's missing-secret checks to make a run pass.
- Keep publication (tag plus draft GitHub Release plus release notes) explicitly
  approved; building an RC artifact does not authorize publication.
