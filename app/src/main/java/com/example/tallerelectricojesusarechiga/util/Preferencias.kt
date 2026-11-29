package com.example.tallerelectricojesusarechiga.util

import android.content.Context
import androidx.core.content.edit

/** Recuerda si el teléfono es del taller (técnico) o de un cliente. */
object Preferencias {
    const val MODO_TECNICO = "tecnico"
    const val MODO_CLIENTE = "cliente"

    private const val ARCHIVO = "taller_prefs"
    private const val CLAVE_MODO = "modo_entrada"

    fun modo(context: Context): String? =
        context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getString(CLAVE_MODO, null)

    fun guardarModo(context: Context, modo: String?) {
        context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit {
            if (modo == null) remove(CLAVE_MODO) else putString(CLAVE_MODO, modo)
        }
    }
}
