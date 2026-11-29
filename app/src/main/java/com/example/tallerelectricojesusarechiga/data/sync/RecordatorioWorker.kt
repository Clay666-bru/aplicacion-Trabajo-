package com.example.tallerelectricojesusarechiga.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Acceso
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.MantenimientosActivity
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Una vez al día revisa los mantenimientos preventivos y avisa al técnico con una
 * notificación cuántos están atrasados o tocan en los próximos 3 días.
 * Funciona sin señal con la copia guardada en el teléfono.
 */
class RecordatorioWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Sólo en teléfonos del taller (desbloqueados con el PIN), nunca en el de un cliente
        if (!Acceso.desbloqueado(applicationContext)) return Result.success()
        val lista = try {
            Repositorio.mantenimientos()
        } catch (_: Exception) {
            Repositorio.mantenimientosLocales()
        }.filter { it.activo }
        val vencidos = lista.count { it.diasRestantes() < 0 }
        val pronto = lista.count { it.diasRestantes() in 0..3 }
        if (vencidos + pronto > 0) notificar(applicationContext, vencidos, pronto)
        return Result.success()
    }

    companion object {
        private const val NOMBRE = "recordatorio_mantenimiento"
        private const val CANAL = "mantenimiento"
        private const val ID_NOTIF = 4100

        /** Programa la revisión diaria (cerca de las 8 de la mañana). */
        fun programar(context: Context) {
            val ahora = Calendar.getInstance()
            val ocho = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 8); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                if (before(ahora)) add(Calendar.DAY_OF_MONTH, 1)
            }
            val peticion = PeriodicWorkRequestBuilder<RecordatorioWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(ocho.timeInMillis - ahora.timeInMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NOMBRE, ExistingPeriodicWorkPolicy.KEEP, peticion)
        }

        fun crearCanal(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val canal = NotificationChannel(CANAL, context.getString(R.string.mant_notif_canal), NotificationManager.IMPORTANCE_DEFAULT)
            canal.description = context.getString(R.string.mant_notif_canal_desc)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }

        private fun notificar(context: Context, vencidos: Int, pronto: Int) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            crearCanal(context)
            val abrir = PendingIntent.getActivity(
                context, 0,
                Intent(context, MantenimientosActivity::class.java)
                    .putExtra(ListaActivity.EXTRA_FILTRO, "atender")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(R.drawable.ic_build)
                .setColor(ContextCompat.getColor(context, R.color.azul_marca))
                .setContentTitle(context.getString(R.string.mant_notif_titulo))
                .setContentText(context.getString(R.string.mant_notif_texto, vencidos, pronto))
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(ID_NOTIF, n)
        }
    }
}
