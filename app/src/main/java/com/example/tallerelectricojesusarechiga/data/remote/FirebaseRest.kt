package com.example.tallerelectricojesusarechiga.data.remote

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Firebase respondió 401/403: las reglas de la base no permiten leer/escribir en el nodo. */
class PermisoDenegadoException(mensaje: String) : IOException(mensaje)

/**
 * Cliente mínimo de la API REST de Firebase Realtime Database.
 * Todas las rutas se resuelven dentro de [nodo] (ej. https://xxx.firebaseio.com/taller/ordenes.json).
 */
class FirebaseRest(
    private val baseUrl: String,
    private val nodo: String,
    /** Entrega el token de la sesión; con true lo renueva antes. null = sin sesión. */
    private val token: (renovar: Boolean) -> String?
) {

    private fun url(ruta: String, auth: String): URL {
        val limpia = ruta.trim('/')
        val sb = StringBuilder(baseUrl.trimEnd('/')).append('/').append(nodo)
        if (limpia.isNotEmpty()) sb.append('/').append(limpia)
        sb.append(".json")
        sb.append("?auth=").append(URLEncoder.encode(auth, "UTF-8"))
        return URL(sb.toString())
    }

    /** Lee un nodo. Devuelve un objeto vacío si no existe (Firebase responde "null"). */
    fun leer(ruta: String): JSONObject {
        val t = leerValor(ruta).trim()
        return if (t.isEmpty() || t == "null" || !t.startsWith("{")) JSONObject() else JSONObject(t)
    }

    /** Contenido tal cual lo manda Firebase (sirve para valores sueltos). */
    fun leerValor(ruta: String): String = peticion("GET", ruta, null)

    fun escribir(ruta: String, json: String) {
        peticion("PUT", ruta, json)
    }

    fun borrar(ruta: String) {
        peticion("DELETE", ruta, null)
    }

    private fun peticion(metodo: String, ruta: String, cuerpo: String?): String {
        val sinSesion = { PermisoDenegadoException("Sin sesión") }
        return try {
            enviar(metodo, ruta, cuerpo, token(false) ?: throw sinSesion())
        } catch (_: PermisoDenegadoException) {
            // Pudo ser un token vencido (reloj mal puesto): se renueva y se intenta una vez más
            enviar(metodo, ruta, cuerpo, token(true) ?: throw sinSesion())
        }
    }

    private fun enviar(metodo: String, ruta: String, cuerpo: String?, auth: String): String {
        val con = url(ruta, auth).openConnection() as HttpURLConnection
        try {
            con.requestMethod = metodo
            con.connectTimeout = 8_000
            con.readTimeout = 20_000
            con.setRequestProperty("Accept", "application/json")
            if (cuerpo != null) {
                con.doOutput = true
                con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                con.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }
            }
            val codigo = con.responseCode
            if (codigo == 401 || codigo == 403) {
                throw PermisoDenegadoException("Permission denied ($codigo)")
            }
            if (codigo !in 200..299) {
                val error = con.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IOException("HTTP $codigo $error")
            }
            return con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            con.disconnect()
        }
    }
}
