#!/usr/bin/env bash
# Uso: tras tests/build.sh, ejecutar con un emulador AOSP limpio, sin proveedores de radio.
set -euo pipefail
serial="${1:-}"
[[ "$serial" =~ ^emulator-[0-9]+$ ]] || { echo 'Indica la serie de un emulador de pruebas.' >&2; exit 2; }
here="$(cd "$(dirname "$0")" && pwd)"
project="$(cd "$here/../../.." && pwd)"
adc=("${ANDROID_SDK_ROOT:?Se necesita el SDK de Android}/platform-tools/adb" -s "$serial")
fixture="$project/build/tests/fm.apk"
[[ -f "$fixture" ]] || { echo 'Compila el proveedor de prueba con tests/build.sh.' >&2; exit 2; }
for pkg in es.sintonia.prueba es.sintonia.fmcheck com.example.openradiofm; do
    if [[ -n "$("${adc[@]}" shell pm path "$pkg")" ]]; then
        echo "Usa un emulador limpio: ya contiene $pkg." >&2
        exit 2
    fi
done

temp="$(mktemp -d)"
probe_installed=false
fixture_installed=false
seek_installed=false
clean() {
    if $seek_installed; then "${adc[@]}" uninstall com.example.openradiofm >/dev/null; fi
    if $probe_installed; then "${adc[@]}" uninstall es.sintonia.fmcheck >/dev/null; fi
    if $fixture_installed; then "${adc[@]}" uninstall es.sintonia.prueba >/dev/null; fi
    rm -rf "$temp"
}
trap clean EXIT
source_dir="$temp/src/main/java/es/sintonia/inicio"
mkdir -p "$source_dir" "$temp/src/main/assets" "$temp/src/main/res/values"
cp "$project/build.sh" "$temp/build.sh"
cp "$project/src/main/java/es/sintonia/inicio/"{RadioSession,OpenRadioFm,Station}.java "$source_dir/"
# El APK de prueba tiene su propio paquete de recursos.
sed -i '/^package es.sintonia.inicio;/a import es.sintonia.fmcheck.R;' "$source_dir/RadioSession.java"
cp "$here/Probe.java.in" "$source_dir/Probe.java"
cp "$here/AndroidManifest.xml.in" "$temp/src/main/AndroidManifest.xml"
cp "$project/src/main/res/values/strings.xml" "$temp/src/main/res/values/strings.xml"
bash "$temp/build.sh" "$temp/probe.apk"
"${adc[@]}" install "$fixture"
fixture_installed=true
"${adc[@]}" install "$temp/probe.apk"
probe_installed=true
result="$("${adc[@]}" shell am instrument -w es.sintonia.fmcheck/es.sintonia.inicio.Probe)"
echo "$result"
[[ "$result" == *'INSTRUMENTATION_RESULT: result=OK'* ]]

"${adc[@]}" uninstall es.sintonia.prueba >/dev/null
fixture_installed=false
"${adc[@]}" install "$project/build/tests/seekfixture.apk"
seek_installed=true
result="$("${adc[@]}" shell am instrument -w -e open true es.sintonia.fmcheck/es.sintonia.inicio.Probe)"
echo "$result"
[[ "$result" == *'INSTRUMENTATION_RESULT: result=OK'* ]]
