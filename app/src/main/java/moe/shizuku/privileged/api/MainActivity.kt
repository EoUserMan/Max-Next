package moe.shizuku.privileged.api

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.core.content.FileProvider
import android.webkit.MimeTypeMap
import java.util.concurrent.TimeUnit
import androidx.work.WorkManager
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.media3.ui.PlayerView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.MediaItem
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import android.graphics.BitmapFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ShizukuMaxApp() }
    }
}

private enum class MaxPage(val label: String) {
    HOME("Início"), APPS("MAX APPS"), EXPLORER("Explorer"), SHELL("Shell"), FILES("SAF"), TOOLS("Ferramentas"), CONTROL("MAX Control"), AUTOMATION("MAX Automation"), DEVELOPER("MAX Developer"), PERMISSIONS("MAX Permissions"), ACTIVITY("MAX Activity"), PROCESSES("MAX Processes"), BACKUP("MAX Backup"), WIRELESS("MAX Wireless"), TEXT_EDITOR("Editor de texto"), MEDIA("MAX Media")
}

@Composable
private fun ShizukuMaxApp() {
    val context = LocalContext.current
    val colors = darkColorScheme(
        primary = Color(0xFFE9C9FF),
        onPrimary = Color(0xFF24152D),
        secondary = Color(0xFFD7B9EF),
        background = Color(0xFF121116),
        surface = Color(0xFF39363E),
        surfaceVariant = Color(0xFF49454F),
        onSurface = Color(0xFFF4EFF7),
        onSurfaceVariant = Color(0xFFD0C8D5)
    )
    var page by remember { mutableStateOf(MaxPage.HOME) }
    var treeUri by remember { mutableStateOf<Uri?>(null) }
    var editUri by remember { mutableStateOf<Uri?>(null) }
    var editPath by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            treeUri = uri
            page = MaxPage.FILES
        }
    }

    MaterialTheme(colorScheme = colors) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(40.dp),
                        color = Color(0xFF24212B),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF51495D)),
                        shadowElevation = 12.dp
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets(0)
                        ) {
                            listOf(MaxPage.HOME, MaxPage.APPS, MaxPage.EXPLORER, MaxPage.SHELL, MaxPage.TOOLS).forEach { item ->
                                NavigationBarItem(
                                    selected = page == item,
                                    onClick = { page = item },
                                    icon = {
                                        Icon(when (item) {
                                            MaxPage.HOME -> Icons.Default.Home
                                            MaxPage.APPS -> Icons.Default.Apps
                                            MaxPage.EXPLORER -> Icons.Default.FolderOpen
                                            MaxPage.SHELL -> Icons.Default.Terminal
                                            MaxPage.TOOLS -> Icons.Default.Build
                                            else -> Icons.Default.Build
                                        }, contentDescription = item.label)
                                    },
                                    label = null
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                when (page) {
                    MaxPage.HOME -> HomeScreen(
                        onOpenWirelessSettings = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                        },
                        onOpenApps = { page = MaxPage.APPS },
                        onOpenFiles = { page = MaxPage.FILES },
                        onOpenExplorer = { page = MaxPage.EXPLORER },
                        onOpenShell = { page = MaxPage.SHELL },
                        onOpenTools = { page = MaxPage.TOOLS },
                        onOpenControl = { page = MaxPage.CONTROL }, onOpenAutomation = { page = MaxPage.AUTOMATION },
                        onOpenDeveloper = { page = MaxPage.DEVELOPER }, onOpenPermissions = { page = MaxPage.PERMISSIONS },
                        onOpenActivity = { page = MaxPage.ACTIVITY }, onOpenProcesses = { page = MaxPage.PROCESSES },
                        onOpenBackup = { page = MaxPage.BACKUP }, onOpenWireless = { page = MaxPage.WIRELESS }, onOpenTextEditor = { editUri = null; editPath = null; editName = ""; page = MaxPage.TEXT_EDITOR }, onOpenMedia = { page = MaxPage.MEDIA }
                    )
                    MaxPage.APPS -> AppsScreen()
                    MaxPage.EXPLORER -> MaxExplorerScreen(onEditText = { target ->
                        editPath = target
                        editUri = null
                        editName = java.io.File(target).name
                        page = MaxPage.TEXT_EDITOR
                    })
                    MaxPage.SHELL -> MaxShellScreen()
                    MaxPage.FILES -> FileManagerScreen(
                        rootUri = treeUri,
                        onChooseFolder = { folderPicker.launch(treeUri) },
                        onEditFile = { uri, name -> editUri = uri; editPath = null; editName = name; page = MaxPage.TEXT_EDITOR }
                    )
                    MaxPage.TOOLS -> ToolsScreen()
                    MaxPage.TEXT_EDITOR -> MaxTextEditorScreen(initialUri = editUri, initialName = editName, initialPath = editPath)
                    MaxPage.MEDIA -> MaxMediaScreen()
                    else -> MaxModuleScreen(page)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    onOpenWirelessSettings: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenExplorer: () -> Unit,
    onOpenShell: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenControl: () -> Unit = {}, onOpenAutomation: () -> Unit = {}, onOpenDeveloper: () -> Unit = {},
    onOpenPermissions: () -> Unit = {}, onOpenActivity: () -> Unit = {}, onOpenProcesses: () -> Unit = {},
    onOpenBackup: () -> Unit = {}, onOpenWireless: () -> Unit = {}, onOpenTextEditor: () -> Unit = {}, onOpenMedia: () -> Unit = {}
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(54.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("M", color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Max-Next", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Seu serviço Android independente", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onOpenWirelessSettings) { Icon(Icons.Default.Settings, "Configurações") }
            }
        }
        item { ShizukuStatusCard() }
        item {
            Card(shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ACESSO RÁPIDO", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        QuickAction("Desenvolvedor", Icons.Default.Code, onOpenWirelessSettings, Modifier.weight(1f))
                        QuickAction("Depuração USB", Icons.Default.Usb, onOpenWirelessSettings, Modifier.weight(1f))
                        QuickAction("Depuração Wi-Fi", Icons.Default.Wifi, onOpenWireless, Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp)) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Smartphone, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Informações do dispositivo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider()
                    DeviceInfoRow("Versão do MAX", "0.3.0-next")
                    HorizontalDivider()
                    DeviceInfoRow("Versão do Android", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    HorizontalDivider()
                    DeviceInfoRow("Modelo do dispositivo", "${Build.MANUFACTURER} ${Build.MODEL}")
                }
            }
        }
        item {
            Text("MÓDULOS MAX", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Column {
                ModuleCard("MAX Control", "Monitor de bateria, memória e armazenamento", Icons.Default.Tune, onOpenControl)
                ModuleCard("MAX APPS", "Aplicativos instalados e detalhes", Icons.Default.Apps, onOpenApps)
                ModuleCard("MAX Explorer", "Explorador de arquivos", Icons.Default.FolderOpen, onOpenExplorer)
                ModuleCard("MAX Shell", "Terminal de comandos permitido", Icons.Default.Terminal, onOpenShell)
                ModuleCard("MAX Automation", "Rotinas de diagnóstico", Icons.Default.AccountTree, onOpenAutomation)
                ModuleCard("MAX Developer", "Ferramentas técnicas", Icons.Default.Code, onOpenDeveloper)
                ModuleCard("MAX Permissions", "Gerenciamento de permissões", Icons.Default.Security, onOpenPermissions)
                ModuleCard("MAX Activity", "Atividades e aplicativos", Icons.Default.Launch, onOpenActivity)
                ModuleCard("MAX Processes", "Consulta de processos", Icons.Default.Memory, onOpenProcesses)
                ModuleCard("MAX Backup", "Cópias de arquivos acessíveis", Icons.Default.Backup, onOpenBackup)
                ModuleCard("MAX Wireless", "Configuração da depuração sem fio", Icons.Default.Wifi, onOpenWireless)
                ModuleCard("MAX File Manager", "Arquivos e pastas escolhidos", Icons.Default.Folder, onOpenFiles)
                ModuleCard("MAX Text Editor", "Editor de texto", Icons.Default.Edit, onOpenTextEditor)
                ModuleCard("MAX Media", "Imagens, vídeos e áudio", Icons.Default.PlayCircle, onOpenMedia)
            }
        }
        item {
            OutlinedButton(onClick = onOpenTools, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Build, null); Spacer(Modifier.width(8.dp)); Text("Central de ferramentas")
            }
        }
    }
}

