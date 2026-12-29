# Rio Rise Delay Tool (Android MVP)

A standalone Android client for the isolated Rio Rise Test Lab server.

## Current features
- Start / Stop scheduled request loop
- Configurable test-server URL, test user ID, test IC amount, and delay
- Request counter and response/error log
- **GỬI 8 REQUEST CÙNG LÚC** sends eight simultaneous requests with eight distinct idempotency keys; all eight should credit the test wallet if successful
- Each normal scheduled request receives its own idempotency key

## Build
Open the `delay-tool` folder in Android Studio, or use the GitHub Actions workflow to build a debug APK.

For the Android emulator, `http://10.0.2.2:3000` points to the host machine. On a physical phone, enter a reachable LAN or deployed test-server URL.

## Test flow
1. Start the isolated test server.
2. Open the app and enter the server URL.
3. Set a test user ID and test IC amount.
4. Tap **TEST 8 REQUEST TRÙNG** and inspect the response log. One response should have `duplicate: false`; the remaining responses should have `duplicate: true`.
5. Check the test wallet using `GET /api/wallet/<userId>`. Its balance should increase by eight times the configured amount if all requests succeed.

## Safety and limitations
This MVP is only for the project's independent test server. Never point it at official game services or real accounts/currency. It is not yet a floating overlay. The server currently stores balances and idempotency records in memory, so all data resets when it restarts; this is a prototype, not production storage.


## Build status
The Android debug APK is built by GitHub Actions workflow `Build Delay Tool APK` on pushes to this directory.
