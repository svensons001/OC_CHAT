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

- Added `MuseAccessibilityService`, registered with the system Accessibility settings and scoped in its service metadata to `com.facebook.aura`. While a user request is pending, it temporarily monitors window and content events across packages for cancellation; it ignores event text.
- A button press arms one bounded request and opens Muse. Answer capture is disabled because the available UI identifiers do not establish conversation identity: the request fails closed when Muse becomes active. A verified identity and a reliable way to bind the request and answer to it are needed before capture can be restored.
- This branch retargets the existing `app` module to the Muse Bridge prototype (`org.openclaw.occhat.musebridge`); it does not build the OC_CHAT chat client. Its ID is distinct from both OC_CHAT and the separate `org.openclaw.musebridge` app. Accessibility enablement remains a deliberate system-settings action. The APK requests no Internet permission and does not start the P2P/Tor services.
- Not yet a two-way bridge: Android OC_CHAT P2P messages and the OpenClaw opaque-relay envelope are different protocols. The OpenClaw channel adapter currently deliberately fails outbound with `E2E crypto provider is not configured`; no authenticated request can currently trigger the Muse read/action and return to the correct agent session.

## Conversation binding limitation

The recorded UIAutomator observation identifies input and latest-answer elements, not a conversation identifier. The current service sees package and window/content events, but a conversation can change within the same Muse window; events can be delayed or coalesced, and checking the screen before and after a read can miss a change and return. A confirmation of the visible screen cannot make the subsequent accessibility read atomic with that confirmation. Even displaying a candidate answer for confirmation would first consume it. No device traces or verified Muse interface in this repository establish a reliable binding.

Automatic capture therefore remains disabled, including retries for a blank answer. Waiting for Muse is still bounded by the existing deadline. A safe automatic flow needs a verified mechanism that binds the user's selected conversation and the answer to the same request, including across navigation and loading; device tests must cover same-window conversation switches, rapid switch-and-return, delayed events, overlays, and streaming answers. Tests alone cannot prove that unobserved transitions never occur.

Public search results identify a separate Meta Model API for developer-owned requests and a consumer share-link feature, but did not establish an interface binding this app to the active consumer conversation and an exact answer. Direct access to the relevant official pages ([Responses API](https://dev.meta.ai/docs/protocols/responses), [consumer sharing help](https://www.meta.com/help/artificial-intelligence/1382777929673771/)) was unavailable during this investigation. This is not proof that no such interface exists.

The prototype instead offers a manual paste field and explicit local confirmation. It does not poll the clipboard, verify the source or conversation, save the text, or send it to OpenClaw. Provenance is the user's assertion. No Accessibility service is needed for this manual flow. Automatic capture remains disabled; device investigation, installation and permission changes require separate authorization.

## Security / exclusions

- No Meta API key is used for the phone-app path.
- Do not read unrelated Muse history, login credentials, notifications, or other app data.
- Do not change Gateway bind mode or store Gateway credentials in the app as plaintext.
- Do not install APKs or change device permissions as part of the build-only phase.
