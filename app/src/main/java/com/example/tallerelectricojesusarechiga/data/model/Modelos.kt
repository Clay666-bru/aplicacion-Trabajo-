package com.example.tallerelectricojesusarechiga.data.model

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.example.tallerelectricojesusarechiga.R
import org.json.JSONArray
import org.json.JSONObject

/*
 * Modelos del taller. Cada uno sabe convertirse a JSON (para la API REST de Firebase)
 * y leerse desde JSON. Estructura en Firebase:
 *
 *   /taller/clientes/{id}
 *   /taller/ordenes/{id}
 *   /taller/citas/{id}
 *   /taller/refacciones/{id}
 *   /taller/cotizaciones/{id}
 *   /taller/pagos/{id}
 *   /taller/evidencias/{ordenId}/{id}   (fotos en base64, se cargan sólo en el detalle)
 *   /taller/firmas/{ordenId}
 *   /taller/mantenimientos/{id}
 */

private const val DIA_MS = 24L * 60 * 60 * 1000

// ---------------- Estados ----------------

enum class EstadoOrden(val clave: String, @StringRes val etiqueta: Int, @ColorRes val color: Int) {
    RECIBIDO("recibido", R.string.estado_recibido, R.color.estado_recibido),
    DIAGNOSTICO("diagnostico", R.string.estado_diagnostico, R.color.estado_diagnostico),
    ESPERANDO_REFACCION("esperando_refaccion", R.string.estado_esperando, R.color.estado_esperando),
    REPARACION("reparacion", R.string.estado_reparacion, R.color.estado_reparacion),
    LISTO("listo", R.string.estado_listo, R.color.estado_listo),
    ENTREGADO("entregado", R.string.estado_entregado, R.color.estado_entregado);

    /** El paso normal que sigue en la reparación, o null si ya se entregó. */
    val siguiente: EstadoOrden?
        get() = when (this) {
            RECIBIDO -> DIAGNOSTICO
            DIAGNOSTICO, ESPERANDO_REFACCION -> REPARACION
            REPARACION -> LISTO
            LISTO -> ENTREGADO
            ENTREGADO -> null
        }

    companion object {
        fun de(clave: String) = entries.firstOrNull { it.clave == clave } ?: RECIBIDO
    }
}

enum class EstadoCita(val clave: String, @StringRes val etiqueta: Int, @ColorRes val color: Int) {
    PROGRAMADA("programada", R.string.cita_estado_programada, R.color.estado_recibido),
    CONFIRMADA("confirmada", R.string.cita_estado_confirmada, R.color.estado_diagnostico),
    EN_CAMINO("en_camino", R.string.cita_estado_en_camino, R.color.estado_reparacion),
    COMPLETADA("completada", R.string.cita_estado_completada, R.color.estado_listo),
    CANCELADA("cancelada", R.string.cita_estado_cancelada, R.color.estado_cancelado);

    val pendiente get() = this == PROGRAMADA || this == CONFIRMADA || this == EN_CAMINO

    companion object {
        fun de(clave: String) = entries.firstOrNull { it.clave == clave } ?: PROGRAMADA
    }
}

enum class EstadoCotizacion(val clave: String, @StringRes val etiqueta: Int, @ColorRes val color: Int) {
    PENDIENTE("pendiente", R.string.cotizacion_estado_pendiente, R.color.estado_esperando),
    APROBADA("aprobada", R.string.cotizacion_estado_aprobada, R.color.estado_listo),
    RECHAZADA("rechazada", R.string.cotizacion_estado_rechazada, R.color.estado_cancelado);

    companion object {
        fun de(clave: String) = entries.firstOrNull { it.clave == clave } ?: PENDIENTE
    }
}

// ---------------- Cliente ----------------

data class Cliente(
    var id: String = "",
    var nombre: String = "",
    var telefono: String = "",
    var email: String = "",
    var direccion: String = "",
    var zona: String = "",
    var notas: String = "",
    var fechaAlta: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("nombre", nombre).put("telefono", telefono).put("email", email)
        .put("direccion", direccion).put("zona", zona).put("notas", notas)
        .put("fechaAlta", fechaAlta)

    companion object {
        fun fromJson(id: String, o: JSONObject) = Cliente(
            id, o.optString("nombre"), o.optString("telefono"), o.optString("email"),
            o.optString("direccion"), o.optString("zona"), o.optString("notas"),
            o.optLong("fechaAlta")
        )
    }
}

