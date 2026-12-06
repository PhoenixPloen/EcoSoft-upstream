# EcoSoft · Android (D1)

Cliente nativo en Kotlin + Jetpack Compose. D1 entregó el design system y el
shell; **D2 añade identidad y acceso real** y **D4 la captura inteligente**:
cámara CameraX, pipeline sin EXIF, ML Kit on-device, GPS, borrador Room y envío
prefirmado idempotente. **D5 añade** mapa por prioridad con clusters, detalle con
línea de tiempo, “Mis reportes” paginado y catálogo por corriente. La
sincronización offline robusta está en D6 y **D8 añade notificaciones**:
bandeja in-app, badge/campana y registro FCM (el push real se activa al
añadir `google-services.json`; ver `../plan/d8-verification.md`).

## Requisitos

| Herramienta | Versión |
|---|---|
| JDK | **21** (el wrapper aprovisiona el toolchain si falta) |
| Android Studio | última estable |
| Android SDK | **37** (`android-37.0`), Build Tools 37.0.0 |
| Dispositivo | Android API 26+ (físico recomendado) |

`minSdk 26` · `targetSdk 37` · `compileSdk 37`.

## Toolchain

| Componente | Versión | Nota |
|---|---|---|
| AGP / Gradle | **9.4.1 / 9.7.1** | Kotlin integrado en AGP: **no** se aplica `org.jetbrains.kotlin.android` |
| Kotlin (KGP) | 2.2.10 | Provisto por AGP; alineado por el plugin de Compose |
| Compose compiler | 2.2.10 | `org.jetbrains.kotlin.plugin.compose` **sí** debe aplicarse: AGP exige el plugin desde Kotlin 2.0 |
| Compose BOM | **2026.09.00** | Compose 1.12.1 + Material 3 1.4.0; requiere `compileSdk 37`. La BOM 2026.11 exige 37.1 |
| KSP / Hilt | **2.3.12 / 2.60.1** | KSP 2.3.x ya no está atado a la versión de Kotlin |
| `googleid` | **1.2.0** | La 1.2.1 exige metadata Kotlin 2.4; no usar con AGP 9.4 |

> Desviación documentada de `plan/01-foundations.md`: el plan pedía no aplicar
> `plugin.compose`, pero con AGP 9.4 + Kotlin integrado Compose no compila sin el
> Compose Compiler Gradle plugin (`Starting in Kotlin 2.0, the Compose Compiler
> Gradle plugin is required`). Se aplica únicamente ese plugin; el compilador de
> Kotlin sigue siendo el de AGP.

## Configuración local

```bash
cd android
cp local.properties.example local.properties
```

| Propiedad | Uso | Default |
|---|---|---|
| `sdk.dir` | Ruta del Android SDK | obligatorio |
| `BASE_URL_DEBUG` | API desde debug (emulador → `10.0.2.2`) | `http://10.0.2.2:3000/v1` |
| `BASE_URL` | API de release (solo HTTPS) | `https://api.ecosoft.example/v1` |
| `GOOGLE_WEB_CLIENT_ID` | Audience de los ID tokens de Google (D2) | vacío (botón oculto) |

`local.properties` nunca se versiona. El mapa usa osmdroid + teselas de
OpenStreetMap y **no requiere API key** (ver ADR-14).

`network_security_config`: release solo HTTPS; debug permite cleartext únicamente
para `10.0.2.2`, `localhost` y `127.0.0.1`.

## Release y firma (D9)

- `versionName = "1.0.0"`; el APK release se firma si existen
  `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` en
  `android/local.properties` (no versionado).
- En este equipo se generó `android/keystore/ecosoft-release.jks` (ignorado por
  git) y las credenciales están en `local.properties`. **Guardar copia segura**:
  sin ese keystore no se pueden publicar actualizaciones.
- `BASE_URL` de release apunta a `https://ecosoft-api.onrender.com/v1` en
  `local.properties`; ajustarlo si el servicio de Render cambia de nombre.
- Compilar: `./gradlew assembleRelease` (APK) y, opcionalmente,
  `bundleRelease` (AAB). Verificar firma con `apksigner verify --print-certs`.

## Compilar y ejecutar

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Build de release con R8 (APK sin firmar hasta D9):

```bash
./gradlew assembleRelease
```

## Sesión y navegación (D2)

- Splash muestra el estado de sesión (sin red): `Authenticated` → shell del rol;
  `Unauthenticated` → Login.
