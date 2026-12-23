package com.yaconnect.app

import android.content.ContextWrapper
import android.content.SharedPreferences
import com.yaconnect.app.crypto.CryptoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoManagerTest {

    private class FakeSharedPreferences : SharedPreferences {
        private val map = mutableMapOf<String, String>()

        private inner class FakeEditor : SharedPreferences.Editor {
            override fun putString(key: String, value: String?): SharedPreferences.Editor {
                if (value != null) map[key] = value else map.remove(key)
                return this
            }
            override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor = this
            override fun putInt(key: String, value: Int) = this
            override fun putLong(key: String, value: Long) = this
            override fun putFloat(key: String, value: Float) = this
            override fun putBoolean(key: String, value: Boolean) = this
            override fun remove(key: String) = this
            override fun clear() = this
            override fun commit() = true
            override fun apply() {}
        }

        override fun getAll(): MutableMap<String, *> = map
        override fun getString(key: String, defValue: String?): String? = map[key] ?: defValue
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? = null
        override fun getInt(key: String, defValue: Int): Int = defValue
        override fun getLong(key: String, defValue: Long): Long = defValue
        override fun getFloat(key: String, defValue: Float): Float = defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = defValue
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = FakeEditor()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    private class FakeContext : ContextWrapper(null) {
        private val prefs = FakeSharedPreferences()
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
    }

    @Test
    fun cryptoManager_generatesIdentityAndFingerprint() {
        val cryptoManager = CryptoManager(FakeContext())
        assertNotNull(cryptoManager.fingerprint)
        assertTrue(cryptoManager.fingerprint.startsWith("ID-"))
    }

    @Test
    fun cryptoManager_encryptsAndDecryptsSuccessfully() {
        val cryptoManager = CryptoManager(FakeContext())
        val originalText = "Message confidentiel mesh sans Internet"

        val encrypted = cryptoManager.encryptAndSign(originalText)
        assertNotNull(encrypted.cipherText)
        assertNotNull(encrypted.signature)

        val decrypted = cryptoManager.decryptAndVerify(encrypted)
        assertEquals(originalText, decrypted)
    }
}
