# DialLane

Lleva tus emisoras favoritas a la pantalla de inicio de la radio Android del coche. Toca una presintonía para escuchar la FM por antena, abre el navegador del móvil desde Conexión o busca una aplicación desde la misma barra lateral. El directorio y los logos van en el APK y funcionan sin Internet.

**[Descargar el APK para Android](https://github.com/LucasLG92/DialLane/releases/download/v14.8/DialLane-14.8.apk)** · [Notas de la versión](https://github.com/LucasLG92/DialLane/releases/tag/v14.8) · [English](README.md)

## Inicio

La emisora y la frecuencia ocupan el panel central. A la derecha, toca la tarjeta de una favorita para sintonizarla. La franja de color identifica la que está sonando. Tres botones grandes permiten retroceder, silenciar o reanudar la FM, y avanzar a la siguiente emisora. Toca el altavoz flotante para cambiar el volumen multimedia, volver atrás o ir a Inicio. Arrástralo donde te resulte cómodo. Para usarlo sobre otras aplicaciones, abre Ajustes → Sistema → Usar sobre otras aplicaciones y activa Controles flotantes en Accesibilidad de Android.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/es/night/home.png">
  <img src="docs/home-es.png" alt="Inicio con los controles de FM y cuatro presintonías guardadas">
</picture>

[Día](docs/home-es.png) · [Noche](docs/screenshots/es/night/home.png)

Desliza hacia abajo desde la parte superior de cualquier pestaña, o toca la cápsula de Wi‑Fi y Bluetooth, para abrir los ajustes rápidos. Desde ahí puedes elegir una red, abrir los ajustes de Bluetooth y regular el brillo de DialLane. «Usar brillo del sistema» restaura el ajuste de Android.

## Radio

Elige entre las emisoras que detecta tu sintonizador y toca la estrella para guardarlas. En equipos compatibles, las flechas buscan una señal con buena recepción o recorren la lista disponible. Si la emisora transmite la canción y el sintonizador la comunica, también aparece en pantalla.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/es/night/radio.png">
  <img src="docs/screenshots/es/day/radio.png" alt="Lista de emisoras FM con frecuencias y estrellas de favoritas">
</picture>

[Día](docs/screenshots/es/day/radio.png) · [Noche](docs/screenshots/es/night/radio.png)

El directorio sin conexión reúne 22.121 fichas que puedes buscar por nombre o país. Hay logos incluidos para 2.863 fichas, con su origen y licencia. [Cobertura por país](catalogo/coverage.tsv)

## Conexión

Ten CarPlay y Android Auto a mano. Vincula cada acceso al receptor que ya lleva tu radio, como ZLink, y ábrelo desde la barra lateral para seguir la ruta con el navegador del móvil.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/es/night/connection.png">
  <img src="docs/screenshots/es/day/connection.png" alt="Tarjetas de Conexión con la cuadrícula de CarPlay y el mapa y el reproductor de Android Auto">
</picture>

[Día](docs/screenshots/es/day/connection.png) · [Noche](docs/screenshots/es/night/connection.png)

## Aplicaciones

Busca por nombre y toca una aplicación para abrirla. Una pulsación larga te permite ocultar las que apenas usas. Puedes recuperarlas desde Ajustes.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/es/night/apps.png">
  <img src="docs/screenshots/es/day/apps.png" alt="Aplicaciones instaladas con buscador">
</picture>

[Día](docs/screenshots/es/day/apps.png) · [Noche](docs/screenshots/es/night/apps.png)

## Ajustes

Elige el tema claro para el día, oscuro u OLED para la noche, o programa a qué hora cambia la pantalla. También puedes ajustar el tamaño del texto y el color de los controles.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/es/night/settings.png">
  <img src="docs/screenshots/es/day/settings.png" alt="Ajustes de apariencia con cuatro vistas previas de tema">
</picture>

[Día](docs/screenshots/es/day/settings.png) · [Noche](docs/screenshots/es/night/settings.png)

## Instala DialLane en el coche

1. Descarga el APK firmado y ábrelo con el gestor de archivos de la radio. Desde un ordenador también puedes instalarlo con `adb install -r DialLane-14.8.apk`.
2. Con el coche aparcado, abre DialLane desde tu pantalla de inicio habitual. Prueba la FM y una presintonía. En **Conexión**, elige el receptor de CarPlay o Android Auto. En **Ajustes → Audio**, puedes vincular el ecualizador de fábrica.
3. Cuando hayas comprobado el sonido, los mandos del volante y la cámara de marcha atrás, elige DialLane como aplicación de inicio predeterminada en los ajustes de Android.

Requiere Android 6.0 o posterior. La FM integrada depende del sintonizador de fábrica. Si el fabricante reserva el acceso al sintonizador, DialLane puede abrir su aplicación de radio. La proyección del móvil requiere un receptor compatible instalado en el equipo. Las capturas muestran el APK publicado en un emulador Android con emisiones de FM de prueba. La prueba física con la JIUYIN está pendiente.

En **Ajustes → Sistema → Idioma de la aplicación** puedes elegir español, inglés, francés, alemán, italiano o portugués, o usar el idioma del equipo.

<details>
<summary>Compilación, pruebas y contribuciones</summary>

Para compilar en Linux necesitas Python 3, JDK 17, Android SDK Platform 35 y Build-Tools 35.0.1. Define `JAVA_HOME` y `ANDROID_SDK_ROOT`.

```sh
./build.sh
python3 tests/verify_offline.py build/diallane.apk
```

Ejecuta las pruebas de FM e interfaz en un emulador limpio con Android 13 o posterior. Sustituye la serie del ejemplo por la de `adb devices`. Las compilaciones locales usan una clave de desarrollo en `build/`. Instala el APK publicado para recibir actualizaciones firmadas por el proyecto.

```sh
./tests/build.sh
bash tests/fm/contract/verify.sh emulator-5554
adb -s emulator-5554 install build/diallane.apk
python3 tests/smoke.py emulator-5554
```

Para compartir la compatibilidad de tu radio, indica el modelo, las versiones de Android y MCU y la aplicación de FM de fábrica. Para añadir un idioma, traduce los recursos en `src/main/res/values-xx/`, conserva los argumentos de formato y registra el idioma en `AppLanguage.java` y `res/xml/locales_config.xml`. [Guía de la JIUYIN](tools/Preparar-la-JIUYIN.md)

</details>

[Licencia del código · Apache 2.0](LICENSE) · [Créditos de emisoras e imágenes](catalogo/README.md)
