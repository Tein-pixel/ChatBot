package com.tein.ai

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
                AnimatedVisibility(visible = showSplash, enter = fadeIn(), exit = fadeOut()) {
                    SplashScreen()
                }
                if (!showSplash) ChatScreen(vm)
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
    var draft by remember(state.currentChatId) { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }
    var apiManagerOpen by remember { mutableStateOf(false) }
    var skillsOpen by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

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
                        draft = ""
                        scope.launch { drawerState.close() }
                    },
                    onSelectChat = { id ->
                        vm.loadChat(id)
                        draft = ""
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
                onMoveFallback = vm::moveFallbackTarget
            )
            settingsOpen -> SettingsPage(
                state = state,
                onBack = { settingsOpen = false },
                onWebClient = vm::saveWebClientId,
                onGoogleSignIn = { signInGoogle(it) },
                onGoogleSignOut = vm::googleSignOut,
                onClearHistory = vm::clearAllChats,
                onMode = { selected -> vm.setMode(selected) }
            )
            else -> Scaffold(
                containerColor = Ink,
                topBar = {
                    HeaderBar(
                        title = state.provider.label,
                        model = state.model,
                        onMenu = { scope.launch { drawerState.open() } },
                        onNew = { vm.newChat(); draft = "" },
                        onSettings = { settingsOpen = true }
                    )
                },
                bottomBar = {
                    Composer(
                        draft = draft,
                        onDraft = { draft = it },
                        state = state,
                        onSend = {
                            val canAttempt = state.hasApiKey ||
                                (state.autoFallbackEnabled && state.configuredProviders.isNotEmpty())
                            vm.sendMessage(draft)
                            if (canAttempt) draft = ""
                        },
                        onCamera = ::launchCamera,
                        onPhoto = { photoPicker.launch("image/*") },
                        onFile = { documentPicker.launch(arrayOf("*/*")) },
                        onSkill = { skillsOpen = true },
                        onMode = vm::setMode,
                        onRemoveAttachment = vm::removeAttachment,
                        onCancelEdit = vm::cancelEdit
                    )
                }
            ) { padding ->
                val listState = rememberLazyListState()
                LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.content?.length) {
                    if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
                }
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
                            Text(state.error, color = Color(0xFFFFD6D6), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.Close, "Tutup", tint = SubText, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (state.messages.isEmpty()) {
                        WelcomePane(Modifier.weight(1f), onSuggestion = { draft = it })
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(start = 17.dp, end = 17.dp, top = 18.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(21.dp)
                        ) {
                            items(state.messages, key = { it.id }) { message ->
                                MessageRow(
                                    message = message,
                                    streaming = state.isStreaming && message == state.messages.lastOrNull(),
                                    onCopy = { clipboard.setText(AnnotatedString(message.content)) },
                                    onEdit = {
                                        draft = message.content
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
            Modifier.fillMaxWidth().padding(vertical = 15.dp, horizontal = 7.dp),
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
    onCopy: () -> Unit,
    onEdit: () -> Unit
) {
    if (message.role == "user") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Column(
                Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(22.dp))
                    .background(PanelRaised).padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (message.content.isNotBlank()) Text(message.content, color = MainText, fontSize = 15.sp, lineHeight = 23.sp)
                if (message.attachments.isNotEmpty()) {
                    Spacer(Modifier.height(7.dp))
                    message.attachments.forEach { attachment ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                            Icon(
                                if (attachment.mimeType.startsWith("image/")) Icons.Default.Image else Icons.Default.AttachFile,
                                null, tint = Accent, modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(attachment.name, color = SubText, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
            Row(Modifier.padding(top = 3.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                TinyAction(Icons.Default.Edit, "Edit pesan", onEdit)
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
                if (message.content.isBlank() && streaming) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(15.dp), color = Accent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(9.dp))
                        Text("Sedang berpikir…", color = SubText, fontSize = 13.sp)
                    }
                } else {
                    SelectionContainer {
                        Text(
                            text = markdownLite(message.content),
                            color = MainText, fontSize = 15.sp, lineHeight = 24.sp
                        )
                    }
                }
                if (message.content.isNotBlank()) {
                    Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        TinyAction(Icons.Default.ContentCopy, "Salin jawaban", onCopy)
                    }
                }
            }
        }
    }
}

@Composable
private fun TinyAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, onClick: () -> Unit
) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = SubText, modifier = Modifier.size(14.dp))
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
    onRemoveAttachment: (String) -> Unit,
    onCancelEdit: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(Ink).navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 7.dp, bottom = 8.dp)
    ) {
        if (state.editingMessageId.isNotBlank()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Mengedit pesan", color = Accent, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onCancelEdit) { Text("Batal", color = SubText) }
            }
        }
        if (state.pendingAttachments.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 5.dp, vertical = 6.dp)) {
                state.pendingAttachments.forEach { a ->
                    Row(
                        Modifier.padding(end = 7.dp).clip(RoundedCornerShape(10.dp))
                            .background(PanelRaised).padding(start = 9.dp, end = 5.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (a.mimeType.startsWith("image/")) Icons.Default.Image else Icons.Default.InsertDriveFile,
                            null, tint = Accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(a.name, color = MainText, fontSize = 11.sp, maxLines = 1)
                        IconButton(onClick = { onRemoveAttachment(a.id) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, "Hapus lampiran", tint = SubText, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(27.dp))
                .background(PanelRaised).border(1.dp, Hairline, RoundedCornerShape(27.dp))
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 7.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var addExpanded by remember { mutableStateOf(false) }
                Box {
                    RoundComposerButton(Icons.Default.Add, "Lampirkan") { addExpanded = true }
                    DropdownMenu(
                        expanded = addExpanded,
                        onDismissRequest = { addExpanded = false },
                        containerColor = PanelRaised,
                        modifier = Modifier.widthIn(min = 230.dp, max = 280.dp)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Kamera", color = MainText) },
                            leadingIcon = { Icon(Icons.Default.PhotoCamera, null, tint = Accent) },
                            onClick = { addExpanded = false; onCamera() }
                        )
                        DropdownMenuItem(
                            text = { Text("Foto", color = MainText) },
                            leadingIcon = { Icon(Icons.Default.Image, null, tint = Accent) },
                            onClick = { addExpanded = false; onPhoto() }
                        )
                        DropdownMenuItem(
                            text = { Text("File", color = MainText) },
                            leadingIcon = { Icon(Icons.Default.AttachFile, null, tint = Accent) },
                            onClick = { addExpanded = false; onFile() }
                        )
                        DropdownMenuItem(
                            text = { Text("Skill / Plugin", color = MainText) },
                            leadingIcon = { Icon(Icons.Default.Extension, null, tint = Accent) },
                            onClick = { addExpanded = false; onSkill() }
                        )
                        HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 5.dp))
                        Text("MODE RESPONS", color = SubText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 16.dp, top = 5.dp, bottom = 3.dp))
                        ResponseMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label, color = MainText) },
                                leadingIcon = {
                                    Icon(if (mode == ResponseMode.DEEP) Icons.Default.Psychology else Icons.Default.Bolt,
                                        null, tint = if (state.mode == mode) Accent else SubText)
                                },
                                trailingIcon = { if (state.mode == mode) Icon(Icons.Default.Check, null, tint = Accent) },
                                onClick = { onMode(mode); addExpanded = false }
                            )
                        }
                    }
                }
                Spacer(Modifier.width(7.dp))
                Box(Modifier.weight(1f).height(38.dp), contentAlignment = Alignment.CenterStart) {
                    if (draft.isEmpty()) {
                        Text(
                            if (state.isStreaming) "Menunggu jawaban…" else "Tanyakan apa saja",
                            color = SubText, fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = onDraft,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isStreaming,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = MainText, fontSize = 15.sp, lineHeight = 22.sp
                        ),
                        cursorBrush = SolidColor(Accent),
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (draft.isNotBlank()) onSend() })
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(38.dp).clip(CircleShape)
                        .background(if (draft.isNotBlank() || state.pendingAttachments.isNotEmpty()) Accent else Color(0xFF45464A))
                        .clickable(enabled = !state.isStreaming) { onSend() },
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isStreaming) {
                        CircularProgressIndicator(Modifier.size(17.dp), color = MainText, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.ArrowUpward, "Kirim", tint = if (draft.isNotBlank() || state.pendingAttachments.isNotEmpty()) Ink else SubText)
                    }
                }
            }

        }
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
    onMoveFallback: (Int, Int) -> Unit
) {
    var provider by remember { mutableStateOf(state.provider) }
    var key by remember(state.provider) { mutableStateOf("") }
    var model by remember(state.provider, state.model) { mutableStateOf(state.model) }
    var prompt by remember { mutableStateOf(state.systemPrompt) }
    var showKey by remember { mutableStateOf(false) }
    var providerMenu by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }
    val modelOptions = if (state.availableModelsProvider == provider && state.availableModels.isNotEmpty()) {
        state.availableModels
    } else provider.models

    val providerHint = when (provider) {
        AiProvider.GEMINI -> "Gemini 3.5 Flash tersedia pada Free Tier. Gemini 3.8 Flash disimpan sebagai cadangan untuk tugas yang lebih panjang."
        AiProvider.GROQ -> "GPT-OSS 20B/120B tersedia di Groq. Dokumentasi menampilkan harga per token; biaya/kuota bergantung pada plan akun."
        AiProvider.OPENROUTER -> "Nemotron 3.5 Lightning dan Gemma 4 31B memiliki varian :free. Endpoint gratis tetap dibatasi dan bisa sementara penuh."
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
                        modifier = Modifier.fillMaxWidth(),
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
                        if (state.hasApiKey && provider == state.provider) "Tersimpan" else "Perangkat ini",
                        color = if (state.hasApiKey && provider == state.provider) Color(0xFF9DD6A7) else SubText,
                        fontSize = 10.sp
                    )
                }
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            if (state.hasApiKey && provider == state.provider) "Key tersimpan · isi untuk mengganti" else "Tempel API Key ${provider.label}",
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
                    TextButton(onClick = { onProvider(provider); onDeleteKey() }, enabled = state.hasApiKey && provider == state.provider) {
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
                            Column(Modifier.weight(1f)) {
                                Text(target.title, color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(target.detail, color = SubText, fontSize = 9.sp, maxLines = 2, lineHeight = 12.sp)
                                Text(
                                    if (state.configuredProviders.contains(target.provider)) {
                                        if (target.free) "API Key siap · gratis dengan rate limit" else "API Key siap · biaya/kuota mengikuti akun"
                                    } else {
                                        "API Key ${target.provider.label} belum disimpan"
                                    },
                                    color = if (state.configuredProviders.contains(target.provider)) Color(0xFF9DD6A7) else SubText,
                                    fontSize = 9.sp
                                )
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
                        modelOptions.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(item, color = MainText, fontSize = 12.sp)
                                        if (provider == AiProvider.OPENROUTER && item.endsWith(":free")) {
                                            Text("Gratis · rate limited", color = Color(0xFF9DD6A7), fontSize = 9.sp)
                                        }
                                    }
                                },
                                onClick = { model = item; modelMenu = false }
                            )
                        }
                    }
                }
                Text(
                    when (provider) {
                        AiProvider.OPENROUTER -> "Model :free dan openrouter/free ditampilkan. Router memilih model gratis yang cocok dengan permintaan."
                        AiProvider.GEMINI -> "Pilihan awal: gemini-3.8-flash. Refresh untuk mengambil model yang dikenali API key ini."
                        AiProvider.GROQ -> "Model aktif bukan jaminan semua penggunaan gratis. Periksa tier dan kuota akun Groq."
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
    onMode: (ResponseMode) -> Unit
) {
    var webClientId by remember { mutableStateOf(state.webClientId) }
    var selectedMode by remember { mutableStateOf(state.mode) }
    var search by remember { mutableStateOf("") }
    var activeSection by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    val entries = listOf(
        "Sesuaikan Tein AI" to "Kepribadian, mode respons, dan skill",
        "Umum" to "Tema, bahasa, dan tampilan aplikasi",
        "Penggunaan dan batasan" to "Status kuota dan batas provider AI",
        "Notifikasi" to "Pengaturan pemberitahuan aplikasi",
        "Suara" to "Fitur suara dan input audio",
        "Keselamatan & kesejahteraan" to "Kontrol keamanan pengalaman chat",
        "Keamanan dan masuk" to "Akun Google dan keamanan akun",
        "Codex" to "Bantuan coding dan skill developer",
        "Penyimpanan" to "Data dan ruang yang digunakan",
        "Pusat privasi" to "Cara data dan API key dikelola",
        "Riwayat dan data" to "Kelola atau hapus percakapan",
        "Kontrol iklan" to "Preferensi iklan aplikasi"
    )
    val filtered = entries.filter {
        search.isBlank() || it.first.contains(search, true) || it.second.contains(search, true)
    }

    Scaffold(
        containerColor = Ink,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().height(58.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIcon(Icons.Default.ArrowBack, "Kembali", onBack)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("Pengaturan", color = MainText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                RoundIcon(Icons.Default.Info, "Tentang Tein AI") { activeSection = "Tentang Tein AI" }
            }
        },
        bottomBar = {
            Column(
                Modifier.fillMaxWidth().background(Ink).navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cari pengaturan", color = SubText, fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = SubText) },
                    trailingIcon = {
                        if (search.isNotBlank()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, "Hapus pencarian", tint = SubText)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MainText,
                        unfocusedTextColor = MainText,
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Hairline,
                        focusedContainerColor = PanelRaised,
                        unfocusedContainerColor = PanelRaised
                    )
                )
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 17.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            if (search.isBlank()) {
                SettingsGroup {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(PanelRaised),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AccountCircle, null, tint = Accent, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                state.googleName.ifBlank { "Akun lokal" },
                                color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Medium
                            )
                            Text(
                                state.googleEmail.ifBlank { "Belum terhubung ke Google" },
                                color = SubText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = SubText)
                    }
                    HorizontalDivider(color = Hairline)
                    SettingsNavigationRow(Icons.Default.Sync, "Ganti akun", "Hubungkan atau pilih akun Google") {
                        activeSection = "Keamanan dan masuk"
                    }
                }
            }

            if (filtered.any { it.first == "Sesuaikan Tein AI" }) {
                SettingsGroup {
                    filtered.filter { it.first == "Sesuaikan Tein AI" }.forEach {
                        SettingsNavigationRow(Icons.Default.AutoAwesome, it.first, it.second) {
                            activeSection = it.first
                        }
                    }
                }
            }

            val generalItems = filtered.filter { it.first in setOf(
                "Umum", "Penggunaan dan batasan", "Notifikasi", "Suara",
                "Keselamatan & kesejahteraan", "Keamanan dan masuk", "Codex",
                "Penyimpanan", "Pusat privasi", "Riwayat dan data", "Kontrol iklan"
            ) }
            if (generalItems.isNotEmpty()) {
                SettingsGroup {
                    generalItems.forEachIndexed { index, entry ->
                        val icon = when (entry.first) {
                            "Umum" -> Icons.Default.Settings
                            "Penggunaan dan batasan" -> Icons.Default.DataUsage
                            "Notifikasi" -> Icons.Default.NotificationsNone
                            "Suara" -> Icons.Default.GraphicEq
                            "Keselamatan & kesejahteraan" -> Icons.Default.HealthAndSafety
                            "Keamanan dan masuk" -> Icons.Default.Lock
                            "Codex" -> Icons.Default.Code
                            "Penyimpanan" -> Icons.Default.Storage
                            "Pusat privasi" -> Icons.Default.Shield
                            "Riwayat dan data" -> Icons.Default.History
                            else -> Icons.Default.Campaign
                        }
                        SettingsNavigationRow(icon, entry.first, "") {
                            activeSection = entry.first
                        }
                        if (index != generalItems.lastIndex) HorizontalDivider(color = Hairline)
                    }
                }
            }

            if (filtered.isEmpty()) {
                Text("Tidak ada pengaturan yang cocok.", color = SubText, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            if (search.isBlank()) {
                Text(
                    "Tein AI · 2.4.0 · com.tein.ai",
                    color = SubText, fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    if (activeSection.isNotBlank()) {
        val title = activeSection
        AlertDialog(
            onDismissRequest = { activeSection = "" },
            containerColor = Panel,
            title = { Text(title, color = MainText, fontSize = 17.sp) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (title) {
                        "Sesuaikan Tein AI" -> {
                            Text("Atur cara Tein AI merespons. Skill tambahan dikelola dari menu Skill & Plugin.", color = SubText, fontSize = 12.sp)
                            ResponseMode.entries.forEach { mode ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .background(if (selectedMode == mode) PanelRaised else Color.Transparent)
                                        .clickable { selectedMode = mode }.padding(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (mode == ResponseMode.DEEP) Icons.Default.Psychology else Icons.Default.Bolt,
                                        null, tint = if (selectedMode == mode) Accent else SubText
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(mode.label, color = MainText, modifier = Modifier.weight(1f), fontSize = 13.sp)
                                    if (selectedMode == mode) Icon(Icons.Default.Check, null, tint = Accent)
                                }
                            }
                        }
                        "Umum" -> {
                            Text("Tampilan saat ini menggunakan tema Black Gray. Pengaturan bahasa mengikuti bahasa percakapan.", color = SubText, fontSize = 12.sp)
                            Text("Versi aplikasi: 2.4.0", color = MainText, fontSize = 13.sp)
                        }
                        "Penggunaan dan batasan" -> {
                            Text("Batas penggunaan ditentukan oleh akun dan provider, bukan oleh Tein AI.", color = SubText, fontSize = 12.sp)
                            Text("Gemini: Free Tier tersedia untuk model tertentu; kuota dapat berubah.", color = MainText, fontSize = 12.sp)
                            Text("Groq: model Free Plan memiliki batas permintaan dan token per model.", color = MainText, fontSize = 12.sp)
                            Text("OpenRouter: model :free memiliki rate limit. Router openrouter/free hanya memilih model gratis.", color = MainText, fontSize = 12.sp)
                        }
                        "Notifikasi" -> {
                            Text("Notifikasi pesan latar belakang belum tersedia. Chat berjalan saat aplikasi terbuka.", color = SubText, fontSize = 12.sp)
                        }
                        "Suara" -> {
                            Text("Input suara dan percakapan audio belum tersedia pada versi ini.", color = SubText, fontSize = 12.sp)
                        }
                        "Keselamatan & kesejahteraan" -> {
                            Text("Tein AI menggunakan instruksi keselamatan bawaan dan menampilkan peringatan ketika provider mengembalikan error. Pengaturan ini tidak menonaktifkan perlindungan keselamatan.", color = SubText, fontSize = 12.sp)
                        }
                        "Keamanan dan masuk" -> {
                            Text("Akun Google digunakan untuk memilih identitas akun pada perangkat. Versi ini belum menyinkronkan chat ke server.", color = SubText, fontSize = 12.sp)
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
                                Text("Masuk sebagai ${state.googleEmail}", color = Color(0xFF9DD6A7), fontSize = 11.sp)
                            }
                        }
                        "Codex" -> {
                            Text("Bantuan coding tersedia melalui model AI yang dipilih dan skill Android Kotlin Reviewer di menu Skill & Plugin. Integrasi Codex khusus belum tersedia.", color = SubText, fontSize = 12.sp)
                        }
                        "Penyimpanan" -> {
                            Text("${state.chats.size} percakapan tersimpan secara lokal.", color = MainText, fontSize = 13.sp)
                            Text("Lampiran biner tidak disimpan permanen di riwayat pada versi ini.", color = SubText, fontSize = 11.sp)
                            TextButton(onClick = { activeSection = ""; confirmClear = true }) {
                                Text("Hapus seluruh riwayat", color = Color(0xFFFFA8A8))
                            }
                        }
                        "Pusat privasi" -> {
                            Text("API key dienkripsi di perangkat menggunakan Android Keystore. Isi pesan dan file yang dikirim akan diteruskan ke provider AI yang kamu pilih untuk diproses.", color = SubText, fontSize = 12.sp)
                            Text("Riwayat percakapan disimpan lokal dan tidak disinkronkan ke cloud oleh Tein AI.", color = SubText, fontSize = 12.sp)
                        }
                        "Riwayat dan data" -> {
                            Text("Hapus riwayat akan menghapus percakapan lokal dari perangkat ini.", color = SubText, fontSize = 12.sp)
                            TextButton(onClick = { activeSection = ""; confirmClear = true }) {
                                Text("Hapus seluruh riwayat", color = Color(0xFFFFA8A8))
                            }
                        }
                        "Kontrol iklan" -> {
                            Text("Tein AI tidak menampilkan iklan pada versi ini dan tidak memiliki personalisasi iklan.", color = SubText, fontSize = 12.sp)
                        }
                        "Tentang Tein AI" -> {
                            Text("Tein AI 2.4.0", color = MainText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Package: com.tein.ai", color = SubText, fontSize = 12.sp)
                            Text("Dibuat menggunakan Kotlin dan Jetpack Compose.", color = SubText, fontSize = 12.sp)
                        }
                        else -> Text("Pengaturan ini belum tersedia.", color = SubText, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (title == "Keamanan dan masuk") {
                    TextButton(onClick = {
                        onWebClient(webClientId)
                        if (webClientId.isNotBlank()) onGoogleSignIn(webClientId)
                    }) {
                        Text(if (state.googleEmail.isBlank()) "Masuk dengan Google" else "Ganti akun", color = Accent)
                    }
                } else {
                    TextButton(onClick = { onMode(selectedMode); activeSection = "" }) {
                        Text("Selesai", color = Accent)
                    }
                }
            },
            dismissButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (title == "Keamanan dan masuk" && state.googleEmail.isNotBlank()) {
                        TextButton(onClick = onGoogleSignOut) { Text("Keluar", color = Color(0xFFFFA8A8)) }
                    }
                    TextButton(onClick = { activeSection = "" }) { Text("Tutup", color = SubText) }
                }
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = PanelRaised,
            title = { Text("Hapus seluruh riwayat?", color = MainText) },
            text = { Text("Semua percakapan lokal akan dihapus. Tindakan ini tidak dapat dibatalkan.", color = SubText) },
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 5.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MainText, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = MainText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = SubText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ChevronRight, null, tint = SubText, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Panel).border(1.dp, Hairline, RoundedCornerShape(18.dp))
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
