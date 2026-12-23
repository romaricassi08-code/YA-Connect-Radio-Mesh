package com.yaconnect.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val YaNavy = Color(0xFF0B192C)
private val YaBlue = Color(0xFF0066FF)

data class MeshChannel(
    val name: String,
    val description: String,
    val membersCount: Int,
    val rangeText: String,
    val isPublic: Boolean
)

/**
 * Fichier : ChannelsScreen.kt - Écran de sélection des canaux de discussion publics et régionaux sans Internet.
 */
@Composable
fun ChannelsScreen(
    onBack: () -> Unit,
    onSelectChannel: (String) -> Unit = {}
) {
    val channelsList = remember {
        listOf(
            MeshChannel("#mesh", "Canal public principal diffusé sur tous les relais proches.", 5, "Portée ~3 sauts (50-100m)", true),
            MeshChannel("#geohash-local", "Canal régional basé sur le Geohash de proximité facultatif.", 3, "Portée ~Zone locale", true),
            MeshChannel("#urgences", "Canal prioritaire dédié aux alertes et au secours.", 2, "Diffusé en priorité", true)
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
            Text("Canaux Locaux", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = YaNavy)
            Spacer(Modifier.width(48.dp))
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(channelsList, key = { it.name }) { ch ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectChannel(ch.name) }
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = YaBlue.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "📢",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(Modifier.weight(1f)) {
                            Text(ch.name, fontWeight = FontWeight.Bold, color = YaNavy, style = MaterialTheme.typography.titleMedium)
                            Text(ch.description, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                            Spacer(Modifier.height(4.dp))
                            Text("👥 ${ch.membersCount} membre(s) • ${ch.rangeText}", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}
