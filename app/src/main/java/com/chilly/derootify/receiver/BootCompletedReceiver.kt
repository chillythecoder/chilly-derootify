package com.chilly.derootify.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.chilly.derootify.MainActivity
import com.chilly.derootify.R
import com.chilly.derootify.session.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android restricts automatically starting an Activity from a BOOT_COMPLETED receiver
 * (background-activity-launch restrictions, Android 10+), so this does NOT claim to
 * relaunch the app itself. Instead it posts a notification the user taps to resume —
 * matching the spec's explicit instruction not to claim a relaunch happened until it has.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val session = SessionManager(context).load()
                if (session != null) {
                    postResumeNotification(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postResumeNotification(context: Context) {
        val channelId = "cleanup_resume"
        NotificationManagerCompat.from(context).apply {
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = android.app.PendingIntent.getActivity(
                context, 0, openAppIntent,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Resume root-removal verification")
                .setContentText("CHILLY DERootify has a saved cleanup session to verify now that the headset has rebooted.")
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
            notify(RESUME_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val RESUME_NOTIFICATION_ID = 1001
    }
}
