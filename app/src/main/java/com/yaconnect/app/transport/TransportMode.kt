package com.yaconnect.app.transport

/**
 * Mode de sélection du transport radio et réseau (Globe 🌐) :
 * Permet de choisir entre Bluetooth, Wi-Fi Direct, le choix Automatique ou l'option Données Internet & GCM Cloud.
 * Fichier : TransportMode.kt - Définit les modes de sélection radio et l'option Données Internet & GCM.
 */
enum class TransportSelectionMode(
    val label: String,
    val description: String,
    val icon: String
) {
    AUTOMATIC(
        label = "Automatique",
        description = "Choix dynamique intelligent (Bluetooth / Wi-Fi selon disponibilité)",
        icon = "🌐"
    ),
    BLUETOOTH_ONLY(
        label = "Bluetooth Seul",
        description = "Communication via Bluetooth uniquement (Portée ~10-30m)",
        icon = "📶"
    ),
    WIFI_ONLY(
        label = "Wi-Fi Direct Seul",
        description = "Communication via Wi-Fi Direct uniquement (Haut débit ~100m)",
        icon = "📡"
    ),
    INTERNET_GCM(
        label = "Données Internet & GCM",
        description = "Option Hybride Cloud (4G/5G/Wi-Fi Internet & Notifications GCM)",
        icon = "☁️"
    )
}