- Grafos: `auth/login`, `auth/register`, `auth/privacy`, `citizen` y `municipal`.
- Barra inferior: exactamente **3 destinos**, 80 dp, pill activa; el back desde
  una pestaña vuelve al destino inicial del rol.
- **Tokens:** access en memoria (nunca en disco); refresh cifrado AES-GCM con
  clave de AndroidKeyStore en DataStore; rotación transparente ante 401
  (single-flight); reuso/expiración borra la sesión y vuelve a Login.
- **Google Sign-In:** botón visible solo con `GOOGLE_WEB_CLIENT_ID` configurado
  (Credential Manager, sin `play-services-auth`).
- Deep link `ecosoft://reports/{id}` recibido sin sesión se resuelve tras login.

Prueba del deep link:

```bash
adb shell am start -a android.intent.action.VIEW -d "ecosoft://reports/demo"
```

## Galería de componentes (solo debug)

**Perfil → Galería de componentes** (`debug/gallery`). Es el contrato visual para
D4/D5/D7 y permite revisar:

- Color (superficies, marca, semántica y corrientes normativas).
- Tipografía (13 estilos) y formas (4/8/12/16/24/full).
- Botones, campos y chips en estados default/disabled/loading/error.
- Selectores, cards, medios, estados vacío/error/loading, navegación y overlays.
- Alternancia **dark/light**, fuente **100/150/200 %** y **movimiento reducido**.

La implementación vive en `app/src/debug/`; el source set `release` solo contiene
un `galleryGraph` vacío, por lo que la galería no se empaqueta en release.

## Captura (D4)

- **Permisos:** `CAMERA`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
  (declarados en el manifest; se piden en contexto). Galería con Photo Picker.
- **Pipeline:** magic bytes → ≤8 MB → `inSampleSize` → orientación EXIF →
  lado mayor 1600 px → JPEG 85 sin metadatos → thumb 480 px en
  `filesDir/reports/{clientUuid}.jpg`.
- **ML Kit:** on-device, presupuesto 3 s, confianza ≥0.55, top 5; mapeo ES/EN a
  las 12 categorías; sin coincidencias no bloquea (elección manual). En debug se
  registra `EcoCapture: mlKit … durationMs=`.
- **Ubicación:** FusedLocation 10 s + último conocido (≤5 min, ≤100 m), aviso si
  la precisión >50 m, reintento; no se puede enviar sin coordenadas.
- **Borrador:** Room (`draft_reports`, `catalog_cache`); estados `DRAFT`,
  `QUEUED`, `SYNCING`, `SYNCED`, `RETRYABLE`, `NEEDS_REVIEW`,
  `PERMANENT_FAILURE` (D6 añade reintentos/outbox). Inicio ofrece continuar un
  borrador tras muerte de proceso.
- **Envío:** `POST /v1/uploads` → PUT directo con OkHttp sin `Authorization` →
  `POST /v1/reports` reutilizando `clientUuid` en cada reintento.
- **Emulador + MinIO local:** ejecuta `adb reverse tcp:9000 tcp:9000` para que la
  URL prefirmada (`localhost:9000`) sea alcanzable desde el dispositivo.

## Sincronización offline (D6)

- **Cola durable:** Room v2 (`draft_reports`) con estados `DRAFT`, `QUEUED`,
  `SYNCING`, `SYNCED`, `RETRYABLE`, `NEEDS_REVIEW`, `PERMANENT_FAILURE` y
  `AUTH_REQUIRED` (código de pausa). Migración 1→2 no destructiva.
- **Worker:** `ReportSyncWorker` (Hilt) con trabajo único `report-sync`
  (`ExistingWorkPolicy.KEEP`), `NetworkType.CONNECTED`, backoff exponencial 30 s,
  máximo 5 intentos automáticos, 10 por ejecución y cancelación cooperativa.
  `forceRun()` cancela el backoff para el reintento manual/arranque.
- **Idempotencia:** el `clientUuid` del borrador se reutiliza siempre; el servidor
  deduplica por `(user_id, client_uuid)`.
- **UI:** `OfflineBanner` en Inicio y Mis reportes, pantalla
  `reports/pending` (reintentar/revisar/descartar con confirmación) y sección
  “Pendientes de envío” en Mis reportes.
- **Almacenamiento:** limpieza de huérfanos y de `SYNCED` >7 días; aviso al
  superar 200 MB. Las fotos se borran solo tras sincronizar o descartar.
- **Disparadores:** confirmar (QUEUED), arranque de la app, recuperación de
  conectividad y reintento manual.

## Consola municipal (D7)

