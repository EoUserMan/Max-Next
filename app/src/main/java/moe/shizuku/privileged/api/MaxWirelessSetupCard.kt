package moe.shizuku.privileged.api

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.rhythmcache.adb.AdbClient
import io.github.rhythmcache.adb.FileKeyProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MaxWirelessSetupCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf("") }
    var pairingPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Ative a Depuração sem fio e mantenha este aparelho na mesma rede.") }
    var busy by remember { mutableStateOf(false) }

    val host = address.trim()
    val pairPort = pairingPort.toIntOrNull()
    val devicePort = connectPort.toIntOrNull()
    val validHost = host.isNotBlank() && !host.contains(" ") && !host.contains("/") && !host.contains(":")
    val validPair = pairPort != null && pairPort in 1..65535
    val validConnect = devicePort != null && devicePort in 1..65535
    val validCode = pairingCode.trim().length == 6 && pairingCode.all(Char::isDigit)

    fun runAdbOperation(startServer: Boolean) {
        if (busy) return
        busy = true
        message = if (startServer) "Conectando e iniciando o serviço MAX…" else "Pareando com o Android…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val keyDir = File(context.filesDir, "adb-identity").apply { mkdirs() }
                    val keyProvider = FileKeyProvider(File(keyDir, "adbkey"), identityComment = "Max-Next")
                    if (!startServer) {
                        AdbClient.pairTls(
                            host = host,
                            port = pairPort!!,
                            pairingCode = pairingCode.trim(),
                            keyProvider = keyProvider
                        ).getOrThrow()
                        "Pareamento ADB concluído. Agora use a porta de conexão mostrada na tela principal da Depuração sem fio."
                    } else {
                        AdbClient.connectTls(
                            host = host,
                            port = devicePort!!,
                            keyProvider = keyProvider
                        ).use { client ->
                            val command = MaxServerStarter.buildStartCommand(context)
                            val shellResult = client.shell(command)
                            if (!shellResult.isSuccess) {
                                error(shellResult.stderrText.ifBlank { shellResult.stdoutText }.ifBlank { "O Android recusou o comando de inicialização." })
                            }
                            "Comando enviado pelo ADB Wi-Fi. Resposta: " +
                                shellResult.stdoutText.trim().ifBlank { "sem saída" }
                        }
                    }
                }.fold(
                    onSuccess = { it },
                    onFailure = { "Falha: ${it.message ?: it.javaClass.simpleName}" }
                )
            }
            message = result
            busy = false
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.material3.Icon(Icons.Default.Wifi, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary)
            Text("DEPURAÇÃO SEM FIO", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            Text("O Max-Next usa ADB por Wi-Fi integrado. O pareamento é feito aqui no próprio aplicativo, sem abrir outro cliente ADB.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = address, onValueChange = { address = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("IP deste aparelho") }, placeholder = { Text("192.168.1.100") },
                enabled = !busy)
            OutlinedTextField(value = pairingPort,
                onValueChange = { pairingPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Porta de pareamento") }, placeholder = { Text("Porta da tela de pareamento") },
                enabled = !busy)
            OutlinedTextField(value = pairingCode,
                onValueChange = { pairingCode = it.filter(Char::isDigit).take(6) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Código de pareamento (6 dígitos)") },
                enabled = !busy)
            Button(onClick = { runAdbOperation(false) },
                enabled = !busy && validHost && validPair && validCode,
                modifier = Modifier.fillMaxWidth()) {
                if (busy) CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                else Text("Parear com Depuração Wi-Fi")
            }
            Spacer(Modifier.height(2.dp))
            OutlinedTextField(value = connectPort,
                onValueChange = { connectPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Porta de conexão") },
                placeholder = { Text("Porta da tela principal da Depuração sem fio") },
                enabled = !busy)
            Button(onClick = { runAdbOperation(true) },
                enabled = !busy && validHost && validConnect,
                modifier = Modifier.fillMaxWidth()) {
                Text("Conectar e iniciar servidor MAX")
            }
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                    .onFailure { message = "Não foi possível abrir as opções do desenvolvedor." }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Abrir opções do desenvolvedor")
            }
            Text(message, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary)
            Text("O Android exige que a Depuração sem fio esteja ativada e que o código temporário seja informado durante o pareamento. A chave ADB fica salva privadamente no armazenamento do Max-Next para reconexões futuras.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
