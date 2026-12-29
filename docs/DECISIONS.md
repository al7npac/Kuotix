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
## Migración a Supabase (reemplazo total de Laravel/PostgreSQL/Sanctum)
- Backend migrado por completo a Supabase: Auth (GoTrue, publishable key en app), Postgres + RLS, RPCs PL/pgSQL y `pg_net`/`pg_cron`. Laravel (`backend/`) queda como referencia histórica; se eliminaron `docker-compose.yml`, `.env.example` y `.github/workflows/backend-ci.yml`.
- Proyecto: `https://pwxteqwecfoadckqoswg.supabase.co` (ref `pwxteqwecfoadckqoswg`, región `aws-2-us-east-1`, pooler `aws-2-us-east-1.pooler.supabase.com:6543`). Credenciales fuera del repo: `android/local.properties` (URL + publishable key) y GitHub Secrets/Variables.
- Migraciones en `supabase/migrations/` aplicadas en orden: esquema + RLS, auth/dispositivos/admin, sync push/pull, RPCs de deudas, fix de ambigüedad en sync_push, trabajos y webhook. Nota: al crear funciones/tablas desde SQL externo ejecutar `NOTIFY pgrst, 'reload schema'` para refrezcar el caché de PostgREST.
- Autorización: `profiles` (trigger `handle_new_user`: primer usuario `owner`, resto `user`); `register_device` aprueba automáticamente solo el primer dispositivo del owner, los demás quedan `pending`; límite 3 dispositivos activos/pendientes por cuenta. Todas las RPCs de datos validan `has_active_device()` leyendo el header `X-Device-Uuid`; bloqueo devuelve `device_blocked_or_inactive` y la app marca el dispositivo bloqueado.
- RLS: datos de usuario solo con `auth.uid() = user_id` y dispositivo activo; `exchange_rates` pública; `app_configs` pública únicamente para claves de release (secreto del webhook oculto por política).
- Sync offline-first: Room sigue siendo fuente de verdad en Android; `sync_push`/`sync_pull` con `updated_at` más reciente y soft delete. Deudas permanecen online-first en esta migración (según decisión del usuario), con pago por cuota completa; pagos parciales y conversión de moneda distinta siguen simplificados (revisar antes de producción).
- Tasas: se descartó depender de Edge Function desplegada con PAT; `kuotix_rates_job()` (pg_cron cada 15 min) llama `ve.dolarapi.com` con `pg_net` e inserta `promedio` en `exchange_rates`, conservando `compra`/`venta` null y limpiando filas > 7 días. Las Edge Functions en `supabase/functions/` se conservan como referencia para despliegue futuro.
- Webhook de release: `rpc/release_webhook(p_payload, p_signature)` verifica HMAC SHA-256 sobre `latest_version_name|latest_version_code|min_version_code|apk_url|apk_sha256` con el secreto guardado en `app_configs.release_webhook_secret` y actualiza `app_configs`. No se requiere Edge Function ni PAT; CI usa `KUOTIX_SUPABASE_SECRET_KEY` + `KUOTIX_RELEASE_WEBHOOK_SECRET`.
- Supuesto: la app usa `sb_publishable_...` como `SUPABASE_ANON_KEY` (GoTrue requiere confirmación de correo si `mailer_autoconfirm=false`; en desarrollo se puede desactivar en Dashboard Auth → Providers → Email).
- Supuesto: plan free con pausa por inactividad; se mantendrá activo más adelante con Cloudflare según lo acordado.
- Verificado: 7 migraciones aplicadas, 9 tablas con RLS, 21 funciones, cron activo, ingesta real de tasas (oficial 950.0484 / paralelo 1095.615625), webhook válido/inválido, y smoke test E2E vía REST (owner, dispositivo activo, sync push/pull, rechazo sin header, deuda 2200 USD/18%/12 cuotas = 201.69, pago de cuota, bloqueo de dispositivo y rechazo posterior), con usuario de prueba eliminado al final.
- Pendiente de verificar en dispositivo: flujo real desde la app Android con la configuración Supabase, aprobación de un segundo dispositivo desde Admin, OTA con versión superior y ejecución del webhook desde GitHub Actions.
- Documentación y CI actualizados: `docs/openapi.yaml` reescrito para GoTrue/PostgREST/RPCs de Supabase; `.github/workflows/android-release.yml` pasa `-PSUPABASE_URL`/`-PSUPABASE_ANON_KEY` y notifica `rpc/release_webhook` con HMAC si hay secretos configurados. `README.md` refleja la nueva arquitectura.
- Desviación conocida (preexistente desde fases anteriores): `ExchangeRateEntity` y `RateRowDto` guardan tasas como `Double` en caché local; todos los cálculos de dinero usan `BigDecimal` (Android) / `numeric` (Postgres) con escala 8 para tasas y 2 para montos. Normalizar el cache de tasas a `String`/`BigDecimal` en una fase futura.
- Matrices Gradle verificadas: `:app:testGithubDebugUnitTest`, `:app:testPlayDebugUnitTest` (10 tests, 0 fallos), `:app:assembleGithubDebug`, `:app:assemblePlayDebug`, `:app:assembleGithubRelease`, `:app:assemblePlayRelease` => BUILD SUCCESSFUL. Los APK release locales quedan sin firmar (sin `android/keystore.properties`); la firma ocurre en GitHub Actions con secretos.
- Keep-alive del plan free: se agregó `.github/workflows/supabase-keep-alive.yml` (ping cada 2 días con la publishable key) como opción más simple que Cloudflare; no requiere secretos adicionales, solo las variables del repo. Si se desea Cloudflare, se puede añadir después.
- Verificación adicional en dispositivo físico (`adb`, APK `app-github-debug`): login real con usuario confirmado, perfil `owner` y primer dispositivo `active`, tasas visibles (950,05 / 1.095,62), movimiento creado y sincronizado (`rate_used=950.04840000` guardado en BD), deuda 1200 USD/12 cuotas creada desde la app y pago de cuota 1 (100 USD, progreso 1%, `rate_used=1.00000000`), pantalla de administración de dispositivos y tema `DARK`+`VIOLETA` persistido en DataStore. Datos de prueba eliminados (usuario borrado en cascade y `pm clear`).
- Verificación multi-usuario vía REST: dispositivo de usuario normal queda `pending` y no puede sincronizar; owner lo aprueba (`active`), resolución de conflictos por `updated_at` más reciente (nombre y monto actualizados), y bloqueo posterior rechazado con `device_blocked_or_inactive`. Usuarios de prueba eliminados.
- Corrección: 4 cadenas con doble codificación UTF-8 en `DebtsScreen.kt` (`·`, `Interés`, `abonará`) reparadas y verificadas por compilación previa; pendiente recompilar tras este fix.
- Nota de UX es-VE: `normalizeAmount` elimina `.` como separador de miles y trata `,` como decimal, por lo que en la app se debe ingresar `25,50` (no `25.50`).

