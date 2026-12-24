package moe.shizuku.privileged.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MaxPermissionManagerCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf(emptyList<String>()) }
    var granted by remember { mutableStateOf(emptyList<String>()) }
    var status by remember { mutableStateOf("Carregando permissões…") }

    LaunchedEffect(refresh) {
        MaxShizukuService.bind(context) { status = it }
        if (MaxShizukuService.isConnected()) {
            val result = withContext(Dispatchers.IO) {
                Pair(MaxShizukuService.getAccessRequests(), MaxShizukuService.getGrantedApps())
            }
            pending = result.first
            granted = result.second
            status = "Gerenciador de permissões MAX ativo"
        } else {
            pending = emptyList()
            granted = emptyList()
            status = "Conecte o MAX Server para gerenciar permissões."
        }
    }

    Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("MAX APP PERMISSIONS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("SOLICITAÇÕES PENDENTES (${pending.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (pending.isEmpty()) Text("Nenhum aplicativo solicitou acesso.", style = MaterialTheme.typography.bodySmall)
            pending.forEach { entry ->
                val pieces = entry.split('\t')
                val uid = pieces.firstOrNull()?.toIntOrNull()
                val packageName = pieces.getOrNull(1) ?: "Pacote desconhecido"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(packageName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("UID: ${uid ?: "?"}", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(enabled = uid != null, onClick = {
                        if (uid != null) scope.launch {
                            val ok = withContext(Dispatchers.IO) { MaxShizukuService.grantAccess(uid) }
                            status = if (ok) "Acesso autorizado: $packageName" else "Falha ao autorizar $packageName"
                            refresh++
                        }
                    }) { Text("Permitir") }
                }
            }
            Text("APLICATIVOS AUTORIZADOS (${granted.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (granted.isEmpty()) Text("Nenhum aplicativo autorizado.", style = MaterialTheme.typography.bodySmall)
            granted.forEach { entry ->
                val pieces = entry.split('\t')
                val uid = pieces.firstOrNull()?.toIntOrNull()
                val packageName = pieces.getOrNull(1) ?: "Pacote"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(packageName, style = MaterialTheme.typography.bodyMedium)
                        Text("UID: ${uid ?: "?"}", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(enabled = uid != null, onClick = {
                        if (uid != null) scope.launch {
                            val ok = withContext(Dispatchers.IO) { MaxShizukuService.revokeAccess(uid) }
                            status = if (ok) "Acesso revogado: $packageName" else "Falha ao revogar $packageName"
                            refresh++
                        }
                    }) { Text("Revogar") }
                }
            }
            OutlinedButton(onClick = { refresh++ }, modifier = Modifier.fillMaxWidth()) { Text("Atualizar permissões") }
            Text("Os aplicativos solicitam acesso por UID; só o MAX Manager, ADB ou ROOT pode aprovar ou revogar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
