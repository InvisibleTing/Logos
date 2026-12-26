#!/usr/bin/env python3
"""
Prepara la base de datos con las Biblias que van dentro del APK. Todas se pueden redistribuir:
dominio público o Creative Commons (ver licencias/BIBLIAS.md).

Crea app/src/main/assets/biblias.db con dos tablas:

    versiones(orden, codigo, nombre, licencia, credito)
    versiculos(version, libro, capitulo, versiculo, texto, plano)

«plano» es el texto en minúsculas y sin acentos, para buscar sin importar tildes.
GitHub Actions lo ejecuta antes de compilar. Uso local:  python3 tools/preparar_biblia.py
Con --solo-rv1909 [archivo.json] prepara solo la Reina-Valera 1909 (para probar sin eBible.org).
"""
import io
import json
import os
import re
import sqlite3
import sys
import unicodedata
import urllib.request
import zipfile

from numeracion import corregir

# Versión fija del archivo de origen, para que cada compilación use exactamente el mismo texto.
URL = "https://raw.githubusercontent.com/scrollmapper/bible_databases/59b18c5af5845728c275d5b7178ad0d024172b1f/formats/json/SpaRV.json"
URL_EBIBLE = "https://ebible.org/Scriptures/{}_vpl.zip"
RAIZ = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
DESTINO = os.path.join(RAIZ, "app", "src", "main", "assets", "biblias.db")

# código, nombre, id en eBible.org, licencia, crédito que pide la licencia
EBIBLE = [
    ("VBL", "Versión Biblia Libre", "spavbl", "CC BY-SA 4.0",
     "© 2018-2025 Jonathan Gallagher y Shelly Barrios de Avila. Fuente: eBible.org/spavbl"),
    ("BES", "La Biblia en Español Sencillo", "spabes", "CC BY 4.0",
     "© 2018, 2019 AudioBiblia.org / Irma Flores. Fuente: eBible.org/spabes"),
    ("PDT", "Palabra de Dios para ti", "spapddpt", "CC BY-SA 4.0",
     "© 2020 Asociación Bíblica Latinoamericana. Fuente: eBible.org/spapddpt"),
    ("BLM", "Biblia Libre para el Mundo (borrador)", "spablm", "Dominio público",
     "David Williams y Michael Paul Johnson. Borrador en revisión. Fuente: eBible.org/spablm"),
]

# Códigos de libro en los archivos VPL (admite las variantes de USFM y de BibleWorks).
CODIGOS = [c.split("/") for c in (
    "GEN EXO LEV NUM DEU JOS JDG/JUD RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SNG/SOL/SON "
    "ISA JER LAM EZK/EZE DAN HOS JOL/JOE AMO OBA JON MIC NAM/NAH HAB ZEP HAG ZEC MAL "
    "MAT MRK/MAR LUK JHN/JOH ACT ROM 1CO 2CO GAL EPH PHP/PHI COL 1TH 2TH 1TI 2TI TIT PHM HEB JAS/JAM "
    "1PE 2PE 1JN/1JO 2JN/2JO 3JN/3JO JUD/JDE REV").split()]

def plano(s: str) -> str:
    s = unicodedata.normalize("NFD", s.lower())
    return "".join(c for c in s if unicodedata.category(c) != "Mn")


def limpiar(s: str) -> str:
    s = s.replace("¶", " ")
    s = re.sub(r"<[^>]+>", "", s)
    s = re.sub(r"\s+", " ", s)
    return s.strip()


