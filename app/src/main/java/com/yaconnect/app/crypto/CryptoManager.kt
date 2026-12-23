package com.yaconnect.app.crypto

import android.content.Context
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedData(
    val cipherText: String, // Base64
    val iv: String,          // Base64
    val signature: String,   // Base64
    val publicKey: String    // Base64
)

/**
 * Gère la sécurité de YA Connect :
 *  - Identité cryptographique sans numéro de téléphone (KeyPair EC / ECDSA).
 *  - Chiffrement symétrique E2EE (AES-256-GCM).
 *  - Empreinte d'identité et vérification d'intégrité des signatures.
 */
class CryptoManager(context: Context) {

    private val prefs = context.getSharedPreferences("ya_connect_crypto", Context.MODE_PRIVATE)
    val keyPair: KeyPair
    val fingerprint: String

    init {
        keyPair = loadOrGenerateKeyPair()
        fingerprint = calculateFingerprint(keyPair.public)
    }

    private fun loadOrGenerateKeyPair(): KeyPair {
        val savedPrivate = prefs.getString(PREF_PRIVATE_KEY, null)
        val savedPublic = prefs.getString(PREF_PUBLIC_KEY, null)

        return if (savedPrivate != null && savedPublic != null) {
            val kf = KeyFactory.getInstance("EC")
            val privSpec = PKCS8EncodedKeySpec(Base64.getDecoder().decode(savedPrivate))
            val pubSpec = X509EncodedKeySpec(Base64.getDecoder().decode(savedPublic))
            KeyPair(kf.generatePublic(pubSpec), kf.generatePrivate(privSpec))
        } else {
            val kpg = KeyPairGenerator.getInstance("EC")
            kpg.initialize(256)
            val newPair = kpg.generateKeyPair()

            val privBase64 = Base64.getEncoder().encodeToString(newPair.private.encoded)
            val pubBase64 = Base64.getEncoder().encodeToString(newPair.public.encoded)

            prefs.edit()
                .putString(PREF_PRIVATE_KEY, privBase64)
                .putString(PREF_PUBLIC_KEY, pubBase64)
                .apply()

            newPair
        }
    }

    private fun calculateFingerprint(publicKey: PublicKey): String {
        val md = MessageDigest.getInstance("SHA-256")
        val hash = md.digest(publicKey.encoded)
        val hex = hash.take(8).joinToString("") { "%02x".format(it) }
        return "ID-$hex"
    }

    fun sign(data: ByteArray): String {
        val dsa = Signature.getInstance("SHA256withECDSA")
        dsa.initSign(keyPair.private)
        dsa.update(data)
        return Base64.getEncoder().encodeToString(dsa.sign())
    }

    fun verify(data: ByteArray, signatureBase64: String, publicKeyBase64: String): Boolean {
        return runCatching {
            val pubSpec = X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyBase64))
            val pubKey = KeyFactory.getInstance("EC").generatePublic(pubSpec)
            val dsa = Signature.getInstance("SHA256withECDSA")
            dsa.initVerify(pubKey)
            dsa.update(data)
            dsa.verify(Base64.getDecoder().decode(signatureBase64))
        }.getOrDefault(false)
    }

    /**
     * Chiffre un texte clair avec AES-256-GCM et le signe avec la clé privée.
     */
    fun encryptAndSign(plainText: String): EncryptedData {
        val kg = KeyGenerator.getInstance("AES")
        kg.init(256)
        val secretKey = kg.generateKey()

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val plainBytes = plainText.toByteArray(Charsets.UTF_8)
        val encryptedBytes = cipher.doFinal(plainBytes)

        val combined = secretKey.encoded + encryptedBytes
        val cipherTextBase64 = Base64.getEncoder().encodeToString(combined)
        val ivBase64 = Base64.getEncoder().encodeToString(iv)

        val signature = sign(combined)
        val pubBase64 = Base64.getEncoder().encodeToString(keyPair.public.encoded)

        return EncryptedData(
            cipherText = cipherTextBase64,
            iv = ivBase64,
            signature = signature,
            publicKey = pubBase64
        )
    }

    /**
     * Déchiffre et vérifie l'intégrité de la signature.
     */
    fun decryptAndVerify(encryptedData: EncryptedData): String? {
        val combined = Base64.getDecoder().decode(encryptedData.cipherText)
        if (combined.size <= 32) return null

        val isValidSignature = verify(combined, encryptedData.signature, encryptedData.publicKey)
        if (!isValidSignature) return null

        val keyBytes = combined.copyOfRange(0, 32)
        val cipherBytes = combined.copyOfRange(32, combined.size)
        val secretKey: SecretKey = SecretKeySpec(keyBytes, "AES")

        val iv = Base64.getDecoder().decode(encryptedData.iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))

        val decryptedBytes = cipher.doFinal(cipherBytes)
        return String(decryptedBytes, Charsets.UTF_8)
    }

    companion object {
        private const val PREF_PRIVATE_KEY = "ec_private_key"
        private const val PREF_PUBLIC_KEY = "ec_public_key"
    }
}
