# Kuotix

Monorepo de **Kuotix**: app de finanzas personales (Android nativa, Kotlin) + backend (Laravel).

## Estado

Fase 7 implementada (pendiente de revisión).

## Estructura

- `android/` - app Android (Jetpack Compose, Material 3, Room, Hilt)
- `backend/` - API Laravel (Sanctum, PostgreSQL)
- `docs/` - decisiones y OpenAPI
- `.github/workflows/` - CI y release
- `prompt/` - prompt fuente del producto

## Requisitos (local)

- Docker Desktop + Docker Compose
- Android Studio (JDK embebido recomendado) / JDK 21
- Android SDK

Opcional en host: PHP 8.3+ y Composer (el backend también puede operarse vía Docker).

## Configuración local

Copiar `.env.example` a `.env` y ajustar los valores locales. El archivo `.env` no se versiona.

- `OWNER_SEED_DEVICE_UUID`: UUID generado por la app; el seed lo marca como dispositivo owner aprobado.
- `APP_RELEASE_WEBHOOK_SECRET`: secreto compartido entre el workflow de release y el backend.
- `GITHUB_RELEASES_TOKEN` / `GITHUB_RELEASES_REPO`: opcionales; permiten refrescar la última versión desde GitHub.

## Backend (Docker)

```powershell
docker compose up -d --build
```

API local: `http://localhost:8080`

Comandos útiles (dentro del contenedor):

```powershell
docker compose exec app php artisan migrate --seed
docker compose exec app php artisan test --compact
docker compose exec app ./vendor/bin/pint --test
```

Endpoints de versión:

- `GET /api/app/version`: información pública de la última versión (puede ser consultada antes del login).
- `POST /api/webhooks/release`: actualiza la configuración de release; exige `X-Kuotix-Signature: sha256=<HMAC>`.

## Android

Abrir la carpeta `android/` en Android Studio y sincronizar Gradle.

Flavors:

- `github`: incluye actualización automática desde el release de GitHub.
- `play`: sin actualización automática.

Apariencia (Fase 7):

- Modo `Sistema`, `Claro` u `Oscuro`, seleccionable en **Ajustes → Apariencia**.
- Cuatro paletas fijas con variante clara y oscura: `Kuotix`, `Menta`, `Violeta` y `Ámbar`.
- La preferencia se guarda en DataStore (`kuotix_theme_prefs`) y se aplica en `MainActivity` antes de dibujar Compose; el tema XML `values-night` acompaña el cambio de sistema.
- Componentes compartidos (`ui/components/DesignSystem.kt`) dan estilo minimalista a inicio, movimientos, monedas, deudas, dispositivos, ajustes, login y diálogos.

Build y pruebas desde terminal:

```powershell
cd android
.\gradlew.bat :app:testGithubDebugUnitTest :app:testPlayDebugUnitTest
.\gradlew.bat :app:assembleGithubDebug :app:assemblePlayDebug
.\gradlew.bat :app:installGithubDebug
```

Build de release (requiere `android/keystore.properties`, no versionado):

```powershell
.\gradlew.bat :app:assembleGithubRelease -PreleaseVersion=1.5.0
```

Sin `-PreleaseVersion` se usa `1.0.0` (`versionCode` 10000). El `versionCode` se calcula como `MAJOR*10000 + MINOR*100 + PATCH`.

## Release y actualizaciones

Publicar un release con tag `vX.Y.Z` (o ejecutar el workflow con `workflow_dispatch`) dispara `.github/workflows/android-release.yml`:

1. Compila `githubRelease` con la versión del tag.
2. Firma el APK con el keystore configurado en secretos.
3. Sube `app-release.apk` y `app-release.apk.sha256` al release.
4. Notifica el backend mediante el webhook firmado si la URL y el secreto están configurados; si no, omite este paso.

Secretos del repositorio:

- `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`
- `KUOTIX_RELEASE_WEBHOOK_SECRET` (opcional; necesario solo para notificar al backend)

Variables del repositorio:

- `KUOTIX_RELEASE_WEBHOOK_URL`: URL completa de `POST /api/webhooks/release` (opcional; si falta, se omite la notificación).
- `KUOTIX_MIN_VERSION_CODE`: opcional; si se omite, usa el `versionCode` del release.

La app con flavor `github` consulta la versión al abrir y al volver a primer plano (máximo cada 6 horas), muestra el diálogo con notas, permite silenciar 12 horas y fuerza la actualización cuando la versión instalada es menor que `min_version_code`. La descarga verifica SHA-256 antes de instalar con `PackageInstaller`.

Release real publicado: `v1.0.0` (https://github.com/al7npac/Kuotix/releases/tag/v1.0.0), con APK firmado y SHA-256 verificado. El workflow exitoso fue `49580019697`. El webhook de CI se omitió por no existir URL pública; la notificación se aplicó manualmente con firma HMAC y `/api/app/version` ya apunta a la release. Pendiente de verificación: la instalación OTA real en el dispositivo con una versión superior y la configuración del webhook en el deployment.

## Notas

- No commitear secretos (`.env`, keystores, tokens).
- Ver `AGENTS.md`, `docs/DECISIONS.md` y `docs/openapi.yaml`.
