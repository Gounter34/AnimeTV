# AGENTS.md

## Estado del proyecto

- AnimeTV: app nativa Android TV (Java) `pe.animetv`, GPL-3.0-only. `minSdk 23`, `targetSdk 35`, `compileSdk 36`; versión/código en `app/build.gradle` (actualmente `1.0.1` / `46`).
- UI, textos de error, README y commits en español.
- No hay CI; toda la verificación es Gradle local. El dispositivo objetivo de pruebas manuales es una Xiaomi MiTV-MSSP3 (`armeabi-v7a`, Android 9, 2 GB, Mali-470); las pruebas Robolectric no sustituyen probar mando y reproducción en la TV.
- La release estable `v1.0.1` está publicada en GitHub e incluye el modo `+18`, las fuentes HentaiLA/HentaiJK/HentaiTK/123AV y las mejoras posteriores a `v1.0.0`.
- No generes/copies APK, no hagas push ni publiques releases salvo que el usuario lo pida explícitamente.
- El icono de HentaiLA en `app/src/main/res/drawable-nodpi/source_hentaila_mark.png` ya es el PNG 400×400 definitivo del usuario.

## Comandos (Windows)

```powershell
.\gradlew.bat testDebugUnitTest lintRelease        # verificación; no genera APK de app
.\gradlew.bat :app:testDebugUnitTest --tests "pe.animetv.AdultModeTest"   # una clase de test
.\gradlew.bat assembleDebug                         # solo si se pide; salida en app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat assembleRelease -PallAbis=true        # ARM32 + ARM64 + universal; requiere variables de firma
```

- La release exige `ANIMETV_KEYSTORE`, `ANIMETV_STORE_PASSWORD`, `ANIMETV_KEY_ALIAS` y `ANIMETV_KEY_PASSWORD`; sin ellas falla a propósito. Las releases oficiales `v1.0.0` y `v1.0.1` se firmaron con el `debug.keystore` local; no cambies la firma sin avisar (una firma distinta obliga a desinstalar y pierde datos).
- `assembleRelease` sin `-PallAbis=true` solo compila ARM32. Las salidas con splits son `app-armeabi-v7a-release.apk`, `app-arm64-v8a-release.apk` y `app-universal-release.apk`.
- Las pruebas escriben previews en `app/build/previews`; con `-Ppreview` las escriben fuera del repo en `../redesign-verification`.
- Usa UTF-8 sin BOM y LF (`.gitattributes`); ejecuta `git diff --check`. Al añadir/quitar tests actualiza el recuento en `README.md` (última comprobación: 386 pruebas, 0 errores de lint, 33 warnings).

## Arquitectura y reglas de módulos

- Módulos: `app`, `source-core`, `extractors`, y fuentes en `sources/*` (`animeav1`, `tioanime`, `latanime`, `animelatinohd`, `jkanime`; modo +18: `hentaila`, `hentaijk`, `hentaitk`, `av123`).
- Cada módulo de fuente aplica `gradle/source-library.gradle`, depende solo de `source-core` y `extractors`, y expone una clase pública en `pe.animetv` que implementa `Models.Source`. Al crear una fuente hay que registrarla en `settings.gradle`, `app/build.gradle` y en el registro correspondiente de `Sources.java`.
- El namespace Android se deriva del path Gradle; por eso el proyecto de 123AV es `sources:av123` (directorio `sources/av123`), no puede llamarse `123av`.
- `Sources` tiene dos registros separados (`REGISTRY` normal y `ADULT_REGISTRY`). Todas las APIs relevantes (`create`, `ids`, `servers`, `realUrl`, `forUrl`, `defaultId`) tienen sobrecarga con `boolean adult`; cualquier código nuevo que resuelva URLs debe ser consciente del modo. El modo +18 nunca es visible desde el modo normal.
- `Models.Source` tiene métodos por defecto: `domains()`, `defaultServers()`, `supportsPreload()`, `needsCardMetadata()`. Fuentes cuyas tarjetas no traen tipo/estado fiables deben devolver `needsCardMetadata() = false` para evitar una petición de ficha por tarjeta.
- `Store` normal usa prefs `anime-tv`; el modo +18 usa `anime-tv-adult` (`new Store(ctx, true, Sources.defaultId(true))`). `PlayerActivity` recibe el modo en el extra `"adult"` del Intent y debe usar la tienda correcta.
- Modo +18 en `MainActivity`: puerta con 5 clics rápidos en el logo (o Arriba desde “Inicio” en el menú), sin PIN; se sale con la misma secuencia o en Ajustes → Avanzado. El modo no se recuerda al reiniciar; solo muestra Inicio/Catálogo/Favoritos/Ajustes y usa su propio `Store`, fuentes y cachés. `Sources.ADULT_REGISTRY` ordena HentaiLA, HentaiJK, HentaiTK y 123AV.
- `MainActivity` coordina la interfaz y delega en `LibraryScreen` (Inicio/Calendario/Favoritos/Seguir viendo), `SettingsScreen`, `CatalogScreen`, `DetailScreen`, `ArtworkLoader`, `BackupController`, `AnimeCards`, `EpisodeBrowser` y `NewEpisodesTracker`; las secciones Inicio/Catálogo/Calendario se cachean en `sections`. La UI TV usa Leanback (`TvRowsView` con `VerticalGridView`/`HorizontalGridView`), no ScrollViews anidados. Los drawables de foco se cachean por vista en `TvUi`.
- `ProtectedPages` solo abre WebView para verificación manual de AnimeLatinoHD (hosts permitidos); las fuentes no ejecutan JavaScript remoto. No incluyas claves, tokens, cookies ni keystores en el repo.

## Pruebas y trampas conocidas

- Todas las pruebas viven en `app/src/test/java/pe/animetv`; los fixtures de fuentes están en `app/src/test/resources/{jkanime,latanime,tioanime}` (otros se construyen inline). No hay tests en los módulos de fuentes.
- Las pruebas de red usan `MockWebServer`, no sitios reales. Usa `@RunWith(RobolectricTestRunner.class) @Config(sdk=28, ...)` si tocas APIs Android, recursos u `org.json`; el proyecto tiene `unitTests.returnDefaultValues=true` y un test JUnit plano puede obtener `null` de métodos Android/JSON.
- Gran parte de los tests de UI acceden por reflexión a campos/métodos privados de `MainActivity`/`PlayerActivity` y a `FakeActivity.createSource()`; si cambias firmas o nombres, actualiza esos tests. Los tests usan `user.home` aislado en `app/build/test-home`.
- Los servidores se resuelven centralmente en `extractors/.../StreamExtractors.java`; al mapear un nombre nuevo añade su caso allí y revisa `SourceServers.rank`. Cualquier fallo de datos externos debe convertirse en `IOException` con mensaje claro en español, no en `NullPointerException`/`NumberFormatException` sin envolver.
- Estado actual de fuentes +18: HentaiLA (`VIP`, `Voe`, `Streamwish`, `YourUpload`, `MP4Upload`, `Mega`; Voe/YourUpload pueden fallar con el protocolo actual), HentaiJK (`Voe`, `Mega`, `Streamwish`, `Mixdrop`, `MP4Upload`, `Filemoon`), HentaiTK (`Byse` y `Doodstream` desde tapes 3 y 5), 123AV (servidor único `123AV` vía `T4EmbedStreams`). Los logos están en `drawable-nodpi/source_<id>_mark.png` y se mapean en `SourceBrand`.
- La comprobación de referencias de iconos está en `SourceArtworkTest` (`adultSourceLogosUseHighResolutionIcons` exige >=200×200).
