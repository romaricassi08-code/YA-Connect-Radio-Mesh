# Fiche de tests

## Conditions de mesure

Renseigner le modèle/version Android, l’état du Wi-Fi/Bluetooth, l’emplacement, l’heure et la distance mesurée. Pour le taux de réussite, répéter chaque envoi 10 fois : messages reçus / messages envoyés. Le délai se mesure entre l’appui sur Envoyer et l’apparition du message sur le destinataire. Ne pas inscrire de mesures estimées.

| Scénario | Appareils | Distance | Résultat observé | Temps de livraison | Taux de réussite |
|---|---|---:|---|---:|---:|
| Vérification visuelle de l’accueil et chat | Émulateur | N/A | Compilation debug réussie ; à vérifier sur émulateur | N/A | N/A |
| Découverte et connexion directe A↔B | 2 téléphones Android | À mesurer | À relever | À mesurer | À mesurer / 10 |
| Envoi d’un message direct A→B | 2 téléphones Android | À mesurer | À relever | À mesurer | À mesurer / 10 |
| Mise en attente sans voisin puis renvoi à la reconnexion | 2 téléphones Android, déconnexion temporaire | À mesurer | À relever | À mesurer | À mesurer / 10 |
| Relais A→B→C, A hors de portée de C | 3 téléphones Android | A-B et B-C : à mesurer ; A-C : hors portée | À relever : C doit afficher le message avec le même UUID | À mesurer | À mesurer / 10 |
| Anti-doublons lors d’une réception répétée | 3 téléphones Android | À mesurer | À relever : un seul affichage et un seul relais par téléphone | N/A | À mesurer / 10 |
| Limite TTL | 4 téléphones Android en chaîne | À mesurer | À relever : relais arrêté lorsque le TTL atteint 0 | À mesurer | À mesurer / 10 |
| Autorisation refusée puis accordée dans les paramètres | 1 téléphone par version Android ciblée | N/A | À relever pour Android 8, 10, 12, 13 et 14 | N/A | N/A |

**État actuel :** la compilation `:app:assembleDebug` réussit. Les résultats radio, distances, délais et taux restent à mesurer sur le matériel de démonstration ; ils ne sont pas déclarés réussis par défaut.
