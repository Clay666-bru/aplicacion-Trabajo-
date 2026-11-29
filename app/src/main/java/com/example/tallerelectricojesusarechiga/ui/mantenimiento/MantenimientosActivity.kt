package com.example.tallerelectricojesusarechiga.ui.mantenimiento

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.EstadoMantenimiento
import com.example.tallerelectricojesusarechiga.data.model.Mantenimiento
import com.example.tallerelectricojesusarechiga.databinding.DialogMantenimientoHechoBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.ui.agenda.CitaFormActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.estado
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Calendar

/**
 * Mantenimiento preventivo: todos los equipos con servicio programado, ordenados
 * por fecha. Desde aquí se recuerda al cliente, se agenda la visita y se marca hecho.
 */
class MantenimientosActivity : ListaActivity<Mantenimiento>() {

    override val titulo = R.string.mant_titulo
    override val textoBoton = R.string.mant_nuevo

    private val permisoAvisos = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b.btnAccion.isVisible = true
        b.btnAccion.setText(R.string.mant_ruta)
        b.btnAccion.setIconResource(R.drawable.ic_place)
        b.btnAccion.setOnClickListener {
            val paradas = datos.filter { pasaFiltro(it, filtro) && it.activo && it.direccion.isNotBlank() }
                .map { listOf(it.direccion, it.zona).filter { s -> s.isNotBlank() }.joinToString(", ") }
                .distinct()
            Contacto.ruta(this, paradas)
        }
        // El recordatorio diario llega como notificación (Android 13+ pide permiso)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun filtros() = listOf(
        "atender" to getString(R.string.mant_filtro_atender),
        "vencidos" to getString(R.string.mant_filtro_vencidos),
        "30" to getString(R.string.mant_filtro_30),
        "todos" to getString(R.string.todos),
        "pausados" to getString(R.string.mant_filtro_pausados)
    ) + listOf("Minisplit", "Lavadora", "Secadora", "Refrigerador").map { "tipo:$it" to it }

    override suspend fun cargar() = Repositorio.mantenimientos()

    override fun pasaFiltro(item: Mantenimiento, filtro: String): Boolean {
        val e = item.estado()
        return when {
            filtro == "atender" -> e == EstadoMantenimiento.VENCIDO || e == EstadoMantenimiento.ESTA_SEMANA
            filtro == "vencidos" -> e == EstadoMantenimiento.VENCIDO
            filtro == "30" -> item.activo && item.diasRestantes() <= 30
            filtro == "pausados" -> !item.activo
            filtro.startsWith("tipo:") -> item.aparato.contains(filtro.removePrefix("tipo:"), true)
            else -> true
        }
    }

    override fun coincide(item: Mantenimiento, texto: String) =
        contiene(texto, item.clienteNombre, item.aparato, item.marca, item.modelo, item.ubicacion, item.zona, item.direccion, item.telefono)

    override fun resumen(visibles: List<Mantenimiento>): String? {
        if (visibles.isEmpty()) return null
        val estados = visibles.map { it.estado() }
        return getString(
            R.string.mant_resumen,
            estados.count { it == EstadoMantenimiento.VENCIDO },
            estados.count { it == EstadoMantenimiento.ESTA_SEMANA }
        )
    }

    override fun dibujar(item: Mantenimiento, v: ItemRegistroBinding) {
        val e = item.estado()
        v.icono.setImageResource(R.drawable.ic_build)
        v.txtTitulo.text = Plantillas.equipoConUbicacion(item)
        v.txtSubtitulo.text = listOf(item.clienteNombre, item.zona).filter { it.isNotBlank() }.joinToString(" · ")
        v.txtDetalle.text = listOf(
            Plantillas.textoFrecuencia(this, item.frecuenciaMeses),
            if (item.ultimo > 0) getString(R.string.mant_ultimo_fue, Formatos.fecha(item.ultimo)) else getString(R.string.mant_nunca)
        ).joinToString(" · ")
        v.txtEstado.estado(e.etiqueta, e.color)
        v.txtExtra.text = if (item.activo) Plantillas.cuando(this, item) else Formatos.fecha(item.proximo)
    }

    override fun abrir(item: Mantenimiento) {
        val lugar = listOf(item.direccion, item.zona).filter { it.isNotBlank() }.joinToString(", ")
        val acciones = buildList {
            if (item.telefono.isNotBlank()) add(R.string.mant_recordar to { recordar(item) })
            add(R.string.mant_agendar to { agendar(item) })
            add(R.string.mant_realizado to { realizado(item) })
            add(R.string.mant_historial to { historial(item) })
            if (item.telefono.isNotBlank()) add(R.string.llamar to { Contacto.llamar(this@MantenimientosActivity, item.telefono) })
            if (lugar.isNotBlank()) add(R.string.abrir_mapa to { Contacto.mapa(this@MantenimientosActivity, lugar) })
            add(R.string.editar to { editar(item) })
            add((if (item.activo) R.string.mant_pausar else R.string.mant_reanudar) to { pausar(item) })
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("${Plantillas.equipoConUbicacion(item)} · ${item.clienteNombre}")
            .setItems(acciones.map { getString(it.first) }.toTypedArray()) { _, i -> acciones[i].second() }
            .show()
    }

    /** Aviso al cliente: ya le toca su mantenimiento. */
    private fun recordar(m: Mantenimiento) {
        Contacto.whatsapp(
            this, m.telefono,
            getString(R.string.msg_mant_recordatorio, m.clienteNombre, Plantillas.equipoConUbicacion(m), Plantillas.resumenTareas(this, m))
        )
    }

    /** Abre la agenda con el cliente, la fecha programada y el motivo ya llenos. */
    private fun agendar(m: Mantenimiento) {
        val manana = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0)
        }.timeInMillis
        val fecha = if (m.diasRestantes() < 1) manana else m.proximo
        startActivity(
            Intent(this, CitaFormActivity::class.java)
                .putExtra(Extras.CLIENTE_ID, m.clienteId)
                .putExtra(Extras.FECHA, fecha)
                .putExtra(Extras.MOTIVO, getString(R.string.mant_cita_motivo, Plantillas.equipoConUbicacion(m)))
        )
    }

    private fun realizado(m: Mantenimiento) {
        val d = DialogMantenimientoHechoBinding.inflate(layoutInflater)
        d.txtPrecio.setText(Formatos.editable(m.precio))
        val siguiente = Mantenimiento.sumarMeses(System.currentTimeMillis(), m.frecuenciaMeses)
        d.txtSiguiente.text = getString(R.string.mant_hecho_siguiente, Formatos.fecha(siguiente))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.mant_hecho_titulo)
            .setView(d.root)
            .setPositiveButton(R.string.guardar) { _, _ ->
                val precio = d.txtPrecio.valor.takeIf { it.isNotEmpty() }?.let { Formatos.numero(it) } ?: m.precio
                m.marcarRealizado(System.currentTimeMillis(), d.txtNotas.valor, precio)
                lanzar {
                    avisoGuardado(Repositorio.guardarMantenimiento(m))
                    recargar()
                    if (m.telefono.isNotBlank()) ofrecerAgradecimiento(m)
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun ofrecerAgradecimiento(m: Mantenimiento) {
        val mensaje = getString(R.string.msg_mant_realizado, m.clienteNombre, Plantillas.equipoConUbicacion(m), Formatos.fecha(m.proximo))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.orden_avisar_titulo)
            .setMessage(mensaje)
            .setPositiveButton(R.string.whatsapp) { _, _ -> Contacto.whatsapp(this, m.telefono, mensaje) }
            .setNegativeButton(R.string.cerrar, null)
            .show()
    }

    private fun historial(m: Mantenimiento) {
        val texto = if (m.historial.isEmpty()) getString(R.string.mant_sin_historial)
        else m.historial.asReversed().joinToString("\n\n") { s ->
            listOf(
                Formatos.fecha(s.fecha) + if (s.precio > 0) " · ${Formatos.dinero(s.precio)}" else "",
                s.notas
            ).filter { it.isNotBlank() }.joinToString("\n")
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(Plantillas.equipoConUbicacion(m))
            .setMessage(texto)
            .setPositiveButton(R.string.cerrar, null)
            .show()
    }

    private fun pausar(m: Mantenimiento) {
        m.activo = !m.activo
        lanzar {
            avisoGuardado(Repositorio.guardarMantenimiento(m))
            recargar()
        }
    }

    private fun editar(m: Mantenimiento) {
        startActivity(Intent(this, MantenimientoFormActivity::class.java).putExtra(Extras.ID, m.id))
    }

    override fun nuevo() {
        startActivity(Intent(this, MantenimientoFormActivity::class.java))
    }
}
