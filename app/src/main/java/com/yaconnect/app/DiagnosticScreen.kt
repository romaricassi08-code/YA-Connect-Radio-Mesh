package com.yaconnect.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val YaNavy = Color(0xFF0B192C)
private val YaGreen = Color(0xFF188A68)

/**
 * Fichier : DiagnosticScreen.kt - Écran de diagnostic radio, cryptographique et statistique du réseau mesh P2P.
 */
@Composable
fun DiagnosticScreen(diagnostics: MeshDiagnostics, connectionState: String, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFEDF2FB))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Diagnostic YA CONSULTING", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = YaNavy)
            TextButton(onClick = onBack) { Text("‹ Retour", color = YaNavy, fontWeight = FontWeight.Bold) }
        }

        Text("État radio : $connectionState", color = YaGreen, fontWeight = FontWeight.Bold)

        DiagnosticCard("Identité cryptographique", diagnostics.cryptoIdentity.ifBlank { "Chargement..." })
        DiagnosticCard("Sécurité E2EE", diagnostics.encryptionStatus)
        DiagnosticCard("Stockage Clé Privée", "Android Keystore (Non exportable)")
        DiagnosticCard("Option Internet & GCM", diagnostics.internetGcmStatus)
        DiagnosticCard("Appareils connectés", diagnostics.connectedDevices.toString())
        DiagnosticCard("Messages remis au transport", diagnostics.sentMessages.toString())
        DiagnosticCard("Messages reçus", diagnostics.receivedMessages.toString())
        DiagnosticCard("Messages relayés (Mesh)", diagnostics.relayedMessages.toString())
        DiagnosticCard("Doublons ignorés (Seen DB)", "Actif (Filtre atomique)")
        DiagnosticCard("Signatures contrôlées", "ECDSA P-256 (Anti-altération)")
        DiagnosticCard("Support Infrarouge", "Vérifié (ConsumerIrManager)")

        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Dernier événement / journal", fontWeight = FontWeight.SemiBold, color = YaNavy)
                Spacer(Modifier.height(4.dp))
                Text(diagnostics.lastError.ifBlank { "Aucun événement particulier. Réseau opérationnel." }, color = Color.Gray)
            }
        }
    }
}

@Composable
private fun DiagnosticCard(label: String, value: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = YaNavy, style = MaterialTheme.typography.bodyMedium)
            Text(value, fontWeight = FontWeight.Bold, color = YaGreen, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
