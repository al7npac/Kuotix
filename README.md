# Kuotix

App de finanzas personales para Android (Kotlin, Jetpack Compose) con backend **Supabase** (Auth + PostgreSQL + RLS + RPC + pg_cron).

## Estado

Rediseño online-only + migración completa a Supabase implementados. Release actual: `v1.1.0` (`10100`).

## Estructura

- `android/` - app Android (Compose, Material 3, Hilt, DataStore; sin Room ni sincronización local)
- `supabase/migrations/` - esquema, RLS, RPCs, trabajos programados y webhook de releases
- `supabase/functions/` - Edge Functions de referencia (`rates-refresh`, `release-webhook`); la operación actual usa RPC/pg_cron sin necesidad de desplegarlas
- `docs/` - decisiones y OpenAPI
- `.github/workflows/` - build/release y keep-alive de Supabase
- `prompt/` - prompt fuente del producto
- `backend/` - código Laravel legacy (solo referencia histórica; ya no es usado por la app ni por CI)

## Requisitos (local)

- Android Studio (JDK embebido recomendado) / JDK 21
- Android SDK
- Proyecto Supabase con las migraciones de `supabase/migrations/` aplicadas en orden

## Configuración local

En `android/local.properties` (ignorado por git) agregar:

```properties
sdk.dir=...
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_ANON_KEY=sb_publishable_...
```

Usar la **publishable key** en la app. La **secret key** (`sb_secret_...`) y la contraseña de base de datos nunca se colocan en el repo.

Notas de Supabase:

- Registro con confirmación de correo: si `mailer_autoconfirm=false`, el usuario debe confirmar su email antes de iniciar sesión.
- El primer usuario registrado recibe rol `owner` y su primer dispositivo queda `active`; los demás dispositivos y usuarios quedan `pending` hasta aprobación del owner en **Ajustes → Dispositivos**.
- Todas las RPCs de datos verifican el header `X-Device-Uuid` contra `devices` (`has_active_device()`); un dispositivo bloqueado devuelve `device_blocked_or_inactive`.
- Tasas: la app consulta `ve.dolarapi.com` (`/v1/dolares`, `/v1/cotizaciones`) y escribe `promedio` en `exchange_rates` vía `rpc/upsert_rates_from_dolarapi` (sin edición manual); además el cron `kuotix-rates-refresh` las refrezca cada 15 minutos vía `pg_net` (`compra`/`venta` pueden ser null). Cada movimiento y pago guarda `rate_used`.
- Configuración de versión: `app_configs` expone solo claves públicas de release (`latest_version_name`, `latest_version_code`, `min_version_code`, `release_url`, `apk_url`, `apk_sha256`, `release_notes`). El secreto del webhook (`release_webhook_secret`) no es legible por clientes.

## Android

Abrir la carpeta `android/` en Android Studio y sincronizar Gradle.

Flavors:

- `github`: incluye actualización automática desde el release de GitHub.
- `play`: sin actualización automática.

Apariencia:

- Solo modo `Claro` u `Oscuro` y privacidad de saldos (`••••••`), seleccionables en **Ajustes → Apariencia**.
- Paleta estricta (`KuotixPalette`): fondo `#F8FAFC`/`#0F172A`, tarjetas `#FFFFFF`/`#1E293B`, acento `#10B981`, alertas `#F59E0B`, gastos `#EF4444`; sin selector de paletas ni dynamic color.
- La preferencia se guarda en DataStore (`kuotix_theme_prefs`) y se aplica en `MainActivity`; componentes compartidos en `ui/components/DesignSystem.kt`.

Build y pruebas desde terminal:

```powershell
cd android
.\gradlew.bat :app:testGithubDebugUnitTest :app:testPlayDebugUnitTest
.\gradlew.bat :app:assembleGithubDebug :app:assemblePlayDebug
.\gradlew.bat :app:installGithubDebug
```

Build de release (requiere `android/keystore.properties`, no versionado):

```powershell
.\gradlew.bat :app:assembleGithubRelease -PreleaseVersion=1.5.0 -PSUPABASE_URL=... -PSUPABASE_ANON_KEY=...
```

Sin `-PreleaseVersion` se usa `1.0.0` (`versionCode` 10000). El `versionCode` se calcula como `MAJOR*10000 + MINOR*100 + PATCH`.

## Release y actualizaciones

Publicar un release con tag `vX.Y.Z` (o ejecutar el workflow con `workflow_dispatch`) dispara `.github/workflows/android-release.yml`:

1. Compila `githubRelease` con la versión del tag y la configuración Supabase.
2. Firma el APK con el keystore de secretos.
3. Sube `app-release.apk` y `app-release.apk.sha256` al release.
4. Notifica `rpc/release_webhook` firmando con HMAC SHA-256 (`p_signature`) si están configurados los secretos; si no, omite el paso.

Variables del repositorio:

- `KUOTIX_SUPABASE_URL`: URL del proyecto Supabase.
- `KUOTIX_SUPABASE_ANON_KEY`: publishable key (pública).
- `KUOTIX_MIN_VERSION_CODE`: opcional; si se omite, usa el `versionCode` del release.

Secretos del repositorio:

- `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`
- `KUOTIX_SUPABASE_SECRET_KEY`: secret key usada solo en CI para invocar `rpc/release_webhook`.
- `KUOTIX_RELEASE_WEBHOOK_SECRET`: secreto compartido del HMAC (debe coincidir con `app_configs.release_webhook_secret`).

La app con flavor `github` consulta `app_configs` al abrir y al volver a primer plano (máximo cada 6 horas) y muestra un **acordeón en flujo** bajo el header (sin diálogo ni overlay), con progreso integrado, opción de descartar/replegar y «Reabrir aviso» en Configuración. La descarga verifica SHA-256 antes de instalar con `PackageInstaller` (`FLAG_MUTABLE`) y usa `ACTION_VIEW` + `FileProvider` como fallback en HyperOS.

Releases publicados: `v1.0.0`, `v1.0.1` (OTA real verificada en dispositivo) y `v1.1.0` (https://github.com/al7npac/Kuotix/releases/tag/v1.1.0), todos con la misma firma `f580a1a4…f3bf5d346` y SHA-256 verificado; el webhook de CI actualizó `app_configs` automáticamente.

`.github/workflows/supabase-keep-alive.yml` consulta la BD cada 2 días para evitar la pausa por inactividad del plan gratis (usa las mismas variables `KUOTIX_SUPABASE_URL`/`KUOTIX_SUPABASE_ANON_KEY`).

## Notas

- No commitear secretos (`local.properties`, keystores, tokens, contraseña de BD).
- Ver `AGENTS.md`, `docs/DECISIONS.md` y `docs/openapi.yaml` (contrato Supabase).
