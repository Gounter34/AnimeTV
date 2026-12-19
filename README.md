# AnimeTV

Aplicación nativa para Android TV, diseñada para navegar con mando. Versión estable **1.0.1**.

## Fuentes incluidas

AnimeAV1, Tioanime, Latanime, AnimeLatinoHD y JKAnime vienen incluidas en el APK. No hay que instalar extensiones ni configurar repositorios. Las correcciones de fuentes se distribuyen mediante nuevas versiones de AnimeTV. Las puntuaciones (★ sobre 10) provienen de AniList, con respaldo en Jikan; se consultan y muestran solo al abrir la ficha, con reintentos y espera progresiva ante límites temporales. Si todavía no hay una puntuación disponible se muestra el marcador ★ -,-. Las tarjetas no muestran estrellas: la esquina superior izquierda queda vacía o muestra un corazón si el anime está guardado en favoritos.

## Funciones

- **Interfaz de TV rediseñada** para Inicio, Detalle, Catálogo, Calendario, Favoritos y Ajustes, pensada para navegar con mando. Para salir desde el menú principal hay que pulsar Atrás dos veces en menos de 2,5 s (la primera muestra "Pulsa Atrás otra vez para salir").
- **Nuevos episodios:** los favoritos en emisión con un estreno posterior a la última visita aparecen en Inicio ("Nuevos episodios") y con distintivo "NUEVO" en Favoritos. La ficha abre directamente sin diálogo previo y los episodios se listan de más reciente a más antiguo por defecto.
- **Catálogo y búsqueda:** búsqueda por texto o voz, filtros por género, tipo, estado, año y orden, paginación con carga anticipada y caché de secciones.
- **Ficha completa:** sinopsis, géneros, estado, año, póster, fondo horizontal, puntuación, favorito con categorías y sugerencias de la saga.
- **Favoritos y Seguir viendo:** categorías editables, eliminación manteniendo OK, capítulo en curso visible en la tarjeta, limpieza desde Ajustes y salida automática del episodio al llegar al 95% o terminarlo (vuelve si se pasa al siguiente o se retrocede a volver a verlo). El botón principal de la ficha sigue el último capítulo visto y un episodio ya marcado como visto se reproduce desde cero. Inicio y Favoritos se actualizan al volver de la ficha o reproducción.
- **Episodios:** lista compacta o miniaturas, bloques para series largas y orden ascendente/descendente. Mantener OK permite marcar/desmarcar como visto o marcar todos los anteriores; el seleccionado queda sin modificar. Check al extremo derecho en lista e imágenes atenuadas en episodios vistos.
- **Reproductor:** calidad disponible, idioma, servidor, velocidad y saltos configurables mediante el mando. En modo automático prioriza los dos servidores más estables de cada fuente y, si fallan, recorre el resto hasta agotar las alternativas; precarga el último capítulo al abrir la ficha y cambia de servidor antes cuando aún quedan alternativas. Al terminar un episodio inicia una cuenta atrás configurable (10 segundos por defecto) y pasa automáticamente al siguiente; pulsar Atrás cancela el cambio. Arriba muestra los botones, otra pulsación enfoca la barra y la siguiente oculta los controles, que se ocultan tras cinco segundos de inactividad sin detener el vídeo. Incluye teclas multimedia, aviso de carga, modos de imagen (ajustar, recortar, rellenar), guardado de progreso cada cinco segundos y diagnóstico de reproducción.
- **Ajustes:** audio preferido, velocidad, servidor predeterminado por fuente, tiempos de salto, salida de vídeo alternativa, siguiente episodio automático (desactivado, 5, 10, 15, 20 o 30 segundos), exportación e importación de favoritos y progreso, limpieza de Seguir viendo y diagnóstico.
- **Copia de seguridad:** desde Ajustes → Avanzado se exporta un archivo con favoritos, categorías, Seguir viendo, último episodio y progreso/vistos mediante el selector de documentos del sistema. Al exportar se elige incluir solo el modo normal, solo el modo +18 o ambos; al importar se muestran los modos disponibles en la copia y se pide confirmación antes de reemplazar solo esos datos. Los ajustes de reproducción, fuente y servidores de la TV no se modifican.
- **Rendimiento y estabilidad:** comprobación de nuevos episodios en segundo plano con límite de frecuencia, puntuaciones consultadas bajo demanda solo en la ficha (con reintentos y variantes de título), tarjetas con esqueleto de tamaño fijo que revelan portada y datos a la vez, corazones de favoritos sin estrellas en las tarjetas, precarga de miniaturas vecinas al mover el foco, almacenamiento acotado de metadatos, dibujables de foco reutilizables y caché de imágenes y puertos de red.

## Descargar e instalar

