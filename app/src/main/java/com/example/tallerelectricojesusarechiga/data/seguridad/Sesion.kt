package com.example.tallerelectricojesusarechiga.data.seguridad

import android.content.Context
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.remote.AutenticacionException
import com.example.tallerelectricojesusarechiga.data.remote.Credencial
import com.example.tallerelectricojesusarechiga.data.remote.FirebaseAuthRest
import com.example.tallerelectricojesusarechiga.data.remote.FirebaseRest
import com.example.tallerelectricojesusarechiga.data.remote.PermisoDenegadoException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Sesión del taller en Firebase Authentication. Sin ella la base de datos no entrega
 * ni acepta nada: el permiso lo decide Firebase, no la app.
 *
 * Todos los técnicos usan una sola cuenta y su contraseña es el PIN del taller, así que en
 * la app sólo se escribe el PIN. La cuenta debe estar en la lista /taller/tecnicos/{uid},
 * que sólo se puede cambiar desde la consola de Firebase.
 */
object Sesion {

    sealed class Resultado {
        object Correcto : Resultado()
        object DatosIncorrectos : Resultado()
        object DemasiadosIntentos : Resultado()
        object Desactivada : Resultado()
        object SinConexion : Resultado()

        /** Se quiso crear el PIN, pero el taller ya tiene uno. */
        object YaExiste : Resultado()

        /** El PIN es correcto, pero falta dar de alta la cuenta en la lista de técnicos. */
        data class SinAutorizar(val uid: String) : Resultado()
        data class Fallo(val detalle: String) : Resultado()
    }

    enum class Acceso { AUTORIZADO, REVOCADO, SIN_SESION, DESCONOCIDO }

    private const val K_UID = "uid"
    private const val K_CORREO = "correo"
    private const val K_NOMBRE = "nombre"
    private const val K_REFRESCO = "refresco"
    private const val K_PIN_CREADO = "pin_taller_creado"
    private const val MARGEN_MS = 2 * 60_000L

    /** La cuenta se desactivó o se borró: ya no debe quedar nada en el teléfono. */
    private val REVOCADA = setOf("USER_DISABLED", "USER_NOT_FOUND")

    /** La sesión venció (por ejemplo, cambiaron el PIN en otro teléfono): sólo hay que volver a entrar. */
    private val VENCIDA = setOf("TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN")

    private lateinit var auth: FirebaseAuthRest
    private lateinit var cuenta: String
    private val candado = Any()

    // El token de acceso sólo vive en memoria; dura una hora
    private var token: String? = null
    private var venceEn = 0L

    val activa get() = Boveda.texto(K_REFRESCO) != null

    /** Ya se entró con el PIN del taller: se puede trabajar. */
    val lista get() = activa && Boveda.texto(K_CORREO) == cuenta

    /**
     * Este teléfono viene de la versión 2.0, donde cada quien entraba con su correo: aquí se
     * crea el PIN del taller. Mientras tanto la sesión vieja sigue subiendo lo pendiente.
     */
    val porCrearPin get() = activa && !lista && !Boveda.si(K_PIN_CREADO)

    val nombre get() = Boveda.texto(K_NOMBRE).orEmpty()

    fun init(c: Context) {
        auth = FirebaseAuthRest(
            c.getString(R.string.firebase_api_key),
            c.getString(R.string.firebase_identidad_url),
            c.getString(R.string.firebase_token_url)
        )
        cuenta = c.getString(R.string.firebase_cuenta)
    }

    /** Token vigente para la base de datos (lo renueva si hace falta), o null sin sesión. */
    fun token(renovar: Boolean = false): String? = synchronized(candado) {
        val refresco = Boveda.texto(K_REFRESCO) ?: return null
        val actual = token
        if (!renovar && actual != null && System.currentTimeMillis() < venceEn - MARGEN_MS) return actual
        val nueva = try {
            auth.renovar(refresco)
        } catch (e: AutenticacionException) {
            when (e.codigo) {
                in REVOCADA -> cerrar()
                in VENCIDA -> pedirPin()
                else -> throw IOException(e.codigo)
            }
            throw PermisoDenegadoException(e.codigo)
        }
        recordar(nueva)
        nueva.token
    }

    private fun recordar(c: Credencial) {
        token = c.token
        venceEn = System.currentTimeMillis() + c.segundos * 1000
        Boveda.guardar(K_REFRESCO to c.refresco)
    }

