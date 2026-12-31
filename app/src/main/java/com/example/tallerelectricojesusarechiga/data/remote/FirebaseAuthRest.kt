package com.example.tallerelectricojesusarechiga.data.remote

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Firebase Authentication rechazó la petición; [codigo] es la clave que manda Google. */
class AutenticacionException(val codigo: String) : IOException(codigo)

data class Credencial(val uid: String, val token: String, val refresco: String, val segundos: Long)

/** Cliente mínimo de Firebase Authentication por REST. */
class FirebaseAuthRest(
    private val apiKey: String,
    private val identidadUrl: String,
    private val tokenUrl: String
) {

    fun iniciar(correo: String, clave: String): Credencial {
        return credencial(json("accounts:signInWithPassword", JSONObject()
            .put("email", correo).put("password", clave).put("returnSecureToken", true)))
    }

    fun crear(correo: String, clave: String): Credencial =
        credencial(json("accounts:signUp", JSONObject()
            .put("email", correo).put("password", clave).put("returnSecureToken", true)))

    /** Pone una clave nueva. Firebase cierra las demás sesiones de la cuenta y exige un [token] recién obtenido. */
    fun cambiarClave(token: String, nueva: String): Credencial =
        credencial(json("accounts:update", JSONObject()
            .put("idToken", token).put("password", nueva).put("returnSecureToken", true)))

    private fun credencial(r: JSONObject) =
        Credencial(r.getString("localId"), r.getString("idToken"), r.getString("refreshToken"), r.optLong("expiresIn", 3600))

    fun renovar(refresco: String): Credencial {
        val cuerpo = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refresco, "UTF-8")
        val r = enviar("$tokenUrl/v1/token", "application/x-www-form-urlencoded", cuerpo)
        return Credencial(r.getString("user_id"), r.getString("id_token"), r.getString("refresh_token"), r.optLong("expires_in", 3600))
    }

    private fun json(metodo: String, cuerpo: JSONObject) =
        enviar("$identidadUrl/v1/$metodo", "application/json; charset=utf-8", cuerpo.toString())

    private fun enviar(url: String, tipo: String, cuerpo: String): JSONObject {
        if (apiKey.isBlank()) throw AutenticacionException("FALTA_API_KEY")
        val con = URL("$url?key=" + URLEncoder.encode(apiKey, "UTF-8")).openConnection() as HttpURLConnection
        try {
            con.requestMethod = "POST"
            con.connectTimeout = 10_000
            con.readTimeout = 20_000
            con.doOutput = true
            con.setRequestProperty("Content-Type", tipo)
            con.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }
            if (con.responseCode in 200..299) {
                return JSONObject(con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            }
            val error = con.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            // Viene como "TOO_MANY_ATTEMPTS_TRY_LATER : explicación"; sólo interesa la clave
            val codigo = try {
                JSONObject(error).getJSONObject("error").getString("message").substringBefore(' ')
            } catch (_: Exception) {
                throw IOException("HTTP ${con.responseCode}")
            }
            throw AutenticacionException(if (codigo == "API") "INVALID_API_KEY" else codigo)
        } finally {
            con.disconnect()
        }
    }
}
