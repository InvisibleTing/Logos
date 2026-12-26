#!/usr/bin/env python3
"""
Prepara la base de datos de la Reina-Valera 1909 (dominio público) que va dentro del APK.

Descarga el texto del proyecto abierto scrollmapper/bible_databases y crea
app/src/main/assets/biblia_rv1909.db con la tabla:

    versiculos(libro, capitulo, versiculo, texto, plano)

«plano» es el texto en minúsculas y sin acentos, para buscar sin importar tildes.
GitHub Actions lo ejecuta antes de compilar (ver .github/workflows/publicar.yml).
Uso local:  python3 tools/preparar_biblia.py   (o con un JSON ya descargado como argumento)
"""
import json
import os
import re
import sqlite3
import sys
import unicodedata
import urllib.request

from numeracion import corregir

# Versión fija del archivo de origen, para que cada compilación use exactamente el mismo texto.
URL = "https://raw.githubusercontent.com/scrollmapper/bible_databases/59b18c5af5845728c275d5b7178ad0d024172b1f/formats/json/SpaRV.json"
RAIZ = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
DESTINO = os.path.join(RAIZ, "app", "src", "main", "assets", "biblia_rv1909.db")

# Capítulos de cada libro (canon de 66), para comprobar que el texto llegó completo.
CAPITULOS = [50, 40, 27, 36, 34, 24, 21, 4, 31, 24, 22, 25, 29, 36, 10, 13, 10, 42, 150, 31, 12, 8,
             66, 52, 5, 48, 12, 14, 3, 9, 1, 4, 7, 3, 3, 3, 2, 14, 4,
             28, 16, 24, 21, 28, 16, 16, 13, 6, 6, 4, 4, 5, 3, 6, 4, 3, 1, 13, 5, 5, 3, 5, 1, 1, 1, 22]


def plano(s: str) -> str:
    s = unicodedata.normalize("NFD", s.lower())
    return "".join(c for c in s if unicodedata.category(c) != "Mn")


def limpiar(s: str) -> str:
    s = s.replace("¶", " ")
    s = re.sub(r"<[^>]+>", "", s)
    s = re.sub(r"\s+", " ", s)
    return s.strip()


def cargar() -> dict:
    if len(sys.argv) > 1:
        with open(sys.argv[1], encoding="utf-8-sig") as f:
            return json.load(f)
    print(f"Descargando {URL}")
    req = urllib.request.Request(URL, headers={"User-Agent": "Logos-build"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return json.loads(r.read().decode("utf-8-sig"))


def main() -> None:
    datos = cargar()
    libros = datos["books"]
    if len(libros) != 66:
        raise SystemExit(f"Se esperaban 66 libros y llegaron {len(libros)}")

    biblia = {}
    avisos = []
    for i, libro in enumerate(libros, start=1):
        caps = libro["chapters"]
        if len(caps) != CAPITULOS[i - 1]:
            avisos.append(f"{libro.get('name')}: {len(caps)} capítulos (se esperaban {CAPITULOS[i - 1]})")
        for c_idx, cap in enumerate(caps, start=1):
            n_cap = int(cap.get("chapter", c_idx)) if isinstance(cap, dict) else c_idx
            versos = cap["verses"] if isinstance(cap, dict) else cap
            for v_idx, ver in enumerate(versos, start=1):
                if isinstance(ver, dict):
                    n_ver = int(ver.get("verse", v_idx))
                    texto = limpiar(str(ver.get("text", "")))
                else:
                    n_ver, texto = v_idx, limpiar(str(ver))
                biblia[(i, n_cap, n_ver)] = texto

    biblia = corregir(biblia)
    filas = [(*k, t, plano(t)) for k, t in sorted(biblia.items())]
    for a in avisos:
        print("Aviso:", a)

    os.makedirs(os.path.dirname(DESTINO), exist_ok=True)
    if os.path.exists(DESTINO):
        os.remove(DESTINO)
    db = sqlite3.connect(DESTINO)
    db.execute("PRAGMA page_size = 4096")
    db.execute(
        "CREATE TABLE versiculos (libro INTEGER NOT NULL, capitulo INTEGER NOT NULL, "
        "versiculo INTEGER NOT NULL, texto TEXT NOT NULL, plano TEXT NOT NULL, "
        "PRIMARY KEY (libro, capitulo, versiculo))"
    )
    db.executemany("INSERT OR REPLACE INTO versiculos VALUES (?, ?, ?, ?, ?)", filas)
    db.execute("CREATE TABLE info (clave TEXT PRIMARY KEY, valor TEXT)")
    db.executemany("INSERT INTO info VALUES (?, ?)", [
        ("nombre", "Reina-Valera 1909"),
        ("licencia", "Dominio público"),
        ("fuente", URL),
    ])
    # Android abre la base con este esquema; android_metadata evita que intente crearla.
    db.execute("CREATE TABLE android_metadata (locale TEXT)")
    db.execute("INSERT INTO android_metadata VALUES ('es_ES')")
    db.commit()
    db.execute("VACUUM")
    db.close()
    print(f"Listo: {len(filas)} versículos → {DESTINO} ({os.path.getsize(DESTINO) // 1024} KB)")


if __name__ == "__main__":
    main()
