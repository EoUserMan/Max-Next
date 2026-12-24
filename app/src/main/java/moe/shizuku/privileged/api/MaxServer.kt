package moe.shizuku.privileged.api

import android.os.IBinder
import android.os.Process
import android.util.Log
import java.io.File
import java.lang.reflect.Method
import java.util.concurrent.CountDownLatch

/** Independent MAX Binder server. Requires an authorized ADB shell or ROOT. */
object MaxServer {
    const val SERVICE_NAME = "eouser.max.server"
    const val PID_FILE = "/data/local/tmp/max-server.pid"
    const val LOG_FILE = "/data/local/tmp/max-server.log"
    private const val TAG = "MAX-Server"

    @JvmStatic
    fun main(args: Array<String>) {
        try {
            val appUid = args.firstOrNull()?.toIntOrNull()
                ?: throw IllegalArgumentException("Missing authorized MAX app UID")
            require(appUid > 0) { "Invalid MAX app UID" }
            allowHiddenApi()
            val manager = Class.forName("android.os.ServiceManager")
            val add = manager.getDeclaredMethod("addService", String::class.java, IBinder::class.java).apply { isAccessible = true }
            val binder = MaxUserService(appUid)
            add.invoke(null, SERVICE_NAME, binder)
            val binderInternal = Class.forName("android.os.BinderInternal")
            binderInternal.getDeclaredMethod("startThreadPool").apply { isAccessible = true }.invoke(null)
            runCatching { File(PID_FILE).writeText(Process.myPid().toString()) }
            Log.i(TAG, "Binder registered: $SERVICE_NAME serverUid=${Process.myUid()} appUid=$appUid pid=${Process.myPid()}")
            CountDownLatch(1).await()
        } catch (t: Throwable) {
            Log.e(TAG, "MAX Server startup failed", t)
            throw RuntimeException("MAX Server failed: ${t.message}", t)
        }
    }

    private fun allowHiddenApi() {
        val c = Class.forName("dalvik.system.VMRuntime")
        val runtime = c.getDeclaredMethod("getRuntime").apply { isAccessible = true }.invoke(null)
        c.getDeclaredMethod("setHiddenApiExemptions", Array<String>::class.java)
            .apply { isAccessible = true }.invoke(runtime, arrayOf("Landroid/os/ServiceManager;", "Landroid/os/BinderInternal;"))
    }
}