## Rediseño online-only y aviso de actualización (Fases 2–6)
- Alcance: reemplaza la arquitectura offline-first (Room + `SyncWorker` + botones «Sincronizar»/«Actualizar datos») y el selector de paletas por una app **online-only** con escrituras inmediatas a Supabase. Las secciones anteriores de Room/sync/paletas quedan como histórico y **no aplican** a la versión actual.
- Fuente de verdad: `OnlineRepository` (única capa REST) y `DashboardDto` desde `rpc/get_dashboard`. Se eliminaron `core/database`, `core/sync`, `RatesRepository`, `TransactionsRepository`, `DebtsRepository`, `UpdateDialog`, `ThemeSelector`, `ThemeLabels` y los `feature/*` antiguos. La BD remota conserva `updated_at` y `rate_used` por compatibilidad, sin cola local.
- Sesión: access + refresh token cifrados en `SessionStore`; `SupabaseAuthInterceptor` renueva con `/auth/v1/token?grant_type=refresh_token` y persiste la sesión hasta logout o bloqueo. Registro con confirmación de correo (`mailer_autoconfirm=false`) y primer dispositivo `owner` activo.
- Tasas: la app consulta `https://ve.dolarapi.com/v1/dolares` y `/v1/cotizaciones` y llama `rpc/upsert_rates_from_dolarapi`; **sin edición manual**. Se usa `promedio` y cada movimiento/pago guarda `rate_used` (`numeric`, BigDecimal con 2 decimales `HALF_UP` para montos). Supuesto: si dolarapi falla se muestran las últimas tasas registradas con aviso en flujo (no se bloquea la app).
- Aviso de actualización: `UpdateAccordionStrip` en flujo bajo el header fijo (sin toast/snackbar/modal/overlay), con progreso integrado, opción de replegar/descartar y «Reabrir aviso» en Configuración. `UpdateManager` descarga + verifica SHA-256 e instala vía `PackageInstaller` con `FLAG_MUTABLE` en `ACTION_VIEW` + `FileProvider` (`path="."`) como fallback para HyperOS. Causa raíz OTA previa: `FLAG_IMMUTABLE` rechazado en Android 14+ y `status=-1` en instalación silenciosa bajo HyperOS.
- Shell: header superior con saludo + campana (badge de vencimientos) + ⚙️, 4 pestañas (Inicio, Movimientos, Conversor, Deudas), «Dispositivos» dentro de Configuración y solo para `owner`, `statusBarsPadding()` en header y `navigationBarsPadding()` en barra inferior.
- Paleta estricta (`KuotixPalette`/`LocalKuotixPalette`): fondo `#F8FAFC`/`#0F172A`, tarjetas `#FFFFFF`/`#1E293B`, acento `#10B981`, alertas `#F59E0B`, gastos `#EF4444`. Solo claro/oscuro + privacidad de saldos (`••••••`); sin selector de paletas ni dynamic color.
- RPCs online (migración `20261230000100_online_redesign.sql`): `get_dashboard`, `create_transaction`, `delete_transaction`, `update_profile`, `save_fixed_salary`/`delete_fixed_salary`/`collect_salary`, `create_bnpl_purchase`, `create_loan`, `pay_installment` (crea el movimiento en la misma transacción, rechaza pagos parciales) y `upsert_rates_from_dolarapi`. Retirados `sync_push`/`sync_pull`.
- Correcciones de smoke en dispositivo: `KuotixApp` implementa `Configuration.Provider` (WorkManager de recordatorios); `DolarApi` lee `ResponseBody` antes de parsear; `TransactionModal` usa `remember(initialType)` + `key(type)` para no arrastrar concepto entre modales; `directionLabel` corregido (`owed_by_me` → «Yo debo»); «Próximo pago mayor» calcula la mayor cuota pendiente de todas las deudas (no solo las de 7 días).
- Supuestos nuevos: «próximo pago mayor» = máximo entre la primera cuota impagada de cada deuda; alertas de campana = vencimientos de los próximos 7 días; notificaciones locales se siguen programando con WorkManager aunque los datos sean online; arranque vacío sin datos de ejemplo.

