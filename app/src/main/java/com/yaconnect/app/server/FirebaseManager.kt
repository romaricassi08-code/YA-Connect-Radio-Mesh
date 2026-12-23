package com.yaconnect.app.server

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fichier : FirebaseManager.kt - Gestionnaire officiel de connexion, messages Firestore temps réel et notifications FCM.
 */
class FirebaseManager(private val context: Context) {

    companion object {
        private const val TAG = "YAConnect_Firebase"
    }

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val _firebaseStatus = MutableStateFlow("Hors ligne (Firebase non connecté)")
    val firebaseStatus: StateFlow<String> = _firebaseStatus.asStateFlow()

    private val _currentUserUid = MutableStateFlow<String?>(null)
    val currentUserUid: StateFlow<String?> = _currentUserUid.asStateFlow()

    private val _fcmToken = MutableStateFlow<String?>(null)
    val fcmToken: StateFlow<String?> = _fcmToken.asStateFlow()

    /**
     * Étape 2 : Connecte l'utilisateur au serveur Firebase avec un identifiant unique (UID) et enregistre sa présence.
     */
    fun signInAndRegisterUser(pseudo: String) {
        _firebaseStatus.value = "Connexion Firebase en cours..."
        Log.d(TAG, "[ÉTAPES 2 FIREBASE] Authentification Firebase pour le pseudo: $pseudo")

        runCatching {
            auth.signInAnonymously()
                .addOnSuccessListener { authResult ->
                    val user = authResult.user
                    val uid = user?.uid ?: "UID_ANONYME"
                    _currentUserUid.value = uid

                    Log.d(TAG, "[ÉTAPES 2 FIREBASE] Authentification réussie ! UID unique: $uid")
                    _firebaseStatus.value = "Connecté à Firebase Cloud ☁️ (UID: ${uid.take(8)})"

                    val userData = mapOf(
                        "uid" to uid,
                        "pseudo" to pseudo,
                        "onlineStatus" to true,
                        "lastSeen" to System.currentTimeMillis()
                    )

                    firestore.collection("users")
                        .document(uid)
                        .set(userData, SetOptions.merge())
                        .addOnSuccessListener {
                            Log.d(TAG, "[ÉTAPES 2 FIREBASE] Profil utilisateur $pseudo enregistré dans Firestore.")
                            registerAndSaveFcmToken(uid)
                        }
                        .addOnFailureListener { err ->
                            Log.e(TAG, "[ÉTAPES 2 FIREBASE] Échec Firestore : ${err.message}", err)
                            _firebaseStatus.value = "Erreur Firestore: ${err.message ?: "Échec d'écriture"}"
                        }
                }
                .addOnFailureListener { err ->
                    Log.e(TAG, "[ÉTAPES 2 FIREBASE] Échec Auth : ${err.message}", err)
                    _firebaseStatus.value = "Erreur Firebase Auth: ${err.message ?: "Échec de connexion"}"
                }
        }.onFailure { err ->
            Log.e(TAG, "[ÉTAPES 2 FIREBASE] Firebase non configuré : ${err.message}")
            _firebaseStatus.value = "Firebase non configuré (Ajoutez google-services.json)"
        }
    }

    /**
     * Étape 3 : Dépôt d'un message chiffré E2EE sur Firestore Cloud.
     */
    fun sendEncryptedMessageToFirestore(messageId: String, author: String, cipherTextPayload: String) {
        val uid = _currentUserUid.value ?: "ANONYME"
        val messageDoc = mapOf(
            "id" to messageId,
            "author" to author,
            "senderUid" to uid,
            "text" to cipherTextPayload,
            "timestamp" to System.currentTimeMillis(),
            "ttl" to 3
        )

        Log.d(TAG, "[ÉTAPES 3 MESSAGES CLOUD] Envoi du message chiffré E2EE ($messageId) vers Firestore...")

        runCatching {
            firestore.collection("messages")
                .document(messageId)
                .set(messageDoc)
                .addOnSuccessListener {
                    Log.d(TAG, "[ÉTAPES 3 MESSAGES CLOUD] Message $messageId déposé avec succès sur Firestore.")
                }
                .addOnFailureListener { err ->
                    Log.e(TAG, "[ÉTAPES 3 MESSAGES CLOUD] Échec de dépôt du message sur Firestore : ${err.message}", err)
                }
        }
    }

    /**
     * Étape 3 : Écoute en temps réel des messages entrants déposés sur Firestore Cloud.
     */
    fun listenForIncomingFirestoreMessages(
        onMessageReceived: (id: String, author: String, payloadText: String, timestamp: Long) -> Unit
    ) {
        Log.d(TAG, "[ÉTAPES 3 MESSAGES CLOUD] Démarrage de l'écouteur Firestore en temps réel...")
        runCatching {
            firestore.collection("messages")
                .addSnapshotListener { snapshot: QuerySnapshot?, error: FirebaseFirestoreException? ->
                    if (error != null) {
                        Log.e(TAG, "[ÉTAPES 3 MESSAGES CLOUD] Erreur écouteur Firestore : ${error.message}", error)
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        for (dc in snapshot.documentChanges) {
                            if (dc.type == DocumentChange.Type.ADDED) {
                                val doc = dc.document
                                val id = doc.getString("id") ?: doc.id
                                val author = doc.getString("author") ?: "Ami Cloud"
                                val textPayload = doc.getString("text") ?: continue
                                val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()

                                Log.d(TAG, "[ÉTAPES 3 MESSAGES CLOUD] Nouveau message Cloud détecté en temps réel ($id) de $author")
                                onMessageReceived(id, author, textPayload, timestamp)
                            }
                        }
                    }
                }
        }
    }

    /**
     * Étape 4 : Enregistrement et mise à jour du jeton FCM Push de l'utilisateur.
     */
    private fun registerAndSaveFcmToken(uid: String) {
        Log.d(TAG, "[ÉTAPES 4 NOTIFICATIONS FCM] Récupération du jeton FCM Push...")
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    _fcmToken.value = token
                    Log.d(TAG, "[ÉTAPES 4 NOTIFICATIONS FCM] Jeton FCM récupéré avec succès : ${token.take(15)}...")

                    val tokenData = mapOf(
                        "fcmToken" to token,
                        "updatedAt" to System.currentTimeMillis()
                    )

                    firestore.collection("users")
                        .document(uid)
                        .set(tokenData, SetOptions.merge())
                        .addOnSuccessListener {
                            Log.d(TAG, "[ÉTAPES 4 NOTIFICATIONS FCM] Jeton FCM associé à l'utilisateur $uid dans Firestore.")
                        }
                }
                .addOnFailureListener { err ->
                    Log.e(TAG, "[ÉTAPES 4 NOTIFICATIONS FCM] Échec de récupération du jeton FCM : ${err.message}", err)
                }
        }
    }
}
