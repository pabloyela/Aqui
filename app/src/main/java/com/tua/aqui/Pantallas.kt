@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tua.aqui

import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun BarraSuperior(titulo: String, onVolver: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onVolver, modifier = Modifier.size(52.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(4.dp))
        Text(titulo, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Emoji(tipo: Tipo, tam: Int = 46) {
    Box(
        Modifier.size(tam.dp).background(Color(tipo.color), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(tipo.emoji, fontSize = (tam * 0.48f).sp)
    }
}

// ------------------------------------------------------------------ Lista

@Composable
fun PantallaLista(puntos: List<Punto>, ubic: Location?, onVolver: () -> Unit, onAbrir: (Long) -> Unit) {
    val ordenados = if (ubic != null) puntos.sortedBy { ubic.distanciaA(it) }
    else puntos.sortedByDescending { it.creado }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            BarraSuperior("Mis puntos", onVolver)
            if (ordenados.isEmpty()) {
                Text(
                    "Todavía no hay puntos.\n\nUsa «Estacioné aquí» o «+ Punto», o mantén presionado el mapa para marcar un sitio.",
                    modifier = Modifier.padding(24.dp),
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(ordenados, key = { it.id }) { p ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onAbrir(p.id) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Emoji(p.tipo)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                p.nombre.ifBlank { p.tipo.etiqueta },
                                fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (p.nota.isNotBlank()) p.nota else "${p.tipo.etiqueta} · ${fechaCorta(p.creado)}",
                                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (ubic != null) {
                            Spacer(Modifier.width(10.dp))
                            Text(distanciaTexto(ubic.distanciaA(p)), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    HorizontalDivider(Modifier.padding(start = 80.dp), color = Color(0x22FFFFFF))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Detalle

@Composable
fun PantallaDetalle(
    p: Punto,
    ubic: Location?,
    onVolver: () -> Unit,
    onBrujula: () -> Unit,
    onVerMapa: () -> Unit,
    onEditar: () -> Unit,
    onBorrar: () -> Unit,
    textoEnviar: String,
    onEnviar: () -> Unit,
) {
    val ctx = LocalContext.current
    var confirmarBorrar by remember { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            BarraSuperior(p.nombre.ifBlank { p.tipo.etiqueta }, onVolver)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Emoji(p.tipo, 60)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(p.tipo.etiqueta, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ubic != null) {
                            Text("A ${distanciaTexto(ubic.distanciaA(p))}", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (p.nota.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(p.nota, fontSize = 18.sp, modifier = Modifier.fillMaxWidth().padding(14.dp))
                    }
                }
                Text(
                    buildString {
                        append("Guardado: ").append(fecha(p.creado))
                        append("\n")
                        append(if (p.precision > 0f) "Precisión al guardar: ±${p.precision.toInt()} m" else "Marcado a mano en el mapa")
                        append("\n")
                        append(String.format(Locale.US, "%.6f, %.6f", p.lat, p.lng))
                    },
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(6.dp))
                BotonGrande("🧭  Guiarme con la brújula", Color(0xFFFF7043), onBrujula)
                BotonGrande("🚶  Ir a pie con Google Maps", Color(0xFF1E88E5)) { irAPieGoogleMaps(ctx, p) }
                BotonGrande("🚙  Ir en Waze", Color(0xFF00A3D9)) { irEnWaze(ctx, p) }
                BotonGrande(textoEnviar, Color(0xFF6A1B9A), onEnviar)
                BotonGrande("🗺️  Ver en el mapa", Color(0xFF37474F), onVerMapa)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonSecundario("Abrir con…", Modifier.weight(1f)) { abrirConOtraApp(ctx, p) }
                    BotonSecundario("Compartir", Modifier.weight(1f)) { compartir(ctx, p) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonSecundario("Editar", Modifier.weight(1f)) { onEditar() }
                    BotonSecundario("Borrar", Modifier.weight(1f), Color(0xFFEF9A9A)) { confirmarBorrar = true }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (confirmarBorrar) {
        AlertDialog(
            onDismissRequest = { confirmarBorrar = false },
            title = { Text("¿Borrar este punto?") },
            text = { Text(p.nombre.ifBlank { p.tipo.etiqueta }) },
            confirmButton = {
                TextButton(onClick = { confirmarBorrar = false; onBorrar() }) { Text("Borrar", color = Color(0xFFEF9A9A)) }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun BotonGrande(texto: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(60.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
    ) {
        Text(texto, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun BotonSecundario(
    texto: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(54.dp), shape = RoundedCornerShape(14.dp)) {
        Text(texto, fontSize = 16.sp, color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color)
    }
}
