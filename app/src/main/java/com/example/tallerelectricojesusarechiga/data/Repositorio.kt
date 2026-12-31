package com.example.tallerelectricojesusarechiga.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.local.AlmacenOffline
import com.example.tallerelectricojesusarechiga.data.local.Operacion
import com.example.tallerelectricojesusarechiga.data.model.Cita
import com.example.tallerelectricojesusarechiga.data.model.Cliente
import com.example.tallerelectricojesusarechiga.data.model.Cotizacion
import com.example.tallerelectricojesusarechiga.data.model.Evidencia
import com.example.tallerelectricojesusarechiga.data.model.Firma
import com.example.tallerelectricojesusarechiga.data.model.Mantenimiento
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.data.model.Pago
import com.example.tallerelectricojesusarechiga.data.model.Refaccion
import com.example.tallerelectricojesusarechiga.data.remote.FirebaseRest
import com.example.tallerelectricojesusarechiga.data.remote.PermisoDenegadoException
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.data.sync.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class EstadoConexion { EN_LINEA, SIN_RED, SIN_PERMISO }

/**
 * Punto único de acceso a los datos. Escribe primero en el teléfono (modo sin conexión)
 * y luego intenta subir a Firebase; si no hay señal, deja el cambio en cola y
 * WorkManager lo sube cuando vuelva la conexión.
 */
object Repositorio {

    const val CLIENTES = "clientes"
    const val ORDENES = "ordenes"
    const val CITAS = "citas"
    const val REFACCIONES = "refacciones"
    const val COTIZACIONES = "cotizaciones"
    const val PAGOS = "pagos"
    const val EVIDENCIAS = "evidencias"
    const val FIRMAS = "firmas"
    const val MANTENIMIENTOS = "mantenimientos"

    lateinit var url: String
        private set
    lateinit var nodo: String
        private set
    private lateinit var app: Context
    private lateinit var rest: FirebaseRest
    private lateinit var local: AlmacenOffline
    private val mutexSync = Mutex()

    @Volatile
    var conexion: EstadoConexion = EstadoConexion.EN_LINEA
        private set

    fun init(context: Context) {
        app = context.applicationContext
        url = app.getString(R.string.firebase_url)
        nodo = app.getString(R.string.firebase_nodo)
        rest = FirebaseRest(url, nodo, Sesion::token)
        local = AlmacenOffline(app)
    }

    fun pendientes(): Int = local.pendientes()

    /** Cambios que Firebase no aceptó y siguen guardados en el teléfono. */
    fun rechazados(): Int = local.rechazados()

    fun reintentarRechazados() = local.reintentarRechazados()

