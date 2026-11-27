#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
sdk_root="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
: "${sdk_root:?Configura ANDROID_SDK_ROOT con la ruta del SDK de Android.}"
: "${JAVA_HOME:?Configura JAVA_HOME con la ruta del JDK 17.}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

tools_dir="$sdk_root/build-tools/35.0.1"
platform_jar="$sdk_root/platforms/android-35/android.jar"
if [[ ! -x "$tools_dir/aapt2" || ! -f "$platform_jar" ]]; then
    printf '%s\n' 'Instala Android SDK Platform 35 y Build-Tools 35.0.1.' >&2
    exit 1
fi

cache="$project_dir/build"
signing_key="${SINTONIA_SIGNING_KEY:-$cache/sintonia-dev.jks}"
artifact="${1:-$cache/diallane.apk}"
sources="$project_dir/src/main"
mkdir -p "$cache" "$(dirname "$artifact")" "$(dirname "$signing_key")"
build_dir="$(mktemp -d "$cache/compile.XXXXXXXX")"
trap 'rm -rf "$build_dir"' EXIT
mkdir "$build_dir/generated" "$build_dir/classes" "$build_dir/dex"

assets="$sources/assets"
if [[ -d "$project_dir/catalogo/logos" ]]; then
    assets="$build_dir/assets"
    cp -R "$sources/assets" "$assets"
    python3 "$project_dir/tools/unpack_logos.py" "$project_dir/catalogo/logos" "$assets"
fi

"$tools_dir/aapt2" compile --dir "$sources/res" -o "$build_dir/resources.zip"
"$tools_dir/aapt2" link -I "$platform_jar" --manifest "$sources/AndroidManifest.xml" \
    -A "$assets" --java "$build_dir/generated" -o "$build_dir/base.apk" "$build_dir/resources.zip"

mapfile -d '' java_sources < <(find "$sources/java" "$build_dir/generated" -name '*.java' -print0)
"$JAVA_HOME/bin/javac" --release 8 -encoding UTF-8 -classpath "$platform_jar:$sdk_root/platforms/android-35/optional/android.car.jar" \
    -d "$build_dir/classes" "${java_sources[@]}"
"$JAVA_HOME/bin/jar" cf "$build_dir/classes.jar" -C "$build_dir/classes" .
"$tools_dir/d8" --release --min-api 23 --lib "$platform_jar" --lib "$sdk_root/platforms/android-35/optional/android.car.jar" \
    --output "$build_dir/dex" "$build_dir/classes.jar"
"$JAVA_HOME/bin/jar" uf "$build_dir/base.apk" -C "$build_dir/dex" classes.dex
"$tools_dir/zipalign" -f 4 "$build_dir/base.apk" "$build_dir/aligned.apk"

if [[ ! -f "$signing_key" ]]; then
    (
        umask 077
        "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$signing_key" -storetype PKCS12 \
            -storepass android -alias sintonia-local -keyalg RSA -keysize 3072 \
            -validity 10000 -dname 'CN=Sintonia local' -noprompt
    )
fi
"$tools_dir/apksigner" sign --ks "$signing_key" --ks-pass pass:android \
    --ks-key-alias sintonia-local --out "$build_dir/signed.apk" "$build_dir/aligned.apk"
"$tools_dir/apksigner" verify "$build_dir/signed.apk"
install -m 0644 "$build_dir/signed.apk" "$artifact"
printf '%s\n' "$artifact"
