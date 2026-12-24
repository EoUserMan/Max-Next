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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        darkColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF78B7FF),
            secondary = androidx.compose.ui.graphics.Color(0xFF9CCBFF),
            background = androidx.compose.ui.graphics.Color(0xFF0B0E13),
            surface = androidx.compose.ui.graphics.Color(0xFF141922)
        )
    }
    var page by remember { mutableStateOf(MaxPage.HOME) }
    var selectedFolder by remember { mutableStateOf("Nenhuma pasta selecionada") }
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            selectedFolder = uri.lastPathSegment ?: uri.toString()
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
                                Icon(
                                    when (item) {
                                        MaxPage.HOME -> Icons.Default.Home
                                        MaxPage.APPS -> Icons.Default.Apps
                                        MaxPage.FILES -> Icons.Default.Folder
                                        MaxPage.TOOLS -> Icons.Default.Terminal
                                    },
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 18.dp)
            ) {
                when (page) {
                    MaxPage.HOME -> HomeScreen(
                        onOpenWirelessSettings = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                            }
                        },
                        onOpenApps = { page = MaxPage.APPS },
                        onOpenFiles = { page = MaxPage.FILES },
                        onOpenTools = { page = MaxPage.TOOLS }
                    )
                    MaxPage.APPS -> AppsScreen()
                    MaxPage.FILES -> FilesScreen(
                        selectedFolder = selectedFolder,
                        onPickFolder = { folderPicker.launch(null) }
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
        item {
            Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("SERVIÇO SHIZUKU", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        AssistChip(onClick = {}, label = { Text("Não iniciado") })
                    }
                    Text("O serviço ainda não está ativo.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Esta versão inicial prepara a interface. A inicialização real do servidor Shizuku e o fluxo de autorização serão integrados na próxima etapa.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = onOpenWirelessSettings, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Abrir opções do desenvolvedor")
                    }
                }
            }
        }
        item { Text("MÓDULOS MAX", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
        item {
            ModuleCard("MAX Control", "Permissões, App Ops e configurações autorizadas", Icons.Default.Tune)
            ModuleCard("MAX Terminal + Shell", "Terminal integrado e histórico de comandos", Icons.Default.Terminal)
            ModuleCard("MAX Automation", "Rotinas, condições e tarefas agendadas", Icons.Default.AccountTree)
            ModuleCard("MAX Developer", "Logs, diagnóstico e informações do sistema", Icons.Default.Code)
            ModuleCard("MAX App Manager", "Aplicativos instalados e aplicativos do sistema", Icons.Default.Apps, onOpenApps)
            ModuleCard("MAX File Manager", "Arquivos, pastas, armazenamento e SAF", Icons.Default.Folder, onOpenFiles)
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
    var apps by remember { mutableStateOf<List<ApplicationInfo>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = runCatching {
            context.packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .sortedBy { context.packageManager.getApplicationLabel(it).toString().lowercase() }
        }.getOrDefault(emptyList())
    }
    Column(Modifier.fillMaxSize().padding(top = 20.dp)) {
        Text("MAX App Manager", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Aplicativos instalados, incluindo componentes do sistema.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text("Buscar aplicativo ou pacote") },
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(apps.filter {
                val label = context.packageManager.getApplicationLabel(it).toString()
                label.contains(query, true) || it.packageName.contains(query, true)
            }) { app ->
                val label = context.packageManager.getApplicationLabel(app).toString()
                val system = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                ListItem(
                    headlineContent = { Text(label) },
                    supportingContent = { Text(app.packageName, maxLines = 1) },
                    leadingContent = {
                        Icon(if (system) Icons.Default.Android else Icons.Default.Apps, null, tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingContent = {
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                            )
                        }) { Text("Detalhes") }
                    }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun FilesScreen(selectedFolder: String, onPickFolder: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("MAX File Manager", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Gerenciador de arquivos com acesso por seletor de pastas do Android.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Text("Selecionar pasta", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(selectedFolder, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onPickFolder, modifier = Modifier.fillMaxWidth()) {
                    Text("Abrir seletor de pastas")
                }
            }
        }
        Text(
            "Android/data, Android/obb e diretórios do sistema dependem das regras da versão do Android, do fabricante e das permissões concedidas. A integração Shizuku ainda será adicionada; esta tela inicial não contorna essas restrições.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ToolsScreen() {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Ferramentas MAX", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Módulos planejados para as próximas etapas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(
            listOf(
                "MAX Control" to "Permissões e operações de aplicativos",
                "MAX Terminal" to "Terminal com execução via serviço autorizado",
                "Shell" to "Ambiente de comandos",
                "MAX Automation" to "Rotinas e gatilhos",
                "MAX Developer" to "Logs, diagnóstico e informações técnicas"
            )
        ) { (title, subtitle) ->
            ModuleCard(title, subtitle, Icons.Default.Build)
        }
    }
}
