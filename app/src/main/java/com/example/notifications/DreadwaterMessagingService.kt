package com.example.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class DreadwaterMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"]
        val body = remoteMessage.notification?.body ?: remoteMessage.data["body"]
        NotificationHelper.showUpdateAvailableNotification(
            context = applicationContext,
            title = title,
            body = body,
        )
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        UpdateCheckScheduler.subscribeToFcmUpdatesIfConfigured(applicationContext)
    }
}
