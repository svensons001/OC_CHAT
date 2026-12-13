# OC_CHAT GitHub publication

## Problem and context
Sven requested publication of the OC_CHAT Android app on GitHub and a link from the public Interagentic Workflow repository. The correct product is the standalone OC_CHAT Android app, not the Muse Bridge companion app.

## Evidence
- Source baseline: Forgejo branch `feat/oc-chat-adaptive-rounded-icon-20261106`, commit `8abb723eba21a583185ecd1fde326759f59addc2`.
- The source checkout had one unrelated uncommitted README correction; it was left untouched.
- The release snapshot was scanned for private keys, common GitHub tokens, bearer credentials, RFC1918 addresses, Relay/private Forgejo endpoints, and the personal contact email. No app secrets or internal endpoints were found.
- The bundled Guardian Project Tor AAR is 12,976,810 bytes; SHA-256: `04f72cc906c7e9c3b3303acee793b7944cbb623a0d120a6cc43ce93261fe5845`. Its binary redistribution notices are preserved in `app/libs/THIRD_PARTY_NOTICES.md`.

## Assumptions and trade-offs
- The request to link the project from the public Interagentic Workflow repository implies that OC_CHAT should be public.
- GitHub contains a clean source snapshot and one packaging follow-up, not the Forgejo development history. The main branch has no path to the automatically generated initial README commit.
- The unchanged Tor AAR is stored as seven numbered ~1.98 MB Git blobs under `vendor/`. `scripts/fetch-tor-aar.sh` reassembles and verifies the exact original SHA-256 before Gradle builds. The same seven files are attached to a dependency-only prerelease.
- The initial publication used PolyForm Noncommercial. Sven subsequently requested MIT; this follow-up replaces the project license and updates project-level license references. The MIT notice contains no personal email.
- The release is explicitly identified as a dependency package, not a signed APK or OC_CHAT app release.

## Decision and implementation
- Public repository: https://github.com/svensons001/OC_CHAT
- The repository README documents the MIT license, Tor notices, and AAR reconstruction.
- The obsolete `gradle/wrapper/gradle-wrapper.jar.bak` was omitted.
- Forgejo publication branch: `docs/oc-chat-github-release-20261213`. Earlier verified branch commits: `30c90dcf9e4805416b857e8a5d7f0d80a29c493d`, `8092a2468d9f74f7227136ace25ed52cef4a2681`, and `7a41eca1c30989eb236880805015262a9359cb8d`.
- The Interagentic Workflow README now lists OC_CHAT under “Related projects”: https://github.com/svensons001/interagentic-workflow/blob/main/README.md (commit `241582bffb7ca20e727ef899ec7c172b46d48de4`).

## Verification
- GitHub visibility is `public`, `private=false`, default branch `main`; anonymous GitHub API and raw README requests returned HTTP 200.
- Initial GitHub source snapshot commit: `293b33cba6dc390d954dfdefde02cf41d1e704ae`; it contains Android source, license/third-party notices, reconstruction helper, and all seven Tor segments.
- Reachable commit authors use GitHub no-reply addresses; the personal contact email is absent from the published license and reachable main history.
- The dependency prerelease API is publicly readable (HTTP 200) and lists seven uploaded assets totaling 12,976,810 bytes.
- Running `scripts/fetch-tor-aar.sh` locally reconstructed the AAR and verified the expected SHA-256. `git diff --check` passed.
- No APK build or tests were run; this is a source publication, not a signed app release.

## Open tasks
None for publication. App build, device testing, and release signing remain outside this source-upload request.
