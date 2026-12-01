# EcoSoft

Aplicación móvil de reporte y priorización de puntos de acumulación de residuos
sólidos. Monorepo del cliente Android nativo, la API REST y la infraestructura
local.

> **Estado:** entregables **D1 — Fundaciones**, **D2 — Identidad y acceso**,
> **D3 — Backend de reportes y priorización**, **D4 — Captura inteligente** y
> **D5 — Mapa, historial y catálogo**, **D6 — Sincronización offline**,
> **D7 — Consola municipal** y **D9 — despliegue en Render** implementados
> (`plan/d1-verification.md` … `plan/d9-verification.md`). **D8
> (notificaciones) queda diferido**; el backend está listo para publicarse con
> [`plan/render-deployment.md`](plan/render-deployment.md) y el APK release
> firmado apunta a Render.

| Documento | Contenido |
|---|---|
| [`requirements.md`](requirements.md) | Requisitos funcionales y no funcionales |
| [`DESIGN.md`](DESIGN.md) | Design system (tokens, tipografía, formas, movimiento) |
| [`plan/README.md`](plan/README.md) | Plan de 9 entregables, arquitectura y ADRs |
| [`plan/01-foundations.md`](plan/01-foundations.md) | Alcance y criterios de D1 |
| [`plan/d1-verification.md`](plan/d1-verification.md) | Evidencia de aceptación de D1 |

## Qué incluye D1–D7 + D9

- **Android** (`android/`): app Compose en un solo módulo `:app`, tema dark-first
  con los tokens de `DESIGN.md`, 21 componentes del design system con previews,
  navegación por roles, deep link `ecosoft://reports/{id}` y galería visual solo
  en `debug`. **D2 añade:** Login/Registro con validación en vivo, Google
  Sign-In con Credential Manager (botón oculto sin configurar), sesión
  persistente con refresh cifrado en AndroidKeyStore + rotación transparente
  ante 401, splash por estado de sesión, Perfil real y logout con confirmación.
  **D4 añade:** cámara CameraX con permisos y galería, pipeline sin EXIF
  (≤1600 px, thumb 480), ML Kit on-device con mapeo ES/EN a categorías, GPS con
  precisión y reintento, confirmación editable con corriente/manejo especial,
  borrador Room que sobrevive a la muerte del proceso y envío prefirmado
  idempotente con pantalla de prioridad.
  **D5 añade:** mapa con marcadores por prioridad, clusters por rejilla y
  filtros; detalle con línea de tiempo, mapa embebido, etiquetas IA y motivo de
  prioridad; “Mis reportes” paginado por mes; catálogo de 12 categorías agrupadas
  por corriente; Inicio con saludo, últimos 3 reportes y chips de categorías.
  **D6 añade:** cola offline durable en Room con estados, WorkManager único con
  restricción de red y backoff, idempotencia por `clientUuid`, banner de estado,
  pantalla “Reportes pendientes” con reintento/revisión/descarte, limpieza de
  almacenamiento y sincronización automática al recuperar conexión o abrir la app.
  **D7 añade:** bandeja municipal priorizada con filtros y conteos, detalle con
  desglose de prioridad y acciones auditadas, y gestión de zonas sensibles sobre
  el mapa con recomputación de prioridades.
  **D9 añade:** despliegue preparado para Render (blueprint free + R2 + Postgres),
  proxy confiable, borrado de cuenta anonimizado, APK release firmado 1.0.0 y
  runbook de publicación.
- **Backend** (`backend/`): Express 5 + TypeScript estricto, configuración Zod,
  Pino con `traceId`, errores RFC 9457, OpenAPI 3.1 en `/openapi.json` y `/docs`,
  `/healthz`, `/readyz`, migraciones SQL con checksums y cierre ordenado.
  **D2 añade:** `/v1/auth/register|login|google|refresh|logout`, `/v1/me`,
  Argon2id + política de contraseñas, JWT HS256 de 15 min, refresh opaco
  rotativo con detección de reuso (familias), rate limiting 10/min y
  verificación de ID tokens de Google (JWKS).
  **D3 añade:** catálogo (`/v1/categories`, `/v1/streams`), subida prefirmada
  (`/v1/uploads`), reportes (`/v1/reports`, detalle, historial, cambio de estado
  auditado), zonas sensibles con PostGIS y proxy de medios autenticado. Motor de
  prioridad server-side `0.35·S + 0.25·T + 0.25·P + 0.15·F`, piso de
  peligrosidad, agrupación por recurrencia (75 m / 30 días) y worker de
  recomputación por zonas.
- **Infra local** (`docker-compose.yml`): PostgreSQL 16 + PostGIS 3.4 y MinIO,
  con bootstrap idempotente del bucket.
