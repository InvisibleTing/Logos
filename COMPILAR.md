# Cómo se compila Logos

Todo se compila en GitHub Actions; no hace falta Android Studio.

1. Cada push a `main` compila el APK firmado.
2. Si la versión de `app/build.gradle.kts` (versionMajor/Minor/Patch) todavía no tiene Release, se publica `vX.Y.Z` con las notas de `novedades/vX.Y.Z.md`.
3. Si la versión ya existe, el APK solo queda en la pestaña Actions → Artifacts.

## Secretos del repositorio (Settings → Secrets and variables → Actions)
- `SIGNING_KEY`: la llave `logos.jks` en base64.
- `ALIAS`
- `KEY_STORE_PASSWORD`
- `KEY_PASSWORD`

La llave nunca se regenera: con otra llave, las actualizaciones no se podrían instalar encima.

## Nueva versión
1. Sube `versionPatch` (o `versionMinor`) en `app/build.gradle.kts`.
2. Crea `novedades/vX.Y.Z.md` con los cambios.
3. Push a `main`.