@Composable
private fun QuickAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier.heightIn(min = 86.dp),
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary) {
        Column(Modifier.padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.height(6.dp))
            Text(label, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun DeviceInfoRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SupabaseStatusCard() {
    var status by remember { mutableStateOf("Verificando conexão...") }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var authEmail by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var authStatus by remember { mutableStateOf("Entre ou crie uma conta com confirmação por e-mail.") }
    var authBusy by remember { mutableStateOf(false) }
    var pendingVerification by remember { mutableStateOf(false) }
    var sessionEmail by remember { mutableStateOf<String?>(null) }
    var accessToken by remember { mutableStateOf<String?>(null) }

    val checkConnection: () -> Unit = {
        scope.launch {
            checking = true
            status = try {
                val code = withContext(Dispatchers.IO) { SupabaseConnection.checkConnection() }
                if (code in 200..299) "Conectado ao backend" else "Resposta HTTP $code"
            } catch (error: Exception) {
                "Falha de conexão: ${error.message ?: "verifique a internet"}"
            }
            checking = false
        }
    }

    LaunchedEffect(Unit) { checkConnection() }

    Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("SUPABASE • BACKEND", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.weight(1f))
                AssistChip(onClick = {}, label = { Text(if (status == "Conectado ao backend") "Online" else if (checking) "Testando" else "Verificar") })
            }
            Text(status, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Conexão HTTPS usando chave pública do aplicativo. Nenhuma chave administrativa é incluída no APK.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Divider()
            Text("CONTA SHIZUKU-MAX", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (sessionEmail != null) {
                Text("Sessão autenticada: $sessionEmail", fontWeight = FontWeight.SemiBold)
                Text("O token fica somente na memória desta sessão do aplicativo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { accessToken = null; sessionEmail = null; authStatus = "Sessão encerrada." }, modifier = Modifier.fillMaxWidth()) { Text("Sair da conta") }
            } else {
                OutlinedTextField(authEmail, { authEmail = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("E-mail") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email))
                OutlinedTextField(authPassword, { authPassword = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Senha (mínimo 8 caracteres)") }, visualTransformation = PasswordVisualTransformation())
                if (pendingVerification) {
                    OutlinedTextField(otpCode, { otpCode = it.filter(Char::isDigit).take(6) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Código enviado por e-mail") }, placeholder = { Text("000000") })
                    Button(onClick = {
                        authBusy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { SupabaseAuth.verifySignupOtp(authEmail, otpCode) }
                            authStatus = result.message
                            if (result.success) {
                                accessToken = result.accessToken
                                sessionEmail = authEmail.trim()
                                pendingVerification = false
                                otpCode = ""
                            }
                            authBusy = false
                        }
                    }, enabled = !authBusy && otpCode.length == 6 && authEmail.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text(if (authBusy) "Verificando..." else "Confirmar código")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            authBusy = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { SupabaseAuth.signIn(authEmail, authPassword) }
                                authStatus = result.message
                                if (result.success && result.accessToken != null) {
                                    accessToken = result.accessToken
                                    sessionEmail = authEmail.trim()
                                }
                                authBusy = false
                            }
                        }, enabled = !authBusy && authEmail.isNotBlank() && authPassword.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Entrar") }
                        OutlinedButton(onClick = {
                            authBusy = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { SupabaseAuth.signUp(authEmail, authPassword) }
                                authStatus = result.message
                                pendingVerification = result.success
                                authBusy = false
                            }
                        }, enabled = !authBusy && authEmail.isNotBlank() && authPassword.length >= 8, modifier = Modifier.weight(1f)) { Text("Criar conta") }
                    }
                }
            }
            Text(authStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = checkConnection, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (checking) "Testando conexão..." else "Testar conexão")
            }
        }
    }
}

@Composable
private fun ModuleCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: (() -> Unit)? = null
) {
    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppsScreen() {
    val context = LocalContext.current
    val pm = context.packageManager
    val scope = rememberCoroutineScope()
    var stopTarget by remember { mutableStateOf<String?>(null) }
    var actionStatus by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<ApplicationInfo>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<ApplicationInfo?>(null) }

    LaunchedEffect(Unit) {
        apps = runCatching {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
        }.getOrDefault(emptyList())
    }

    Column(Modifier.fillMaxSize().padding(top = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MAX APPS", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${apps.size} aplicativos encontrados", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = {
                apps = runCatching {
                    @Suppress("DEPRECATION")
                    pm.getInstalledApplications(PackageManager.GET_META_DATA)
                        .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
                }.getOrDefault(emptyList())
            }) { Icon(Icons.Default.Refresh, contentDescription = "Atualizar lista") }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text("Buscar nome ou pacote") }, singleLine = true
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = showSystem, onClick = { showSystem = true }, label = { Text("Todos") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = !showSystem, onClick = { showSystem = false }, label = { Text("Somente usuário") })
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(apps.filter { app ->
                val system = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = pm.getApplicationLabel(app).toString()
                (showSystem || !system) && (label.contains(query, true) || app.packageName.contains(query, true))
            }, key = { it.packageName }) { app ->
                val label = pm.getApplicationLabel(app).toString()
                val system = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                ListItem(
                    modifier = Modifier.clickable { selected = app },
                    headlineContent = { Text(label, maxLines = 1) },
                    supportingContent = { Text(app.packageName, maxLines = 1) },
                    leadingContent = {
                        Icon(if (system) Icons.Default.Android else Icons.Default.Apps, null, tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingContent = {
                        IconButton(onClick = {
                            val launch = pm.getLaunchIntentForPackage(app.packageName)
                            if (launch != null) context.startActivity(launch)
                            else selected = app
                        }) { Icon(Icons.Default.PlayArrow, contentDescription = "Abrir aplicativo") }
                    }
                )
                HorizontalDivider()
            }
        }
    }

    selected?.let { app ->
        val label = pm.getApplicationLabel(app).toString()
        val launchable = pm.getLaunchIntentForPackage(app.packageName) != null
        val appInfo = runCatching { pm.getPackageInfo(app.packageName, 0) }.getOrNull()
        val systemApp = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                    Text(if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "Aplicativo do sistema" else "Aplicativo instalado pelo usuário")
                    Text(if (launchable) "Pode ser iniciado pelo MAX." else "Não possui Activity de inicialização pública.")
                    Text("Versão: ${appInfo?.versionName ?: "desconhecida"}", style = MaterialTheme.typography.bodySmall)
                    Text("UID: ${app.uid}", style = MaterialTheme.typography.bodySmall)
                    if (actionStatus.isNotBlank()) Text(actionStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    TextButton(onClick = { stopTarget = app.packageName }) { Text("Forçar parada (Shizuku)") }
                    if (!systemApp) TextButton(onClick = {
                        selected = null
                        runCatching { context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))) }
                            .onFailure { actionStatus = "Não foi possível abrir a desinstalação: ${it.message}" }
                    }) { Text("Desinstalar…", color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selected = null
                    pm.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                }, enabled = launchable) { Text("Abrir") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        selected = null
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}")))
                    }) { Text("Detalhes") }
                    TextButton(onClick = { selected = null }) { Text("Fechar") }
                }
            }
        )
    }

    stopTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { stopTarget = null },
            title = { Text("Forçar parada?") },
            text = { Text("Solicitar ao Android o encerramento de " + target + ". Tarefas em andamento podem ser interrompidas.") },
            confirmButton = { TextButton(onClick = {
                stopTarget = null
                scope.launch {
                    actionStatus = withContext(Dispatchers.IO) { MaxShizukuService.forceStopPackage(target) }
                }
            }) { Text("Confirmar") } },
            dismissButton = { TextButton(onClick = { stopTarget = null }) { Text("Cancelar") } }
        )
    }

}

