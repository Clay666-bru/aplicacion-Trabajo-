package com.example.tallerelectricojesusarechiga.data

import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Genera ids estilo Firebase (ordenables por fecha) en el propio teléfono,
 * así se pueden crear registros aunque no haya señal.
 */
object Ids {
    private const val CHARS = "-0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz"
    private val random = SecureRandom()

    fun nuevo(): String {
        var t = System.currentTimeMillis()
        val ts = CharArray(8)
        for (i in 7 downTo 0) {
            ts[i] = CHARS[(t % 64).toInt()]
            t /= 64
        }
        val sb = StringBuilder(20).append(ts)
        repeat(12) { sb.append(CHARS[random.nextInt(64)]) }
        return sb.toString()
    }

    /** Folio legible para el cliente, ej. TA-261128-4821. */
    fun folio(prefijo: String): String {
        val fecha = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
        val num = 1000 + random.nextInt(9000)
        return "$prefijo-$fecha-$num"
    }
}
