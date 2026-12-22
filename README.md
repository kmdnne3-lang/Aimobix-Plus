# Aimobix Plus

<div dir="rtl">

**اپلیکیشن مدیریت اتصال امن اندروید** — رابط کاربری مدرن، کاملاً فارسی و راست‌چین، با معماری ماژولار MVVM و Jetpack Compose.

</div>

## Features / امکانات

- **Home screen** — live connection status, big connect/disconnect button, connection timer, real data usage, public IP + approximate location (HTTPS lookup via `ipwho.is`, fallback `ipify`).
- **Services** — Lantern / Proton VPN / Mozilla VPN support status computed from the real device (PackageManager); launches the official apps only. Not-installed services are disabled **with the reason shown**.
- **Server selection** — real TCP latency measurement for public DNS resolvers and imported WireGuard endpoints; import real WireGuard (`wg-quick`) configurations, validated with the **official WireGuard SDK parser**.
- **Connection modes (both real)**
  - **WireGuard tunnel** — official SDK `com.wireguard.android:tunnel` (GoBackend). Full encrypted VPN tunneling.
  - **Local DNS change** — standard Android `VPNService` with a built-in user-space DNS relay (TUN → protected UDP socket → TUN). Applies the user's DNS setting and honors per-app exclusions (`addDisallowedApplication`).
- **Settings** — DNS configuration, per-app exclusions, notifications, dark/light/system theme, 6 accent colors, Persian/English language (full RTL).
- **Reports** — local Room database; connection/error history, clear + CSV export via SAF.
- **Profile** — guest mode (no cloud account by design), version info, privacy policy, real "clear all data".
- **No fake buttons, no fake APIs.** Anything unavailable is disabled and the reason is displayed.

## Security / امنیت

- WireGuard configs & private keys stored with **EncryptedSharedPreferences** (AES-256-GCM).
- No sensitive values in logs; HTTPS for all external requests; reports stay on-device.
- VPN permissions requested through the standard system consent dialogs.

## Architecture / معماری

```
app/src/main/java/com/aimobix/plus/
├── MainActivity.kt / AimobixApp.kt
├── data/          SettingsRepository, SecureConfigStore, NetworkClient, logs/ (Room)
├── vpn/           ConnectionManager, AimobixDnsVpnService, DnsRelay
├── ui/
│   ├── theme/     accent color schemes (purple/blue/green/red/yellow/pink)
│   ├── components/  shared composables
│   ├── navigation/  NavHost + bottom bar
│   └── screens/   home / services / servers / settings / reports / profile (MVVM ViewModels)
└── util/          LocaleHelper (RTL), Formatters
```

## Build

Requirements: Android Studio (AGP 8.7 / Gradle 8.9 wrapper included), JDK 17+.

```bash
./gradlew assembleDebug     # debug APK
./gradlew assembleRelease   # signed release (provide your own keystore or env vars)
```

Release signing environment variables (recommended — replace the demo keystore):

| Variable | Meaning |
| --- | --- |
| `AIMOBIX_KEYSTORE` | path to your `.jks` |
| `AIMOBIX_STORE_PASS` | keystore password |
| `AIMOBIX_KEY_PASS` | key password |

## Notes

- Per-app exclusion applies in **DNS mode** (SDK-level support); in WireGuard mode the official SDK does not expose this API, so the UI shows the limitation instead of pretending.
- Version **1.0.0** · `minSdk 26` · `targetSdk 34` · Kotlin 2.0 · Jetpack Compose · Room · DataStore-ready settings store.
