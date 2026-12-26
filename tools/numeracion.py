"""
Pasa la Reina-Valera 1909 a la numeración de versículos más usada hoy (31,102 versículos).

La edición de 1909 divide distinto algunos capítulos (por ejemplo, Jonás 1:17 era 2:1). El archivo
de origen la metió a la fuerza en la numeración de la King James: dejó 18 versículos vacíos, otros
corridos y algunos pegados en uno solo. Aquí se reparten de nuevo. Las palabras no cambian; solo su
número (y una «Y» que pasa a minúscula al quedar en medio de una frase, en 1 Crónicas 21:15).

Cada tramo toma los versículos seguidos desde «ini» hasta «fin», parte los que venían pegados justo
antes de cada frase de «partir», une los de «unir» con el versículo anterior y los numera de nuevo.
"""

TOTAL = 31102

# (libro, ini, fin, {(cap, ver): [frases donde empieza un versículo nuevo]}, [(cap, ver) que se unen al anterior])
TRAMOS = [
    (4, (12, 16), (13, 33), {(13, 33): ["También vimos allí gigantes"]}, []),
    (4, (29, 40), (30, 16), {(30, 16): ["Estas son las ordenanzas"]}, []),
    (7, (14, 18), (14, 20), {(14, 20): ["Y la mujer de Samsón"]}, [(14, 19)]),
    (9, (23, 29), (24, 22), {(24, 22): ["Entonces David juró"]}, []),
    (10, (20, 25), (20, 26), {(20, 25): ["é Ira Jaireo"]}, []),
    (11, (22, 43), (22, 53), {(22, 53): ["Porque sirvió á Baal"]}, [(22, 44)]),
    (13, (21, 15), (21, 30), {(21, 30): ["Mas David no pudo"]}, [(21, 16)]),
    (14, (33, 10), (33, 25), {(33, 10): ["por lo cual Jehová trajo"]}, []),
    (18, (35, 15), (35, 16), {(35, 15): ["por eso Job abrió"]}, []),
    (18, (38, 39), (40, 24), {(39, 30): [
        "Ella habita", "Desde allí acecha", "Sus pollos chupan",
        "A más de eso respondió Jehová", "¿Es sabiduría contender", "Y respondió Job á Jehová",
        "He aquí que yo soy vil", "Una vez hablé",
    ]}, []),
    (28, (11, 12), (12, 14), {(12, 14): ["Enojado ha Ephraim"]}, []),
    (32, (1, 17), (2, 10), {(2, 10): ["Y mandó Jehová al pez"]}, []),
    (44, (19, 40), (19, 41), {(19, 40): ["Y habiendo dicho esto"]}, []),
    (47, (13, 12), (13, 14), {(13, 12): ["Todos los santos os saludan"]}, []),
]


def _error(msg):
    raise SystemExit(f"Numeración: {msg}. ¿Cambió el archivo de origen?")


def corregir(versos: dict) -> dict:
    """versos: {(libro, capítulo, versículo): texto}, incluidos los vacíos. Devuelve otro igual, corregido."""
    nuevo = dict(versos)
    for libro, ini, fin, partir, unir in TRAMOS:
        lugares = sorted(k for k in versos if k[0] == libro and ini <= k[1:] <= fin)
        trozos = []
        for k in lugares:
            texto = versos[k]
            if not texto:
                continue
            if k[1:] in unir:
                if trozos[-1].endswith(","):
                    texto = texto[0].lower() + texto[1:]
                trozos[-1] += " " + texto
                continue
            for frase in partir.get(k[1:], []):
                if texto.count(frase) != 1:
                    _error(f"no encontré «{frase}» en {k}")
                antes, texto = texto.split(frase)
                trozos.append(antes.strip())
                texto = frase + texto
            trozos.append(texto)
        if len(trozos) != len(lugares):
            _error(f"en el libro {libro}, {ini}-{fin}, hay {len(trozos)} textos para {len(lugares)} versículos")
        nuevo.update(zip(lugares, trozos))

    vacios = [k for k, t in nuevo.items() if not t]
    if vacios:
        _error(f"quedaron versículos vacíos: {vacios[:10]}")
    if len(nuevo) != TOTAL:
        _error(f"hay {len(nuevo)} versículos y se esperaban {TOTAL}")
    letras = lambda d: "".join(d[k] for k in sorted(d)).replace(" ", "").lower()
    if letras(nuevo) != letras(versos):
        _error("el texto cambió al renumerar")
    return nuevo
