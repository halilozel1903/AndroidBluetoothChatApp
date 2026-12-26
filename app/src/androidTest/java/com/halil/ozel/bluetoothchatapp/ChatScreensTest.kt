package com.halil.ozel.bluetoothchatapp

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test

/** Uses the real screens on this phone. The second phone is another chat in the same process. */
@OptIn(ExperimentalTestApi::class)
class ChatScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val links = PipeLink.pair(Peer("Pixel 7", "02:00:00:00:00:01"), Peer("Galaxy S25", "02:00:00:00:00:02"))
    private val chat = ChatViewModel(links.first)
    private val other = ChatViewModel(links.second)

    @Test
    fun chatWithTheOtherPhone() {
        chat.refreshPeers()
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent { ChatTheme(dynamicColor = false) { ChatApp(chat, onPair = {}) } }
        screenshot("devices")

        compose.onNodeWithText("Galaxy S25").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Try again"), 5_000)
        screenshot("failed")

        other.listen()
        compose.onNodeWithText("Try again").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Connected"), 5_000)
        say("Can you read this?")
        answer("Yes, and there is no internet up here")
        say("That's what Bluetooth is for")
        answer("See you at the top!")
        screenshot("chat")

        other.leave()
        compose.waitUntilAtLeastOneExists(hasText("Disconnected"), 5_000)
        compose.onNodeWithText("Leave").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Wait for the other phone"), 5_000)
    }

    private fun say(text: String) {
        compose.onNodeWithText("Message").performTextInput(text)
        compose.onNodeWithText("Send").performClick()
        compose.waitUntil(5_000) { other.state.value.messages.lastOrNull()?.text == text }
    }

    private fun answer(text: String) {
        other.send(text)
        compose.waitUntilAtLeastOneExists(hasText(text), 5_000)
    }

    /** `.github/scripts/screenshots.sh` copies the files from the device. */
    private fun screenshot(name: String) {
        compose.waitForIdle()
        Thread.sleep(700)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File(instrumentation.targetContext.getExternalFilesDir(null), "$name.png")
        file.outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
