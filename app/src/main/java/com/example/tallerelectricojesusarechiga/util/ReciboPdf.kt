package com.example.tallerelectricojesusarechiga.util

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.model.Pago
import java.io.File

/** Genera el comprobante de pago en PDF y lo comparte (WhatsApp, correo, impresora…). */
object ReciboPdf {

    fun generar(context: Context, pago: Pago): File {
        val doc = PdfDocument()
        val pagina = doc.startPage(PdfDocument.PageInfo.Builder(420, 595, 1).create()) // A5
        val c = pagina.canvas
        val azul = ContextCompat.getColor(context, R.color.azul_marca)
        val marino = ContextCompat.getColor(context, R.color.azul_marca_oscuro)
        val gris = ContextCompat.getColor(context, R.color.texto_secundario)

        // Encabezado con el logo del taller
        val fondo = Paint().apply { color = marino }
        c.drawRect(0f, 0f, 420f, 92f, fondo)
        BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher_foreground)?.let {
            c.drawBitmap(it, null, RectF(20f, 14f, 84f, 78f), null)
        }
        val titulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt(); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
        }
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD6E6F7.toInt(); textSize = 9.5f }
        c.drawText(context.getString(R.string.app_name), 96f, 38f, titulo)
        c.drawText(context.getString(R.string.taller_eslogan), 96f, 54f, sub)
        c.drawText(
            context.getString(R.string.recibo_contacto, context.getString(R.string.taller_telefono_visible), context.getString(R.string.taller_ciudad)),
            96f, 70f, sub
        )

        val h1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = azul; textSize = 17f; typeface = Typeface.DEFAULT_BOLD }
        val normal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = marino; textSize = 11f }
        val tenue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gris; textSize = 9.5f }

        var y = 128f
        c.drawText(context.getString(R.string.recibo_titulo), 24f, y, h1)
        y += 22f
        c.drawText(context.getString(R.string.recibo_folio, pago.folio), 24f, y, normal)
        c.drawText(context.getString(R.string.recibo_fecha, Formatos.fechaHora(pago.fecha)), 220f, y, normal)
        y += 14f
        c.drawLine(24f, y, 396f, y, tenue)
        y += 22f

        val lineas = mutableListOf(
            context.getString(R.string.recibo_cliente, pago.clienteNombre),
            context.getString(R.string.recibo_telefono, pago.telefono.ifBlank { "—" }),
            context.getString(R.string.recibo_orden, pago.ordenFolio.ifBlank { "—" }),
            context.getString(R.string.recibo_concepto, pago.concepto),
            context.getString(R.string.recibo_metodo, pago.metodo)
        )
        if (pago.referencia.isNotBlank()) lineas += context.getString(R.string.recibo_referencia, pago.referencia)
        if (pago.factura) lineas += context.getString(R.string.recibo_rfc, pago.rfc.ifBlank { "—" })
        lineas.forEach { linea ->
            partir(linea, normal, 372f).forEach {
                c.drawText(it, 24f, y, normal)
                y += 17f
            }
        }

        // Total destacado
        y += 10f
        val caja = Paint().apply { color = ContextCompat.getColor(context, R.color.azul_claro) }
        c.drawRoundRect(RectF(24f, y, 396f, y + 46f), 10f, 10f, caja)
        val total = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = marino; textSize = 16f; typeface = Typeface.DEFAULT_BOLD }
        val txtTotal = context.getString(R.string.recibo_monto, Formatos.dinero(pago.monto))
        val r = Rect()
        total.getTextBounds(txtTotal, 0, txtTotal.length, r)
        c.drawText(txtTotal, 210f - r.width() / 2f, y + 29f, total)
        y += 76f

        partir(context.getString(R.string.recibo_gracias), tenue, 372f).forEach {
            c.drawText(it, 24f, y, tenue)
            y += 13f
        }

        doc.finishPage(pagina)
        val carpeta = File(context.cacheDir, "recibos").apply { mkdirs() }
        val archivo = File(carpeta, "Recibo_${pago.folio}.pdf")
        archivo.outputStream().use { doc.writeTo(it) }
        doc.close()
        return archivo
    }

    fun compartir(context: Context, archivo: File, telefonoMensaje: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", archivo)
        val i = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, telefonoMensaje)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        Contacto.abrir(context, Intent.createChooser(i, context.getString(R.string.recibo_compartir)))
    }

    /** Corta un texto en renglones que quepan en el ancho dado. */
    private fun partir(texto: String, paint: Paint, ancho: Float): List<String> {
        val res = mutableListOf<String>()
        var actual = ""
        texto.split(" ").forEach { palabra ->
            val prueba = if (actual.isEmpty()) palabra else "$actual $palabra"
            if (paint.measureText(prueba) > ancho && actual.isNotEmpty()) {
                res += actual
                actual = palabra
            } else actual = prueba
        }
        if (actual.isNotEmpty()) res += actual
        return res
    }
}
