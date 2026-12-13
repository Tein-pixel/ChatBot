package com.tein.ai

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import java.io.ByteArrayOutputStream
import java.io.File

private val Ink = Color(0xFF08090A)
private val Panel = Color(0xFF17181A)
private val PanelRaised = Color(0xFF222326)
private val Hairline = Color(0xFF2C2D30)
private val MainText = Color(0xFFF2F2F3)
private val SubText = Color(0xFF929498)
private val Accent = Color(0xFFB7C9F5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 10, 11)
        window.navigationBarColor = android.graphics.Color.rgb(9, 10, 11)
        window.decorView.systemUiVisibility = 0
        setContent {
            TeinTheme {
                val vm: ChatViewModel = viewModel()
                var showSplash by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) { delay(220); showSplash = false }
                Box(Modifier.fillMaxSize()) {
                    ChatScreen(vm)
                    AnimatedVisibility(visible = showSplash, enter = fadeIn(), exit = fadeOut()) {
                        SplashScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun TeinTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Accent,
        onPrimary = Color(0xFF11151D),
        secondary = Color(0xFFB9C5D9),
        background = Ink,
        surface = Panel,
        onSurface = MainText,
        onBackground = MainText,
        surfaceVariant = PanelRaised,
        onSurfaceVariant = SubText,
        outline = Hairline
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(26.dp)).background(PanelRaised),
                contentAlignment = Alignment.Center
            ) {
                Text("✳", color = Accent, fontSize = 42.sp)
            }
            Spacer(Modifier.height(18.dp))
            Text("Tein AI", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ChatScreen(vm: ChatViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val clipboard = LocalClipboardManager.current
    val chatListState = rememberLazyListState()
    var shouldFollowChat by remember(state.currentChatId) { mutableStateOf(true) }
    var chatInitialPositioned by remember(state.currentChatId) { mutableStateOf(false) }
    var draft by remember(state.currentChatId) {
        mutableStateOf(vm.getDraft(state.currentChatId))
    }
    fun updateDraft(value: String) {
        draft = value
        vm.saveDraft(state.currentChatId, value)
    }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var apiManagerOpen by rememberSaveable { mutableStateOf(false) }
    var skillsOpen by rememberSaveable { mutableStateOf(false) }
    var backupOpen by rememberSaveable { mutableStateOf(false) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }


    LaunchedEffect(chatListState, state.currentChatId) {
        snapshotFlow {
            val layout = chatListState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()
            if (layout.totalItemsCount == 0 || lastVisible == null) null
            else lastVisible.index >= layout.totalItemsCount - 1 &&
                lastVisible.offset + lastVisible.size <= layout.viewportEndOffset + 48
        }.collect { nearBottom ->
            if (chatInitialPositioned && nearBottom != null) shouldFollowChat = nearBottom
        }
    }

    suspend fun scrollToLatestMessageEnd(index: Int) {
        withFrameNanos { }
        var item = chatListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        if (item == null) {
            chatListState.scrollToItem(index)
            withFrameNanos { }
            item = chatListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        }
        val layout = chatListState.layoutInfo
        item?.let {
            val overflow = (it.offset + it.size - layout.viewportEndOffset).coerceAtLeast(0)
            if (overflow > 0) chatListState.scrollBy(overflow.toFloat())
        }
    }

    LaunchedEffect(
        state.currentChatId,
        state.messages.size,
        state.messages.lastOrNull()?.content?.length,
        settingsOpen,
        apiManagerOpen
    ) {
        if (settingsOpen || apiManagerOpen || state.messages.isEmpty()) return@LaunchedEffect
        if (!chatInitialPositioned) {
            scrollToLatestMessageEnd(state.messages.lastIndex)
            chatInitialPositioned = true
        } else if (shouldFollowChat) {
            scrollToLatestMessageEnd(state.messages.lastIndex)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.addAttachment(uri)
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.addAttachment(uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let(vm::addAttachment)
        cameraUri = null
    }
    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val backup = vm.exportChatsJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(backup.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("File tujuan tidak dapat dibuka.")
                }
                Toast.makeText(context, "Backup percakapan berhasil disimpan.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Ekspor gagal: ${e.message ?: "kesalahan tidak diketahui"}", Toast.LENGTH_LONG).show()
            }
        }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val backup = withContext(Dispatchers.IO) { readBackupText(context, uri) }
                val count = vm.importChatsJson(backup)
                draft = ""
                Toast.makeText(context, "$count percakapan berhasil diimpor.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Impor gagal: ${e.message ?: "file tidak valid"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun launchCamera() {
        try {
            val file = File.createTempFile("tein_camera_", ".jpg", context.cacheDir)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraUri = uri
            camera.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(context, "Kamera tidak dapat dibuka: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun signInGoogle(clientId: String = state.webClientId) {
        val resolvedClientId = clientId.trim()
        if (resolvedClientId.isBlank()) {
            Toast.makeText(context, "Isi Google Web Client ID di Pengaturan > Akun.", Toast.LENGTH_LONG).show()
            settingsOpen = true
            return
        }
        scope.launch {
            try {
                val option = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(resolvedClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val result = CredentialManager.create(context).getCredential(context, request)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val google = GoogleIdTokenCredential.createFrom(credential.data)
                    vm.onGoogleSignedIn(google.displayName.orEmpty(), google.id)
                    Toast.makeText(context, "Akun Google tersambung.", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Jenis kredensial Google tidak dikenali.", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Login Google gagal: ${e.message ?: "coba lagi"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = 0.64f),
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(304.dp).fillMaxHeight(),
                drawerContainerColor = Panel,
                drawerContentColor = MainText,
                drawerShape = RoundedCornerShape(topEnd = 0.dp, bottomEnd = 0.dp)
            ) {
                DrawerPane(
                    state = state,
                    onNewChat = {
                        vm.newChat()
                        scope.launch { drawerState.close() }
                    },
                    onSelectChat = { id ->
                        vm.loadChat(id)
                        scope.launch { drawerState.close() }
                    },
                    onDeleteChat = vm::deleteChat,
                    onManageApi = {
                        apiManagerOpen = true
                        settingsOpen = false
                        scope.launch { drawerState.close() }
                    },
                    onSettings = {
                        settingsOpen = true
                        apiManagerOpen = false
                        scope.launch { drawerState.close() }
                    },
                    onSkills = {
                        skillsOpen = true
                        scope.launch { drawerState.close() }
                    },
                    onBackup = {
                        backupOpen = true
                        scope.launch { drawerState.close() }
                    },
                    onGoogleSignIn = {
                        scope.launch { drawerState.close() }
                        if (state.webClientId.isBlank()) {
                            settingsOpen = true
                            Toast.makeText(context, "Tambahkan Google Web Client ID di Pengaturan > Akun.", Toast.LENGTH_LONG).show()
                        } else signInGoogle(state.webClientId)
                    }
                )
            }
        }
    ) {
        when {
            apiManagerOpen -> ManageApiPage(
                state = state,
                onBack = { apiManagerOpen = false },
                onProvider = vm::setProvider,
                onSaveKey = vm::saveApiKey,
                onDeleteKey = { vm.saveApiKey("") },
                onModel = vm::setModel,
                onPrompt = vm::saveSystemPrompt,
                onRefreshModels = vm::refreshModels,
                onAutoFallback = vm::setAutoFallbackEnabled,
                onMoveFallback = vm::moveFallbackTarget,
                onSelectFallback = vm::selectFallbackTarget
            )
            settingsOpen -> SettingsPage(
                state = state,
                onBack = { settingsOpen = false },
                onWebClient = vm::saveWebClientId,
                onGoogleSignIn = { signInGoogle(it) },
                onGoogleSignOut = vm::googleSignOut,
                onClearHistory = vm::clearAllChats,
                onMode = vm::setMode,
                chatFontScale = state.chatFontScale,
                onFontScale = vm::setChatFontScale
            )
            else -> Scaffold(
                containerColor = Ink,
                topBar = {
                    HeaderBar(
                        title = state.provider.label,
                        model = state.model,
                        onMenu = { scope.launch { drawerState.open() } },
                        onNew = { vm.newChat() },
                        onSettings = { settingsOpen = true }
                    )
                },
                bottomBar = {
                    Composer(
                        draft = draft,
                        onDraft = ::updateDraft,
                        state = state,
                        onSend = {
                            if (vm.sendMessage(draft)) {
                                shouldFollowChat = true
                                updateDraft("")
                            }
                        },
                        onCamera = ::launchCamera,
                        onPhoto = { photoPicker.launch("image/*") },
                        onFile = { documentPicker.launch(arrayOf("*/*")) },
                        onSkill = { skillsOpen = true },
                        onMode = vm::setMode,
                        onThinking = vm::setThinkingEnabled,
                        onWebSearch = vm::setWebSearchEnabled,
                        onRemoveAttachment = vm::removeAttachment,
                        onCancelEdit = vm::cancelEdit
                    )
                }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).background(Ink)) {
                    if (state.fallbackNotice.isNotBlank()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(11.dp)).background(PanelRaised).padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isStreaming) {
                                CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp, color = Accent)
                            } else {
                                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF9DD6A7), modifier = Modifier.size(15.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(state.fallbackNotice, color = MainText, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        }
                    }
                    if (state.error.isNotBlank()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp)).background(Color(0xFF392526))
                                .clickable { vm.clearError() }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.WarningAmber, null, tint = Color(0xFFFFB7B7), modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                state.error,
                                color = Color(0xFFFFD6D6),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.Close, "Tutup", tint = SubText, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (state.messages.isEmpty()) {
                        WelcomePane(Modifier.weight(1f), onSuggestion = ::updateDraft)
                    } else {
                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(start = 17.dp, end = 17.dp, top = 18.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(21.dp)
                        ) {
                            items(state.messages, key = { it.id }) { message ->
                                MessageRow(
                                    message = message,
                                    streaming = state.isStreaming && message == state.messages.lastOrNull(),
                                    thinkingActive = (state.thinkingEnabled || state.mode == ResponseMode.DEEP) &&
                                        state.isStreaming && message == state.messages.lastOrNull(),
                                    fontScale = state.chatFontScale,
                                    onCopy = { clipboard.setText(AnnotatedString(message.content)) },
                                    onEdit = {
                                        updateDraft(message.content)
                                        vm.editMessage(message)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (skillsOpen) {
        SkillsDialog(
            skills = state.skills,
            activeId = state.activeSkillId,
            onDismiss = { skillsOpen = false },
            onSave = vm::saveSkill,
            onSelect = vm::setActiveSkill,
            onDelete = vm::deleteSkill
        )
    }

    if (backupOpen) {
        BackupDialog(
            chatsAvailable = state.chats.isNotEmpty(),
            isStreaming = state.isStreaming,
            onDismiss = { backupOpen = false },
            onExport = {
                backupOpen = false
                exportBackup.launch("Tein-AI-backup.json")
            },
            onImport = {
                backupOpen = false
                importBackup.launch(arrayOf("application/json", "text/*", "*/*"))
            }
        )
    }
}

@Composable
private fun HeaderBar(
    title: String, model: String,
    onMenu: () -> Unit, onNew: () -> Unit, onSettings: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(Ink).statusBarsPadding().height(58.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundIcon(Icons.Default.Menu, "Menu", onMenu)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Tein AI", color = MainText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("$title · $model", color = SubText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        RoundIcon(Icons.Default.Edit, "Obrolan baru", onNew)
        Spacer(Modifier.width(7.dp))
        RoundIcon(Icons.Default.MoreHoriz, "Pengaturan", onSettings)
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = MainText, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun DrawerPane(
    state: ChatUiState,
    onNewChat: () -> Unit,
    onSelectChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onManageApi: () -> Unit,
    onSettings: () -> Unit,
    onSkills: () -> Unit,
    onBackup: () -> Unit,
    onGoogleSignIn: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Panel).padding(horizontal = 13.dp)) {
        Spacer(Modifier.height(17.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tein AI", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = MainText, modifier = Modifier.weight(1f))
        }
        DrawerAction(Icons.Default.Edit, "Obrolan baru", onNewChat)
        DrawerAction(Icons.Default.Extension, "Skill & plugin", onSkills)
        DrawerAction(Icons.Default.Key, "Kelola API & Model", onManageApi)
        DrawerAction(Icons.Default.Settings, "Pengaturan", onSettings)
        DrawerAction(Icons.Default.ImportExport, "Backup & ekspor", onBackup)
        Spacer(Modifier.height(21.dp))
        HorizontalDivider(color = Hairline)
        Text("Riwayat", color = SubText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 10.dp, top = 17.dp, bottom = 8.dp))
        if (state.chats.isEmpty()) {
            Text("Belum ada percakapan", color = SubText, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
            Spacer(Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(state.chats, key = { it.id }) { chat ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (chat.id == state.currentChatId) PanelRaised else Color.Transparent)
                            .clickable { onSelectChat(chat.id) }
                            .padding(start = 10.dp, end = 3.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, null, tint = SubText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(chat.title, color = MainText, fontSize = 13.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeleteChat(chat.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, "Hapus", tint = SubText, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = Hairline)
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PanelRaised)
                .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(PanelRaised), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AccountCircle, null, tint = Accent)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClick = onGoogleSignIn)) {
                Text(state.googleName.ifBlank { "Akun lokal" }, color = MainText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(state.googleEmail.ifBlank { "Masuk dengan Google" }, color = SubText, fontSize = 11.sp, maxLines = 1)
            }
            IconButton(onClick = onSettings, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Settings, "Pengaturan", tint = SubText, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun BackupDialog(
    chatsAvailable: Boolean,
    isStreaming: Boolean,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Backup & ekspor", color = MainText, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Ekspor hingga 40 percakapan ke file JSON, atau impor backup Tein AI untuk menggabungkannya dengan riwayat lokal.",
                    color = MainText, fontSize = 13.sp, lineHeight = 19.sp
                )
                Text(
                    "API key tidak pernah dimasukkan ke backup. Data biner foto dan PDF tidak disertakan; nama lampiran dan teks yang tersimpan tetap ikut.",
                    color = SubText, fontSize = 11.sp, lineHeight = 16.sp
                )
                if (isStreaming) {
                    Text("Selesaikan respons yang sedang berjalan sebelum mengimpor backup.", color = Color(0xFFFFC078), fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TextButton(onClick = onImport, enabled = !isStreaming) { Text("Impor", color = Accent) }
                TextButton(onClick = onExport, enabled = chatsAvailable) { Text("Ekspor", color = Accent) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = SubText) }
        }
    )
}

private fun readBackupText(context: Context, uri: Uri): String {
    val output = ByteArrayOutputStream()
    context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 24 * 1024 * 1024) { "File backup maksimal 24 MB." }
            output.write(buffer, 0, count)
        }
    } ?: throw IllegalStateException("File backup tidak dapat dibaca.")
    return output.toString("UTF-8")
}

@Composable
private fun DrawerAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MainText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(13.dp))
        Text(label, color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun WelcomePane(modifier: Modifier = Modifier, onSuggestion: (String) -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(PanelRaised),
            contentAlignment = Alignment.Center
        ) { Text("✳", color = Accent, fontSize = 25.sp) }
        Spacer(Modifier.height(16.dp))
        Text("Apa yang ada di pikiranmu?", color = MainText, fontSize = 23.sp,
            lineHeight = 29.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Text("Mulai percakapan dengan Tein AI.", color = SubText, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WelcomeChip(Icons.Default.Lightbulb, "Jelaskan") {
                onSuggestion("Jelaskan konsep ini dengan bahasa sederhana: ")
            }
            WelcomeChip(Icons.Default.Code, "Bantu coding") {
                onSuggestion("Bantu saya menganalisis kode berikut:\n")
            }
            WelcomeChip(Icons.Default.EditNote, "Tulis") {
                onSuggestion("Bantu saya menyusun tulisan tentang ")
            }
        }
    }
}

@Composable
private fun WelcomeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Hairline),
        onClick = onClick
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun MessageRow(
    message: ChatMessage,
    streaming: Boolean,
    thinkingActive: Boolean,
    fontScale: Float,
    onCopy: () -> Unit,
    onEdit: () -> Unit
) {
    var menuExpanded by remember(message.id) { mutableStateOf(false) }

    if (message.role == "user") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Box(Modifier.widthIn(max = 310.dp)) {
                Column(
                    Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(22.dp))
                        .background(PanelRaised)
                        .pointerInput(message.id, streaming) {
                            detectTapGestures(onLongPress = {
                                if (!streaming) menuExpanded = true
                            })
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (message.content.isNotBlank()) {
                        Text(
                            message.content,
                            color = MainText,
                            fontSize = 15.sp * fontScale,
                            lineHeight = 23.sp * fontScale
                        )
                    }
                    if (message.attachments.isNotEmpty()) {
                        Spacer(Modifier.height(7.dp))
                        message.attachments.forEach { attachment ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                                Icon(
                                    if (attachment.mimeType.startsWith("image/")) Icons.Default.Image else Icons.Default.AttachFile,
                                    null, tint = Accent, modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(attachment.name, color = SubText, fontSize = 11.sp * fontScale, maxLines = 1)
                            }
                        }
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = PanelRaised
                ) {
                    DropdownMenuItem(
                        text = { Text("Salin pesan", color = MainText) },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = SubText) },
                        onClick = { menuExpanded = false; onCopy() }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit pesan", color = MainText) },
                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = SubText) },
                        onClick = { menuExpanded = false; onEdit() },
                        enabled = !streaming
                    )
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.padding(top = 2.dp).size(27.dp).clip(CircleShape).background(PanelRaised),
                contentAlignment = Alignment.Center
            ) { Text("✳", color = Accent, fontSize = 15.sp) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                var thinkingExpanded by remember(message.id) { mutableStateOf(true) }
                AnimatedVisibility(visible = thinkingActive) {
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(13.dp)).background(Panel)
                            .clickable { thinkingExpanded = !thinkingExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = Accent, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Memikirkan", color = MainText, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Icon(if (thinkingExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, "Tampilkan proses", tint = SubText, modifier = Modifier.size(18.dp))
                        }
                        AnimatedVisibility(visible = thinkingExpanded) {
                            Text(
                                "Menganalisis konteks, memeriksa instruksi, dan menyusun jawaban yang paling relevan.",
                                color = SubText, fontSize = 12.sp, lineHeight = 18.sp,
                                modifier = Modifier.padding(start = 22.dp, top = 7.dp)
                            )
                        }
                    }
                }
                if (message.content.isBlank() && streaming) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(15.dp), color = Accent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(if (thinkingActive) "Berpikir…" else "Menjawab…", color = SubText, fontSize = 13.sp)
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        MarkdownContent(message.content, streaming = streaming, fontScale = fontScale)
                        if (!streaming && message.content.isNotBlank()) {
                            AssistantActionBar(onCopy = onCopy, source = message.content)
                        }
                    }
                }
            }
        }
    }
}

