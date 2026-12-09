# Father BLE Alert Android App

Open this folder in Android Studio and run it on a physical Android phone.

## Use

1. Upload the Father ESP32 sketch.
2. Turn on Bluetooth on the phone.
3. Open this app and tap **Connect to Father ESP32**.
4. Grant Bluetooth and notification permissions.
5. When the child goes out of range, the app shows an Android notification.
6. Tap **Open WhatsApp** and press Send.

The app connects to the Father ESP32 using:

- Device name: `Father_ESP32`
- Service: `6E400001-B5A3-F393-E0A9-E50E24DCCA9E`
- Notification characteristic: `6E400003-B5A3-F393-E0A9-E50E24DCCA9E`

This version keeps the BLE connection while the app is open. WhatsApp is opened with a pre-filled message; silent WhatsApp sending requires the official WhatsApp Business API.

## Build without Android Studio

Upload this project to GitHub, open the **Actions** tab, select **Build Android APK**, and click **Run workflow**. When it finishes, open the workflow run and download the `FatherBleApp-debug-apk` artifact. Extract it to get `app-debug.apk`.
