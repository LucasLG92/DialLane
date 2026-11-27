# Preparar la JIUYIN para DialLane

En el coche solo tienes que instalar **DialLane-14.6.4.apk**. El programa de inventario se ejecuta en el ordenador. DialLane y el inventario funcionan con la radio desconectada de Internet. La activación de fábrica del receptor de CarPlay se comprueba al recibir el equipo. CarPlay inalámbrico necesita mantener disponibles el Wi-Fi y el Bluetooth para el enlace con el iPhone.

## Al recibir la unidad

1. Con el coche aparcado, fotografía **Acerca del dispositivo** y la pantalla de información de fábrica donde aparezca la **MCU**. Guarda modelo, revisión de placa, compilación y versión de MCU. El anuncio del producto agrupa varias variantes.
2. Con el software de fábrica, sintoniza dos emisoras de tu zona y apunta sus frecuencias. Comprueba los botones del volante, el volumen, el balance del DSP, la cámara al engranar marcha atrás y la reconexión del iPhone tras cortar y dar el contacto. Anota qué aplicación abre CarPlay.
3. Instala el APK desde USB. En DialLane entra en **Radio**. Comprueba **Disponibles**, las dos flechas y la estrella de favoritos. Si la radio emplea una app propia, usa **Ajustes → Aplicaciones → Vincular aplicaciones → Radio FM**. Si el fabricante publica la FM únicamente como sesión multimedia, abre una vez la radio de fábrica, concede el acceso opcional a sesiones multimedia en DialLane y vuelve a Inicio.
4. En **Conexión**, vincula el receptor que hayas probado con el iPhone. Si se llama ZLink, elige esa app. En **Ajustes → Audio**, prueba el ecualizador. **Ajustes → Sistema → Información y diagnóstico** muestra la placa, el proveedor FM y los componentes vinculados. Conserva una foto de esa pantalla con la FM activa.
5. Cuando el inicio, la FM y CarPlay respondan tanto en frío como tras el modo de espera, puedes elegir DialLane en **Ajustes → Aplicaciones → Pantalla de inicio predeterminada**.

## Inventario por Wi-Fi o USB

Si la radio ofrece **Opciones de desarrollador → Depuración inalámbrica**, conecta la unidad y el ordenador a la misma red local. En la radio elige vincular con código, ejecuta `adb pair IP:PUERTO_DE_VINCULACION` y escribe el código que aparece. Comprueba la conexión con `adb devices`. Si hace falta, ejecuta `adb connect IP:PUERTO_DE_CONEXION` con el puerto de la pantalla principal de depuración inalámbrica. Se puede hacer con el router desconectado de Internet. El inventario acepta el identificador que aparece en `adb devices` por cualquiera de las dos conexiones.

En un ordenador con Python 3.8 o posterior y Android SDK Platform-Tools, descomprime este kit y abre una terminal en su carpeta. Si el equipo ofrece depuración USB, habilítala temporalmente, conecta su puerto de datos al ordenador y acepta la autorización USB en la pantalla de la radio. Puedes descargar las herramientas previamente en el ordenador. [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) · [Documentación de ADB](https://developer.android.com/tools/adb)

En Windows, con adb en el PATH, ejecuta

```powershell
py -3 inventario.py --salida inventario-jiuyin.json
```

En Linux o macOS ejecuta

```sh
python3 inventario.py --salida inventario-jiuyin.json
```

Si adb está en otra carpeta, añade `--adb "ruta/al/adb"` (en Windows, selecciona `adb.exe`). Si hay varios equipos conectados, `adb devices` muestra sus identificadores. Añade `--serie IDENTIFICADOR` para elegir el de la radio. Cuando termines, desactiva la depuración USB.

El JSON se guarda en el ordenador. Contiene la compilación, la placa, los paquetes instalados y deshabilitados del usuario activo, el inicio predeterminado, los paneles de audio y los servicios multimedia declarados. Una lista vacía de servicios FM también es un resultado válido. Un servicio privado puede quedar fuera de la consulta. Los nombres parecidos a ZLink, radio, MCU o DSP son pistas para contrastar con una prueba en el equipo. El informe marca las consultas incompatibles con esa versión de Android. Si el USB de la unidad solo admite memorias, las dos fotos y el diagnóstico de DialLane permiten empezar la revisión.

## Limpieza y firmware

- **Para despejar la pantalla**, mantén pulsada una aplicación en el cajón de DialLane y elige ocultarla. Puedes recuperarla en Ajustes → Aplicaciones. Ocultarla cambia su visibilidad en DialLane.
- **Para reducir procesos**, compara el inventario con las funciones que utilizas. Una aplicación de entretenimiento instalada por separado es una primera candidata si en su ficha Android ofrece **Inhabilitar**. Haz un cambio cada vez y anota el nombre del paquete y su estado anterior. Vuelve a habilitarla desde la misma ficha si aparece una regresión.
- **Para preservar el coche**, conserva el proveedor de FM que muestre DialLane, el receptor de CarPlay con sus datos de activación, el DSP, los servicios de MCU/CAN, la cámara y los controles de encendido y suspensión. Mantén disponible el inicio de fábrica mientras validas el conjunto. Tras cada cambio, repite la escucha por antena, el cambio FM/CarPlay y el retorno después del contacto.
- **Para evaluar el firmware**, distingue compilación Android, versión de MCU y revisión de placa. Una actualización debe corresponder a esa combinación y tener procedimiento de recuperación y paquete original identificados. El inventario da una referencia para contrastar con el vendedor. En esta fase basta con cambiar el launcher y probar la limpieza reversible.

La interfaz FM, los favoritos y los logos viven en el APK. La electrónica de antena sigue necesitando un controlador de la placa. Si la radio ofrece un servicio o una sesión FM compatible, DialLane puede enviarle las órdenes de sintonía. Las flechas y el barrido se habilitan según las capacidades y emisoras que publique el proveedor. La posibilidad de incorporar un adaptador específico depende de la placa y de la interfaz que ofrezca su firmware. [Arquitectura de radio de Android](https://source.android.com/docs/automotive/radio)

### Deshabilitar por USB una app ya identificada

Para una app prescindible confirmada y habilitada en el inventario, sustituye `ID_USUARIO` por el número de **Usuario Android** y `PAQUETE_ELEGIDO` por su identificador completo. Ejecuta una sola orden de cambio y prueba el coche antes de tratar otra app. Usa el mismo equipo que seleccionaste para el inventario. Si hay varios, añade `-s IDENTIFICADOR` después de `adb`.

```sh
adb shell pm disable-user --user ID_USUARIO PAQUETE_ELEGIDO
```

Para volver a habilitar ese paquete para el mismo usuario, ejecuta

```sh
adb shell pm enable --user ID_USUARIO PAQUETE_ELEGIDO
```

Si el fabricante protege ese paquete, Android puede rechazar la orden. Conserva ese resultado en la revisión del inventario.