private fun markdownLite(source: String): AnnotatedString {
    val token = Regex("\\*\\*.+?\\*\\*|`[^`]+`")
    return buildAnnotatedString {
        var cursor = 0
        token.findAll(source).forEach { match ->
            append(source.substring(cursor, match.range.first))
            val value = match.value
            if (value.startsWith("**")) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(value.removePrefix("**").removeSuffix("**"))
                pop()
            } else {
                pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = PanelRaised, color = Accent))
                append(value.removeSurrounding("`"))
                pop()
            }
            cursor = match.range.last + 1
        }
        append(source.substring(cursor))
    }
}

@Composable
private fun Composer(
    draft: String,
    onDraft: (String) -> Unit,
    state: ChatUiState,
    onSend: () -> Unit,
    onCamera: () -> Unit,
    onPhoto: () -> Unit,
    onFile: () -> Unit,
    onSkill: () -> Unit,
    onMode: (ResponseMode) -> Unit,
    onThinking: (Boolean) -> Unit,
    onWebSearch: (Boolean) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onCancelEdit: () -> Unit
) {
    var thinkingInfoOpen by remember { mutableStateOf(false) }
    var addExpanded by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().background(Ink).imePadding().navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 7.dp, bottom = 8.dp)
    ) {
        if (state.editingMessageId.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mengedit pesan", color = Accent, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onCancelEdit) { Text("Batal", color = SubText) }
            }
        }

        if (state.pendingAttachments.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 5.dp, vertical = 6.dp)
            ) {
                state.pendingAttachments.forEach { attachment ->
                    Row(
                        Modifier.padding(end = 7.dp).clip(RoundedCornerShape(10.dp))
                            .background(PanelRaised)
                            .padding(start = 9.dp, end = 5.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (attachment.mimeType.startsWith("image/")) Icons.Default.Image else Icons.Default.InsertDriveFile,
                            null, tint = Accent, modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(attachment.name, color = MainText, fontSize = 11.sp, maxLines = 1)
                        IconButton(onClick = { onRemoveAttachment(attachment.id) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, "Hapus lampiran", tint = SubText, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // Keep the editor width and control-row position constant while the draft
        // wraps or receives explicit newlines. This prevents a line-count/layout
        // feedback loop that made the composer rapidly jump between two layouts.
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 104.dp, max = 184.dp)
                .clip(RoundedCornerShape(27.dp))
                .background(PanelRaised)
                .border(1.dp, Hairline, RoundedCornerShape(27.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraft,
                modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp, max = 116.dp),
                enabled = !state.isStreaming,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = MainText, fontSize = 15.sp, lineHeight = 22.sp
                ),
                cursorBrush = SolidColor(Accent),
                minLines = 1,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                decorationBox = { innerTextField ->
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 38.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                if (state.isStreaming) "Menunggu jawaban…" else "Tanyakan apa saja",
                                color = SubText,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                maxLines = 1
                            )
                        }
                        innerTextField()
                    }
                }
            )

            Spacer(Modifier.height(4.dp))

            // The action row is always present, including while typing.
            Row(
                Modifier.fillMaxWidth().height(42.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    RoundComposerButton(Icons.Default.Add, "Lampirkan") { addExpanded = true }
                    ComposerAttachmentMenu(
                        expanded = addExpanded,
                        onDismiss = { addExpanded = false },
                        state = state,
                        onCamera = { addExpanded = false; onCamera() },
                        onPhoto = { addExpanded = false; onPhoto() },
                        onFile = { addExpanded = false; onFile() },
                        onSkill = { addExpanded = false; onSkill() },
                        onMode = { onMode(it); addExpanded = false },
                        onThinking = { onThinking(!state.thinkingEnabled); addExpanded = false },
                        onWebSearch = { onWebSearch(!state.webSearchEnabled); addExpanded = false },
                        onThinkingInfo = { addExpanded = false; thinkingInfoOpen = true }
                    )
                }

                Spacer(Modifier.width(5.dp))
                ThinkingChip(
                    enabled = state.thinkingEnabled,
                    onClick = { onThinking(!state.thinkingEnabled) }
                )
                IconButton(
                    onClick = { thinkingInfoOpen = true },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "Informasi mode berpikir",
                        tint = SubText,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                SendComposerButton(
                    enabled = draft.isNotBlank() || state.pendingAttachments.isNotEmpty(),
                    streaming = state.isStreaming,
                    onClick = onSend
                )
            }
        }
    }

    if (thinkingInfoOpen) {
        AlertDialog(
            onDismissRequest = { thinkingInfoOpen = false },
            containerColor = Panel,
            title = { Text("Mode Berpikir", color = MainText, fontSize = 17.sp) },
            text = {
                Text(
                    "Mode ini meminta respons yang lebih mendalam dan mengaktifkan opsi reasoning yang tersedia pada model/provider yang kompatibel. Hasilnya dapat berbeda menurut model. Mode ini tidak membuka atau menampilkan chain-of-thought internal AI.",
                    color = MainText,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { thinkingInfoOpen = false }) {
                    Text("Mengerti", color = Accent)
                }
            }
        )
    }
}

