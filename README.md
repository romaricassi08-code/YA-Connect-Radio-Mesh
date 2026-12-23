# 📱 YA Connect • Radio Mesh & Cloud Messaging
**Développé pour YA CONSULTING** | Projet BTS Informatique

---

## 🌟 Présentation du Projet
**YA Connect** est une application mobile Android de messagerie décentralisée et sécurisée. Elle a été conçue pour fonctionner dans deux contextes opérationnels complémentaires :
1. **Réseau Mesh Autonome (Hors-Ligne)** : Permet aux utilisateurs proches (en zone blanche, sans Internet ni carte SIM) de communiquer en temps réel de proche en proche grâce aux ondes radio locales (**Bluetooth Low Energy** et **Wi-Fi Direct** via l'API Google Nearby Connections).
2. **Relais Cloud Internet (Longue Distance)** : Permet de relier des utilisateurs situés dans des villes différentes via un serveur Cloud centralisé (**Firebase Auth & Firestore**), avec des notifications Push **FCM**.

---

## 🚀 Fonctionnalités Clés
- 📶 **Découverte P2P Automatique** : Détection instantanée des appareils proches en moins de 2 secondes.
- 💬 **Canaux Publics & Privés (E2EE)** : Discussions sur le canal `#mesh` ou en conversation privée chiffrée.
- 🔒 **Sécurité Cryptographique de Bout en Bout** : Chiffrement symétrique **AES-256-GCM** et signatures **ECDSA** (Courbe Elliptique `EC P-256`) adossées au coffre-fort matériel **Android Keystore**.
- 📷 **Multimédia Fluide** : Envoi de photos compressées et de notes vocales 🎤 avec lecteur audio intégré (**▶️/⏸️**).
- 🗑️ **Gestion des Messages** : Suppression individuelle de messages et effacement complet de l'historique.
- 🔍 **Certification d'Identité & Installation par QR Code** : Génération et scan de QR Codes pour vérifier l'identité physique d'un correspondant ou télécharger et installer l'APK directement **sans câble USB**.

---

## 🛠️ Stack Technique
- **Langage** : Kotlin 1.9+ / 2.0+
- **Interface Utilisateur** : Jetpack Compose & Material 3
- **Architecture** : MVVM, Clean Architecture, Pattern Stratégie (`TransportManager`)
- **Réseau Local** : Google Play Services Nearby Connections (`P2P_CLUSTER`)
- **Persistance** : Room Database (SQLite) pour le stockage local et la file d'attente hors-ligne (*Store and Forward*)
- **Cloud & Auth** : Firebase Authentication (Anonyme) & Cloud Firestore

---

## 📲 Installation de l'Application par QR Code
Pour installer YA Connect sur un téléphone Android sans brancher de câble USB :
1. Ouvrez l'appareil photo de votre téléphone ou un lecteur de QR code.
2. Scannez le **QR Code officiel d'installation de l'APK** affiché sur la page web du projet.
3. Téléchargez le fichier `app-debug.apk` et autorisez l'installation depuis cette source si demandé.
4. Lancez l'application, entrez votre pseudo et commencez à discuter !

---

## 👥 Organisation
* **Entreprise** : YA CONSULTING
* **Plateforme** : Android (minSdk 26, targetSdk 37)