- **Bandeja priorizada** (`ui/municipal`): orden por score del servidor, conteos
  por nivel/estado, cards con score, thumb autenticada, zona más cercana y
  recurrencia; scroll infinito de 20 en 20.
- **Filtros** (`InboxFiltersSheet`): prioridad, estado, corriente, categoría,
  fecha (7/30/90/todos) y zona sensible; contador en la barra y persistencia en
  `SavedStateHandle`.
- **Detalle municipal**: desglose con pesos y `configVersion`, aviso de piso por
  peligrosidad, zona influyente, IA, notas, mapa estático, historial y acciones
  `pendiente → en_atencion → resuelto` con `expectedStatus`, nota y manejo de
  409.
- **Zonas sensibles** (`ui/zones`): `ZonesOverlay` dibuja círculos por tipo y
  resuelve toques; “+” activa el modo de selección de centro; sheet con nombre,
  tipo, radio 20–500 m y peso automático; editar, desactivar y listar.
- **Datos**: `MunicipalApi` + `MunicipalRepositoryImpl` (bandeja, cambio de
  estado y CRUD de zonas). `nearestZone` se deriva del
  `priority.breakdown.proximity` del backend.
- **Navegación**: rutas `municipal/reports/{id}` y `municipal/zones`; acción
  “Zonas” en el mapa y en Perfil; el deep link de reporte redirige al detalle
  municipal cuando el rol es entidad.

## Mapa, historial y catálogo (D5)

- **Mapa:** `osmdroid-android 6.1.20` con teselas `MAPNIK` de OpenStreetMap
  (ver ADR-14), `EcoMapView` (AndroidView + lifecycle), filtros
  Todas/Alta/Media/Baja, `MapLegend`, debounce de 400 ms sobre `bbox`, cache en
  memoria por bbox+filtro, clusters por rejilla propios (zoom < 14) y pines
  individuales (zoom ≥ 14), hoja de vista previa.
- **Centrado en el usuario:** al abrir el mapa se solicita permiso de ubicación
  y, si se concede, la cámara se centra en el fix actual (zoom 15.5). El FAB de
  ubicación permite recentrar tras desplazarse. Si se deniega, se mantiene el
  centro por defecto (`DEFAULT_MAP_*`) y aparece un aviso descartable para
  reintentar o abrir los ajustes del sistema. Un foco explícito (por ejemplo
  “Ver en mapa”) tiene prioridad sobre el centrado automático.
- **Paginación del mapa:** la API limita `pageSize` a 100; el repositorio recorre
  hasta 5 páginas (500 pines) y muestra “Acerca el mapa” si el total supera 500.
- **Sin API key:** las teselas estándar de OSM se muestran en tema claro y
  oscuro; atribución “© OpenStreetMap contributors” siempre visible. El cache
  de teselas vive en `filesDir/osmdroid` y el User-Agent identifica la app según
  la política de uso de OSM. Para producción con tráfico alto hace falta un
  proveedor de teselas (MapTiler/Stadia/self-hosted); el punto de cambio es el
  `TileSource` en `EcoMapView`.
- **Detalle:** foto autenticada (cliente OkHttp con `AuthInterceptor`), chips,
  timeline Pendiente → En atención → Resuelto con fechas `es`, mapa embebido no
  interactivo (osmdroid, sin gestos), IA, notas y motivo de prioridad sin fórmula.
- **Mis reportes:** 20 por página, agrupado por mes, scroll infinito sin
  duplicados, vacío con CTA y error con reintento.
- **Catálogo:** 12 categorías en 5 corrientes con color+nombre+ejemplos,
  prioridad referencial y aviso de manejo; reutiliza el cache Room de D4.
- **Inicio:** saludo, CTA, últimos 3 reportes y chips de categorías.

## Estructura

```text
app/src/main/java/com/ecosoft/app/
├── core/
│   ├── designsystem/ theme, component, icon (D1)
│   ├── crypto/       TokenCipher (AES-GCM) + AndroidKeystoreKeyProvider
│   ├── session/      SessionStore (DataStore), SessionManager
│   ├── network/      AuthApi, CatalogApi, ReportApi (upload/CRUD/mapa), DTOs, interceptores
│   ├── navigation/   Destinations, EcoNavHost (SessionState + captura + D5)
│   └── common/       Formatters
├── domain/           model (User, ReportSummary/Detail…), capture/, map/ (bbox, clustering, agrupación), repository, usecase
├── data/             auth, catalog (cache Room), drafts (Room), sync (worker, scheduler,
│                     connectivity, storage), municipal (inbox/status/zones),
│                     media (ImageProcessor),
│                     vision (ML Kit + mapper), location (Fused), reports (presign→PUT→POST
│                     y consultas/mapa), map (focus holder)
├── di/               AppModule, CaptureModule
├── ui/               splash, auth, capture, home, map (EcoMapView, ReportsOverlay), categories,
│                     municipal (bandeja/filtros/detalle), zones, reports,
│                     profile, municipal, common (EcoShell, EcoAsyncImage, iconos)
├── EcoSoftApp.kt     @HiltAndroidApp
└── MainActivity.kt   edge-to-edge + captura de deep links
```