@Composable
private fun FileManagerScreen(rootUri: Uri?, onChooseFolder: () -> Unit, onEditFile: (Uri, String) -> Unit) {
    val context = LocalContext.current
    var current by remember(rootUri) { mutableStateOf(rootUri?.let { DocumentFile.fromTreeUri(context, it) }) }
    var refresh by remember { mutableIntStateOf(0) }
    var createName by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selectedItem by remember { mutableStateOf<DocumentFile?>(null) }
    var renameName by remember { mutableStateOf("") }
    var showRename by remember { mutableStateOf(false) }
    var showProperties by remember { mutableStateOf(false) }
    var propertiesText by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    val selectedUris = remember { mutableStateListOf<Uri>() }

    val files = remember(current, refresh) {
        runCatching { current?.listFiles()?.sortedWith(compareBy<DocumentFile>({ !it.isDirectory }, { it.name?.lowercase().orEmpty() })) ?: emptyList() }
            .getOrDefault(emptyList())
    }

    Column(Modifier.fillMaxSize().padding(top = 18.dp)) {
        Text("MAX File Manager", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(current?.name ?: "Nenhuma pasta selecionada", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onChooseFolder, modifier = Modifier.weight(1f)) { Text(if (rootUri == null) "Escolher pasta" else "Trocar pasta") }
            OutlinedButton(onClick = { refresh++ }, enabled = current != null) { Icon(Icons.Default.Refresh, null) }
            OutlinedButton(onClick = { showCreate = true }, enabled = current?.canWrite() == true) { Icon(Icons.Default.CreateNewFolder, null) }
        }
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Pesquisar nesta pasta") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        if (selectedUris.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${selectedUris.size} selecionados", modifier = Modifier.weight(1f))
                TextButton(onClick = { confirmBatchDelete = true }) { Text("Excluir selecionados", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { selectedUris.clear() }) { Text("Cancelar") }
            }
        }
        if (rootUri == null) {
            Spacer(Modifier.height(20.dp))
            Text("Escolha uma pasta para começar a navegar. O Android mostrará somente os locais que a versão do sistema permite autorizar pelo seletor de arquivos.")
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
                if (current?.uri != rootUri) {
                    item {
                        ListItem(
                            modifier = Modifier.clickable { current = current?.parentFile },
                            headlineContent = { Text("..  Pasta anterior") },
                            leadingContent = { Icon(Icons.Default.ArrowUpward, null) }
                        )
                    }
                }
                items(files.filter { it.name.orEmpty().contains(query, true) }, key = { it.uri.toString() }) { file ->
                    ListItem(
                        modifier = Modifier.clickable {
                            if (selectedUris.isNotEmpty()) {
                                if (file.uri in selectedUris) selectedUris.remove(file.uri) else selectedUris.add(file.uri)
                            } else if (file.isDirectory) current = file else openDocument(context, file)
                        },
                        headlineContent = { Text(file.name ?: "(sem nome)", maxLines = 1) },
                        supportingContent = { Text(if (file.isDirectory) "Pasta" else file.type ?: "Arquivo") },
                        leadingContent = {
                            Icon(if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = file.uri in selectedUris, onCheckedChange = { checked ->
                                    if (checked && file.uri !in selectedUris) selectedUris.add(file.uri)
                                    if (!checked) selectedUris.remove(file.uri)
                                })
                                IconButton(onClick = { selectedItem = file; renameName = file.name.orEmpty() }) { Icon(Icons.Default.MoreVert, contentDescription = "Ações") }
                            }
                        }
                    )
                    HorizontalDivider()
                }
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(8.dp)) }
        Text(
            "A navegação e as operações usam as permissões concedidas pelo seletor SAF. Android/data, Android/obb e diretórios privados do sistema podem continuar bloqueados pelo Android; o acesso Shizuku ainda não está conectado.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }


    selectedItem?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedItem = null },
            title = { Text(item.name ?: "Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (item.isDirectory) "Pasta" else (item.type ?: "Arquivo"))
                    Text("URI: " + item.uri.toString(), style = MaterialTheme.typography.bodySmall)
                    if (item.isFile) Text("Tamanho: " + item.length() + " bytes", style = MaterialTheme.typography.bodySmall)
                    val itemType = if (item.isDirectory) "Pasta" else (item.type ?: "Arquivo")
                    TextButton(onClick = {
                        propertiesText = "Nome: ${item.name}\nTipo: $itemType\nTamanho: ${item.length()} bytes\nURI: ${item.uri}"
                        showProperties = true
                        selectedItem = null
                    }) { Text("Propriedades") }
                    val editableExtensions = setOf("txt", "md", "kt", "kts", "java", "json", "xml", "html", "css", "js", "ts", "py", "sh", "sql", "yml", "yaml", "gradle", "properties", "log", "csv")
                    val canEditText = item.type?.startsWith("text/") == true || item.name.orEmpty().substringAfterLast('.', "").lowercase() in editableExtensions
                    if (item.isFile && canEditText) TextButton(onClick = {
                        onEditFile(item.uri, item.name ?: "arquivo.txt")
                        selectedItem = null
                    }) { Text("Editar no MAX Text Editor") }
                    TextButton(onClick = { showRename = true }) { Text("Renomear") }
                    TextButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = item.type ?: "*/*"
                            putExtra(Intent.EXTRA_STREAM, item.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, "Compartilhar arquivo"))
                    }) { Text("Compartilhar") }
                    TextButton(onClick = { confirmDelete = true }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = { selectedItem = null }) { Text("Fechar") } }
        )
    }
    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false; selectedItem = null },
            title = { Text("Renomear item") },
            text = { OutlinedTextField(renameName, { renameName = it }, singleLine = true, label = { Text("Novo nome") }) },
            confirmButton = { TextButton(onClick = {
                val success = runCatching { selectedItem?.renameTo(renameName.trim()) == true }.getOrDefault(false)
                message = if (success) "Item renomeado." else "Não foi possível renomear."
                showRename = false; selectedItem = null; refresh++
            }, enabled = renameName.isNotBlank()) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { showRename = false; selectedItem = null }) { Text("Cancelar") } }
        )
    }
    if (showProperties) {
        AlertDialog(
            onDismissRequest = { showProperties = false },
            title = { Text("Propriedades") },
            text = { Text(propertiesText) },
            confirmButton = { TextButton(onClick = { showProperties = false }) { Text("Fechar") } }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false; selectedItem = null },
            title = { Text("Excluir item?") },
            text = { Text("O Android removerá o item usando a autorização SAF concedida.") },
            confirmButton = { TextButton(onClick = {
                val success = runCatching { selectedItem?.delete() == true }.getOrDefault(false)
                message = if (success) "Item excluído." else "Não foi possível excluir."
                confirmDelete = false; selectedItem = null; refresh++
            }) { Text("Excluir", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false; selectedItem = null }) { Text("Cancelar") } }
        )
    }
    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text("Excluir itens selecionados?") },
            text = { Text("Serão removidos ${selectedUris.size} itens.") },
            confirmButton = { TextButton(onClick = {
                val targets = files.filter { it.uri in selectedUris }
                val count = targets.count { runCatching { it.delete() }.getOrDefault(false) }
                message = "$count item(ns) removido(s)."
                selectedUris.clear(); confirmBatchDelete = false; refresh++
            }) { Text("Excluir", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmBatchDelete = false }) { Text("Cancelar") } }
        )
    }
    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false; createName = "" },
            title = { Text("Nova pasta") },
            text = {
                OutlinedTextField(value = createName, onValueChange = { createName = it }, label = { Text("Nome da pasta") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val created = runCatching { current?.createDirectory(createName.trim()) }.getOrNull()
                    message = if (created != null) "Pasta criada." else "Não foi possível criar a pasta."
                    showCreate = false
                    createName = ""
                    refresh++
                }, enabled = createName.isNotBlank()) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancelar") } }
        )
    }
}

private fun openDocument(context: android.content.Context, file: DocumentFile) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(file.uri, file.type ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}

