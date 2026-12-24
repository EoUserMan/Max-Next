package moe.shizuku.privileged.api

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class MaxAutomationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val connected = withTimeoutOrNull(20_000L) {
            suspendCancellableCoroutine { continuation ->
                MaxShizukuService.bind(applicationContext) { state ->
                    if (state.startsWith("Serviço MAX conectado")) {
                        if (continuation.isActive) continuation.resume(true)
                    } else if (state.startsWith("O Binder") || state.startsWith("Autorize") || state.startsWith("Falha")) {
                        if (continuation.isActive) continuation.resume(false)
                    }
                }
            }
        } ?: false

        if (!connected || !MaxShizukuService.isConnected()) {
            applicationContext.getSharedPreferences("max_automation", Context.MODE_PRIVATE)
                .edit().putString("last_result", "Rotina agendada não executada: Shizuku não estava conectado ou autorizado.")
                .putLong("last_run", System.currentTimeMillis()).apply()
            return@withContext Result.retry()
        }

        return@withContext try {
            val report = StringBuilder("RELATÓRIO AUTOMÁTICO MAX\n")
            listOf("identity", "android", "battery", "storage", "memory", "packages").forEach { id ->
                report.append("\n--- ").append(id.uppercase()).append(" ---\n")
                report.append(MaxShizukuService.runDiagnostic(id)).append("\n")
            }
            applicationContext.getSharedPreferences("max_automation", Context.MODE_PRIVATE)
                .edit().putString("last_result", report.toString())
                .putLong("last_run", System.currentTimeMillis()).apply()
            Result.success()
        } catch (error: Exception) {
            applicationContext.getSharedPreferences("max_automation", Context.MODE_PRIVATE)
                .edit().putString("last_result", "Falha na rotina: ${error.message}")
                .putLong("last_run", System.currentTimeMillis()).apply()
            Result.retry()
        } finally {
            MaxShizukuService.unbind()
        }
    }
}
