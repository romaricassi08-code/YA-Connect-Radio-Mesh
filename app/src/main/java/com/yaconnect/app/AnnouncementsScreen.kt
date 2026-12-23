package com.yaconnect.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

data class Announcement(
    val id: String,
    val author: String,
    val title: String,
    val body: String,
    val isUrgent: Boolean,
    val expiresDays: Int,
    val type: String
)

/**
 * Fichier : AnnouncementsScreen.kt - Écran des annonces locales diffusées sur le réseau mesh ou géolocalisées.
 */
@Composable
fun AnnouncementsScreen(
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val mockAnnouncements = remember {
        mutableStateListOf(
            Announcement("1", "Aïssatou", "Point de rassemblement YA CONSULTING", "Session de démo mesh à 15h00 au stand principal.", true, 1, "MESH"),
            Announcement("2", "Kouamé", "Recherche câble USB-C", "Besoin d'un câble pour charger un module de test.", false, 3, "GEO")
        )
    }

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
            TextButton(onClick = onBack) { Text("‹ Retour", style = MaterialTheme.typography.titleMedium, color = YaNavy) }
            Text("Annonces Locales", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = YaNavy)
            TextButton(onClick = { showCreateDialog = true }) { Text("+ Créer", color = YaBlue, fontWeight = FontWeight.Bold) }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.White
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }) {
                Text("Annonces Mesh 🕸️", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold, color = if (selectedTab == 0) YaBlue else Color.Gray)
            }
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }) {
                Text("Annonces Géo 📍", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold, color = if (selectedTab == 1) YaBlue else Color.Gray)
            }
        }

        val filteredList = mockAnnouncements.filter {
            if (selectedTab == 0) it.type == "MESH" else it.type == "GEO"
        }

        if (filteredList.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Aucune annonce dans cette catégorie.", color = Color.Gray)
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredList, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.title, fontWeight = FontWeight.Bold, color = YaNavy)
                                if (item.isUrgent) {
                                    Surface(color = Color(0xFFFFEBEE), shape = RoundedCornerShape(6.dp)) {
                                        Text("⚠️ URGENT", modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = Color(0xFFC62828), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(item.body, color = Color.DarkGray)
                            Text("Publié par ${item.author} • Expire dans ${item.expiresDays} jour(s)", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Nouvelle annonce locale") },
            text = { Text("L'annonce sera diffusée à tous les appareils proches sans passer par Internet.") },
            confirmButton = {
                TextButton(onClick = {
                    mockAnnouncements.add(
                        Announcement(
                            id = System.currentTimeMillis().toString(),
                            author = "Moi",
                            title = "Annonce Flash YA CONNECT",
                            body = "Diffusion mesh locale en cours.",
                            isUrgent = false,
                            expiresDays = 1,
                            type = if (selectedTab == 0) "MESH" else "GEO"
                        )
                    )
                    showCreateDialog = false
                }) { Text("Publier 📢") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Annuler") }
            }
        )
    }
}
