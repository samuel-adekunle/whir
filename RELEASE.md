# Releasing Whir

Releases are built, signed, and published from `samuel-dell`. Signing keys never enter GitHub Secrets or CI.

## One-time setup

1. `nix develop` then `bun install`.
2. `bun scripts/keys.ts` creates `~/.config/whir/keys/release.p12`, `fdroid-repo.p12`, and `passwords.env` (all `0600`). Commit the printed certificate fingerprints to `signing/apk-cert.sha256` and `signing/fdroid-repo-cert.sha256`.
3. **Back up `~/.config/whir/keys/` off-host and encrypted before the first publish.** Losing `release.p12` strands every installed copy; losing `fdroid-repo.p12` invalidates every repository fingerprint users have pinned.
4. Repo-local tag signing is already set in `.git/config`: `gpg.format=ssh`, `user.signingkey=~/.ssh/id_ed25519.pub`, `gpg.ssh.allowedSignersFile=signing/allowed_signers`.
5. `bunx wrangler whoami` must show the Cloudflare account that owns `samuel-adekunle.software`.

## Cut a release

1. Set `whir.version` in `gradle.properties` (`MAJOR.MINOR.PATCH`). `versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`.
2. Add a `## X.Y.Z` section to `CHANGELOG.md` and a `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` file (plain text, at most 500 characters).
3. Run the checks in the README and commit.
4. Create a signed annotated tag on that commit: `git tag -s vX.Y.Z -m "Whir X.Y.Z"`.
5. `bun scripts/release.ts --stage-only` to dry-run. It fails closed on any of these:
   - dirty working tree, tag not at `HEAD`, or an unverifiable tag signature
   - missing changelog entries
   - key material readable by group or others
   - unsigned APK failing `scripts/verify_apk.ts` (permission allowlist, exported components, baseline profiles, size budget)
   - a clean-clone rebuild whose unsigned APK differs by even one byte
   - a signer certificate that differs from `signing/apk-cert.sha256`, or a missing v2 or v3 signature
6. `bun scripts/release.ts` repeats the above, then in order: pushes `main` and the tag, creates the GitHub Release with exactly `whir-vX.Y.Z.apk` and `SHA256SUMS` (pre-release while major is `0`), pushes the `fdroid-repo` branch, and deploys `site/` to Cloudflare.
7. Verify on the phone: Droid-ify refresh shows the new version and installs it over the previous one.

## Layout produced by the script

- `release-staging/` (gitignored): signed APK, `SHA256SUMS`, release notes.
- `~/.local/share/whir/fdroid/`: git worktree of the orphan `fdroid-repo` branch with `config.yml` (passwords read from the environment), `metadata/`, `repo/`, and `archive/` (`archive_older: 3`).
- `site/public/index.html`, `qr.svg`, `fdroid/` (gitignored): rendered at release time.

## Rollback

F-Droid clients never downgrade. To withdraw a bad release, bump the patch version and publish a fix. Revert the `fdroid-repo` branch commit and redeploy to remove the bad APK from the index.
