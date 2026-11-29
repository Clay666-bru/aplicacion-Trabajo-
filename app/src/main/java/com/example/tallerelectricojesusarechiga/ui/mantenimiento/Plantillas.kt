package com.example.tallerelectricojesusarechiga.ui.mantenimiento

import android.content.Context
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.model.Mantenimiento
import com.example.tallerelectricojesusarechiga.util.Formatos

/**
 * Tareas y frecuencia sugeridas según el tipo de equipo. Las tareas viven en
 * res/values/arrays.xml; aquí sólo se decide cuál lista corresponde.
 * En Mazatlán (calor, humedad y salitre) los climas se recomiendan cada 4 meses.
 */
object Plantillas {

    private data class Plantilla(val tareas: List<Int>, val meses: Int)

    private fun para(aparato: String): Plantilla {
        val a = aparato.lowercase()
        return when {
            "centro de lavado" in a -> Plantilla(listOf(R.array.mant_tareas_lavadora, R.array.mant_tareas_secadora), 6)
            "minisplit" in a || "mini split" in a || "multisplit" in a -> Plantilla(listOf(R.array.mant_tareas_minisplit), 4)
            "aire" in a || "clima" in a -> Plantilla(listOf(R.array.mant_tareas_aire), 4)
            "secadora" in a -> Plantilla(listOf(R.array.mant_tareas_secadora), 6)
            "lavadora" in a -> Plantilla(listOf(R.array.mant_tareas_lavadora), 6)
            "refri" in a || "congelador" in a || "enfriador" in a -> Plantilla(listOf(R.array.mant_tareas_refrigerador), 12)
            "boiler" in a || "calentador" in a -> Plantilla(listOf(R.array.mant_tareas_boiler), 12)
            "estufa" in a || "horno" in a -> Plantilla(listOf(R.array.mant_tareas_estufa), 12)
            else -> Plantilla(listOf(R.array.mant_tareas_general), 6)
        }
    }

    fun tareas(context: Context, aparato: String): String =
        para(aparato).tareas.flatMap { context.resources.getStringArray(it).toList() }.distinct().joinToString("\n")

    fun meses(aparato: String): Int = para(aparato).meses

    fun opcionesFrecuencia(context: Context): List<String> =
        context.resources.getStringArray(R.array.mant_frecuencias).toList()

    fun mesesFrecuencia(context: Context): List<Int> =
        context.resources.getIntArray(R.array.mant_frecuencias_meses).toList()

    fun textoFrecuencia(context: Context, meses: Int): String {
        val i = mesesFrecuencia(context).indexOf(meses)
        return if (i >= 0) opcionesFrecuencia(context)[i] else context.getString(R.string.mant_cada_n, meses)
    }

    /** "Toca hoy", "En 5 días", "Atrasado 3 días"… */
    fun cuando(context: Context, m: Mantenimiento): String {
        val d = m.diasRestantes()
        return when {
            d < 0 -> context.getString(R.string.mant_vencido_hace, -d)
            d == 0 -> context.getString(R.string.mant_vence_hoy)
            d == 1 -> context.getString(R.string.mant_vence_manana)
            d <= 60 -> context.getString(R.string.mant_vence_en, d)
            else -> Formatos.fecha(m.proximo)
        }
    }

    /** Primeras tareas en un renglón, para el mensaje al cliente. */
    fun resumenTareas(context: Context, m: Mantenimiento, cuantas: Int = 3): String {
        val t = m.tareas.lines().map { it.trim().trimStart('-', '•', '*').trim() }.filter { it.isNotEmpty() }
        if (t.isEmpty()) return context.getString(R.string.mant_tareas_default)
        val primeras = t.take(cuantas).joinToString(", ") { it.replaceFirstChar { c -> c.lowercase() } }
        return if (t.size > cuantas) context.getString(R.string.mant_tareas_y_mas, primeras) else primeras
    }

    fun equipoConUbicacion(m: Mantenimiento): String =
        listOf(m.equipo, m.ubicacion).filter { it.isNotBlank() }.joinToString(" · ")
}
