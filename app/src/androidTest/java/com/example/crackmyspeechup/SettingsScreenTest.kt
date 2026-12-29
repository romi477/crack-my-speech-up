package com.example.crackmyspeechup

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings by lazy { SettingsStore(context) }

    @Before @After fun clear() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Not a touch: the opening keyboard moves the buttons, and a touch can miss. */
    private fun click(text: String) = compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    private val checkMark get() = compose.onNodeWithContentDescription("Save language")
    private fun type(field: String, text: String) =
        compose.onNodeWithText(field).performScrollTo().performTextInput(text)

    @Test fun apiKeyIsSavedReplacedAndDeleted() {
        compose.setContent { SettingsScreen(settings, onClose = {}) }
        type("API key", "test-key")
        click("Save key")
        compose.onNodeWithText("Key saved: …st-key").assertExists()
        compose.onNodeWithText("test-key").assertDoesNotExist()
        assertEquals("test-key", settings.apiKey())
        click("Replace")
        type("API key", "another-key-2 ")
        click("Save key")
        assertEquals("another-key-2", settings.apiKey())
        compose.onNodeWithText("Key saved: …-key-2").assertExists()
        click("Delete key")
        assertNull(settings.apiKey())
        compose.onNodeWithText("Key saved", substring = true).assertDoesNotExist()
    }

    @Test fun titleIsCentered() {
        compose.setContent { SettingsScreen(settings, onClose = {}) }
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot()
        assertEquals((screen.left + screen.right).value, (title.left + title.right).value, 2f)
    }

    @Test fun nameAndVersionAreAtTheBottom() {
        compose.setContent { SettingsScreen(settings, onClose = {}) }
        compose.onNodeWithText("Version ", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Crack My Speech Up").assertIsDisplayed()
    }

    @Test fun doneSavesTheTypedKey() {
        var closed = 0
        compose.setContent { SettingsScreen(settings, onClose = { closed++ }) }
        type("API key", "test-key")
        click("Done")
        assertEquals("test-key", settings.apiKey())
        assertEquals(1, closed)
    }

    @Test fun onlyTheCheckMarkSavesALanguage() {
        var open by mutableStateOf(true)
        compose.setContent { if (open) SettingsScreen(settings, onClose = { open = false }) }
        listOf({ click("Done") }, { Espresso.closeSoftKeyboard(); Espresso.pressBack() }).forEach { close ->
            type("Add a language", "German")
            close()
            compose.runOnIdle { assertEquals(false, open) }
            open = true
            compose.onNodeWithText("German").assertDoesNotExist()
            checkMark.assertDoesNotExist()
        }
        assertEquals(listOf("English"), settings.languages)
    }

    @Test fun deletingTheKeyAlsoDropsTheTypedOne() {
        settings.saveApiKey("old")
        compose.setContent { SettingsScreen(settings, onClose = {}) }
        click("Replace")
        type("API key", "typed")
        click("Delete key")
        click("Done")
        assertNull(settings.apiKey())
    }

    @Test fun spokenLanguageIsSelected() {
        compose.setContent { SettingsScreen(settings, onClose = {}) }
        compose.onNodeWithText("Ukrainian").assertDoesNotExist()
        compose.onNode(hasText("English") and hasAnySibling(hasText("Russian"))).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("en", settings.spokenLanguage)
    }

    @Test fun languagesAreAddedRejectedAndDeleted() {
        compose.setContent { SettingsScreen(settings, onClose = {}) }
        checkMark.assertDoesNotExist()
        type("Add a language", " ")
        checkMark.assertDoesNotExist()
        type("Add a language", "English")
        checkMark.performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Already in the list").assertExists()
        type("Already in the list", "2")
        compose.onNodeWithText("Already in the list").assertDoesNotExist()
        checkMark.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(2, settings.languages.size)
        checkMark.assertDoesNotExist() // the field is empty again
        compose.onNodeWithContentDescription("Delete English").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, settings.languages.size)
    }
}
