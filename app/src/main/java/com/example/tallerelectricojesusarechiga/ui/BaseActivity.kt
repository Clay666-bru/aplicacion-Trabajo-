package com.example.tallerelectricojesusarechiga.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.EstadoConexion
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.seguridad.Candado
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.ui.acceso.LoginActivity
import com.example.tallerelectricojesusarechiga.ui.acceso.PinActivity
import com.example.tallerelectricojesusarechiga.ui.agenda.AgendaActivity
import com.example.tallerelectricojesusarechiga.ui.clientes.ClientesActivity
import com.example.tallerelectricojesusarechiga.ui.ordenes.OrdenesActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Base de todas las pantallas: barra superior, márgenes de sistema (edge-to-edge),
 * corrutinas con manejo de errores y avisos comunes.
 */
abstract class BaseActivity : AppCompatActivity() {

    /** true = íconos oscuros en la barra de estado (pantallas con fondo claro arriba). */
    protected open val barrasClaras = false

    /** Pantallas del taller: exigen sesión iniciada y candado abierto. Las de entrada lo ponen en false. */
    protected open val soloTecnicos = true

    /** true si se mandó a iniciar sesión; la pantalla no debe seguir armándose. */
    protected var sinAcceso = false
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sin capturas de pantalla ni vista previa en "recientes" (la versión de pruebas sí las permite)
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (soloTecnicos && !Sesion.lista) {
            pedirSesion()
            return
        }
        enableEdgeToEdge(
            statusBarStyle = if (barrasClaras) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            else SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
    }

    override fun onStart() {
        super.onStart()
        if (!soloTecnicos || sinAcceso) return
        if (!Sesion.lista) {
            pedirSesion()
            return
        }
        // El PIN se pide encima, sin cerrar esta pantalla: no se pierde lo que se estaba escribiendo
        if (Candado.bloqueado) startActivity(Intent(this, PinActivity::class.java))
        ocultarSiBloqueado()
    }

    override fun onResume() {
        super.onResume()
        ocultarSiBloqueado()
    }

    private fun ocultarSiBloqueado() {
        findViewById<View>(android.R.id.content).visibility =
            if (soloTecnicos && Candado.bloqueado) View.INVISIBLE else View.VISIBLE
    }

    /** Cierra todo y manda a iniciar sesión. */
    protected fun pedirSesion() {
        sinAcceso = true
        startActivity(
            Intent(this, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }

    /** Barra de abajo: Inicio siempre queda en el fondo, así "atrás" regresa ahí. */
    protected fun montarNavegacion(nav: BottomNavigationView, actual: Int) {
        // El margen de la barra de gestos ya lo pone montar(); sin esto se sumaría dos veces
        ViewCompat.setOnApplyWindowInsetsListener(nav, null)
        nav.selectedItemId = actual
        nav.setOnItemSelectedListener { item ->
            if (item.itemId == actual) return@setOnItemSelectedListener true
            val destino = when (item.itemId) {
                R.id.nav_ordenes -> OrdenesActivity::class.java
                R.id.nav_agenda -> AgendaActivity::class.java
                R.id.nav_clientes -> ClientesActivity::class.java
                R.id.nav_mas -> MasActivity::class.java
                else -> MainActivity::class.java
            }
            val i = Intent(this, destino)
            if (item.itemId == R.id.nav_inicio) i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startActivity(i)
            sinAnimacion()
            if (actual != R.id.nav_inicio) {
                finish()
                sinAnimacion()
            }
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun sinAnimacion() = overridePendingTransition(0, 0)

    /** Coloca la vista, configura la toolbar (si existe) y los márgenes del sistema. */
    protected fun montar(root: View, titulo: CharSequence? = null, atras: Boolean = true) {
        setContentView(root)
        root.findViewById<MaterialToolbar>(R.id.toolbar)?.let { tb ->
            setSupportActionBar(tb)
            supportActionBar?.setDisplayHomeAsUpEnabled(atras)
            if (titulo != null) supportActionBar?.title = titulo
        }
        val appBar = root.findViewById<View>(R.id.appBar)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            aplicarInsets(v, appBar, barras, teclado)
            insets
        }
    }

    protected open fun aplicarInsets(root: View, appBar: View?, barras: Insets, teclado: Int) {
        appBar?.updatePadding(top = barras.top)
        root.updatePadding(
            left = barras.left,
            right = barras.right,
            top = if (appBar == null) barras.top else 0,
            bottom = max(barras.bottom, teclado)
        )
    }

    fun titulo(texto: CharSequence) {
        supportActionBar?.title = texto
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    /** Ejecuta trabajo en segundo plano mostrando cualquier error en pantalla. */
    protected fun lanzar(bloque: suspend CoroutineScope.() -> Unit): Job = lifecycleScope.launch {
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mostrarError(e)
        }
    }

    protected fun mostrarError(e: Exception) {
        Toast.makeText(this, getString(R.string.error_generico, e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
    }

    protected fun aviso(@StringRes texto: Int) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    protected fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    /** "Guardado" si ya llegó a Firebase, o aviso de modo sin conexión. */
    protected fun avisoGuardado(enLinea: Boolean) {
        if (enLinea) aviso(R.string.guardado)
        else if (Repositorio.conexion == EstadoConexion.SIN_PERMISO) aviso(R.string.conexion_sin_permiso)
        else aviso(R.string.guardado_offline)
    }

    protected fun confirmarEliminar(accion: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setMessage(R.string.confirmar_eliminar)
            .setPositiveButton(R.string.eliminar) { _, _ -> accion() }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    /** Muestra el estado de sincronización con Firebase en el aviso naranja. */
    protected fun mostrarConexion(tv: TextView) {
        val pendientes = Repositorio.pendientes()
        val texto = when {
            Repositorio.conexion == EstadoConexion.SIN_PERMISO -> getString(R.string.conexion_sin_permiso)
            Repositorio.conexion == EstadoConexion.SIN_RED -> getString(R.string.conexion_sin_red, pendientes)
            Repositorio.rechazados() > 0 -> getString(R.string.conexion_rechazados, Repositorio.rechazados())
            pendientes > 0 -> getString(R.string.conexion_pendientes, pendientes)
            else -> null
        }
        tv.isVisible = texto != null
        tv.text = texto
    }
}
