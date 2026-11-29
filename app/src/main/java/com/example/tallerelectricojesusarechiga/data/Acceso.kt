package com.example.tallerelectricojesusarechiga.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * PIN de técnicos. El PIN nunca se guarda tal cual: en Firebase sólo queda su huella
 * (SHA-256 repetido con sal) en /taller/config/pinTecnico, así es el mismo PIN en
 * todos los teléfonos del taller y un cliente que descargue la app no puede entrar.
 *
 * Cada teléfono recuerda que ya fue desbloqueado con esa huella; si alguien cambia
 * el PIN, los demás teléfonos lo vuelven a pedir.
 */
object Acceso {

    sealed class Resultado {
        object Correcto : Resultado()
        data class Incorrecto(val intentosRestantes: Int) : Resultado()
        data class Bloqueado(val segundos: Int) : Resultado()
        object SinConexion : Resultado()
    }

    private data class Pin(val hash: String, val sal: String)

    private const val COLECCION = "config"
    private const val CLAVE = "pinTecnico"
    private const val ITERACIONES = 10_000
    private const val MAX_INTENTOS = 5
    private const val ESPERA_MS = 60_000L

    private const val ARCHIVO = "acceso"
    private const val K_DESBLOQUEADO = "huella_desbloqueada"
    private const val K_FALLOS = "fallos"
    private const val K_BLOQUEADO_HASTA = "bloqueado_hasta"

    private fun prefs(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private fun leerPin(config: JSONObject): Pin? =
        config.optJSONObject(CLAVE)?.let { Pin(it.optString("hash"), it.optString("sal")) }
            ?.takeIf { it.hash.isNotEmpty() && it.sal.isNotEmpty() }

    private fun pinLocal(): Pin? = leerPin(Repositorio.leerLocal(COLECCION))

    /** Baja el PIN vigente de Firebase (o usa la copia del teléfono si no hay señal). */
    private suspend fun pinVigente(): Pin? = leerPin(Repositorio.leer(COLECCION))

    fun huella(pin: String, sal: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        var d = "$sal:$pin".toByteArray()
        repeat(ITERACIONES) { d = md.digest(d) }
        return d.joinToString("") { "%02x".format(it) }
    }

    /** ¿Este teléfono ya entró con el PIN vigente? */
    fun desbloqueado(c: Context): Boolean {
        val ok = prefs(c).getString(K_DESBLOQUEADO, null) ?: return false
        return ok == pinLocal()?.hash
    }

    /** Revisa si el PIN cambió en Firebase; devuelve si sigue desbloqueado. */
    suspend fun refrescar(c: Context): Boolean {
        pinVigente()
        return desbloqueado(c)
    }

    fun bloquear(c: Context) = prefs(c).edit { remove(K_DESBLOQUEADO) }

    fun segundosDeEspera(c: Context): Int {
        val hasta = prefs(c).getLong(K_BLOQUEADO_HASTA, 0L)
        val resta = hasta - System.currentTimeMillis()
        return if (resta > 0) ((resta + 999) / 1000).toInt() else 0
    }

    suspend fun verificar(c: Context, pin: String): Resultado {
        segundosDeEspera(c).takeIf { it > 0 }?.let { return Resultado.Bloqueado(it) }
        val vigente = pinVigente() ?: return Resultado.SinConexion
        val p = prefs(c)
        if (huella(pin, vigente.sal) == vigente.hash) {
            p.edit { putString(K_DESBLOQUEADO, vigente.hash); putInt(K_FALLOS, 0); remove(K_BLOQUEADO_HASTA) }
            return Resultado.Correcto
        }
        val fallos = p.getInt(K_FALLOS, 0) + 1
        return if (fallos >= MAX_INTENTOS) {
            p.edit { putInt(K_FALLOS, 0); putLong(K_BLOQUEADO_HASTA, System.currentTimeMillis() + ESPERA_MS) }
            Resultado.Bloqueado((ESPERA_MS / 1000).toInt())
        } else {
            p.edit { putInt(K_FALLOS, fallos) }
            Resultado.Incorrecto(MAX_INTENTOS - fallos)
        }
    }

    /** Cambia el PIN para todo el taller. Devuelve false si el PIN actual no es correcto. */
    suspend fun cambiar(c: Context, actual: String, nuevo: String): Boolean {
        val vigente = pinVigente() ?: return false
        if (huella(actual, vigente.sal) != vigente.hash) return false
        val sal = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val hash = huella(nuevo, sal)
        Repositorio.guardar(
            "$COLECCION/$CLAVE",
            JSONObject().put("hash", hash).put("sal", sal).put("fecha", System.currentTimeMillis())
        )
        prefs(c).edit { putString(K_DESBLOQUEADO, hash) }
        return true
    }
}
