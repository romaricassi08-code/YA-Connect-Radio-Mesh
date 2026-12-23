# Limites connues

- Pas de LoRa, FSK, SDR, serveur ou service Internet.
- Nearby Connections dépend de Google Play services et de Bluetooth/Wi-Fi disponibles. Portée, stabilité et appareils simultanément joignables varient selon le téléphone, l’environnement et la version Android.
- Le relais A→B→C doit être vérifié avec trois téléphones. Une découverte réussie ne garantit pas le transfert, et aucune route ne peut relayer si le téléphone intermédiaire n’est plus connecté.
- Android peut suspendre ou limiter les radios en arrière-plan. YA Connect arrête la découverte lorsque l’activité passe en arrière-plan ; garder l’application au premier plan pendant la démonstration.
- Le statut **Envoyé** signifie que Nearby a accepté la remise au transport, pas que le destinataire final l’a reçu. **Reçu** est constaté uniquement sur le téléphone destinataire.
- Les compteurs de diagnostic sont temporaires et repartent à zéro au redémarrage.
- Les UUID vus sont conservés sept jours ; après ce délai, une très ancienne retransmission pourrait être acceptée de nouveau.
- Le transport Nearby est chiffré par la bibliothèque, mais ce prototype ne vérifie pas l’identité des pairs, n’a pas de chiffrement de bout en bout et n’a pas de base chiffrée.
- Les messages en attente sont conservés localement et renvoyés à la reconnexion ; aucun accusé de réception de bout en bout n’est synchronisé vers l’expéditeur.
- Permissions variables selon Android 8 à 14 et les versions ultérieures. L’utilisateur peut les refuser, ce qui empêche la recherche radio.
