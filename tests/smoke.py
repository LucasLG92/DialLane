"""Comprobación del APK en un emulador aislado con una instalación nueva de DialLane."""
import argparse
import base64
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("serial", help="Serie emulator-... del emulador de pruebas")
args = parser.parse_args()
if not re.fullmatch(r"emulator-\d+", args.serial):
    parser.error("Usa un emulador para las pruebas con proveedores ficticios.")
adb_path = Path(os.environ["ANDROID_SDK_ROOT"]) / "platform-tools" / "adb"

def adb(*parts):
    return subprocess.check_output([str(adb_path), "-s", args.serial, *parts], text=True, timeout=45)

def shell(*parts):
    return adb("shell", *parts)

def tree():
    result = shell("am", "instrument", "-w", "es.sintonia.qa/.Tree")
    encoded = re.search(r"tree=(\S+)", result)
    if encoded:
        return list(ET.fromstring(base64.b64decode(encoded[1])).iter("node"))
    return []

def locate(label):
    for _ in range(15):
        matches = [n for n in tree() if label in (n.get("text"), n.get("content-desc"))]
        if matches:
            return next((n for n in matches if n.get("clickable") == "true"), matches[0])
        time.sleep(.3)
    raise AssertionError(f"No se encontró en pantalla: {label}")

def tap(label):
    bounds = list(map(int, re.findall(r"-?\d+", locate(label).get("bounds"))))
    l, t, r, b = bounds
    shell("input", "tap", str((l+r)//2), str((t+b)//2))
    time.sleep(.35)

def check_transport():
    nodes = tree()
    labels = {n.get("content-desc") for n in nodes}
    assert {"Emisora anterior", "Silenciar FM", "Emisora siguiente"} <= labels
    assert not {"Volumen", "Volumen multimedia"} & labels
    assert all(n.get("class") != "android.widget.SeekBar" for n in nodes)

for app in ("inspector", "fm", "uno"):
    adb("install", "-r", str(root / "build" / "tests" / f"{app}.apk"))
# This fixture asserts Spanish text. Run it with an explicit app locale on API 33+.
if int(shell("getprop", "ro.build.version.sdk").strip()) >= 33:
    shell("cmd", "locale", "set-app-locales", "es.sintonia.inicio", "--locales", "es-ES")
# Android's one-off immersive-mode tutorial can cover the first station row.
shell("settings", "put", "secure", "immersive_mode_confirmations", "confirmed")
shell("am", "force-stop", "es.sintonia.inicio")
shell("am", "start", "-W", "-n", "es.sintonia.inicio/.MainActivity")
locate("Guarda tus emisoras desde Radio.")
# Pull from inside the clock so the system does not intercept its own screen-edge gesture.
l, t, r, b = map(int, re.findall(r"-?\d+", locate("Ajustes rápidos").get("bounds")))
x, start = str((l + r) // 2), (b - t) // 2
shell("input", "swipe", x, str(start), x, str(start + (b - t) * 2), "250")
locate("Brillo de DialLane")
locate("Wi-Fi")
locate("Bluetooth")
shell("input", "keyevent", "4")
locate("Guarda tus emisoras desde Radio.")
tap("Ajustes rápidos")
tap("Cerrar")
tap("Radio")
tap("Controles flotantes")
locate("Bajar volumen")
locate("Subir volumen")
tap("Atrás")
locate("Guarda tus emisoras desde Radio.")
tap("Radio")
# The fixture transmits in Spain, independently of the emulator's system region.
def choose_country(current, target):
    tap("Opciones de radio")
    tap("Directorio de emisoras")
    tap(current)
    for _ in range(20):
        screen = tree()
        if any(n.get("text") == target for n in screen):
            break
        scroll = next(n for n in screen if n.get("class") == "android.widget.ListView")
        l, t, r, b = map(int, re.findall(r"-?\d+", scroll.get("bounds")))
        x = str((l + r) // 2)
        shell("input", "swipe", x, str(b - 24), x, str(t + 24), "520")
        time.sleep(.25)
    tap(target)
    tap("CERRAR")


choose_country("Todos los países", "España")
check_transport()
tap("Guardar LOS40")
tap("Favoritas")
locate("Quitar de favoritas LOS40")
tap("Disponibles")
tap("Sintonizar Cadena SER, 100,4 FM")
locate("FM  ·  100,4 MHz")
tap("Guardar COPE")
locate("Quitar de favoritas COPE")
locate("FM  ·  100,4 MHz")
tap("Quitar de favoritas COPE")
tap("Sintonizar LOS40, 96,0 FM")
tap("Inicio")
locate("LOS40, 96,0 FM")
locate("Blinding Lights")
assert all(n.get("text") != "Emisoras guardadas" for n in tree())
tap("Emisora anterior")
locate("Radio Nacional")
tap("LOS40, 96,0 FM")
tap("Silenciar FM")
tap("Activar sonido FM")
tap("Emisora siguiente")
locate("Cadena SER")
shell("cmd", "notification", "allow_listener", "es.sintonia.inicio/.SessionAccess")
shell("am", "startservice", "-n", "es.sintonia.pruebamedia.uno/es.sintonia.check.PlayerService",
      "--es", "state", "playing", "--es", "title", "Prueba", "--ez", "art", "false")
locate("Prueba")
tap("LOS40, 96,0 FM")
locate("Blinding Lights")
check_transport()
print("FM, favoritos, cambio de fuente y controles de Inicio y Radio verificados.")

# The same PI must not borrow another country's identity when only a frequency is reported.
tap("Radio")
fixture = "es.sintonia.prueba/.RadioFixture"
try:
    shell("am", "startservice", "-n", fixture, "--es", "piFixture", "us")
    locate("FM  ·  90,3 MHz")
    assert all(n.get("text") != "KEXP" for n in tree())
    choose_country("España", "Estados Unidos")
    locate("KEXP")
    shell("am", "startservice", "-n", fixture, "--es", "piFixture", "gb")
    choose_country("Estados Unidos", "Reino Unido")
    locate("BBC Radio 1")
finally:
    shell("am", "startservice", "-n", fixture, "--es", "piFixture", "off")
print("RBDS por país comprobado sin nombre ni imagen del sintonizador.")
