package moe.shizuku.privileged.api

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun MaxWirelessSetupCard() {
    val context = LocalContext.current
    var address by remember { mutableStateOf("") }
    var pairingPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Ative a Depuração sem fio nas opções do desenvolvedor.") }

    fun copy(label: String, value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        message = "$label copiado. Execute em um computador ou terminal ADB conectado."
    }

    val host = address.trim()
    val pairPort = pairingPort.trim()
    val code = pairingCode.trim()
    val devicePort = connectPort.trim()
    val validHost = host.isNotBlank() && !host.contains(" ") && !host.contains("/")
    val validPair = pairPort.toIntOrNull()?.let { it in 1..65535 } == true
    val validConnect = devicePort.toIntOrNull()?.let { it in 1..65535 } == true
    val validCode = code.length >= 6

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.material3.Icon(Icons.Default.Wifi, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary)
            Text("DEPURAÇÃO SEM FIO", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            Text("Informe os dados exibidos em “Parear dispositivo com código” no Android. A porta de pareamento e a porta de conexão são diferentes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = address, onValueChange = { address = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Endereço IP do aparelho") }, placeholder = { Text("192.168.1.100") })
            OutlinedTextField(value = pairingPort,
                onValueChange = { pairingPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Porta de pareamento") }, placeholder = { Text("Ex.: 37123") })
            OutlinedTextField(value = pairingCode,
                onValueChange = { pairingCode = it.filter(Char::isDigit).take(8) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Código de pareamento") }, placeholder = { Text("Código mostrado pelo Android") })
            OutlinedTextField(value = connectPort,
                onValueChange = { connectPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Porta de conexão") }, placeholder = { Text("Porta mostrada na tela principal") })
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                    .onFailure { message = "Não foi possível abrir as opções do desenvolvedor." }
            }, modifier = Modifier.fillMaxWidth()) { Text("Abrir opções do desenvolvedor") }
            Button(onClick = { copy("Comando de pareamento ADB", "adb pair $host:$pairPort $code") },
                enabled = validHost && validPair && validCode, modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.Icon(Icons.Default.ContentCopy, null)
                Spacer(Modifier.padding(2.dp))
                Text("Copiar comando de pareamento")
            }
            OutlinedButton(onClick = { copy("Comando de conexão ADB", "adb connect $host:$devicePort") },
                enabled = validHost && validConnect, modifier = Modifier.fillMaxWidth()) {
                Text("Copiar comando de conexão")
            }
            OutlinedButton(onClick = {
                copy("Comandos ADB para iniciar MAX",
                    "adb pair $host:$pairPort $code\\nadb connect $host:$devicePort\\nadb shell ${MaxServerStarter.buildStartCommand(context)}")
            }, enabled = validHost && validPair && validCode && validConnect,
                modifier = Modifier.fillMaxWidth()) { Text("Copiar sequência de início do MAX") }
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Text("Transparência: esta tela prepara os comandos ADB, mas o pareamento ainda é executado por um cliente ADB externo. A conexão ADB nativa dentro do Max-Next ainda precisa ser implementada; copiar os comandos não significa que o app já pareou.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
