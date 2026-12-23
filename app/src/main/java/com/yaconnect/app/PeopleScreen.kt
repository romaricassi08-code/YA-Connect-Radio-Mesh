package com.yaconnect.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
 * Fichier : PeopleScreen.kt - Affiche la liste des personnes à proximité et permet d'ajouter un ami à distance par son ID/Pseudo.
 */
@Composable
fun PeopleScreen(
    peers: List<NearbyPeer>,
    onBack: () -> Unit,
    onOpenPrivateChat: (NearbyPeer) -> Unit = {},
    onVerifyIdentity: () -> Unit = {},
    onAddRemotePeer: (String) -> Unit = {}
) {
    var favorites by remember { mutableStateOf(setOf<String>()) }
    var showAddRemoteDialog by remember { mutableStateOf(false) }
    var remoteInputText by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFEDF2FB))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Retour", style = MaterialTheme.typography.titleMedium, color = YaNavy)
            }
            Text("Personnes Proches", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = YaNavy)
            TextButton(onClick = onVerifyIdentity) {
                Text("QR Scan 🔍", color = YaBlue, fontWeight = FontWeight.Bold)
            }
        }

        // Bouton Ajouter un Ami à Distance (Internet ☁️)
        Button(
            onClick = { showAddRemoteDialog = true },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = YaBlue),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("☁️ + Ajouter un ami à distance (ID / Pseudo)")
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Correspondants enregistrés", fontWeight = FontWeight.Bold, color = YaNavy)
                    Text("Radio Mesh local & Cloud Internet", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Surface(
                    color = YaBlue.copy(alpha = 0.1f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "${peers.size} actif(s)",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = YaBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (peers.isEmpty()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("👥 Aucun correspondant détecté.", color = Color.Gray)
                    Spacer(Modifier.height(8.dp))
                    Text("Cliquez sur le bouton ci-dessus pour ajouter un ami à distance par son Pseudo/ID.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(peers, key = { it.endpointId }) { peer ->
                    val isFav = peer.endpointId in favorites
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPrivateChat(peer) }
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .background(Color(0xFFE8F0FE), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(peer.name.take(1).uppercase(), color = YaBlue, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(peer.name, fontWeight = FontWeight.Bold, color = YaNavy)
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        color = YaGreen.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            "✔ Actif",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = YaGreen
                                        )
                                    }
                                }
                                Text(
                                    "ID: ${peer.endpointId} • ${if (peer.connected) "📶 Radio Mesh / ☁️ Internet" else "Prêt"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }

                            IconButton(onClick = {
                                favorites = if (isFav) favorites - peer.endpointId else favorites + peer.endpointId
                            }) {
                                Text(if (isFav) "⭐" else "☆", style = MaterialTheme.typography.titleMedium)
                            }

                            FilledIconButton(
                                onClick = { onOpenPrivateChat(peer) },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = YaBlue)
                            ) {
                                Text("🔒")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRemoteDialog) {
        AlertDialog(
            onDismissRequest = { showAddRemoteDialog = false },
            title = { Text("Ajouter un ami à distance (Internet ☁️)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Entrez le Pseudo ou l'Identifiant (ID-xxxx) de votre ami dans l'autre ville :", style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)
                    OutlinedTextField(
                        value = remoteInputText,
                        onValueChange = { remoteInputText = it },
                        placeholder = { Text("Ex: Kouamé ou ID-a1b2c3d4", color = Color.Gray) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = YaNavy,
                            unfocusedTextColor = YaNavy,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (remoteInputText.isNotBlank()) {
                        onAddRemotePeer(remoteInputText.trim())
                        showAddRemoteDialog = false
                        remoteInputText = ""
                    }
                }) { Text("Ajouter ☁️", color = YaBlue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddRemoteDialog = false }) { Text("Annuler") }
            }
        )
    }
}