@Composable
private fun ThinkingChip(enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (enabled) Color(0xFF27364F) else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (enabled) Accent.copy(alpha = 0.75f) else Hairline
        )
    ) {
        Row(
            Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Psychology,
                null,
                tint = if (enabled) Accent else SubText,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "Berpikir",
                color = if (enabled) Accent else SubText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            if (enabled) {
                Spacer(Modifier.width(3.dp))
                Icon(Icons.Default.Check, null, tint = Accent, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun SendComposerButton(enabled: Boolean, streaming: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(bottom = 2.dp).size(38.dp).clip(CircleShape)
            .background(if (enabled) Accent else Color(0xFF45464A))
            .clickable(enabled = !streaming) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (streaming) {
            CircularProgressIndicator(Modifier.size(17.dp), color = MainText, strokeWidth = 2.dp)
        } else {
            Icon(
                Icons.Default.ArrowUpward,
                "Kirim",
                tint = if (enabled) Ink else SubText
            )
        }
    }
}

@Composable
private fun ComposerAttachmentMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    state: ChatUiState,
    onCamera: () -> Unit,
    onPhoto: () -> Unit,
    onFile: () -> Unit,
    onSkill: () -> Unit,
    onMode: (ResponseMode) -> Unit,
    onThinking: () -> Unit,
    onWebSearch: () -> Unit,
    onThinkingInfo: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = PanelRaised,
        modifier = Modifier.widthIn(min = 230.dp, max = 280.dp)
    ) {
        DropdownMenuItem(
            text = { Text("Kamera", color = MainText) },
            leadingIcon = { Icon(Icons.Default.PhotoCamera, null, tint = Accent) },
            onClick = onCamera
        )
        DropdownMenuItem(
            text = { Text("Foto", color = MainText) },
            leadingIcon = { Icon(Icons.Default.Image, null, tint = Accent) },
            onClick = onPhoto
        )
        DropdownMenuItem(
            text = { Text("File", color = MainText) },
            leadingIcon = { Icon(Icons.Default.AttachFile, null, tint = Accent) },
            onClick = onFile
        )
        DropdownMenuItem(
            text = { Text("Skill / Plugin", color = MainText) },
            leadingIcon = { Icon(Icons.Default.Extension, null, tint = Accent) },
            onClick = onSkill
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (state.webSearchEnabled) "Pencarian Web · Aktif" else "Pencarian Web · Nonaktif",
                    color = MainText
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, null, tint = if (state.webSearchEnabled) Accent else SubText)
            },
            trailingIcon = {
                if (state.webSearchEnabled) Icon(Icons.Default.Check, null, tint = Accent)
            },
            onClick = onWebSearch
        )
        Text(
            when {
                !state.webSearchEnabled -> "Pencarian web dimatikan. Aktifkan untuk menggunakan search bawaan provider."
                supportsWebSearch(state.provider, state.model) ->
                    "Pencarian otomatis saat diminta atau informasi terbaru dibutuhkan. Kuota/biaya mengikuti provider."
                state.provider == AiProvider.GROQ ->
                    "Model Groq ini belum mendukung Browser Search. Pilih openai/gpt-oss-20b atau openai/gpt-oss-120b."
                state.provider == AiProvider.NANOGPT -> "Nano-GPT Web Search belum diintegrasikan di Tein AI."
                else -> "Model ini belum mendukung Web Search. Pilih model Gemini, GPT, atau OpenRouter yang mendukung tool."
            },
            color = SubText,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 5.dp))
        Text(
            "MODE RESPONS",
            color = SubText,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp, top = 5.dp, bottom = 3.dp)
        )
        ResponseMode.entries.forEach { mode ->
            DropdownMenuItem(
                text = { Text(mode.label, color = MainText) },
                leadingIcon = {
                    Icon(
                        if (mode == ResponseMode.DEEP) Icons.Default.Psychology else Icons.Default.Bolt,
                        null,
                        tint = if (state.mode == mode) Accent else SubText
                    )
                },
                trailingIcon = {
                    if (state.mode == mode) Icon(Icons.Default.Check, null, tint = Accent)
                },
                onClick = { onMode(mode) }
            )
        }
        HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 5.dp))
        DropdownMenuItem(
            text = { Text(if (state.thinkingEnabled) "Matikan mode Berpikir" else "Aktifkan mode Berpikir", color = MainText) },
            leadingIcon = {
                Icon(
                    Icons.Default.Psychology,
                    null,
                    tint = if (state.thinkingEnabled) Accent else SubText
                )
            },
            trailingIcon = {
                if (state.thinkingEnabled) Icon(Icons.Default.Check, null, tint = Accent)
            },
            onClick = onThinking
        )
        DropdownMenuItem(
            text = { Text("Info mode Berpikir", color = MainText) },
            leadingIcon = { Icon(Icons.Default.Info, null, tint = SubText) },
            onClick = onThinkingInfo
        )
    }
}

