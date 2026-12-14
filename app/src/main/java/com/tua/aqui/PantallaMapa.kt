@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tua.aqui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.location.Location
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

// Mapa gratuito de OpenStreetMap servido por OpenFreeMap (sin cuenta ni API key).
private const val ESTILO = "https://tiles.openfreemap.org/styles/liberty"
private const val FUENTE = "puntos"
private const val CAPA = "capa-puntos"
private val CIUDAD_GUATEMALA = LatLng(14.6349, -90.5069)

@SuppressLint("MissingPermission")
@Composable
fun PantallaMapa(
    lifecycle: Lifecycle,
    puntos: List<Punto>,
    ubic: Location?,
    permiso: Boolean,
    enfocar: Punto?,
    onEnfocado: () -> Unit,
    onTocarPunto: (Long) -> Unit,
    onMantener: (Double, Double) -> Unit,
    onEstacione: () -> Unit,
    onNuevo: () -> Unit,
    onLista: () -> Unit,
    onIrAlCarro: (Long) -> Unit,
    onPedirPermiso: () -> Unit,
    onAjustes: () -> Unit,
) {
    val ctx = LocalContext.current
    val tocar by rememberUpdatedState(onTocarPunto)
    val mantener by rememberUpdatedState(onMantener)

    var mapa by remember { mutableStateOf<MapLibreMap?>(null) }
    var estilo by remember { mutableStateOf<Style?>(null) }
    var centrado by remember { mutableStateOf(false) }

    val mapView = remember {
        MapView(ctx).apply {
            onCreate(null)
            getMapAsync { m ->
                m.cameraPosition = CameraPosition.Builder().target(CIUDAD_GUATEMALA).zoom(12.0).build()
                m.uiSettings.isCompassEnabled = true
                m.uiSettings.isRotateGesturesEnabled = true
                m.setStyle(Style.Builder().fromUri(ESTILO)) { s ->
                    Tipo.entries.forEach { s.addImage("ic_${it.name}", iconoMarcador(ctx, it)) }
                    s.addSource(GeoJsonSource(FUENTE))
                    s.addLayer(
                        SymbolLayer(CAPA, FUENTE).withProperties(
                            PropertyFactory.iconImage(Expression.get("icono")),
                            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                            PropertyFactory.iconAllowOverlap(true),
                            PropertyFactory.iconIgnorePlacement(true),
                            PropertyFactory.textField(Expression.get("nombre")),
                            PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                            PropertyFactory.textSize(13f),
                            PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                            PropertyFactory.textOffset(arrayOf(0f, 0.3f)),
                            PropertyFactory.textColor("#1B1B1B"),
                            PropertyFactory.textHaloColor("#FFFFFF"),
                            PropertyFactory.textHaloWidth(1.6f),
                            PropertyFactory.textOptional(true),
                        )
                    )
                    estilo = s
                }
                m.addOnMapClickListener { latLng ->
                    val p = m.projection.toScreenLocation(latLng)
                    val r = 22f * ctx.resources.displayMetrics.density
                    val caja = RectF(p.x - r, p.y - r * 2, p.x + r, p.y + r / 2)
                    val id = m.queryRenderedFeatures(caja, CAPA).firstOrNull()
                        ?.getNumberProperty("id")?.toLong()
                    if (id != null) {
                        tocar(id); true
                    } else false
                }
                m.addOnMapLongClickListener { latLng ->
                    mantener(latLng.latitude, latLng.longitude); true
                }
                mapa = m
            }
        }
    }

    // Ciclo de vida del mapa
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    // Dibujar los puntos cada vez que cambian
    val lista = puntos.toList()
    LaunchedEffect(lista, estilo) {
        val s = estilo ?: return@LaunchedEffect
        val features = lista.map { p ->
            Feature.fromGeometry(Point.fromLngLat(p.lng, p.lat)).apply {
                addNumberProperty("id", p.id)
                addStringProperty("icono", "ic_${p.tipo.name}")
                addStringProperty("nombre", p.nombre)
            }
        }
        s.getSourceAs<GeoJsonSource>(FUENTE)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    // Punto azul con la dirección hacia donde apunta el teléfono
    LaunchedEffect(permiso, estilo) {
        val m = mapa ?: return@LaunchedEffect
        val s = estilo ?: return@LaunchedEffect
        if (!permiso || !tienePermiso(ctx)) return@LaunchedEffect
        val lc = m.locationComponent
        if (!lc.isLocationComponentActivated) {
            lc.activateLocationComponent(LocationComponentActivationOptions.builder(ctx, s).build())
        }
        lc.isLocationComponentEnabled = true
        lc.renderMode = RenderMode.COMPASS
    }

    // Centrar en mi ubicación la primera vez
    LaunchedEffect(ubic != null, mapa) {
        val m = mapa ?: return@LaunchedEffect
        val u = ubic ?: return@LaunchedEffect
        if (!centrado && enfocar == null) {
            m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(u.latitude, u.longitude), 16.0))
            centrado = true
        }
    }

    // "Ver en el mapa" desde el detalle
    LaunchedEffect(enfocar, mapa) {
        val m = mapa ?: return@LaunchedEffect
        val p = enfocar ?: return@LaunchedEffect
        centrado = true
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(p.lat, p.lng), 17.0), 700)
        onEnfocado()
    }

    val carro = puntos.firstOrNull { it.tipo == Tipo.CARRO }
    val conf = LocalConfiguration.current
    val horizontal = conf.screenWidthDp > conf.screenHeightDp

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        // Botones redondos: a la derecha en vertical, a la izquierda en horizontal (radio del carro)
        Column(
            Modifier
                .align(if (horizontal) Alignment.TopStart else Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BotonRedondo(Icons.AutoMirrored.Filled.List, "Mis puntos", onLista)
            BotonRedondo(Icons.Filled.MyLocation, "Mi ubicación") {
                val u = ubic
                val m = mapa
                if (u != null && m != null) {
                    m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(u.latitude, u.longitude), 17.0), 600)
                } else if (!permiso) onPedirPermiso()
            }
            BotonRedondo(Icons.Filled.Share, "Compartir dónde estoy") {
                val u = ubic
                if (u != null) {
                    compartirUbicacion(ctx, "Aquí estoy", u.latitude, u.longitude)
                } else if (!permiso) {
                    onPedirPermiso()
                } else {
                    Toast.makeText(ctx, "Todavía buscando tu ubicación…", Toast.LENGTH_SHORT).show()
                }
            }
            BotonRedondo(Icons.Filled.Settings, "Teléfono y carro", onAjustes)
        }

        if (!permiso) {
            Surface(
                onClick = onPedirPermiso,
                shape = RoundedCornerShape(14.dp),
                color = Color(0xEE3A1F1F),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 90.dp, end = 90.dp),
            ) {
                Text(
                    "Sin permiso de ubicación. Toca aquí para darlo.",
                    color = Color.White,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        val botonCarro: @Composable (Modifier) -> Unit = { mod ->
            if (carro != null) {
                val dist = ubic?.distanciaA(carro)
                Button(
                    onClick = { onIrAlCarro(carro.id) },
                    modifier = mod.height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238), contentColor = Color.White),
                ) {
                    Text(
                        "🧭  ¿Dónde está mi carro?" + (dist?.let { "  ·  ${distanciaTexto(it)}" } ?: ""),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        val botonEstacione: @Composable (Modifier) -> Unit = { mod ->
            Button(
                onClick = onEstacione,
                modifier = mod.height(64.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
            ) {
                Text("🚗  Estacioné aquí", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        val botonPunto: @Composable (Modifier) -> Unit = { mod ->
            Button(
                onClick = onNuevo,
                modifier = mod.height(64.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("+ Punto", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        val pista: @Composable () -> Unit = {
            if (puntos.isEmpty()) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xCC1E2228)) {
                    Text(
                        "Mantén presionado el mapa para marcar otro sitio",
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        if (horizontal) {
            // Radio del carro: panel de botones grandes a la derecha
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(320.dp)
                    .systemBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                botonCarro(Modifier.fillMaxWidth())
                botonEstacione(Modifier.fillMaxWidth())
                botonPunto(Modifier.fillMaxWidth())
                pista()
            }
        } else {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                botonCarro(Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    botonEstacione(Modifier.weight(1.5f))
                    botonPunto(Modifier.weight(1f))
                }
                pista()
            }
        }
    }
}

@Composable
private fun BotonRedondo(icono: ImageVector, descripcion: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xEE1E2228),
        contentColor = Color.White,
        shadowElevation = 4.dp,
        modifier = Modifier.size(54.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = descripcion, modifier = Modifier.size(28.dp))
        }
    }
}

/** Dibuja el pin de cada tipo: gota de color con borde blanco y su emoji. */
private fun iconoMarcador(ctx: Context, tipo: Tipo): Bitmap {
    val d = ctx.resources.displayMetrics.density
    val w = (42 * d).toInt()
    val h = (54 * d).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = w / 2f
    val r = w / 2f - 3 * d
    val cy = r + 3 * d

    val forma = Path().apply {
        addCircle(cx, cy, r, Path.Direction.CW)
        val punta = Path().apply {
            moveTo(cx - r * 0.62f, cy + r * 0.78f)
            lineTo(cx, h - 2 * d)
            lineTo(cx + r * 0.62f, cy + r * 0.78f)
            close()
        }
        op(punta, Path.Op.UNION)
    }
    val relleno = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tipo.color.toInt() }
    val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * d
    }
    c.drawPath(forma, relleno)
    c.drawPath(forma, borde)

    val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 19 * d
        textAlign = Paint.Align.CENTER
    }
    val base = cy - (texto.descent() + texto.ascent()) / 2
    c.drawText(tipo.emoji, cx, base, texto)
    return bmp
}
