package com.alejandrokiriatos.radarcomercial

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val database by lazy { RadarDatabase.get(this) }
    private lateinit var page: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 701)
        }
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::page.isInitialized) render()
    }

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(12, 18, 25)) }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(28))
        }
        scroll.addView(page)
        setContentView(scroll)

        addText(page, "RADAR COMERCIAL", 13, Color.rgb(93, 220, 167), true)
        addText(page, "Encuentra recursos antes de que se agoten", 25, Color.WHITE, true)
        addText(page, "Vigilancia local de avisos de WhatsApp y Facebook. Tus datos permanecen en este teléfono.", 14, Color.rgb(183, 195, 207))
        addSpace(page, 18)

        val enabled = notificationAccessEnabled()
        val statusCard = newCard()
        addText(statusCard,
            if (enabled) "● Captura de notificaciones ACTIVADA" else "○ Captura de notificaciones DESACTIVADA",
            16, if (enabled) Color.rgb(93, 220, 167) else Color.rgb(255, 190, 100), true)
        addText(statusCard,
            "Android solo entrega a Radar los avisos que WhatsApp y Facebook publican en el sistema. Para recibir más avisos, activa las notificaciones de los grupos en cada aplicación.",
            13, Color.rgb(203, 212, 220))
        addButton(statusCard,
            if (enabled) "Revisar permiso de notificaciones" else "Activar acceso a notificaciones"
        ) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        page.addView(statusCard, matchWidth())
        addSpace(page, 18)

        addText(page, "1. Recursos que quieres comprar", 18, Color.WHITE, true)
        addText(page, "Añade palabras. Radar también reconoce variantes habituales y sinónimos.", 13, Color.rgb(170, 183, 196))
        val termInput = EditText(this).apply {
            hint = "Ej. varilla, chocolate, electrodo..."
            setHintTextColor(Color.rgb(130, 143, 156))
            setTextColor(Color.WHITE)
            textSize = 15f
            setSingleLine(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.rgb(31, 42, 54), 12)
        }
        page.addView(termInput, matchWidth(dp(50)))
        addButton(page, "＋ Añadir recurso") {
            val term = termInput.text.toString().trim()
            if (term.isBlank()) {
                Toast.makeText(this, "Escribe un recurso primero", Toast.LENGTH_SHORT).show()
            } else if (database.addKeyword(term)) {
                termInput.text.clear()
                Toast.makeText(this, "Recurso añadido", Toast.LENGTH_SHORT).show()
                render()
            } else {
                Toast.makeText(this, "Ese recurso ya está en la lista", Toast.LENGTH_SHORT).show()
            }
        }

        database.keywords().forEach { keyword ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(6), dp(8))
                background = rounded(Color.rgb(24, 34, 45), 12)
            }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            addText(info, keyword.term, 15, Color.WHITE, true)
            addText(info, keyword.aliases.take(7).joinToString(" · "), 11, Color.rgb(164, 179, 192))
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addButton(row, "Quitar", false) {
                database.deleteKeyword(keyword.id)
                render()
            }
            page.addView(row, matchWidth())
            addSpace(page, 6)
        }
        if (database.keywords().isEmpty()) {
            addText(page, "Todavía no has añadido recursos. Prueba con chocolate, varilla o electrodos.", 13, Color.rgb(160, 174, 188))
        }

        addSpace(page, 20)
        addText(page, "2. Aplicaciones vigiladas", 18, Color.WHITE, true)
        addAppCard("WhatsApp", "Avisos de chats y grupos que el sistema muestre.", "com.whatsapp")
        addAppCard("Facebook", "Avisos de grupos y publicaciones que Facebook envíe al teléfono.", "com.facebook.katana")
        addText(page,
            "Importante: configura WhatsApp para mostrar notificaciones de tus grupos y Facebook para avisarte de publicaciones de los grupos que te interesan. Esta versión no puede abrir ni recorrer mensajes ocultos dentro de las aplicaciones.",
            12, Color.rgb(255, 195, 117))

        addSpace(page, 20)
        addText(page, "3. Oportunidades detectadas", 18, Color.WHITE, true)
        val hits = database.matches()
        if (hits.isEmpty()) {
            addText(page, "Aún no hay coincidencias. Cuando llegue un aviso con uno de tus recursos, aparecerá aquí y recibirás una notificación.", 13, Color.rgb(160, 174, 188))
        } else {
            hits.forEach { hit ->
                val card = newCard()
                addText(card, "¡" + hit.requestedTerm + " encontrado!", 16, Color.rgb(93, 220, 167), true)
                addText(card, hit.sourceApp + " · " + hit.sourceGroup, 12, Color.rgb(202, 213, 222), true)
                addText(card, SimpleDateFormat("dd/MM/yyyy · HH:mm:ss", Locale.getDefault()).format(Date(hit.createdAt)), 11, Color.rgb(145, 160, 174))
                addText(card, hit.content, 13, Color.WHITE)
                addText(card, "Detectado: " + hit.detectedPhrase, 11, Color.rgb(93, 220, 167))
                page.addView(card, matchWidth())
                addSpace(page, 8)
            }
        }

        addSpace(page, 14)
        addText(page, "Privacidad: no se inicia sesión dentro de Radar, no se guardan contraseñas y no se envían datos a servidores. La base SQLite está en el almacenamiento privado de la aplicación.", 11, Color.rgb(133, 149, 165))
    }

    private fun addAppCard(title: String, detail: String, appPackage: String) {
        val card = newCard()
        addText(card, title, 15, Color.WHITE, true)
        addText(card, detail, 12, Color.rgb(176, 190, 203))
        addButton(card, "Abrir ajustes de notificaciones") {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, appPackage)
            }
            try {
                startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(this, "No se pudieron abrir los ajustes de " + title, Toast.LENGTH_SHORT).show()
            }
        }
        page.addView(card, matchWidth())
        addSpace(page, 8)
    }

    private fun notificationAccessEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.split(":").any { it.contains(packageName, ignoreCase = true) }
    }

    private fun newCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = rounded(Color.rgb(24, 34, 45), 16)
    }

    private fun addText(target: LinearLayout, value: String, size: Int, color: Int, bold: Boolean = false) {
        val view = TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        target.addView(view, matchWidth())
        addSpace(target, 5)
    }

    private fun addButton(target: LinearLayout, value: String, filled: Boolean = true, action: () -> Unit) {
        val button = Button(this).apply {
            text = value
            textSize = 13f
            isAllCaps = false
            setTextColor(if (filled) Color.rgb(8, 24, 27) else Color.rgb(255, 177, 177))
            background = if (filled) rounded(Color.rgb(93, 220, 167), 12) else rounded(Color.rgb(48, 38, 43), 10)
            setOnClickListener { action() }
        }
        target.addView(button, matchWidth(dp(46)))
        addSpace(target, 6)
    }

    private fun addSpace(target: LinearLayout, height: Int) {
        target.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun matchWidth(height: Int = ViewGroup.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
