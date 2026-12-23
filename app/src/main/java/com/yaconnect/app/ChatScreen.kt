package com.yaconnect.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.yaconnect.app.transport.TransportSelectionMode
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val YaNavy = Color(0xFF0B192C)
private val YaBlue = Color(0xFF0066FF)
private val YaGreen = Color(0xFF188A68)

private fun scaleDownBitmap(bitmap: Bitmap, maxDimension: Int = 800): Bitmap {
    val originalWidth = bitmap.width
    val originalHeight = bitmap.height
    if (originalWidth <= maxDimension && originalHeight <= maxDimension) return bitmap

    val ratio = originalWidth.toFloat() / originalHeight.toFloat()
    val targetWidth: Int
    val targetHeight: Int

    if (originalWidth > originalHeight) {
        targetWidth = maxDimension
        targetHeight = (maxDimension / ratio).toInt().coerceAtLeast(1)
    } else {
        targetHeight = maxDimension
        targetWidth = (maxDimension * ratio).toInt().coerceAtLeast(1)
    }

    return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
}

/**
 * Fichier : ChatScreen.kt - Écran de messagerie Bitchat / YA CONSULTING avec sélection de destinataire (Public vs Privé), suppression de message 🗑️, Globe 🌐, multimédia et E2EE.
 */
