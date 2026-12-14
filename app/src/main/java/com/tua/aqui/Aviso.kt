package com.tua.aqui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Aviso grande arriba cuando llegan puntos del otro aparato. Pensado para tocarlo en el carro. */
@Composable
fun AvisoLlegada(llegada: Llegada, onWaze: () -> Unit, onVer: () -> Unit, onCerrar: () -> Unit) {
    val p = llegada.puntos.last()
    val varios = llegada.puntos.size > 1
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp), contentAlignment = Alignment.TopCenter) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF4A148C),
            contentColor = Color.White,
            shadowElevation = 10.dp,
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "${llegada.origen.emoji}  Llegó del ${llegada.origen.etiqueta.lowercase()}",
                    fontSize = 14.sp,
                    color = Color(0xFFE1BEE7),
                )
                Text(
                    if (varios) "${llegada.puntos.size} puntos" else "${p.tipo.emoji} ${p.nombre.ifBlank { p.tipo.etiqueta }}",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!varios && p.nota.isNotBlank()) {
                    Text(p.nota, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!varios) {
                        Button(
                            onClick = onWaze,
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A3D9), contentColor = Color.White),
                        ) { Text("🚙  Ir en Waze", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    }
                    Button(
                        onClick = onVer,
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF4A148C)),
                    ) { Text(if (varios) "Ver lista" else "Ver", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.width(2.dp))
                    TextButton(onClick = onCerrar, modifier = Modifier.height(56.dp)) {
                        Text("Cerrar", color = Color.White, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
