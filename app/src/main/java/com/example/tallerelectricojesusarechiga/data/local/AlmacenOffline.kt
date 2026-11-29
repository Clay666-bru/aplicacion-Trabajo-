package com.example.tallerelectricojesusarechiga.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Un cambio que todavía no llega a Firebase. */
data class Operacion(val metodo: String, val ruta: String, val cuerpo: String?) {
    fun toJson(): JSONObject = JSONObject().put("metodo", metodo).put("ruta", ruta).put("cuerpo", cuerpo ?: JSONObject.NULL)

    /** Colección a la que pertenece (ej. "ordenes" o "evidencias/<ordenId>"). */
    val coleccion get() = ruta.substringBeforeLast('/', "")
    val clave get() = ruta.substringAfterLast('/')

    companion object {
        const val PUT = "PUT"
        const val DELETE = "DELETE"
        fun fromJson(o: JSONObject) =
            Operacion(o.getString("metodo"), o.getString("ruta"), if (o.isNull("cuerpo")) null else o.getString("cuerpo"))
    }
}

/**
 * Modo sin conexión: guarda una copia local de cada colección y una cola de cambios
 * pendientes. Cuando vuelve la señal, [com.example.tallerelectricojesusarechiga.data.Repositorio]
 * envía la cola en orden.
 */
class AlmacenOffline(context: Context) {

    private val dir = File(context.filesDir, "offline").apply { mkdirs() }
    private val archivoCola = File(dir, "_cola.json")
    private val lock = Any()

    private fun archivo(coleccion: String) = File(dir, coleccion.replace('/', '_') + ".json")

    fun leerColeccion(coleccion: String): JSONObject {
        synchronized(lock) {
            val f = archivo(coleccion)
            if (!f.exists()) return JSONObject()
            return try {
                JSONObject(f.readText())
            } catch (_: Exception) {
                JSONObject()
            }
        }
    }

    fun guardarColeccion(coleccion: String, datos: JSONObject) {
        synchronized(lock) { archivo(coleccion).writeText(datos.toString()) }
    }

    /** Aplica el cambio a la copia local para que la app lo vea al instante. */
    fun aplicar(op: Operacion): Unit = synchronized(lock) {
        val col = leerColeccion(op.coleccion)
        if (op.metodo == Operacion.DELETE) col.remove(op.clave)
        else col.put(op.clave, JSONObject(op.cuerpo ?: "{}"))
        guardarColeccion(op.coleccion, col)
        // Si se borra una orden, también su carpeta de evidencias local
        if (op.metodo == Operacion.DELETE) archivo(op.ruta).delete()
    }

    private fun leerCola(): JSONArray {
        synchronized(lock) {
            if (!archivoCola.exists()) return JSONArray()
            return try {
                JSONArray(archivoCola.readText())
            } catch (_: Exception) {
                JSONArray()
            }
        }
    }

    fun encolar(op: Operacion): Unit = synchronized(lock) {
        val cola = leerCola()
        // Un PUT/DELETE nuevo sobre la misma ruta reemplaza al anterior que no se ha enviado
        val nueva = JSONArray()
        for (i in 0 until cola.length()) {
            val o = cola.getJSONObject(i)
            if (o.getString("ruta") != op.ruta) nueva.put(o)
        }
        nueva.put(op.toJson())
        archivoCola.writeText(nueva.toString())
    }

    fun primera(): Operacion? = synchronized(lock) {
        val cola = leerCola()
        if (cola.length() == 0) null else Operacion.fromJson(cola.getJSONObject(0))
    }

    fun quitar(op: Operacion): Unit = synchronized(lock) {
        val cola = leerCola()
        val nueva = JSONArray()
        var quitada = false
        for (i in 0 until cola.length()) {
            val o = cola.getJSONObject(i)
            if (!quitada && Operacion.fromJson(o) == op) {
                quitada = true
                continue
            }
            nueva.put(o)
        }
        archivoCola.writeText(nueva.toString())
    }

    fun pendientes(): Int = leerCola().length()

    fun hayPendientesEn(coleccion: String): Boolean {
        val cola = leerCola()
        for (i in 0 until cola.length()) {
            if (Operacion.fromJson(cola.getJSONObject(i)).coleccion == coleccion) return true
        }
        return false
    }
}