Descarga los APK desde [Releases](https://github.com/JhonQuenta/AnimeTV/releases). Versión estable: **1.0.1**, código 46.

| Archivo | Dispositivo |
|---|---|
| [AnimeTV-1.0.1-armeabi-v7a.apk](https://github.com/JhonQuenta/AnimeTV/releases/download/v1.0.1/AnimeTV-1.0.1-armeabi-v7a.apk) | Android TV ARM de 32 bits, incluida Xiaomi TV 4S |
| [AnimeTV-1.0.1-arm64-v8a.apk](https://github.com/JhonQuenta/AnimeTV/releases/download/v1.0.1/AnimeTV-1.0.1-arm64-v8a.apk) | Android TV con sistema ARM de 64 bits |
| [AnimeTV-1.0.1-universal.apk](https://github.com/JhonQuenta/AnimeTV/releases/download/v1.0.1/AnimeTV-1.0.1-universal.apk) | Android TV ARM32 o ARM64 |

Universal significa ARM32 + ARM64: no incluye x86. La arquitectura corresponde al sistema Android, no solo al procesador. SDK mínimo 23 (Android 6). La interfaz requiere Android TV/Leanback; no es una edición para teléfonos.

**Firma:** los APK oficiales están firmados con el certificado de desarrollo local del mantenedor, cuya clave privada no se publica. La 1.0.1 usa el mismo certificado que la 1.0.0, por lo que se instala como actualización conservando favoritos, progreso y ajustes. La 1.0.0 no comparte certificado con la 0.31.0, por lo que para instalar sobre esa versión Android pedirá desinstalar primero (se pierden favoritos, progreso y ajustes locales). Para futuras actualizaciones conserva el mismo certificado.

## Compilar

Requisitos: JDK 17, Android SDK con plataforma 36, conexión para descargar dependencias y Gradle Wrapper incluido. Configura tu SDK en local.properties, que no se publica.

```sh
./gradlew testDebugUnitTest lintRelease
./gradlew assembleDebug
```

Para release, configura mediante variables de entorno ANIMETV_KEYSTORE (ruta a tu clave privada), ANIMETV_STORE_PASSWORD, ANIMETV_KEY_ALIAS y ANIMETV_KEY_PASSWORD. No se incluye ninguna clave ni contraseña en el código; empaquetar release sin credenciales falla explícitamente.

```sh
./gradlew assembleRelease                 # ARM32 por defecto
./gradlew assembleRelease -PallAbis=true  # ARM32, ARM64 y universal
```

En Windows usa gradlew.bat. Los resultados están en app/build/outputs/apk/. Para tu propia distribución usa un certificado propio y conserva una copia privada: una firma diferente no puede actualizar las instalaciones existentes.

## Arquitectura y comprobaciones

Bibliotecas de fuente, extractores compartidos y contratos en source-core. Interfaz, reproductor e historial permanecen en app; `MainActivity` delega la biblioteca en `LibraryScreen`, los ajustes en `SettingsScreen`, el catálogo en `CatalogScreen`, la ficha en `DetailScreen`, las imágenes en `ArtworkLoader` y las copias en `BackupController`, además de usar `AnimeCards`, `EpisodeBrowser` y `NewEpisodesTracker`. Ver ARCHITECTURE.md. La última comprobación aprobó 386 pruebas y lint no encontró errores. Las pruebas usan Robolectric; no sustituyen una prueba física con mando y reproducción en la TV.

## Limitaciones conocidas

- Las páginas y servidores externos pueden cambiar, bloquear solicitudes o eliminar episodios.
- AnimeLatinoHD puede solicitar verificación mediante WebView; mantener Android System WebView actualizado.
- Desu/Magi y MP4Upload de JKAnime pueden sufrir pausas por velocidad del servidor. No se garantiza fluidez por cambiar de arquitectura o aumentar el búfer.
- La compatibilidad y velocidad de decodificación dependen del dispositivo y del formato real del vídeo.
- ARM64 necesita comprobación en un dispositivo compatible; la generación del APK no demuestra reproducción física.

## Informar de un problema

Incluye versión de AnimeTV, dispositivo, versión de Android, fuente, anime, episodio y servidor. En errores de reproducción adjunta el informe disponible en Ajustes, revisando antes si contiene información privada. No adjuntes contraseñas ni cookies.

## Licencia

El código original de AnimeTV se distribuye bajo GPL-3.0-only; ver LICENSE y THIRD_PARTY_NOTICES.md. Los componentes externos conservan sus licencias. El código fuente completo de AnimeTV está disponible en este repositorio bajo la etiqueta de la versión publicada; las dependencias de terceros y sus licencias se detallan en THIRD_PARTY_NOTICES.md. Los logos identifican a sus respectivos proveedores; la licencia del código no concede derechos sobre marcas, imágenes ni vídeos de esos sitios. AnimeTV no aloja vídeos ni está afiliada a las fuentes.

Consulta [PRIVACY.md](PRIVACY.md) para conocer los datos locales y las conexiones externas.