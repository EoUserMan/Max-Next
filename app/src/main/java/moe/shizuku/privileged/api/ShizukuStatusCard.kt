package moe.shizuku.privileged.api

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import rikka.shizuku.Shizuku

private const val SHIZUKU_PERMISSION_REQUEST = 4201
private const val SHIZUKU_MANAGER_PACKAGE = "moe.shizuku.privileged.api"
private const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"

@Composable
fun ShizukuStatusCard() {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var connected by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(false) }
    var serverUid by remember { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }

    val binderReceived = remember {
        Shizuku.OnBinderReceivedListener { refreshKey++ }
    }
    val binderDead = remember {
        Shizuku.OnBinderDeadListener { refreshKey++ }
    }
    val permissionResult = remember {
        Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == SHIZUKU_PERMISSION_REQUEST) refreshKey++
        }
    }

    DisposableEffect(Unit) {
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        onDispose {
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(permissionResult)
        }
    }

    LaunchedEffect(refreshKey) {
        try {
            connected = Shizuku.pingBinder()
            if (connected) {
                serverUid = Shizuku.getUid()
                granted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            } else {
                granted = false
                serverUid = -1
            }
            error = null
        } catch (t: Throwable) {
            connected = false
            granted = false
            serverUid = -1
            error = t.message ?: "Não foi possível consultar o serviço."
        }
    }

    fun openShizukuManager() {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_MANAGER_PACKAGE)
        if (launch != null) {
            context.startActivity(launch)
        } else {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_DOWNLOAD_URL)))
        }
    }

    Card(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().then(Modifier), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("SERVIÇO SHIZUKU", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.weight(1f))
                    AssistChip(
                        onClick = { refreshKey++ },
                        label = { Text(if (!connected) "Desconectado" else if (granted) "Autorizado" else "Conectado") }
                    )
                }
                Text(
                    when {
                        !connected -> "Servidor Shizuku não encontrado"
                        granted -> "Shizuku conectado e autorizado"
                        else -> "Servidor conectado — permissão necessária"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    when {
                        !connected -> "Instale e inicie o aplicativo Shizuku ou Sui. O Shizuku-Max usa a API oficial para receber o Binder; ele não inicia um servidor privilegiado sozinho."
                        !granted -> "O serviço está ativo. Autorize o Shizuku-Max na tela de permissões do Shizuku para liberar as funções compatíveis."
                        serverUid == 0 -> "Modo ROOT • UID 0"
                        serverUid == 2000 -> "Modo ADB • UID 2000"
                        else -> "Serviço ativo • UID $serverUid"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            if (!connected) {
                Button(onClick = { openShizukuManager() }, modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.Icon(Icons.Default.OpenInNew, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Abrir / instalar Shizuku")
                }
            } else if (!granted) {
                Button(
                    onClick = {
                        try {
                            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST)
                        } catch (t: Throwable) {
                            error = t.message ?: "Não foi possível solicitar a permissão."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.compose.material3.Icon(Icons.Default.Security, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Solicitar permissão")
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("A API oficial está pronta para os módulos MAX.")
                }
            }
            OutlinedButton(onClick = { refreshKey++ }, modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Verificar conexão")
            }
            Text(
                "A conexão ADB/ROOT é fornecida pelo Shizuku/Sui. A permissão do Shizuku-Max é separada das permissões de outros aplicativos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
