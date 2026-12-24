package moe.shizuku.privileged.api

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns the Shizuku UserService binding used by MAX modules.
 */
object MaxShizukuService {
    @Volatile private var remote: IMaxUserService? = null
    @Volatile private var args: Shizuku.UserServiceArgs? = null
    @Volatile private var connection: ServiceConnection? = null
    private val binding = AtomicBoolean(false)

    @Synchronized
    fun bind(context: Context, onState: (String) -> Unit) {
        if (!Shizuku.pingBinder()) {
            onState("O Binder do Shizuku não está conectado.")
            return
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            onState("Autorize o Shizuku-Max no aplicativo Shizuku primeiro.")
            return
        }
        if (remote != null) {
            onState("Serviço MAX conectado • UID ${Shizuku.getUid()}")
            return
        }
        if (!binding.compareAndSet(false, true)) {
            onState("Conexão do serviço MAX em andamento…")
            return
        }

        val serviceArgs = Shizuku.UserServiceArgs(
            ComponentName(context, MaxUserService::class.java)
        ).daemon(false).tag("Shizuku-Max-Core").version(1)

        val serviceConnection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                remote = IMaxUserService.Stub.asInterface(service)
                binding.set(false)
                onState("Serviço MAX conectado • UID ${Shizuku.getUid()}")
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                remote = null
                binding.set(false)
                onState("Serviço MAX desconectado.")
            }

            override fun onBindingDied(name: ComponentName?) {
                remote = null
                binding.set(false)
                onState("Vínculo com o serviço MAX foi encerrado.")
            }

            override fun onNullBinding(name: ComponentName?) {
                remote = null
                binding.set(false)
                onState("O Android não entregou o Binder do serviço MAX.")
            }
        }

        args = serviceArgs
        connection = serviceConnection
        try {
            Shizuku.bindUserService(serviceArgs, serviceConnection)
            onState("Solicitando inicialização do serviço MAX…")
        } catch (e: Throwable) {
            binding.set(false)
            remote = null
            onState("Falha ao iniciar serviço MAX: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun isConnected(): Boolean = remote != null

    fun runtimeInfo(): String = remote?.getRuntimeInfo()
        ?: "Serviço MAX ainda não conectado."

    fun runDiagnostic(commandId: String): String = remote?.runDiagnostic(commandId)
        ?: "Serviço MAX ainda não conectado."

    fun listDirectory(path: String): List<String> = remote?.listDirectory(path)?.toList()
        ?: listOf("ERRO: serviço MAX ainda não conectado.")

    fun executeShell(commandLine: String): String = remote?.executeShell(commandLine)
        ?: "Serviço MAX ainda não conectado."

    fun createDirectory(path: String): String = remote?.createDirectory(path) ?: "Serviço MAX desconectado."
    fun deletePath(path: String): String = remote?.deletePath(path) ?: "Serviço MAX desconectado."
    fun renamePath(path: String, newName: String): String = remote?.renamePath(path, newName) ?: "Serviço MAX desconectado."
    fun copyPath(source: String, destination: String): String = remote?.copyPath(source, destination) ?: "Serviço MAX desconectado."
    fun movePath(source: String, destination: String): String = remote?.movePath(source, destination) ?: "Serviço MAX desconectado."
    fun readTextFile(path: String): String = remote?.readTextFile(path) ?: "ERRO: serviço MAX desconectado."
    fun writeTextFile(path: String, content: String): String = remote?.writeTextFile(path, content) ?: "ERRO: serviço MAX desconectado."
    fun getFileInfo(path: String): String = remote?.getFileInfo(path) ?: "Serviço MAX desconectado."
    fun searchFiles(root: String, query: String): List<String> = remote?.searchFiles(root, query)?.toList() ?: listOf("ERRO: serviço MAX desconectado.")
    fun createZip(source: String, destinationZip: String): String = remote?.createZip(source, destinationZip) ?: "Serviço MAX desconectado."
    fun extractZip(sourceZip: String, destinationDirectory: String): String = remote?.extractZip(sourceZip, destinationDirectory) ?: "Serviço MAX desconectado."
    fun trashPath(path: String): String = remote?.trashPath(path) ?: "Serviço MAX desconectado."
    fun listTrash(): List<String> = remote?.listTrash()?.toList() ?: emptyList()
    fun restoreTrash(trashId: String): String = remote?.restoreTrash(trashId) ?: "Serviço MAX desconectado."
    fun permanentlyDeleteTrash(trashId: String): String = remote?.permanentlyDeleteTrash(trashId) ?: "Serviço MAX desconectado."
    fun createVersionedBackup(source: String, backupDirectory: String): String = remote?.createVersionedBackup(source, backupDirectory) ?: "Serviço MAX desconectado."
    fun listBackupVersions(backupDirectory: String): List<String> = remote?.listBackupVersions(backupDirectory)?.toList() ?: emptyList()
    fun forceStopPackage(packageName: String): String = remote?.forceStopPackage(packageName) ?: "Serviço MAX desconectado."


    @Synchronized
    fun unbind() {
        val currentArgs = args
        val currentConnection = connection
        if (currentArgs != null && currentConnection != null) {
            runCatching { Shizuku.unbindUserService(currentArgs, currentConnection, false) }
        }
        remote = null
        args = null
        connection = null
        binding.set(false)
    }
}
