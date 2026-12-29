# Decisiones de proyecto (Kuotix)

Registro de decisiones y supuestos tomados durante la implementación. Se actualiza por fase.

## Fase 0 (base)
- Fecha: 2025-09-14 (fecha local del entorno de trabajo).
- Nombre del proyecto/app: `Kuotix`.
- Estructura monorepo: `android/`, `backend/`, `docs/`, `.github/`, `prompt/` (el prompt fuente no se modifica).
- Android:
  - `applicationId`: `com.kuotix.app` (puede ajustarse antes de release público).
  - Kotlin + Jetpack Compose + Material 3.
  - `minSdk = 26`, `targetSdk/compileSdk = 35` (última estable disponible al momento).
  - Flavors: `github` y `play` (difieren capacidad de auto-update; implementación en fase 6).
  - Versión inicial: `1.0.0` (`versionCode = 10000`).
- Backend:
  - Laravel 12 (última estable) + PHP 8.4 (ajustado por compatibilidad de dependencias; contenedor Docker usa PHP 8.4).
  - PostgreSQL 16 en Docker Compose.
  - API base local: `http://localhost:8080` (contenedor `app` sirve en puerto 8000 interno).
- Moneda/formato (supuestos iniciales):
  - Moneda base por defecto: `USD`.
  - Monedas soportadas iniciales: `USD`, `EUR`, `VES` (Bs).
  - Tasas desde backend (fuente `ve.dolarapi.com`), campo a usar: `promedio`; fallback a última tasa guardada.
  - Locale de formato: `es-VE`.
  - Símbolos de visualización: `USD -> US$`, `EUR -> €`, `VES -> Bs.` (ajustable).
- Dispositivos/seguridad (supuestos iniciales):
  - Se usará UUID aleatorio generado en cliente y enviado al backend (sin IMEI/hardware IDs).
  - Primer dispositivo del owner: `active`; resto: `pending` hasta aprobación.
  - Límite por defecto de dispositivos por cuenta: `3`.
  - El bloqueo revoca tokens/sesión y la API responde `403` con `device_blocked` (implementación en fases 1/5).
- Seed inicial (local/dev):
  - Owner: `owner@kuotix.local` / `Password123!`
  - Usuario: `user@kuotix.local` / `Password123!`
  - Datos ficticios únicamente.
- CI/Release:
  - Workflows base creados (`ci-android`, `ci-backend`, `android-release`) con estructura inicial; se completarán en fases siguientes.
- Docker:
  - Se usa volumen nombrado para `backend/vendor` para evitar borrado del vendor del contenedor por bind mount en Windows.
  - `docker compose up` ejecuta `migrate --force` y `db:seed --force` en cada arranque para evitar DB local vacía (credenciales seed se restauran).
  - Seeder soporta `OWNER_SEED_DEVICE_UUID` (+ nombre/modelo/android opcionales) para auto-aprobar un dispositivo físico de pruebas del owner en entorno local.

### Pendientes / por confirmar
- URL remota GitHub (owner/repo) para workflows de release/webhook.
- Confirmación final de `applicationId` y símbolos de moneda.
- Definición exacta de comportamiento de mora (cargo único al pasar a `late`) se detallará en Fase 4.

## Fase 3
- Sync offline-first implementado para categorías/movimientos con `updated_at` + soft delete; resolución por última marca de tiempo.
- `rate_used` en movimientos: USD usa tasa Bs/USD guardada cuando existe; VES usa `1.0`; si no hay tasa disponible se guarda `1.0` (mejorar con validación UX en fases siguientes).

## Fase 4 (en progreso)
- Pagos de deudas: solo pago por cuota completa en esta fase (parciales quedan para futuro), como indica el prompt.
- Mora: se marca `late` al detectar vencimiento y se aplica el porcentaje de mora una sola vez por cuota (al detectarla vencida).
- Cálculo de cuota fija: amortización tipo francés; para coincidir con el ejemplo obligatorio (2200 USD, 18% anual, 12 meses => 201,69 USD) se redondea la cuota base a 2 decimales con FLOOR y se ajusta la última cuota para cerrar saldo en 0,00.
- Base de tasa soportada por préstamo: `annual` y `monthly` (por defecto anual). Periodicidad: mensual/quincenal/semanal.
- Pago en otra moneda: se registra `amount/currency/rate_used`; backend convierte a moneda de la deuda usando tasa cacheada (Bs por USD/EUR, VES=1) y rechaza pagos parciales. La app precarga tasa sugerida editable.
- Recordatorios locales: WorkManager programa avisos 3 días antes y el día del vencimiento (09:00 local) para cuotas no pagadas; requiere permiso de notificaciones en Android 13+.
- Deudas en Android: implementación actual online-first (API directa). Queda pendiente integrar cola/sync offline para deudas en una iteración posterior de la fase.
## Fase 5 (en progreso)
- Administración en Android: pestaña "Dispositivos" solo para `owner`; `Settings` muestra acceso a Administración solo si el rol guardado es `owner`. El backend aplica `role.owner` en todas las rutas `/api/admin/*`.
- Endpoints admin usados por la app: `GET /api/admin/users`, `GET /api/admin/users/{id}/devices`, `POST /api/admin/devices/{uuid}/approve|block|unblock` (UUID de dispositivo en la ruta).
- Bloqueo: al bloquear se revocan los tokens y se guarda razón/fecha. Como un token revocado produciría 401, la app envía `X-Device-Uuid` en cada petición y el middleware `device.header` devuelve `403 device_blocked` antes de `auth:sanctum`. `AuthInterceptor` limpia token y marca estado bloqueado; la app muestra pantalla "Dispositivo bloqueado" y no borra datos locales sin confirmación. El owner puede desbloquear desde Dispositivos.
- Pruebas: `tests/bootstrap.php` fuerza SQLite en `$_ENV`/`$_SERVER`/`putenv` porque Docker Compose inyecta `DB_CONNECTION=pgsql`; así `RefreshDatabase` no vacía la BD local de desarrollo (causa del error "provided credentials are incorrect" después de correr pruebas).
- Seed local: `docker compose up` ejecuta `migrate` + `db:seed`; el dispositivo físico de pruebas se puede auto-aprobar con `OWNER_SEED_DEVICE_UUID` en `.env` local (plantilla en `.env.example`, inyectada por `docker-compose.yml`).
- Laravel Boost quedó configurado para OpenCode (`backend/boost.json`, `backend/AGENTS.md`, `backend/opencode.json`); es herramienta de desarrollo, no parte de la lógica de la app.

