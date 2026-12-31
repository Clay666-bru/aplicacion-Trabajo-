package com.example.tallerelectricojesusarechiga.ui.acceso

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Lo que se le dice al técnico cuando Firebase no aceptó el PIN. */
fun Context.textoDe(r: Sesion.Resultado): String = when (r) {
    Sesion.Resultado.Correcto -> ""
    Sesion.Resultado.DatosIncorrectos -> getString(R.string.login_incorrecto)
    Sesion.Resultado.DemasiadosIntentos -> getString(R.string.login_muchos_intentos)
    Sesion.Resultado.Desactivada -> getString(R.string.login_desactivada)
    Sesion.Resultado.SinConexion -> getString(R.string.login_sin_conexion)
    Sesion.Resultado.YaExiste -> getString(R.string.login_ya_existe)
    is Sesion.Resultado.SinAutorizar -> getString(R.string.login_sin_autorizar)
    is Sesion.Resultado.Fallo -> getString(R.string.login_fallo, r.detalle)
}

fun huellaDisponible(c: Context) =
    BiometricManager.from(c).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

fun olvidePin(c: Context) {
    MaterialAlertDialogBuilder(c)
        .setTitle(R.string.pin_olvide)
        .setMessage(R.string.pin_olvide_texto)
        .setPositiveButton(R.string.cerrar, null)
        .show()
}
