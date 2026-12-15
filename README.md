# Kuotix

Monorepo de **Kuotix**: app de finanzas personales (Android nativa, Kotlin) + backend (Laravel).

## Estructura

- `android/` - app Android (Jetpack Compose, Material 3)
- `backend/` - API Laravel
- `docs/` - decisiones y OpenAPI
- `.github/workflows/` - CI y release
- `prompt/` - prompt fuente del producto

## Requisitos (local)

- Docker Desktop + Docker Compose
- Android Studio (JDK embebido recomendado) / JDK 21
- Android SDK

Opcional en host: PHP 8.3+ y Composer (el backend también puede operarse vía Docker).

## Levantar backend (Docker)

```powershell
docker compose up -d --build
```

API local: `http://localhost:8080`

Comandos útiles (dentro de contenedor):

```powershell
docker compose exec app php artisan migrate --seed
docker compose exec app php artisan test
docker compose exec app ./vendor/bin/pint --test
```

## Android

Abrir la carpeta `android/` en Android Studio y sincronizar Gradle.

Build desde terminal (cuando exista el wrapper):

```powershell
cd android
.\gradlew.bat assembleGithubDebug
```

## Estado

Fase 0 en progreso: base del monorepo, Docker Compose, CI y estructura inicial.

## Notas

- No commitear secretos (`.env`, keystores, tokens).
- Ver `AGENTS.md` y `docs/DECISIONS.md`.