// ---------------- Orden de trabajo ----------------

data class CambioEstado(val estado: String, val fecha: Long)

data class Orden(
    var id: String = "",
    var folio: String = "",
    var clienteId: String = "",
    var clienteNombre: String = "",
    var clienteTelefono: String = "",
    var aparato: String = "",
    var marca: String = "",
    var modelo: String = "",
    var serie: String = "",
    var falla: String = "",
    var domicilio: Boolean = false,
    var direccion: String = "",
    var estado: String = EstadoOrden.RECIBIDO.clave,
    var diagnostico: String = "",
    var notasTecnicas: String = "",
    var garantiaDias: Int = 90,
    var fechaIngreso: Long = System.currentTimeMillis(),
    var fechaEntrega: Long = 0,
    var firmada: Boolean = false,
    var historial: MutableList<CambioEstado> = mutableListOf()
) {
    val estadoEnum get() = EstadoOrden.de(estado)
    val activa get() = estadoEnum != EstadoOrden.ENTREGADO
    val equipo get() = listOf(aparato, marca, modelo).filter { it.isNotBlank() }.joinToString(" ")
    val venceGarantia get() = if (fechaEntrega > 0) fechaEntrega + garantiaDias * DIA_MS else 0L
    val garantiaVigente get() = fechaEntrega > 0 && System.currentTimeMillis() <= venceGarantia

    /** Cambia el estado y deja rastro en el historial. */
    fun cambiarEstado(nuevo: EstadoOrden) {
        if (nuevo.clave == estado && historial.isNotEmpty()) return
        estado = nuevo.clave
        historial.add(CambioEstado(nuevo.clave, System.currentTimeMillis()))
        if (nuevo == EstadoOrden.ENTREGADO && fechaEntrega == 0L) fechaEntrega = System.currentTimeMillis()
        if (nuevo != EstadoOrden.ENTREGADO) fechaEntrega = 0
    }

    fun toJson(): JSONObject {
        val h = JSONArray()
        historial.forEach { h.put(JSONObject().put("estado", it.estado).put("fecha", it.fecha)) }
        return JSONObject()
            .put("folio", folio).put("clienteId", clienteId).put("clienteNombre", clienteNombre)
            .put("clienteTelefono", clienteTelefono).put("aparato", aparato).put("marca", marca)
            .put("modelo", modelo).put("serie", serie).put("falla", falla)
            .put("domicilio", domicilio).put("direccion", direccion).put("estado", estado)
            .put("diagnostico", diagnostico).put("notasTecnicas", notasTecnicas)
            .put("garantiaDias", garantiaDias).put("fechaIngreso", fechaIngreso)
            .put("fechaEntrega", fechaEntrega).put("firmada", firmada).put("historial", h)
    }

    companion object {
        fun fromJson(id: String, o: JSONObject): Orden {
            val h = mutableListOf<CambioEstado>()
            o.optJSONArray("historial")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    h.add(CambioEstado(c.optString("estado"), c.optLong("fecha")))
                }
            }
            return Orden(
                id, o.optString("folio"), o.optString("clienteId"), o.optString("clienteNombre"),
                o.optString("clienteTelefono"), o.optString("aparato"), o.optString("marca"),
                o.optString("modelo"), o.optString("serie"), o.optString("falla"),
                o.optBoolean("domicilio"), o.optString("direccion"),
                o.optString("estado", EstadoOrden.RECIBIDO.clave), o.optString("diagnostico"),
                o.optString("notasTecnicas"), o.optInt("garantiaDias", 90),
                o.optLong("fechaIngreso"), o.optLong("fechaEntrega"), o.optBoolean("firmada"), h
            )
        }
    }
}

// ---------------- Cita (agenda) ----------------