    /** Borra copias, cola, fotos temporales y recibos de este teléfono. */
    fun borrarDatosLocales() {
        local.borrarTodo()
        app.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    private fun hayRed(): Boolean {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registrarError(e: Exception) {
        conexion = if (e is PermisoDenegadoException) EstadoConexion.SIN_PERMISO else EstadoConexion.SIN_RED
    }

    // ---------------- Sincronización ----------------

    /** Sube la cola de cambios pendientes. Devuelve true si quedó vacía. */
    suspend fun sincronizar(): Boolean = withContext(Dispatchers.IO) {
        if (!Sesion.activa) return@withContext false
        if (!hayRed()) {
            conexion = EstadoConexion.SIN_RED
            return@withContext local.pendientes() == 0
        }
        mutexSync.withLock {
            while (true) {
                val op = local.primera() ?: break
                try {
                    if (op.metodo == Operacion.DELETE) rest.borrar(op.ruta)
                    else rest.escribir(op.ruta, op.cuerpo ?: "{}")
                    local.quitar(op)
                } catch (e: PermisoDenegadoException) {
                    if (Sesion.comprobar() == Sesion.Acceso.AUTORIZADO) {
                        // La cuenta está bien: lo que no se aceptó fue este registro en particular
                        local.apartar(op)
                        continue
                    }
                    registrarError(e)
                    return@withLock false
                } catch (e: Exception) {
                    registrarError(e)
                    return@withLock false
                }
            }
            conexion = EstadoConexion.EN_LINEA
            true
        }
    }

    /**
     * Lee una colección. Primero sube lo pendiente; si todo está al día descarga
     * de Firebase y actualiza la copia local. Si no hay señal devuelve la copia local.
     */
    suspend fun leer(coleccion: String): JSONObject = withContext(Dispatchers.IO) {
        sincronizar()
        if (Sesion.activa && hayRed() && !local.hayPendientesEn(coleccion)) {
            try {
                val remoto = rest.leer(coleccion)
                // Si cerraron la sesión mientras bajaba, no se vuelve a dejar nada en el teléfono
                if (!Sesion.activa) return@withContext JSONObject()
                local.guardarColeccion(coleccion, remoto)
                conexion = EstadoConexion.EN_LINEA
                return@withContext remoto
            } catch (e: Exception) {
                registrarError(e)
            }
        }
        local.leerColeccion(coleccion)
    }

    /** Copia local sin tocar la red (para pantallas que necesitan respuesta inmediata). */
    fun leerLocal(coleccion: String): JSONObject = local.leerColeccion(coleccion)

    /** Guarda en el teléfono y trata de subir. Devuelve true si ya quedó en Firebase. */
    suspend fun guardar(ruta: String, json: JSONObject): Boolean =
        aplicar(Operacion(Operacion.PUT, ruta, json.toString()))

    suspend fun borrar(ruta: String): Boolean = aplicar(Operacion(Operacion.DELETE, ruta, null))

    private suspend fun aplicar(op: Operacion): Boolean = withContext(Dispatchers.IO) {
        local.aplicar(op)
        local.encolar(op)
        val ok = sincronizar()
        if (!ok) SyncWorker.programar(app)
        ok
    }

    private inline fun <T> JSONObject.mapear(f: (String, JSONObject) -> T): List<T> {
        val lista = ArrayList<T>()
        val claves = keys()
        while (claves.hasNext()) {
            val k = claves.next()
            optJSONObject(k)?.let { obj -> lista.add(f(k, obj)) }
        }
        return lista
    }

    // ---------------- Clientes ----------------

    suspend fun clientes(): List<Cliente> =
        leer(CLIENTES).mapear(Cliente::fromJson).sortedBy { it.nombre.lowercase() }

    suspend fun cliente(id: String): Cliente? =
        leer(CLIENTES).optJSONObject(id)?.let { Cliente.fromJson(id, it) }

    suspend fun guardarCliente(c: Cliente): Boolean {
        if (c.id.isEmpty()) c.id = Ids.nuevo()
        return guardar("$CLIENTES/${c.id}", c.toJson())
    }

    suspend fun borrarCliente(id: String) = borrar("$CLIENTES/$id")

    // ---------------- Órdenes ----------------

    suspend fun ordenes(): List<Orden> =
        leer(ORDENES).mapear(Orden::fromJson).sortedByDescending { it.fechaIngreso }

    suspend fun orden(id: String): Orden? =
        leer(ORDENES).optJSONObject(id)?.let { Orden.fromJson(id, it) }

    suspend fun guardarOrden(o: Orden): Boolean {
        if (o.id.isEmpty()) o.id = Ids.nuevo()
        if (o.folio.isEmpty()) o.folio = Ids.folio("TA")
        return guardar("$ORDENES/${o.id}", o.toJson())
    }

    suspend fun borrarOrden(id: String) {
        borrar("$EVIDENCIAS/$id")
        borrar("$FIRMAS/$id")
        borrar("$ORDENES/$id")
    }

    // ---------------- Evidencias y firma ----------------

    suspend fun evidencias(ordenId: String): List<Evidencia> =
        leer("$EVIDENCIAS/$ordenId").mapear(Evidencia::fromJson).sortedBy { it.fecha }

    suspend fun guardarEvidencia(ordenId: String, e: Evidencia): Boolean {
        if (e.id.isEmpty()) e.id = Ids.nuevo()
        return guardar("$EVIDENCIAS/$ordenId/${e.id}", e.toJson())
    }

    suspend fun borrarEvidencia(ordenId: String, id: String) = borrar("$EVIDENCIAS/$ordenId/$id")

    suspend fun firma(ordenId: String): Firma? =
        leer(FIRMAS).optJSONObject(ordenId)?.let { Firma.fromJson(ordenId, it) }

    suspend fun guardarFirma(f: Firma): Boolean = guardar("$FIRMAS/${f.ordenId}", f.toJson())

    // ---------------- Citas ----------------

    suspend fun citas(): List<Cita> = leer(CITAS).mapear(Cita::fromJson).sortedBy { it.fecha }

    suspend fun cita(id: String): Cita? = leer(CITAS).optJSONObject(id)?.let { Cita.fromJson(id, it) }

    suspend fun guardarCita(c: Cita): Boolean {
        if (c.id.isEmpty()) c.id = Ids.nuevo()
        return guardar("$CITAS/${c.id}", c.toJson())
    }

    suspend fun borrarCita(id: String) = borrar("$CITAS/$id")

    // ---------------- Inventario ----------------

    suspend fun refacciones(): List<Refaccion> =
        leer(REFACCIONES).mapear(Refaccion::fromJson).sortedBy { it.nombre.lowercase() }

    suspend fun refaccion(id: String): Refaccion? =
        leer(REFACCIONES).optJSONObject(id)?.let { Refaccion.fromJson(id, it) }

    suspend fun guardarRefaccion(r: Refaccion): Boolean {
        if (r.id.isEmpty()) r.id = Ids.nuevo()
        return guardar("$REFACCIONES/${r.id}", r.toJson())
    }

    suspend fun borrarRefaccion(id: String) = borrar("$REFACCIONES/$id")

    // ---------------- Cotizaciones ----------------

    suspend fun cotizaciones(): List<Cotizacion> =
        leer(COTIZACIONES).mapear(Cotizacion::fromJson).sortedByDescending { it.fecha }

    suspend fun cotizacion(id: String): Cotizacion? =
        leer(COTIZACIONES).optJSONObject(id)?.let { Cotizacion.fromJson(id, it) }

    suspend fun guardarCotizacion(c: Cotizacion): Boolean {
        if (c.id.isEmpty()) c.id = Ids.nuevo()
        if (c.folio.isEmpty()) c.folio = Ids.folio("COT")
        return guardar("$COTIZACIONES/${c.id}", c.toJson())
    }

    suspend fun borrarCotizacion(id: String) = borrar("$COTIZACIONES/$id")

    /** Descuenta del inventario las refacciones de una cotización aprobada. */
    suspend fun descontarInventario(c: Cotizacion, deUnidadMovil: Boolean) {
        val refs = refacciones().associateBy { it.id }
        c.items.filter { it.refaccionId.isNotEmpty() }.forEach { item ->
            val r = refs[item.refaccionId] ?: return@forEach
            if (deUnidadMovil) r.stockMovil = (r.stockMovil - item.cantidad).coerceAtLeast(0)
            else r.stockTaller = (r.stockTaller - item.cantidad).coerceAtLeast(0)
            guardarRefaccion(r)
        }
        c.inventarioDescontado = true
        guardarCotizacion(c)
    }

    // ---------------- Pagos ----------------

    suspend fun pagos(): List<Pago> = leer(PAGOS).mapear(Pago::fromJson).sortedByDescending { it.fecha }

    suspend fun pago(id: String): Pago? = leer(PAGOS).optJSONObject(id)?.let { Pago.fromJson(id, it) }

    suspend fun guardarPago(p: Pago): Boolean {
        if (p.id.isEmpty()) p.id = Ids.nuevo()
        if (p.folio.isEmpty()) p.folio = Ids.folio("REC")
        return guardar("$PAGOS/${p.id}", p.toJson())
    }

    suspend fun borrarPago(id: String) = borrar("$PAGOS/$id")

    // ---------------- Mantenimiento preventivo ----------------

    suspend fun mantenimientos(): List<Mantenimiento> =
        leer(MANTENIMIENTOS).mapear(Mantenimiento::fromJson).sortedBy { it.proximo }

    /** Lo que ya está en el teléfono, sin red (para el recordatorio diario si no hay señal). */
    fun mantenimientosLocales(): List<Mantenimiento> =
        leerLocal(MANTENIMIENTOS).mapear(Mantenimiento::fromJson).sortedBy { it.proximo }

    suspend fun mantenimiento(id: String): Mantenimiento? =
        leer(MANTENIMIENTOS).optJSONObject(id)?.let { Mantenimiento.fromJson(id, it) }

    suspend fun guardarMantenimiento(m: Mantenimiento): Boolean {
        if (m.id.isEmpty()) m.id = Ids.nuevo()
        return guardar("$MANTENIMIENTOS/${m.id}", m.toJson())
    }

    suspend fun borrarMantenimiento(id: String) = borrar("$MANTENIMIENTOS/$id")
}
