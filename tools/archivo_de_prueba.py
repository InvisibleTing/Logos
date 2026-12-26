"""Convierte la Reina-Valera 1865 (dominio público) al formato con códigos USFM, para probar el importador.

Agrega a propósito lo que hace difícil un archivo real: copias en «html» que pesan mucho, títulos,
una introducción, un libro fuera de los 66 y versículos partidos en dos trozos.
"""
import json
import sys

USFM = ("GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SNG ISA JER LAM EZK DAN "
        "HOS JOL AMO OBA JON MIC NAM HAB ZEP HAG ZEC MAL MAT MRK LUK JHN ACT ROM 1CO 2CO GAL EPH PHP COL 1TH 2TH "
        "1TI 2TI TIT PHM HEB JAS 1PE 2PE 1JN 2JN 3JN JUD REV").split()

libros = []
for cod, libro in zip(USFM, json.load(open(sys.argv[1], encoding="utf-8-sig"))["books"]):
    caps = [{"usfm": f"{cod}.INTRO", "items": [{"type": "paragraph", "verse_numbers": [], "lines": ["Introducción"]}]}]
    for cap in libro["chapters"]:
        items = [{"type": "heading1", "verse_numbers": [], "lines": ["Título"]}]
        for v in cap["verses"]:
            palabras = v["text"].split()
            mitad = len(palabras) // 2 if v["verse"] % 5 == 0 else len(palabras)
            for trozo in (palabras[:mitad], palabras[mitad:]):
                if trozo:
                    items.append({"type": "verse", "verse_numbers": [v["verse"]], "lines": [" ".join(trozo)], "rlw_lines": []})
        html = "".join(f"<p class='v'><span>{i['lines'][0]}</span></p>" for i in items) * 4
        caps.append({"usfm": f"{cod}.{cap['chapter']}", "previous": None, "next": {"usfm": "x"}, "html": html, "items": items})
    libros.append({"usfm": cod, "human": libro["name"], "chapters": caps})
libros.insert(39, {"usfm": "TOB", "human": "Tobías", "chapters": [
    {"usfm": "TOB.1", "items": [{"type": "verse", "verse_numbers": [1], "lines": ["No debe importarse"]}]}]})
with open(sys.argv[2], "w", encoding="utf-8") as f:
    f.write("\ufeff")
    json.dump({"local_title": "Reina-Valera 1865", "local_abbreviation": "RV1865", "books": libros}, f, ensure_ascii=False)