data class Cita(
    var id: String = "",
    var clienteId: String = "",
    var clienteNombre: String = "",
    var telefono: String = "",
    var direccion: String = "",
    var zona: String = "",
    var fecha: Long = System.currentTimeMillis(),
    var ordenId: String = "",
    var motivo: String = "",
    var estado: String = EstadoCita.PROGRAMADA.clave
) {
    val estadoEnum get() = EstadoCita.de(estado)

    fun toJson(): JSONObject = JSONObject()
        .put("clienteId", clienteId).put("clienteNombre", clienteNombre).put("telefono", telefono)
        .put("direccion", direccion).put("zona", zona).put("fecha", fecha)
        .put("ordenId", ordenId).put("motivo", motivo).put("estado", estado)

    companion object {
        fun fromJson(id: String, o: JSONObject) = Cita(
            id, o.optString("clienteId"), o.optString("clienteNombre"), o.optString("telefono"),
            o.optString("direccion"), o.optString("zona"), o.optLong("fecha"),
            o.optString("ordenId"), o.optString("motivo"), o.optString("estado", EstadoCita.PROGRAMADA.clave)
        )
    }
}

// ---------------- Refacción (inventario) ----------------

data class Refaccion(
    var id: String = "",
    var nombre: String = "",
    var codigo: String = "",
    var compatible: String = "",
    var stockTaller: Int = 0,
    var stockMovil: Int = 0,
    var minimo: Int = 1,
    var costo: Double = 0.0,
    var precio: Double = 0.0
) {
    val total get() = stockTaller + stockMovil
    val porPedir get() = total <= minimo
    val unidadVacia get() = stockMovil == 0 && stockTaller > 0

    fun toJson(): JSONObject = JSONObject()
        .put("nombre", nombre).put("codigo", codigo).put("compatible", compatible)
        .put("stockTaller", stockTaller).put("stockMovil", stockMovil).put("minimo", minimo)
        .put("costo", costo).put("precio", precio)

    companion object {
        fun fromJson(id: String, o: JSONObject) = Refaccion(
            id, o.optString("nombre"), o.optString("codigo"), o.optString("compatible"),
            o.optInt("stockTaller"), o.optInt("stockMovil"), o.optInt("minimo", 1),
            o.optDouble("costo", 0.0), o.optDouble("precio", 0.0)
        )
    }
}

// ---------------- Cotización ----------------

data class ItemCotizacion(
    var refaccionId: String = "",
    var descripcion: String = "",
    var cantidad: Int = 1,
    var precio: Double = 0.0
) {
    val importe get() = cantidad * precio
}

data class Cotizacion(
    var id: String = "",
    var folio: String = "",
    var ordenId: String = "",
    var ordenFolio: String = "",
    var equipo: String = "",
    var clienteNombre: String = "",
    var telefono: String = "",
    var manoObra: Double = 0.0,
    var items: MutableList<ItemCotizacion> = mutableListOf(),
    var iva: Boolean = false,
    var estado: String = EstadoCotizacion.PENDIENTE.clave,
    var fecha: Long = System.currentTimeMillis(),
    var notas: String = "",
    var inventarioDescontado: Boolean = false
) {
    val estadoEnum get() = EstadoCotizacion.de(estado)
    val subtotal get() = manoObra + items.sumOf { it.importe }
    val montoIva get() = if (iva) subtotal * 0.16 else 0.0
    val total get() = subtotal + montoIva

    fun toJson(): JSONObject {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject().put("refaccionId", it.refaccionId).put("descripcion", it.descripcion)
                    .put("cantidad", it.cantidad).put("precio", it.precio)
            )
        }
        return JSONObject()
            .put("folio", folio).put("ordenId", ordenId).put("ordenFolio", ordenFolio)
            .put("equipo", equipo).put("clienteNombre", clienteNombre).put("telefono", telefono)
            .put("manoObra", manoObra).put("items", arr).put("iva", iva).put("estado", estado)
            .put("fecha", fecha).put("notas", notas).put("inventarioDescontado", inventarioDescontado)
            .put("total", total)
    }

    companion object {
        fun fromJson(id: String, o: JSONObject): Cotizacion {
            val items = mutableListOf<ItemCotizacion>()
            o.optJSONArray("items")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val it = arr.optJSONObject(i) ?: continue
                    items.add(
                        ItemCotizacion(
                            it.optString("refaccionId"), it.optString("descripcion"),
                            it.optInt("cantidad", 1), it.optDouble("precio", 0.0)
                        )
                    )
                }
            }
            return Cotizacion(
                id, o.optString("folio"), o.optString("ordenId"), o.optString("ordenFolio"),
                o.optString("equipo"), o.optString("clienteNombre"), o.optString("telefono"),
                o.optDouble("manoObra", 0.0), items, o.optBoolean("iva"),
                o.optString("estado", EstadoCotizacion.PENDIENTE.clave), o.optLong("fecha"),
                o.optString("notas"), o.optBoolean("inventarioDescontado")
            )
        }
    }
}

