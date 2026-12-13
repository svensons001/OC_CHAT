# OC_CHAT Muse ↔ OpenClaw Bridge

## Goal

Turn the existing Android OC_CHAT client into a phone-side bridge between the Meta AI/Muse app (`com.facebook.aura`) and an OpenClaw agent. A direct Meta Model API call is not a substitute: the bridge must use the Muse session in the installed app.

## Verified baseline

- The Redmi Note 9 Pro has the existing `org.openclaw.occhat` app (0.1.0) installed. Its current feature set is encrypted peer chat; it does not automate Muse.
- The Redmi also has `com.facebook.aura` (Meta AI/Muse) installed.
- A minimal message was sent to Muse through one-off USB-ADB interaction and its exact response was visible. A later UIAutomator dump exposed stable Compose IDs including `hatch-message-input` and `hatch-message-assistant-latest`; answer capture can therefore target only the latest answer container.
- The existing OpenClaw-side OC_CHAT adapter is fail-closed for outbound delivery until its E2E crypto provider is implemented. The relay transports only opaque envelopes.
- The OpenClaw Android client installed on the Redmi is offline with a stale gateway target. The Gateway itself binds only to loopback; changing that IP alone is not a valid bridge implementation.
- A Bitcoin-miner package is installed on the Redmi. No APK has been installed or updated in this investigation.

## Proposed interaction model

- Only a request deliberately sent through the trusted OC_CHAT/OpenClaw path may be relayed into Muse; the app must not scrape or forward the Muse conversation in the background.
- The bridge operates only while the user has enabled its Android Accessibility service and Muse is in the foreground. Show an ongoing, explicit bridge state.
- Submit one requested prompt to the currently open Muse conversation, capture only the resulting answer, and return that answer through the authenticated OpenClaw transport.
- Fail closed if the UI cannot be read, the conversation changes, the response is ambiguous, or the transport is not authenticated. Do not retry/send duplicate prompts automatically.

## Milestones

1. Implement a visible, user-controlled AccessibilityService action limited to `com.facebook.aura`; observe actual accessibility events, text exposure, and screenshot availability before committing to an extraction mechanism.
2. Connect that bridge action to the existing OC_CHAT message flow using authenticated, encrypted envelopes. Keep relay payloads opaque and do not invent a new plaintext protocol.
3. Complete and test the OpenClaw-side E2E provider/relay mapping; prove an OpenClaw request can reach the phone and the Muse response can return to the correct session.
4. Build and verify the APK off-device. Do not install on the Redmi until package identity, signing compatibility, and the specific device update are reviewed; verify miner telemetry remains unchanged if a device test is later authorized.

## Current MVP implementation (2026-12-13)

- Added `MuseAccessibilityService`, registered with the system Accessibility settings and scoped in its service metadata to `com.facebook.aura` only.
- The service ignores incoming event text. It reads only `hatch-message-assistant-latest`, and only after the user taps **Neueste Muse-Antwort lesen** in OC_CHAT. The result is displayed locally in OC_CHAT; no automatic forwarding or chat-history scrape occurs.
- Added a standalone `Muse Bridge` app (`org.openclaw.musebridge`) with setup, launch, explicit latest-answer read, and local result display. It does not update or start the existing OC_CHAT package; Accessibility enablement remains a deliberate system-settings action by Sven. The APK requests no Internet permission and does not start the P2P/Tor services.
- Build artifact: debug package `org.openclaw.musebridge`, version 0.1.0; 13 MiB; SHA-256 `f5b11ac22a11e7bce6f7ccf3802b39210b66a9d6e1e4cc20144bfd029daad57a`. `testDebugUnitTest` passed (2 tests, 0 failures); `assembleDebug` succeeded in `ghcr.io/cirruslabs/android-sdk:35`. No installation was attempted.
- Not yet a two-way bridge: Android OC_CHAT P2P messages and the OpenClaw opaque-relay envelope are different protocols. The OpenClaw channel adapter currently deliberately fails outbound with `E2E crypto provider is not configured`; no authenticated request can currently trigger the Muse read/action and return to the correct agent session.

## Security / exclusions

- No Meta API key is used for the phone-app path.
- Do not read unrelated Muse history, login credentials, notifications, or other app data.
- Do not change Gateway bind mode or store Gateway credentials in the app as plaintext.
- Do not install APKs or change device permissions as part of the build-only phase.
