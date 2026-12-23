# Architecture et protocole mesh

## Vue d’ensemble

```mermaid
flowchart TD
    UI[Compose : accueil, chat, diagnostic]
    APP[MainActivity : navigation et permissions]
    M[MeshManager : Nearby, file d’attente, relais]
    N[Nearby Connections : P2P_CLUSTER]
    DB[(Room / SQLite)]
    A[Appareil A]
    B[Appareil B]
    C[Appareil C]
    UI --> APP
    APP --> M
    APP --> DB
    M <--> N
    M <--> DB
    A <-->|radio de proximité| B
    B <-->|radio de proximité| C
```

Chaque téléphone utilise Nearby Connections pour publier et découvrir simultanément le même identifiant de service. Les demandes entrantes sont acceptées automatiquement dans ce prototype. Nearby gère le transport direct ; Room garde les messages, les identifiants reçus et la file d’attente.

## Format du message

Un paquet JSON contient `id` (UUID), `author`, `text`, `timestamp` (millisecondes Unix) et `ttl`. Le transport est « Nearby Connections ». Le statut local n’est pas transmis comme une preuve de réception.

## Relais

1. À l’envoi, le téléphone génère un UUID, attribue un TTL initial de 3, enregistre le message et son identifiant vu, puis le met dans la file.
2. Sans voisin connecté, il reste en attente dans Room. À la connexion d’un pair, la file est renvoyée.
3. À la réception, Room insère l’UUID avec la règle IGNORE. Si l’UUID existe déjà, le paquet est ignoré. Sinon, le message est enregistré et affiché.
4. Si le TTL reçu est supérieur à 1, le téléphone ajoute une transmission avec le même UUID et un TTL diminué de 1. Elle est envoyée aux pairs connectés sauf l’émetteur immédiat.
5. À TTL 1, le message est affiché mais ne repart pas. La conservation temporaire des UUID vus (sept jours) empêche les boucles et les doublons.

Pour le parcours A→B→C, B reçoit le message de A et le relaie vers C si C est connecté à B. La livraison dépend de la topologie radio réelle ; P2P Cluster permet plusieurs connexions entre appareils à portée, mais n’assure pas une route garantie.

## Fichiers du code

- `Message.kt` : entités Room des messages, identifiants vus et transmissions à faire.
- `MessageDao.kt` : requêtes et écritures asynchrones de la base.
- `AppDatabase.kt` : configuration de la base SQLite locale.
- `MeshManager.kt` : publicité/découverte Nearby, connexions, stockage en attente, anti-doublons, TTL et statistiques.
- `HomeScreen.kt` : pseudo, état radio et liste des pairs détectés.
- `ChatScreen.kt` : conversation locale et envoi de messages.
- `DiagnosticScreen.kt` : état et compteurs de la session.
- `MainActivity.kt` : permissions, navigation et durée de vie du gestionnaire.
