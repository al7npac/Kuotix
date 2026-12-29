# Kuotix - Reglas para agentes

## Resumen
- Proyecto: **Kuotix** (app de finanzas personales, solo Android) + backend Supabase. Monorepo en esta carpeta.
- Idioma: UI/textos en **es-VE**. Código, rutas API, nombres técnicos y commits en **inglés**.
- No avanzar de fase hasta que la fase actual compile y pase sus pruebas. Detenerse al final de cada fase para revisión.

## Stack
- Android: Kotlin, Jetpack Compose + Material 3, minSdk 26, targetSdk última estable. MVVM + Hilt + Navigation Compose + Coroutines/Flow. Online-only: `OnlineRepository` (REST directo a Supabase) + DataStore + WorkManager (recordatorios). Retrofit + OkHttp + kotlinx.serialization. BiometricPrompt + Android Keystore/EncryptedSharedPreferences.
- Backend: Supabase (GoTrue Auth + PostgreSQL + RLS + RPC PL/pgSQL + `pg_net`/`pg_cron`). Publishable key en la app; secret key solo en CI/secretos.
- CI: GitHub Actions (build/release, keep-alive de Supabase). Pruebas: JUnit/Turbine/Compose (Android). Calidad: ktlint/detekt.

## Estructura
- `android/` app Android (Gradle Kotlin DSL).
- `supabase/migrations/` esquema, RLS, RPCs y trabajos programados.
- `backend/` código Laravel legacy (referencia histórica; no usado por la app ni por CI).
- `.github/workflows/` CI/release.
- `docs/` decisiones y OpenAPI (`DECISIONS.md`, `openapi.yaml`).
- `prompt/` prompt fuente (no modificar salvo pedido).

## Reglas de trabajo
- Trabajar por fases (Fase 0 a 7 del prompt). Cada fase debe compilar y pasar pruebas antes de seguir.
- Commits pequeños con Conventional Commits (`feat:`, `fix:`, `test:`, `chore:`, `docs:`).
- Nunca guardar secretos en el repo: usar `android/local.properties` (gitignored) y GitHub Secrets/Variables.
- No inventar datos reales. Seeders/datos de ejemplo ficticios.
- Si una decisión no está cubierta, elegir la opción más simple, anotarla en `docs/DECISIONS.md` y continuar.
- No afirmar que algo funciona si no se ejecutó/verificó.

## Reglas de negocio clave
- Roles: `owner` (único, administra dispositivos) y `user`. La autorización real se aplica en Supabase (RLS + RPCs con `is_owner()`).
- Online-only: escrituras inmediatas a Supabase sin Room ni botones de sincronización; `DashboardDto` (`rpc/get_dashboard`) es la fuente de verdad; la BD conserva `updated_at`/soft delete y UUID cliente por compatibilidad.
- Monedas: USD, EUR, Bs. Tasas desde `ve.dolarapi.com` escritas por la app en Supabase vía `rpc/upsert_rates_from_dolarapi` (sin edición manual; el cron `kuotix-rates-refresh` también las refrezca vía `pg_net`). Usar `promedio`; `compra/venta` pueden ser null. Guardar `rate_used` en movimientos/pagos.
- Dinero: `BigDecimal` (Android) y `numeric` (PostgreSQL), nunca float/double. Redondeo 2 decimales `HALF_UP`. Formato es-VE.
- Dispositivos: UUID aleatorio generado en app (cifrado); primer dispositivo owner `active`, demás `pending` hasta aprobación; límite por defecto 3 por cuenta. Bloqueo hace que las RPCs respondan `device_blocked_or_inactive` y la app marca el dispositivo bloqueado.
- Actualizaciones: releases GitHub `vX.Y.Z`, APK firmado + SHA-256, `app_configs` (webhook HMAC); flavors `github` (auto-update) y `play` (sin auto-update). Aviso en flujo (`UpdateAccordionStrip`) bajo el header, sin diálogo/toast/overlay; progreso integrado y «Reabrir aviso» en Configuración.

## Al terminar cada fase
- Resumir (máx 10 líneas): qué se hizo, cómo ejecutar/probar, qué quedó pendiente.
- Listar supuestos en `docs/DECISIONS.md`.
- Indicar lo no verificado.
