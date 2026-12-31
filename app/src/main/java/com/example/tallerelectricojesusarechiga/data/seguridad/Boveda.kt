package com.example.tallerelectricojesusarechiga.data.seguridad

import android.content.Context
import androidx.core.util.AtomicFile
import org.json.JSONObject
import java.io.File

/** Datos delicados del teléfono (sesión y PIN), siempre cifrados con [Cifrado]. */
object Boveda {

    private lateinit var archivo: AtomicFile
    private var datos = JSONObject()

    @Synchronized
    fun init(context: Context) {
        archivo = AtomicFile(File(context.filesDir, "boveda.bin"))
        datos = try {
            JSONObject(Cifrado.descifrar(archivo.readFully()))
        } catch (_: Exception) {
            JSONObject()
        }
    }

    @Synchronized
    fun texto(clave: String): String? = datos.optString(clave).ifEmpty { null }

    @Synchronized
    fun entero(clave: String): Int = datos.optInt(clave)

    @Synchronized
    fun si(clave: String): Boolean = datos.optBoolean(clave)

    /** Guarda varios valores de una vez; null borra la clave. */
    @Synchronized
    fun guardar(vararg valores: Pair<String, Any?>) {
        valores.forEach { (k, v) -> if (v == null) datos.remove(k) else datos.put(k, v) }
        val bytes = Cifrado.cifrar(datos.toString())
        val salida = archivo.startWrite()
        try {
            salida.write(bytes)
            archivo.finishWrite(salida)
        } catch (e: Exception) {
            archivo.failWrite(salida)
            throw e
        }
    }

    @Synchronized
    fun vaciar() {
        datos = JSONObject()
        archivo.delete()
    }
}
