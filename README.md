# ARTEX Android Wrapper (`com.rm12.artex`)

Lightweight native Android WebView wrapper & launcher for self-hosted [BaaRai/ARTEX](https://github.com/BaaRai/ARTEX) (`http://127.0.0.1:8787`) running on rooted Android devices (Termux PostgreSQL + Kali NetHunter ARM64 chroot).

## Features
- **Native app feel:** Fullscreen dark OLED (`#0B0F17`) WebView with no browser address bar, persistent login cookies, file upload picker, and hardware back-button history navigation.
- **Auto-start backend:** Checks `http://127.0.0.1:8787` on launch; if offline, invokes `su -c /data/adb/ksu/bin/artex-start` automatically and waits until ready.
- **No telemetry / loopback-only:** Connects strictly to `http://127.0.0.1:8787`.
- **Includes `scripts/artex-set-anthropic`:** Local interactive helper to link an Anthropic API key into ARTEX's local PostgreSQL `llm_profiles` table (ARTEX encrypts it at rest as `enc:v1:...` on startup).

## Build
```bash
gradle assembleDebug --no-daemon
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
```
