# M11 final step — Owner instructions: publish the draft GitHub Release

Read this file top to bottom. It is the exact, remaining owner action for
Milestone 11. Everything before this step is already done and verified.

If you are an agent helping the owner: your job is to collect the three owner
decisions in "Step 1", then execute "Step 2" exactly, then verify with "Step 3".
Do not improvise extra steps, do not publish a non-draft release, and do not
change any code.

## What is already done (do not redo)

- Protected `release` Environment exists with all four signing secrets.
- Signed release APK was built and verified in CI: run `47500018324`.
- APK: `app-release.apk`, 28,523,613 bytes (27.2 MB), V2 signature.
- SHA-256: `2cc0df02f406db099432b9385ac07d12f952ae1cccf66434eda313e17d5f7794`.
- `sha256sum -c sha256sums.txt` re-verified OK outside CI.
- Docs updated on `main`; all required CI green on `ef24220`.

## Step 1 — Owner must decide three things (nothing else)

Answer these three questions. Defaults are safe; you can just say "use the
defaults".

1. **Tag name.** Default: `v0.1.0-alpha01`.
   This becomes the git tag and the release version string. It must start with
   `v`. Once pushed, a tag should be treated as immutable.
2. **Draft, not public.** Default: **draft**.
   The release is created as a draft. Nobody sees it until you later click
   "Publish" yourself. Confirm you want a draft.
3. **Release notes.** Default: use the notes in "Appendix A" unchanged.
   If you want edits, provide the text. Notes must not claim physical-device,
   real Vite, real package-install, or Play Store verification.

No keystore, password, or secret is needed for this step. Do not paste any
secret into chat or into any file.

## Step 2 — Agent executes (after the three answers)

Run from the repository clone on `main` at `ef24220` or later.

### 2a. Create and push the tag

```sh
git fetch origin
git tag v0.1.0-alpha01 ef24220
git push origin v0.1.0-alpha01
```

Pushing a `v*` tag automatically triggers `.github/workflows/release.yml`,
which rebuilds and re-verifies the signed APK in CI. This is expected and is
the reproducibility check for the release.

### 2b. Wait for the tagged CI run and confirm success

```sh
gh run list --repo IamFILINT/pocketdev --workflow release.yml --limit 3
gh run watch <tagged-run-id> --repo IamFILINT/pocketdev --exit-status
```

Stop and report if the run fails. Do not retry by weakening any check.

### 2c. Download the freshly built artifact from that tagged run

```sh
gh run download <tagged-run-id> --repo IamFILINT/pocketdev \
  -n pocketdev-release-candidate -D /tmp/pocketdev-release
```

### 2d. Verify locally before attaching anything

```sh
cd /tmp/pocketdev-release
sha256sum -c sha256sums.txt
cat apksigner.txt apk-size.txt
```

`sha256sum -c` must print `OK`. The APK size and signing certificate should
match the values listed at the top of this file (a reproducible rebuild should
produce the same SHA-256; if it differs, stop and report the difference rather
than releasing).

### 2e. Create the draft release and upload the files

Write the approved notes to `/tmp/pocketdev-release-notes.md`, then:

```sh
cd /tmp/pocketdev-release
gh release create v0.1.0-alpha01 \
  --repo IamFILINT/pocketdev \
  --draft \
  --title "PocketDev v0.1.0-alpha01 (release candidate)" \
  --notes-file /tmp/pocketdev-release-notes.md \
  app/build/outputs/apk/release/app-release.apk \
  sha256sums.txt \
  apksigner.txt \
  apk-size.txt \
  THIRD_PARTY_NOTICES.md \
  NOTICE \
  LICENSE
```

`--draft` is mandatory. Do not use `--latest`, do not mark a prerelease/public
release, and do not publish.

## Step 3 — Verify and report back to the owner

```sh
gh release view v0.1.0-alpha01 --repo IamFILINT/pocketdev
```

Confirm and report:

- Release exists and **isDraft = true**.
- Tag is `v0.1.0-alpha01`.
- All seven files are attached (APK, checksums, apksigner, size, three
  notice/license files).
- The release URL, so the owner can open it.

Then tell the owner: "Draft release created at <url>. Open it, review the notes
and files, and click Publish release yourself when you are satisfied." The agent
does not click Publish.

## What the owner does at the very end (manual, in the browser)

1. Open the draft release URL.
2. Check the notes and download the APK if you want to inspect it.
3. Optionally install it on your own device to smoke-test before publishing
   (this is your choice; it is not a CI requirement).
4. Click **Publish release** only when you are happy. Until then it stays an
   invisible draft and can be edited or deleted safely.

## Boundaries

- Never commit or print secrets; none are needed here.
- Never publish a non-draft release without explicit owner instruction.
- Never skip the checksum verification in 2d.
- If the tagged rebuild's SHA-256 differs from `2cc0df02...`, stop and report;
  do not attach a mismatched artifact silently.
- Keep release notes within the evidenced claims (CI/emulator only).

## Appendix A — Default release notes

```markdown
PocketDev v0.1.0-alpha01 — first signed release candidate.

Native Android AI development workstation: code editor, PTY terminal, Git,
package manager, and OpenCode agent on-device.

## Included
- Milestones 0–10: Android foundation, Bionic runtime bootstrap, pinned
  OpenCode provisioning, AI workspace, terminal/filesystem, code editor,
  package manager and Git, loopback dev-server preview, security review and
  hardening, performance baselines, Apache-2.0 licensing and third-party notices.

## Verification (CI)
- Signed APK built and verified with apksigner (V2 signature) in GitHub Actions.
- SHA-256 checksum provided in sha256sums.txt.
- Automated checks green: verify, android-emulator (API 29 and API 36),
  native-runtime-ci.

## Known limitations
- Alpha quality; expect breaking changes.
- Evidence is from CI emulators and deterministic fixtures, not physical devices.
- Real Vite dev-server execution, package installation, and physical ARM64
  behavior are not yet claimed as verified.
- No automated dependency-CVE scanner is configured yet.

## Files
- app-release.apk — installable signed APK (27.2 MB)
- sha256sums.txt — checksum for the APK
- apksigner.txt — signature/certificate evidence
- apk-size.txt — APK size record
- THIRD_PARTY_NOTICES.md, NOTICE, LICENSE — licensing and attribution
```
