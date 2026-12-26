# Cómo se compila Logos

Todo se compila con **GitHub Actions**. No hace falta Android Studio.

## Flujo «Publicar Logos»

Archivo: `.github/workflows/publicar.yml`. Se ejecuta:

- en cada push a `main`,
- a mano desde **Actions → Publicar Logos → Run workflow**,
- o al subir una etiqueta `vX.Y.Z`.

Pasos:

1. Descarga las cinco Biblias, comprueba que estén completas y crea `app/src/main/assets/biblias.db` (`tools/preparar_biblia.py`).
2. Genera `app/src/main/assets/diccionario.json` (`tools/diccionario_fuente.py`).
3. Firma y compila el APK.
4. Si la versión de `app/build.gradle.kts` **no** tiene Release, publica **vX.Y.Z** con el APK y las notas de `novedades/vX.Y.Z.md`. Si ya existe, solo compila y deja el APK en «Artifacts».

## Publicar una versión nueva

1. Sube `versionMinor` o `versionPatch` en `app/build.gradle.kts`.
2. Crea `novedades/vX.Y.Z.md` con las novedades.
3. Haz push a `main`.

## Secretos de firma

En **Settings → Secrets and variables → Actions → New repository secret**:

| Nombre | Valor |
|---|---|
| `SIGNING_KEY` | La llave `logos.jks` en base64 (una sola línea) |
| `ALIAS` | `logos` |
| `KEY_STORE_PASSWORD` | Contraseña de la llave |
| `KEY_PASSWORD` | La misma contraseña |

Guarda la llave fuera del repo y **nunca la regeneres**: si cambia, las actualizaciones no se pueden instalar encima.

## Compilar en una computadora (opcional)

```bash
python3 tools/preparar_biblia.py
python3 tools/diccionario_fuente.py
./gradlew assembleDebug
```

## Vista previa de la animación de entrada

Abre `tools/intro_preview.html` en Chrome. Usa la misma matemática que `ui/intro/Intro.kt`.
