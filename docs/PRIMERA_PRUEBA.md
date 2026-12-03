# Primera prueba en la Thor

Objetivo: Android 13 en la Thor; vídeo, juegos y lectores como fuentes independientes. No está verificada aún la compatibilidad física.

1. Copia el APK de `dist` a la Thor e instálalo. Es una compilación de depuración; Android puede pedir permiso al gestor de archivos para instalarla.
2. Abre **Open image** y elige una captura japonesa. Comprueba texto, selección, **Word** y **Kanji** antes de probar la captura en vivo.
3. En **Settings**, elige el idioma y descarga explícitamente los modelos de traducción. El tamaño mostrado es aproximado. Sin descargar modelos, el diccionario y OCR siguen funcionando.
4. En **Settings**, revisa los identificadores de las pantallas. Mueve el lector abajo con **Move reader** o con el lanzador de la Thor. No presupongas que el ID 1 es necesariamente la inferior.
5. Autoriza los resaltados mediante **Allow upper-screen highlights**. Inicia **Start capture** y acepta el diálogo de Android.
6. Pon la aplicación que quieras leer arriba. Con Jappo recibiendo el mando, pulsa **Capture / R1**. Comprueba que se reconoce el juego, no el lector ni una imagen negra.
7. Los resaltados son persistentes y representan la última captura. L1 los muestra/oculta. Tocarlos selecciona su bloque abajo. Vuelve a capturar si cambia la escena.
8. Cruceta/joystick izquierdo seleccionan; A abre y B vuelve. Joystick derecho cambia pestañas y desplaza la ficha. L1 muestra/oculta resaltados. La asignación de ejes requiere prueba real.
9. Activa **Automatic** solo después de comprobar la captura manual. **Recognize lower half only** ayuda con diálogos en la parte inferior.
10. Detén la captura con **Stop** o desde la notificación al acabar.

Si falla: indica en qué paso, copia el mensaje de estado y envía la información de **Settings → Capture & displays**. Para problemas de OCR, conserva la captura y la transcripción correcta si la conoces.

Esta alfa no pausa juegos arbitrariamente, no bloquea sus inputs, no ofrece atajos globales y no guarda historial. El modo automático, la colocación de resaltados y el foco entre pantallas siguen pendientes de validación en la Thor.

## Auditoría de recursos (0.1.1)

Usa `jappo-0.1.2-alpha.apk` para uso normal y temperatura/batería. La variante `jappo-0.1.1-alpha-leakcheck.apk` aparece como **Jappo Leak Check** y sirve para investigar objetos retenidos; sus volcados de memoria consumen recursos adicionales. No uses esa variante para comparar autonomía.

Desde 0.1.4 el modo automático continúa al consultar una frase; pausa cuando el lector no está visible o la pantalla está apagada. Si Android informa de presión térmica, reduce la frecuencia o pausa. Esto no garantiza temperaturas seguras: sigue pendiente medirlo con Eden en la Thor.

El protocolo detallado está en `RESOURCE_AUDIT.md`. No compartas volcados completos de memoria en este canal; pueden contener texto reconocido.

## Prueba de cambios 0.1.2

1. Instala sobre la anterior sin borrar datos.
2. En Settings activa Hide Android navigation: verifica espacio recuperado y gesto de borde para recuperar navegación.
3. Abre una frase: toca una palabra en el original; prueba cruceta/izquierdo y las tres pestañas. El original debe seguir visible mientras desplazas la ficha.
4. Abajo, Actions / Settings abre los controles secundarios. El nombre Jappo solo aparece en configuración.
5. Captura en Eden: comprueba rectángulos por línea y selección táctil del bloque. Espera más de 3,5 segundos: deben seguir.
6. L1 oculta y muestra, sin cambiar pestaña. Repite captura y comprueba que los rectángulos no entran en el OCR.
7. Si la alineación falla, envía foto de ambas pantallas y Settings → Capture & displays, incluyendo Capture / display / requested / actual.
8. En pantallas no debe aparecer la pantalla virtual de captura propia. Los errores se pueden ampliar con Details y cerrar con Dismiss.
9. Stop debe eliminar todos los resaltados. Gira/reabre y vuelve a capturar; no deben reaparecer coordenadas antiguas.

La visibilidad persistente no sigue el movimiento del juego. En manual hay que recapturar. Alineación, foco y consumo siguen requiriendo prueba física.

## Corrección de dimensiones 0.1.3

La captura y los resaltados usan el modo físico y rotación de Display 0, no getRealMetrics/getRealSize dependientes de configuración del lector. En Thor horizontal se espera Capture 1920×1080, no 1240×1080. El diagnóstico conserva también las medidas del contexto de ventana superior. Prueba captura manual, alineación y toque; después rota y repite. No se afirma alineación física verificada desde el servidor. Dispositivos con resolución lógica forzada diferente del modo físico requerirán validación adicional.

## Prueba 0.1.4
1. Instala sobre la anterior. Inicia captura con un vídeo de texto arriba.
2. Activa Automatic. Los resaltados deben actualizarse sin sustituir el lector inferior.
3. Pulsa R1 para registrar los bloques actuales, o toca un resaltado para abrir ese bloque.
4. Mientras lees esa frase, deja avanzar el vídeo: abajo debe permanecer igual.
5. Con Jappo enfocado, Start envía reproducir/pausar a la sesión multimedia elegida por Android.
6. Settings → Reader orientation → Portrait permite solicitar orientación vertical abajo. Gira la fuente arriba independientemente y vuelve a comprobar Capture width×height.
7. Si hay parpadeo, describe su duración/frecuencia; existe ocultación breve para excluir los rectángulos del OCR, pero ya no esperan a que termine el reconocimiento.
8. No se garantiza pausa de juegos, seguimiento por fotograma ni consumo térmico antes de medirlos en la Thor.


## Cambios de 0.1.5-alpha

Instala el APK normal sobre la versión anterior; conserva datos y modelos con la misma firma.
En Settings, elige **Follow upper display** (si antes elegiste Portrait, esa selección fija se conserva).
**Full sensor** permite rotación independiente; también hay cuatro direcciones fijas.
La lectura bajo las palabras puede mostrarse como **Kana**, **Romaji** o **Hidden**.
El botón **Actions / Settings** está arriba y permanece visible al abrir las acciones.

Para manga: inicia captura, entra en Settings y pulsa **Select OCR region on upper display**.
Arrastra alrededor de un bocadillo en la pantalla superior y suelta; puedes cancelar desde abajo.
Activa **Vertical order · one bubble only** para columnas japonesas y pulsa R1.
La región se borra al girar la fuente. Las capturas importadas no utilizan esa región de pantalla.
El recorte y el orden mejoran el ejemplo aportado, pero NO solucionan todos los kanjis mal reconocidos.
