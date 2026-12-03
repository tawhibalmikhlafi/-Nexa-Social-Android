package com.nexa.social.core.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.work.*
import com.nexa.social.MainActivity
import com.nexa.social.NexaApplication
import com.nexa.social.R
import com.nexa.social.domain.model.NotificationType
import com.nexa.social.domain.model.SessionState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/** Real server notifications delivered through Android; polling is the fallback until FCM is configured. */
internal object SystemNotificationDelivery {
    private const val CHANNEL = "nexa_social_alerts_v1"
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false
    fun start(app: NexaApplication) {
        if (started) return
        started = true
        val request = PeriodicWorkRequestBuilder<NexaNotificationWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork("nexa_notification_delivery", ExistingPeriodicWorkPolicy.KEEP, request)
        scope.launch {
            while (isActive) {
                try { check(app) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) {}
                delay(20_000L)
            }
        }
    }

    suspend fun check(app: NexaApplication): Boolean = mutex.withLock {
        val container = app.container
        val prefs = container.preferenceStorage
        val userId = (prefs.session.first() as? SessionState.RemoteAccount)?.userId
        val manager = app.getSystemService(NotificationManager::class.java) ?: return@withLock false
        val saved = app.getSharedPreferences("nexa_device_notification_history", Context.MODE_PRIVATE)
        val oldUid = saved.getString("current_user", null)
        if (oldUid != null && oldUid != userId) {
            if (Build.VERSION.SDK_INT >= 23) manager.activeNotifications.filter { it.tag == "nexa_social:$oldUid" }.forEach { manager.cancel(it.tag, it.id) }
        }
        if(userId==null){saved.edit().remove("current_user").apply();return@withLock true}
        saved.edit().putString("current_user", userId).apply()
        if (Build.VERSION.SDK_INT >= 33 && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return@withLock true
        if (!manager.areNotificationsEnabled() || !prefs.notificationsEnabled.first()) return@withLock true
        val source = container.notificationDeliverySource ?: return@withLock true
        val remotePrefs = source.loadPreferences(userId) ?: return@withLock false
        if (!remotePrefs.first) return@withLock true
        val rows = source.fetchForDelivery(userId) ?: return@withLock false
        if ((prefs.session.first() as? SessionState.RemoteAccount)?.userId != userId) return@withLock true
        val localCategories = prefs.notificationTypeEnabled.first()
        val seen = saved.getStringSet("seen:$userId", emptySet()).orEmpty()
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        val fresh = rows.filter { !it.isRead && it.timestamp >= cutoff && it.id !in seen && localCategories[it.type] != false && remotePrefs.second[it.type] != false }
        val channel = NotificationChannel(CHANNEL, "إشعارات نيكسا", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "المتابعات والرسائل والتعليقات والتحديات والتنبيهات"
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
        val delivered=fresh.take(5)
        for (n in delivered.asReversed()) {
            val actor = n.actorName.orEmpty().ifBlank { "مستخدم" }
            val title = when (n.type) {
                NotificationType.FOLLOW -> "تابعك $actor"
                NotificationType.FOLLOW_REQUEST_ACCEPTED -> "وافق $actor على طلب المتابعة"
                NotificationType.MESSAGE -> "رسالة جديدة من $actor"
                NotificationType.MENTION -> "أشار إليك $actor"
                NotificationType.LIKE, NotificationType.COMMENT_LIKE -> "تفاعل $actor مع محتواك"
                NotificationType.COMMENT, NotificationType.REPLY -> "تعليق جديد من $actor"
                NotificationType.STORY_REPLY -> "رد على قصتك من $actor"
                NotificationType.SYSTEM -> if (n.body.contains("نبض نيكسا")) "نبض نيكسا" else "إشعار من نيكسا"
                else -> "إشعار جديد من نيكسا"
            }
            val intent = Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NotificationRouter.EXTRA_TARGET_KIND, n.targetKind.name)
                putExtra(NotificationRouter.EXTRA_TARGET_ID, n.targetId)
            }
            val pending = PendingIntent.getActivity(app, n.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val note = Notification.Builder(app, CHANNEL).setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title).setContentText(n.body.ifBlank { "افتح نيكسا لمزيد من التفاصيل" })
                .setStyle(Notification.BigTextStyle().bigText(n.body.ifBlank { title }))
                .setContentIntent(pending).setWhen(n.timestamp).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build()
            manager.notify("nexa_social:$userId", n.id.hashCode(), note)
        }
        // Keep bounded history and avoid repeatedly alerting for old rows.
        saved.edit().putStringSet("seen:$userId", (delivered.map { it.id } + rows.filter{it.isRead || it.timestamp<cutoff}.map{it.id} + seen).distinct().take(250).toSet()).apply()
        true
    }
}

class NexaNotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? NexaApplication ?: return Result.failure()
        return try { if (SystemNotificationDelivery.check(app)) Result.success() else Result.retry() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { Result.retry() }
    }
}
