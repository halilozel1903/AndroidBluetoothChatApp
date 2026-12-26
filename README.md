# Android Bluetooth Chat App

[![CI](https://github.com/halilozel1903/AndroidBluetoothChatApp/actions/workflows/ci.yml/badge.svg)](https://github.com/halilozel1903/AndroidBluetoothChatApp/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![minSdk 26](https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white)
[![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

Chat between two Android phones over Bluetooth, without internet, a server or an account. The app is small on purpose, so it can be read as an example of Bluetooth Classic (RFCOMM) with Kotlin coroutines and Jetpack Compose.

| Devices | Chat | No answer |
| :---: | :---: | :---: |
| <img src="docs/screenshots/devices.png" width="220" alt="Devices"> | <img src="docs/screenshots/chat.png" width="220" alt="Chat"> | <img src="docs/screenshots/failed.png" width="220" alt="No answer"> |

The screenshots come from the UI test. An emulator has no second phone nearby, so the test connects two chats with a pipe in place of Bluetooth. Everything above the connection is the real app.

## Features

- Chat with any paired phone. One phone waits, the other one connects.
- Asks for the Nearby devices permission and for Bluetooth, and says what is missing.
- The chat survives turning the phone, and shows when the other phone has left.
- Messages of any length arrive whole, with every letter and emoji.
- English and Turkish, light and dark, with the colors of the wallpaper on Android 12 and newer.

## Try it

You need two phones with Android 8 or newer.

1. Install the app on both: `./gradlew installDebug` with JDK 21, or open the project in Android Studio.
2. Tap **Pair another phone** and pair the two in the Bluetooth settings. This is needed only once.
3. On the first phone, tap **Wait for the other phone**.
4. On the second phone, tap the name of the first one.

If the second phone says that the first one doesn't answer, check that the first is still waiting and that both have the same version of the app.

## How it works

| File | What it does |
|---|---|
| [`BluetoothLink.kt`](app/src/main/java/com/halil/ozel/bluetoothchatapp/BluetoothLink.kt) | Opens a server socket or connects to one. Both phones use the same UUID, and that is how they find each other. |
| [`MessageStream.kt`](app/src/main/java/com/halil/ozel/bluetoothchatapp/MessageStream.kt) | Turns the stream of bytes into messages. Each one starts with its length. |
| [`ChatViewModel.kt`](app/src/main/java/com/halil/ozel/bluetoothchatapp/ChatViewModel.kt) | Keeps the connection, sends, receives and holds the state of the screen. |
| [`ChatScreens.kt`](app/src/main/java/com/halil/ozel/bluetoothchatapp/ChatScreens.kt) | The screens, in Compose. |
| [`MainActivity.kt`](app/src/main/java/com/halil/ozel/bluetoothchatapp/MainActivity.kt) | Permission and turning Bluetooth on. |

Two details that are easy to miss when you write something like this:

- `BluetoothServerSocket.accept` and `BluetoothSocket.connect` block their thread and can't be interrupted. Closing the socket is the only way to stop them, so the app does that when the coroutine is cancelled.
- One `read` is not one message. It can return half of it, or two at once.

## Tests

```bash
./gradlew testDebugUnitTest         # messages, connection and state
./gradlew connectedDebugAndroidTest # the screens, on a device or an emulator
```

The [Java version](https://github.com/halilozel1903/AndroidBluetoothChatApp/tree/31ff520fa900) with threads and a `Handler` is still in the history.

## Contributing

Issues and pull requests are welcome.

If this project helps you, you can [buy me a coffee](https://www.buymeacoffee.com/halilozel1903).

## License

[MIT](LICENSE)
