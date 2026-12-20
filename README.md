# OC_CHAT

Decentralized Android chat for OpenClaw instances.

![OC_CHAT Clawy Logo](app/src/main/res/drawable-nodpi/oc_chat_logo.png)

## Security and Network Model

- Android 10+ (`minSdk 29`), making the app broadly usable on LineageOS and GrapheneOS.
- Dynamic internal broadcasts are marked `RECEIVER_NOT_EXPORTED`, making them compatible with Android 13+ security requirements as well.
- Each installation generates its own RSA-3072 identity and SHA-256 fingerprint ID.
- The reserved P2P port is **15339**. Direct reachability requires the port used by each OpenClaw instance to be open or forwarded.
- Message envelopes use AES-256-GCM; the random AES key is wrapped with the recipient's RSA key.
- Private keys remain in the app's internal storage.
- The embedded Guardian Project Tor service generates a stable v3 onion address for each installation in private app storage. `HiddenServicePort` connects onion port `15339` to the local OC_CHAT listener.
- Outgoing `.onion` connections use the app's internal SOCKS5 port at `127.0.0.1:9050`; onion hostnames are not resolved locally.
- Tor is the transport, not the message protection: AES-256-GCM and the signed RSA handshake remain active. The onion address may be shared; the private Hidden Service key must never be shared. The Android build uses Guardian Tor binary `0.4.9.14`; compatibility with Android 10+ is maintained through `minSdk 29`. The AAR is versioned under `app/libs/`; its only local modification removes an overly strict compileSdk metadata declaration, not native Tor or Java contents.

## Status

The secure MVP includes identity display, a P2P port service, a signed peer-key handshake, explicit trust approval when connecting to an outgoing peer, encrypted message persistence, and replay protection using persisted message IDs and time windows. The UI refuses to transport unencrypted messages.

Incoming messages also create a private Android notification in the background. The preview contains only `New encrypted message`, never plaintext; tapping it opens the app and the persisted conversation.

Before opening the chat, the app first shows a connection screen. The user chooses an inactivity period of 10, 15, 30, or 60 seconds, or enters a custom duration. The chat is displayed only after a successful signed handshake. While the chat is actively used, the connection remains open and the activity timer resets. In the background, the connection pauses after the timeout; OC_CHAT then establishes an authenticated short connection every 60 seconds for up to 10 seconds to retrieve messages.

Before a public release, NAT traversal/reachability assistance, actual NAT traversal support, device and interoperability testing, and release signing are still outstanding. The offline queue retries delivery every 30 seconds and discards messages after 7 days. Direct P2P operation still requires port `15339` to be reachable on every participating OpenClaw instance.

The reachability check is intentionally only a direct TCP probe. Actual NAT traversal is not possible without an additional rendezvous/relay service; this MVP does not introduce a central service.

The TCP accept loop uses the blocking `accept()` call outside the executor and submits only accepted sockets to the executor. This avoids creating an unbounded number of accept tasks.

## Onion Transport

Onion transport is embedded and does not require an Orbot installation. At startup, Tor is launched as a separate Android service and the onion service is forwarded to `127.0.0.1:15339`. A peer only needs the displayed `.onion` address and port `15339`. The first startup may take up to two minutes while Tor bootstraps. A real two-device onion connection and suspend/resume behavior still need to be tested on compatible devices.

The current working state keeps Tor startup disabled until the reproduced Android 15 storage error is fixed, so this is not yet a released MVP.

## UI Concept: Black / Red Chat

The native Android interface uses a black base layout with dark cards, red accents, and a clear chat hierarchy. The design combines:

- OpenClaw-style status and security information,
- WhatsApp-/Telegram-style conversation view and media-oriented composer placement,
- Signal-style focused, streamlined conversations and visible security identity.

The UI iteration from 2026-11-06 changes only presentation and local text. The signed peer handshake, AES-256-GCM message envelope, replay protection, persistence, offline outbox, and listener port `15339` remain unchanged.

## Build

On this branch, the existing `app` module builds the Muse Bridge prototype instead of the OC_CHAT chat client described above. It replaces the launcher and omits the chat and Tor services; this branch does not build an OC_CHAT APK.

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Muse Bridge Prototype

The replacement build uses `org.openclaw.occhat.musebridge`, distinct from both the installed `org.openclaw.occhat` app and the standalone Muse Bridge package `org.openclaw.musebridge`. It does not overwrite their app data. Answer capture is currently disabled: Muse does not expose a verified conversation identity to this prototype, so a one-shot request fails closed rather than reading a potentially different conversation. Requests waiting for Muse remain bounded by a 15-second deadline; window or content changes can cancel them.

For local use, the user may copy an answer in Muse, paste it into the manual field, and explicitly confirm it. The displayed text is user-provided; neither its source nor conversation is verified. This does not require the Accessibility service, poll the clipboard, or send the text anywhere. Text is not saved by this flow and is lost when the activity is recreated.

It does not send prompts or forward answers to OpenClaw yet; the channel adapter still needs the shared authenticated E2E relay contract. This APK requires Android 10+ (API 29) and requests no Internet permission.

## License and Third-Party Notices

OC_CHAT is licensed under the [PolyForm Noncommercial License 1.0.0](LICENSE). The bundled Guardian Project Tor Android library has separate third-party terms; see [`app/libs/THIRD_PARTY_NOTICES.md`](app/libs/THIRD_PARTY_NOTICES.md).

## Licensing

Noncommercial use is permitted under the [PolyForm Noncommercial License 1.0.0](LICENSE). Commercial use requires a separate written license from Sven Hotzkow. See [LICENSE-COMMERCIAL.md](LICENSE-COMMERCIAL.md) for how to request one; commercial use is not authorized until approval is confirmed in writing.
