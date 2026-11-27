# DialLane

[English](README.md) · [Descargar el APK para Android](https://github.com/LucasLG92/DialLane/releases/latest)

DialLane es una pantalla de inicio sin conexión para radios Android de coche. Permite sintonizar la FM por antena, tener las emisoras favoritas a mano y abrir el receptor del teléfono que trae el coche. La aplicación sigue el idioma de Android. Incluye español e inglés y utiliza inglés para los demás idiomas.

![Inicio de DialLane en español](docs/home-es.png)

## Instalar en el coche

1. Descarga **DialLane-14.3.apk** de las versiones publicadas. Ábrelo con el gestor de archivos de la radio o instálalo desde el ordenador con `adb install -r DialLane-14.3.apk`. Si la unidad admite depuración inalámbrica, basta con conectar ambos a la misma red Wi-Fi local.
2. Abre **DialLane** desde el inicio de fábrica. Con el coche aparcado, entra en **Radio**, sintoniza una emisora, prueba las flechas y toca la estrella para guardarla.
3. En **Conexión**, vincula el receptor de CarPlay o Android Auto de la unidad. Desde **Ajustes → Audio** puedes vincular el ecualizador de fábrica.
4. Cuando hayas comprobado el sonido, los mandos del volante y la cámara de marcha atrás, puedes elegir DialLane como pantalla de inicio predeterminada en Android. En ese mismo menú puedes volver al launcher de fábrica.

## Qué hace la radio

La recepción depende del sintonizador del coche. Si admite búsqueda por antena, **Siguiente** avanza hasta una señal que el equipo considera suficiente. Si publica una lista de emisoras, la flecha sintoniza la siguiente disponible. Algunos fabricantes reservan el sintonizador a su aplicación. CarPlay, Android Auto y el DSP también utilizan aplicaciones compatibles instaladas en la unidad.

El directorio español reconoce 923 fichas sin conexión. Las emisoras y frecuencias locales las proporciona el receptor, también fuera de España. El launcher muestra las imágenes que entrega el sintonizador, las guardadas o las que añadas localmente. Las fichas también tienen distintivos tipográficos. DialLane funciona sin permiso de Internet.

## Compilar y probar

Necesitas Linux, JDK 17, Android SDK Platform 35 y Build-Tools 35.0.1. Define `JAVA_HOME` y `ANDROID_SDK_ROOT` y ejecuta lo siguiente en la carpeta del proyecto.

```sh
./build.sh
python3 tests/verify_offline.py build/diallane.apk
```

El script crea una clave de desarrollo privada en `build/` para tus compilaciones. Android exige conservar la firma para actualizar una instalación. Usa el APK publicado si quieres recibir las actualizaciones del proyecto.

Para ejecutar las pruebas de radio y de interfaz utiliza un emulador limpio con Android 13 o posterior. Sustituye la serie por la que muestre `adb devices`.

```sh
./tests/build.sh
bash tests/fm/contract/verify.sh emulator-5554
adb -s emulator-5554 install build/diallane.apk
python3 tests/smoke.py emulator-5554
```

## Compatibilidad e idiomas

Requiere Android 6.0 o posterior. Las pruebas de desarrollo usan sintonizadores simulados. La recepción de la JIUYIN, la reconexión de ZLink y los mandos del volante están pendientes de prueba en el coche. Para compartir compatibilidad, indica modelo, versión de Android, MCU y aplicación de radio de fábrica. [Preparar la JIUYIN y sacar el inventario](tools/Preparar-la-JIUYIN.md)

En Android 13 o posterior puedes elegir el idioma de DialLane desde los ajustes de idioma de aplicaciones. Para añadir una traducción, copia las cadenas y listas de `src/main/res/values/` a `values-xx/`, conserva los argumentos de formato y declara el idioma en `res/xml/locales_config.xml`.

El código de DialLane se publica bajo [Apache 2.0](LICENSE). Los créditos del directorio y de las imágenes figuran en las [notas del catálogo](catalogo/README.md).