- **CI**: workflows para Android (build, tests JVM, lint) y backend
  (typecheck, lint, tests, build, migraciones con PostGIS).

## Arquitectura

```text
android/  Kotlin + Jetpack Compose · MVVM por paquetes (ui → domain → data)
backend/  Node.js 22 + Express 5 + TypeScript · routes → services → repositories
infra/    PostgreSQL 16 + PostGIS 3.4 · MinIO (S3) · Docker Compose
```

Decisiones estructurales en [`plan/adr/`](plan/adr/).

## Estructura del repositorio

```text
.
├── android/
│   ├── app/src/main/java/com/ecosoft/app/
│   │   ├── core/designsystem/{theme,component,icon}
│   │   ├── core/navigation/
│   │   ├── domain/model/
│   │   └── ui/{auth,home,map,profile,municipal,reports,common}
│   ├── app/src/debug/…/ui/debug/      # galería, ausente en release
│   ├── app/src/test/                  # tests JVM (tokens, contraste, fechas)
│   ├── gradle/libs.versions.toml
│   └── README.md
├── backend/
│   ├── src/{config,db,lib,modules}
│   ├── migrations/                    # SQL inmutable y versionado
│   ├── test/
│   ├── .env.example
│   └── README.md
├── plan/                              # plan, ADRs y verificación
├── .github/workflows/{android,backend}.yml
├── docker-compose.yml
└── README.md
```

## Requisitos

| Herramienta | Versión | Notas |
|---|---|---|
| JDK | **21** | El wrapper de Gradle aprovisiona uno compatible si falta. |
| Android Studio | última estable | SDK **37** (`android-37.0`), Build Tools 37.0.0 |
| Node.js | 22 LTS | Backend y CI |
| Docker Engine + Compose | v2+ | PostgreSQL/PostGIS y MinIO |
| Android phys. | API 26+ | Mínimo soportado (`minSdk 26`) |

No se necesita instalar PostgreSQL ni MinIO: los contenedores del compose los
proveen.

## Arranque rápido

### 1. Infraestructura local

```bash
docker compose up -d
docker compose ps                 # espera "healthy" en db y minio
```

Por defecto PostgreSQL se publica en `5432`. **Si ese puerto ya está ocupado**
por un PostgreSQL del host (caso del entorno de desarrollo de referencia), usa
`5433`:

```bash
POSTGRES_PORT=5433 docker compose up -d
```

En este repositorio el archivo local `.env` (ignorado por git) fija
`POSTGRES_PORT=5433`, así que `docker compose up -d` ya usa ese puerto.

### 2. Backend

```bash
cd backend
cp .env.example .env              # nunca se versiona
# Si usas POSTGRES_PORT=5433, ajusta DATABASE_URL al mismo puerto.
npm ci
npm run db:create
npm run db:migrate
npm run db:seed
npm run storage:init              # idempotente
npm run dev                       # http://localhost:3000
```

Verificación rápida:

```bash
curl http://localhost:3000/healthz
curl http://localhost:3000/readyz
curl http://localhost:3000/openapi.json | head
# Abre http://localhost:3000/docs
```

Credenciales sembradas (funcionan con el login real de D2):

| Usuario | Contraseña | Rol |
|---|---|---|
| `test@ecosoft.local` | `EcoSoft123!` | citizen |
| `entidad@ecosoft.local` | `EcoSoft123!` | municipal |

Prueba rápida del API de autenticación:

```bash
curl -s -X POST http://localhost:3000/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"test@ecosoft.local","password":"EcoSoft123!"}' | head
# El contrato completo vive en http://localhost:3000/docs
```

Google Sign-In: define `GOOGLE_WEB_CLIENT_ID` en `backend/.env` y en
`android/local.properties` (`GOOGLE_WEB_CLIENT_ID=...`) para activar el botón;
sin él, la app ofrece solo correo/contraseña.

### 3. Android

```bash
cd android
cp local.properties.example local.properties
# Ajusta sdk.dir y, si aplica, BASE_URL_DEBUG.
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

En el emulador, `BASE_URL_DEBUG=http://10.0.2.2:3000/v1` alcanza el backend del
host. En un dispositivo físico usa la IP LAN del equipo y el puerto 3000.

La app abre en **Login** (splash → sesión). Regístrate o entra con los usuarios
sembrados; el rol ciudadano ve Inicio/Mapa/Perfil y la entidad municipal ve
Bandeja/Mapa/Perfil. **Perfil → Galería de componentes** (solo debug) abre el
contrato visual. Detalles en [`android/README.md`](android/README.md).

## API y convenciones

