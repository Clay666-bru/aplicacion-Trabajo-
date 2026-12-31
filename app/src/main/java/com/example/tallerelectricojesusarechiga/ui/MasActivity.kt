package com.example.tallerelectricojesusarechiga.ui

import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.biometric.BiometricManager
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.seguridad.Candado
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.databinding.ActivityMasBinding
import com.example.tallerelectricojesusarechiga.databinding.DialogCambiarPinBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemOpcionBinding
import com.example.tallerelectricojesusarechiga.ui.acceso.PinActivity
import com.example.tallerelectricojesusarechiga.ui.acceso.textoDe
import com.example.tallerelectricojesusarechiga.ui.acerca.AcercaActivity
import com.example.tallerelectricojesusarechiga.ui.cobros.PagosActivity
import com.example.tallerelectricojesusarechiga.ui.cotizaciones.CotizacionesActivity
import com.example.tallerelectricojesusarechiga.ui.inventario.InventarioActivity
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.MantenimientosActivity
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lo que no cabe en la barra de abajo: resto del trabajo, cuenta y seguridad. */
class MasActivity : BaseActivity() {

    private lateinit var b: ActivityMasBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityMasBinding.inflate(layoutInflater)
        montar(b.root, getString(R.string.nav_mas), atras = false)
        montarNavegacion(b.navegacion, R.id.nav_mas)

        abrir(b.opMantenimiento, R.drawable.ic_build, R.string.modulo_mantenimiento, R.string.modulo_mantenimiento_desc, MantenimientosActivity::class.java)
        abrir(b.opCotizaciones, R.drawable.ic_receipt, R.string.modulo_cotizaciones, R.string.modulo_cotizaciones_desc, CotizacionesActivity::class.java)
        abrir(b.opCobros, R.drawable.ic_payments, R.string.modulo_cobros, R.string.modulo_cobros_desc, PagosActivity::class.java)
        abrir(b.opInventario, R.drawable.ic_inventory, R.string.modulo_inventario, R.string.modulo_inventario_desc, InventarioActivity::class.java)
        abrir(b.opAcerca, R.drawable.ic_info, R.string.modulo_acerca, R.string.modulo_acerca_desc, AcercaActivity::class.java)

        opcion(b.opPin, R.drawable.ic_lock, R.string.pin_cambiar, R.string.pin_cambiar_desc) { cambiarPin() }
        opcion(b.opSync, R.drawable.ic_sync, R.string.sincronizar, R.string.sincronizar_desc) { sincronizar() }
        opcion(b.opBloquear, R.drawable.ic_shield, R.string.bloquear, R.string.bloquear_desc) {
            Candado.bloquear()
            startActivity(Intent(this, PinActivity::class.java))
        }
        opcion(b.opSalir, R.drawable.ic_logout, R.string.salir, R.string.salir_desc) { salir() }

        b.swHuella.isVisible = BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
        b.swHuella.isChecked = Candado.usarHuella
        b.swHuella.setOnCheckedChangeListener { _, si -> Candado.usarHuella = si }

        b.txtVersion.text = getString(R.string.version, packageManager.getPackageInfo(packageName, 0).versionName)
    }

    private fun opcion(o: ItemOpcionBinding, @DrawableRes icono: Int, @StringRes titulo: Int, @StringRes desc: Int, accion: () -> Unit) {
        o.icono.setImageResource(icono)
        o.txtTitulo.setText(titulo)
        o.txtDesc.setText(desc)
        o.root.setOnClickListener { accion() }
    }

    private fun abrir(o: ItemOpcionBinding, @DrawableRes icono: Int, @StringRes titulo: Int, @StringRes desc: Int, destino: Class<*>) =
        opcion(o, icono, titulo, desc) { startActivity(Intent(this, destino)) }

    private fun sincronizar() = lanzar {
        val ok = withContext(Dispatchers.IO) {
            Repositorio.reintentarRechazados()
            Repositorio.sincronizar()
        }
        when {
            Repositorio.rechazados() > 0 -> aviso(getString(R.string.conexion_rechazados, Repositorio.rechazados()))
            ok -> aviso(R.string.sincronizado)
            else -> aviso(R.string.guardado_offline)
        }
    }

    private fun salir() {
        val sinSubir = Repositorio.pendientes() + Repositorio.rechazados()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.salir)
            .setMessage(
                if (sinSubir > 0) getString(R.string.salir_con_pendientes, sinSubir)
                else getString(R.string.salir_texto)
            )
            .setPositiveButton(R.string.salir) { _, _ ->
                lanzar {
                    withContext(Dispatchers.IO) { Sesion.cerrar() }
                    pedirSesion()
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun cambiarPin() {
        val d = DialogCambiarPinBinding.inflate(layoutInflater)
        val dialogo = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pin_cambiar)
            .setView(d.root)
            .setPositiveButton(R.string.guardar, null)
            .setNegativeButton(R.string.cancelar, null)
            .create()
        dialogo.setOnShowListener {
            dialogo.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                d.campoTxtActual.error = null
                d.campoTxtNuevo.error = null
                d.campoTxtConfirmar.error = null
                val nuevo = d.txtNuevo.valor
                when {
                    !Candado.largoValido(d.txtActual.valor) -> d.campoTxtActual.error = getString(R.string.pin_corto)
                    !Candado.largoValido(nuevo) -> d.campoTxtNuevo.error = getString(R.string.pin_corto)
                    Candado.esDebil(nuevo) -> d.campoTxtNuevo.error = getString(R.string.pin_debil)
                    nuevo != d.txtConfirmar.valor -> d.campoTxtConfirmar.error = getString(R.string.pin_no_coincide)
                    else -> when (val r = Candado.verificar(d.txtActual.valor)) {
                        Candado.Resultado.Correcto -> guardarPin(dialogo, d, nuevo)
                        is Candado.Resultado.Incorrecto ->
                            d.campoTxtActual.error = getString(R.string.pin_incorrecto, r.intentosRestantes)
                        Candado.Resultado.Agotado -> {
                            dialogo.dismiss()
                            Sesion.pedirPin()
                            aviso(R.string.pin_agotado)
                            pedirSesion()
                        }
                    }
                }
            }
        }
        dialogo.show()
    }

    /** El PIN vive en Firebase: sin internet no se puede cambiar. */
    private fun guardarPin(dialogo: AlertDialog, d: DialogCambiarPinBinding, nuevo: String) {
        val boton = dialogo.getButton(DialogInterface.BUTTON_POSITIVE)
        boton.isEnabled = false
        lanzar {
            try {
                when (val r = Sesion.cambiarPin(d.txtActual.valor, nuevo)) {
                    Sesion.Resultado.Correcto -> {
                        aviso(R.string.pin_cambiado)
                        dialogo.dismiss()
                    }
                    else -> d.campoTxtActual.error = textoDe(r)
                }
            } finally {
                boton.isEnabled = true
            }
        }
    }
}
