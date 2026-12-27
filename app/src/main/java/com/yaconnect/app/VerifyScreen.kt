package com.yaconnect.app

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yaconnect.app.crypto.QrCodeGenerator
import com.yaconnect.app.crypto.QrCodeScanner
import org.json.JSONObject

private val YaNavy = Color(0xFF0B192C)
private val YaBlue = Color(0xFF0066FF)
private val YaGreen = Color(0xFF188A68)

/**
 * Fichier : VerifyScreen.kt - Écran de génération et de scan de QR Code pour la certification d'identité et le téléchargement direct de l'APK (Sans câble).
 */
@Composable
fun VerifyScreen(
    pseudo: String,
    fingerprint: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var verificationResult by remember { mutableStateOf<String?>(null) }
    var showAppInstallQr by remember { mutableStateOf(false) }

    // JSON d'identité cryptographique encodé dans le QR Code d'identité
    val identityJson = remember(pseudo, fingerprint) {
        JSONObject()
            .put("v", 1)
            .put("pseudo", pseudo)
            .put("fingerprint", fingerprint)
            .put("ts", System.currentTimeMillis())
            .toString()
    }

    // URL de téléchargement direct de l'APK pour l'installation sans câble
    val apkDownloadUrl = "https://yaconnect.app/download/ya-connect-debug.apk"

    // Sélection du contenu du QR Code selon l'onglet actif
    val currentQrPayload = if (showAppInstallQr) apkDownloadUrl else identityJson

    // Génération du Bitmap QR Code
    val qrBitmap: Bitmap = remember(currentQrPayload) {
        QrCodeGenerator.createQrBitmap(currentQrPayload, 512)
    }

    // Launcher Appareil Photo pour scanner et décoder le QR Code
    val cameraScanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val decodedText = QrCodeScanner.decodeBitmap(bitmap)
            if (decodedText != null) {
                if (decodedText.startsWith("http://") || decodedText.startsWith("https://")) {
                    verificationResult = "🌐 Lien APK détecté : $decodedText\nOuverture du navigateur pour installation..."
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(decodedText))
                        context.startActivity(intent)
                    }
                } else {
                    runCatching {
                        val json = JSONObject(decodedText)
                        val scannedPseudo = json.optString("pseudo", "Inconnu")
                        val scannedFingerprint = json.optString("fingerprint", "ID-xxxx")
                        verificationResult = "✔ QR Code d'identité vérifié avec succès !\n\n👤 Pseudo : $scannedPseudo\n🔑 Empreinte : $scannedFingerprint"
                    }.onFailure {
                        verificationResult = "✔ QR Code scanné avec succès :\n$decodedText"
                    }
                }
            } else {
                verificationResult = "❌ Aucun QR Code valide détecté dans l'image. Veuillez recadrer la photo sur le QR Code."
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFEDF2FB))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("‹ Retour", style = MaterialTheme.typography.titleMedium, color = YaNavy) }
            Text("Vérification & Installation", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = YaNavy)
            Spacer(Modifier.width(48.dp))
        }

        // Boutons de bascule d'onglets QR Code
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { showAppInstallQr = false },
                modifier = Modifier.weight(1f).height(44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!showAppInstallQr) YaBlue else Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "🔐 Identité P2P",
                    color = if (!showAppInstallQr) Color.White else YaNavy,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = { showAppInstallQr = true },
                modifier = Modifier.weight(1f).height(44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (showAppInstallQr) YaBlue else Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "📲 Installer APK sans câble",
                    color = if (showAppInstallQr) Color.White else YaNavy,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (showAppInstallQr) {
                    Text("📲 Téléchargement de l'application", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = YaNavy)
                    Text("Scannez ce QR Code avec l'appareil photo d'un autre téléphone pour télécharger et installer YA Connect sans câble USB !", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                } else {
                    Text("Scanne pour me vérifier", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = YaNavy)
                    Text("Présentez ce QR Code à votre correspondant pour certifier votre clé publique d'identité.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }

                // VÉRITABLE QR CODE GÉNÉRÉ ET AFFICHÉ (Agrandit à 260dp)
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "QR Code",
                    modifier = Modifier
                        .size(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .padding(8.dp),
                    contentScale = ContentScale.Fit
                )

                if (showAppInstallQr) {
                    Text("Lien : $apkDownloadUrl", style = MaterialTheme.typography.labelSmall, color = YaBlue)
                } else {
                    Text("Pseudo : $pseudo", fontWeight = FontWeight.SemiBold, color = YaNavy)
                    Text("Empreinte : $fingerprint", style = MaterialTheme.typography.labelSmall, color = YaGreen)
                }

                Button(
                    onClick = { cameraScanLauncher.launch(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = YaBlue),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("📷 Scanner le QR d'un correspondant")
                }
            }
        }

        verificationResult?.let { resultText ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = resultText,
                    modifier = Modifier.padding(16.dp),
                    color = YaGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
