package com.tua.aqui

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class Rol(val etiqueta: String, val emoji: String) {
    TELEFONO("Teléfono", "📱"),
    CARRO("Carro", "🚘");

    val otro: Rol get() = if (this == TELEFONO) CARRO else TELEFONO
}

/** Puntos que llegaron del otro aparato. */
data class Llegada(val origen: Rol, val puntos: List<Punto>)

/**
 * Enlace entre el teléfono y el carro.
 *
 * Los dos aparatos comparten un código de 12 letras. Con ese código se calcula
 * un canal privado en ntfy.sh (servicio gratuito de mensajes) y una llave AES-256.
 * Los puntos viajan cifrados: ntfy.sh solo ve texto ilegible, y guarda los mensajes
 * unas 12 horas, así que llegan aunque el otro aparato esté apagado al enviarlos.
 */
class Enlace private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("enlace", Context.MODE_PRIVATE)

    var codigo by mutableStateOf(prefs.getString("codigo", null))
        private set
    var rol by mutableStateOf(Rol.entries.firstOrNull { it.name == prefs.getString("rol", null) } ?: Rol.TELEFONO)
        private set
    var servidor by mutableStateOf(prefs.getString("servidor", null) ?: SERVIDOR_POR_DEFECTO)
        private set
    var ultimaRevision by mutableStateOf(prefs.getLong("ultimaRevision", 0L))
        private set
    var abrirWaze by mutableStateOf(prefs.getBoolean("abrirWaze", false))
        private set

    fun cambiarAbrirWaze(v: Boolean) {
        abrirWaze = v
        prefs.edit().putBoolean("abrirWaze", v).apply()
    }

    val vinculado: Boolean get() = codigo != null

    /** Mensajes ya recibidos, para no avisar dos veces lo mismo. */
    private val vistos: LinkedHashSet<String> =
        LinkedHashSet((prefs.getString("vistos", null) ?: "").split(",").filter { it.isNotBlank() })

    /** Puntos recibidos hace poco y cuándo. */
    private val recientes: HashMap<String, Long> = HashMap<String, Long>().apply {
        (prefs.getString("recientes", null) ?: "").split(";").forEach { e ->
            val k = e.substringBeforeLast("=", "")
            val t = e.substringAfterLast("=", "").toLongOrNull()
            if (k.isNotEmpty() && t != null) put(k, t)
        }
    }

    private val miId: String = prefs.getString("miId", null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString("miId", it).apply() }

    fun cambiarRol(r: Rol) {
        rol = r
        prefs.edit().putString("rol", r.name).apply()
    }

    fun cambiarServidor(s: String) {
        val limpio = s.trim().trimEnd('/').ifBlank { SERVIDOR_POR_DEFECTO }
        servidor = limpio
        prefs.edit().putString("servidor", limpio).apply()
    }

    /** Devuelve true si el código es válido y quedó guardado. */
    fun vincular(texto: String): Boolean {
        val c = normalizar(texto) ?: return false
        codigo = c
        prefs.edit().putString("codigo", c).remove("ultimoId").apply()
        return true
    }

    fun desvincular() {
        codigo = null
        prefs.edit().remove("codigo").remove("ultimoId").apply()
    }

    // ---------------------------------------------------------------- red
    // Estas funciones hacen conexiones: llamarlas fuera del hilo principal.

    /** Envía puntos al otro aparato. Devuelve true si todo salió bien. */
    fun enviar(puntos: List<Punto>): Boolean {
        if (codigo == null || puntos.isEmpty()) return false
        return puntos.chunked(6).all { grupo ->
            val json = JSONObject()
                .put("v", 1)
                .put("de", miId)
                .put("rol", rol.name)
                .put("puntos", JSONArray().apply { grupo.forEach { put(it.aJson()) } })
            try {
                val con = URL("$servidor/${tema()}").openConnection() as HttpURLConnection
                con.requestMethod = "POST"
                con.doOutput = true
                con.connectTimeout = 10000
                con.readTimeout = 10000
                con.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                con.outputStream.use { it.write(cifrar(json.toString()).toByteArray()) }
                val ok = con.responseCode in 200..299
                con.disconnect()
                ok
            } catch (_: Exception) {
                false
            }
        }
    }

    /** Trae lo que el otro aparato mandó desde la última revisión. */
    @Synchronized
    fun recibir(): List<Llegada> {
        if (codigo == null) return emptyList()
        val desde = prefs.getString("ultimoId", null) ?: "12h"
        val llegadas = mutableListOf<Llegada>()
        try {
            val url = "$servidor/${tema()}/json?poll=1&since=${URLEncoder.encode(desde, "UTF-8")}"
            val con = URL(url).openConnection() as HttpURLConnection
            con.connectTimeout = 10000
            con.readTimeout = 15000
            if (con.responseCode !in 200..299) {
                con.disconnect(); return emptyList()
            }
            var ultimo: String? = null
            con.inputStream.bufferedReader().useLines { lineas ->
                lineas.forEach { linea ->
                    val m = try { JSONObject(linea) } catch (_: Exception) { return@forEach }
                    if (m.optString("event") != "message") return@forEach
                    val idMensaje = m.optString("id")
                    ultimo = idMensaje.ifBlank { ultimo }
                    // Un mismo mensaje puede volver a llegar: solo cuenta la primera vez
                    if (idMensaje.isNotBlank() && !vistos.add(idMensaje)) return@forEach
                    val claro = descifrar(m.optString("message")) ?: return@forEach
                    val o = try { JSONObject(claro) } catch (_: Exception) { return@forEach }
                    if (o.optString("de") == miId) return@forEach // lo mandé yo
                    val origen = Rol.entries.firstOrNull { it.name == o.optString("rol") } ?: rol.otro
                    val arr = o.optJSONArray("puntos") ?: return@forEach
                    val pts = (0 until arr.length()).mapNotNull {
                        try { Punto.desdeJson(arr.getJSONObject(it)) } catch (_: Exception) { null }
                    }
                    // El mismo punto repetido en pocos minutos tampoco se vuelve a avisar
                    val nuevos = pts.filter { p ->
                        val k = "${p.id}|${p.lat}|${p.lng}"
                        val antes = recientes[k]
                        recientes[k] = System.currentTimeMillis()
                        antes == null || System.currentTimeMillis() - antes > 10 * 60_000L
                    }
                    if (nuevos.isNotEmpty()) llegadas.add(Llegada(origen, nuevos))
                }
            }
            con.disconnect()
            val ahora = System.currentTimeMillis()
            prefs.edit().apply {
                ultimo?.let { putString("ultimoId", it) }
                putString("vistos", vistos.toList().takeLast(200).joinToString(","))
                putString("recientes", recientes.entries.filter { System.currentTimeMillis() - it.value < 10 * 60_000L }
                    .joinToString(";") { it.key + "=" + it.value })
                putLong("ultimaRevision", ahora)
            }.apply()
            ultimaRevision = ahora
        } catch (_: Exception) {
            // Sin internet: se intenta en la siguiente vuelta.
        }
        return llegadas
    }

    // ---------------------------------------------------------------- cifrado

    private fun sha256(texto: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(texto.toByteArray())

    private fun tema(): String =
        "aqui-" + sha256("tema:$codigo").joinToString("") { "%02x".format(it) }.take(32)

    private fun llave() = SecretKeySpec(sha256("llave:$codigo"), "AES")

    private fun cifrar(texto: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, llave(), GCMParameterSpec(128, iv))
        val datos = c.doFinal(texto.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + datos, Base64.NO_WRAP)
    }

    private fun descifrar(b64: String): String? = try {
        val todo = Base64.decode(b64, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, todo, 0, 12))
        String(c.doFinal(todo, 12, todo.size - 12), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    companion object {
        private var unico: Enlace? = null

        /** Uno solo para toda la app: lo comparten la pantalla y el aviso a Copiloto. */
        @Synchronized
        fun de(context: Context): Enlace = unico ?: Enlace(context.applicationContext).also { unico = it }

        const val SERVIDOR_POR_DEFECTO = "https://ntfy.sh"
        private const val LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // sin 0/O ni 1/I

        fun nuevoCodigo(): String {
            val r = SecureRandom()
            return (1..12).map { LETRAS[r.nextInt(LETRAS.length)] }.joinToString("")
        }

        fun normalizar(texto: String): String? {
            val c = texto.uppercase().filter { it in LETRAS }
            return if (c.length == 12) c else null
        }

        fun formatear(c: String) = c.chunked(4).joinToString("-")
    }
}
