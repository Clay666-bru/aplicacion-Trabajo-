package com.example.tallerelectricojesusarechiga.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatos {
    private val mx = Locale.forLanguageTag("es-MX")
    private val moneda = NumberFormat.getCurrencyInstance(mx)
    private val fecha = SimpleDateFormat("dd/MM/yyyy", mx)
    private val fechaHora = SimpleDateFormat("dd/MM/yyyy HH:mm", mx)
    private val hora = SimpleDateFormat("HH:mm", mx)
    private val dia = SimpleDateFormat("EEEE d 'de' MMMM", mx)
    private val diaLargo = SimpleDateFormat("EEEE d 'de' MMMM, HH:mm", mx)

    fun dinero(v: Double): String = moneda.format(v)
    fun fecha(ms: Long): String = if (ms <= 0) "—" else fecha.format(Date(ms))
    fun fechaHora(ms: Long): String = if (ms <= 0) "—" else fechaHora.format(Date(ms))
    fun hora(ms: Long): String = hora.format(Date(ms))
    fun dia(ms: Long): String = dia.format(Date(ms))
    fun diaLargo(ms: Long): String = diaLargo.format(Date(ms))

    fun esHoy(ms: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = ms }
        val b = Calendar.getInstance()
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    /** Convierte texto a número aceptando "1,250.50" o "$1250". */
    fun numero(texto: String?): Double =
        texto.orEmpty().replace("$", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0

    fun entero(texto: String?): Int = texto.orEmpty().trim().toIntOrNull() ?: 0

    /** Deja sólo dígitos (para comparar teléfonos). */
    fun digitos(texto: String): String = texto.filter { it.isDigit() }

    /** Número sin decimales innecesarios para mostrar en un campo de texto. */
    fun editable(v: Double): String = if (v == 0.0) "" else if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
}
