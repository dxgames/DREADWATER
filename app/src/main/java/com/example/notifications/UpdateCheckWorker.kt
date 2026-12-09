package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.browser.GameUrlPolicy
import com.example.browser.IndexUpdateChecker

class UpdateCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val latestSignature = IndexUpdateChecker.fetchIndexSignature(GameUrlPolicy.TARGET_URL)
        if (latestSignature == null) {
            return if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }

        val knownSignature = UpdatePreferences.getLastKnownSignature(applicationContext)
        val notifiedSignature = UpdatePreferences.getLastNotifiedSignature(applicationContext)

        if (knownSignature == null) {
            UpdatePreferences.setLastKnownSignature(applicationContext, latestSignature)
        } else if (latestSignature != knownSignature && latestSignature != notifiedSignature) {
            UpdatePreferences.setLastNotifiedSignature(applicationContext, latestSignature)
            NotificationHelper.showUpdateAvailableNotification(applicationContext)
        }

        return Result.success()
    }

    companion object {
        private const val MAX_RETRIES = 3
    }
}
