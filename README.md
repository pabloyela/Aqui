# Aquí

App Android personal para marcar puntos en un mapa (OpenStreetMap) y volver a ellos:
dónde estacioné, el hotel, la casa de alguien, lugares por visitar.

## Cómo se compila

Cada vez que subes un cambio a la rama `main`, GitHub Actions compila la app sola
(`.github/workflows/compilar.yml`). El APK aparece en **Releases** con un nombre como
`Aqui-1.0.apk`. Desde el teléfono entras a Releases y lo tocas para instalarlo.

Para versiones nuevas, sube `versionCode` y `versionName` en `app/build.gradle.kts`.

## Importante

`app/aqui.keystore` es la llave de firma. **No la borres ni la cambies**: gracias a
ella cada versión se instala encima de la anterior sin perder los puntos guardados.