| Endpoint | Propósito |
|---|---|
| `GET /healthz` | Liveness del proceso |
| `GET /readyz` | Readiness: PostgreSQL + storage, con latencias |
| `GET /openapi.json` | Contrato OpenAPI 3.1 generado desde Zod |
| `GET /docs` | Scalar API Reference servido localmente (sin CDN) |

- Prefijo futuro de negocio: `/v1`.
- JSON `camelCase`, fechas ISO-8601 UTC, UUID, coordenadas WGS84 con 6 decimales.
- Errores `application/problem+json`:
  `{ type, title, status, detail, code, traceId, errors? }` con códigos estables.
- `X-Request-Id` en toda respuesta; se respeta uno válido enviado por el cliente.
- CORS restringido por allowlist; los clientes nativos no envían `Origin`.
- Límite de body JSON: 1 MB. Sin stack traces en respuestas.

## Design system

- **Fuente de verdad:** [`DESIGN.md`](DESIGN.md). Ninguna pantalla inventa colores,
  tipografías, radios o espaciados; todo sale de `EcoTheme`.
- **Dark-first**, dynamic color desactivado. El modo claro se activa con el sistema.
- Tokens en `android/.../core/designsystem/theme/`:
  `Color.kt`, `Type.kt`, `Shape.kt`, `Spacing.kt`, `Motion.kt`, `Theme.kt`.
- Extensiones semánticas: `success`, prioridades y los cinco colores de corriente
  normativa (`stream-green/-black/-brown/-red/-special`), con contraste AA
  verificado por test (`EcoContrastTest`).
- Movimiento reducido: si `ANIMATOR_DURATION_SCALE == 0`, las duraciones son 0 y
  los skeletons se sustituyen por un spinner.
- Galería de componentes (`Perfil → Galería de componentes`) **solo en debug**;
  permite alternar dark/light, 100/150/200 % de fuente y movimiento reducido.

## Pruebas y CI

```bash
# Android
cd android
./gradlew assembleDebug testDebugUnitTest lintDebug

# Backend
cd backend
npm run typecheck && npm run lint && npm run format:check && npm run test && npm run build
```

CI:

- `.github/workflows/android.yml`: JDK 21, cache Gradle, `assembleDebug`,
  `testDebugUnitTest`, `lintDebug`.
- `.github/workflows/backend.yml`: Node 22, `npm ci`, typecheck, lint, format,
  tests, build y migraciones/seed contra PostGIS + MinIO.

Los workflows no contienen secretos reales. La integración E2E en dispositivo
(cámara, GPS, push) se ejecuta manualmente en un teléfono físico; el emulador no
es estable en el host de referencia (ver riesgos en `plan/README.md`).

## Publicar en Render (resumen)

Guía completa: [`plan/render-deployment.md`](plan/render-deployment.md).

1. Crear el bucket privado `ecosoft-prod` en Cloudflare R2 y un token con
   Object Read & Write.
2. En Render, desplegar el blueprint `render.yaml` (web service **free** +
   Postgres **free**) o crear los servicios a mano:
   - Root directory `backend`, build `npm ci --include=dev && npm run build`,
     start `node dist/server.js`, health check `/healthz`.
   - Variables: `DATABASE_URL`, `JWT_SECRET`, `S3_*`, `PUBLIC_BASE_URL`,
     `CORS_ORIGINS`.
3. Migrar y sembrar desde local con la URL **externa**:
   `node dist/db/migrate.js`, `node dist/db/seed.js`.
4. Compilar el APK release con `BASE_URL=https://<servicio>.onrender.com/v1`
   (ya configurado en `android/local.properties`).
5. Probar `/healthz`, `/readyz`, login, reporte, medios y bandeja. Calentar el
   servicio free antes de la demo.

> Free: el servicio duerme a los 15 min (cold start ~1 min) y Postgres expira a
> los 30 días. El runbook incluye `pg_dump` y el plan pagado de contingencia.

## Demo de D7 (4 minutos)

1. Inicia sesión como `entidad@ecosoft.local` / `EcoSoft123!`: la bandeja abre
   ordenada por score con conteos Alta/Media/Baja.
2. **Filtros** → corriente “Peligrosos” → aplicar; el contador de filtros y los
   conteos cambian.
3. Abre un reporte: score, desglose con pesos, zona más influyente, historial y
   la acción de estado. “Iniciar atención” pide confirmación y actualiza la
   bandeja.
4. **Mapa → Zonas** → “+” → toca el mapa → nombra la zona y guarda. El aviso
   indica cuántos reportes se están recalculando; al volver a la bandeja el
   score cercano subió.
5. Toca un círculo → “Desactivar zona”: la prioridad vuelve a su valor previo.

## Demo de D6 (2 minutos)

