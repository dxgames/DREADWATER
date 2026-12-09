package com.example.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import java.util.concurrent.TimeUnit

object UpdateCheckScheduler {
    private const val PERIODIC_WORK_NAME = "dreadwater_periodic_update_check"
    const val FCM_UPDATES_TOPIC = "dreadwater_updates"

    fun schedulePeriodicUpdateCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(12, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun subscribeToFcmUpdatesIfConfigured(context: Context) {
        try {
            if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
                FirebaseMessaging.getInstance().subscribeToTopic(FCM_UPDATES_TOPIC)
            }
        } catch (_: Exception) {
            // Firebase google-services.json not configured yet; local 12h WorkManager remains active.
        }
    }
}