    /** Entra con el PIN del taller. A partir de aquí el mismo PIN abre la app aunque no haya internet. */
    suspend fun iniciar(pin: String): Resultado = enFirebase { entrarCon(auth.iniciar(cuenta, pin), pin) }

    /** Crea el PIN del taller. Sirve hasta que su cuenta esté en la lista de técnicos. */
    suspend fun crearPin(pin: String): Resultado = enFirebase {
        val c = auth.crear(cuenta, pin)
        Boveda.guardar(K_PIN_CREADO to true)
        entrarCon(c, pin)
    }

    private fun entrarCon(c: Credencial, pin: String): Resultado {
        val nombre = consultarTecnico(c.uid) { c.token }
        return if (nombre == null) Resultado.SinAutorizar(c.uid)
        else synchronized(candado) {
            Candado.quitar()
            Boveda.guardar(K_UID to c.uid, K_CORREO to cuenta, K_NOMBRE to nombre)
            recordar(c)
            Candado.crear(pin)
            Resultado.Correcto
        }
    }

    /** Cambia el PIN del taller. Los demás teléfonos tendrán que escribir el nuevo. */
    suspend fun cambiarPin(actual: String, nuevo: String): Resultado = enFirebase {
        // Con el candado puesto, nadie renueva la sesión vieja a medio cambio
        synchronized(candado) {
            recordar(auth.cambiarClave(auth.iniciar(cuenta, actual).token, nuevo))
            Candado.crear(nuevo)
            Resultado.Correcto
        }
    }

    private suspend fun enFirebase(accion: () -> Resultado): Resultado = withContext(Dispatchers.IO) {
        if (cuenta.isBlank()) return@withContext Resultado.Fallo("FALTA_CUENTA")
        try {
            accion()
        } catch (e: AutenticacionException) {
            when {
                e.codigo.startsWith("INVALID_") && e.codigo != "INVALID_API_KEY" || e.codigo == "EMAIL_NOT_FOUND" -> Resultado.DatosIncorrectos
                e.codigo.startsWith("TOO_MANY_ATTEMPTS") -> Resultado.DemasiadosIntentos
                e.codigo == "USER_DISABLED" -> Resultado.Desactivada
                e.codigo == "EMAIL_EXISTS" -> {
                    Boveda.guardar(K_PIN_CREADO to true)
                    Resultado.YaExiste
                }
                else -> Resultado.Fallo(e.codigo)
            }
        } catch (e: PermisoDenegadoException) {
            Resultado.Fallo(e.message.orEmpty())
        } catch (_: IOException) {
            Resultado.SinConexion
        }
    }

    /**
     * Revisa que la cuenta siga en la lista. Si la quitaron o la desactivaron,
     * cierra la sesión y borra los datos del taller de este teléfono.
     */
    suspend fun comprobar(): Acceso = withContext(Dispatchers.IO) {
        val uid = Boveda.texto(K_UID)
        if (!activa || uid == null) return@withContext Acceso.SIN_SESION
        try {
            val nombre = consultarTecnico(uid, ::token)
            if (nombre == null) {
                cerrar()
                Acceso.REVOCADO
            } else {
                if (nombre != this@Sesion.nombre) Boveda.guardar(K_NOMBRE to nombre)
                Acceso.AUTORIZADO
            }
        } catch (_: IOException) {
            if (activa) Acceso.DESCONOCIDO else Acceso.SIN_SESION
        }
    }

    /** Nombre de la cuenta en la lista del taller, o null si no está dada de alta. */
    private fun consultarTecnico(uid: String, token: (Boolean) -> String?): String? {
        val valor = FirebaseRest(Repositorio.url, Repositorio.nodo, token).leerValor("$TECNICOS/$uid").trim()
        return if (valor == "null" || valor == "false") null else valor.trim('"').takeIf { it != "true" }.orEmpty()
    }

    /** Obliga a escribir otra vez el PIN con internet, sin perder los cambios que falten por subir. */
    fun pedirPin() = synchronized(candado) {
        token = null
        Boveda.guardar(K_REFRESCO to null)
        Candado.quitar()
    }

    /** Cierra la sesión y borra de este teléfono todos los datos del taller. */
    fun cerrar() = synchronized(candado) {
        token = null
        Boveda.vaciar()
        Candado.bloquear()
        Repositorio.borrarDatosLocales()
    }

    private const val TECNICOS = "tecnicos"
}
