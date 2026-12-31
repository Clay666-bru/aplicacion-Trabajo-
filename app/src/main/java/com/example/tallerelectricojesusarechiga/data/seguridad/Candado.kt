package com.example.tallerelectricojesusarechiga.data.seguridad

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import java.security.MessageDigest

/**
 * Candado de este teléfono: pide el PIN del taller (o la huella digital) cada vez que se abre
 * la app. Lo comprueba aquí mismo, sin internet. Se cierra solo tras unos minutos fuera.
 */
object Candado : Application.ActivityLifecycleCallbacks {

    sealed class Resultado {
        object Correcto : Resultado()
        data class Incorrecto(val intentosRestantes: Int) : Resultado()

        /** Demasiados errores: el siguiente intento lo decide Firebase, con internet. */
        object Agotado : Resultado()
    }

    private const val K_PIN = "pin"
    private const val K_FALLOS = "pin_fallos"
    private const val K_HUELLA = "usar_huella"
    private const val MAX_INTENTOS = 5

    /** El PIN también es la llave de la base de datos en internet; Firebase no acepta menos de 6. */
    private val LARGO = 6..12
    private val FECHA_CORTA = Regex("(0[1-9]|[12]\\d|3[01])(0[1-9]|1[0-2])\\d\\d|\\d\\d(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])")
    private val FECHA = Regex("(0[1-9]|[12]\\d|3[01])(0[1-9]|1[0-2])(19|20)\\d\\d|(19|20)\\d\\d(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])")
    private const val FUERA_MS = 3 * 60_000L

    @Volatile
    var bloqueado = true
        private set

    private var visibles = 0
    private var salioEn = 0L

    val tienePin get() = Boveda.texto(K_PIN) != null

    var usarHuella: Boolean
        get() = Boveda.si(K_HUELLA)
        set(v) = Boveda.guardar(K_HUELLA to v)

    fun largoValido(pin: String) = pin.length in LARGO

    /** Rechaza los PIN que cualquiera probaría primero: 123456, 111222, 123123, una fecha… */
    fun esDebil(pin: String): Boolean {
        val saltos = pin.zipWithNext { a, b -> b - a }.toSet()
        val mitad = pin.length / 2
        return saltos.size == 1 || pin.toSet().size <= 2 ||
            pin.take(mitad) == pin.takeLast(mitad) || FECHA.matches(pin) || FECHA_CORTA.matches(pin)
    }

    fun crear(pin: String) {
        Boveda.guardar(K_PIN to Cifrado.huella(pin), K_FALLOS to 0)
        bloqueado = false
    }

    fun verificar(pin: String): Resultado {
        val guardada = Boveda.texto(K_PIN) ?: return Resultado.Agotado
        // El intento se cuenta antes de comparar: cerrar la app a medio camino no lo perdona
        val fallos = Boveda.entero(K_FALLOS) + 1
        if (fallos > MAX_INTENTOS) return Resultado.Agotado
        Boveda.guardar(K_FALLOS to fallos)
        if (MessageDigest.isEqual(Cifrado.huella(pin).toByteArray(), guardada.toByteArray())) {
            Boveda.guardar(K_FALLOS to 0)
            bloqueado = false
            return Resultado.Correcto
        }
        return if (fallos >= MAX_INTENTOS) Resultado.Agotado else Resultado.Incorrecto(MAX_INTENTOS - fallos)
    }

    /** La huella digital fue reconocida por Android. */
    fun abrirConHuella() {
        Boveda.guardar(K_FALLOS to 0)
        bloqueado = false
    }

    fun bloquear() {
        bloqueado = true
    }

    /** Olvida el PIN (al cerrar sesión o agotar los intentos). */
    fun quitar() {
        Boveda.guardar(K_PIN to null, K_FALLOS to null, K_HUELLA to null)
        bloqueado = true
    }

    // ---------------- Cierre automático ----------------

    override fun onActivityStarted(a: Activity) {
        if (visibles++ == 0 && salioEn > 0 && SystemClock.elapsedRealtime() - salioEn > FUERA_MS) bloqueado = true
    }

    override fun onActivityStopped(a: Activity) {
        if (--visibles == 0) salioEn = SystemClock.elapsedRealtime()
    }

    override fun onActivityCreated(a: Activity, s: Bundle?) = Unit
    override fun onActivityResumed(a: Activity) = Unit
    override fun onActivityPaused(a: Activity) = Unit
    override fun onActivitySaveInstanceState(a: Activity, s: Bundle) = Unit
    override fun onActivityDestroyed(a: Activity) = Unit
}
