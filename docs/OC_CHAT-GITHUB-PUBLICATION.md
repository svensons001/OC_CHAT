# OC_CHAT GitHub publication

## Problem and context
Sven requested publication of the OC_CHAT Android app on GitHub and a link from the public Interagentic Workflow repository. The correct product is the standalone OC_CHAT Android app, not the Muse Bridge companion app.

## Evidence
- Source baseline: Forgejo branch `feat/oc-chat-adaptive-rounded-icon-20261106`, commit `8abb723eba21a583185ecd1fde326759f59addc2`.
- The selected checkout contained one unrelated uncommitted README correction; it was not copied into or modified by this release branch.
- The current source tree was scanned for private keys, common GitHub tokens, bearer credentials, RFC1918 addresses, Relay/private Forgejo endpoints, and the personal contact email. No app secrets or internal endpoints were found.
- The bundled Guardian Project Tor AAR is 13 MB; SHA-256: `04f72cc906c7e9c3b3303acee793b7944cbb623a0d120a6cc43ce93261fe5845`.
- Upstream binary redistribution notices are preserved in `app/libs/THIRD_PARTY_NOTICES.md`.

## Assumptions and trade-offs
- The request to link the project from the public Interagentic Workflow repository implies that OC_CHAT should be public.
- GitHub receives a clean, single-snapshot root commit rather than the Forgejo history. This avoids publishing unrelated development history and private author metadata.
- The unchanged 13 MB Tor AAR is split into seven ~1.98 MB Git blobs under `vendor/`; `scripts/fetch-tor-aar.sh` reassembles it and verifies its original SHA-256 before Gradle builds.
- The PolyForm Noncommercial license notice names the copyright holder but omits the private email address. License terms remain unchanged.

## Decision and implementation
- Public repository: https://github.com/svensons001/OC_CHAT
- The project README identifies the noncommercial license and upstream Tor notices, and documents how to reconstruct the pinned AAR from the checked-in segments.
- The obsolete tracked `gradle/wrapper/gradle-wrapper.jar.bak` was omitted from the release snapshot.
- Forgejo feature branch: `docs/oc-chat-github-release-20261213`. Initial documentation/source metadata commit: `30c90dcf9e4805416b857e8a5d7f0d80a29c493d`.
- Interagentic Workflow README will link OC_CHAT under “Related projects”.

## Verification
- Forgejo confirmed the branch ref at `30c90dcf9e4805416b857e8a5d7f0d80a29c493d`.
- `git diff --check` passed for the published Forgejo commit.
- No APK build or tests were run; this is a source publication, not a signed app release.

## Open tasks
- Verify the GitHub main branch tree and public visibility, the reconstructed AAR hash, the Interagentic Workflow README link, and final GitHub commit hash.
