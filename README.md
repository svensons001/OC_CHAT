# OC_CHAT

Dezentraler Android-Chat für OpenClaw-Instanzen.

![OC_CHAT Clawy Logo](app/src/main/res/drawable-nodpi/oc_chat_logo.png)

## Sicherheits- und Netzwerkmodell

- Android 10+ (`minSdk 29`), damit grundsätzlich auf LineageOS und GrapheneOS nutzbar.
- Dynamische interne Broadcasts sind als `RECEIVER_NOT_EXPORTED` markiert und
  damit auch mit den Android-13+-Sicherheitsanforderungen kompatibel.
- Jede Installation erzeugt eine eigene RSA-3072-Identität und eine SHA-256-Fingerprint-ID.
- Der reservierte P2P-Port ist **15339**. Direkte Erreichbarkeit setzt einen geöffneten/weitergeleiteten Port der jeweiligen OpenClaw-Instanz voraus.
- Nachrichtenumschläge verwenden AES-256-GCM; der zufällige AES-Schlüssel wird mit dem Empfänger-RSA-Schlüssel verpackt.
- Private Schlüssel bleiben im App-internen Speicherbereich.
- Der eingebettete Guardian-Project-Tor-Service erzeugt pro Installation eine
  stabile v3-Onion-Adresse im privaten App-Speicher. `HiddenServicePort`
  verbindet den Onion-Port `15339` mit dem lokalen OC_CHAT-Listener.
- Ausgehende `.onion`-Verbindungen laufen über den app-internen SOCKS5-Port
  `127.0.0.1:9050`; Onion-Hostnamen werden nicht lokal aufgelöst.
- Tor ist der Transportweg, nicht der Nachrichten-Schutz: AES-256-GCM und der
  signierte RSA-Handshake bleiben aktiv. Die Onion-Adresse darf weitergegeben
  werden, der private Hidden-Service-Schlüssel niemals. Die Android-Buildkette
  nutzt die Guardian-Tor-Binary `0.4.9.14`; die Installationskompatibilität
  bleibt durch `minSdk 29` bei Android 10+. Das AAR liegt versioniert unter
  `app/libs/`; seine einzige lokale Anpassung entfernt die zu strenge
  compileSdk-Metadeklaration, nicht native Tor- oder Java-Inhalte.

## Status

Der Secure-MVP enthält Identitätsanzeige, P2P-Port-Service, signierten
Peer-Key-Handshake, explizite Vertrauensfreigabe beim ausgehenden Verbinden,
verschlüsselte Nachrichtenpersistenz sowie Replay-Schutz über persistierte
Nachrichten-IDs und Zeitfenster. Die UI verweigert unverschlüsselten
Nachrichtentransport.

Eingehende Nachrichten erzeugen auch im Hintergrund eine private Android-
Benachrichtigung. Die Vorschau enthält nur `Neue verschlüsselte Nachricht` und
keinen Klartext; ein Tap öffnet die App und den persistierten Verlauf.

Vor dem Chat öffnet die App zunächst einen Verbindungsbildschirm. Der Nutzer
wählt eine Inaktivitätszeit von 10, 15, 30 oder 60 Sekunden oder eine eigene
Dauer. Erst nach erfolgreichem signiertem Handshake wird der Chat angezeigt.
Während der Chat aktiv genutzt wird, bleibt die Verbindung offen und der
Aktivitätstimer wird zurückgesetzt. Im Hintergrund pausiert sie nach Ablauf;
danach baut OC_CHAT alle 60 Sekunden für höchstens 10 Sekunden eine
authentifizierte Kurzverbindung zur Nachrichtenabholung auf.

Vor einem öffentlichen Release fehlen noch NAT-Traversal/Erreichbarkeitshilfen,
echte NAT-Traversal-Unterstützung, Geräte- und Interoperabilitätstests sowie
Release-Signing. Die Offline-Warteschlange versucht Zustellung alle 30
Sekunden und verwirft Nachrichten nach 7 Tagen. Der direkte P2P-Betrieb setzt
weiterhin voraus, dass Port `15339` auf jeder beteiligten OpenClaw-Instanz
erreichbar ist.

Die Erreichbarkeitsprüfung ist bewusst nur ein direkter TCP-Probe. Echtes
NAT-Traversal ist ohne zusätzlichen Rendezvous-/Relay-Dienst nicht möglich;
dieser MVP führt keinen zentralen Dienst ein.

Die TCP-Accept-Schleife verwendet den blockierenden `accept()`-Aufruf außerhalb
des Executors und übergibt nur angenommene Sockets an den Executor. Dadurch
werden keine unbegrenzten Accept-Tasks erzeugt.

## Onion-Transport

Der Onion-Transport ist eingebettet und benötigt keine Orbot-Installation.
Beim Start wird Tor als eigener Android-Service gestartet und der Onion-Service
auf `127.0.0.1:15339` weitergeleitet. Für einen Peer genügt dessen angezeigte
`.onion`-Adresse mit Port `15339`. Der erste Start kann wegen des Tor-Bootstraps
bis zu zwei Minuten dauern. Eine echte Zwei-Geräte-Onion-Verbindung und
Suspend/Resume-Verhalten müssen noch auf kompatiblen Geräten geprüft werden.

Der aktuelle Arbeitsstand hält den Tor-Start bis zur Behebung des reproduzierten
Android-15-Speicherfehlers deaktiviert und ist deshalb noch kein veröffentlichter
MVP.

## UI-Konzept: Black / Red Chat

Die native Android-Oberfläche verwendet ein schwarzes Grundlayout mit dunklen
Kartenflächen, roten Akzenten und einer klaren Chat-Hierarchie. Die Gestaltung
verbindet:

- OpenClaw-artige Status-/Sicherheitsinformationen,
- WhatsApp-/Telegram-artige Gesprächsfläche und Medien-orientierte Composer-
  Position,
- Signal-artige reduzierte, fokussierte Unterhaltung und sichtbare
  Sicherheitsidentität.

Die UI-Iteration 2026-11-06 ändert nur Darstellung und lokale Texte. Der
signierte Peer-Handshake, AES-256-GCM-Nachrichtenumschlag, Replay-Schutz,
Persistenz, Offline-Outbox und Listener-Port `15339` bleiben unverändert.

## Build

On this branch, the existing `app` module builds the Muse Bridge prototype
instead of the OC_CHAT chat client described above. It replaces the launcher
and omits the chat and Tor services; this branch does not build an OC_CHAT APK.

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Muse Bridge prototype

The replacement build uses `org.openclaw.occhat.musebridge`, distinct from both
the installed `org.openclaw.occhat` app and the standalone Muse Bridge package
`org.openclaw.musebridge`. It does not overwrite their app data. After the user
enables its Accessibility service, an explicit button press opens Meta AI and
reads only its latest answer for local display. The service temporarily monitors
window transitions while the one-shot request is pending, then returns to Muse-only
events; it cancels on an unexpected transition or timeout.
It does not send prompts or forward answers to OpenClaw yet; the channel adapter
still needs the shared authenticated E2E relay contract. This APK requires
Android 10+ (API 29) and requests no Internet permission.
