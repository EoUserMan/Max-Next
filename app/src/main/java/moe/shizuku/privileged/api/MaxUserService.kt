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
