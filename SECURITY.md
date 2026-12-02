# Security

## Signing key: disclosed, and what happens next

The Android signing key `keystore/rix.p12` (alias `rix`, password
`rix-signing-2026`) was committed to this public repository. It is in the git
history, and its password was written in the build files and in the release
notes of previous versions. Treat that key as **compromised**.

What that does and does not mean:

- Anyone can produce an APK signed with the same certificate
  (`SHA-256 DC:35:1A:F6:E1:FE:07:C1:C8:6C:D6:F4:E7:63:82:51:1C:FF:26:8C:3F:2E:68:E5:8D:96:2C:07:BC:EA:03:79`).
  A phone that has "install unknown apps" enabled and is persuaded to install
  such a file cannot tell it apart from an official build.
- It does **not** give access to a Google Play listing, to the repository, to
  the update channel, or to any user data. Play App Signing, if it is ever
  used, keeps its own key.
- Checksums published with a release only help if the user compares them; they
  are not a substitute for a key that was never published.

These releases do **not** carry a GitHub build-provenance attestation, so
`gh attestation verify` is not available for them. The checksum in the release
binds a file to the workflow's output only if the release page itself is
trusted. The signing certificate printed by `apksigner verify --print-certs` is
still useful as a change detector, but read it as "signed by a key in the
lineage", not as proof that only this project could have signed it.

### What the repository does now

1. The key is **not** in the working tree and is ignored by `.gitignore`
   (`keystore/`, `*.p12`, `*.jks`, `*.keystore`).
2. CI restores it at build time from the **secret** `RIX_KEYSTORE_B64`, and
   falls back to a repository *variable* of the same name only if the secret is
   absent. With neither set the build **fails**; it never falls back to the
   debug keystore, because an APK signed with a different key installs over
   nothing and breaks every future update.

   The fallback is a known, accepted exposure, and it is the one thing in this
   file that is a trade rather than a fix. The runner prints every step's
   `env:` block, and it masks a value only when that value is a registered
   secret -- so a run that takes the variable path writes the base64 of
   `rix.p12`, private key included, into its own job log. Run `41331524238` did
   exactly that. The repository is public, so that run and the log on its page
   are readable by anyone; the REST endpoint that downloads logs answers `403`
   without a token, which narrows the API route but not the page.

   It is tolerated because the key is already public: it was committed to this
   repository once, and the paragraph above is the admission. Printing it again
   does not disclose anything that was not already disclosed, and CI still has
   to sign with it for installed apps to keep updating. Removing the fallback
   only stopped the build. Every run that takes it emits a `::warning::` saying
   so, because the path should disappear with the rotation below.

   The variable itself is *not* anonymously readable: `GET
   /repos/.../actions/variables/RIX_KEYSTORE_B64` answers `401` without a token.
   The exposure is the log, not the storage.
3. A CI step refuses to build if any signing material is tracked in git.
4. Every build prints the APK's signing certificate with
   `apksigner verify --print-certs`, so a change of key is visible in the log.

Removing the file from the tip of the branch does not remove it from history.
History rewriting would break every clone and fork and cannot recall copies
that already exist, so it is not presented here as a fix.

### Rotation, completed in 1.0.9

A new key cannot sign an update for an installation that trusts the old one.
1.0.9 rotates from the disclosed key
(`DC:35:1A:…`, the ancestor) to a key generated offline and stored **only** as
the repository secret `RIX_KEYSTORE_B64`
(`F9:EF:5A:0B:CF:04:4E:92:81:FE:FC:16:6C:52:26:7E:20:E8:22:8D:4F:69:E1:B9:73:C0:BB:41:6B:AF:C6:86`).

The release workflow builds an APK Signature Scheme v3 lineage with
`apksigner rotate` and signs every APK with **both** signers:

- the old key signs v2, which is what Android 7.0–8.1 (API 24–32) verifies;
- the new key signs v3 and v3.1, with the lineage as proof of succession, which
  is what Android 9+ verifies.

The result is that an existing installation can update in place on every
supported Android version — no uninstall is required — while new devices are
anchored to the new key. `apksigner verify --print-certs` on a 1.0.9 APK prints
both certificates with their SDK ranges.

The old key is retained **only** as the secret `RIX_KEYSTORE_OLD_B64` for the
lineage. It must never be used for a new distribution channel. The lineage file
is regenerated inside the job from the two secrets, so it is never committed and
never has to be backed up separately: the two keys are the backup.

The password fallback in `app/build.gradle.kts` is still a literal. It is not a
secret on its own — both keys are protected by their secret storage — but it is
why the password must not be treated as a defence.

### The run logs that carry it

A workflow run's log can be deleted from the run's page ("Delete run"), and a
log whose step printed the key should be treated that way. Deleting it is not a
remedy: the value was already served, and anything can have copied it. It only
stops the copy that is easiest to find. A log left in place keeps handing the
key to the next person who greps for it.

## Reporting a problem

Open an issue for anything that is not itself a vulnerability. For a
vulnerability, use GitHub's private vulnerability reporting on this repository
(Security -> Report a vulnerability) rather than a public issue.

## Other keys

- GitHub tokens used for development are not part of this repository and must
  never be written into git config or tracked files.
- The Windows release has an optional Authenticode signing stage
  (`windows/scripts/sign-release.ps1`), driven entirely from repository secrets
  and the repository variable `RIX_SIGNING_ENABLED`. It only ever signs with a
  real certificate — a store thumbprint, a PFX supplied as a base64 secret, or
  Azure Artifact Signing — and it never fakes a signature or claims a self-signed
  build is trusted. With no certificate configured the build stays a normal
  unsigned dev build. The private key is never a build artifact and never lives in
  the repository. The launcher verifies the signed core's SHA-256 against an
  `aether.sha256` sidecar shipped beside it, and reports unsigned / corrupted /
  policy-blocked starts precisely instead of as a generic failure. No Windows
  security feature (WDAC, Smart App Control, Defender, Code Integrity) is
  disabled or bypassed by this stage.