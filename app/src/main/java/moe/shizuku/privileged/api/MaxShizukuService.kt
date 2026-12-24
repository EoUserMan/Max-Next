package moe.shizuku.privileged.api

import android.content.Context
import android.os.IBinder
import java.lang.reflect.Method

/** Client for MAX's own Binder service; it never uses the external Shizuku app. */
object MaxShizukuService {
    @Volatile private var remote: IMaxUserService? = null
    @Volatile private var lastError = "Ainda não verificado"

    private fun allowHiddenApi() {
        val c = Class.forName("dalvik.system.VMRuntime")
        val runtime = c.getDeclaredMethod("getRuntime").apply { isAccessible = true }.invoke(null)
        c.getDeclaredMethod("setHiddenApiExemptions", Array<String>::class.java)
            .apply { isAccessible = true }.invoke(runtime, arrayOf("Landroid/os/ServiceManager;"))
    }

    @Synchronized
    fun bind(context: Context, onState: (String) -> Unit) {
        try {
            allowHiddenApi()
            val manager = Class.forName("android.os.ServiceManager")
            val get = manager.getDeclaredMethod("getService", String::class.java).apply { isAccessible = true }
            val binder = get.invoke(null, MaxServer.SERVICE_NAME) as? IBinder
            if (binder == null || !binder.isBinderAlive) {
                remote = null
                lastError = "Binder MAX não registrado"
                onState("MAX Server parado. Inicie por ROOT ou ADB sem fio.")
                return
            }
            val api = IMaxUserService.Stub.asInterface(binder)
                ?: throw IllegalStateException("Interface Binder MAX inválida")
            binder.linkToDeath({ remote = null; lastError = "Processo MAX Server encerrado" }, 0)
            remote = api
            lastError = ""
            onState("MAX Server conectado • Binder ativo")
        } catch (t: Throwable) {
            remote = null
            lastError = t.message ?: t.javaClass.simpleName
            onState("Falha ao conectar ao MAX Server: $lastError")
        }
    }

    fun isConnected(): Boolean = remote?.asBinder()?.isBinderAlive == true
    fun connectionError(): String = lastError
    fun requestAccess(packageName: String, uid: Int): Boolean = remote?.requestAccess(packageName, uid) ?: false
    fun isAccessGranted(uid: Int): Boolean = remote?.isAccessGranted(uid) ?: false
    fun grantAccess(uid: Int): Boolean = remote?.grantAccess(uid) ?: false
    fun revokeAccess(uid: Int): Boolean = remote?.revokeAccess(uid) ?: false
    fun getAccessRequests(): List<String> = remote?.accessRequests?.toList() ?: emptyList()
    fun getGrantedApps(): List<String> = remote?.grantedApps?.toList() ?: emptyList()

    fun runtimeInfo(): String = remote?.getRuntimeInfo() ?: "MAX Server ainda não conectado."
    fun runDiagnostic(commandId: String): String = remote?.runDiagnostic(commandId) ?: "MAX Server ainda não conectado."
    fun listDirectory(path: String): List<String> = remote?.listDirectory(path)?.toList() ?: listOf("ERRO: MAX Server desconectado.")
    fun executeShell(commandLine: String): String = remote?.executeShell(commandLine) ?: "MAX Server desconectado."
    fun createDirectory(path: String): String = remote?.createDirectory(path) ?: "MAX Server desconectado."
    fun deletePath(path: String): String = remote?.deletePath(path) ?: "MAX Server desconectado."
    fun renamePath(path: String, newName: String): String = remote?.renamePath(path, newName) ?: "MAX Server desconectado."
    fun copyPath(source: String, destination: String): String = remote?.copyPath(source, destination) ?: "MAX Server desconectado."
    fun movePath(source: String, destination: String): String = remote?.movePath(source, destination) ?: "MAX Server desconectado."
    fun readTextFile(path: String): String = remote?.readTextFile(path) ?: "ERRO: MAX Server desconectado."
    fun writeTextFile(path: String, content: String): String = remote?.writeTextFile(path, content) ?: "ERRO: MAX Server desconectado."
    fun getFileInfo(path: String): String = remote?.getFileInfo(path) ?: "MAX Server desconectado."
    fun searchFiles(root: String, query: String): List<String> = remote?.searchFiles(root, query)?.toList() ?: listOf("ERRO: MAX Server desconectado.")
    fun createZip(source: String, destinationZip: String): String = remote?.createZip(source, destinationZip) ?: "MAX Server desconectado."
    fun extractZip(sourceZip: String, destinationDirectory: String): String = remote?.extractZip(sourceZip, destinationDirectory) ?: "MAX Server desconectado."
    fun trashPath(path: String): String = remote?.trashPath(path) ?: "MAX Server desconectado."
    fun listTrash(): List<String> = remote?.listTrash()?.toList() ?: emptyList()
    fun restoreTrash(trashId: String): String = remote?.restoreTrash(trashId) ?: "MAX Server desconectado."
    fun permanentlyDeleteTrash(trashId: String): String = remote?.permanentlyDeleteTrash(trashId) ?: "MAX Server desconectado."
    fun createVersionedBackup(source: String, backupDirectory: String): String = remote?.createVersionedBackup(source, backupDirectory) ?: "MAX Server desconectado."
    fun listBackupVersions(backupDirectory: String): List<String> = remote?.listBackupVersions(backupDirectory)?.toList() ?: emptyList()
    fun forceStopPackage(packageName: String): String = remote?.forceStopPackage(packageName) ?: "MAX Server desconectado."

    @Synchronized fun unbind() { remote = null }
}
