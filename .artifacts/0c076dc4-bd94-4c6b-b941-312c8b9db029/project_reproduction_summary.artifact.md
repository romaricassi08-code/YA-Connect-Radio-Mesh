# RAPPORT DE REPRODUCTION & VALIDATION DU PROJET — YA CONNECT

Ce document récapitule la mise en œuvre pas à pas des 5 étapes du prompt pour reproduire, compiler et valider le projet Android **YA Connect** (Messagerie Bluetooth Mesh + Internet Firebase & FCM).

---

## 📌 ÉTAPE 1 : Détection BLE & P2P (Nearby Connections)
- **Manifeste** : Ajout des permissions `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `NEARBY_WIFI_DEVICES`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` et `INTERNET` sans restrictions `maxSdkVersion`.
- **Runtime** : Demande dynamique des permissions selon l'API Android (`Build.VERSION.SDK_INT`).
- **Service ID Identique** : `SERVICE_ID = "com.yaconnect.app.mesh"` partagé par l'Advertising et la Discovery.
- **Fiabilité** : Ajout d'un rafraîchissement périodique du scan BLE (toutes les 12 secondes) pour empêcher l'antenne Android d'entrer en veille.

---

## 🔗 ÉTAPE 2 : Connexion P2P & Reconnexion Automatique
- **Handshake Serveur/Client** : Acceptation explicite `acceptConnection` sur les deux téléphones lors de la détection `onEndpointFound`.
- **Auto-guérison** : Planification d'une reconnexion automatique différée (`scheduleReconnection`) en cas de déconnexion fortuite.
- **Statut en temps réel** : Affichage de l'état radio (`Connecté`, `Recherche d'appareils...`) et du statut Cloud Firebase.

---

## 💬 Étape 3 : Messages, MTU, Multimédia & Anti-Doublons
- **Quota Multimédia** : Extension du transport BLE/P2P à 5 Mo pour supporter les photos compressées (600px JPEG) et les notes vocales AAC/MP4.
- **Déchiffrement E2EE** : Chiffrement symétrique **AES-256-GCM** avec IV unique et signatures numériques **ECDSA** (Android Keystore `ID-xxxx`).
- **Anti-doublons** : Filtrage atomique par la table Room `messages_seen` garantissant qu'un message reçu simultanément par Bluetooth et Internet n'est affiché qu'une seule fois.
- **Suppression** : Option de suppression individuelle 🗑️ et d'effacement complet de la discussion.

---

## ☁️ ÉTAPE 4 : Internet & Serveur Cloud Firebase
- **Configuration** : Intégration du fichier officiel `google-services.json` (`ya-connect-d06e0`) et du plugin Google Services.
- **Authentification & Firestore** : Connexion anonyme `signInAnonymously()` et synchronisation des messages E2EE en temps réel via la collection Firestore `messages`.
- **Relais Local & Sous-réseau** : Serveur HTTP embarqué sur le port 8080 pour la communication locale Wi-Fi / Hotspot.

---

## 🔔 ÉTAPE 5 : Notifications FCM & Canal Android
- **Jeton FCM** : Récupération et mise à jour automatique du token Push FCM dans Firestore sous `users/{uid}/fcmToken`.
- **Canal Haute Priorité** : Création du canal `ya_connect_mesh_channel` (`IMPORTANCE_HIGH`) avec vibration et bannière d'alerte sur écran verrouillé.
- **Validation Coût** : Confirmation que l'envoi de notifications Push FCM est **100% gratuit et illimité** sur le plan gratuit **Spark** de Firebase (pas besoin de forfait Blaze).

---

### 📊 Validation Finale
- **Tests unitaires** : `7/7` passés (`app:testDebugUnitTest`).
- **Compilation APK** : `BUILD SUCCESSFUL` (`app:assembleDebug`).
- **Fichier APK** : `app/build/outputs\apk\debug\app-debug.apk`
