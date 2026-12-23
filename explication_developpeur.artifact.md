# DOCUMENTATION TECHNIQUE DÉVELOPPEUR — YA CONNECT RADIO MESH
**YA CONSULTING** | Architecture, Protocoles & Sécurité P2P / Mesh

---

## 📌 1. Vue d'Ensemble & Stack Technique
- **Projet** : `YAConnect` (`com.yaconnect.app`)
- **Plateforme** : Android (`minSdk = 26`, `targetSdk = 37`, Java 11/17)
- **UI Framework** : Jetpack Compose Material 3 avec thématique personnalisée YA CONSULTING
- **Radio P2P & Découverte** : Google Nearby Connections API (`play-services-nearby:19.5.1`) en mode `P2P_CLUSTER`
- **Base de Données Locale** : Room Database 2.8.5 avec KSP
- **Cryptographie** : Android Keystore, EC P-256 (ECDSA), AES-256-GCM, SHA-256

---

## 🏗️ 2. Architecture Multitransport & Aiguillage (`TransportManager.kt`)
L'application implémente le **Pattern Stratégie** à travers l'interface commune `Transport.kt`.

### Les 4 Modules de Transport :
1. **`BleTransport.kt`** : Bluetooth Low Energy pour la découverte de voisins, les trames textes et le relais mesh.
2. **`WifiTransport.kt`** : Wi-Fi Direct (P2P Wi-Fi) haut débit pour les photos et vocaux.
3. **`InternetGcmTransport.kt`** : Module hybride Cloud via `ConnectivityManager` et `CloudServerRelay.kt`.
4. **`LoraTransport.kt`** : Modélisation radio longue portée pour modules externes (868 MHz).
5. **`InfraredTransport.kt`** : Détection de l'émetteur IR via `ConsumerIrManager` et impulsions à 38 kHz.

---

## 🔒 3. Modèle Sécurité & Cryptographie (`CryptoManager.kt`)
- **Identité** : Paire de clés sur Courbe Elliptique `EC P-256` générée localement. Clé privée conservée dans le **Android Keystore** matériel (non exportable).
- **Chiffrement E2EE** : Chiffrement symétrique **AES-256-GCM** avec vecteur d'initialisation (IV / Nonce) unique par message.
- **Intégrité** : Signatures numériques **SHA256withECDSA** apposées sur chaque paquet chiffré.

---

## 🕸️ 4. Protocole de Relais Mesh
- **Trame JSON** : Contient `id` (UUID-v4), `author`, `text` (payload chiffré), `timestamp`, `ttl` (initial = 3).
- **Relais** : Décrémentation du TTL à chaque saut. Rejet si `ttl <= 0`.
- **Anti-Doublons** : Table Room `messages_seen` pour éliminer de façon atomique tout message déjà vu.
- **File Hors-Ligne** : Table Room `pending_transmissions` pour la retransmission différée (*Store and Forward*).
