package com.tua.aqui

import android.content.Intent
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

/** Ubicación que llegó desde otra app (WhatsApp, Google Maps, Waze, un mensaje...). */
data class Recibida(val lat: Double, val lng: Double, val nombre: String)

/**
 * Busca coordenadas en lo que otra app nos mandó.
 * Llamar fuera del hilo principal: los enlaces cortos (maps.app.goo.gl) se resuelven por internet.
 */
fun analizarRecibido(intent: Intent): Recibida? {
    val texto = when (intent.action) {
        Intent.ACTION_VIEW -> intent.dataString
        Intent.ACTION_SEND -> listOfNotNull(
            intent.getStringExtra(Intent.EXTRA_SUBJECT),
            intent.getStringExtra(Intent.EXTRA_TEXT),
        ).joinToString("\n")
        else -> null
    } ?: return null
    if (texto.isBlank()) return null

    // 1) Coordenadas escritas directamente en el texto o en los enlaces
    buscarCoordenadas(texto)?.let { (lat, lng) ->
        return Recibida(lat, lng, nombreDe(texto))
    }

    // 2) Enlaces cortos: se siguen las redirecciones hasta encontrar coordenadas
    val enlaces = Regex("https?://\\S+").findAll(texto).map { it.value.trimEnd(')', '.', ',') }.toList()
    for (enlace in enlaces) {
        for (url in seguirRedirecciones(enlace)) {
            buscarCoordenadas(url)?.let { (lat, lng) ->
                return Recibida(lat, lng, nombreDe(texto).ifBlank { nombreDeUrl(url) })
            }
        }
    }
    return null
}

private const val NUM = "(-?\\d{1,3}(?:\\.\\d+)?)"

private val PATRONES = listOf(
    Regex("!3d$NUM!4d$NUM"),                                                    // Google Maps, lugar exacto
    Regex("[?&](?:q|query|ll|destination|daddr|center|sll)=(?:loc:)?$NUM,\\s*$NUM"), // ?q=lat,lng (Maps, Waze, Aquí)
    Regex("geo:$NUM,$NUM"),                                                     // geo:lat,lng
    Regex("@$NUM,$NUM"),                                                        // .../@lat,lng,17z
    Regex("(-?\\d{1,2}\\.\\d{3,}),\\s*(-?\\d{1,3}\\.\\d{3,})"),                  // "14.6349, -90.5069" suelto
)

fun buscarCoordenadas(texto: String): Pair<Double, Double>? {
    val limpio = try { URLDecoder.decode(texto, "UTF-8") } catch (_: Exception) { texto }
    for (patron in PATRONES) {
        for (m in patron.findAll(limpio)) {
            val lat = m.groupValues[1].toDoubleOrNull() ?: continue
            val lng = m.groupValues[2].toDoubleOrNull() ?: continue
            if (lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)) return lat to lng
        }
    }
    return null
}

/** Primer renglón que no sea un enlace, o la etiqueta de un geo:...(Nombre). */
private fun nombreDe(texto: String): String {
    val limpio = try { URLDecoder.decode(texto, "UTF-8") } catch (_: Exception) { texto }
    Regex("geo:[^(]*\\(([^)]+)\\)").find(limpio)?.let { return it.groupValues[1].trim() }
    return texto.lines()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() && !it.contains("://") && !it.startsWith("geo:") && buscarCoordenadas(it) == null }
        ?.removeSuffix(":")
        ?.take(60)
        ?: ""
}

/** De ".../maps/place/Parque+Central/@..." saca "Parque Central". */
private fun nombreDeUrl(url: String): String {
    val m = Regex("/place/([^/@]+)").find(url) ?: return ""
    return try { URLDecoder.decode(m.groupValues[1], "UTF-8").trim() } catch (_: Exception) { "" }
}

/** Devuelve el enlace original y cada dirección a la que redirige (máximo 6 saltos). */
private fun seguirRedirecciones(inicio: String): List<String> {
    val visitadas = mutableListOf(inicio)
    var actual = inicio
    repeat(6) {
        val siguiente = try {
            val con = URL(actual).openConnection() as HttpURLConnection
            con.instanceFollowRedirects = false
            con.connectTimeout = 8000
            con.readTimeout = 8000
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Aqui/1.1")
            val codigo = con.responseCode
            val destino = if (codigo in 300..399) con.getHeaderField("Location") else null
            con.disconnect()
            destino?.let { URL(URL(actual), it).toString() }
        } catch (_: Exception) {
            null
        } ?: return visitadas
        visitadas.add(siguiente)
        if (buscarCoordenadas(siguiente) != null) return visitadas
        actual = siguiente
    }
    return visitadas
}
