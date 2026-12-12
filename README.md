# Android Bluetooth Chat App 💬

[![Android CI](https://github.com/halilozel1903/AndroidBluetoothChatApp/actions/workflows/android.yml/badge.svg)](https://github.com/halilozel1903/AndroidBluetoothChatApp/actions/workflows/android.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)
![minSdk](https://img.shields.io/badge/minSdk-24-blue)

A minimal peer-to-peer chat app for Android that sends text between two phones over **Bluetooth Classic (RFCOMM)**, with no internet or server in between. It is written in Java and kept small on purpose, so it works as a readable reference for the Android Bluetooth APIs.

## Features ✨

- One-to-one chat between two paired phones over an RFCOMM socket
- Server (**Listen**) and client (**Devices**) roles in the same app
- Runtime **Nearby devices** permission and "turn Bluetooth on" prompt for Android 12+
- Live connection status: listening, connecting, connected, failed, disconnected
- Background threads for accepting, connecting and reading, so the UI never blocks
- English and Turkish interface

## Requirements 📋

- Two Android phones with Bluetooth, running Android 7.0 (API 24) or newer
- The phones must be paired once in system settings

## How to use it 🚀

The app talks over Bluetooth Classic (RFCOMM) between two **paired** phones.

1. Pair the two phones once in the system **Settings → Bluetooth** screen.
2. Install the app on both phones and allow the **Nearby devices** permission when asked (Android 12+).
3. On phone A, tap **Listen**. The status changes to *Listening…*.
4. On phone B, tap **Devices**, then tap phone A in the list. Both phones show *Connected*.
5. Type a message and tap **Send**.

### Troubleshooting

- **The list is empty:** the app only lists paired devices. Pair the phones in Bluetooth settings first.
- **Stuck on *Connecting…* or *Connection failed*:** make sure phone A tapped **Listen** before phone B taps its name, and that both phones run the same version of the app.
- **Nothing happens on Android 12+:** open the app's settings and allow the *Nearby devices* permission.

## Build 🛠️

Requires JDK 17 and the Android SDK.

```bash
./gradlew assembleDebug
```


## How it works 🧩

![Bluetooth](image.png)

| Piece | Role |
| --- | --- |
| `BluetoothManager` / `BluetoothAdapter` | Gets the phone's Bluetooth radio and its list of paired devices |
| `ServerThread` | Opens a `BluetoothServerSocket` with `listenUsingRfcommWithServiceRecord` and waits for one incoming connection |
| `ClientThread` | Connects to the selected paired device with `createRfcommSocketToServiceRecord` |
| `SendReceive` | Reads incoming bytes on its own thread and writes outgoing messages through a single-thread executor |
| `Handler` (main looper) | Moves status changes and received messages back to the UI thread |

Both phones use the same service UUID, which is how the client finds the server's RFCOMM channel. Everything lives in [`MainActivity.java`](app/src/main/java/com/halil/ozel/bluetoothchatapp/MainActivity.java).

![Bluetooth APIs](imag1.png)

## Screenshots 📸

![Screenshot](screen-1.png)

![Screenshot](screen-2.png)

## Contributing 🤝

Issues and pull requests are welcome. For a bigger change, please open an issue first so we can talk about it. Before you send a pull request, make sure `./gradlew assembleDebug lintDebug` passes.

## Donation 💸

If this project helps you, you can buy me a cup of coffee. ☕

[!["Buy Me A Coffee"](https://www.buymeacoffee.com/assets/img/custom_images/orange_img.png)](https://www.buymeacoffee.com/halilozel1903)

## License ℹ️

Released under the [MIT License](LICENSE).

```
MIT License

Copyright (c) 2022 Halil OZEL

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
