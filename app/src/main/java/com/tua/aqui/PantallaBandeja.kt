@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tua.aqui

import android.location.Location
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pantalla principal en el radio del carro: lo que llegó, con un botón grande para Waze. */
@Composable
fun PantallaBandeja(
    puntos: List<Punto>,
    ubic: Location?,
    vinculado: Boolean,
    onMapa: () -> Unit,
    onAjustes: () -> Unit,
    onRevisar: () -> Unit,
    onVer: (Long) -> Unit,
) {
    val ctx = LocalContext.current
    val ordenados = puntos.sortedByDescending { it.reciente }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("📍 Aquí", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                BotonBarra(Icons.Filled.Refresh, "Revisar", onRevisar)
                Spacer(Modifier.width(12.dp))
                BotonBarra(Icons.Filled.Map, "Mapa", onMapa)
                Spacer(Modifier.width(12.dp))
                BotonBarra(Icons.Filled.Settings, "Ajustes", onAjustes)
            }

            if (!vinculado) {
                Surface(
                    onClick = onAjustes,
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF4A148C),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(),
                ) {
                    Text(
                        "Este radio todavía no está vinculado con el teléfono. Toca aquí para escribir el código.",
                        color = Color.White,
                        fontSize = 17.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (ordenados.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Todavía no ha llegado nada.\nDesde el teléfono usa «Enviar al carro» o «Guardar y enviar al carro».",
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@Column
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 400.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(ordenados, key = { it.id }) { p ->
                    Surface(
                        onClick = { onVer(p.id) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Emoji(p.tipo, 52)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        p.nombre.ifBlank { p.tipo.etiqueta },
                                        fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        buildString {
                                            append(if (p.recibido > 0) "Llegó " else "Guardado ")
                                            append(fechaCorta(p.reciente))
                                            if (ubic != null) append("  ·  a ").append(distanciaTexto(ubic.distanciaA(p)))
                                        },
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (p.nota.isNotBlank()) {
                                Text(p.nota, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { irEnWaze(ctx, p) },
                                    modifier = Modifier.weight(1f).height(64.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A3D9), contentColor = Color.White),
                                ) { Text("🚙  Ir en Waze", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                                OutlinedButton(
                                    onClick = { onVer(p.id) },
                                    modifier = Modifier.height(64.dp),
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text("Más", fontSize = 17.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonBarra(icono: ImageVector, texto: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(56.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = texto, modifier = Modifier.size(28.dp))
        }
    }
}
