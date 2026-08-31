# VeilWA

VeilWA is a native, non-root Android privacy companion for WhatsApp and WhatsApp Business. It uses only supported Android APIs and the official Android Gradle Plugin/D8 build pipeline. It does **not** hand-assemble DEX or APK internals.

## Current capabilities

- WhatsApp-only network freeze through `VpnService` per-app routing.
- Notification listener with per-contact preview redaction and silence rules.
- Local notification vault (an anti-revoke approximation for notifications observed after access is granted).
- JSON configuration import, export, and reset.
- Token-protected Tasker broadcast actions.
- Image metadata stripping through decode/re-encode and neutral temporary file sharing.
- Selected-text cleanup, local copy, and explicit translation-app handoff.
- WhatsApp and WhatsApp Business package recognition.
- Local diagnostics with no telemetry.
- A truth-labelled WaEnhancer-style feature catalogue. Capabilities that require WhatsApp process access are marked **HOOK REQUIRED** in the app.

## Technical limits

A normal companion app cannot alter WhatsApp's private database or process, forge presence, suppress read receipts at source, download view-once content, modify the WhatsApp UI, or guarantee recovery of revoked messages. VeilWA does not represent those features as working.

The VPN freeze creates a local TUN interface routed only for supported WhatsApp packages and deliberately provides no upstream transport. Android displays the standard VPN consent dialog and ongoing notification.

Notification privacy depends on user-granted notification-listener access. Redaction cancels the matching WhatsApp notification and posts a sanitized VeilWA notification; behavior can vary with OEM notification handling.

## Build

Requirements: JDK 17 and Android SDK 37.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions runs the same official build on every push and uploads the APK as `VeilWA-debug-apk`.

## Tasker actions

Send an explicit broadcast to package `com.veilwa` with a string extra named `token`. Copy the token from **VeilWA → Tasker intents**.

- `com.veilwa.action.FREEZE`
- `com.veilwa.action.UNFREEZE`
- `com.veilwa.action.STATUS`

The VPN must first be approved interactively in VeilWA. `STATUS` is intended for ordered broadcasts and returns readiness fields in the result extras.