// ---------------- Pago ----------------

data class Pago(
    var id: String = "",
    var folio: String = "",
    var ordenId: String = "",
    var ordenFolio: String = "",
    var clienteNombre: String = "",
    var telefono: String = "",
    var concepto: String = "",
    var monto: Double = 0.0,
    var metodo: String = "",
    var referencia: String = "",
    var fecha: Long = System.currentTimeMillis(),
    var factura: Boolean = false,
    var rfc: String = ""
) {
    fun toJson(): JSONObject = JSONObject()
        .put("folio", folio).put("ordenId", ordenId).put("ordenFolio", ordenFolio)
        .put("clienteNombre", clienteNombre).put("telefono", telefono).put("concepto", concepto)
        .put("monto", monto).put("metodo", metodo).put("referencia", referencia)
        .put("fecha", fecha).put("factura", factura).put("rfc", rfc)

    companion object {
        fun fromJson(id: String, o: JSONObject) = Pago(
            id, o.optString("folio"), o.optString("ordenId"), o.optString("ordenFolio"),
            o.optString("clienteNombre"), o.optString("telefono"), o.optString("concepto"),
            o.optDouble("monto", 0.0), o.optString("metodo"), o.optString("referencia"),
            o.optLong("fecha"), o.optBoolean("factura"), o.optString("rfc")
        )
    }
}

// ---------------- Evidencia y firma ----------------

data class Evidencia(
    var id: String = "",
    var tipo: String = TIPO_ANTES,
    var imagen: String = "",
    var nota: String = "",
    var fecha: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("tipo", tipo).put("imagen", imagen).put("nota", nota).put("fecha", fecha)

    companion object {
        const val TIPO_ANTES = "antes"
        const val TIPO_DESPUES = "despues"
        fun fromJson(id: String, o: JSONObject) = Evidencia(
            id, o.optString("tipo", TIPO_ANTES), o.optString("imagen"), o.optString("nota"), o.optLong("fecha")
        )
    }
}

data class Firma(
    var ordenId: String = "",
    var imagen: String = "",
    var nombre: String = "",
    var fecha: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().put("imagen", imagen).put("nombre", nombre).put("fecha", fecha)

    companion object {
        fun fromJson(id: String, o: JSONObject) =
            Firma(id, o.optString("imagen"), o.optString("nombre"), o.optLong("fecha"))
    }
}

// ---------------- Mantenimiento preventivo ----------------

/** Cómo va un equipo respecto a su próximo mantenimiento (se calcula, no se guarda). */
enum class EstadoMantenimiento(@StringRes val etiqueta: Int, @ColorRes val color: Int) {
    VENCIDO(R.string.mant_estado_vencido, R.color.estado_cancelado),
    ESTA_SEMANA(R.string.mant_estado_semana, R.color.estado_esperando),
    PROXIMO(R.string.mant_estado_proximo, R.color.estado_diagnostico),
    AL_CORRIENTE(R.string.mant_estado_corriente, R.color.estado_listo),
    PAUSADO(R.string.mant_estado_pausado, R.color.estado_recibido)
}

data class ServicioRealizado(val fecha: Long, val notas: String, val precio: Double)

/**
 * Plan de mantenimiento preventivo de un equipo (minisplit, lavadora, secadora…):
 * cada cuánto se le da servicio, cuándo fue el último y cuándo toca el siguiente.
 *
 *   /taller/mantenimientos/{id}
 */
