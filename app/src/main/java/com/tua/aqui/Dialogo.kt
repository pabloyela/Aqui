package com.tua.aqui

import android.location.Location
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Qué se va a guardar: un punto nuevo (con GPS o marcado en el mapa) o editar uno existente. */
data class Dialogo(
    val tipo: Tipo,
    val fijo: Pair<Double, Double>? = null,
    val editar: Punto? = null,
    val nombre: String? = null,
    val recibida: Boolean = false,
)

@Composable
fun DialogoGuardar(
    d: Dialogo,
    ubic: Location?,
    /** Texto del botón para guardar y mandar al otro aparato; null si no hay enlace. */
    textoEnviar: String?,
    onCancelar: () -> Unit,
    onGuardar: (Punto, Boolean) -> Unit,
) {
    var tipo by remember { mutableStateOf(d.editar?.tipo ?: d.tipo) }
    var nombre by remember { mutableStateOf(d.editar?.nombre ?: d.nombre ?: nombrePorDefecto(d.tipo)) }
    var nota by remember { mutableStateOf(d.editar?.nota ?: "") }
    val usaGps = d.editar == null && d.fijo == null

    val titulo = when {
        d.editar != null -> "Editar punto"
        d.recibida -> "Guardar ubicación recibida"
        d.fijo != null -> "Guardar este sitio"
        tipo == Tipo.CARRO -> "Guardar dónde estacioné"
        else -> "Guardar dónde estoy"
    }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Tipo, en dos filas de botones grandes
                Tipo.entries.chunked(2).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fila.forEach { t ->
                            val sel = t == tipo
                            val alTocar = {
                                if (nombre == nombrePorDefecto(tipo)) nombre = nombrePorDefecto(t)
                                tipo = t
                            }
                            if (sel) {
                                Button(onClick = alTocar, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
                                    Text("${t.emoji} ${t.etiqueta}", fontSize = 13.sp, maxLines = 1)
                                }
                            } else {
                                OutlinedButton(onClick = alTocar, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
                                    Text("${t.emoji} ${t.etiqueta}", fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre") },
                    placeholder = { Text("Ej.: Casa de Ana, Parque central") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nota,
                    onValueChange = { nota = it },
                    label = { Text("Nota (opcional)") },
                    placeholder = { Text("Ej.: Nivel S2, columna B7") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                when {
                    usaGps -> IndicadorPrecision(ubic)
                    d.fijo != null -> Text(if (d.recibida) "Ubicación compartida desde otra app." else "Sitio marcado en el mapa.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (tipo == Tipo.CARRO && d.editar == null) {
                    Text(
                        "Reemplaza la ubicación anterior del carro.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            val construir: () -> Punto = {
                val ahora = System.currentTimeMillis()
                val nom = nombre.trim().ifBlank { "${tipo.etiqueta} ${fechaCorta(ahora)}" }
                when {
                    d.editar != null -> d.editar.copy(tipo = tipo, nombre = nom, nota = nota.trim())
                    d.fijo != null -> Punto(ahora, tipo, nom, d.fijo.first, d.fijo.second, 0f, nota.trim(), ahora)
                    else -> {
                        val u = ubic!!
                        Punto(ahora, tipo, nom, u.latitude, u.longitude, u.accuracy, nota.trim(), ahora)
                    }
                }
            }
            val listo = !usaGps || ubic != null
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (textoEnviar != null) {
                    Button(
                        enabled = listo,
                        onClick = { onGuardar(construir(), true) },
                        modifier = Modifier.height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B9A), contentColor = Color.White),
                    ) { Text(textoEnviar, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancelar) { Text("Cancelar") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = listo,
                        onClick = { onGuardar(construir(), false) },
                        modifier = Modifier.height(48.dp),
                    ) { Text(if (textoEnviar != null) "Solo guardar" else "Guardar", fontSize = 16.sp) }
                }
            }
        },
    )
}

@Composable
private fun IndicadorPrecision(ubic: Location?) {
    if (ubic == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text("Buscando señal GPS…", fontSize = 14.sp)
        }
        return
    }
    val prec = ubic.accuracy
    val edadSeg = (SystemClock.elapsedRealtimeNanos() - ubic.elapsedRealtimeNanos) / 1_000_000_000L
    val (color, texto) = when {
        prec <= 15f -> Color(0xFF66BB6A) to "Precisión: ±${prec.toInt()} m (buena)"
        prec <= 30f -> Color(0xFFFFCA28) to "Precisión: ±${prec.toInt()} m (regular)"
        else -> Color(0xFFEF5350) to "Señal débil: ±${prec.toInt()} m. Espera unos segundos o agrega una nota de referencia."
    }
    Column {
        Text(texto, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        if (edadSeg > 60) {
            Text(
                "La última ubicación es de hace ${edadSeg / 60} min; puede no ser exacta.",
                color = Color(0xFFFFCA28), fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