@Composable
fun ChatScreen(
    pseudo: String,
    messages: List<Message>,
    connectionState: String,
    connectedCount: Int,
    peers: List<NearbyPeer> = emptyList(),
    selectedTransportMode: TransportSelectionMode = TransportSelectionMode.AUTOMATIC,
    onTransportModeChange: (TransportSelectionMode) -> Unit = {},
    onBack: () -> Unit,
    onDiagnostics: () -> Unit,
    onPeople: () -> Unit = {},
    onAnnouncements: () -> Unit = {},
    onChannels: () -> Unit = {},
    onSend: (String) -> Unit,
    onSendMedia: (mediaType: String, base64Data: String, caption: String) -> Unit = { _, _, _ -> },
    onAddRemotePeer: (String) -> Unit = {},
    onDeleteMessage: (String) -> Unit = {},
    onClearAllMessages: () -> Unit = {}
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var isRecordingAudio by remember { mutableStateOf(false) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioOutputFile by remember { mutableStateOf<File?>(null) }

    var showGlobeDialog by remember { mutableStateOf(false) }
    var messageToDelete by remember { mutableStateOf<Message?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    // Saisie pour ajouter un ami à distance par Internet dans le dialogue Globe
    var remoteFriendInputInGlobe by remember { mutableStateOf("") }

    // Gestion du destinataire sélectionné (Null = Public #mesh, Peer = Chat Privé)
    var selectedRecipient by remember { mutableStateOf<NearbyPeer?>(null) }
    var showRecipientDialog by remember { mutableStateOf(false) }

    // Launcher Appareil Photo
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val scaled = scaleDownBitmap(bitmap, 800)
            val stream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, stream)
            val bytes = stream.toByteArray()
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            onSendMedia(MediaType.IMAGE, base64, "📷 Photo prise")
        }
    }

    // Launcher Galerie Photo
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val bitmap = BitmapFactory.decodeStream(inputStream)
                    if (bitmap != null) {
                        val scaled = scaleDownBitmap(bitmap, 800)
                        val stream = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 70, stream)
                        val bytes = stream.toByteArray()
                        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        onSendMedia(MediaType.IMAGE, base64, "🖼️ Image de la galerie")
                    }
                }
            }
        }
    }

    fun startAudioRecording() {
        runCatching {
            val file = File(context.cacheDir, "record_${System.currentTimeMillis()}.mp4")
            audioOutputFile = file
            val recorder = if (Build.VERSION.SDK_INT >= 31) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setOutputFile(file.absolutePath)
            recorder.prepare()
            recorder.start()
            mediaRecorder = recorder
            isRecordingAudio = true
        }
    }

    fun stopAudioRecordingAndSend() {
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
            mediaRecorder = null
            isRecordingAudio = false

            val file = audioOutputFile
            if (file != null && file.exists() && file.length() > 0) {
                val bytes = file.readBytes()
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                onSendMedia(MediaType.AUDIO, base64, "🎤 Note vocale")
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFEDF2FB))) {
        // Barre supérieure Bitchat / YA CONSULTING
        Surface(
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Text("‹", style = MaterialTheme.typography.headlineMedium, color = YaNavy)
                    }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("YA Connect", fontWeight = FontWeight.Bold, color = YaNavy, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(6.dp))

                            Surface(
                                color = if (selectedRecipient == null) YaBlue.copy(alpha = 0.12f) else Color(0xFFE8F5E9),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable { showRecipientDialog = true }
                            ) {
                                Text(
                                    text = if (selectedRecipient == null) "📢 #mesh" else "🔒 ${selectedRecipient?.name}",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selectedRecipient == null) YaBlue else YaGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            "$connectionState • $connectedCount personne(s) • ${selectedTransportMode.icon} ${selectedTransportMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = YaGreen
                        )
                    }

                    // Bouton Effacer Tout 🗑️
                    IconButton(onClick = { showClearAllConfirm = true }) { Text("🗑️") }

                    // Bouton Annonces 📢
                    IconButton(onClick = onAnnouncements) { Text("📢") }

                    // Bouton Sélection Personnes 👥
                    IconButton(onClick = { showRecipientDialog = true }) { Text("👥") }

                    // Bouton Diagnostic 🛠️
                    IconButton(onClick = onDiagnostics) { Text("🛠️") }
                }

                // Sous-barre d'information sur le canal/destinataire actif
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF0F4FF))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (selectedRecipient == null) "Discussion publique #mesh" else "Conversation privée chiffrée avec ${selectedRecipient?.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = YaNavy,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Chiffrement E2EE 🔒", style = MaterialTheme.typography.labelSmall, color = YaGreen)
                }
            }
        }

        if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Aucun message pour le moment. Envoyez un texte, une photo ou un vocal !", color = Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                state = listState,
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = if (message.outgoing) Alignment.End else Alignment.Start
                    ) {
                        if (!message.outgoing) {
                            Text(message.author, style = MaterialTheme.typography.labelMedium, color = Color(0xFF52647A))
                        }
                        Surface(
                            color = if (message.outgoing) Color(0xFFDDF3EA) else Color.White,
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = 1.dp,
                            modifier = Modifier.clickable { messageToDelete = message }
                        ) {
                            Column(Modifier.widthIn(max = 300.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {

                                when (message.mediaType) {
                                    MediaType.IMAGE -> {
                                        val imageBitmap = remember(message.mediaData) {
                                            message.mediaData?.let { base64 ->
                                                runCatching {
                                                    val bytes = Base64.decode(base64, Base64.NO_WRAP)
                                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                                }.getOrNull()
                                            }
                                        }
                                        if (imageBitmap != null) {
                                            Image(
                                                bitmap = imageBitmap,
                                                contentDescription = "Photo reçue",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 200.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        Text(message.text, color = Color(0xFF172B42))
                                    }

                                    MediaType.AUDIO -> {
                                        AudioMessagePlayer(message.mediaData, context)
                                        Spacer(Modifier.height(4.dp))
                                        Text(message.text, color = Color(0xFF172B42))
                                    }

                                    else -> {
                                        Text(message.text, color = Color(0xFF172B42))
                                    }
                                }

                                Spacer(Modifier.height(5.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text(
                                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp)) +
                                            " • " + message.status + " • " + message.transport,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("🗑️", style = MaterialTheme.typography.labelSmall, modifier = Modifier.clickable { messageToDelete = message })
                                }
                            }
                        }
                    }
                }
            }
            LaunchedEffect(messages.size) {
                coroutineScope.launch { listState.animateScrollToItem(messages.lastIndex) }
            }
        }

        if (isRecordingAudio) {
            Surface(
                color = Color(0xFFFFEBEE),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("🔴 Enregistrement vocal en cours...", color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                    Button(
                        onClick = ::stopAudioRecordingAndSend,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                    ) {
                        Text("Envoyer 🎤")
                    }
                }
            }
        }

        // Barre de saisie en bas avec Globe 🌐, Caméra 📷, Micro 🎤 et Envoi ➤
        Surface(
            color = Color.White,
            shadowElevation = 4.dp
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Bouton Globe 🌐 (Sélection du transport Bluetooth / Wi-Fi / Auto / Internet GCM)
                IconButton(onClick = { showGlobeDialog = true }) {
                    Text(selectedTransportMode.icon, style = MaterialTheme.typography.titleMedium)
                }

                // Bouton Appareil Photo 📷
                IconButton(onClick = { cameraLauncher.launch(null) }) {
                    Text("📷", style = MaterialTheme.typography.titleMedium)
                }

                // Bouton Galerie Image 🖼️
                IconButton(onClick = { galleryLauncher.launch("image/*") }) {
                    Text("🖼️", style = MaterialTheme.typography.titleMedium)
                }

                // Bouton Note Vocale 🎤
                IconButton(onClick = {
                    if (!isRecordingAudio) startAudioRecording() else stopAudioRecordingAndSend()
                }) {
                    Text(if (isRecordingAudio) "⏹️" else "🎤", style = MaterialTheme.typography.titleMedium)
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= MeshManager.MAX_MESSAGE_LENGTH) draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(if (selectedRecipient == null) "Message public…" else "Message privé à ${selectedRecipient?.name}…", color = Color.Gray)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = YaNavy,
                        unfocusedTextColor = YaNavy,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4
                )

                FilledIconButton(
                    onClick = { if (draft.isNotBlank()) { onSend(draft.trim()); draft = "" } },
                    enabled = draft.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = YaBlue)
                ) { Text("➤", color = Color.White) }
            }
        }
    }

    // Dialog Confirmation Suppression de Message 🗑️
    messageToDelete?.let { msg ->
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text("Supprimer le message 🗑️") },
            text = { Text("Voulez-vous supprimer définitivement ce message de votre historique ?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(msg.id)
                        messageToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Supprimer 🗑️", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) { Text("Annuler") }
            }
        )
    }

    // Dialog Confirmation Effacer Tout
    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text("Effacer toute la discussion 🗑️") },
            text = { Text("Voulez-vous effacer tous les messages de l'historique ?") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllMessages()
                        showClearAllConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Tout effacer 🗑️", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) { Text("Annuler") }
            }
        )
    }

    // Dialog du Globe 🌐 pour la sélection Bluetooth / Wi-Fi / Automatique / Internet GCM + Ajouter un ami par Internet
    if (showGlobeDialog) {
        AlertDialog(
            onDismissRequest = { showGlobeDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🌐 ", style = MaterialTheme.typography.titleLarge)
                    Text("Choix du moyen de communication", fontWeight = FontWeight.Bold, color = YaNavy)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sélectionnez le mode de transport radio / réseau souhaité :", style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)

                    TransportSelectionMode.entries.forEach { mode ->
                        val isSelected = mode == selectedTransportMode
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) YaBlue.copy(alpha = 0.12f) else Color(0xFFF5F7FA)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onTransportModeChange(mode)
                                    showGlobeDialog = false
                                }
                        ) {
                            Row(
                                Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(mode.icon, style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(mode.label, fontWeight = FontWeight.Bold, color = if (isSelected) YaBlue else YaNavy)
                                    Text(mode.description, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                if (isSelected) {
                                    Text("✔", color = YaBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("☁️ Ajouter un correspondant par Internet (Optionnel) :", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = YaNavy)
                    OutlinedTextField(
                        value = remoteFriendInputInGlobe,
                        onValueChange = { remoteFriendInputInGlobe = it },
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showGlobeDialog = false }) {
                        Text("Fermer", color = Color.Gray)
                    }

                    Button(
                        onClick = {
                            if (remoteFriendInputInGlobe.isNotBlank()) {
                                onAddRemotePeer(remoteFriendInputInGlobe.trim())
                                onTransportModeChange(TransportSelectionMode.INTERNET_GCM)
                                remoteFriendInputInGlobe = ""
                            }
                            showGlobeDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YaBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Confirmer", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }

    // Dialog de Sélection du Destinataire (📢 Public #mesh vs 🔒 Chat Privé avec personne connectée)
    if (showRecipientDialog) {
        AlertDialog(
            onDismissRequest = { showRecipientDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("👥 ", style = MaterialTheme.typography.titleLarge)
                    Text("Choisir un correspondant", fontWeight = FontWeight.Bold, color = YaNavy)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sélectionnez la personne avec qui échanger :", style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)

                    // Option 1 : Canal Public #mesh
                    val isPublicSelected = selectedRecipient == null
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isPublicSelected) YaBlue.copy(alpha = 0.12f) else Color(0xFFF5F7FA)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedRecipient = null
                                showRecipientDialog = false
                            }
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("📢", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Canal Public #mesh", fontWeight = FontWeight.Bold, color = if (isPublicSelected) YaBlue else YaNavy)
                                Text("Diffusion publique à tous les appareils proches", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                            if (isPublicSelected) Text("✔", color = YaBlue, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Options Personnes Découvertes / Connectées
                    if (peers.isEmpty()) {
                        Text("Aucun autre appareil détecté à proximité. Démarrez le réseau sur le 2ème téléphone ou ajoutez un ami via le Globe 🌐.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    } else {
                        peers.forEach { peer ->
                            val isPeerSelected = selectedRecipient?.endpointId == peer.endpointId
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isPeerSelected) YaGreen.copy(alpha = 0.12f) else Color(0xFFF5F7FA)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedRecipient = peer
                                        showRecipientDialog = false
                                    }
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("🔒", style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Chat Privé : ${peer.name}", fontWeight = FontWeight.Bold, color = if (isPeerSelected) YaGreen else YaNavy)
                                        Text("Chiffrement E2EE AES-256 (Clé EC-ECDSA)", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                    if (isPeerSelected) Text("✔", color = YaGreen, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecipientDialog = false }) {
                    Text("Fermer", color = YaBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun AudioMessagePlayer(base64Audio: String?, context: android.content.Context) {
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer?.release()
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .background(Color(0xFFE8F5E9), CircleShape)
            .clickable {
                if (base64Audio == null) return@clickable
                if (isPlaying) {
                    mediaPlayer?.stop()
                    mediaPlayer?.release()
                    mediaPlayer = null
                    isPlaying = false
                } else {
                    runCatching {
                        val bytes = Base64.decode(base64Audio, Base64.NO_WRAP)
                        val tempFile = File.createTempFile("audio_play_", ".mp4", context.cacheDir)
                        FileOutputStream(tempFile).use { it.write(bytes) }

                        val mp = MediaPlayer()
                        mp.setDataSource(tempFile.absolutePath)
                        mp.prepare()
                        mp.setOnCompletionListener {
                            isPlaying = false
                            mp.release()
                            mediaPlayer = null
                        }
                        mp.start()
                        mediaPlayer = mp
                        isPlaying = true
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(if (isPlaying) "⏸️" else "▶️", style = MaterialTheme.typography.titleMedium)
        Text(if (isPlaying) "Lecture..." else "Note vocale", fontWeight = FontWeight.Medium, color = Color(0xFF188A68))
    }
}
