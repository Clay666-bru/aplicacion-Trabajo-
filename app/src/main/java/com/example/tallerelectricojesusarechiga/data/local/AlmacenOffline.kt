package com.example.tallerelectricojesusarechiga.data.local

import android.content.Context
import androidx.core.util.AtomicFile
import com.example.tallerelectricojesusarechiga.data.seguridad.Cifrado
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
 * envía la cola en orden. Todos los archivos se guardan cifrados con [Cifrado].
 */
class AlmacenOffline(context: Context) {

    private val dir = File(context.filesDir, "offline").apply { mkdirs() }
    private val archivoCola = File(dir, "_cola.json")
    private val archivoRechazados = File(dir, "_rechazados.json")
    private val lock = Any()

    init {
        cifrarArchivosViejos()
    }

    /** Las versiones anteriores guardaban en claro: se cifra lo que haya sin perder nada. */
    private fun cifrarArchivosViejos() {
        File(dir, "config.json").delete()  // copia de la huella del PIN compartido, ya no se usa
        dir.listFiles().orEmpty().filter { it.isFile }.forEach { f ->
            val bytes = f.readBytes()
            if (!Cifrado.estaCifrado(bytes)) escribir(f, String(bytes, Charsets.UTF_8))
        }
    }

    private fun leer(f: File): String = Cifrado.descifrar(AtomicFile(f).readFully())

    private fun escribir(f: File, texto: String) {
        val archivo = AtomicFile(f)
        val salida = archivo.startWrite()
        try {
            salida.write(Cifrado.cifrar(texto))
            archivo.finishWrite(salida)
        } catch (e: Exception) {
            archivo.failWrite(salida)
            throw e
        }
    }

    /** Borra del teléfono todos los datos del taller. */
    fun borrarTodo(): Unit = synchronized(lock) { dir.listFiles()?.forEach { it.delete() } }

    private fun archivo(coleccion: String) = File(dir, coleccion.replace('/', '_') + ".json")

    fun leerColeccion(coleccion: String): JSONObject {
        synchronized(lock) {
            val f = archivo(coleccion)
            if (!f.exists()) return JSONObject()
            return try {
                JSONObject(leer(f))
            } catch (_: Exception) {
                JSONObject()
            }
        }
    }

    fun guardarColeccion(coleccion: String, datos: JSONObject) {
        synchronized(lock) { escribir(archivo(coleccion), datos.toString()) }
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

    private fun leerCola(archivo: File = archivoCola): JSONArray {
        synchronized(lock) {
            if (!archivo.exists()) return JSONArray()
            return try {
                JSONArray(leer(archivo))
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
        escribir(archivoCola, nueva.toString())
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
        escribir(archivoCola, nueva.toString())
    }

    fun pendientes(): Int = leerCola().length()

    /** Firebase no aceptó este cambio: se aparta para que no detenga a los demás. */
    fun apartar(op: Operacion): Unit = synchronized(lock) {
        escribir(archivoRechazados, leerCola(archivoRechazados).put(op.toJson()).toString())
        quitar(op)
    }

    fun rechazados(): Int = leerCola(archivoRechazados).length()

    /** Vuelve a poner en la cola lo rechazado (al sincronizar a mano). */
    fun reintentarRechazados(): Unit = synchronized(lock) {
        val apartados = leerCola(archivoRechazados)
        val rutasEnCola = leerCola().let { c -> (0 until c.length()).map { c.getJSONObject(it).getString("ruta") } }
        for (i in 0 until apartados.length()) {
            val op = Operacion.fromJson(apartados.getJSONObject(i))
            // Si ya hay un cambio más nuevo del mismo registro, ése es el bueno
            if (op.ruta !in rutasEnCola) encolar(op)
        }
        archivoRechazados.delete()
    }

    fun hayPendientesEn(coleccion: String): Boolean {
        val cola = leerCola()
        for (i in 0 until cola.length()) {
            if (Operacion.fromJson(cola.getJSONObject(i)).coleccion == coleccion) return true
        }
        return false
    }
}
