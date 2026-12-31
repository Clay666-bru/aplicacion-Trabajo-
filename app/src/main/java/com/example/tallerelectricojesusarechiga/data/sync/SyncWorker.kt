package com.example.tallerelectricojesusarechiga.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import java.util.concurrent.TimeUnit

/** Sube a Firebase los cambios hechos sin señal en cuanto el teléfono tiene internet. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        // Sin sesión no hay nada que hacer: la cola se sube cuando el técnico vuelva a entrar
        if (!Sesion.activa || Repositorio.sincronizar()) Result.success() else Result.retry()

    companion object {
        private const val NOMBRE = "sincronizar_taller"

        fun programar(context: Context) {
            val peticion = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(NOMBRE, ExistingWorkPolicy.KEEP, peticion)
        }
    }
}
