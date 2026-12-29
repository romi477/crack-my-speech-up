package com.example.crackmyspeechup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.security.KeyStore
import javax.crypto.KeyGenerator

class SettingsStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun prefs() = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private fun store() = SettingsStore(context)

    @Before @After fun clear() { prefs().edit().clear().commit() }

    @Test fun defaults() {
        val s = store()
        assertEquals("claude-haiku-5-5", s.model)
        assertEquals("ru", s.spokenLanguage)
        assertEquals(listOf("English"), s.languages)
        assertNull(s.defaultLanguage)
        assertNull(s.apiKey())
    }

    @Test fun valuesSurviveRestart() {
        store().apply {
            model = "other-model"
            spokenLanguage = "en"
            assertTrue(addLanguage("Portuguese, Brazilian"))
            assertFalse(addLanguage("ENGLISH"))
            defaultLanguage = "Portuguese, Brazilian"
            recognized = "привет"
            result = "Привет."
            recognizedLanguage = "en"
        }
        val s = store()
        assertEquals("other-model", s.model)
        assertEquals("en", s.spokenLanguage)
        assertEquals(listOf("English", "Portuguese, Brazilian"), s.languages)
        assertEquals("Portuguese, Brazilian", s.defaultLanguage)
        assertEquals("привет", s.recognized)
        assertEquals("Привет.", s.result)
        assertEquals("en", s.recognizedLanguage)
    }

    @Test fun aSavedLanguageThatIsNoLongerOfferedIsIgnored() {
        store().apply { spokenLanguage = "uk"; recognizedLanguage = "uk" }
        assertEquals("ru", store().spokenLanguage)
        assertNull(store().recognizedLanguage)
    }

    @Test fun deletingDefaultLanguageClearsIt() {
        store().apply {
            defaultLanguage = "English"
            deleteLanguage("English")
        }
        assertNull(store().defaultLanguage)
        assertEquals(emptyList<String>(), store().languages)
    }

    @Test fun blankModelRestoresDefault() {
        store().model = "other-model"
        store().model = " "
        assertEquals(DEFAULT_MODEL, store().model)
    }

    @Test fun apiKeyIsTrimmedAndStoredEncrypted() {
        store().saveApiKey(" test-key\n")
        assertEquals("test-key", store().apiKey())
        assertFalse(prefs().all.toString().contains("test-key"))
        store().deleteApiKey()
        assertNull(store().apiKey())
    }

    @Test fun unusableEncryptionKeyIsReplacedWhenSaving() {
        store().saveApiKey("test-key")
        // A key of the wrong kind under the same name fails like a damaged one.
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN).build())
            generateKey()
        }
        assertNull(store().apiKey())
        store().saveApiKey("second")
        assertEquals("second", store().apiKey())
    }

    @Test fun lostEncryptionKeyCountsAsNoApiKey() {
        store().saveApiKey("test-key")
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS)
        assertNull(store().apiKey())
        store().saveApiKey("second")
        assertEquals("second", store().apiKey())
    }
}
