#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?Se necesita JDK 17}" "${ANDROID_SDK_ROOT:?Se necesita Android SDK}"
export PATH="$JAVA_HOME/bin:$PATH"
tools="$ANDROID_SDK_ROOT/build-tools/35.0.1"
platform="$ANDROID_SDK_ROOT/platforms/android-35/android.jar"
dest="$(cd .. && pwd)/build/tests"
key="$dest/pruebas.jks"
mkdir -p "$dest"
if [[ ! -f "$key" ]]; then
    (umask 077; keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias tests -keyalg RSA -validity 10000 -dname 'CN=Pruebas locales' -noprompt)
fi
for name in fm inspector uno dos seekfixture; do
    src="$name"
    if [[ "$name" == uno || "$name" == dos ]]; then src=music; fi
    dir="$(mktemp -d "$dest/tmp.XXXXXXXX")"
    mkdir "$dir/generated" "$dir/classes" "$dir/dex"
    sed "s/pruebamedia.uno/pruebamedia.$name/" "$src/AndroidManifest.xml" > "$dir/AndroidManifest.xml"
    resources=()
    if [[ -d "$src/res" ]]; then
        "$tools/aapt2" compile --dir "$src/res" -o "$dir/res.zip"
        resources+=("$dir/res.zip")
    fi
    "$tools/aapt2" link -I "$platform" --manifest "$dir/AndroidManifest.xml" --java "$dir/generated" -o "$dir/package.apk" "${resources[@]}"
    mapfile -d '' java_files < <(find "$dir/generated" "$src" -name '*.java' -print0)
    javac --release 8 -encoding UTF-8 -classpath "$platform" -d "$dir/classes" "${java_files[@]}"
    jar cf "$dir/classes.jar" -C "$dir/classes" .
    "$tools/d8" --min-api 23 --lib "$platform" --output "$dir/dex" "$dir/classes.jar"
    jar uf "$dir/package.apk" -C "$dir/dex" classes.dex
    "$tools/zipalign" -f 4 "$dir/package.apk" "$dir/aligned.apk"
    "$tools/apksigner" sign --ks "$key" --ks-pass pass:android --out "$dest/$name.apk" "$dir/aligned.apk"
    "$tools/apksigner" verify "$dest/$name.apk"
    rm -r "$dir"
done
