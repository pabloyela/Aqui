package com.tua.aqui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Conexión con Copiloto, el launcher del carro. Si no está instalado, no pasa nada. */
object Puente {
    private const val COPILOTO = "com.pablo.copiloto"

    /** true mientras Aquí está en pantalla: entonces revisa ella misma. */
    @Volatile
    var aLaVista = false

    /** Le pasa a Copiloto el último punto que llegó. */
    fun avisar(ctx: Context, llegadas: List<Llegada>) {
        val p = llegadas.lastOrNull()?.puntos?.lastOrNull() ?: return
        ctx.sendBroadcast(
            Intent("$COPILOTO.UBICACION")
                .setPackage(COPILOTO)
                .putExtra("nombre", p.nombre.ifBlank { p.tipo.etiqueta })
                .putExtra("lat", p.lat)
                .putExtra("lon", p.lng)
        )
    }
}

/** Copiloto pide revisar mientras el inicio está a la vista, para no dejar un servicio encendido. */
class RevisarReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACCION || Puente.aLaVista) return
        val t = SystemClock.elapsedRealtime()
        if (ultima > 0L && t - ultima < 15_000L) return
        ultima = t
        val ctx = context.applicationContext
        val enlace = Enlace.de(ctx)
        if (!enlace.vinculado) return
        val espera = goAsync()
        Thread {
            val llegadas = enlace.recibir()
            Handler(Looper.getMainLooper()).post {
                try {
                    if (llegadas.isNotEmpty()) {
                        val almacen = Almacen.de(ctx)
                        val ahora = System.currentTimeMillis()
                        llegadas.forEach { l ->
                            l.puntos.forEach { almacen.guardar(it.copy(recibido = ahora), reemplazarCarro = true) }
                        }
                        Puente.avisar(ctx, llegadas)
                    }
                } finally {
                    espera.finish()
                }
            }
        }.start()
    }

    private companion object {
        const val ACCION = "com.tua.aqui.REVISAR"
        var ultima = 0L
    }
}
