package com.yaconnect.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val YaNavy = Color(0xFF0B192C)
private val YaBlue = Color(0xFF0066FF)
private val YaGreen = Color(0xFF188A68)

/**
 * Fichier : HomeScreen.kt - Écran d'accueil principal YA CONSULTING avec profil, recherche radio, option notifications et liste des pairs.
 */
@Composable
fun HomeScreen(
    pseudo: String,
    onPseudoChange: (String) -> Unit,
    isSearching: Boolean,
    connectionState: String,
    peers: List<NearbyPeer>,
    errorMessage: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenPeople: () -> Unit = {},
    onOpenVerify: () -> Unit = {},
    onOpenAnnouncements: () -> Unit = {},
    onOpenChannels: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {}
) {
    var notificationsEnabled by remember { mutableStateOf(true) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFEDF2FB))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // En-tête de marque YA CONSULTING
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("YA Connect", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = YaNavy)
                Text("Radio Mesh • YA CONSULTING", style = MaterialTheme.typography.bodySmall, color = YaBlue, fontWeight = FontWeight.SemiBold)
            }
            Surface(
                color = YaBlue.copy(alpha = 0.12f),
                shape = CircleShape
            ) {
                Text(
                    "P2P Off-Grid",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = YaBlue,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Carte Profil & Clé Cryptographique
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Mon Identité Radio", fontWeight = FontWeight.SemiBold, color = YaNavy)
                OutlinedTextField(
                    value = pseudo,
                    onValueChange = onPseudoChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isSearching,
                    placeholder = { Text("Ex. anon7124", color = Color.Gray) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = YaNavy,
                        unfocusedTextColor = YaNavy,
                        disabledTextColor = YaNavy,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        disabledContainerColor = Color(0xFFF5F7FA)
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
                Text(
                    "🔑 Clé publique d'identité EC P-256 générée localement",
                    style = MaterialTheme.typography.labelSmall,
                    color = YaGreen
                )

                if (!isSearching) {
                    Button(
                        onClick = onStart,
                        enabled = pseudo.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = YaBlue),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Démarrer le réseau Mesh 📶")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenChat,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = YaGreen),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Ouvrir le chat 🔒")
                        }
                        OutlinedButton(
                            onClick = onStop,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Arrêter")
                        }
                    }
                }
            }
        }

        // Option Interrupteur Notifications 🔔
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Notifications Push & Mesh 🔔", fontWeight = FontWeight.Bold, color = YaNavy)
                    Text("Alerte écran verrouillé / application fermée", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = { notificationsEnabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = YaGreen)
                )
            }
        }

        // Grille de Navigation Rapide Bitchat
        Text("Navigation & Canaux", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = YaNavy)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NavCard("💬 Chat #mesh", "Public / Privé E2EE", Modifier.weight(1f), onOpenChat)
                NavCard("👥 Personnes", "${peers.size} proche(s)", Modifier.weight(1f), onOpenPeople)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NavCard("🔍 Vérifier QR", "Scan anti-MITM", Modifier.weight(1f), onOpenVerify)
                NavCard("📢 Annonces", "Diffusions locales", Modifier.weight(1f), onOpenAnnouncements)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                NavCard("📺 Canaux", "Régionaux / Alertes", Modifier.weight(1f), onOpenChannels)
                NavCard("🛠️ Diagnostic", "Compteurs radio", Modifier.weight(1f), onOpenDiagnostics)
            }
        }

        // Statut du réseau
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(11.dp).background(if (isSearching) YaGreen else Color.Gray, CircleShape))
            Text(connectionState, color = if (isSearching) YaGreen else Color.Gray, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text("${peers.count { it.connected }} connecté(s)", color = YaNavy, style = MaterialTheme.typography.labelLarge)
        }

        // Liste des personnes à proximité
        Text("Appareils à proximité", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = YaNavy)

        if (peers.isEmpty()) {
            Text(
                if (isSearching) "Recherche et relais mesh actifs. Gardez YA Connect ouvert sur les téléphones voisins."
                else "Démarrez la recherche pour détecter les téléphones à proximité.",
                color = Color.Gray,
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            peers.forEach { peer ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(Color(0xFFE8F0FE), CircleShape), contentAlignment = Alignment.Center) {
                            Text(peer.name.take(1).uppercase(), color = YaBlue, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text(peer.name, fontWeight = FontWeight.SemiBold, color = YaNavy)
                            Text(if (peer.connected) "Connecté (BLE / Wi-Fi Mesh)" else "À proximité", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                        Box(Modifier.size(9.dp).background(if (peer.connected) YaGreen else Color(0xFFE0A43A), CircleShape))
                    }
                }
            }
        }

        if (errorMessage.isNotBlank()) {
            Text("Dernier statut : $errorMessage", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NavCard(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = YaNavy, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
    }
}
