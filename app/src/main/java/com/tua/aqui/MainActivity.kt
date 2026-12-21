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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

    override fun onStart() {
        super.onStart()
        Puente.aLaVista = true
    }

    override fun onStop() {
        super.onStop()
        Puente.aLaVista = false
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
    data object Ajustes : Pantalla
}

private val PERMISOS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
private fun App(lifecycle: Lifecycle, recibido: Intent?, onRecibidoAtendido: () -> Unit) {
    val ctx = LocalContext.current
    val almacen = remember { Almacen.de(ctx) }
    val enlace = remember { Enlace.de(ctx) }
    val alcance = rememberCoroutineScope()
    val avisos = remember { mutableStateListOf<Llegada>() }

    var permiso by remember { mutableStateOf(tienePermiso(ctx)) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permiso = tienePermiso(ctx)
    }
    LaunchedEffect(Unit) { if (!permiso) pedir.launch(PERMISOS) }

    val ubic by rememberUbicacion(permiso)

    val pila = remember { mutableStateListOf<Pantalla>(Pantalla.Mapa) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }
    var enfocar by remember { mutableStateOf<Punto?>(null) }
    var verMapaCarro by remember { mutableStateOf(false) }
    val esCarro = enlace.rol == Rol.CARRO

    fun ir(p: Pantalla) { pila.add(p) }
    fun volver() { if (pila.size > 1) pila.removeAt(pila.lastIndex) }
    fun alMapa() { while (pila.size > 1) pila.removeAt(pila.lastIndex) }

    BackHandler(enabled = pila.size > 1 || (esCarro && verMapaCarro)) {
        if (pila.size > 1) volver() else verMapaCarro = false
    }

    // ---------- Enlace teléfono–carro
    suspend fun revisar() {
        val llegadas = withContext(Dispatchers.IO) { enlace.recibir() }
        val ahora = System.currentTimeMillis()
        for (l in llegadas) {
            val pts = l.puntos.map { it.copy(recibido = ahora) }
            pts.forEach { almacen.guardar(it, reemplazarCarro = true) }
            avisos.add(l.copy(puntos = pts))
        }
        Puente.avisar(ctx, llegadas)
        // En el carro, si está activada la opción, abre Waze con el último punto que llegó
        if (enlace.rol == Rol.CARRO && enlace.abrirWaze) {
            llegadas.lastOrNull()?.puntos?.lastOrNull()?.let { irEnWaze(ctx, it) }
        }
    }

    fun enviar(puntos: List<Punto>) {
        if (!enlace.vinculado) {
            Toast.makeText(ctx, "Primero conecta el teléfono y el carro", Toast.LENGTH_LONG).show()
            ir(Pantalla.Ajustes)
            return
        }
        val destino = enlace.rol.otro.etiqueta.lowercase()
        alcance.launch {
            val ok = withContext(Dispatchers.IO) { enlace.enviar(puntos) }
            val msj = if (ok) {
                if (puntos.size == 1) "Enviado al $destino" else "${puntos.size} puntos enviados al $destino"
            } else "No se pudo enviar. ¿Hay internet?"
            Toast.makeText(ctx, msj, Toast.LENGTH_SHORT).show()
        }
    }

    // Mientras la app está a la vista, revisa cada 15 segundos.
    LaunchedEffect(enlace.codigo) {
        if (enlace.codigo == null) return@LaunchedEffect
        while (true) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) revisar()
            delay(15_000)
        }
    }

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
            onAjustes = { ir(Pantalla.Ajustes) },
        )

        // En el radio del carro, la pantalla principal es la bandeja; el mapa queda a un toque.
        if (esCarro && pila.size == 1 && !verMapaCarro) {
            PantallaBandeja(
                puntos = almacen.puntos,
                ubic = ubic,
                vinculado = enlace.vinculado,
                onMapa = { verMapaCarro = true },
                onAjustes = { ir(Pantalla.Ajustes) },
                onRevisar = {
                    alcance.launch {
                        val antes = avisos.size
                        revisar()
                        if (avisos.size == antes) Toast.makeText(ctx, "No ha llegado nada nuevo", Toast.LENGTH_SHORT).show()
                    }
                },
                onVer = { id -> ir(Pantalla.Detalle(id)) },
            )
        }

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
                        textoEnviar = "📲  Enviar al ${enlace.rol.otro.etiqueta.lowercase()}",
                        onEnviar = { enviar(listOf(p)) },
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
            Pantalla.Ajustes -> PantallaEnlace(
                enlace = enlace,
                totalPuntos = almacen.puntos.size,
                onVolver = { volver() },
                onSincronizar = {
                    if (almacen.puntos.isEmpty()) Toast.makeText(ctx, "No hay puntos que enviar", Toast.LENGTH_SHORT).show()
                    else enviar(almacen.puntos.toList())
                },
                onRevisar = {
                    alcance.launch {
                        val antes = avisos.size
                        revisar()
                        if (avisos.size == antes) Toast.makeText(ctx, "No ha llegado nada nuevo", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        // Aviso de puntos que llegaron del otro aparato
        avisos.firstOrNull()?.let { l ->
            AvisoLlegada(
                llegada = l,
                onWaze = { irEnWaze(ctx, l.puntos.last()); avisos.removeAt(0) },
                onVer = {
                    avisos.removeAt(0)
                    if (l.puntos.size == 1) ir(Pantalla.Detalle(l.puntos[0].id)) else ir(Pantalla.Lista)
                },
                onCerrar = { avisos.removeAt(0) },
            )
        }

        dialogo?.let { d ->
            DialogoGuardar(
                d = d,
                ubic = ubic,
                textoEnviar = if (enlace.vinculado && d.editar == null) {
                    "📲  Guardar y enviar al ${enlace.rol.otro.etiqueta.lowercase()}"
                } else null,
                onCancelar = { dialogo = null },
                onGuardar = { punto, mandar ->
                    almacen.guardar(punto, reemplazarCarro = d.editar == null)
                    dialogo = null
                    if (mandar) enviar(listOf(punto))
                },
            )
        }
    }
}
