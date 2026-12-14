package com.tua.aqui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pantalla "volver": flecha que apunta al punto y distancia. Funciona sin internet. */
@Composable
fun PantallaBrujula(p: Punto, ubic: Location?, onVolver: () -> Unit) {
    val ctx = LocalContext.current
    val vista = LocalView.current

    // Mantener la pantalla encendida mientras camino
    DisposableEffect(Unit) {
        vista.keepScreenOn = true
        onDispose { vista.keepScreenOn = false }
    }

    var rumboTelefono by remember { mutableFloatStateOf(0f) } // respecto al norte magnético
    var hayBrujula by remember { mutableStateOf(true) }
    var calibrar by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) {
            hayBrujula = false
            onDispose { }
        } else {
            val rot = FloatArray(9)
            val ori = FloatArray(3)
            var primero = true
            val oyente = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rot, e.values)
                    SensorManager.getOrientation(rot, ori)
                    val nuevo = Math.toDegrees(ori[0].toDouble()).toFloat()
                    rumboTelefono = if (primero) nuevo else suavizar(rumboTelefono, nuevo)
                    primero = false
                }

                override fun onAccuracyChanged(s: Sensor, precision: Int) {
                    calibrar = precision <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
                }
            }
            sm.registerListener(oyente, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sm.unregisterListener(oyente) }
        }
    }

    val conf = LocalConfiguration.current
    val horizontal = conf.screenWidthDp > conf.screenHeightDp

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            BarraSuperior(p.nombre.ifBlank { p.tipo.etiqueta }, onVolver)
            if (ubic == null) {
                Text("Buscando tu ubicación…", fontSize = 22.sp, modifier = Modifier.padding(32.dp))
                return@Column
            }

            val destino = ubic.hacia(p)
            val distancia = ubic.distanceTo(destino)
            val rumboDestino = ubic.bearingTo(destino) // respecto al norte verdadero
            val declinacion = GeomagneticField(
                ubic.latitude.toFloat(), ubic.longitude.toFloat(),
                ubic.altitude.toFloat(), System.currentTimeMillis(),
            ).declination
            val angulo = rumboDestino - (rumboTelefono + declinacion)
            val llegaste = distancia <= maxOf(10f, ubic.accuracy)

            val dibujo: @Composable (Modifier) -> Unit = { mod ->
                Box(mod, contentAlignment = Alignment.Center) {
                    if (hayBrujula && !llegaste) {
                        Flecha(angulo)
                    } else if (llegaste) {
                        Text(p.tipo.emoji, fontSize = 110.sp)
                    } else {
                        Text(
                            "Este aparato no tiene brújula.\nCamina hacia el ${puntoCardinal(rumboDestino)}.",
                            textAlign = TextAlign.Center, fontSize = 18.sp,
                        )
                    }
                }
            }
            val textos: @Composable () -> Unit = {
                Text(
                    if (llegaste) "¡Ya llegaste!" else distanciaTexto(distancia),
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (llegaste) Color(0xFF66BB6A) else MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    if (llegaste) "Está a tu alrededor, a unos metros." else "hacia el ${puntoCardinal(rumboDestino)}",
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (calibrar && hayBrujula) {
                    Text(
                        "La brújula necesita calibrarse: mueve el aparato dibujando un 8 en el aire.",
                        color = Color(0xFFFFCA28), fontSize = 15.sp, textAlign = TextAlign.Center,
                    )
                }
                Text(
                    "Sostén el teléfono acostado, con la pantalla hacia arriba.  ·  GPS ±${ubic.accuracy.toInt()} m",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (p.nota.isNotBlank()) {
                    Text(p.nota, fontSize = 17.sp, textAlign = TextAlign.Center)
                }
            }

            if (horizontal) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dibujo(Modifier.fillMaxHeight().aspectRatio(1f))
                    Spacer(Modifier.width(32.dp))
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        textos()
                        Spacer(Modifier.height(8.dp))
                        BotonGrande("🚙  Ir en Waze", Color(0xFF00A3D9)) { irEnWaze(ctx, p) }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(Modifier.height(8.dp))
                    textos()
                    dibujo(Modifier.size(290.dp))
                    Spacer(Modifier.weight(1f))
                    BotonGrande("🚶  Ruta a pie en Google Maps", Color(0xFF1E88E5)) { irAPieGoogleMaps(ctx, p) }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Flecha(angulo: Float) {
    val anillo = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxSize()) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(anillo, radius = r - 6.dp.toPx(), center = c, style = Stroke(width = 6.dp.toPx()))
        rotate(angulo, pivot = c) {
            val flecha = Path().apply {
                moveTo(c.x, c.y - r * 0.78f)              // punta
                lineTo(c.x + r * 0.42f, c.y + r * 0.10f)
                lineTo(c.x + r * 0.15f, c.y + r * 0.02f)
                lineTo(c.x + r * 0.15f, c.y + r * 0.62f)
                lineTo(c.x - r * 0.15f, c.y + r * 0.62f)
                lineTo(c.x - r * 0.15f, c.y + r * 0.02f)
                lineTo(c.x - r * 0.42f, c.y + r * 0.10f)
                close()
            }
            drawPath(flecha, Color(0xFFFF7043))
            drawPath(flecha, Color.White, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

/** Filtro suave para que la flecha no tiemble, cuidando el salto de 359° a 0°. */
private fun suavizar(viejo: Float, nuevo: Float): Float {
    val diff = ((nuevo - viejo + 540f) % 360f) - 180f
    var r = viejo + diff * 0.18f
    if (r > 180f) r -= 360f
    if (r < -180f) r += 360f
    return r
}

private fun puntoCardinal(grados: Float): String {
    val g = (grados + 360f) % 360f
    val nombres = listOf("norte", "noreste", "este", "sureste", "sur", "suroeste", "oeste", "noroeste")
    return nombres[((g + 22.5f) / 45f).toInt() % 8]
}