@Composable
private fun ToolsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var serviceStatus by remember { mutableStateOf(if (MaxShizukuService.isConnected()) "Serviço MAX conectado" else "Serviço MAX ainda não conectado") }
    var output by remember { mutableStateOf("Conecte o serviço para executar diagnósticos.") }
    var directory by remember { mutableStateOf("/storage/emulated/0") }
    var busy by remember { mutableStateOf(false) }

    val diagnostics = listOf(
        "identity" to "Identidade do processo privilegiado",
        "android" to "Versão do Android",
        "model" to "Modelo do dispositivo",
        "storage" to "Espaço de armazenamento",
        "battery" to "Estado da bateria",
        "packages" to "Pacotes de aplicativos de usuário",
        "display-size" to "Resolução da tela",
        "display-density" to "Densidade da tela",
        "memory" to "Memória do sistema"
    )

    fun runDiagnostic(id: String) {
        if (!MaxShizukuService.isConnected()) {
            output = "Conecte o serviço MAX primeiro."
            return
        }
        scope.launch {
            busy = true
            output = "Executando diagnóstico…"
            output = withContext(Dispatchers.IO) { MaxShizukuService.runDiagnostic(id) }
            busy = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(top = 18.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Ferramentas MAX", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Serviço remoto executado pelo Shizuku, com operações controladas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("MAX CORE • USER SERVICE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(serviceStatus, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Button(
                        onClick = {
                            MaxShizukuService.bind(context) { serviceStatus = it }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Power, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Conectar serviço MAX")
                    }
                    OutlinedButton(
                        onClick = {
                            MaxShizukuService.unbind()
                            serviceStatus = "Serviço MAX desconectado."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Desconectar serviço") }
                }
            }
        }
        item {
            Text("MAX TERMINAL • DIAGNÓSTICOS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        items(diagnostics) { (id, label) ->
            OutlinedButton(
                onClick = { runDiagnostic(id) },
                enabled = !busy && MaxShizukuService.isConnected(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Terminal, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(label)
            }
        }
        item {
            Text("MAX EXPLORER • LISTAGEM", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            OutlinedTextField(
                value = directory,
                onValueChange = { directory = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Caminho no armazenamento compartilhado") },
                singleLine = true
            )
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        output = "Lendo diretório…"
                        val result = withContext(Dispatchers.IO) {
                            MaxShizukuService.listDirectory(directory.trim()).joinToString("\n")
                        }
                        output = result
                        busy = false
                    }
                },
                enabled = !busy && MaxShizukuService.isConnected() && directory.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Listar pasta")
            }
            Text(
                "A listagem é somente leitura e limitada ao armazenamento compartilhado. Android/data e Android/obb dependem das regras da versão do Android e do fabricante.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SAÍDA", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                    Text(output, style = MaterialTheme.typography.bodySmall)
                    if (output.isNotBlank() && !output.startsWith("Conecte")) {
                        OutlinedButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Relatório MAX • Shizuku-Max")
                                putExtra(Intent.EXTRA_TEXT, output)
                            }
                            context.startActivity(Intent.createChooser(share, "Compartilhar relatório"))
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text("Compartilhar resultado")
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun MaxExplorerScreen(onEditText: (String) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("max_explorer", 0) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
    var showFavorites by remember { mutableStateOf(false) }
    var path by remember { mutableStateOf("/storage/emulated/0") }
    var pathHistory by remember { mutableStateOf(listOf("/storage/emulated/0")) }
    var historyIndex by remember { mutableIntStateOf(0) }
    var tabs by remember { mutableStateOf(listOf("/storage/emulated/0")) }
    var activeTab by remember { mutableStateOf(0) }
    var entries by remember { mutableStateOf<List<String>>(emptyList()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Conecte o serviço MAX na aba Ferramentas.") }
    var loading by remember { mutableStateOf(false) }
    var dialogValue by remember { mutableStateOf("") }
    var dialogMode by remember { mutableStateOf("") }
    var createFolder by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("Nome") }
    var sortExpanded by remember { mutableStateOf(false) }
    var fileInfo by remember { mutableStateOf<String?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var batchDestination by remember { mutableStateOf("") }
    var showTrash by remember { mutableStateOf(false) }
    var trashItems by remember { mutableStateOf<List<String>>(emptyList()) }
    val multiSelected = remember { mutableStateListOf<String>() }

    fun load(target: String, recordHistory: Boolean = true, targetHistoryIndex: Int? = null) {
        scope.launch {
            loading = true
            val result = withContext(Dispatchers.IO) { MaxShizukuService.listDirectory(target) }
            if (result.size == 1 && result.first().startsWith("ERRO:")) {
                entries = emptyList(); status = result.first()
            } else {
                entries = result
                if (targetHistoryIndex != null) historyIndex = targetHistoryIndex
                else if (recordHistory && target != path) {
                    pathHistory = (pathHistory.take(historyIndex + 1) + target).takeLast(100)
                    historyIndex = pathHistory.lastIndex
                }
                path = target
                status = "${result.size} itens"
                tabs = tabs.toMutableList().also { while (it.size <= activeTab) it.add(target); it[activeTab] = target }
            }
            loading = false
        }
    }
    fun operate(action: String, value: String = "") {
        if (action == "mkdir") {
            scope.launch {
                loading = true
                status = withContext(Dispatchers.IO) { MaxShizukuService.createDirectory("${path.trimEnd('/')}/$value") }
                load(path)
            }
            return
        }
        val item = selected ?: return
        scope.launch {
            loading = true
            val result = withContext(Dispatchers.IO) {
                when (action) {
                    "delete" -> MaxShizukuService.trashPath(item)
                    "rename" -> MaxShizukuService.renamePath(item, value)
                    "copy" -> MaxShizukuService.copyPath(item, value)
                    "move" -> MaxShizukuService.movePath(item, value)
                    "zip" -> MaxShizukuService.createZip(item, value)
                    "unzip" -> MaxShizukuService.extractZip(item, value)
                    "mkdir" -> MaxShizukuService.createDirectory("${path.trimEnd('/')}/$value")
                    else -> "Ação desconhecida."
                }
            }
            status = result
            selected = null
            dialogMode = ""
            dialogValue = ""
            load(path)
        }
    }
    fun sortEntries(mode: String) {
        sortMode = mode
        val folderFirst = compareBy<String> { if (it.startsWith("DIR\t")) 0 else 1 }
        entries = when (mode) {
            "Tamanho" -> entries.sortedWith(folderFirst.thenByDescending { it.split('\t', limit = 4).getOrNull(1)?.toLongOrNull() ?: 0L })
            "Tipo" -> entries.sortedWith(folderFirst.thenBy { it.split('\t', limit = 4).getOrNull(3)?.substringAfterLast('.', "")?.lowercase().orEmpty() }.thenBy { it.substringAfterLast('\t').lowercase() })
            "Data" -> entries.sortedWith(folderFirst.thenByDescending { it.split('\t', limit = 4).getOrNull(2)?.toLongOrNull() ?: 0L })
            else -> entries.sortedWith(folderFirst.thenBy { it.substringAfterLast('\t').lowercase() })
        }
    }

    LaunchedEffect(Unit) { if (MaxShizukuService.isConnected()) load(path) }

    Column(Modifier.fillMaxSize().padding(top = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MAX EXPLORER", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Gerenciamento de arquivos pelo Shizuku", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { scope.launch { trashItems = withContext(Dispatchers.IO) { MaxShizukuService.listTrash() }; showTrash = true } }, enabled = !loading && MaxShizukuService.isConnected()) { Icon(Icons.Default.DeleteSweep, "Lixeira") }
            IconButton(onClick = {
                val updated = favorites.toMutableSet()
                if (updated.contains(path)) updated.remove(path) else updated.add(path)
                favorites = updated
                prefs.edit().putStringSet("favorites", updated).apply()
            }) { Icon(if (favorites.contains(path)) Icons.Default.Star else Icons.Default.StarBorder, "Favoritar pasta") }
            IconButton(onClick = { showFavorites = true }) { Icon(Icons.Default.Bookmarks, "Favoritos") }
            IconButton(onClick = { load(path) }, enabled = !loading && MaxShizukuService.isConnected()) { Icon(Icons.Default.Refresh, "Atualizar") }
        }
        OutlinedTextField(path, { path = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Caminho") })
        Row(verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { index, tabPath ->
                AssistChip(onClick = { activeTab = index; load(tabPath) }, label = { Text("Aba " + (index + 1), maxLines = 1) }, leadingIcon = { Icon(Icons.Default.FolderOpen, null) })
            }
            IconButton(onClick = {
                tabs = tabs + path
                activeTab = tabs.lastIndex
                load(path)
            }) { Icon(Icons.Default.Add, "Nova aba") }
            if (tabs.size > 1) IconButton(onClick = {
                tabs = tabs.filterIndexed { index, _ -> index != activeTab }
                activeTab = (activeTab - 1).coerceAtLeast(0)
                load(tabs[activeTab])
            }) { Icon(Icons.Default.Close, "Fechar aba atual") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(searchQuery, { searchQuery = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("Pesquisar em toda a pasta") }, leadingIcon = { Icon(Icons.Default.Search, null) })
            Button(onClick = {
                if (searchQuery.isNotBlank()) scope.launch {
                    loading = true
                    val found = withContext(Dispatchers.IO) { MaxShizukuService.searchFiles(path, searchQuery) }
                    entries = found
                    searchMode = true
                    status = if (found.any { it.startsWith("ERRO:") }) found.first() else "${found.size} resultados (máximo 500)"
                    loading = false
                }
            }, enabled = !loading && searchQuery.isNotBlank() && MaxShizukuService.isConnected()) { Icon(Icons.Default.Search, "Pesquisar") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { load(path.trim()) }, enabled = !loading && path.isNotBlank() && MaxShizukuService.isConnected(), modifier = Modifier.weight(1f)) { Text("Abrir caminho") }
            IconButton(onClick = { if (historyIndex > 0) load(pathHistory[historyIndex - 1], recordHistory = false, targetHistoryIndex = historyIndex - 1) }, enabled = !loading && historyIndex > 0) { Icon(Icons.Default.ArrowBack, "Voltar no histórico") }
            IconButton(onClick = { if (historyIndex < pathHistory.lastIndex) load(pathHistory[historyIndex + 1], recordHistory = false, targetHistoryIndex = historyIndex + 1) }, enabled = !loading && historyIndex < pathHistory.lastIndex) { Icon(Icons.Default.ArrowForward, "Avançar no histórico") }
            OutlinedButton(onClick = { val parent = java.io.File(path).parent; if (parent != null && parent.startsWith("/storage/emulated/0")) load(parent) }, enabled = !loading && path != "/storage/emulated/0") { Icon(Icons.Default.ArrowUpward, "Voltar") }
            OutlinedButton(onClick = { createFolder = true }, enabled = !loading && MaxShizukuService.isConnected()) { Icon(Icons.Default.CreateNewFolder, "Nova pasta") }
            Box {
                OutlinedButton(onClick = { sortExpanded = true }, enabled = entries.isNotEmpty()) { Icon(Icons.Default.Sort, "Ordenar"); Text(sortMode) }
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    listOf("Nome", "Tamanho", "Tipo", "Data").forEach { mode ->
                        DropdownMenuItem(text = { Text(mode) }, onClick = { sortExpanded = false; sortEntries(mode) })
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(status, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (searchMode) TextButton(onClick = { searchMode = false; searchQuery = ""; load(path) }) { Text("Limpar busca") }
        }
        if (multiSelected.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${multiSelected.size} selecionados", modifier = Modifier.weight(1f))
                TextButton(onClick = { confirmBatchDelete = true }, enabled = !loading) { Text("Lixeira", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { multiSelected.clear() }) { Text("Cancelar") }
            }
            OutlinedTextField(batchDestination, { batchDestination = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Destino para copiar/mover em lote") }, placeholder = { Text("/storage/emulated/0/Download") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val targets = multiSelected.toList()
                    if (batchDestination.isBlank()) status = "Informe a pasta de destino."
                    else scope.launch {
                        loading = true
                        var ok = 0
                        targets.forEach { item ->
                            val destination = batchDestination.trimEnd('/') + "/" + java.io.File(item).name
                            val result = withContext(Dispatchers.IO) { MaxShizukuService.copyPath(item, destination) }
                            if (!result.startsWith("ERRO")) ok++
                        }
                        status = "$ok de ${targets.size} itens copiados."
                        multiSelected.clear()
                        load(path)
                    }
                }, enabled = !loading && batchDestination.isNotBlank() && MaxShizukuService.isConnected(), modifier = Modifier.weight(1f)) { Text("Copiar em lote") }
                OutlinedButton(onClick = {
                    val targets = multiSelected.toList()
                    if (batchDestination.isBlank()) status = "Informe a pasta de destino."
                    else scope.launch {
                        loading = true
                        var ok = 0
                        targets.forEach { item ->
                            val destination = batchDestination.trimEnd('/') + "/" + java.io.File(item).name
                            val result = withContext(Dispatchers.IO) { MaxShizukuService.movePath(item, destination) }
                            if (!result.startsWith("ERRO")) ok++
                        }
                        status = "$ok de ${targets.size} itens movidos."
                        multiSelected.clear()
                        load(path)
                    }
                }, enabled = !loading && batchDestination.isNotBlank() && MaxShizukuService.isConnected(), modifier = Modifier.weight(1f)) { Text("Mover em lote") }
            }
        }
        HorizontalDivider()
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 6.dp)) {
            items(entries, key = { it }) { entry ->
                val parts = entry.split('\t', limit = 4)
                val isDirectory = parts.getOrNull(0) == "DIR"
                val size = parts.getOrNull(1).orEmpty()
                val rawName = parts.getOrNull(3) ?: parts.getOrNull(2) ?: entry
                val fullPath = if (searchMode) rawName else "${path.trimEnd('/')}/$rawName"
                val name = rawName.substringAfterLast("/")
                ListItem(
                    modifier = Modifier.clickable { if (multiSelected.contains(fullPath)) multiSelected.remove(fullPath) else if (isDirectory && !searchMode) load(fullPath) else selected = fullPath },
                    leadingContent = { Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = multiSelected.contains(fullPath), onCheckedChange = { checked -> if (checked) multiSelected.add(fullPath) else multiSelected.remove(fullPath) }); Icon(if (isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary) } },
                    headlineContent = { Text(name, maxLines = 1) },
                    supportingContent = { Text((if (isDirectory) "Pasta" else "Arquivo • $size bytes") + if (searchMode) " • Resultado da busca" else "") },
                    trailingContent = { IconButton(onClick = { selected = fullPath }) { Icon(Icons.Default.MoreVert, "Ações") } }
                )
                HorizontalDivider()
            }
        }
        Text("Operações limitadas ao armazenamento compartilhado acessível. Android/data e Android/obb podem continuar protegidos pelo sistema.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (showTrash) {
        AlertDialog(
            onDismissRequest = { showTrash = false },
            title = { Text("Lixeira MAX") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    if (trashItems.isEmpty()) item { Text("A lixeira está vazia.") }
                    items(trashItems, key = { it }) { row ->
                        val parts = row.split('\t', limit = 5)
                        val id = parts.getOrNull(1).orEmpty()
                        val original = parts.getOrNull(3).orEmpty()
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(original.substringAfterLast("/"), fontWeight = FontWeight.SemiBold)
                            Text(original, style = MaterialTheme.typography.bodySmall)
                            Row {
                                TextButton(onClick = {
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { MaxShizukuService.restoreTrash(id) }
                                        status = result
                                        trashItems = withContext(Dispatchers.IO) { MaxShizukuService.listTrash() }
                                        load(path)
                                    }
                                }) { Text("Restaurar") }
                                TextButton(onClick = {
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { MaxShizukuService.permanentlyDeleteTrash(id) }
                                        status = result
                                        trashItems = withContext(Dispatchers.IO) { MaxShizukuService.listTrash() }
                                    }
                                }) { Text("Excluir definitivamente", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTrash = false }) { Text("Fechar") } }
        )
    }
    if (showFavorites) {
        AlertDialog(
            onDismissRequest = { showFavorites = false },
            title = { Text("Pastas favoritas") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    if (favorites.isEmpty()) item { Text("Nenhuma pasta favorita salva.") }
                    items(favorites.toList().sorted(), key = { it }) { savedPath ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showFavorites = false; load(savedPath) }, modifier = Modifier.weight(1f)) { Text(savedPath, maxLines = 2) }
                            IconButton(onClick = {
                                val updated = favorites.toMutableSet().apply { remove(savedPath) }
                                favorites = updated
                                prefs.edit().putStringSet("favorites", updated).apply()
                            }) { Icon(Icons.Default.StarBorder, "Remover favorito") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFavorites = false }) { Text("Fechar") } }
        )
    }
    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text("Excluir vários itens?") },
            text = { Text("${multiSelected.size} itens serão movidos para a Lixeira MAX e poderão ser restaurados.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmBatchDelete = false
                    scope.launch {
                        loading = true
                        var completed = 0
                        multiSelected.toList().forEach { item ->
                            val result = withContext(Dispatchers.IO) { MaxShizukuService.trashPath(item) }
                            if (!result.startsWith("ERRO")) completed++
                        }
                        multiSelected.clear()
                        status = "$completed itens enviados para a Lixeira MAX"
                        load(path)
                    }
                }) { Text("Mover para lixeira", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmBatchDelete = false }) { Text("Cancelar") } }
        )
    }
    fileInfo?.let { info -> AlertDialog(onDismissRequest = { fileInfo = null }, title = { Text("Propriedades") }, text = { Text(info) }, confirmButton = { TextButton(onClick = { fileInfo = null }) { Text("Fechar") } }) }
    if (createFolder) {
        AlertDialog(onDismissRequest = { createFolder = false }, title = { Text("Nova pasta") },
            text = { OutlinedTextField(dialogValue, { dialogValue = it }, label = { Text("Nome da pasta") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { createFolder = false; operate("mkdir", dialogValue) }, enabled = dialogValue.isNotBlank()) { Text("Criar") } },
            dismissButton = { TextButton(onClick = { createFolder = false; dialogValue = "" }) { Text("Cancelar") } })
    }
    selected?.let { item ->
        AlertDialog(onDismissRequest = { selected = null; dialogMode = ""; dialogValue = "" },
            title = { Text("Ações do item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item, style = MaterialTheme.typography.bodySmall)
                    if (java.io.File(item).isFile) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { openExplorerFile(context, item, false) }) { Text("Abrir") }
                        TextButton(onClick = { openExplorerFile(context, item, true) }) { Text("Compartilhar") }
                    }
                    val editableExtensions = setOf("txt", "md", "kt", "kts", "java", "json", "xml", "html", "css", "js", "ts", "py", "sh", "sql", "yml", "yaml", "gradle", "properties", "log", "csv")
                    if (java.io.File(item).isFile && java.io.File(item).extension.lowercase() in editableExtensions) {
                        TextButton(onClick = { onEditText(item); selected = null; dialogMode = ""; dialogValue = "" }) { Text("Editar no MAX Text Editor") }
                    }
                    val otherTabPath = tabs.firstOrNull { it != path }
                    if (otherTabPath != null) {
                        Text("Outra aba: $otherTabPath", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { operate("copy", otherTabPath.trimEnd('/') + "/" + java.io.File(item).name) }) { Text("Copiar para outra aba") }
                        TextButton(onClick = { operate("move", otherTabPath.trimEnd('/') + "/" + java.io.File(item).name) }) { Text("Mover para outra aba") }
                    }
                    TextButton(onClick = { scope.launch { fileInfo = withContext(Dispatchers.IO) { MaxShizukuService.getFileInfo(item) } } }) { Text("Ver propriedades") }
                    TextButton(onClick = { operate("zip", "${path.trimEnd('/')}/${java.io.File(item).name}.zip") }) { Text("Compactar em ZIP aqui") }
                    if (item.endsWith(".zip", true)) TextButton(onClick = { operate("unzip", path) }) { Text("Extrair ZIP nesta pasta") }
                    if (dialogMode.isNotEmpty()) OutlinedTextField(dialogValue, { dialogValue = it }, label = { Text(when(dialogMode) { "rename" -> "Novo nome"; "copy" -> "Caminho de destino"; else -> "Novo caminho" }) }, singleLine = true)
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { if (dialogMode.isEmpty()) dialogMode = "rename" else operate(dialogMode, dialogValue) }) { Text(if (dialogMode == "rename") "Renomear" else "Renomear…") }
                    TextButton(onClick = { if (dialogMode.isEmpty()) dialogMode = "copy" else operate(dialogMode, dialogValue) }) { Text(if (dialogMode == "copy") "Copiar" else "Copiar…") }
                    TextButton(onClick = { if (dialogMode.isEmpty()) dialogMode = "move" else operate(dialogMode, dialogValue) }) { Text(if (dialogMode == "move") "Mover" else "Mover…") }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { operate("delete") }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { selected = null; dialogMode = ""; dialogValue = "" }) { Text("Fechar") }
                }
            })
    }
}

@Composable
private fun MaxShellScreen() {
    val scope = rememberCoroutineScope()
    var command by remember { mutableStateOf("id") }
    var output by remember { mutableStateOf("MAX Shell pronto. Conecte o serviço MAX para executar comandos permitidos.") }
    var busy by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(listOf("id", "pwd", "getprop ro.build.version.release", "df -h")) }

    fun execute(value: String) {
        val clean = value.trim()
        if (clean.isBlank()) return
        if (!MaxShizukuService.isConnected()) {
            output = "Serviço MAX desconectado. Abra Ferramentas e conecte o serviço Shizuku."
            return
        }
        scope.launch {
            busy = true
            output = "$ $clean\nExecutando…"
            val result = withContext(Dispatchers.IO) { MaxShizukuService.executeShell(clean) }
            output = "$ $clean\n$result"
            history = (listOf(clean) + history.filterNot { it == clean }).take(12)
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("MAX SHELL", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Terminal Shizuku • comandos de consulta permitidos", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = command,
            onValueChange = { command = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Comando") },
            placeholder = { Text("Ex.: getprop ro.product.model") }
        )
        Button(onClick = { execute(command) }, enabled = !busy && command.isNotBlank() && MaxShizukuService.isConnected(),
            modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text(if (busy) "Executando…" else "Executar")
        }
        Text("Comandos disponíveis: id, whoami, pwd, date, getprop (propriedades permitidas), df -h, ls, pm list packages e dumpsys battery.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("SAÍDA DO TERMINAL", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Box(Modifier.fillMaxSize().padding(14.dp)) {
                Text(output, style = MaterialTheme.typography.bodySmall)
                if (busy) CircularProgressIndicator(Modifier.align(Alignment.TopEnd).size(18.dp), strokeWidth = 2.dp)
            }
        }
        Text("Comandos recentes", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            history.take(4).forEach { item ->
                AssistChip(onClick = { command = item }, label = { Text(item, maxLines = 1) })
            }
        }
    }
}


@Composable
private fun MaxModuleScreen(page: MaxPage) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var output by remember { mutableStateOf("Conecte o serviço MAX na aba Ferramentas.") }
    var busy by remember { mutableStateOf(false) }
    var packageName by remember { mutableStateOf("") }
    var confirmForceStop by remember { mutableStateOf(false) }
    var lastAutomationReport by remember { mutableStateOf("") }
    var backupSource by remember { mutableStateOf("") }
    var backupDestination by remember { mutableStateOf("") }
    var backupFolder by remember { mutableStateOf("/storage/emulated/0/MAX_Backups") }
    var backupVersions by remember { mutableStateOf<List<String>>(emptyList()) }
    val actions = when (page) {
        MaxPage.CONTROL -> listOf("identity" to "Identidade", "android" to "Android", "model" to "Modelo", "storage" to "Armazenamento", "battery" to "Bateria", "memory" to "Memória RAM", "display-size" to "Resolução", "display-density" to "Densidade")
        MaxPage.AUTOMATION -> listOf("identity" to "Verificar serviço", "battery" to "Verificar bateria", "storage" to "Verificar armazenamento", "memory" to "Verificar memória", "packages" to "Listar aplicativos")
        MaxPage.DEVELOPER -> listOf("identity" to "UID e processo", "android" to "Versão Android", "model" to "Modelo", "packages" to "Pacotes instalados", "display-size" to "Resolução", "display-density" to "Densidade")
        MaxPage.PROCESSES -> listOf("processes" to "Listar processos", "packages" to "Listar pacotes", "identity" to "Identidade do serviço")
        else -> emptyList()
    }
    fun run(id: String) {
        if (!MaxShizukuService.isConnected()) { output = "Conecte e autorize o Shizuku-Max primeiro."; return }
        scope.launch { busy = true; output = withContext(Dispatchers.IO) { MaxShizukuService.runDiagnostic(id) }; busy = false }
    }
    LazyColumn(Modifier.fillMaxSize().padding(top = 18.dp), contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(page.label.uppercase(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(when (page) {
                MaxPage.CONTROL -> "Painel de monitoramento do dispositivo."
                MaxPage.AUTOMATION -> "Rotinas prontas de diagnóstico. Não alteram configurações sem confirmação."
                MaxPage.DEVELOPER -> "Consultas técnicas do ambiente Android."
                MaxPage.PERMISSIONS -> "Gerencie permissões usando as telas oficiais do Android."
                MaxPage.ACTIVITY -> "Inicie aplicativos e abra suas informações."
                MaxPage.PROCESSES -> "Consulta somente leitura de processos."
                MaxPage.BACKUP -> "Cópia de arquivos compartilhados e pastas autorizadas pelo seletor Android."
                MaxPage.WIRELESS -> "Configurações para iniciar o Shizuku por depuração sem fio."
                else -> "Ferramentas MAX."
            }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when (page) {
            MaxPage.PERMISSIONS -> {
                item { OutlinedTextField(packageName, { packageName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Pacote do aplicativo") }, singleLine = true, placeholder = { Text(context.packageName) }) }
                item {
                    Button(onClick = {
                        val target = packageName.trim().ifBlank { context.packageName }
                        output = runCatching {
                            @Suppress("DEPRECATION")
                            val info = context.packageManager.getPackageInfo(target, PackageManager.GET_PERMISSIONS)
                            val requested = info.requestedPermissions ?: emptyArray()
                            if (requested.isEmpty()) "O aplicativo não declarou permissões." else requested.joinToString("\n") { permission ->
                                val granted = context.packageManager.checkPermission(permission, target) == PackageManager.PERMISSION_GRANTED
                                (if (granted) "✓ CONCEDIDA  " else "○ NÃO CONCEDIDA  ") + permission
                            }
                        }.getOrElse { "Não foi possível consultar o pacote: " + it.message }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Consultar permissões declaradas") }
                }
                item { OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName.trim().ifBlank { context.packageName }))) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir configurações do aplicativo") } }
                item { Text("O MAX mostra permissões declaradas e estado de concessão. A alteração de permissões protegidas continua sob controle do Android e do usuário.", style = MaterialTheme.typography.bodySmall) }
            }
            MaxPage.ACTIVITY -> {
                item { OutlinedTextField(packageName, { packageName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Pacote do aplicativo") }, singleLine = true) }
                item { Button(onClick = { val intent = context.packageManager.getLaunchIntentForPackage(packageName.trim()); if (intent != null) context.startActivity(intent) else output = "Activity pública não encontrada." }, enabled = packageName.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Iniciar aplicativo") } }
                item { OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${packageName.trim()}"))) }, enabled = packageName.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Abrir detalhes do aplicativo") } }
            }
            MaxPage.PROCESSES -> {
                item { OutlinedTextField(packageName, { packageName = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Pacote do aplicativo") }, placeholder = { Text("com.exemplo.app") }) }
                item { Button(onClick = { run("processes") }, enabled = !busy && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Memory, null); Spacer(Modifier.width(8.dp)); Text("Atualizar lista de processos") } }
                item { OutlinedButton(onClick = { run("packages") }, enabled = !busy && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) { Text("Listar aplicativos instalados") } }
                item {
                    OutlinedButton(onClick = { confirmForceStop = true }, enabled = packageName.isNotBlank() && !busy && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.StopCircle, null); Spacer(Modifier.width(8.dp)); Text("Forçar parada do aplicativo")
                    }
                }
                item { Text("A parada forçada pode interromper tarefas em andamento. O Android pode reiniciar serviços essenciais; pacotes protegidos pelo MAX são bloqueados.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            MaxPage.BACKUP -> {
                item { OutlinedTextField(backupSource, { backupSource = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Caminho de origem") }, placeholder = { Text("/storage/emulated/0/Download/arquivo") }) }
                item { OutlinedTextField(backupDestination, { backupDestination = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Caminho completo do backup") }, placeholder = { Text("/storage/emulated/0/Backups/arquivo") }) }
                item { OutlinedTextField(backupFolder, { backupFolder = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Pasta do histórico de versões") }) }
                item {
                    Button(onClick = {
                        if (!MaxShizukuService.isConnected()) output = "Conecte o serviço MAX primeiro."
                        else scope.launch {
                            busy = true
                            output = withContext(Dispatchers.IO) { MaxShizukuService.createVersionedBackup(backupSource.trim(), backupFolder.trim()) }
                            backupVersions = withContext(Dispatchers.IO) { MaxShizukuService.listBackupVersions(backupFolder.trim()) }
                            busy = false
                        }
                    }, enabled = !busy && backupSource.isNotBlank() && backupFolder.isNotBlank() && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.History, null); Spacer(Modifier.width(8.dp)); Text("Criar versão no histórico")
                    }
                }
                item {
                    OutlinedButton(onClick = {
                        scope.launch {
                            busy = true
                            backupVersions = withContext(Dispatchers.IO) { MaxShizukuService.listBackupVersions(backupFolder.trim()) }
                            output = "${backupVersions.size} versão(ões) encontrada(s)."
                            busy = false
                        }
                    }, enabled = !busy && backupFolder.isNotBlank() && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Atualizar histórico")
                    }
                }
                if (backupVersions.isNotEmpty()) {
                    item { Text("VERSÕES SALVAS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    items(backupVersions, key = { it }) { version ->
                        val parts = version.split('\t', limit = 3)
                        val versionPath = parts.getOrNull(0).orEmpty()
                        val modified = parts.getOrNull(1)?.toLongOrNull()?.let { java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(it)) } ?: "Data indisponível"
                        val bytes = parts.getOrNull(2)?.toLongOrNull() ?: 0L
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(versionPath.substringAfterLast("/"), fontWeight = FontWeight.SemiBold)
                                Text("$modified • $bytes bytes", style = MaterialTheme.typography.bodySmall)
                                Text(versionPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { backupSource = versionPath; output = "Versão selecionada. Informe o destino e use a opção de cópia para restaurar." }) { Text("Selecionar para restauração") }
                                TextButton(onClick = {
                                    if (backupDestination.isBlank()) output = "Informe o caminho de destino da restauração."
                                    else scope.launch {
                                        busy = true
                                        output = withContext(Dispatchers.IO) { MaxShizukuService.copyPath(versionPath, backupDestination.trim()) }
                                        busy = false
                                    }
                                }, enabled = !busy && backupDestination.isNotBlank() && MaxShizukuService.isConnected()) { Text("Restaurar esta versão") }
                            }
                        }
                    }
                }
                item {
                    Button(onClick = {
                        if (!MaxShizukuService.isConnected()) { output = "Conecte o Shizuku-Max primeiro." }
                        else scope.launch {
                            busy = true
                            output = withContext(Dispatchers.IO) { MaxShizukuService.copyPath(backupSource.trim(), backupDestination.trim()) }
                            busy = false
                        }
                    }, enabled = !busy && backupSource.isNotBlank() && backupDestination.isNotBlank() && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Backup, null); Spacer(Modifier.width(8.dp)); Text(if (busy) "Copiando…" else "Criar backup")
                    }
                }
                item {
                    OutlinedButton(onClick = {
                        if (backupSource.isNotBlank() && backupDestination.isNotBlank()) {
                            val temp = backupSource; backupSource = backupDestination; backupDestination = temp
                        }
                    }, enabled = backupSource.isNotBlank() && backupDestination.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Inverter origem e destino para restaurar") }
                }
                item {
                    OutlinedButton(onClick = {
                        if (!MaxShizukuService.isConnected()) output = "Conecte o serviço MAX primeiro."
                        else scope.launch {
                            busy = true
                            output = withContext(Dispatchers.IO) { MaxShizukuService.createZip(backupSource.trim(), backupDestination.trim()) }
                            busy = false
                        }
                    }, enabled = !busy && backupSource.isNotBlank() && backupDestination.endsWith(".zip", true) && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.FolderZip, null); Spacer(Modifier.width(8.dp)); Text("Criar backup compactado ZIP")
                    }
                }
                item {
                    OutlinedButton(onClick = {
                        if (!MaxShizukuService.isConnected()) output = "Conecte o serviço MAX primeiro."
                        else scope.launch {
                            busy = true
                            output = withContext(Dispatchers.IO) { MaxShizukuService.extractZip(backupSource.trim(), backupDestination.trim()) }
                            busy = false
                        }
                    }, enabled = !busy && backupSource.endsWith(".zip", true) && backupDestination.isNotBlank() && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Unarchive, null); Spacer(Modifier.width(8.dp)); Text("Restaurar backup ZIP")
                    }
                }
                item { Text("O backup copia arquivos e pastas acessíveis no armazenamento compartilhado. Dados privados de outros apps e diretórios bloqueados pelo Android não são incluídos.", style = MaterialTheme.typography.bodySmall) }
            }
            MaxPage.WIRELESS -> {
                item {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("INICIALIZAÇÃO SHIZUKU", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("1. Ative as Opções do desenvolvedor do Android.\n2. Abra Depuração sem fio e ative-a.\n3. No aplicativo Shizuku, use a opção de pareamento e siga as instruções exibidas pelo Android.\n4. Depois que o Binder estiver ativo, volte ao MAX e conecte o Serviço MAX.")
                        }
                    }
                }
                item { Button(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir opções do desenvolvedor") } }
                item { OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir configurações de Wi-Fi") } }
                item { OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/guide/setup/"))) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir guia oficial do Shizuku") } }
                item { Text("O MAX não inicia o servidor Shizuku por conta própria. A inicialização é feita pelo Shizuku oficial ou por Sui em dispositivos com root.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            else -> {
                if (page == MaxPage.AUTOMATION) {
                    item {
                        Button(onClick = {
                            val request = PeriodicWorkRequestBuilder<MaxAutomationWorker>(6, TimeUnit.HOURS).build()
                            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                                "max_scheduled_diagnostics", ExistingPeriodicWorkPolicy.KEEP, request
                            )
                            output = "Diagnóstico automático agendado para repetir a cada 6 horas. O Shizuku precisa estar ativo e autorizado."
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Schedule, null); Spacer(Modifier.width(8.dp)); Text("Agendar diagnóstico a cada 6 horas")
                        }
                    }
                    item {
                        OutlinedButton(onClick = {
                            WorkManager.getInstance(context).cancelUniqueWork("max_scheduled_diagnostics")
                            output = "Agendamento cancelado."
                        }, modifier = Modifier.fillMaxWidth()) { Text("Cancelar agendamento") }
                    }
                    item {
                        OutlinedButton(onClick = {
                            lastAutomationReport = context.getSharedPreferences("max_automation", android.content.Context.MODE_PRIVATE).getString("last_result", "Nenhum relatório automático salvo.") ?: "Nenhum relatório automático salvo."
                            output = lastAutomationReport
                        }, modifier = Modifier.fillMaxWidth()) { Text("Ver último relatório automático") }
                    }
                    item {
                        Button(onClick = {
                            if (!MaxShizukuService.isConnected()) { output = "Conecte o serviço MAX primeiro." }
                            else scope.launch {
                                busy = true
                                val report = StringBuilder("RELATÓRIO MAX AUTOMATION\\n")
                                listOf("identity", "android", "battery", "storage", "memory", "packages").forEach { id ->
                                    report.append("\\n--- ").append(id.uppercase()).append(" ---\\n")
                                    report.append(withContext(Dispatchers.IO) { MaxShizukuService.runDiagnostic(id) }).append("\\n")
                                }
                                output = report.toString()
                                busy = false
                            }
                        }, enabled = !busy && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.PlayCircle, null); Spacer(Modifier.width(8.dp)); Text(if (busy) "Executando rotina…" else "Executar diagnóstico completo")
                        }
                    }
                }
                items(actions) { (id, label) ->
                    OutlinedButton(onClick = { run(id) }, enabled = !busy && MaxShizukuService.isConnected(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(label)
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("RESULTADO", color = MaterialTheme.colorScheme.primary); Spacer(Modifier.weight(1f)); if (busy) CircularProgressIndicator(Modifier.size(18.dp)) }
                    Text(output, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (confirmForceStop) {
        AlertDialog(
            onDismissRequest = { confirmForceStop = false },
            title = { Text("Forçar parada?") },
            text = { Text("O MAX solicitará ao Android que encerre o aplicativo " + packageName.trim() + ". Essa ação pode interromper tarefas em andamento.") },
            confirmButton = { TextButton(onClick = {
                confirmForceStop = false
                scope.launch { busy = true; output = withContext(Dispatchers.IO) { MaxShizukuService.forceStopPackage(packageName) }; busy = false }
            }) { Text("Confirmar parada", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmForceStop = false }) { Text("Cancelar") } }
        )
    }
}


@Composable
private fun MaxMediaScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var mimeType by remember { mutableStateOf("") }
    var mediaName by remember { mutableStateOf("Nenhum arquivo selecionado") }
    var imageBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var status by remember { mutableStateOf("Selecione uma imagem, vídeo ou áudio.") }
    var loading by remember { mutableStateOf(false) }
    var imageScale by remember { mutableStateOf(1f) }
    var imageRotation by remember { mutableStateOf(0f) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedUri = uri
            loading = true
            imageBitmap = null
            imageScale = 1f
            imageRotation = 0f
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val type = context.contentResolver.getType(uri).orEmpty()
                        val name = DocumentFile.fromSingleUri(context, uri)?.name ?: "Mídia"
                        val bitmap = if (type.startsWith("image/")) {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                            val maxDimension = maxOf(bounds.outWidth, bounds.outHeight)
                            val sample = if (maxDimension > 2048) Integer.highestOneBit(maxDimension / 2048).coerceAtLeast(1) else 1
                            val options = BitmapFactory.Options().apply { inSampleSize = sample }
                            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                        } else null
                        Triple(type, name, bitmap)
                    }
                }
                result.onSuccess { (type, name, bitmap) ->
                    mimeType = type
                    mediaName = name
                    imageBitmap = bitmap
                    status = when {
                        type.startsWith("image/") && bitmap != null -> "Imagem carregada."
                        type.startsWith("video/") -> "Vídeo pronto para reprodução."
                        type.startsWith("audio/") -> "Áudio pronto para reprodução."
                        else -> "Formato não reconhecido: $type"
                    }
                }.onFailure { status = "Falha ao abrir mídia: ${it.message}" }
                loading = false
            }
        }
    }

    val player = remember(selectedUri, mimeType) {
        if (selectedUri != null && (mimeType.startsWith("video/") || mimeType.startsWith("audio/"))) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(selectedUri!!))
                prepare()
                playWhenReady = false
            }
        } else null
    }
    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    Column(Modifier.fillMaxSize().padding(top = 18.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MAX MEDIA", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Visualizador de imagens e reprodutor de áudio e vídeo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { picker.launch(arrayOf("image/*", "video/*", "audio/*")) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.FolderOpen, null)
            Spacer(Modifier.width(8.dp))
            Text("Abrir arquivo de mídia")
        }
        Text(mediaName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (loading) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap!!.asImageBitmap(),
                contentDescription = mediaName,
                modifier = Modifier.fillMaxWidth().weight(1f).graphicsLayer(
                    scaleX = imageScale, scaleY = imageScale, rotationZ = imageRotation
                ),
                contentScale = ContentScale.Fit
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { imageRotation = (imageRotation - 90f) % 360f }) { Icon(Icons.Default.RotateLeft, "Girar para esquerda") }
                IconButton(onClick = { imageRotation = (imageRotation + 90f) % 360f }) { Icon(Icons.Default.RotateRight, "Girar para direita") }
                Text("Zoom", style = MaterialTheme.typography.labelMedium)
                Slider(value = imageScale, onValueChange = { imageScale = it }, valueRange = 1f..4f, modifier = Modifier.weight(1f))
                IconButton(onClick = { imageScale = 1f; imageRotation = 0f }) { Icon(Icons.Default.RestartAlt, "Redefinir") }
            }
        } else if (player != null) {
            AndroidView(
                factory = { viewContext -> PlayerView(viewContext).apply { this.player = player; useController = true } },
                update = { it.player = player },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        } else {
            Card(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(18.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PermMedia, null, modifier = Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Nenhuma mídia aberta")
                        Text("Formatos dependem dos codecs suportados pelo Android.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selectedUri != null) {
            OutlinedButton(onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, selectedUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Compartilhar mídia"))
            }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text("Compartilhar mídia")
            }
        }
    }
}

@Composable
private fun MaxTextEditorScreen(initialUri: Uri? = null, initialName: String = "", initialPath: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var filePath by remember { mutableStateOf<String?>(null) }
    var fileName by remember { mutableStateOf("Nenhum arquivo aberto") }
    var content by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Abra um arquivo de texto para começar.") }
    var dirty by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    LaunchedEffect(initialUri) {
        val uri = initialUri ?: return@LaunchedEffect
        busy = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Não foi possível abrir o arquivo selecionado.")
            }
        }
        result.onSuccess { value ->
            if (value.length > 2_000_000) status = "Arquivo maior que o limite de 2 MB."
            else {
                fileUri = uri
                content = value
                fileName = initialName.ifBlank { DocumentFile.fromSingleUri(context, uri)?.name ?: "Arquivo" }
                status = "Arquivo aberto no MAX Text Editor."
                dirty = false
                findText = ""
                replaceText = ""
            }
        }.onFailure { status = "Falha ao abrir: ${it.message}" }
        busy = false
    }

    LaunchedEffect(initialPath) {
        val target = initialPath ?: return@LaunchedEffect
        busy = true
        val result = withContext(Dispatchers.IO) { MaxShizukuService.readTextFile(target) }
        if (result.startsWith("ERRO:")) status = result
        else if (result.toByteArray(Charsets.UTF_8).size > 512 * 1024) status = "Arquivo maior que o limite de 512 KB para edição via Shizuku."
        else {
            fileUri = null
            filePath = target
            content = result
            fileName = java.io.File(target).name
            status = "Arquivo aberto pelo serviço Shizuku."
            dirty = false
            findText = ""
            replaceText = ""
        }
        busy = false
    }

    val codeMode = fileName.substringAfterLast('.', "").lowercase() in setOf("kt", "kts", "java", "js", "ts", "json", "xml", "html", "css", "py", "sh", "sql", "yml", "yaml", "gradle")

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Não foi possível abrir o arquivo.")
                    }
                }
                result.onSuccess { value ->
                    if (value.length > 2_000_000) status = "Arquivo maior que o limite de 2 MB."
                    else {
                        fileUri = uri
                        filePath = null
                        content = value
                        fileName = DocumentFile.fromSingleUri(context, uri)?.name ?: "Arquivo"
                        status = "Arquivo aberto em UTF-8."
                        dirty = false
                        findText = ""
                        replaceText = ""
                    }
                }.onFailure { status = "Falha ao abrir: ${it.message}" }
                busy = false
            }
        }
    }
    val saveAsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                            ?: error("Sem permissão de gravação.")
                    }
                }
                result.onSuccess {
                    fileUri = uri
                    filePath = null
                    fileName = DocumentFile.fromSingleUri(context, uri)?.name ?: "Arquivo"
                    status = "Arquivo salvo."
                    dirty = false
                }.onFailure { status = "Falha ao salvar: ${it.message}" }
                busy = false
            }
        }
    }
    fun saveCurrent() {
        val targetPath = filePath
        if (targetPath != null) {
            scope.launch {
                busy = true
                val result = withContext(Dispatchers.IO) { MaxShizukuService.writeTextFile(targetPath, content) }
                status = result
                if (!result.startsWith("ERRO:")) dirty = false
                busy = false
            }
            return
        }
        val uri = fileUri ?: run { saveAsLauncher.launch("novo-arquivo.txt"); return }
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                        ?: error("Sem permissão de gravação.")
                }
            }
            result.onSuccess { status = "Arquivo salvo."; dirty = false }
                .onFailure { status = "Falha ao salvar: ${it.message}" }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 18.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("MAX TEXT EDITOR", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(fileName + if (dirty) " • Não salvo" else "", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { openLauncher.launch(arrayOf("text/*", "application/json", "application/xml", "application/javascript", "application/x-yaml")) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("Abrir")
            }
            Button(onClick = { saveCurrent() }, enabled = dirty && !busy, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Save, null); Spacer(Modifier.width(6.dp)); Text("Salvar")
            }
            IconButton(onClick = { saveAsLauncher.launch("novo-arquivo.txt") }, enabled = !busy) { Icon(Icons.Default.SaveAs, "Salvar como") }
        }
        OutlinedTextField(findText, { findText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Localizar texto") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(replaceText, { replaceText = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("Substituir por") })
            Column {
                TextButton(onClick = {
                    val count = if (findText.isBlank()) 0 else Regex(Regex.escape(findText), RegexOption.IGNORE_CASE).findAll(content).count()
                    status = if (count == 0) "Nenhuma ocorrência encontrada." else "$count ocorrência(s) encontrada(s)."
                }, enabled = findText.isNotBlank()) { Text("Localizar") }
                TextButton(onClick = {
                    if (findText.isNotBlank()) {
                        val count = Regex(Regex.escape(findText), RegexOption.IGNORE_CASE).findAll(content).count()
                        val updated = content.replace(findText, replaceText, ignoreCase = true)
                        if (updated != content) { content = updated; dirty = true }
                        status = "$count ocorrência(s) substituída(s)."
                    }
                }, enabled = findText.isNotBlank() && !busy) { Text("Substituir tudo") }
            }
        }
        OutlinedTextField(
            value = content,
            onValueChange = { content = it; dirty = true },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            placeholder = { Text("Conteúdo do arquivo…") },
            textStyle = MaterialTheme.typography.bodyMedium,
            visualTransformation = if (codeMode) MaxCodeVisualTransformation else VisualTransformation.None
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(status, modifier = Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Linhas: ${content.count { it == '\n' } + 1} • Caracteres: ${content.length} • Palavras: ${content.trim().split(Regex("\\s+")).count { it.isNotBlank() }} • ${if (codeMode) "Realce básico de sintaxe" else "Texto UTF-8"}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val MaxCodeVisualTransformation = VisualTransformation { text ->
    val highlighted = buildAnnotatedString {
        append(text)
        val source = text.text
        val patterns = listOf(
            Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'") to Color(0xFF9CCC65),
            Regex("//[^\\n]*|/\\*[\\s\\S]*?\\*/|#[^\\n]*") to Color(0xFF80CBC4),
            Regex("\\b(fun|class|object|val|var|if|else|when|for|while|return|package|import|public|private|protected|static|void|int|long|boolean|const|let|function|async|await|new|this|try|catch|throw|true|false|null|SELECT|FROM|WHERE|CREATE|TABLE)\\b") to Color(0xFF82AAFF),
            Regex("\\b[0-9]+(\\.[0-9]+)?\\b") to Color(0xFFF78C6C)
        )
        patterns.forEach { (pattern, color) ->
            pattern.findAll(source).forEach { match ->
                addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
            }
        }
    }
    TransformedText(highlighted, OffsetMapping.Identity)
}

private fun openExplorerFile(context: android.content.Context, path: String, share: Boolean) {
    runCatching {
        val file = java.io.File(path).canonicalFile
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val extension = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
        val intent = Intent(if (share) Intent.ACTION_SEND else Intent.ACTION_VIEW).apply {
            type = mime
            if (share) putExtra(Intent.EXTRA_STREAM, uri) else setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, if (share) "Compartilhar arquivo" else "Abrir arquivo com"))
    }.onFailure {
        android.widget.Toast.makeText(context, "Não foi possível abrir: ${it.message}", android.widget.Toast.LENGTH_LONG).show()
    }
}
