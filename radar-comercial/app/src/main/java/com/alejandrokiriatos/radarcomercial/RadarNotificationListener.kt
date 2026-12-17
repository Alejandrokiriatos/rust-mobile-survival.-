package com.alejandrokiriatos.radarcomercial

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.ConcurrentHashMap

class RadarNotificationListener : NotificationListenerService() {
    private val recentKeys = ConcurrentHashMap<String, Long>()
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in SUPPORTED_PACKAGES) return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: Bundle.EMPTY

        val conversation = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val group = listOf(conversation, subText, title)
            .filter { it.isNotBlank() }.distinct().joinToString(" · ")
            .ifBlank { appName(sbn.packageName) }

        val bodyParts = mutableListOf<String>()
        extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let(bodyParts::add)
        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let(bodyParts::add)
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map { it.toString() }?.let(bodyParts::addAll)
        bodyParts += extractMessagingLines(extras)
        val text = bodyParts.filter { it.isNotBlank() }.distinct().joinToString("\n").take(4000)
        val postedAt = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val dedupe = sbn.packageName + "|" + sbn.key + "|" + postedAt + "|" + text.hashCode()
        if (recentKeys.put(dedupe, System.currentTimeMillis()) != null) return
        if (recentKeys.size > 250) {
            val cutoff = System.currentTimeMillis() - 120_000L
            recentKeys.entries.removeIf { it.value < cutoff }
        }

        val database = RadarDatabase.get(this)
        val keywords = database.keywords()
        if (keywords.isEmpty()) return

        val sourceApp = appName(sbn.packageName)
        val textHit = KeywordMatcher.findMatch(group + "\n" + title + "\n" + text, keywords)
        if (textHit != null) {
            saveAndAlert(dedupe, textHit, sourceApp, group, text.ifBlank { title }, postedAt)
            return
        }

        // Solo analiza miniaturas que la propia aplicación de origen adjunta al aviso.
        // No captura pantalla ni intenta entrar en conversaciones privadas.
        extractNotificationBitmaps(extras).forEachIndexed { index, bitmap ->
            try {
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { visionText ->
                        val ocrText = visionText.text
                        val hit = KeywordMatcher.findMatch(ocrText, keywords)
                        if (hit != null) {
                            val imageKey = dedupe + "|ocr|" + index + "|" + ocrText.hashCode()
                            saveAndAlert(imageKey, hit, sourceApp, group,
                                "Texto reconocido en miniatura de imagen:\n" + ocrText, postedAt)
                        }
                    }
            } catch (_: Exception) {
                // Una miniatura no válida no debe detener la captura de avisos.
            }
        }
    }

    /**
     * Algunas versiones de WhatsApp entregan mensajes individuales como bundles
     * dentro de android.messages, en vez de EXTRA_TEXT/EXTRA_TEXT_LINES.
     * Se extraen texto y remitente sin acceder al contenido interno de la app.
     */
    private fun extractMessagingLines(extras: Bundle): List<String> {
        val result = mutableListOf<String>()
        val keys = listOf("android.messages", "android.messages.historic")
        for (key in keys) {
            val messages = try {
                extras.getParcelableArray(key)
            } catch (_: Exception) {
                null
            } ?: continue

            messages.forEach { parcelable ->
                val message = parcelable as? Bundle ?: return@forEach
                val body = message.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (body.isBlank()) return@forEach
                val sender = message.getCharSequence("sender")?.toString()?.trim().orEmpty()
                result += if (sender.isBlank()) body else "$sender: $body"
            }
        }
        return result
    }

    private fun extractNotificationBitmaps(extras: Bundle): List<Bitmap> {
        val keys = listOf(
            Notification.EXTRA_PICTURE,
            Notification.EXTRA_LARGE_ICON,
            Notification.EXTRA_LARGE_ICON_BIG
        )
        return keys.mapNotNull { key ->
            try {
                if (Build.VERSION.SDK_INT >= 33) extras.getParcelable(key, Bitmap::class.java)
                else @Suppress("DEPRECATION") (extras.getParcelable(key) as? Bitmap)
            } catch (_: Exception) {
                null
            }
        }.distinctBy { it.width.toString() + "x" + it.height + ":" + it.hashCode() }
    }

    private fun saveAndAlert(
        key: String,
        hit: KeywordHit,
        sourceApp: String,
        group: String,
        content: String,
        postedAt: Long
    ) {
        val inserted = RadarDatabase.get(this).insertMatch(
            sourceKey = key,
            hit = hit,
            sourceApp = sourceApp,
            sourceGroup = group,
            content = content,
            createdAt = postedAt
        )
        if (!inserted) return
        showAlert(hit.requestedTerm, sourceApp, group, content)
    }

    private fun showAlert(term: String, app: String, group: String, content: String) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Oportunidades encontradas", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val source = app + " · " + group
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
            else Notification.Builder(this)
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("¡Recurso encontrado: " + term + "!")
            .setContentText(source)
            .setStyle(Notification.BigTextStyle().bigText(source + "\n" + content))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(Notification.PRIORITY_HIGH)
            .build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }

    private fun appName(packageName: String): String = when (packageName) {
        "com.whatsapp" -> "WhatsApp"
        "com.whatsapp.w4b" -> "WhatsApp Business"
        "com.facebook.katana" -> "Facebook"
        "com.facebook.lite" -> "Facebook Lite"
        else -> packageName
    }

    companion object {
        private const val CHANNEL_ID = "radar_opportunities"
        private val SUPPORTED_PACKAGES = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "com.facebook.katana", "com.facebook.lite"
        )
    }
}
