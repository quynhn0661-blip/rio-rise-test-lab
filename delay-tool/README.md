# Rio Rise Delay Tool (Android MVP)

A standalone Android test client for the isolated Rio Rise Test Lab server.

## Current features
- Start / Stop request loop
- Configurable API base URL, test user ID, test IC amount, and delay
- Request counter and response/error log
- Sends an idempotency key per request

## Build
Open the `delay-tool` folder in Android Studio, or use the repository GitHub Actions workflow to build the debug APK.

For the Android emulator, `http://10.0.2.2:3000` points to the host machine. On a physical phone, enter the reachable LAN or deployed test-server URL instead.

## Safety and limitations
This MVP is only intended for the project's independent test server. Do not point it at official game services or use real accounts/currency. It is not an overlay yet, and concurrent duplicate-request mode is planned next.
