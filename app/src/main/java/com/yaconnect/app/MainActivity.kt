package com.yaconnect.app

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.yaconnect.app.server.FirebaseManager
import com.yaconnect.app.transport.TransportSelectionMode
import com.yaconnect.app.ui.theme.YAConnectTheme
import kotlin.random.Random

/**
 * Fichier : MainActivity.kt - Activité principale Android qui initialise la navigation et gère le cycle de vie de l'application YA Connect.
 */
private enum class AppScreen { HOME, CHAT, PEOPLE, VERIFY, ANNOUNCEMENTS, CHANNELS, DIAGNOSTICS }

class MainActivity : ComponentActivity() {
    private lateinit var database: AppDatabase
    private lateinit var meshManager: MeshManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        database = AppDatabase.getInstance(applicationContext)
        meshManager = MeshManager(applicationContext, database.messageDao())
        setContent {
            YAConnectTheme {
                YAConnectApp(database = database, meshManager = meshManager)
            }
        }
    }

    override fun onDestroy() {
        meshManager.close()
        super.onDestroy()
    }
}

@Composable
private fun YAConnectApp(database: AppDatabase, meshManager: MeshManager) {
    val context = LocalContext.current
    val activity = context as Activity
    val preferences = remember { context.getSharedPreferences("ya_connect_permissions", 0) }

    // Pseudo généré automatiquement au premier démarrage (ex: anon7124)
    var pseudo by remember {
        mutableStateOf(
            preferences.getString("user_pseudo", null) ?: "anon${Random.nextInt(1000, 9999)}"
        )
    }

    var selectedTransportMode by remember {
        mutableStateOf(
            runCatching {
                TransportSelectionMode.valueOf(
                    preferences.getString("transport_selection_mode", "AUTOMATIC") ?: "AUTOMATIC"
                )
            }.getOrDefault(TransportSelectionMode.AUTOMATIC)
        )
    }

    val firebaseManager = remember { FirebaseManager(context) }
    val firebaseStatus by firebaseManager.firebaseStatus.collectAsState()

    LaunchedEffect(pseudo) {
        firebaseManager.signInAndRegisterUser(pseudo)
    }

    var screen by remember { mutableStateOf(AppScreen.HOME) }
    var isSearching by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }
    var showRationale by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var pendingPermissions by remember { mutableStateOf(emptyArray<String>()) }

    val messages by database.messageDao().observeMessages().collectAsState(initial = emptyList())
    val peers by meshManager.peers.collectAsState()
    val remotePeersList = remember { mutableStateListOf<NearbyPeer>() }

    val combinedPeers = remember(peers, remotePeersList.toList()) {
        (peers + remotePeersList).distinctBy { it.endpointId }
    }

    val diagnostics by meshManager.diagnostics.collectAsState()
    val rawConnectionState by meshManager.connectionState.collectAsState()
    val latestPseudo by rememberUpdatedState(pseudo)

    val activeStateDisplay = remember(rawConnectionState, firebaseStatus) {
        if (firebaseStatus.startsWith("Connecté")) {
            "$rawConnectionState • $firebaseStatus"
        } else {
            "$rawConnectionState • Status Cloud: $firebaseStatus"
        }
    }

    fun updatePseudo(newPseudo: String) {
        val clean = newPseudo.take(32)
        pseudo = clean
        preferences.edit().putString("user_pseudo", clean).apply()
        firebaseManager.signInAndRegisterUser(clean)
    }

    fun updateTransportMode(newMode: TransportSelectionMode) {
        selectedTransportMode = newMode
        preferences.edit().putString("transport_selection_mode", newMode.name).apply()
    }

    fun addRemotePeer(input: String) {
        val clean = input.trim()
        if (clean.isNotBlank()) {
            val endpointId = if (clean.startsWith("ID-")) clean else "ID-$clean"
            val name = if (clean.startsWith("ID-")) "Ami ($clean)" else clean
            if (remotePeersList.none { it.endpointId == endpointId }) {
                remotePeersList.add(NearbyPeer(endpointId = endpointId, name = name, connected = true))
            }
        }
    }

    fun startMesh() {
        meshManager.start(latestPseudo)
        isSearching = true
        localError = ""
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            startMesh()
        } else {
            val permanentlyDenied = results.keys.any { permission ->
                ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED &&
                    !activity.shouldShowRequestPermissionRationale(permission)
            }
            if (permanentlyDenied) showSettings = true
            else localError = "Les permissions sont nécessaires pour rechercher des appareils proches."
        }
    }

    fun requestAccessAndStart() {
        val missing = MeshManager.requiredRuntimePermissions().filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

        if (missing.isEmpty()) {
            startMesh()
            return
        }

        pendingPermissions = missing
        val requestedBefore = preferences.getBoolean("requested_before", false)
        when {
            missing.any { activity.shouldShowRequestPermissionRationale(it) } -> showRationale = true
            requestedBefore -> showSettings = true
            else -> {
                preferences.edit().putBoolean("requested_before", true).apply()
                permissionLauncher.launch(missing)
            }
        }
    }

    BackHandler(enabled = screen != AppScreen.HOME) {
        screen = AppScreen.HOME
    }

    when (screen) {
        AppScreen.HOME -> HomeScreen(
            pseudo = pseudo,
            onPseudoChange = ::updatePseudo,
            isSearching = isSearching,
            connectionState = activeStateDisplay,
            peers = combinedPeers,
            errorMessage = if (localError.isNotBlank()) localError else diagnostics.lastError,
            onStart = ::requestAccessAndStart,
            onStop = {
                meshManager.stop()
                isSearching = false
            },
            onOpenChat = { screen = AppScreen.CHAT },
            onOpenPeople = { screen = AppScreen.PEOPLE },
            onOpenVerify = { screen = AppScreen.VERIFY },
            onOpenAnnouncements = { screen = AppScreen.ANNOUNCEMENTS },
            onOpenChannels = { screen = AppScreen.CHANNELS },
            onOpenDiagnostics = { screen = AppScreen.DIAGNOSTICS }
        )

        AppScreen.CHAT -> ChatScreen(
            pseudo = pseudo,
            messages = messages,
            connectionState = activeStateDisplay,
            connectedCount = diagnostics.connectedDevices + remotePeersList.size,
            peers = combinedPeers,
            selectedTransportMode = selectedTransportMode,
            onTransportModeChange = ::updateTransportMode,
            onBack = { screen = AppScreen.HOME },
            onDiagnostics = { screen = AppScreen.DIAGNOSTICS },
            onPeople = { screen = AppScreen.PEOPLE },
            onAnnouncements = { screen = AppScreen.ANNOUNCEMENTS },
            onChannels = { screen = AppScreen.CHANNELS },
            onSend = { text -> meshManager.sendMessage(pseudo, text, mode = selectedTransportMode) },
            onSendMedia = { mediaType, base64Data, caption ->
                meshManager.sendMediaMessage(pseudo, mediaType, base64Data, caption, mode = selectedTransportMode)
            },
            onAddRemotePeer = ::addRemotePeer,
            onDeleteMessage = meshManager::deleteMessage,
            onClearAllMessages = meshManager::clearAllMessages
        )

        AppScreen.PEOPLE -> PeopleScreen(
            peers = combinedPeers,
            onBack = { screen = AppScreen.HOME },
            onOpenPrivateChat = { peer -> screen = AppScreen.CHAT },
            onVerifyIdentity = { screen = AppScreen.VERIFY },
            onAddRemotePeer = ::addRemotePeer
        )

        AppScreen.VERIFY -> VerifyScreen(
            pseudo = pseudo,
            fingerprint = diagnostics.cryptoIdentity.ifBlank { "ID-a1b2c3d4" },
            onBack = { screen = AppScreen.HOME }
        )

        AppScreen.ANNOUNCEMENTS -> AnnouncementsScreen(
            onBack = { screen = AppScreen.HOME }
        )

        AppScreen.CHANNELS -> ChannelsScreen(
            onBack = { screen = AppScreen.HOME },
            onSelectChannel = { channelName -> screen = AppScreen.CHAT }
        )

        AppScreen.DIAGNOSTICS -> DiagnosticScreen(
            diagnostics = diagnostics,
            connectionState = activeStateDisplay,
            onBack = { screen = AppScreen.CHAT }
        )
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text("Autoriser la connexion à proximité") },
            text = { Text("Bluetooth, Wi-Fi et la permission de proximité permettent de détecter les autres YA Connect et d’échanger des messages sans Internet.") },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    permissionLauncher.launch(pendingPermissions)
                }) { Text("Continuer") }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) { Text("Plus tard") }
            }
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Permission refusée") },
            text = { Text("Autorise les appareils à proximité dans les paramètres Android pour activer la découverte.") },
            confirmButton = {
                TextButton(onClick = {
                    showSettings = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    )
                }) { Text("Ouvrir les paramètres") }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) { Text("Fermer") }
            }
        )
    }
}
