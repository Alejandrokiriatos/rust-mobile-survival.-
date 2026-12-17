package com.alejandrokiriatos.radarcomercial

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val database by lazy { RadarDatabase.get(this) }
    private lateinit var tokenStore: SecureTokenStore
    private val api = WhatsAppLocalApi()
    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var page: LinearLayout
    private lateinit var statusLabel: TextView
    private lateinit var tokenInput: EditText
    private lateinit var phoneInput: EditText
    private lateinit var qrImage: ImageView
    private lateinit var pairingCodeLabel: TextView
    private lateinit var groupsContainer: LinearLayout
    private lateinit var matchesContainer: LinearLayout
    private lateinit var keywordsContainer: LinearLayout
    private lateinit var keywordInput: EditText

    private val groupChecks = linkedMapOf<String, CheckBox>()
    private var pollRunning = false
    @Volatile private var pollBusy = false
    private var lastMessageCursor = 0L

    private val pollTask = object : Runnable {
        override fun run() {
            if (!pollRunning) return
            pollBridge()
            handler.postDelayed(this, 4000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tokenStore = SecureTokenStore(this)
        render()
    }

    override fun onResume() {
        super.onResume()
        startPolling()
    }

    override fun onPause() {
        stopPolling()
        super.onPause()
    }

    override fun onDestroy() {
        stopPolling()
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun render() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(12, 18, 25))
        }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(30))
        }
        scroll.addView(page)
        setContentView(scroll)

        addText(page, "RADAR COMERCIAL", 13, Color.rgb(93, 220, 167), true)
        addText(page, "Oportunidades de compra y venta", 25, Color.WHITE, true)
        addText(
            page,
            "Conexión local experimental con WhatsApp. Esta versión no utiliza el lector de notificaciones: el conector se ejecuta en Termux dentro del propio teléfono.",
            14,
            Color.rgb(183, 195, 207)
        )

        addSpace(page, 16)
        val setup = newCard()
        addText(setup, "1. Preparar el conector local", 18, Color.WHITE, true)
        addText(
            setup,
            "Instala Termux, descarga el conector y arráncalo. Cuando aparezca el token de 64 caracteres, cópialo aquí. El servicio solo escucha en 127.0.0.1:8765; no se expone a Internet ni a la red Wi-Fi.",
            13,
            Color.rgb(199, 211, 221)
        )
        addAction(setup, "Abrir instrucciones de Termux") {
            openUrl("https://github.com/Alejandrokiriatos/rust-mobile-survival.-/blob/radar-comercial-v1/radar-comercial/termux-bridge/INSTALL-TERMUX.md")
        }
        addAction(setup, "Abrir Termux") {
            val launch = packageManager.getLaunchIntentForPackage("com.termux")
            if (launch != null) startActivity(launch)
            else openUrl("https://f-droid.org/packages/com.termux/")
        }
        page.addView(setup, matchWidth())

        addSpace(page, 12)
        val connection = newCard()
        addText(connection, "2. Conectar Radar con el servicio", 18, Color.WHITE, true)
        statusLabel = addText(connection, "Estado: esperando el conector local", 14, Color.rgb(255, 190, 100), true)
        tokenInput = EditText(this).apply {
            hint = "Pega aquí el token que muestra Termux"
            setHintTextColor(Color.rgb(130, 143, 156))
            setTextColor(Color.WHITE)
            textSize = 14f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.rgb(31, 42, 54), 12)
            setText(tokenStore.read().orEmpty())
        }
        connection.addView(tokenInput, matchWidth(dp(50)))
        addAction(connection, "Guardar token de forma cifrada") {
            val token = tokenInput.text.toString().trim()
            try {
                tokenStore.save(token)
                showToast("Token guardado con Android Keystore")
                startPolling()
            } catch (error: Exception) {
                showToast(error.message ?: "Token no válido")
            }
        }
        addAction(connection, "Comprobar conexión local") {
            performWithToken { token ->
                api.health()
                val status = api.status(token)
                "Servicio activo · WhatsApp: " + status.optString("status", "desconocido")
            }
        }
        addAction(connection, "Iniciar vinculación de WhatsApp") {
            performWithToken {
                api.connect(it)
                "Solicitud enviada. Espera a que aparezca el QR o solicita el código alternativo."
            }
        }
        addAction(connection, "Mostrar QR de vinculación") {
            performWithToken { token ->
                val dataUrl = api.qr(token)
                val encoded = dataUrl.substringAfter(",", "")
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("No se pudo leer el QR")
                runOnUiThread {
                    qrImage.setImageBitmap(bitmap)
                    qrImage.visibility = View.VISIBLE
                }
                "QR recibido. Para escanearlo necesitas otro dispositivo; en este mismo móvil usa el código alternativo."
            }
        }
        qrImage = ImageView(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.WHITE)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        connection.addView(qrImage, LinearLayout.LayoutParams(dp(240), dp(240)).apply {
            gravity = Gravity.CENTER
            topMargin = dp(8)
            bottomMargin = dp(8)
        })
        addText(
            connection,
            "El QR se puede escanear desde otro equipo. Para vincular desde este mismo teléfono, usa «Vincular con número de teléfono» en Dispositivos vinculados.",
            12,
            Color.rgb(179, 193, 205)
        )
        phoneInput = EditText(this).apply {
            hint = "Número con código de país, solo dígitos"
            setHintTextColor(Color.rgb(130, 143, 156))
            setTextColor(Color.WHITE)
            textSize = 14f
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setSingleLine(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.rgb(31, 42, 54), 12)
        }
        connection.addView(phoneInput, matchWidth(dp(50)))
        addAction(connection, "Obtener código alternativo") {
            val number = phoneInput.text.toString().filter { char -> char.isDigit() }
            performWithToken { token ->
                val code = api.pairingCode(token, number)
                runOnUiThread { pairingCodeLabel.text = "Código de vinculación: " + code }
                "Abre WhatsApp → Dispositivos vinculados → Vincular con número de teléfono e introduce el código."
            }
        }
        pairingCodeLabel = addText(connection, "Código de vinculación: todavía no solicitado", 17, Color.rgb(93, 220, 167), true)
        addAction(connection, "Actualizar lista de grupos") {
            performWithToken { token ->
                val groups = api.groups(token)
                runOnUiThread { renderGroups(groups) }
                "Grupos recibidos: " + groups.length()
            }
        }
        addAction(connection, "Cerrar sesión y desvincular WhatsApp") {
            performWithToken { token ->
                api.logout(token)
                tokenStore.clear()
                lastMessageCursor = 0L
                runOnUiThread {
                    tokenInput.text.clear()
                    qrImage.setImageDrawable(null)
                    qrImage.visibility = View.GONE
                    pairingCodeLabel.text = "Código de vinculación: todavía no solicitado"
                    groupsContainer.removeAllViews()
                    groupChecks.clear()
                    statusLabel.text = "Estado: sesión desvinculada y token borrado"
                }
                "Sesión local borrada. Comprueba también Dispositivos vinculados en WhatsApp."
            }
        }
        page.addView(connection, matchWidth())

        addSpace(page, 12)
        val groupsCard = newCard()
        addText(groupsCard, "3. Elegir grupos para analizar", 18, Color.WHITE, true)
        addText(
            groupsCard,
            "Solo se guardarán oportunidades de los grupos que marques. Los chats privados quedan fuera.",
            12,
            Color.rgb(177, 191, 203)
        )
        groupsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        groupsCard.addView(groupsContainer, matchWidth())
        addAction(groupsCard, "Guardar selección de grupos") {
            val selected = groupChecks.filterValues { it.isChecked }.keys.toList()
            performWithToken { token ->
                val result = api.saveGroupSelection(token, selected)
                "Grupos seleccionados: " + (result.optJSONArray("selected")?.length() ?: 0)
            }
        }
        page.addView(groupsCard, matchWidth())

        addSpace(page, 12)
        val keywordCard = newCard()
        addText(keywordCard, "4. Productos que te interesan", 18, Color.WHITE, true)
        addText(keywordCard, "Añade recursos y Radar buscará coincidencias en los mensajes recibidos.", 12, Color.rgb(177, 191, 203))
        keywordInput = EditText(this).apply {
            hint = "Ej. varilla, chocolate, electrodos..."
            setHintTextColor(Color.rgb(130, 143, 156))
            setTextColor(Color.WHITE)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.rgb(31, 42, 54), 12)
        }
        keywordCard.addView(keywordInput, matchWidth(dp(50)))
        addAction(keywordCard, "Añadir recurso") {
            val term = keywordInput.text.toString().trim()
            if (term.isBlank()) {
                showToast("Escribe primero un recurso")
            } else if (database.addKeyword(term)) {
                keywordInput.text.clear()
                renderKeywordRows(keywordsContainer)
                showToast("Recurso añadido")
            } else {
                showToast("Ese recurso ya existe")
            }
        }
        keywordsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        keywordCard.addView(keywordsContainer, matchWidth())
        renderKeywordRows(keywordsContainer)
        page.addView(keywordCard, matchWidth())

        addSpace(page, 12)
        val matchesCard = newCard()
        addText(matchesCard, "5. Oportunidades encontradas", 18, Color.WHITE, true)
        matchesContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        matchesCard.addView(matchesContainer, matchWidth())
        page.addView(matchesCard, matchWidth())
        renderMatches()

        addSpace(page, 12)
        addText(
            page,
            "Privacidad y límites: el token se guarda cifrado con Android Keystore. Esta prueba no guarda en disco las claves de WhatsApp; al cerrar Termux tendrás que vincular otra vez. Baileys no es oficial y puede provocar restricciones en la cuenta. Usa una cuenta secundaria. No se envían mensajes ni se ejecutan acciones dentro de los grupos.",
            11,
            Color.rgb(143, 159, 174)
        )
    }

    private fun renderKeywordRows(container: LinearLayout) {
        container.removeAllViews()
        database.keywords().forEach { keyword ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(6), dp(4), dp(6))
            }
            val label = TextView(this).apply {
                text = keyword.term + "  ·  " + keyword.aliases.take(5).joinToString(" / ")
                textSize = 12f
                setTextColor(Color.WHITE)
            }
            row.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val removeButton = Button(this).apply {
                text = "Quitar"
                textSize = 11f
                isAllCaps = false
                setTextColor(Color.rgb(255, 177, 177))
                background = rounded(Color.rgb(48, 38, 43), 10)
                setOnClickListener {
                    database.deleteKeyword(keyword.id)
                    renderKeywordRows(container)
                }
            }
            row.addView(removeButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(40)
            ))
            container.addView(row, matchWidth())
        }
        if (database.keywords().isEmpty()) {
            addText(container, "Aún no hay recursos añadidos.", 12, Color.rgb(160, 174, 188))
        }
    }

    private fun renderGroups(groups: org.json.JSONArray) {
        groupsContainer.removeAllViews()
        groupChecks.clear()
        for (index in 0 until groups.length()) {
            val item = groups.optJSONObject(index) ?: continue
            val id = item.optString("id")
            if (id.isBlank()) continue
            val check = CheckBox(this).apply {
                text = item.optString("name", "Grupo WhatsApp")
                setTextColor(Color.WHITE)
                textSize = 14f
                isChecked = item.optBoolean("selected")
            }
            groupChecks[id] = check
            groupsContainer.addView(check, matchWidth())
        }
        if (groupChecks.isEmpty()) {
            addText(groupsContainer, "No se han descubierto grupos todavía. Confirma que WhatsApp esté conectado y actualiza la lista.", 12, Color.rgb(160, 174, 188))
        }
    }

    private fun renderMatches() {
        matchesContainer.removeAllViews()
        val matches = database.matches()
        if (matches.isEmpty()) {
            addText(
                matchesContainer,
                "Todavía no hay coincidencias. Activa al menos un grupo y añade palabras de interés.",
                13,
                Color.rgb(160, 174, 188)
            )
            return
        }
        matches.forEach { hit ->
            val card = newCard()
            addText(card, "¡" + hit.requestedTerm + " encontrado!", 15, Color.rgb(93, 220, 167), true)
            addText(card, hit.sourceApp + " · " + hit.sourceGroup, 12, Color.rgb(202, 213, 222), true)
            addText(
                card,
                SimpleDateFormat("dd/MM/yyyy · HH:mm:ss", Locale.getDefault()).format(Date(hit.createdAt)),
                11,
                Color.rgb(145, 160, 174)
            )
            addText(card, hit.content, 13, Color.WHITE)
            addText(card, "Detectado: " + hit.detectedPhrase, 11, Color.rgb(93, 220, 167))
            matchesContainer.addView(card, matchWidth())
            addSpace(matchesContainer, 7)
        }
    }

    private fun pollBridge() {
        val token = tokenStore.read() ?: return
        if (pollBusy) return
        pollBusy = true
        worker.execute {
            try {
                val status = api.status(token)
                val incoming = api.messages(token, lastMessageCursor)
                val keywords = database.keywords()
                for (message in incoming) {
                    lastMessageCursor = maxOf(lastMessageCursor, message.receivedAt)
                    val hit = KeywordMatcher.findMatch(message.text, keywords) ?: continue
                    val sourceKey = message.groupJid + ":" + message.id
                    database.insertMatch(
                        sourceKey,
                        hit,
                        "WhatsApp local",
                        message.groupName,
                        message.text,
                        if (message.receivedAt > 0L) message.receivedAt else System.currentTimeMillis()
                    )
                }
                runOnUiThread {
                    statusLabel.text =
                        "Estado: " + status.optString("status", "desconocido") +
                        " · grupos " + status.optInt("selectedGroups") +
                        " · mensajes " + status.optInt("capturedMessages")
                    statusLabel.setTextColor(
                        if (status.optString("status") == "connected") Color.rgb(93, 220, 167)
                        else Color.rgb(255, 190, 100)
                    )
                    renderMatches()
                    pollBusy = false
                }
            } catch (error: Exception) {
                runOnUiThread {
                    statusLabel.text = "Estado: conector local no disponible"
                    statusLabel.setTextColor(Color.rgb(255, 190, 100))
                    pollBusy = false
                }
            }
        }
    }

    private fun startPolling() {
        if (pollRunning) return
        pollRunning = true
        handler.post(pollTask)
    }

    private fun stopPolling() {
        pollRunning = false
        handler.removeCallbacks(pollTask)
    }

    private fun performWithToken(action: (String) -> String) {
        val token = tokenInput.text.toString().trim()
        if (token.isBlank()) {
            showToast("Pega y guarda primero el token que muestra Termux")
            return
        }
        worker.execute {
            try {
                val message = action(token)
                runOnUiThread {
                    statusLabel.text = "Estado: " + message
                    statusLabel.setTextColor(Color.rgb(93, 220, 167))
                    pollBridge()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    statusLabel.text = "Error: " + (error.message ?: "no se pudo completar la acción")
                    statusLabel.setTextColor(Color.rgb(255, 150, 120))
                }
            }
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            showToast("No se pudo abrir el enlace")
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun newCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = rounded(Color.rgb(24, 34, 45), 16)
    }

    private fun addText(
        target: LinearLayout,
        value: String,
        size: Int,
        color: Int,
        bold: Boolean = false
    ): TextView {
        val view = TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        target.addView(view, matchWidth())
        addSpace(target, 5)
        return view
    }

    private fun addAction(
        target: LinearLayout,
        value: String,
        filled: Boolean = true,
        action: () -> Unit
    ) {
        val button = Button(this).apply {
            text = value
            textSize = 13f
            isAllCaps = false
            setTextColor(if (filled) Color.rgb(8, 24, 27) else Color.rgb(255, 177, 177))
            background = if (filled) rounded(Color.rgb(93, 220, 167), 12)
                else rounded(Color.rgb(48, 38, 43), 10)
            setOnClickListener { action() }
        }
        target.addView(button, matchWidth(dp(46)))
        addSpace(target, 5)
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
