package moe.shizuku.privileged.api

import android.os.Binder
import android.os.IBinder
import android.util.Log
import java.lang.reflect.Method
import java.util.concurrent.CountDownLatch

/**
 * MAX's independent Binder server entry point.
 *
 * Started by app_process from an ADB/root shell. It deliberately does not
 * contact the official Shizuku manager or depend on its Binder.
 */
object MaxServer {
    private const val TAG = "MAX-Server"
    const val SERVICE_NAME = "max_next"

    @JvmStatic
    fun main(args: Array<String>) {
        try {
            allowHiddenApi()
            val service = MaxUserService()
            publishBinder(service)
            Log.i(TAG, "MAX Binder service published: $SERVICE_NAME; uid=" +
                android.os.Process.myUid() + ", pid=" + android.os.Process.myPid())
            // Keep the app_process runtime alive while the Binder is registered.
            CountDownLatch(1).await()
        } catch (t: Throwable) {
            Log.e(TAG, "MAX server failed to start", t)
            throw RuntimeException("MAX server startup failed: ${t.message}", t)
        }
    }

    private fun allowHiddenApi() {
        if (android.os.Build.VERSION.SDK_INT < 28) return
        try {
            val vmRuntime = Class.forName("dalvik.system.VMRuntime")
            val getRuntime = vmRuntime.getDeclaredMethod("getRuntime")
            val runtime = getRuntime.invoke(null)
            val exemptions = vmRuntime.getDeclaredMethod(
                "setHiddenApiExemptions", Array<String>::class.java
            )
            exemptions.invoke(runtime, arrayOf("Landroid/os/ServiceManager;"))
        } catch (t: Throwable) {
            Log.w(TAG, "Could not relax hidden API restrictions", t)
        }
    }

    private fun publishBinder(binder: IBinder) {
        val serviceManager = Class.forName("android.os.ServiceManager")
        val addService: Method = serviceManager.getDeclaredMethod(
            "addService", String::class.java, IBinder::class.java
        )
        addService.isAccessible = true
        addService.invoke(null, SERVICE_NAME, binder)
        val check = serviceManager.getDeclaredMethod("getService", String::class.java)
        check.isAccessible = true
        val published = check.invoke(null, SERVICE_NAME) as? IBinder
        check(published != null && published.isBinderAlive) {
            "ServiceManager did not return the published MAX Binder"
        }
    }
}