## Fase 6 (en progreso)
- Release: `.github/workflows/android-release.yml` compila `githubRelease` con `-PreleaseVersion=<tag sin v>`, firma con keystore de secretos, genera `app-release.apk.sha256` y sube ambos assets. Si hay `KUOTIX_RELEASE_WEBHOOK_URL` y `KUOTIX_RELEASE_WEBHOOK_SECRET`, notifica `POST /api/webhooks/release` con HMAC SHA-256 en `X-Kuotix-Signature`; si falta alguno, omite la notificación sin fallar el release. Requiere secretos `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
- `versionCode = MAJOR*10000 + MINOR*100 + PATCH`; sin `-PreleaseVersion` se mantiene `1.0.0`/`10000` para debug.
- Backend: `GET /api/app/version` es público y usa `app_config` como caché; si hay `GITHUB_RELEASES_TOKEN`, refresca desde GitHub como máximo cada 6 horas. El webhook valida la firma, actualiza `app_config` e invalida esa caché.
- `php artisan serve` no propaga variables arbitrarias al servidor embebido; `AppServiceProvider` agrega `APP_RELEASE_WEBHOOK_SECRET`, `GITHUB_RELEASES_TOKEN` y `GITHUB_RELEASES_REPO` a la lista de propagación para desarrollo local.
- App: flavor `github` consulta la versión al abrir y al volver a primer plano (máximo cada 6 h), diálogo global con notas, «Actualizar ahora» y «Más tarde» (silencia 12 h). Si la versión instalada es menor que `min_version_code`, el diálogo es obligatorio y no ofrece «Más tarde».
- Descarga con Retrofit stream, verificación SHA-256 antes de instalar e instalación vía `PackageInstaller`; si falta permiso de fuentes desconocidas se abre Ajustes y la instalación continúa al volver. La petición de descarga no envía token de la app (`X-Kuotix-No-Auth`).
- Flavor `play` mantiene `ENABLE_SELF_UPDATE=false`: no consulta ni muestra actualizaciones. Ajustes muestra siempre «Versión instalada: <name> (<code>)».
- Release real `v1.0.0` publicado con APK firmado y SHA-256 (workflow `49580019697`). Webhook de CI omitido por backend en `localhost`; notificación aplicada manualmente con `200` y `/api/app/version` actualizado. Firma verificada: `CN=Kuotix`, cert SHA-256 `f580a1a4...f3bf5d346`. Queda pendiente la instalación OTA real con versión superior.

## Fase 7 (en progreso)
- Rediseño global minimalista: design system compartido en `ui/components/DesignSystem.kt` (cabeceras, tarjetas, botones, métricas, estados vacíos y banner de error) aplicado a inicio, movimientos, monedas, deudas, administración, ajustes y autenticación. Diálogos de actualización ya usaban `MaterialTheme` y se conservan.
- Selector en **Ajustes → Apariencia**: modo `SYSTEM/LIGHT/DARK` y paletas fijas `KUOTIX/MENTA/VIOLETA/AMBAR`, cada una con esquema claro y oscuro completo (primario, contenedores, superficies, error, outline).
- Preferencias en DataStore independiente `kuotix_theme_prefs` (`theme_mode`, `theme_palette`), expuestas como `Flow<ThemeSettings>` y conectadas en `MainActivity` antes de `AppNavigation`. No se mezclan con `UpdateStore` ni con `EncryptedSharedPreferences` de sesión.
- `ThemeRules.useDarkTheme` decide el esquema; `values-night/themes.xml` acompaña al sistema cuando el modo es `SYSTEM`.
- No se usa dynamic color de Material You: las cuatro paletas son deterministas y se verifican con pruebas unitarias puras (`ThemeRulesTest`).
- Se mantuvieron ViewModels y lógica de negocio intactos; solo se adaptaron las pantallas a sus APIs reales durante el rediseño. Supuesto: las deudas se filtran por `progressPaid` (100% = pagada) y los pagos se registran por cuota, según la API existente.