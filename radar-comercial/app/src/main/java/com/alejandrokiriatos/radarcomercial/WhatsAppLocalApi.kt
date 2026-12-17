package com.alejandrokiriatos.radarcomercial

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class LocalWhatsAppMessage(
    val id: String,
    val groupJid: String,
    val groupName: String,
    val senderJid: String,
    val text: String,
    val receivedAt: Long
)

class WhatsAppLocalApi {
    companion object {
        private const val BASE_URL = "http://127.0.0.1:8765"
    }

    fun health(): JSONObject = request("GET", "/health", null, null)
    fun status(token: String): JSONObject = request("GET", "/v1/status", token, null)
    fun connect(token: String): JSONObject = request("POST", "/v1/connect", token, JSONObject())
    fun qr(token: String): String = request("GET", "/v1/qr", token, null).getString("dataUrl")

    fun pairingCode(token: String, phoneNumber: String): String {
        val body = JSONObject().put("phoneNumber", phoneNumber)
        return request("POST", "/v1/pairing-code", token, body).getString("code")
    }

    fun groups(token: String): JSONArray =
        request("GET", "/v1/groups", token, null).optJSONArray("groups") ?: JSONArray()

    fun saveGroupSelection(token: String, groupIds: List<String>): JSONObject {
        val body = JSONObject().put("groupIds", JSONArray(groupIds))
        return request("POST", "/v1/groups/selection", token, body)
    }

    fun messages(token: String, after: Long): List<LocalWhatsAppMessage> {
        val result = request("GET", "/v1/messages?after=$after", token, null)
        val rows = result.optJSONArray("messages") ?: JSONArray()
        return buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val text = item.optString("text").trim()
                if (text.isBlank()) continue
                add(LocalWhatsAppMessage(
                    id = item.optString("id"),
                    groupJid = item.optString("groupJid"),
                    groupName = item.optString("groupName", "Grupo WhatsApp"),
                    senderJid = item.optString("senderJid"),
                    text = text.take(4000),
                    receivedAt = item.optLong("receivedAt")
                ))
            }
        }
    }

    fun logout(token: String): JSONObject = request("POST", "/v1/logout", token, JSONObject())

    private fun request(method: String, path: String, token: String?, body: JSONObject?): JSONObject {
        val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 3500
            readTimeout = 5500
            useCaches = false
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val reason = try { JSONObject(response).optString("error") } catch (_: Exception) { "" }
                throw IOException("Conector local HTTP $code: " + reason.ifBlank { "sin respuesta" })
            }
            return if (response.isBlank()) JSONObject() else JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }
}
