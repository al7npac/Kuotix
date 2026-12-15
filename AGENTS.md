# Kuotix - Reglas para agentes

## Resumen
- Proyecto: **Kuotix** (app de finanzas personales, solo Android) + backend Laravel. Monorepo en esta carpeta.
- Idioma: UI/textos en **es-VE**. Código, rutas API, nombres técnicos y commits en **inglés**.
- No avanzar de fase hasta que la fase actual compile y pase sus pruebas. Detenerse al final de cada fase para revisión.

## Stack
- Android: Kotlin, Jetpack Compose + Material 3, minSdk 26, targetSdk última estable. MVVM + Hilt + Navigation Compose + Coroutines/Flow. Room (fuente de verdad) + DataStore + WorkManager. Retrofit + OkHttp + kotlinx.serialization. BiometricPrompt + Android Keystore/EncryptedSharedPreferences.
- Backend: Laravel (última estable), PHP 8.3+, PostgreSQL. Sanctum (tokens por dispositivo). Scheduler/colas. Filament opcional (solo owner).
- CI: GitHub Actions. Pruebas: JUnit/Turbine/Compose (Android), Pest (Laravel). Calidad: ktlint/detekt, Pint/Larastan.

## Estructura
- `android/` app Android (Gradle Kotlin DSL).
- `backend/` API Laravel.
- `.github/workflows/` CI/release.
- `docs/` decisiones y OpenAPI (`DECISIONS.md`, `openapi.yaml`).
- `prompt/` prompt fuente (no modificar salvo pedido).

## Reglas de trabajo
- Trabajar por fases (Fase 0 a 7 del prompt). Cada fase debe compilar y pasar pruebas antes de seguir.
- Commits pequeños con Conventional Commits (`feat:`, `fix:`, `test:`, `chore:`, `docs:`).
- Nunca guardar secretos en el repo: usar `.env` / `.env.example` y GitHub Secrets.
- No inventar datos reales. Seeders/datos de ejemplo ficticios.
- Si una decisión no está cubierta, elegir la opción más simple, anotarla en `docs/DECISIONS.md` y continuar.
- No afirmar que algo funciona si no se ejecutó/verificó.

## Reglas de negocio clave
- Roles: `owner` (único, administra dispositivos) y `user`. La autorización real se aplica en backend (Policies/middleware `role:owner`).
- Offline-first: Room es fuente de verdad; sync con `updated_at` más reciente; UUID cliente en entidades sincronizables; soft delete.
- Monedas: USD, EUR, Bs. Tasas desde backend (`ve.dolarapi.com` consultada por servidor). Usar `promedio`; `compra/venta` pueden ser null. Guardar `rate_used` en movimientos/pagos.
- Dinero: `BigDecimal` (Android) y `decimal` (PHP), nunca float/double. Redondeo 2 decimales `HALF_UP`. Formato es-VE.
- Dispositivos: UUID aleatorio generado en app (cifrado); primer dispositivo owner `active`, demás `pending` hasta aprobación; límite por defecto 3 por cuenta. Bloqueo revoca tokens y API responde 403 `device_blocked`.
- Actualizaciones: releases GitHub `vX.Y.Z`, APK firmado + SHA-256, backend `app_config`; flavors `github` (auto-update) y `play` (sin auto-update).

## Al terminar cada fase
- Resumir (máx 10 líneas): qué se hizo, cómo ejecutar/probar, qué quedó pendiente.
- Listar supuestos en `docs/DECISIONS.md`.
- Indicar lo no verificado.
