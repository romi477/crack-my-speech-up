package com.example.crackmyspeechup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import org.json.JSONArray
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

const val DEFAULT_MODEL = "claude-haiku-5-5"

/** tinyasr code to English name. The bundled model also knows Ukrainian, which the user does not need. */
val SPOKEN_LANGUAGES = linkedMapOf("ru" to "Russian", "en" to "English")

/** The name of the choice that is stored as null. */
internal const val NO_TRANSLATION = "No translation"

internal const val PREFS_NAME = "settings"
internal const val KEY_ALIAS = "api_key"
private const val CIPHER = "AES/GCM/NoPadding"

/** Returns null if [name] is blank or already in the list. */
fun addLanguage(list: List<String>, name: String): List<String>? {
    val trimmed = name.trim()
    return if (trimmed.isEmpty() || list.any { it.equals(trimmed, ignoreCase = true) }) null else list + trimmed
}

interface AppSettings {
    /** A blank value restores [DEFAULT_MODEL]. */
    var model: String
    /** A key of [SPOKEN_LANGUAGES]. */
    var spokenLanguage: String
    val languages: List<String>
    /** Null means no translation. */
    var defaultLanguage: String?
    /** The texts on the main screen, kept until the app is closed. */
    var recognized: String
    var result: String
    /** The key of [SPOKEN_LANGUAGES] that [recognized] was recognized in, or null. */
    var recognizedLanguage: String?
    fun addLanguage(name: String): Boolean
    fun deleteLanguage(name: String)
    fun apiKey(): String?
    fun saveApiKey(key: String)
    fun deleteApiKey()
}

class SettingsStore(context: Context) : AppSettings {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var model: String
        get() = prefs.getString("model", null) ?: DEFAULT_MODEL
        set(value) = prefs.edit { putString("model", value.trim().ifEmpty { null }) }

    override var spokenLanguage: String
        get() = prefs.getString("spoken_language", null)?.takeIf { it in SPOKEN_LANGUAGES } ?: "ru"
        set(value) = prefs.edit { putString("spoken_language", value) }

    override var languages: List<String>
        get() = prefs.getString("languages", null)?.let { json ->
            JSONArray(json).let { array -> List(array.length(), array::getString) }
        } ?: listOf("English")
        private set(value) = prefs.edit { putString("languages", JSONArray(value).toString()) }

    override var defaultLanguage: String?
        get() = prefs.getString("default_language", null)
        set(value) = prefs.edit { putString("default_language", value) }

    override var recognized: String
        get() = prefs.getString("recognized", null) ?: ""
        set(value) = prefs.edit { putString("recognized", value) }

    override var result: String
        get() = prefs.getString("result", null) ?: ""
        set(value) = prefs.edit { putString("result", value) }

    override var recognizedLanguage: String?
        get() = prefs.getString("recognized_language", null)?.takeIf { it in SPOKEN_LANGUAGES }
        set(value) = prefs.edit { putString("recognized_language", value) }

    override fun addLanguage(name: String): Boolean {
        languages = addLanguage(languages, name) ?: return false
        return true
    }

    override fun deleteLanguage(name: String) {
        languages = languages - name
        if (defaultLanguage == name) defaultLanguage = null
    }

    override fun apiKey(): String? {
        val (iv, encrypted) = prefs.getString("api_key", null)?.split(":")?.map { Base64.decode(it, Base64.NO_WRAP) }
            ?: return null
        return try {
            val key = secretKey() ?: return null
            val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }
            String(cipher.doFinal(encrypted))
        } catch (_: GeneralSecurityException) {
            null // the Keystore key was lost or replaced: the user enters the API key again
        }
    }

    override fun saveApiKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, createSecretKey()) }
        val parts = listOf(cipher.iv, cipher.doFinal(trimmed.toByteArray()))
        prefs.edit { putString("api_key", parts.joinToString(":") { Base64.encodeToString(it, Base64.NO_WRAP) }) }
    }

    override fun deleteApiKey() = prefs.edit { remove("api_key") }

    private fun secretKey(): SecretKey? =
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey(KEY_ALIAS, null) as SecretKey?

    /** Replaces any existing key, so saving also works after the old one was damaged. */
    private fun createSecretKey(): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            generateKey()
        }
}
