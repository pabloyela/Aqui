package com.tua.aqui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PantallaEnlace(
    enlace: Enlace,
    totalPuntos: Int,
    onVolver: () -> Unit,
    onSincronizar: () -> Unit,
    onRevisar: () -> Unit,
) {
    var escribiendo by remember { mutableStateOf(false) }
    var texto by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var verAvanzado by remember { mutableStateOf(false) }
    var servidor by remember { mutableStateOf(enlace.servidor) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            BarraSuperior("Teléfono y carro", onVolver)
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Este aparato es:", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Rol.entries.forEach { r ->
                            val sel = r == enlace.rol
                            val mod = Modifier.weight(1f).height(60.dp)
                            if (sel) {
                                Button(onClick = { enlace.cambiarRol(r) }, modifier = mod, shape = RoundedCornerShape(14.dp)) {
                                    Text("${r.emoji}  ${r.etiqueta}", fontSize = 18.sp)
                                }
                            } else {
                                OutlinedButton(onClick = { enlace.cambiarRol(r) }, modifier = mod, shape = RoundedCornerShape(14.dp)) {
                                    Text("${r.emoji}  ${r.etiqueta}", fontSize = 18.sp)
                                }
                            }
                        }
                    }

                    val codigo = enlace.codigo
                    if (codigo == null) {
                        Text(
                            "Para mandarse puntos, los dos aparatos necesitan el mismo código. " +
                                "Créalo en uno y escríbelo en el otro. Solo se hace una vez.",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!escribiendo) {
                            BotonGrande("✨  Crear código nuevo", MaterialTheme.colorScheme.primary) {
                                enlace.vincular(Enlace.nuevoCodigo())
                            }
                            BotonGrande("⌨️  Ya tengo un código", Color(0xFF37474F)) { escribiendo = true }
                        } else {
                            OutlinedTextField(
                                value = texto,
                                onValueChange = { texto = it; error = false },
                                label = { Text("Código del otro aparato") },
                                placeholder = { Text("ABCD-EFGH-JKLM") },
                                singleLine = true,
                                isError = error,
                                supportingText = {
                                    if (error) Text("El código tiene 12 letras y números. Revísalo.")
                                },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BotonSecundario("Cancelar", Modifier.weight(1f)) { escribiendo = false; texto = "" }
                                Button(
                                    onClick = { if (!enlace.vincular(texto)) error = true },
                                    modifier = Modifier.weight(1f).height(54.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) { Text("Vincular", fontSize = 16.sp) }
                            }
                        }
                    } else {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Código", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    Enlace.formatear(codigo),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 2.sp,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Escríbelo en el ${enlace.rol.otro.etiqueta.lowercase()} con «Ya tengo un código».",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            if (enlace.ultimaRevision > 0) "Última revisión: ${fechaCorta(enlace.ultimaRevision)}"
                            else "Todavía no se ha revisado.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BotonGrande("🔄  Enviar todos mis puntos ($totalPuntos)", MaterialTheme.colorScheme.primary, onSincronizar)
                        BotonGrande("📥  Revisar si llegó algo", Color(0xFF37474F), onRevisar)
                        if (enlace.rol == Rol.CARRO) {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Abrir Waze al llegar un punto", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Arranca la ruta sola, sin tocar nada. Funciona con Aquí abierto.",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(checked = enlace.abrirWaze, onCheckedChange = { enlace.cambiarAbrirWaze(it) })
                                }
                            }
                        }
                        BotonSecundario("Desvincular", Modifier.fillMaxWidth(), Color(0xFFEF9A9A)) { enlace.desvincular() }
                    }

                    Text(
                        "Los puntos viajan cifrados por ntfy.sh, un servicio gratuito de mensajes. " +
                            "Si el otro aparato está apagado, los recibe al abrir Aquí, siempre que no pasen más de 12 horas. " +
                            "Mientras Aquí está abierto, revisa cada 15 segundos.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    TextButton(onClick = { verAvanzado = !verAvanzado }) {
                        Text(if (verAvanzado) "Ocultar opciones avanzadas" else "Opciones avanzadas")
                    }
                    if (verAvanzado) {
                        OutlinedTextField(
                            value = servidor,
                            onValueChange = { servidor = it },
                            label = { Text("Servidor ntfy") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        BotonSecundario("Guardar servidor", Modifier.fillMaxWidth()) {
                            enlace.cambiarServidor(servidor)
                            servidor = enlace.servidor
                        }
                        Text(
                            "Debe ser el mismo en los dos aparatos. Sirve si algún día montas tu propio servidor ntfy.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
