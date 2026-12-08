package com.tua.aqui

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre

class MainActivity : ComponentActivity() {
    /** Ubicación que otra app nos mandó y que aún no se ha procesado. */
    private var recibido by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        enableEdgeToEdge()
        if (savedInstanceState == null) recibido = intent.takeIf { esUbicacion(it) }
        setContent {
            MaterialTheme(colorScheme = temaOscuro) {
                App(lifecycle, recibido, onRecibidoAtendido = { recibido = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (esUbicacion(intent)) recibido = intent
    }

    private fun esUbicacion(i: Intent?) =
        i?.action == Intent.ACTION_VIEW || i?.action == Intent.ACTION_SEND
}

private val temaOscuro = darkColorScheme(
    primary = Color(0xFFFF7043),
    onPrimary = Color.White,
    background = Color(0xFF15181D),
    surface = Color(0xFF1E2228),
    surfaceVariant = Color(0xFF2A3038),
)

private sealed interface Pantalla {
    data object Mapa : Pantalla
    data object Lista : Pantalla
    data class Detalle(val id: Long) : Pantalla
    data class Brujula(val id: Long) : Pantalla
}

private val PERMISOS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
private fun App(lifecycle: Lifecycle, recibido: Intent?, onRecibidoAtendido: () -> Unit) {
    val ctx = LocalContext.current
    val almacen = remember { Almacen(ctx.applicationContext) }

    var permiso by remember { mutableStateOf(tienePermiso(ctx)) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permiso = tienePermiso(ctx)
    }
    LaunchedEffect(Unit) { if (!permiso) pedir.launch(PERMISOS) }

    val ubic by rememberUbicacion(permiso)

    val pila = remember { mutableStateListOf<Pantalla>(Pantalla.Mapa) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }
    var enfocar by remember { mutableStateOf<Punto?>(null) }

    fun ir(p: Pantalla) { pila.add(p) }
    fun volver() { if (pila.size > 1) pila.removeAt(pila.lastIndex) }
    fun alMapa() { while (pila.size > 1) pila.removeAt(pila.lastIndex) }

    BackHandler(enabled = pila.size > 1) { volver() }

    // Ubicación compartida desde WhatsApp, Google Maps, Waze o un mensaje
    LaunchedEffect(recibido) {
        val i = recibido ?: return@LaunchedEffect
        val r = withContext(Dispatchers.IO) { analizarRecibido(i) }
        onRecibidoAtendido() // se limpia al final para no cancelar la búsqueda a medias
        if (r == null) {
            Toast.makeText(ctx, "No encontré una ubicación en lo que compartiste", Toast.LENGTH_LONG).show()
        } else {
            alMapa()
            enfocar = Punto(0, Tipo.LUGAR, "", r.lat, r.lng, 0f, "", 0)
            dialogo = Dialogo(Tipo.LUGAR, fijo = r.lat to r.lng, nombre = r.nombre, recibida = true)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // El mapa siempre está debajo; las demás pantallas se dibujan encima.
        PantallaMapa(
            lifecycle = lifecycle,
            puntos = almacen.puntos,
            ubic = ubic,
            permiso = permiso,
            enfocar = enfocar,
            onEnfocado = { enfocar = null },
            onTocarPunto = { id -> ir(Pantalla.Detalle(id)) },
            onMantener = { lat, lng -> dialogo = Dialogo(Tipo.LUGAR, fijo = lat to lng) },
            onEstacione = { dialogo = Dialogo(Tipo.CARRO) },
            onNuevo = { dialogo = Dialogo(Tipo.LUGAR) },
            onLista = { ir(Pantalla.Lista) },
            onIrAlCarro = { id -> ir(Pantalla.Brujula(id)) },
            onPedirPermiso = { pedir.launch(PERMISOS) },
        )

        when (val actual = pila.last()) {
            Pantalla.Mapa -> {}
            Pantalla.Lista -> PantallaLista(
                puntos = almacen.puntos,
                ubic = ubic,
                onVolver = { volver() },
                onAbrir = { id -> ir(Pantalla.Detalle(id)) },
            )
            is Pantalla.Detalle -> {
                val p = almacen.puntos.firstOrNull { it.id == actual.id }
                if (p == null) {
                    LaunchedEffect(actual) { volver() }
                } else {
                    PantallaDetalle(
                        p = p,
                        ubic = ubic,
                        onVolver = { volver() },
                        onBrujula = { ir(Pantalla.Brujula(p.id)) },
                        onVerMapa = { enfocar = p; alMapa() },
                        onEditar = { dialogo = Dialogo(p.tipo, editar = p) },
                        onBorrar = { almacen.borrar(p.id); volver() },
                    )
                }
            }
            is Pantalla.Brujula -> {
                val p = almacen.puntos.firstOrNull { it.id == actual.id }
                if (p == null) {
                    LaunchedEffect(actual) { volver() }
                } else {
                    PantallaBrujula(p = p, ubic = ubic, onVolver = { volver() })
                }
            }
        }

        dialogo?.let { d ->
            DialogoGuardar(
                d = d,
                ubic = ubic,
                onCancelar = { dialogo = null },
                onGuardar = { punto ->
                    almacen.guardar(punto, reemplazarCarro = d.editar == null)
                    dialogo = null
                },
            )
        }
    }
}
