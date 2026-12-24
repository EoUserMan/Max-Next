package moe.shizuku.privileged.api

import java.net.HttpURLConnection
import java.net.URL

/**
 * Conexão pública do aplicativo com o projeto Supabase Shizuku-Max.
 * A publishable key pode ser distribuída no cliente; nunca coloque service_role/secret aqui.
 */
object SupabaseConnection {
    const val PROJECT_URL = BuildConfig.SUPABASE_URL
    private const val PUBLISHABLE_KEY = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    fun checkConnection(): Int {
        val connection = (URL("$PROJECT_URL/auth/v1/settings").openConnection() as HttpURLConnection)
        return try {
            connection.requestMethod = "GET"
            connection.setRequestProperty("apikey", PUBLISHABLE_KEY)
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.responseCode
        } finally {
            connection.disconnect()
        }
    }
}
