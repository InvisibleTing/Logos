"""Recorre la app en el emulador de GitHub Actions y guarda capturas en capturas/. Lo usa probar.yml."""
import os
import re
import subprocess
import sys
import time

PAQ = "io.github.invisibleting.logos"
os.makedirs("capturas", exist_ok=True)
fallos = []


def adb(*a, binario=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=60)
    return r.stdout if binario else r.stdout.decode("utf-8", "replace")


def foto(nombre):
    with open(f"capturas/{nombre}.png", "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", binario=True))


def nodos():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/v.xml")
        x = adb("shell", "cat", "/sdcard/v.xml")
        r = [(m[1], m[2], [int(n) for n in re.findall(r"\d+", m[3])])
             for m in re.finditer(r'text="([^"]*)".*?content-desc="([^"]*)".*?bounds="([^"]*)"', x)]
        if r:
            return r
        time.sleep(1)
    return []


def buscar(texto, exacto=True):
    for t, d, b in nodos():
        if (texto in (t, d)) if exacto else (texto in t or texto in d):
            return b
    return None


def tocar(texto, exacto=True, espera=1.5):
    b = buscar(texto, exacto)
    if not b:
        fallos.append(f"no encontré «{texto}»")
        print("FALLO", texto, [t or d for t, d, _ in nodos() if t or d][:40])
        return False
    adb("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
    time.sleep(espera)
    return True


def ver(texto):
    ok = buscar(texto, False) is not None
    print("OK" if ok else "FALLO", "veo", texto)
    if not ok:
        fallos.append(f"no veo «{texto}»")


adb("logcat", "-c")
adb("shell", "am", "start", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", f"{PAQ}/.MainActivity")
time.sleep(1.5)
foto("00_intro")
time.sleep(14)
foto("01_guia")
tocar("Saltar")
foto("02_inicio")
ver("VERSÍCULO DEL DÍA")
tocar("Biblia", espera=3)
foto("03_lector")
ver("En el principio".replace("En", "EN"))
tocar("RV1909")
foto("04_menu_version")
caja = [b for t, d, b in nodos() if t.startswith("VBL ·")]
if caja:
    b = caja[-1]
    adb("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
    time.sleep(2)
else:
    fallos.append("no está VBL en el menú")
foto("05_paralelo")
ver("RV1909 + VBL")
tocar("1 EN el principio", False)
foto("06_seleccion")
tocar("Comparar")
foto("07_comparar")
ver("Palabra de Dios para ti")
tocar("Cerrar")
tocar("1 EN el principio", False)
tocar("RVR1960+")
foto("07b_en_linea")
ver("Nueva Versión Internacional")
tocar("RVR1960 · Reina-Valera 1960", espera=4)
actividad = adb("shell", "dumpsys", "activity", "activities")
abierto = re.findall(r"dat=(https://www\.bible\.com\S*)", actividad)
print("ENLACE", abierto[:1])
arriba = re.search(r"topResumedActivity=.*", actividad)
print("ENCIMA", arriba[0][:160] if arriba else "?")
if arriba and PAQ in arriba[0]:
    fallos.append("el enlace no abrió el navegador")
adb("shell", "am", "start", "-n", f"{PAQ}/.MainActivity")
time.sleep(3)
if not buscar("Quitar color"):
    tocar("1 EN el principio", False)
b = buscar("Quitar color")
if b:  # el primer color está a la izquierda, a la misma altura
    adb("shell", "input", "tap", "90", str((b[1] + b[3]) // 2))
    time.sleep(1.5)
foto("08_subrayado")
tocar("Mis notas", espera=2)
foto("09_notas")
ver("Juan 1:1")
tocar("Buscar", espera=2)
tocar("Palabras o una cita: Jn 3:16")
adb("shell", "input", "text", "jonas%s1:17")
time.sleep(3)
foto("10_buscar_cita")
tocar("Ir a Jonás 1:17", espera=3)
foto("11_jonas")
ver("gran pez")
tocar("Diccionario", espera=2)
foto("12_diccionario")
tocar("Aarón", espera=2)
foto("13_termino")
tocar("Inicio", espera=2)
tocar("Ajustes", espera=2)
adb("shell", "input", "swipe", "300", "1500", "300", "500", "400")
time.sleep(1.5)
foto("14_ajustes")

# Importar una versión: la Reina-Valera 1865 (dominio público), que probar.yml prepara en /tmp/prueba.json
if os.path.exists("/tmp/prueba.json"):
    adb("push", "/tmp/prueba.json", "/sdcard/Download/prueba.json")
    for _ in range(4):
        if buscar("Importar versión (JSON)"):
            break
        adb("shell", "input", "swipe", "300", "1500", "300", "900", "400")
        time.sleep(1)
    tocar("Importar versión (JSON)", espera=4)
    foto("15_selector")
    if not buscar("prueba.json", False) and buscar("Show roots"):
        tocar("Show roots", espera=2)
        tocar("Downloads", espera=3)
    tocar("prueba.json", False, espera=3)
    for _ in range(30):
        if buscar("Importar versión"):
            break
        time.sleep(2)
    foto("16_importar")
    ver("RV1865")
    tocar("Importar", espera=3)
    for _ in range(40):
        if buscar("Entendido"):
            break
        time.sleep(3)
    foto("17_importada")
    ver("RV1865 ya está disponible")
    tocar("Entendido")
    ver("Importada · 31098 versículos")
    foto("18_versiones")

vivo = adb("shell", "pidof", PAQ).strip()
log = adb("logcat", "-d", "-b", "crash")
with open("capturas/errores.txt", "w") as f:
    f.write("\n".join(fallos) + "\n\n" + log)
if PAQ in log or not vivo:
    fallos.append("la app se cerró")
    print(log[:6000])
print("RESULTADO:", "todo bien" if not fallos else fallos)
sys.exit(1 if fallos else 0)
