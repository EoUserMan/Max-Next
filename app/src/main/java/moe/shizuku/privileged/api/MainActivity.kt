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
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ShizukuMaxApp() }
    }
}

private enum class MaxPage(val label: String) {
    HOME("Início"), APPS("Aplicativos"), FILES("Arquivos"), TOOLS("Ferramentas")
}

@Composable
private fun ShizukuMaxApp() {
    val context = LocalContext.current
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(context)
    else darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF78B7FF),
        secondary = androidx.compose.ui.graphics.Color(0xFF9CCBFF),
        background = androidx.compose.ui.graphics.Color(0xFF0B0E13),
        surface = androidx.compose.ui.graphics.Color(0xFF141922)
    )
    var page by remember { mutableStateOf(MaxPage.HOME) }
    var treeUri by remember { mutableStateOf<Uri?>(null) }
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
                NavigationBar {
                    MaxPage.entries.forEach { item ->
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            icon = {
                                Icon(when (item) {
                                    MaxPage.HOME -> Icons.Default.Home
                                    MaxPage.APPS -> Icons.Default.Apps
                                    MaxPage.FILES -> Icons.Default.Folder
                                    MaxPage.TOOLS -> Icons.Default.Terminal
                                }, contentDescription = item.label)
                            },
                            label = { Text(item.label) }
                        )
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
                        onOpenTools = { page = MaxPage.TOOLS }
                    )
                    MaxPage.APPS -> AppsScreen()
                    MaxPage.FILES -> FileManagerScreen(
                        rootUri = treeUri,
                        onChooseFolder = { folderPicker.launch(treeUri) }
                    )
                    MaxPage.TOOLS -> ToolsScreen()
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
    onOpenTools: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("SHIZUKU-MAX", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            Text("Central avançada do Android", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { SupabaseStatusCard() }
        item { ShizukuStatusCard() }
        item { Text("MÓDULOS MAX", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
        item {
            ModuleCard("MAX Control", "Permissões, App Ops e configurações autorizadas", Icons.Default.Tune)
            ModuleCard("MAX Terminal + Shell", "Terminal integrado e histórico de comandos", Icons.Default.Terminal)
            ModuleCard("MAX Automation", "Rotinas, condições e tarefas agendadas", Icons.Default.AccountTree)
            ModuleCard("MAX Developer", "Logs, diagnóstico e informações do sistema", Icons.Default.Code)
            ModuleCard("MAX App Manager", "Abrir e inspecionar aplicativos instalados", Icons.Default.Apps, onOpenApps)
            ModuleCard("MAX File Manager", "Navegar e gerenciar arquivos escolhidos", Icons.Default.Folder, onOpenFiles)
        }
        item {
            OutlinedButton(onClick = onOpenTools, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Build, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Abrir central de ferramentas")
            }
        }
    }
}

@Composable
private fun SupabaseStatusCard() {
    var status by remember { mutableStateOf("Verificando conexão...") }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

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
        Text("MAX App Manager", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${apps.size} aplicativos encontrados", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                    Text(if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "Aplicativo do sistema" else "Aplicativo instalado pelo usuário")
                    Text(if (launchable) "Pode ser iniciado pelo MAX." else "Não possui Activity de inicialização pública.")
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
}

@Composable
private fun FileManagerScreen(rootUri: Uri?, onChooseFolder: () -> Unit) {
    val context = LocalContext.current
    var current by remember(rootUri) { mutableStateOf(rootUri?.let { DocumentFile.fromTreeUri(context, it) }) }
    var refresh by remember { mutableIntStateOf(0) }
    var createName by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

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
                items(files, key = { it.uri.toString() }) { file ->
                    ListItem(
                        modifier = Modifier.clickable {
                            if (file.isDirectory) current = file else openDocument(context, file)
                        },
                        headlineContent = { Text(file.name ?: "(sem nome)", maxLines = 1) },
                        supportingContent = { Text(if (file.isDirectory) "Pasta" else file.type ?: "Arquivo") },
                        leadingContent = {
                            Icon(if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingContent = {
                            IconButton(onClick = {
                                val deleted = runCatching { file.delete() }.getOrDefault(false)
                                message = if (deleted) "Item excluído." else "Não foi possível excluir este item."
                                refresh++
                            }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir") }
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
                            MaxShizukuService.listDirectory(directory.trim()).joinToString("\\n")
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
                }
            }
        }
    }
}
