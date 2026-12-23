# COMPOSITION & EXPLICATION DU CODE SOURCE (FICHIER PAR FICHIER)
**Projet YAConnect** | `com.yaconnect.app`

---

## 📁 1. Couche Interface Utilisateur (Jetpack Compose UI)

### `MainActivity.kt`
- **Rôle** : Point d'entrée de l'application Android. Initialise la base de données Room, le moteur MeshManager et gère la navigation entre les 7 écrans.

### `HomeScreen.kt`
- **Rôle** : Écran d'accueil principal. Gère la modification du pseudo (ex: `anon7124`), l'affichage de l'identité cryptographique (`ID-xxxx`), le bouton d'activation du réseau mesh et la liste des appareils proches.

### `ChatScreen.kt`
- **Rôle** : Salon de messagerie Bitchat / YA CONSULTING. Gère l'affichage des bulles, le sélecteur Globe 🌐, la prise de photo 📷, la galerie 🖼️, l'enregistrement vocal 🎤 et le choix du correspondant (Public `#mesh` vs Privé).

### `PeopleScreen.kt`
- **Rôle** : Écran de gestion des personnes. Affiche les téléphones découverts, les badges radio (Bluetooth/Wi-Fi), les favoris ⭐ et permet d'ajouter un correspondant à distance par son ID/Pseudo.

### `VerifyScreen.kt`
- **Rôle** : Écran de vérification d'identité physique par QR Code. Génère un QR code d'identité en temps réel et lance le scanner caméra.

### `AnnouncementsScreen.kt`
- **Rôle** : Écran d'annonces locales publiques diffusées sur le réseau mesh ou géolocalisées avec expiration (1, 3, 7 jours).

### `ChannelsScreen.kt`
- **Rôle** : Écran de sélection des canaux locaux (`#mesh`, `#geohash-local`, `#urgences`).

### `DiagnosticScreen.kt`
- **Rôle** : Tableau de bord de diagnostic technique en temps réel (compteurs de paquets envoyés, reçus, relayés, état radio et chiffrement E2EE).

---

## 📁 2. Couche Réseau & Transports (`com.yaconnect.app.transport`)

### `Transport.kt`
- **Rôle** : Interface commune définissant le contrat d'émission et de réception pour chaque radio.

### `TransportManager.kt`
- **Rôle** : Routeur d'aiguillage intelligent gérant le choix manuel ou automatique du mode de transport.

### `BleTransport.kt`
- **Rôle** : Transport Bluetooth Low Energy pour les messages textes et le relais mesh.

### `WifiTransport.kt`
- **Rôle** : Transport Wi-Fi Direct pour les transferts haut débit de photos et notes vocales.

### `InternetGcmTransport.kt`
- **Rôle** : Transport hybride Données Internet (4G/5G) et Cloud GCM.

### `LoraTransport.kt`
- **Rôle** : Modélisation radio longue portée (868 MHz).

### `InfraredTransport.kt`
- **Rôle** : Module d'expérimentation infrarouge via `ConsumerIrManager`.

---

## 📁 3. Couche Sécurité & Réseau Mesh

### `CryptoManager.kt`
- **Rôle** : Gestionnaire de sécurité basé sur Android Keystore (clés EC P-256, chiffrement AES-256-GCM et signatures ECDSA).

### `QrCodeGenerator.kt`
- **Rôle** : Générateur natif Kotlin créant l'image Bitmap du QR Code d'identité.

### `MeshManager.kt`
- **Rôle** : Moteur P2P gérant la découverte Google Nearby, le relais à 3 sauts (TTL) et la file d'attente hors-ligne.

### `CloudServerRelay.kt`
- **Rôle** : Relais serveur HTTP/Cloud et serveur local embarqué (port 8080).

### `YaNotificationHelper.kt`
- **Rôle** : Gestionnaire des notifications Push haute priorité réveillant l'écran même lorsque l'application est fermée.

---

## 📁 4. Couche Base de Données Room (SQLite)

### `Message.kt`, `MessageDao.kt`, `AppDatabase.kt`
- **Rôle** : Modèles de données et requêtes SQL Room pour la persistance locale des messages, le dédoublonnage (`messages_seen`) et la file hors-ligne (`pending_transmissions`).
