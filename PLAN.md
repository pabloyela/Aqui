# Plan: app de puntos en el mapa ("Aquí", nombre provisional)

App Android personal para marcar ubicaciones y volver a ellas. Va en el repositorio
**apps-pablo**, junto a Pelis, Claroscuro y Baúl, con el mismo estilo de íconos.
Se construye igual que las demás: el código se arma en el chat, se sube como una
carpeta nueva al repositorio, y GitHub Actions compila el APK y lo publica en Releases.

## Casos de uso (en orden de importancia)

1. **Dónde estacioné.** Guardar el carro con un toque y luego encontrarlo a pie.
2. **Volver a un punto base.** Por ejemplo, estoy en un hotel y voy a un parque:
   quiero regresar al hotel sin perderme.
3. **Guardar un lugar al momento.** Por ejemplo, dejo a alguien en su casa: guardo
   el punto ahí y después lo abro en Waze para guardarlo allá.
4. **Lugares por localizar.** Puntos que me interesan para encontrarlos después.

## Stack

- Kotlin + Jetpack Compose (igual que las demás apps del repo; ajustar al estilo del repo).
- **Mapa:** MapLibre Android SDK con el estilo vectorial de **OpenFreeMap**
  (`https://tiles.openfreemap.org/styles/liberty`). Gratis, sin API key ni cuenta.
  - No usar `tile.openstreetmap.org` directamente (su política de uso prohíbe el uso intensivo desde apps).
- **Ubicación:** `FusedLocationProviderClient` (el Redmi tiene servicios de Google).
  Mostrar siempre la precisión (± metros).
- **Datos:** Room (SQLite local). Fotos en el almacenamiento privado de la app.
- **Sin servidor ni cuentas.** Todo local.

## Modelo de datos

```
Punto
  id            Long (PK)
  tipo          CARRO | BASE | LUGAR | PERSONA   (ícono y color por tipo)
  nombre        String        ("Carro", "Hotel Las Flores", "Casa de Ana")
  lat, lng      Double
  precision_m   Float         (precisión del GPS al guardar)
  nota          String?       ("Nivel S2, columna B7")
  foto          String?       (ruta del archivo)
  creado        Long (epoch)
  activo        Boolean       (solo puede haber un CARRO activo)
  vence         Long?         (para el temporizador de parqueo)
```

## Pantallas

1. **Mapa (principal)**
   - Mapa centrado en mi ubicación, con todos los puntos activos.
   - Botón grande: **"Estacioné aquí"** (guarda o reemplaza el punto CARRO).
   - Botón secundario **"+ Guardar punto"**, para elegir tipo y nombre.
   - Mantener presionado el mapa también agrega un punto ahí (para marcar lugares a distancia).
2. **Lista de puntos.** Agrupados por tipo y ordenados por distancia; búsqueda por nombre o nota.
3. **Detalle del punto**
   - Nombre, nota, foto, fecha, precisión y distancia actual.
   - Botones: **Ir a pie (Google Maps)**, **Ir en Waze**, **Abrir en…**, **Compartir**, **Brújula**.
   - Editar y borrar.
4. **Brújula / volver.** Pantalla completa con una flecha que apunta al punto, la distancia
   ("180 m") y la dirección. Usa el sensor de orientación y funciona **sin internet**.
   Es la función clave para encontrar el carro o regresar al hotel.

## Abrir en otras apps (intents)

| Destino | URI |
|---|---|
| Google Maps a pie | `google.navigation:q=LAT,LNG&mode=w` |
| Google Maps (ver) | `https://www.google.com/maps/search/?api=1&query=LAT,LNG` |
| Waze navegar | `https://waze.com/ul?ll=LAT,LNG&navigate=yes` |
| Cualquier app | `geo:LAT,LNG?q=LAT,LNG(Nombre)` |
| Compartir texto | Nombre + enlace de Google Maps |

Nota: Waze no permite agregar favoritos desde otra app. El flujo es abrir el punto en Waze
y guardarlo allá a mano. Basta con que la app lo deje a un toque de distancia.

## Accesos rápidos

- **Botón en el panel de ajustes rápidos** (TileService): "Estacioné aquí" sin abrir la app.
- **Widget** con dos botones: "Estacioné aquí" y "¿Dónde está mi carro?" (abre la brújula).
- **Atajos del ícono** (long-press): Guardar carro, Ir al carro, Guardar punto.

## Detalles importantes

- Al guardar, esperar unos segundos a obtener una buena precisión; si es mala (> 30 m),
  avisar: "Señal débil (±45 m). Agrega una nota o foto."
- En parqueos subterráneos el GPS falla: sugerir guardar al bajarse del carro,
  antes de entrar al edificio, y ofrecer la cámara para la foto del pilar.
- Pedir solo el permiso de ubicación precisa "mientras se usa la app".
- Temporizador de parqueo opcional, con notificación 10 minutos antes de vencer.

## Fases

**Fase 1 (versión usable)**
- Mapa con OpenFreeMap, mi ubicación, guardar el carro y puntos con nombre y tipo.
- Lista, detalle, abrir en Google Maps o Waze, compartir.
- Brújula con distancia.

**Fase 2**
- Nota y foto, botón en ajustes rápidos, widget, atajos.
- Temporizador de parqueo.

**Fase 3 (opcional)**
- **Rastro del recorrido:** al salir del hotel, la app graba el camino (servicio en
  primer plano) y luego lo dibuja para volver por la misma ruta. Útil para caminar
  en lugares que no conozco.
- Mapas sin conexión (descargar una zona con MapLibre offline).
- Exportar e importar GPX/KML.
