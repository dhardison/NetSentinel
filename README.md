# NetSentinel

NetSentinel is a Material 3 Android network dashboard for WireGuard, Tailscale, and the device's current connectivity state.

## Integrated in version 0.2.0

- Material 3 dashboard with a network security summary
- Live internet, transport, VPN, interface, IP, DNS, MTU, and Private DNS status
- Resizable home-screen widget
- Widget buttons for WireGuard controls and Tailscale up/down requests
- WireGuard and Tailscale Quick Settings tiles
- Connection and action timeline stored locally on the device
- Diagnostics screen
- Safe fallbacks to the provider app or Android VPN settings
- Scaffolding for latency, public IP, DNS-leak, IPv6, route, exit-node, and LAN tests

## Important Android limitations

Android's public connectivity APIs reliably expose whether a VPN transport is active, but not always which unrelated VPN application owns it. A normal third-party app also cannot silently manipulate another app's private WireGuard tunnel configurations.

Current behavior:

- **Tailscale:** sends the official `CONNECT_VPN` or `DISCONNECT_VPN` package broadcasts. The installed Tailscale version and device policy determine whether the request is accepted.
- **WireGuard:** opens the official WireGuard application because its private tunnel configurations cannot be silently controlled by NetSentinel. Android VPN settings are used as a fallback.
- **Status labels:** say “VPN active” when Android reports a VPN transport; they do not falsely attribute the active VPN to a provider.

## Build

1. Open the `NetSentinel` directory in Android Studio.
2. Allow Gradle to sync and install Android SDK 36 if requested.
3. Select **Build > Build APK(s)** for a debug APK.
4. For distribution, select **Build > Generate Signed App Bundle or APK**, choose APK, and create or select a signing key.

Minimum Android version: Android 8.0 (API 26).

## Add the widget

Long-press the Android home screen, choose **Widgets**, find **NetSentinel**, and drag it onto the home screen. It can be resized horizontally and vertically.

## Add Quick Settings tiles

Open the notification shade fully, edit the Quick Settings panel, and add the **WireGuard controls** and **Tailscale toggle** tiles.

## Next milestones

- Optional embedded WireGuard tunnel ownership/import
- Provider-specific status attribution
- Configurable widget layouts
- WorkManager health probes and history
- Network profile automation with explicit user consent
- Public IP and exit-node metadata
- DNS and IPv6 leak testing

## Build online with GitHub Actions

This project includes `.github/workflows/android-build.yml`.

1. Create an empty GitHub repository.
2. Upload the **contents inside the `NetSentinel` folder** to the repository root. The `.github` folder must remain present.
3. Open the repository's **Actions** tab and enable workflows if GitHub asks.
4. Select **Build NetSentinel APK**, then choose **Run workflow**.
5. Open the completed run and download the `NetSentinel-debug-*` artifact.
6. Extract the artifact ZIP on the Android device and install `app-debug.apk`.

The same build runs automatically after a push to `main` or `master` and for pull requests. Debug APKs are signed with Android's automatically generated debug key and are intended only for testing. Android may require permission for the browser or file manager to install unknown apps.

### Repository layout check

The repository root should contain:

```text
.github/workflows/android-build.yml
app/
build.gradle.kts
gradle.properties
settings.gradle.kts
README.md
```

A Gradle wrapper is not required by the hosted workflow because the workflow installs Gradle 8.11.1 explicitly. Android Studio can also import and build the project normally.

## 0.4.0

This revision matches the NetSentinel ops-dashboard mockup:

- dark navy theme with signal-green and link-blue accents;
- "All Systems Operational" status banner;
- WireGuard and Tailscale provider cards with toggles;
- Security Score card with trend sparkline, plus a Security Center ring gauge and explainable score breakdown (VPN, Private DNS, validation, leak check, IPv6/Wi-Fi penalties);
- Current Network card with IPv4/IPv6, gateway, DNS, and Private DNS;
- working diagnostics: DNS timing, HTTPS reachability, TCP latency, public IP (with copy), IPv6 availability, and a heuristic DNS-leak check — individually or via Run All Tests;
- timeline with event filtering and per-event status colors;
- shield/lock/wifi adaptive launcher icon (with themed monochrome variant).

Provider-specific tunnel attribution remains planned work and is labeled in the UI.
