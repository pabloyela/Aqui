package com.tua.aqui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

fun tienePermiso(ctx: Context): Boolean =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

/** Ubicación en vivo (cada segundo) mientras la app está abierta. */
@SuppressLint("MissingPermission")
@Composable
fun rememberUbicacion(permiso: Boolean): State<Location?> {
    val ctx = LocalContext.current
    val estado = remember { mutableStateOf<Location?>(null) }
    DisposableEffect(permiso) {
        if (!permiso || !tienePermiso(ctx)) {
            onDispose { }
        } else {
            val cliente = LocationServices.getFusedLocationProviderClient(ctx)
            cliente.lastLocation.addOnSuccessListener { if (estado.value == null && it != null) estado.value = it }
            val pedido = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                .setMinUpdateIntervalMillis(500L)
                .build()
            val cb = object : LocationCallback() {
                override fun onLocationResult(r: LocationResult) {
                    r.lastLocation?.let { estado.value = it }
                }
            }
            cliente.requestLocationUpdates(pedido, cb, Looper.getMainLooper())
            onDispose { cliente.removeLocationUpdates(cb) }
        }
    }
    return estado
}

fun Location.hacia(p: Punto): Location = Location("punto").also {
    it.latitude = p.lat
    it.longitude = p.lng
}

fun Location.distanciaA(p: Punto): Float = distanceTo(hacia(p))

// ---------- Abrir el punto en otras apps ----------

private fun abrir(ctx: Context, uri: String, paquete: String? = null): Boolean {
    val i = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
    if (paquete != null) i.setPackage(paquete)
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        ctx.startActivity(i); true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

fun irAPieGoogleMaps(ctx: Context, p: Punto) {
    val ok = abrir(ctx, "google.navigation:q=${p.lat},${p.lng}&mode=w", "com.google.android.apps.maps")
    if (!ok) abrir(ctx, "https://www.google.com/maps/dir/?api=1&destination=${p.lat},${p.lng}&travelmode=walking")
}

fun irEnWaze(ctx: Context, p: Punto) {
    val uri = "https://waze.com/ul?ll=${p.lat},${p.lng}&navigate=yes"
    if (!abrir(ctx, uri, "com.waze") && !abrir(ctx, uri)) {
        Toast.makeText(ctx, "No encontré Waze", Toast.LENGTH_SHORT).show()
    }
}

fun abrirConOtraApp(ctx: Context, p: Punto) {
    val etiqueta = Uri.encode(p.nombre.ifBlank { p.tipo.etiqueta })
    val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${p.lat},${p.lng}?q=${p.lat},${p.lng}($etiqueta)"))
    try {
        ctx.startActivity(Intent.createChooser(i, "Abrir con").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(ctx, "No hay apps de mapas instaladas", Toast.LENGTH_SHORT).show()
    }
}

fun compartir(ctx: Context, p: Punto) =
    compartirUbicacion(ctx, p.nombre.ifBlank { p.tipo.etiqueta }, p.lat, p.lng, p.nota)

/** Comparte nombre, nota y los enlaces de Google Maps y Waze. */
fun compartirUbicacion(ctx: Context, nombre: String, lat: Double, lng: Double, nota: String = "") {
    val texto = buildString {
        append(nombre)
        if (nota.isNotBlank()) append("\n").append(nota)
        append("\n\nGoogle Maps: https://www.google.com/maps/search/?api=1&query=$lat,$lng")
        append("\nWaze: https://waze.com/ul?ll=$lat,$lng&navigate=yes")
    }
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
    ctx.startActivity(Intent.createChooser(i, "Compartir ubicación").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