def bajar(url: str) -> bytes:
    print(f"Descargando {url}")
    req = urllib.request.Request(url, headers={"User-Agent": "Logos-build"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def leer_rv1909(archivo: str = "") -> dict:
    crudo = open(archivo, "rb").read() if archivo else bajar(URL)
    libros = json.loads(crudo.decode("utf-8-sig"))["books"]
    if len(libros) != 66:
        raise SystemExit(f"Se esperaban 66 libros y llegaron {len(libros)}")
    biblia = {}
    for i, libro in enumerate(libros, start=1):
        for cap in libro["chapters"]:
            for ver in cap["verses"]:
                biblia[(i, int(cap["chapter"]), int(ver["verse"]))] = limpiar(str(ver["text"]))
    return corregir(biblia)


def numero_libro(codigo: str, visto_nt: bool):
    """JUD es Jueces en unos archivos y Judas en otros: se decide según si ya empezó el Nuevo Testamento."""
    candidatos = [i for i, cs in enumerate(CODIGOS, start=1) if codigo in cs]
    if len(candidatos) > 1:
        return candidatos[1] if visto_nt else candidatos[0]
    return candidatos[0] if candidatos else None


def leer_ebible(ident: str) -> dict:
    z = zipfile.ZipFile(io.BytesIO(bajar(URL_EBIBLE.format(ident))))
    nombre = next((n for n in z.namelist() if n.endswith("_vpl.txt")), None)
    if nombre is None:
        raise SystemExit(f"{ident}: no hay archivo _vpl.txt en {z.namelist()}")
    biblia, ajenos, nt = {}, set(), False
    for linea in z.read(nombre).decode("utf-8-sig").splitlines():
        m = re.match(r"^(\w{3})\s+(\d+):(\d+)\S*\s*(.*)$", linea)
        if not m:
            if linea.strip() and not linea.startswith("#"):
                print(f"  {ident}: línea sin cita: {linea[:80]!r}")
            continue
        n = numero_libro(m[1].upper(), nt)
        if n is None:
            ajenos.add(m[1])  # libros fuera del canon de 66
            continue
        nt = nt or n >= 40
        texto = limpiar(m[4])
        k = (n, int(m[2]), int(m[3]))
        if texto:
            biblia[k] = f"{biblia[k]} {texto}" if k in biblia else texto
    if ajenos:
        print(f"  {ident}: libros fuera del canon de 66, no incluidos: {sorted(ajenos)}")
    return biblia


def revisar(codigo: str, biblia: dict, base: dict) -> None:
    """Compara contra la RV1909: cada capítulo debe estar y casi todos los versículos también."""
    faltan = [k for k in base if k not in biblia]
    sobran = [k for k in biblia if k not in base]
    caps = {k[:2] for k in base} - {k[:2] for k in biblia}
    raros = [(k, t[-60:]) for k, t in biblia.items() if re.search(r"[<>{}\\|\[\]*#_\ufffd]", t)]
    print(f"  {codigo}: {len(biblia)} versículos; faltan {len(faltan)}: {faltan[:60]}")
    print(f"  {codigo}: de más {len(sobran)}: {sobran[:20]}; con signos raros {len(raros)}: {raros[:12]}")
    if caps or len(faltan) > 80 or len(sobran) > 20:
        raise SystemExit(f"{codigo}: el texto parece incompleto o con otra numeración (capítulos que faltan: {sorted(caps)[:20]})")


def main() -> None:
    args = sys.argv[1:]
    solo = "--solo-rv1909" in args
    archivo = next((a for a in args if not a.startswith("--")), "")
    base = leer_rv1909(archivo)
    versiones = [("RV1909", "Reina-Valera 1909", "Dominio público", "Fuente: scrollmapper/bible_databases", base)]
    if not solo:
        for codigo, nombre, ident, licencia, credito in EBIBLE:
            biblia = leer_ebible(ident)
            revisar(codigo, biblia, base)
            versiones.append((codigo, nombre, licencia, credito, biblia))

    os.makedirs(os.path.dirname(DESTINO), exist_ok=True)
    if os.path.exists(DESTINO):
        os.remove(DESTINO)
    db = sqlite3.connect(DESTINO)
    db.execute("PRAGMA page_size = 4096")
    db.execute("CREATE TABLE versiones (orden INTEGER PRIMARY KEY, codigo TEXT NOT NULL, nombre TEXT NOT NULL, "
               "licencia TEXT NOT NULL, credito TEXT NOT NULL)")
    db.execute(
        "CREATE TABLE versiculos (version TEXT NOT NULL, libro INTEGER NOT NULL, capitulo INTEGER NOT NULL, "
        "versiculo INTEGER NOT NULL, texto TEXT NOT NULL, plano TEXT NOT NULL, "
        "PRIMARY KEY (version, libro, capitulo, versiculo)) WITHOUT ROWID"
    )
    for i, (codigo, nombre, licencia, credito, biblia) in enumerate(versiones):
        db.execute("INSERT INTO versiones VALUES (?, ?, ?, ?, ?)", (i, codigo, nombre, licencia, credito))
        db.executemany("INSERT INTO versiculos VALUES (?, ?, ?, ?, ?, ?)",
                       [(codigo, *k, t, plano(t)) for k, t in sorted(biblia.items())])
    # Android abre la base con este esquema; android_metadata evita que intente crearla.
    db.execute("CREATE TABLE android_metadata (locale TEXT)")
    db.execute("INSERT INTO android_metadata VALUES ('es_ES')")
    db.commit()
    db.execute("VACUUM")
    db.close()
    for codigo, nombre, _, _, biblia in versiones:
        print(f"Listo: {codigo} · {nombre}: {len(biblia)} versículos")
    print(f"Listo: {DESTINO} ({os.path.getsize(DESTINO) // 1024} KB)")


if __name__ == "__main__":
    main()