data class Mantenimiento(
    var id: String = "",
    var clienteId: String = "",
    var clienteNombre: String = "",
    var telefono: String = "",
    var direccion: String = "",
    var zona: String = "",
    var aparato: String = "",
    var marca: String = "",
    var modelo: String = "",
    var serie: String = "",
    var ubicacion: String = "",
    var frecuenciaMeses: Int = 6,
    var ultimo: Long = 0,
    var proximo: Long = System.currentTimeMillis(),
    var tareas: String = "",
    var precio: Double = 0.0,
    var notas: String = "",
    var activo: Boolean = true,
    var ordenId: String = "",
    var historial: MutableList<ServicioRealizado> = mutableListOf()
) {
    val equipo get() = listOf(aparato, marca, modelo).filter { it.isNotBlank() }.joinToString(" ")

    /** Días que faltan (negativo = ya se pasó). Se cuenta por fecha, sin importar la hora. */
    fun diasRestantes(ahora: Long = System.currentTimeMillis()): Int {
        val hoy = inicioDelDia(ahora)
        return Math.floorDiv(inicioDelDia(proximo) - hoy + DIA_MS / 2, DIA_MS).toInt()
    }

    fun estado(ahora: Long = System.currentTimeMillis()): EstadoMantenimiento {
        if (!activo) return EstadoMantenimiento.PAUSADO
        val d = diasRestantes(ahora)
        return when {
            d < 0 -> EstadoMantenimiento.VENCIDO
            d <= 7 -> EstadoMantenimiento.ESTA_SEMANA
            d <= 30 -> EstadoMantenimiento.PROXIMO
            else -> EstadoMantenimiento.AL_CORRIENTE
        }
    }

    /** Registra el servicio hecho y programa el siguiente según la frecuencia. */
    fun marcarRealizado(fecha: Long, notas: String, precio: Double) {
        historial.add(ServicioRealizado(fecha, notas, precio))
        ultimo = fecha
        proximo = sumarMeses(fecha, frecuenciaMeses)
        activo = true
    }

    fun toJson(): JSONObject {
        val h = JSONArray()
        historial.forEach { h.put(JSONObject().put("fecha", it.fecha).put("notas", it.notas).put("precio", it.precio)) }
        return JSONObject()
            .put("clienteId", clienteId).put("clienteNombre", clienteNombre).put("telefono", telefono)
            .put("direccion", direccion).put("zona", zona).put("aparato", aparato).put("marca", marca)
            .put("modelo", modelo).put("serie", serie).put("ubicacion", ubicacion)
            .put("frecuenciaMeses", frecuenciaMeses).put("ultimo", ultimo).put("proximo", proximo)
            .put("tareas", tareas).put("precio", precio).put("notas", notas).put("activo", activo)
            .put("ordenId", ordenId).put("historial", h)
    }

    companion object {
        fun sumarMeses(desde: Long, meses: Int): Long =
            java.util.Calendar.getInstance().apply { timeInMillis = desde; add(java.util.Calendar.MONTH, meses) }.timeInMillis

        private fun inicioDelDia(ms: Long): Long = java.util.Calendar.getInstance().apply {
            timeInMillis = ms
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun fromJson(id: String, o: JSONObject): Mantenimiento {
            val h = mutableListOf<ServicioRealizado>()
            o.optJSONArray("historial")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    h.add(ServicioRealizado(s.optLong("fecha"), s.optString("notas"), s.optDouble("precio", 0.0)))
                }
            }
            return Mantenimiento(
                id, o.optString("clienteId"), o.optString("clienteNombre"), o.optString("telefono"),
                o.optString("direccion"), o.optString("zona"), o.optString("aparato"), o.optString("marca"),
                o.optString("modelo"), o.optString("serie"), o.optString("ubicacion"),
                o.optInt("frecuenciaMeses", 6), o.optLong("ultimo"), o.optLong("proximo"),
                o.optString("tareas"), o.optDouble("precio", 0.0), o.optString("notas"),
                o.optBoolean("activo", true), o.optString("ordenId"), h
            )
        }
    }
}
