package com.yaconnect.app.transport

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.merge

/**
 * Gestionnaire de transport intelligent :
 * Choisit automatiquement la meilleure technologie de transport selon le type, le mode sélectionné (Globe 🌐) et la disponibilité.
 */
class TransportManager(
    val transports: List<Transport>
) {
    val bleTransport: Transport? = transports.firstOrNull { it.type == TransportType.BLE }
    val wifiTransport: Transport? = transports.firstOrNull { it.type == TransportType.WIFI_DIRECT && it !is InternetGcmTransport }
    val internetGcmTransport: Transport? = transports.filterIsInstance<InternetGcmTransport>().firstOrNull()
    val loraTransport: Transport? = transports.firstOrNull { it.type == TransportType.LORA }

    /** Écoute unifiée des messages arrivant de tous les transports actifs. */
    val incomingPayloads: Flow<DataPayload> = transports.map { it.incomingPayloads }.merge()

    suspend fun startAll() {
        transports.forEach { it.start() }
    }

    suspend fun stopAll() {
        transports.forEach { it.stop() }
    }

    /**
     * Sélectionne automatiquement le transport approprié et procède à l'envoi.
     */
    suspend fun send(
        payload: DataPayload,
        targetPeerId: String? = null,
        mode: TransportSelectionMode = TransportSelectionMode.AUTOMATIC
    ): TransportResult {
        // Mode forcé : DONNÉES INTERNET & GCM
        if (mode == TransportSelectionMode.INTERNET_GCM) {
            val internet = internetGcmTransport
            if (internet != null && internet.canHandle(payload)) {
                return internet.send(payload, targetPeerId)
            }
            return TransportResult.Rejected("Option Données Internet & GCM indisponible. Vérifiez votre connexion 4G/5G ou Wi-Fi Internet.")
        }

        // Mode forcé : BLUETOOTH SEUL
        if (mode == TransportSelectionMode.BLUETOOTH_ONLY) {
            val ble = bleTransport
            if (ble != null && ble.isConnected.value && ble.canHandle(payload)) {
                return ble.send(payload, targetPeerId)
            }
            return TransportResult.Rejected("Mode Bluetooth Seul actif, mais aucun appareil Bluetooth n'est actuellement connecté.")
        }

        // Mode forcé : WI-FI DIRECT SEUL
        if (mode == TransportSelectionMode.WIFI_ONLY) {
            val wifi = wifiTransport
            if (wifi != null && wifi.isConnected.value && wifi.canHandle(payload)) {
                return wifi.send(payload, targetPeerId)
            }
            return TransportResult.Rejected("Mode Wi-Fi Direct Seul actif, mais aucun canal Wi-Fi Direct n'est actuellement connecté.")
        }

        // Mode AUTOMATIQUE : Priorité au Wi-Fi/BLE local, puis fallback Internet GCM si disponible
        return when (val content = payload.content) {
            is PayloadContent.Text -> {
                val selected = when {
                    bleTransport?.isConnected?.value == true -> bleTransport
                    wifiTransport?.isConnected?.value == true -> wifiTransport
                    internetGcmTransport?.isConnected?.value == true -> internetGcmTransport
                    loraTransport?.isConnected?.value == true -> loraTransport
                    else -> internetGcmTransport ?: bleTransport
                }

                if (selected == null || !selected.canHandle(payload)) {
                    TransportResult.Rejected("Aucun canal de transport disponible (Bluetooth, Wi-Fi ou Internet).")
                } else {
                    selected.send(payload, targetPeerId)
                }
            }

            is PayloadContent.File -> {
                if (wifiTransport?.isConnected?.value == true) {
                    wifiTransport.send(payload, targetPeerId)
                } else if (internetGcmTransport?.isConnected?.value == true) {
                    internetGcmTransport.send(payload, targetPeerId)
                } else if (bleTransport?.isConnected?.value == true) {
                    if (bleTransport.canHandle(payload)) {
                        val result = bleTransport.send(payload, targetPeerId)
                        if (result is TransportResult.Success) {
                            TransportResult.SuccessWithWarning(
                                "Fichier envoyé via BLE en morceaux. Le transfert sera lent."
                            )
                        } else result
                    } else {
                        TransportResult.Rejected(
                            "Fichier trop volumineux (${content.sizeBytes / 1024} Ko) pour le BLE. Activez le Wi-Fi Direct ou l'Option Internet."
                        )
                    }
                } else {
                    TransportResult.Rejected(
                        "Aucun transport (Wi-Fi, Internet ou BLE) n'est connecté pour le transfert de fichiers."
                    )
                }
            }
        }
    }
}
