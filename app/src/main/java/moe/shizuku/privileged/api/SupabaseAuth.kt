package moe.shizuku.privileged.api

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Supabase email/password authentication.
 * Signup returns a pending email confirmation; verifySignupOtp confirms the 6-digit code.
 * The project email template must render {{ .Token }} (not {{ .ConfirmationURL }}).
 */
object SupabaseAuth {
    data class Result(val success: Boolean, val message: String, val accessToken: String? = null, val userId: String? = null)

    private fun request(path: String, body: JSONObject): Result {
        val connection = (URL("${SupabaseConnection.PROJECT_URL}/$path").openConnection() as HttpURLConnection)
        return try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(response) }.getOrElse { JSONObject() }
            if (code !in 200..299) {
                val error = json.optString("msg").ifBlank {
                    json.optString("message").ifBlank { json.optString("error_description", "Erro HTTP $code") }
                }
                Result(false, error)
            } else {
                val user = json.optJSONObject("user")
                Result(
                    true,
                    if (json.has("access_token")) "Login realizado." else "Solicitação aceita. Verifique seu e-mail.",
                    json.optString("access_token").takeIf { it.isNotBlank() },
                    user?.optString("id")?.takeIf { it.isNotBlank() }
                )
            }
        } catch (e: Exception) {
            Result(false, e.message ?: "Falha de conexão.")
        } finally {
            connection.disconnect()
        }
    }

    fun signUp(email: String, password: String): Result {
        if (password.length < 8) return Result(false, "Use uma senha com pelo menos 8 caracteres.")
        return request("auth/v1/signup", JSONObject().put("email", email.trim()).put("password", password))
    }

    fun verifySignupOtp(email: String, code: String): Result {
        if (!code.matches(Regex("\\d{6}"))) return Result(false, "Digite o código de 6 dígitos.")
        return request(
            "auth/v1/verify",
            JSONObject().put("type", "signup").put("email", email.trim()).put("token", code)
        )
    }

    fun signIn(email: String, password: String): Result =
        request("auth/v1/token?grant_type=password", JSONObject().put("email", email.trim()).put("password", password))
}
