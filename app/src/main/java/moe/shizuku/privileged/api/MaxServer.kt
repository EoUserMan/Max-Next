package moe.shizuku.privileged.api

import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.util.Log
import java.lang.reflect.Method

/**
 * MAX Server entry point. Started by an authorized ADB/root shell with app_process.
 * It publishes the MAX Binder interface under its own service name.
 */
object MaxServer {
    const val SERVICE_NAME = "eouser.max.server"
    private const val TAG = "MAX-Server"

    @JvmStatic
    fun main(args: Array<String>) {
        try {
            Process.setArgV0("max-server")
            val binder = MaxUserService()
            val serviceManager = Class.forName("android.os.ServiceManager")
            val addService: Method = serviceManager.getDeclaredMethod(
                "addService", String::class.java, IBinder::class.java
            )
            addService.isAccessible = true
            addService.invoke(null, SERVICE_NAME, binder)
            Log.i(TAG, "MAX Binder service registered: $SERVICE_NAME (uid=${Process.myUid()})")
            Looper.prepareMainLooper()
            Looper.loop()
        } catch (error: Throwable) {
            Log.e(TAG, "Unable to start MAX Binder service", error)
            throw RuntimeException("MAX Server failed: ${error.message}", error)
        }
    }
}
