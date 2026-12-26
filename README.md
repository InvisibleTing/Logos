<p align="center"><img src="logos_icon.png" width="140" alt="Logos"></p>

# Logos

**Biblia y diccionario bíblico sin internet para Android.** Gratis, sin anuncios y de código abierto.

## Qué trae

- 📖 **Cinco versiones completas** dentro de la app: Reina-Valera 1909, Versión Biblia Libre, Español Sencillo, Palabra de Dios para ti y Biblia Libre para el Mundo. Funcionan sin conexión.
- 🔀 **Comparar versiones:** una segunda versión debajo de cada versículo, o un pasaje en todas a la vez.
- 🔎 **Búsqueda** sin importar acentos, frases exactas entre comillas y citas directas («Ro 8:28»).
- 📚 **Diccionario bíblico** con personajes, lugares, conceptos y costumbres, enlazado a los versículos.
- 🖍️ **Subrayados en cinco colores, notas y favoritos**, reunidos en «Mis notas».
- ☀️ **Versículo del día** para compartir como texto o como imagen.
- 📥 **Importar otras versiones** desde un archivo JSON que tengas derecho a usar. Se guardan solo en tu teléfono.
- 🎨 Tema claro y oscuro, seis paletas, tamaño de letra y letra serif para leer.
- 🔄 Avisa y se actualiza sola cuando hay una versión nueva en Releases.

## Descargar

Ve a [Releases](https://github.com/InvisibleTing/Logos/releases) y descarga `Logos-vX.Y.Z.apk`. Requiere Android 8 o superior.

## Sobre los textos

- **Reina-Valera 1909:** dominio público. Se descarga al compilar desde [scrollmapper/bible_databases](https://github.com/scrollmapper/bible_databases) y se pasa a la numeración de versículos más usada hoy (31,102), sin cambiar las palabras (`tools/numeracion.py`).
- **Las otras cuatro versiones** se descargan al compilar desde [eBible.org](https://ebible.org). Licencias y créditos en [`licencias/BIBLIAS.md`](licencias/BIBLIAS.md).
- **RVR1960, LBLA y NVI** tienen derechos de autor (Sociedades Bíblicas Unidas, The Lockman Foundation y Biblica) y no vienen en la app. El botón «RVR1960+» abre el pasaje en YouVersion.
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
```json
{"local_title": "…", "local_abbreviation": "…", "books": [{"usfm": "GEN", "chapters": [{"usfm": "GEN.1", "items": [{"type": "verse", "verse_numbers": [1], "lines": ["…"]}]}]}]}
```

### Formato para importar términos al diccionario

```json
[{"t": "Término", "c": "Categoría", "d": "Definición", "r": ["Jn 3:16"], "a": ["otra forma"]}]
```

## Licencia

El código es MIT. Cada Biblia conserva su propia licencia (ver `licencias/BIBLIAS.md`). Fuentes Crimson Pro y Lora bajo licencia OFL (ver `licencias/`).
