package com.example.tallerelectricojesusarechiga.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.tallerelectricojesusarechiga.R

/** Avisos al cliente y accesos rápidos: WhatsApp, llamada y mapas. */
object Contacto {

    /** Número internacional para wa.me (agrega la lada de México si vienen 10 dígitos). */
    private fun internacional(context: Context, telefono: String): String {
        val d = Formatos.digitos(telefono)
        val lada = context.getString(R.string.taller_lada_pais)
        return if (d.length == 10) lada + d else d
    }

    fun whatsapp(context: Context, telefono: String, mensaje: String) {
        if (Formatos.digitos(telefono).length < 8) {
            Toast.makeText(context, R.string.sin_telefono, Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse("https://wa.me/${internacional(context, telefono)}?text=${Uri.encode(mensaje)}")
        abrir(context, Intent(Intent.ACTION_VIEW, uri))
    }

    fun llamar(context: Context, telefono: String) {
        if (Formatos.digitos(telefono).isEmpty()) {
            Toast.makeText(context, R.string.sin_telefono, Toast.LENGTH_SHORT).show()
            return
        }
        abrir(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Formatos.digitos(telefono)}")))
    }

    /** Abre la dirección en Google Maps (o la app de mapas que tenga el teléfono). */
    fun mapa(context: Context, direccion: String) {
        if (direccion.isBlank()) {
            Toast.makeText(context, R.string.sin_direccion, Toast.LENGTH_SHORT).show()
            return
        }
        val ciudad = context.getString(R.string.taller_ciudad)
        val consulta = if (direccion.contains("Mazatl", true)) direccion else "$direccion, $ciudad"
        abrir(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(consulta)}")))
    }

    /** Ruta con varias paradas (Google Maps admite hasta ~9 puntos intermedios). */
    fun ruta(context: Context, direcciones: List<String>) {
        if (direcciones.isEmpty()) {
            Toast.makeText(context, R.string.agenda_ruta_vacia, Toast.LENGTH_SHORT).show()
            return
        }
        val ciudad = context.getString(R.string.taller_ciudad)
        val puntos = direcciones.take(10).map { if (it.contains("Mazatl", true)) it else "$it, $ciudad" }
        val destino = Uri.encode(puntos.last())
        val intermedios = puntos.dropLast(1).joinToString("|") { it }
        var url = "https://www.google.com/maps/dir/?api=1&travelmode=driving&destination=$destino"
        if (intermedios.isNotEmpty()) url += "&waypoints=${Uri.encode(intermedios)}"
        abrir(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    fun compartirTexto(context: Context, texto: String) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
        abrir(context, Intent.createChooser(i, context.getString(R.string.compartir)))
    }

    fun abrir(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.no_hay_app, Toast.LENGTH_SHORT).show()
        }
    }
}
