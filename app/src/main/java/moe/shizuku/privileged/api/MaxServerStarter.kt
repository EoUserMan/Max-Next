package moe.shizuku.privileged.api

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader

object MaxServerStarter {
    data class Result(val success: Boolean, val message: String)

    fun buildStartCommand(context: Context): String {
        val apk = context.applicationInfo.sourceDir
        val uid = context.applicationInfo.uid
        return "mkdir -p /data/local/tmp; " +
            "(CLASSPATH='$apk' app_process /system/bin moe.shizuku.privileged.api.MaxServer $uid " +
            "</dev/null >/data/local/tmp/max-server.log 2>&1 & echo ${'$'}! > /data/local/tmp/max-server.pid); " +
            "sleep 1; cat /data/local/tmp/max-server.pid"
    }

    fun buildStopCommand(): String =
        "if [ -f /data/local/tmp/max-server.pid ]; then kill ${'$'}(cat /data/local/tmp/max-server.pid) 2>/dev/null; rm -f /data/local/tmp/max-server.pid; else echo 'MAX Server não está em execução'; fi"

    fun startAsRoot(context: Context): Result = runRoot(buildStartCommand(context))
    fun stopAsRoot(): Result = runRoot(buildStopCommand())

    private fun runRoot(command: String): Result = try {
        val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val output = readLimited(process.inputStream, 8000)
        val code = process.waitFor()
        if (code == 0) Result(true, output.ifBlank { "Comando ROOT executado." })
        else Result(false, output.ifBlank { "ROOT indisponível ou autorização recusada." })
    } catch (e: Exception) {
        Result(false, "Não foi possível iniciar ROOT: ${e.message ?: e.javaClass.simpleName}")
    }

    private fun readLimited(stream: java.io.InputStream, limit: Int): String {
        val out = StringBuilder()
        BufferedReader(InputStreamReader(stream)).use { reader ->
            val buffer = CharArray(1024)
            while (out.length < limit) {
                val n = reader.read(buffer)
                if (n <= 0) break
                out.append(buffer, 0, minOf(n, limit - out.length))
            }
        }
        return out.toString().trim()
    }
}