Un solo módulo Gradle `:app`; la separación es por paquetes/capas para mantener
el build barato con AGP 9.x.

## Pruebas

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
```

Tests JVM incluidos (33 en total):

| Test | Qué bloquea |
|---|---|
| `TokenAuthenticatorTest` | 401 → 1 refresh (single-flight) → retry; fallo → logout |
| `SessionManagerTest` | Restore offline, token solo en memoria, logout, deep link pendiente |
| `AuthRepositoryImplTest` | Contrato auth con MockWebServer y mapeo problem+json |
| `LoginViewModelTest` | Doble submit, errores genéricos, ACCOUNT_LINK_REQUIRED |
| `FieldValidatorsTest` | Política de contraseña/email espejo del servidor |
| `LabelCategoryMapperTest` | Diccionario ES/EN, plurales, empate por `typeWeight`, top 3 |
| `CaptureDraftValidatorTest` / `DraftMappingTest` | Campos obligatorios y roundtrip Room |
| `ReportRepositoryImplTest` | Presign→PUT→POST, idempotencia, 422 vs cola, sin red |
| `ConfirmReportViewModelTest` | ML Kit/GPS fallidos, éxito, cola y revisión |
| `ReportClusteringTest` | bbox, zoom individual/cluster, conteo y prioridad del cluster |
| `ReportGroupingTest` | meses en español, orden NTP de corrientes, motivo sin fórmula |
| `ReportsQueryRepositoryImplTest` | listado/mapa/detalle, URLs de medios, 404 |
| `MapViewModelTest` / `ReportsViewModelsTest` / `CategoriesViewModelTest` | filtros, 500, paginación sin duplicados, 404, catálogo vacío |
| `SyncReportUseCaseTest` | SYNCED, backoff 30 s, 5 intentos, 422, 401, archivo faltante |
| `MunicipalViewModelsTest` | filtros, paginación, transiciones, 409, zonas/recomputación |
| `MunicipalRepositoryImplTest` | bandeja/counts/breakdown, `expectedStatus`, conflictos, zonas |
| `EcoContrastTest` / `StreamTokensTest` / `EcoMotionTest` / `EcoFormattersTest` / `WasteStreamTest` / `DestinationsUiTest` | Design system y shell (D1) |

La verificación visual (TalkBack, 200 % de fuente, dark/light) se hace en un
dispositivo físico con la galería. Ver `plan/d1-verification.md`.

## Tipografía y licencias

Roboto y Roboto Flex se incluyen como recursos locales (instancias estáticas de
los pesos 400/500/600/700). Licencias OFL en
`app/src/main/assets/licenses/`. No hay descargas de fuentes en runtime.

## Problemas conocidos

- **Android Studio Flatpak: “The specified initialization script
  `/tmp/ijMapperN.gradle` does not exist”.** Studio crea ese script dentro de su
  `/tmp` privado del sandbox, pero puede reutilizar un daemon de Gradle lanzado
  desde la terminal, cuyo `/tmp` (y cuyo `/app/extra`) no son visibles dentro del
  sandbox. Solución inmediata: `./gradlew --stop` y volver a sincronizar. Para
  evitarlo de forma permanente, usa un **Gradle user home** distinto para Studio
  (Settings → Build, Execution, Deployment → Build Tools → Gradle) o instala
  Android Studio sin Flatpak. Tras cualquier build por terminal, ejecuta
  `./gradlew --stop` antes de volver a Studio.
- El emulador de este host (Fedora 43 + Mesa radeonsi) muere con SIGSEGV en
  `RenderThread`; usa un dispositivo físico. Ver riesgo global en `plan/README.md`.
- Los mapas requieren Play Services y una API key restringida por package +
  SHA-1; se configuran en D5.
- La BOM de Compose está fijada a 2026.09.00 porque 2026.11 exige
  `compileSdk 37.1`; actualizar ambas cosas a la vez.
