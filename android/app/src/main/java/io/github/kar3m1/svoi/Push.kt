package io.github.kar3m1.svoi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONObject
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

class Push : PushService() {
    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        val k = endpoint.pubKeySet ?: return MainActivity.js("svoiFail()")
        MainActivity.js("svoiEndpoint(${JSONObject.quote(endpoint.url)},${JSONObject.quote(k.pubKey)},${JSONObject.quote(k.auth)})")
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) = MainActivity.js("svoiFail()")
    override fun onUnregistered(instance: String) {}

    override fun onMessage(message: PushMessage, instance: String) {
        if (!message.decrypted || MainActivity.visible) return
        val j = runCatching { JSONObject(String(message.content)) }.getOrNull() ?: return
        val chat = j.optString("c").filter { it.isLetterOrDigit() }.take(20)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Сообщения", NotificationManager.IMPORTANCE_HIGH))
        val open = Intent(this, MainActivity::class.java).putExtra("chat", chat).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val text = j.optString("b").take(240)
        nm.notify(
            chat, 1,
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_msg)
                .setColor(0xFFFF7A59.toInt())
                .setContentTitle(j.optString("t").take(60))
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(this, chat.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .build(),
        )
    }

    companion object { const val CHANNEL = "messages" }
}
