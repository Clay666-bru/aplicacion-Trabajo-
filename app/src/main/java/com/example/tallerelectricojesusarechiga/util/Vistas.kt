package com.example.tallerelectricojesusarechiga.util

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.google.android.material.textfield.MaterialAutoCompleteTextView

/** Texto del campo sin espacios sobrantes. */
val EditText.valor: String get() = text?.toString()?.trim().orEmpty()

/** Pinta la "pastilla" de estado con su texto y color. */
fun TextView.estado(@StringRes etiqueta: Int, @ColorRes color: Int) {
    isVisible = true
    setText(etiqueta)
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, color))
}

fun TextView.estado(texto: String, @ColorRes color: Int) {
    isVisible = true
    this.text = texto
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, color))
}

fun MaterialAutoCompleteTextView.opciones(lista: List<String>) {
    setSimpleItems(lista.toTypedArray())
}

/** Selecciona una opción sin que se filtre la lista desplegable. */
fun MaterialAutoCompleteTextView.elegir(texto: String) {
    setText(texto, false)
}

/** Inserta una fila con el diseño de lista dentro de una tarjeta (sin márgenes laterales). */
fun ViewGroup.agregarFila(context: Context): ItemRegistroBinding {
    val fila = ItemRegistroBinding.inflate(LayoutInflater.from(context), this, true)
    fila.root.updateLayoutParams<ViewGroup.MarginLayoutParams> {
        marginStart = 0
        marginEnd = 0
    }
    fila.root.cardElevation = 0f
    fila.root.strokeWidth = 0
    fila.root.setCardBackgroundColor(ContextCompat.getColor(context, com.example.tallerelectricojesusarechiga.R.color.fondo))
    return fila
}
