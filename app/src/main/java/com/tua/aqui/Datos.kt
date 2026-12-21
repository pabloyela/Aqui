package com.tua.aqui

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Tipo(val etiqueta: String, val emoji: String, val color: Long) {
    CARRO("Carro", "🚗", 0xFFE53935),
    BASE("Hotel / base", "🏨", 0xFF1E88E5),
    CASA("Casa / persona", "🏠", 0xFF43A047),
    LUGAR("Lugar", "📍", 0xFFFB8C00);

    companion object {
        fun de(nombre: String): Tipo = entries.firstOrNull { it.name == nombre } ?: LUGAR
    }
}

data class Punto(
    val id: Long,
    val tipo: Tipo,
    val nombre: String,
    val lat: Double,
    val lng: Double,
    /** Precisión del GPS al guardar, en metros. 0 = marcado a mano en el mapa. */
    val precision: Float,
    val nota: String,
    val creado: Long,
    /** Cuándo llegó desde el otro aparato (0 = creado aquí). */
    val recibido: Long = 0L,
) {
    /** Para ordenar la bandeja: lo último que llegó o se creó, primero. */
    val reciente: Long get() = maxOf(creado, recibido)

    fun aJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("tipo", tipo.name)
        .put("nombre", nombre)
        .put("lat", lat)
        .put("lng", lng)
        .put("precision", precision.toDouble())
        .put("nota", nota)
        .put("creado", creado)
        .put("recibido", recibido)

    companion object {
        fun desdeJson(o: JSONObject) = Punto(
            id = o.getLong("id"),
            tipo = Tipo.de(o.optString("tipo")),
            nombre = o.optString("nombre"),
            lat = o.getDouble("lat"),
            lng = o.getDouble("lng"),
            precision = o.optDouble("precision", 0.0).toFloat(),
            nota = o.optString("nota"),
            creado = o.optLong("creado", System.currentTimeMillis()),
            recibido = o.optLong("recibido", 0L),
        )
    }
}

/** Guarda los puntos en un archivo JSON privado de la app. */
class Almacen private constructor(context: Context) {
    val puntos = mutableStateListOf<Punto>()
    private val carpeta = context.filesDir
    private val archivo = File(carpeta, "puntos.json")

    init {
        cargar()
    }

    private fun cargar() {
        if (!archivo.exists()) return
        try {
            val arr = JSONArray(archivo.readText())
            for (i in 0 until arr.length()) puntos.add(Punto.desdeJson(arr.getJSONObject(i)))
        } catch (_: Exception) {
            // Archivo dañado: se conserva una copia para no perderlo.
            archivo.copyTo(File(carpeta, "puntos-danado-${System.currentTimeMillis()}.json"), overwrite = true)
        }
    }

    private fun escribir() {
        val arr = JSONArray()
        puntos.forEach { arr.put(it.aJson()) }
        val tmp = File(carpeta, "puntos.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(archivo)
    }

    /** Agrega o actualiza. Si es un carro nuevo, reemplaza al carro anterior. */
    fun guardar(p: Punto, reemplazarCarro: Boolean) {
        if (reemplazarCarro && p.tipo == Tipo.CARRO) {
            puntos.removeAll { it.tipo == Tipo.CARRO && it.id != p.id }
        }
        val i = puntos.indexOfFirst { it.id == p.id }
        if (i >= 0) puntos[i] = p else puntos.add(p)
        escribir()
    }

    fun borrar(id: Long) {
        puntos.removeAll { it.id == id }
        escribir()
    }

    companion object {
        private var unico: Almacen? = null

        /** Uno solo para toda la app: con dos copias, una podría borrar los puntos de la otra. */
        @Synchronized
        fun de(context: Context): Almacen = unico ?: Almacen(context.applicationContext).also { unico = it }
    }
}

private val formatoFecha = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.forLanguageTag("es-GT"))
private val formatoHora = SimpleDateFormat("d MMM h:mm a", Locale.forLanguageTag("es-GT"))

fun fecha(ms: Long): String = formatoFecha.format(Date(ms))
fun fechaCorta(ms: Long): String = formatoHora.format(Date(ms))

fun distanciaTexto(metros: Float): String =
    if (metros < 1000f) "${metros.toInt()} m"
    else String.format(Locale.US, "%.1f km", metros / 1000f)

fun nombrePorDefecto(tipo: Tipo): String = when (tipo) {
    Tipo.CARRO -> "Carro"
    Tipo.BASE -> "Hotel"
    else -> ""
}