@Composable
private fun RoundComposerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit
) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = MainText, modifier = Modifier.size(23.dp)) }
}

@Composable
private fun QuickActionsDialog(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onPhoto: () -> Unit,
    onFile: () -> Unit,
    onSkill: () -> Unit,
    mode: ResponseMode,
    onMode: (ResponseMode) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelRaised,
        title = { Text("Tambahkan ke obrolan", color = MainText, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                QuickAction(Icons.Default.PhotoCamera, "Kamera", onCamera)
                QuickAction(Icons.Default.Image, "Foto", onPhoto)
                QuickAction(Icons.Default.AttachFile, "File", onFile)
                QuickAction(Icons.Default.Extension, "Skill / Plugin", onSkill)
                HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 6.dp))
                Text("Mode respons", color = SubText, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp))
                ResponseMode.entries.forEach {
                    QuickAction(
                        if (it == ResponseMode.DEEP) Icons.Default.Psychology else Icons.Default.Bolt,
                        it.label + if (mode == it) "  ✓" else ""
                    ) { onMode(it) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Accent) } }
    )
}

@Composable
private fun QuickAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(33.dp).clip(CircleShape).background(Panel), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MainText, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ManageApiPage(
    state: ChatUiState,
    onBack: () -> Unit,
    onProvider: (AiProvider) -> Unit,
    onSaveKey: (String) -> Unit,
    onDeleteKey: () -> Unit,
    onModel: (String) -> Unit,
    onPrompt: (String) -> Unit,
    onRefreshModels: (AiProvider, String) -> Unit,
    onAutoFallback: (Boolean) -> Unit,
    onMoveFallback: (Int, Int) -> Unit,
    onSelectFallback: (Int, String) -> Unit
) {
    var fallbackMenuIndex by remember { mutableStateOf(-1) }
    var provider by remember { mutableStateOf(state.provider) }
    var key by remember(state.provider) { mutableStateOf("") }
    var model by remember(state.provider, state.model) { mutableStateOf(state.model) }
    var modelSearch by remember(provider) { mutableStateOf("") }
    var prompt by remember { mutableStateOf(state.systemPrompt) }
    var showKey by remember { mutableStateOf(false) }
    var providerMenu by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }
    val allModelOptions = if (state.availableModelsProvider == provider) {
        state.availableModels
    } else provider.models
    val modelOptions = allModelOptions.filter { isSafeModelCatalogEntry(it) }
    val filteredModelOptions = if (modelSearch.isBlank()) {
        modelOptions
    } else {
        modelOptions.filter { it.contains(modelSearch.trim(), ignoreCase = true) }
    }

    val providerHint = when (provider) {
        AiProvider.GEMINI -> "Semua model generateContent yang tersedia untuk API key ini ditampilkan. Kuota dan tarif mengikuti model serta akun Google."
        AiProvider.GROQ -> "Model chat aktif yang tersedia untuk API key ini ditampilkan. Tarif dan kuota mengikuti akun Groq."
        AiProvider.OPENROUTER -> "Semua model chat teks aktif dari katalog live ditampilkan. Varian :free gratis dengan batas provider; cek harga dan akses model lainnya."
        AiProvider.OPENAI -> "Model chat yang didukung dan tersedia untuk API key ini ditampilkan. Tagihan API terpisah dari paket ChatGPT."
        AiProvider.NANOGPT -> "Hanya model yang termasuk kuota Nano-GPT Pro ditampilkan. Perlu Pro aktif dan API key Billing mode: Subscription only untuk mencegah request yang tidak tercakup memakai saldo."
    }

    Scaffold(
        containerColor = Ink,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().height(58.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIcon(Icons.Default.ArrowBack, "Kembali", onBack)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("Kelola API & Model", color = MainText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Provider, kunci, dan model AI", color = SubText, fontSize = 10.sp)
                }
                TextButton(onClick = {
                    onProvider(provider)
                    onModel(model)
                    onPrompt(prompt)
                    if (key.isNotBlank()) onSaveKey(key)
                    onBack()
                }) { Text("Simpan", color = Accent, fontWeight = FontWeight.SemiBold) }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 17.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            SettingsGroup {
                Text("PROVIDER", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Box {
                    OutlinedButton(
                        onClick = { providerMenu = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MainText),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(provider.label, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                        Icon(Icons.Default.ExpandMore, null)
                    }
                    DropdownMenu(expanded = providerMenu, onDismissRequest = { providerMenu = false }, containerColor = PanelRaised) {
                        AiProvider.entries.forEach { item ->
                            DropdownMenuItem(text = { Text(item.label, color = MainText) }, onClick = {
                                provider = item
                                model = item.defaultModel
                                key = ""
                                providerMenu = false
                            })
                        }
                    }
                }
                Text(providerHint, color = SubText, fontSize = 11.sp, lineHeight = 16.sp)
            }

            SettingsGroup {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("API KEY", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        if (state.configuredProviders.contains(provider)) "Tersimpan" else "Belum tersimpan",
                        color = if (state.configuredProviders.contains(provider)) Color(0xFF9DD6A7) else SubText,
                        fontSize = 10.sp
                    )
                }
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            if (state.configuredProviders.contains(provider)) "Key tersimpan · isi untuk mengganti" else "Tempel API Key ${provider.label}",
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Tampilkan key")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MainText, unfocusedTextColor = MainText,
                        focusedBorderColor = Accent, unfocusedBorderColor = Hairline
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Disimpan terenkripsi dengan Android Keystore.", color = SubText, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onProvider(provider); onDeleteKey() }, enabled = state.configuredProviders.contains(provider)) {
                        Text("Hapus key", color = Color(0xFFFFA8A8), fontSize = 11.sp)
                    }
                }
            }

            SettingsGroup {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MODEL FALLBACK", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Auto Fallback", color = MainText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Switch(
                        checked = state.autoFallbackEnabled,
                        onCheckedChange = onAutoFallback
                    )
                }
                Text(
                    "Saat model utama terkena rate limit, kuota/token habis, model tidak tersedia, atau server bermasalah, Tein AI mencoba model berikutnya dan melanjutkan jawaban dari bagian terakhir.",
                    color = SubText, fontSize = 11.sp, lineHeight = 16.sp
                )
                if (!state.autoFallbackEnabled) {
                    Text("Nonaktif · aktifkan tombol di atas untuk memakai urutan cadangan.", color = SubText, fontSize = 10.sp)
                }
                HorizontalDivider(color = Hairline)
                Text("URUTAN CADANGAN", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                state.fallbackOrder.mapNotNull { id -> FallbackTarget.defaults.firstOrNull { it.id == id } }
                    .forEachIndexed { index, target ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                                .background(PanelRaised.copy(alpha = 0.55f)).padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${index + 1}", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(22.dp))
                            Box(Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth().clickable { fallbackMenuIndex = index }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(target.title, color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                        Icon(Icons.Default.ExpandMore, "Pilih model cadangan", tint = SubText, modifier = Modifier.size(16.dp))
                                    }
                                    Text(target.detail, color = SubText, fontSize = 9.sp, maxLines = 2, lineHeight = 12.sp)
                                    Text(
                                        if (state.configuredProviders.contains(target.provider)) "API Key siap · free tier dapat memiliki rate limit"
                                        else "API Key ${target.provider.label} belum disimpan",
                                        color = if (state.configuredProviders.contains(target.provider)) Color(0xFF9DD6A7) else SubText,
                                        fontSize = 9.sp
                                    )
                                }
                                DropdownMenu(
                                    expanded = fallbackMenuIndex == index,
                                    onDismissRequest = { fallbackMenuIndex = -1 },
                                    containerColor = PanelRaised
                                ) {
                                    FallbackTarget.defaults.filter { option ->
                                        val optionKey = option.provider.name.lowercase() + "|" + option.model
                                        val isCurrent = option.provider == target.provider && option.model == target.model
                                        isCurrent || state.fallbackOrder.withIndex().none { (slot, selected) ->
                                            slot != index && selected == optionKey
                                        }
                                    }.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.title, color = MainText, fontSize = 12.sp) },
                                            onClick = {
                                                fallbackMenuIndex = -1
                                                onSelectFallback(index, option.provider.name.lowercase() + "|" + option.model)
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { onMoveFallback(index, index - 1) },
                                enabled = index > 0,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, "Naikkan prioritas", tint = if (index > 0) MainText else SubText)
                            }
                            IconButton(
                                onClick = { onMoveFallback(index, index + 1) },
                                enabled = index < state.fallbackOrder.lastIndex,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, "Turunkan prioritas", tint = if (index < state.fallbackOrder.lastIndex) MainText else SubText)
                            }
                        }
                    }
                Text(
                    "Catatan: GPT-OSS di Groq tercantum dengan harga per token pada dokumentasi Groq. Varian OpenRouter :free berharga $0 tetapi tetap memiliki batas dan ketersediaan yang dapat berubah.",
                    color = SubText, fontSize = 10.sp, lineHeight = 15.sp
                )
            }

            SettingsGroup {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MODEL AI", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Model yang tersedia dari provider", color = MainText, fontSize = 13.sp)
                    }
                    TextButton(onClick = { onRefreshModels(provider, key) }, enabled = !state.isLoadingModels) {
                        if (state.isLoadingModels) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Accent)
                            Spacer(Modifier.width(5.dp))
                        } else Icon(Icons.Default.Refresh, null, modifier = Modifier.size(14.dp))
                        Text("Perbarui", color = Accent, fontSize = 11.sp)
                    }
                }
                if (state.modelListError.isNotBlank()) {
                    Text(state.modelListError, color = Color(0xFFFFC078), fontSize = 11.sp)
                }
                if (modelOptions.isEmpty()) {
                    Text(
                        "Katalog belum memuat model. Periksa API Key/koneksi lalu tekan Perbarui atau masukkan ID model secara manual.",
                        color = SubText, fontSize = 10.sp, lineHeight = 14.sp
                    )
                }
                Box {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Model ID") },
                        trailingIcon = {
                            IconButton(onClick = { modelMenu = true }) { Icon(Icons.Default.ExpandMore, "Daftar model") }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MainText, unfocusedTextColor = MainText,
                            focusedBorderColor = Accent, unfocusedBorderColor = Hairline
                        )
                    )
                    DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }, containerColor = PanelRaised) {
                        OutlinedTextField(
                            value = modelSearch,
                            onValueChange = { modelSearch = it },
                            modifier = Modifier.width(280.dp).padding(horizontal = 9.dp, vertical = 6.dp),
                            placeholder = { Text("Cari model…", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MainText, unfocusedTextColor = MainText,
                                focusedBorderColor = Accent, unfocusedBorderColor = Hairline
                            )
                        )
                        if (filteredModelOptions.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Model tidak ditemukan", color = SubText, fontSize = 12.sp) },
                                onClick = {}
                            )
                        }
                        filteredModelOptions.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(item, color = MainText, fontSize = 12.sp)
                                        when {
                                            provider == AiProvider.OPENROUTER &&
                                                (item.endsWith(":free") || item == "openrouter/free") ->
                                                Text("GRATIS · dibatasi provider", color = Color(0xFF9DD6A7), fontSize = 9.sp)
                                            provider == AiProvider.OPENROUTER ->
                                                Text("TARIF OPENROUTER · cek harga/akses model", color = Color(0xFFFFC078), fontSize = 9.sp)
                                            provider == AiProvider.GEMINI ->
                                                Text("API GEMINI · kuota dan tarif mengikuti akun", color = Color(0xFFFFC078), fontSize = 9.sp)
                                            provider == AiProvider.GROQ || provider == AiProvider.OPENAI ->
                                                Text("API · tarif mengikuti akun provider", color = Color(0xFFFFC078), fontSize = 9.sp)
                                            provider == AiProvider.NANOGPT ->
                                                Text("PRO INCLUDED · kuota langganan, bukan gratis akun Free", color = Color(0xFFB7C9F5), fontSize = 9.sp)
                                        }
                                    }
                                },
                                onClick = { model = item; modelMenu = false; modelSearch = "" }
                            )
                        }
                    }
                }
                Text(
                    when (provider) {
                        AiProvider.OPENROUTER -> "Semua model chat teks yang sedang tersedia ditampilkan. Varian :free memiliki batas penggunaan; model lainnya dapat gratis atau berbayar sesuai halaman harga OpenRouter."
                        AiProvider.GEMINI -> "Semua model yang mendukung generateContent dan tersedia untuk API key ditampilkan. Kuota serta tarif dapat berbeda menurut model dan akun Google."
                        AiProvider.GROQ -> "Model yang ditemukan pada akun Groq ditampilkan, tetapi tarifnya mengikuti harga API Groq."
                        AiProvider.OPENAI -> "Model GPT diambil dari API key. Semua penggunaan API ditagihkan terpisah dari ChatGPT."
                        AiProvider.NANOGPT -> "Hanya model dalam daftar Subscription Included yang muncul. Perlu Nano-GPT Pro aktif. Set API key ke Billing mode: Subscription only agar request yang tidak tercakup ditolak, bukan memakai saldo."
                    },
                    color = SubText, fontSize = 10.sp, lineHeight = 15.sp
                )
            }

            SettingsGroup {
                Text("INSTRUKSI SISTEM", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                    placeholder = { Text("Atur gaya dan instruksi AI…", fontSize = 12.sp) },
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MainText, unfocusedTextColor = MainText,
                        focusedBorderColor = Accent, unfocusedBorderColor = Hairline
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SettingsPage(
    state: ChatUiState,
    onBack: () -> Unit,
    onWebClient: (String) -> Unit,
    onGoogleSignIn: (String) -> Unit,
    onGoogleSignOut: () -> Unit,
    onClearHistory: () -> Unit,
    onMode: (ResponseMode) -> Unit,
    chatFontScale: Float,
    onFontScale: (Float) -> Unit
) {
    var webClientId by remember { mutableStateOf(state.webClientId) }
    var selectedMode by remember { mutableStateOf(state.mode) }
    var selectedFontScale by remember { mutableFloatStateOf(chatFontScale) }
    var activeSection by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Ink,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().height(54.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIcon(Icons.Default.ArrowBack, "Kembali", onBack)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("Pengaturan", color = MainText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                RoundIcon(Icons.Default.Info, "Tentang Tein AI") { activeSection = "about" }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsGroup {
                SettingsNavigationRow(
                    Icons.Default.Tune,
                    "Preferensi AI",
                    "Mode respons: ${state.mode.label}"
                ) {
                    selectedMode = state.mode
                    activeSection = "preferences"
                }
            }
            SettingsGroup {
                SettingsNavigationRow(
                    Icons.Default.TextFields,
                    "Ukuran teks chat",
                    "${(chatFontScale * 100).toInt()}% · atur besar teks percakapan"
                ) {
                    selectedFontScale = chatFontScale
                    activeSection = "font"
                }
            }
            SettingsGroup {
                SettingsNavigationRow(
                    Icons.Default.Lock,
                    "Keamanan dan akun Google",
                    if (state.googleEmail.isBlank()) "Pilih akun Google pada perangkat" else state.googleEmail
                ) { activeSection = "google" }
                HorizontalDivider(color = Hairline)
                SettingsNavigationRow(
                    Icons.Default.History,
                    "Riwayat dan data",
                    "${state.chats.size} percakapan tersimpan lokal"
                ) { activeSection = "history" }
                HorizontalDivider(color = Hairline)
                SettingsNavigationRow(
                    Icons.Default.Shield,
                    "Privasi dan keamanan",
                    "API key terenkripsi · riwayat di perangkat"
                ) { activeSection = "privacy" }
            }
            Text(
                "Tein AI · 3.3.6 · com.tein.ai",
                color = SubText, fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }

    when (activeSection) {
        "preferences" -> AlertDialog(
            onDismissRequest = { activeSection = "" },
            containerColor = Panel,
            title = { Text("Preferensi AI", color = MainText, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Pilih cara Tein AI menyusun jawaban.", color = SubText, fontSize = 12.sp)
                    ResponseMode.entries.forEach { mode ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (selectedMode == mode) PanelRaised else Color.Transparent)
                                .clickable { selectedMode = mode }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mode.label, color = MainText, modifier = Modifier.weight(1f), fontSize = 13.sp)
                            if (selectedMode == mode) {
                                Icon(Icons.Default.Check, null, tint = Accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onMode(selectedMode); activeSection = "" }) {
                    Text("Simpan", color = Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeSection = "" }) { Text("Batal", color = SubText) }
            }
        )

        "font" -> AlertDialog(
            onDismissRequest = { activeSection = "" },
            containerColor = Panel,
            title = { Text("Ukuran teks chat", color = MainText, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Atur besar teks pesan dan kode. Pengaturan ini tersimpan di perangkat.",
                        color = SubText, fontSize = 12.sp, lineHeight = 17.sp)
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(PanelRaised).padding(14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            "Aa  Contoh teks percakapan",
                            color = MainText,
                            fontSize = 15.sp * selectedFontScale,
                            lineHeight = 22.sp * selectedFontScale
                        )
                    }
                    Text("${(selectedFontScale * 100).toInt()}%", color = Accent,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = selectedFontScale,
                        onValueChange = { selectedFontScale = normalizeChatFontScale(it) },
                        valueRange = 0.8f..1.4f,
                        steps = 5
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Kecil", color = SubText, fontSize = 10.sp)
                        Text("Standar", color = SubText, fontSize = 10.sp)
                        Text("Besar", color = SubText, fontSize = 10.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onFontScale(selectedFontScale); activeSection = "" }) {
                    Text("Simpan", color = Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedFontScale = chatFontScale; activeSection = "" }) {
                    Text("Batal", color = SubText)
                }
            }
        )
        "google" -> AlertDialog(
            onDismissRequest = { activeSection = "" },
            containerColor = Panel,
            title = { Text("Keamanan dan akun Google", color = MainText, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        "Account Picker mengambil identitas Google pada perangkat. Versi ini tidak menyinkronkan chat ke server.",
                        color = SubText, fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = webClientId,
                        onValueChange = { webClientId = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Google Web Client ID") },
                        placeholder = { Text("xxxx.apps.googleusercontent.com", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MainText, unfocusedTextColor = MainText,
                            focusedBorderColor = Accent, unfocusedBorderColor = Hairline
                        )
                    )
                    if (state.googleEmail.isNotBlank()) {
                        Text("Terpilih: ${state.googleEmail}", color = Color(0xFF9DD6A7), fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onWebClient(webClientId)
                    if (webClientId.isNotBlank()) onGoogleSignIn(webClientId)
                    activeSection = ""
                }) {
                    Text("Pilih akun Google", color = Accent)
                }
            },
            dismissButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.googleEmail.isNotBlank()) {
                        TextButton(onClick = onGoogleSignOut) {
                            Text("Lepas", color = Color(0xFFFFA8A8))
                        }
                    }
                    TextButton(onClick = { activeSection = "" }) { Text("Tutup", color = SubText) }
                }
            }
        )
        "history" -> AlertDialog(
            onDismissRequest = { activeSection = "" },
            containerColor = Panel,
            title = { Text("Riwayat dan data", color = MainText, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("${state.chats.size} percakapan disimpan di penyimpanan lokal aplikasi.", color = MainText, fontSize = 12.sp)
                    Text("Menghapus riwayat tidak menghapus API key yang tersimpan.", color = SubText, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { activeSection = ""; confirmClear = true }) {
                    Text("Hapus riwayat", color = Color(0xFFFFA8A8))
                }
            },
            dismissButton = {
                TextButton(onClick = { activeSection = "" }) { Text("Tutup", color = Accent) }
            }
        )
        "privacy" -> AlertDialog(
            onDismissRequest = { activeSection = "" },
            containerColor = Panel,
            title = { Text("Privasi dan keamanan", color = MainText, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("API key dienkripsi di perangkat menggunakan Android Keystore.", color = MainText, fontSize = 12.sp)
                    Text("Percakapan disimpan lokal. Teks dan lampiran yang dikirim diteruskan ke provider AI yang dipilih untuk diproses.", color = SubText, fontSize = 11.sp)
                    Text("Tein AI tidak menyinkronkan riwayat ke server pada versi ini.", color = SubText, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { activeSection = "" }) { Text("Mengerti", color = Accent) }
            }
        )
        "about" -> AlertDialog(
            onDismissRequest = { activeSection = "" },
            containerColor = Panel,
            title = { Text("Tentang Tein AI", color = MainText, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tein AI 3.3.6", color = MainText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Native Android · Kotlin · Jetpack Compose", color = SubText, fontSize = 11.sp)
                    Text("Package: com.tein.ai", color = SubText, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { activeSection = "" }) { Text("Tutup", color = Accent) }
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = PanelRaised,
            title = { Text("Hapus seluruh riwayat?", color = MainText) },
            text = { Text("Semua percakapan lokal akan dihapus. API key tetap tersimpan.", color = SubText) },
            confirmButton = {
                TextButton(onClick = { onClearHistory(); confirmClear = false }) {
                    Text("Hapus", color = Color(0xFFFFA8A8))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Batal", color = Accent) }
            }
        )
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 42.dp).clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MainText, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                title, color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle, color = SubText, fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(Icons.Default.ChevronRight, null, tint = SubText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Panel).border(1.dp, Hairline, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        content = content
    )
}

@Composable
private fun SkillsDialog(
    skills: List<PromptSkill>,
    activeId: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Skill & plugin", color = MainText, fontSize = 18.sp) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 490.dp).verticalScroll(rememberScrollState())) {
                Text("Skill menambahkan instruksi khusus ke setiap percakapan. Skill berjalan sebagai prompt, bukan memasang kode eksternal.",
                    color = SubText, fontSize = 11.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(12.dp))
                Text("SKILL TERSIMPAN", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                skills.forEach { skill ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (skill.id == activeId) PanelRaised else Color.Transparent)
                            .clickable { onSelect(skill.id) }.padding(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = skill.id == activeId, onClick = { onSelect(skill.id) })
                        Column(Modifier.weight(1f)) {
                            Text(skill.name, color = MainText, fontSize = 13.sp)
                            Text(skill.instructions, color = SubText, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onDelete(skill.id) }) {
                            Icon(Icons.Default.DeleteOutline, "Hapus skill", tint = Color(0xFFFFAAAA))
                        }
                    }
                }
                if (skills.isEmpty()) Text("Belum ada skill. Tambahkan di bawah.", color = SubText, fontSize = 12.sp)
                HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 10.dp))
                Text("BUAT SKILL BARU", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nama skill") }, singleLine = true)
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(value = instructions, onValueChange = { instructions = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
                    label = { Text("Instruksi skill") }, minLines = 3)
                Spacer(Modifier.height(6.dp))
                Text("Contoh: reviewer Kotlin, penerjemah, tutor, atau asisten riset.", color = SubText, fontSize = 10.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank() && instructions.isNotBlank()) {
                    onSave(name, instructions)
                    name = ""; instructions = ""
                }
            }) { Text("Simpan skill", color = Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Selesai", color = SubText) } }
    )
}