## Ajuste visual guiado por prototipo HTML (Fase 8)
- Referencia: prototipo interactivo `https://sites.google.com/view/prototipointeractivo-finanzasv/full-page-embed` (`FinanzasVE`), usado solo como guía de composición y densidad de información; el nombre y la identidad siguen siendo **Kuotix**.
- Adoptado: fecha + saludo en header con alternancia claro/oscuro; tarjeta de saldo con moneda principal (USD/VES) + equivalente a BCV y 3 acciones en fila (Ingreso, Gasto, Préstamo); tarjeta compacta de sueldo con «Cobrar ahora»; «Apartado inteligente» con el compromiso de los próximos 7 días; resumen del mes con dos tarjetas y barra bicolor ingreso/gasto; listas compactas de vencimientos y movimientos; grilla 2×2 de tasas + comparativa BCV/Paralelo en el conversor; semáforo de endeudamiento + estrategia recomendada y botón destacado de pago en Deudas; encabezados con ícono inicial en Configuración.
- Componentes compartidos nuevos: `IconTile`, `MetricTile`, `TipStrip` y `PillShape` en `DesignSystem.kt`; `todayHeaderLabel()` y `currentMonthLabel()` en `Formatters.kt` (es-VE).
- Descartado del prototipo por contradecir las reglas del proyecto: «Editar tasas»/campos manuales de BCV, Paralelo y Euro (tasas solo desde ve.dolarapi.com), «Restablecer datos de demostración» (arranque vacío), toasts y colores índigo/azul/morado (paleta estricta: los badges de plataforma usan acento/alerta/gasto y neutros).
- Supuestos: el saldo principal se muestra en `profile.main_currency` (USD o VES) y el secundario siempre se calcula a tasa BCV; «Apartado inteligente» suma `dashboard.upcoming` con `days_left <= 7` en USD y muestra su equivalente en Bs.