1. Detén la API (o activa modo avión en un dispositivo físico) y captura 2–3
   reportes: quedan como **Pendiente de envío** y el banner muestra el conteo.
2. Cierra la app por completo y reábrela: la cola y las fotos siguen ahí.
3. Vuelve a levantar la API: al abrir la app los pendientes se envían solos; si
   alguno agotó los 5 intentos automáticos, **Reportes pendientes → Reintentar
   todo** lo envía.
4. Verifica en “Mis reportes” que aparecen exactamente una vez.

## Demo de D5 (3 minutos)

1. Con la API arriba y sesión de ciudadano, **Inicio** muestra saludo, CTA,
   los últimos 3 reportes y chips de categorías.
2. **Ver todas** → “Mis reportes”: lista paginada agrupada por mes con chips de
   prioridad y estado; toca uno para abrir el detalle.
3. El **detalle** muestra foto, categoría con corriente, chips, línea de tiempo,
   ubicación (mapa embebido con OpenStreetMap), etiquetas IA, notas y el motivo
   de prioridad calculado por el servidor.
4. **Categorías**: 12 categorías agrupadas en las 5 corrientes, con color,
   ejemplos, prioridad referencial y aviso de manejo especial.
5. **Mapa** (sin API key, OpenStreetMap/osmdroid): filtros Todas/Alta/Media/Baja,
   leyenda, clusters y vista previa con “Ver detalle”.

## Demo de D4 (3 minutos)

1. Con la API y MinIO arriba (y `adb reverse tcp:9000 tcp:9000` para emulador),
   entra como `test@ecosoft.local`.
2. **Reportar punto** → toma una foto.
3. La pantalla de confirmación muestra la sugerencia IA; elige o corrige la
   categoría (verás corriente, ejemplos y aviso de manejo especial) y la
   severidad; revisa la ubicación con su precisión.
4. **Enviar reporte** → prioridad calculada por el servidor (nivel y puntos).
5. Sin red, el reporte queda **Pendiente de envío** y persiste al cerrar la app.

## Demo de D2 (5 minutos)

1. `docker compose up -d` y `npm run dev` en `backend/`; abre `/docs` y muestra
   las rutas `auth`.
2. Instala el APK debug y abre la app: splash → Login.
3. **Crear cuenta** con la checklist de contraseña en vivo; entra directo a
   Inicio.
4. Perfil → **Cerrar sesión** (diálogo) → login con `test@ecosoft.local`.
5. Mata la app y reábrela: sigue autenticada sin red (sesión cifrada).
6. Logout y entra con `entidad@ecosoft.local`: shell municipal.
7. Deep link antes del login:
   `adb shell am start -a android.intent.action.VIEW -d "ecosoft://reports/demo"`
   → al iniciar sesión aterriza en el detalle de ese reporte.

## Problemas comunes

| Síntoma | Solución |
|---|---|
| `docker compose up` falla por puerto 5432 | Usa `POSTGRES_PORT=5433` y ajusta `DATABASE_URL`. |
| `password authentication failed` en migraciones | Otro PostgreSQL responde en el puerto; alinea contenedor y `.env`. |
| `Migration … changed after it was applied` | No edites migraciones aplicadas; crea una nueva o `db:reset` en local. |
| `./gradlew` no encuentra Java | Exporta `JAVA_HOME` a un JDK 21 o deja que Gradle aprovisione el toolchain. |
| Lint falla por `NewApi` en estilos | Usa `values-vNN` para atributos nuevos o elimínalos del tema XML. |
| Mapas sin cargar | D1 no inicializa Maps; la API key se usa desde D5. |
| Emulador se cierra con SIGSEGV | Usa un dispositivo físico; no inviertas tiempo en el emulador de este host. |
| Android Studio Flatpak: `initialization script '/tmp/ijMapperN.gradle' does not exist` | Un daemon de Gradle lanzado desde la terminal se reutiliza dentro del sandbox. Ejecuta `cd android && ./gradlew --stop` y sincroniza de nuevo; usa un Gradle user home distinto para Studio si vuelve a ocurrir. |

## Estado de entrega

- **D9 publicado en Render:** pendiente de ejecutar el runbook con la cuenta de
  Render/R2 (requiere credenciales). El código, blueprint y APK firmado están
  listos.
- **D8 — Notificaciones:** diferido por tiempo; contratos en
  [`plan/08-notifications.md`](plan/08-notifications.md).
- **APK firmado:** `android/app/build/outputs/apk/release/app-release.apk`
  (versionName `1.0.0`, SHA-1 `68:95:5A:73:FB:0C:59:CD:1B:53:C2:EE:A4:55:5E:CC:A4:B0:88:34`).
