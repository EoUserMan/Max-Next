package moe.shizuku.privileged.api

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShizukuStatusCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Verificando serviço Binder…") }
    var info by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf("") }

    suspend fun refreshConnection() {
        MaxShizukuService.bind(context) { status = it }
        connected = MaxShizukuService.isConnected()
        info = if (connected) withContext(Dispatchers.IO) { MaxShizukuService.runtimeInfo() } else ""
    }

    LaunchedEffect(refresh) { refreshConnection() }

    val startCommand = MaxServerStarter.buildStartCommand(context)
    val stopCommand = MaxServerStarter.buildStopCommand()

    fun copyCommand(command: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, command))
        actionMessage = "$label copiado."
    }

    Card(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(Icons.Default.Bolt, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("MAX SERVER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                AssistChip(onClick = { refresh++ }, label = { Text(if (connected) "Ativo" else "Parado") })
            }

            Text(if (connected) "Servidor próprio conectado" else "Inicialização do servidor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (connected) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(info, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { MaxServerStarter.stopAsRoot() }
                            actionMessage = result.message
                            delay(700)
                            refreshConnection()
                            busy = false
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Parando…" else "Parar servidor (ROOT)") }
            } else {
                Text(
                    "O MAX Server roda em um processo separado e registra sua própria interface Binder. A primeira inicialização exige ROOT ou uma sessão ADB autorizada.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { MaxServerStarter.startAsRoot(context) }
                            actionMessage = result.message
                            delay(900)
                            refreshConnection()
                            busy = false
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.compose.material3.Icon(Icons.Default.Security, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (busy) "Iniciando…" else "Iniciar com ROOT")
                }
                OutlinedButton(
                    onClick = { copyCommand(startCommand, "Comando ADB do MAX Server") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.compose.material3.Icon(Icons.Default.ContentCopy, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Copiar comando para ADB sem fio")
                }
                Text(
                    "Sem ROOT: ative Opções do desenvolvedor > Depuração sem fio, conecte um terminal ADB autorizado ao aparelho e cole o comando copiado. O Android não permite que o próprio app conceda essa autorização.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Abrir opções do desenvolvedor") }
            }

            OutlinedButton(
                onClick = { copyCommand(stopCommand, "Comando para parar MAX Server") },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Copiar comando para parar") }

            OutlinedButton(
                onClick = { copyCommand("cat ${MaxServer.LOG_FILE}", "Comando para ver log MAX") },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Copiar comando para ver log") }

            OutlinedButton(
                onClick = { refresh++ },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                androidx.compose.material3.Icon(Icons.Default.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text("Verificar conexão")
            }

            if (actionMessage.isNotBlank()) {
                Text(actionMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (connected) MaxPermissionManagerCard()
            Text(
                "Binder: ${MaxServer.SERVICE_NAME} • API protegida por UID",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
