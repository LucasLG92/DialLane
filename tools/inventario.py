#!/usr/bin/env python3
"""Inventario local por ADB de una unidad Android. Requiere Python 3 y adb."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import sys

PROPERTIES = {
    "Fabricante": "ro.product.manufacturer", "Marca": "ro.product.brand",
    "Modelo": "ro.product.model", "Producto": "ro.product.name", "Dispositivo": "ro.product.device",
    "Placa": "ro.product.board", "Plataforma": "ro.board.platform", "Hardware": "ro.hardware",
    "Proveedor del SoC": "ro.soc.manufacturer", "Modelo del SoC": "ro.soc.model",
    "Android declarado": "ro.build.version.release", "API": "ro.build.version.sdk",
    "Compilación": "ro.build.display.id", "Huella de compilación": "ro.build.fingerprint",
    "Parche de seguridad declarado": "ro.build.version.security_patch",
}
PACKAGE = re.compile(r"^(?:package:)([\w.]+)$")
COMPONENT = re.compile(r"^[\w.]+/[\w.$]+$")
NO_MATCH = {"No services found", "No activities found", "No activity found"}
HINTS = {
    "Posibles receptores de proyección": r"zlink|tlink|carletter|autokit|speedplay|phonelink|carlink",
    "Posibles componentes del coche o del audio": r"canbus|canbox|backcar|reversecamera|mcu|radio|tuner|equalizer|dsp",
}


def run(args):
    return subprocess.run(args, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True,
                          encoding="utf-8", errors="replace", timeout=25)


def pick_device(adb, requested):
    result = run([adb, "devices"])
    if result.returncode:
        raise ValueError("adb no ha podido enumerar los equipos.")
    devices = {fields[0]: fields[1] for line in result.stdout.splitlines()
               if len(fields := line.split()) >= 2 and fields[1] in {"device", "offline", "unauthorized"}}
    if requested is None:
        if len(devices) != 1:
            raise ValueError("Conecta una unidad por ADB. Si hay varias, usa adb devices y --serie para elegirla.")
        requested = next(iter(devices))
    if devices.get(requested) != "device":
        raise ValueError("Equipo sin conexión autorizada. Comprueba la conexión ADB y su autorización en la unidad.")
    return requested


def inventory(adb, serial):
    failures = []
    def shell(*args):
        return run([adb, "-s", serial, "shell", *args])

    user = shell("am", "get-current-user")
    if user.returncode or not user.stdout.strip().isdigit():
        raise ValueError("El equipo no ha comunicado el usuario Android activo.")
    android_user = user.stdout.strip()

    def packages(*flags):
        result = shell("pm", "list", "packages", *flags, "--user", android_user)
        rows = [line.strip() for line in result.stdout.splitlines() if line.strip()]
        if result.returncode or any(not PACKAGE.fullmatch(row) for row in rows):
            raise ValueError("Android no pudo listar los paquetes del usuario activo.")
        return sorted({PACKAGE.fullmatch(row)[1] for row in rows})

    def components(label, verb, *intent):
        result = shell("cmd", "package", verb, "--components", "--user", android_user, *intent)
        rows = [line.strip() for line in result.stdout.splitlines() if line.strip()]
        if not result.returncode and (not rows or all(COMPONENT.fullmatch(x) for x in rows)):
            return sorted(set(rows))
        if any(x in NO_MATCH for x in rows):
            return []
        failures.append(label)
        return None

    properties = {}
    for label, prop in PROPERTIES.items():
        result = shell("getprop", prop)
        properties[label] = (result.stdout.strip() or None) if result.returncode == 0 else None

    system, other, disabled = packages("-s"), packages("-3"), packages("-d")
    if not system:
        raise ValueError("El equipo devolvió un inventario de sistema vacío.")
    installed = sorted(set(system + other))
    services = {}
    for label, verb, intent in [
            ("FM de antena declarada", "query-services", ["-a", "android.car.intent.action.PLAY_BROADCASTRADIO"]),
            ("Servicios multimedia visibles", "query-services", ["-a", "android.media.browse.MediaBrowserService"]),
            ("Paneles de efectos de audio", "query-activities", ["-a", "android.media.action.DISPLAY_AUDIO_EFFECT_CONTROL_PANEL"]),
            ("Inicio predeterminado", "resolve-activity", ["-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME"]),
    ]:
        services[label] = components(label, verb, *intent)
    return {
        "Equipo": properties, "Usuario Android": int(android_user),
        "MCU": "Anota el modelo y versión de MCU de la pantalla de información de fábrica.",
        "Componentes declarados": services,
        "Coincidencias orientativas por nombre de paquete": {
            label: [pkg for pkg in installed if re.search(pattern, pkg, re.I)] for label, pattern in HINTS.items()
        },
        "Paquetes de sistema": system, "Paquetes de usuario": other, "Paquetes deshabilitados": disabled,
        "Consultas sin soporte o fallidas": failures,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb", help="Ruta al ejecutable adb")
    parser.add_argument("--serie", help="Equipo elegido de adb devices")
    parser.add_argument("--salida", type=Path, help="Archivo JSON local. Por defecto se muestra en pantalla.")
    args = parser.parse_args()
    try:
        serial = pick_device(args.adb, args.serie)
        data = json.dumps(inventory(args.adb, serial), ensure_ascii=False, indent=2) + "\n"
        if args.salida:
            args.salida.write_text(data, encoding="utf-8")
            print("Inventario guardado en", args.salida)
        else:
            print(data, end="")
    except (OSError, ValueError, subprocess.TimeoutExpired) as exc:
        sys.exit(str(exc))


if __name__ == "__main__":
    main()
