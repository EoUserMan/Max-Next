package moe.shizuku.privileged.api

import android.content.Context
import android.os.Build
import android.os.Process
import androidx.annotation.Keep
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Instantiated by Shizuku in its privileged user-service process.
 * Only exposes fixed, read-only diagnostics and directory listing.
 */
class MaxUserService : IMaxUserService.Stub {
    @Keep
    constructor(context: Context) : super()

    constructor() : super()

    override fun getRuntimeInfo(): String {
        return "uid=${Process.myUid()}\npid=${Process.myPid()}\nandroid=${Build.VERSION.RELEASE}\nmodel=${Build.MODEL}"
    }

    override fun runDiagnostic(commandId: String): String {
        val command = when (commandId) {
            "identity" -> arrayOf("id")
            "android" -> arrayOf("getprop", "ro.build.version.release")
            "model" -> arrayOf("getprop", "ro.product.model")
            "storage" -> arrayOf("df", "-h", "/storage/emulated/0")
            "battery" -> arrayOf("dumpsys", "battery")
            "packages" -> arrayOf("pm", "list", "packages", "-3")
            "display-size" -> arrayOf("wm", "size")
            "display-density" -> arrayOf("wm", "density")
            "memory" -> arrayOf("cat", "/proc/meminfo")
            "processes" -> arrayOf("ps", "-A")
            else -> return "Comando não permitido."
        }

        return try {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(2048)
                var total = 0
                while (true) {
                    val count = reader.read(buffer)
                    if (count <= 0 || total >= 24000) break
                    val accepted = minOf(count, 24000 - total)
                    result.append(buffer, 0, accepted)
                    total += accepted
                }
                result.toString()
            }
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                "Tempo limite excedido.\n$output"
            } else {
                "exit=${process.exitValue()}\n$output"
            }
        } catch (e: Exception) {
            "Falha ao executar diagnóstico: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    override fun executeShell(commandLine: String): String {
        val tokens = commandLine.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return "Digite um comando."
        if (tokens.size > 4) return "Comando recusado: formato não permitido."

        val executable = tokens[0]
        val allowedProperties = setOf(
            "ro.build.version.release", "ro.build.version.sdk", "ro.product.model",
            "ro.product.manufacturer", "ro.build.version.security_patch"
        )
        val command = when (executable) {
            "id", "whoami", "pwd", "date" -> if (tokens.size == 1) tokens.toTypedArray() else null
            "getprop" -> if (tokens.size == 2 && tokens[1] in allowedProperties) tokens.toTypedArray() else null
            "df" -> if (tokens.size == 2 && tokens[1] == "-h") tokens.toTypedArray()
                else if (tokens.size == 3 && tokens[1] == "-h" && isSharedStoragePath(tokens[2])) tokens.toTypedArray() else null
            "pm" -> if (tokens == listOf("pm", "list", "packages") || tokens == listOf("pm", "list", "packages", "-3")) tokens.toTypedArray() else null
            "dumpsys" -> if (tokens == listOf("dumpsys", "battery")) tokens.toTypedArray() else null
            "ls" -> if (tokens.size == 1 || (tokens.size == 2 && isSharedStoragePath(tokens[1]))) tokens.toTypedArray() else null
            else -> null
        } ?: return "Comando bloqueado. MAX Shell aceita apenas comandos de consulta previamente permitidos."

        return try {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(2048)
                var total = 0
                while (true) {
                    val count = reader.read(buffer)
                    if (count <= 0 || total >= 30000) break
                    val accepted = minOf(count, 30000 - total)
                    result.append(buffer, 0, accepted)
                    total += accepted
                }
                result.toString()
            }
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                "Tempo limite excedido.\n$output"
            } else {
                "exit=${process.exitValue()}\n$output"
            }
        } catch (e: Exception) {
            "Falha: ${e.message ?: e.javaClass.simpleName}"
        }
    }


    override fun createDirectory(path: String): String {
        val target = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        return if (target.exists()) "ERRO: já existe." else if (target.mkdirs()) "Pasta criada." else "ERRO: não foi possível criar a pasta."
    }

    override fun deletePath(path: String): String {
        val target = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        val root = File("/storage/emulated/0").canonicalFile
        if (target == root) return "ERRO: a raiz do armazenamento não pode ser excluída."
        if (!target.exists()) return "ERRO: item não encontrado."
        return if (deleteTree(target, 0)) "Item excluído." else "ERRO: falha ao excluir item."
    }

    override fun renamePath(path: String, newName: String): String {
        val target = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        val cleanName = newName.trim()
        if (cleanName.isBlank() || cleanName == "." || cleanName == ".." || cleanName.contains("/") || cleanName.contains("\\")) return "ERRO: nome inválido."
        val parent = target.parentFile ?: return "ERRO: pasta pai inválida."
        val destination = File(parent, cleanName)
        if (destination.exists()) return "ERRO: já existe um item com esse nome."
        return if (target.renameTo(destination)) "Item renomeado." else "ERRO: não foi possível renomear."
    }

    override fun copyPath(source: String, destination: String): String {
        val from = safeSharedFile(source) ?: return "ERRO: origem não permitida."
        val to = safeSharedFile(destination) ?: return "ERRO: destino não permitido."
        if (!from.exists()) return "ERRO: origem não encontrada."
        if (to.exists()) return "ERRO: destino já existe."
        if (from.isDirectory && to.path.startsWith(from.path + File.separator)) return "ERRO: destino não pode ficar dentro da origem."
        return try {
            copyTree(from, to, intArrayOf(0), 0)
            "Cópia concluída."
        } catch (e: Exception) {
            deleteTree(to, 0)
            "ERRO na cópia: ${e.message ?: "falha de leitura/escrita"}"
        }
    }

    override fun movePath(source: String, destination: String): String {
        val from = safeSharedFile(source) ?: return "ERRO: origem não permitida."
        val to = safeSharedFile(destination) ?: return "ERRO: destino não permitido."
        if (!from.exists()) return "ERRO: origem não encontrada."
        if (to.exists()) return "ERRO: destino já existe."
        if (from.isDirectory && to.path.startsWith(from.path + File.separator)) return "ERRO: destino não pode ficar dentro da origem."
        if (from == File("/storage/emulated/0").canonicalFile) return "ERRO: operação bloqueada na raiz."
        return if (from.renameTo(to)) "Movido com sucesso." else {
            val result = copyPath(source, destination)
            if (result.startsWith("ERRO")) result else if (deleteTree(from, 0)) "Movido com sucesso." else "Cópia concluída, mas não foi possível remover a origem."
        }
    }

    private fun safeSharedFile(path: String): File? = try {
        val root = File("/storage/emulated/0").canonicalFile
        val candidate = File(path).canonicalFile
        if (candidate.path == root.path || candidate.path.startsWith(root.path + File.separator)) candidate else null
    } catch (_: Exception) { null }

    private fun deleteTree(file: File, depth: Int): Boolean {
        if (depth > 32) return false
        if (file.isDirectory) {
            val children = file.listFiles() ?: return false
            for (child in children) if (!deleteTree(child, depth + 1)) return false
        }
        return file.delete()
    }

    private fun copyTree(source: File, destination: File, count: IntArray, depth: Int) {
        if (depth > 32 || ++count[0] > 10000) throw IllegalStateException("limite de cópia excedido")
        if (source.isDirectory) {
            if (!destination.mkdirs()) throw IllegalStateException("não foi possível criar pasta")
            val children = source.listFiles() ?: throw IllegalStateException("sem acesso à pasta")
            for (child in children) copyTree(child, File(destination, child.name), count, depth + 1)
        } else {
            if (source.length() > 512L * 1024L * 1024L) throw IllegalStateException("arquivo acima do limite de 512 MB")
            source.inputStream().use { input -> destination.outputStream().use { output -> input.copyTo(output) } }
        }
    }

    private fun isSharedStoragePath(path: String): Boolean {
        return try {
            val root = File("/storage/emulated/0").canonicalFile
            val target = File(path).canonicalFile
            target.path == root.path || target.path.startsWith(root.path + File.separator)
        } catch (_: Exception) {
            false
        }
    }

    override fun listDirectory(path: String): Array<String> {
        return try {
            val target = File(path).canonicalFile
            val storage = File("/storage/emulated/0").canonicalFile
            val roots = listOf(storage)
            val allowed = roots.any { root ->
                target.path == root.path || target.path.startsWith(root.path + File.separator)
            }
            if (!allowed) return arrayOf("ERRO: caminho fora do armazenamento compartilhado.")
            if (!target.exists()) return arrayOf("ERRO: pasta não encontrada ou sem acesso.")
            if (!target.isDirectory) return arrayOf("ERRO: o caminho não é uma pasta.")

            val entries = target.listFiles() ?: return arrayOf("ERRO: acesso negado.")
            entries.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                .take(300)
                .map { file ->
                    val kind = if (file.isDirectory) "DIR" else "FILE"
                    val size = if (file.isFile) file.length().toString() else "-"
                    "$kind\t$size\t${file.name}"
                }.toTypedArray()
        } catch (e: Exception) {
            arrayOf("ERRO: ${e.message ?: e.javaClass.simpleName}")
        }
    }
}
