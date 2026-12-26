<p align="center"><img src="logos_icon.png" width="140" alt="Logos"></p>

# Logos

**Biblia y diccionario bíblico sin internet para Android.** Gratis, sin anuncios y de código abierto.

## Qué trae

- 📖 **Reina-Valera 1909 completa** dentro de la app (dominio público). Funciona sin conexión.
- 🔎 **Búsqueda** sin importar acentos, frases exactas entre comillas y citas directas («Ro 8:28»).
- 📚 **Diccionario bíblico** con personajes, lugares, conceptos y costumbres, enlazado a los versículos.
- 🖍️ **Subrayados en cinco colores, notas y favoritos**, reunidos en «Mis notas».
- ☀️ **Versículo del día** para compartir como texto o como imagen.
- 📥 **Importar versiones** (RVR1960, LBLA, NVI…) desde un archivo JSON propio. Se guardan solo en tu teléfono.
- 🎨 Tema claro y oscuro, seis paletas, tamaño de letra y letra serif para leer.
- 🔄 Avisa y se actualiza sola cuando hay una versión nueva en Releases.

## Descargar

Ve a [Releases](https://github.com/InvisibleTing/Logos/releases) y descarga `Logos-vX.Y.Z.apk`. Requiere Android 8 o superior.

## Sobre los textos

- **Reina-Valera 1909:** dominio público. Se descarga al compilar desde [scrollmapper/bible_databases](https://github.com/scrollmapper/bible_databases) y se pasa a la numeración de versículos más usada hoy (31,102), sin cambiar las palabras (`tools/numeracion.py`).
- **RVR1960, LBLA y NVI** tienen derechos de autor (Sociedades Bíblicas Unidas, The Lockman Foundation y Biblica). Por eso no vienen en la app: cada quien puede importar un archivo propio.
- **Diccionario:** texto original escrito para Logos (`tools/diccionario_fuente.py`), bajo la misma licencia MIT.

### Formatos para importar una versión

```json
{"books": [{"name": "Génesis", "chapters": [{"chapter": 1, "verses": [{"verse": 1, "text": "…"}]}]}]}
```
```json
[{"abbrev": "gn", "chapters": [["versículo 1", "versículo 2"]]}]
```
```json
[{"libro": 1, "capitulo": 1, "versiculo": 1, "texto": "…"}]
```

### Formato para importar términos al diccionario

```json
[{"t": "Término", "c": "Categoría", "d": "Definición", "r": ["Jn 3:16"], "a": ["otra forma"]}]
```

## Licencia

MIT. Fuentes Crimson Pro y Lora bajo licencia OFL (ver `licencias/`).
