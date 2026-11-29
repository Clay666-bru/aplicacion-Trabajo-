package com.example.tallerelectricojesusarechiga.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Las fotos de evidencia se guardan en Firebase como JPEG en base64, reducidas
 * (máx. 1024 px) para que la base no crezca de más y se sincronicen rápido.
 */
object Imagenes {

    private const val LADO_MAX = 1024
    private const val CALIDAD = 70

    fun uriABase64(context: Context, uri: Uri): String? {
        val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) }
        if (opciones.outWidth <= 0) return null

        var escala = 1
        while (max(opciones.outWidth, opciones.outHeight) / (escala * 2) >= LADO_MAX) escala *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = escala })
        } ?: return null

        val rotacion = context.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        return bitmapABase64(reducir(rotar(bmp, rotacion)), Bitmap.CompressFormat.JPEG, CALIDAD)
    }

    private fun rotar(b: Bitmap, grados: Float): Bitmap {
        if (grados == 0f) return b
        val m = Matrix().apply { postRotate(grados) }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    private fun reducir(b: Bitmap): Bitmap {
        val lado = max(b.width, b.height)
        if (lado <= LADO_MAX) return b
        val f = LADO_MAX.toFloat() / lado
        return Bitmap.createScaledBitmap(b, (b.width * f).toInt(), (b.height * f).toInt(), true)
    }

    fun bitmapABase64(b: Bitmap, formato: Bitmap.CompressFormat, calidad: Int): String {
        val out = ByteArrayOutputStream()
        b.compress(formato, calidad, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** Versión reducida para mostrar en cuadrículas sin gastar memoria. */
    fun miniatura(texto: String, lado: Int = 320): Bitmap? = try {
        val bytes = Base64.decode(texto, Base64.DEFAULT)
        val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, op)
        var escala = 1
        while (max(op.outWidth, op.outHeight) / (escala * 2) >= lado) escala *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = escala })
    } catch (_: Exception) {
        null
    }

    fun base64ABitmap(texto: String): Bitmap? = try {
        val bytes = Base64.decode(texto, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}
