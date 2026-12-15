# Prompt para opencode: app de finanzas (Kotlin + Laravel)

Dec 14, 2026 @Alan Aguilera

## 1. Rol y objetivo

Construye desde cero una app de finanzas personales solo para Android: app nativa en Kotlin y backend en Laravel. Actúa como ingeniero senior full-stack (Android y PHP): decide con criterio, pero respeta este documento. El nombre del proyecto es provisional: `Finanzas`.

**Qué debe hacer la app**

- Registrar ingresos y gastos en varias monedas (USD, EUR y Bs.), con tasas oficiales actualizadas desde internet.
- Funcionar sin conexión: cada persona lleva sus datos en su teléfono y sincroniza cuando hay internet.
- Gestionar deudas y préstamos con cuotas, porcentaje de interés, vencimientos y mora.
- Registrar y contar los dispositivos que usan la app; el dueño puede aprobar o bloquear dispositivos.
- Avisar con una ventana flotante cuando haya una versión nueva publicada en GitHub.

**Roles**

- `owner` (dueño): una sola persona. Es la única con acceso a la administración de dispositivos.
- `user`: usuario normal. No ve ni puede llamar nada de administración.

**Fuera de alcance:** iOS, versión web para usuarios, conexión con bancos y pagos reales.

**Idioma:** interfaz y textos en español (es-VE). Nombres de código, rutas de la API y mensajes de commit en inglés.

## 2. Stack, estructura y reglas de trabajo

Usa un monorepo con dos proyectos y las versiones estables más recientes de cada herramienta; verifica la compatibilidad antes de fijarlas.

| Capa | Tecnología |
| --- | --- |
| App Android | Kotlin, Jetpack Compose con Material 3, minSdk 26, targetSdk la última estable |
| Arquitectura Android | MVVM, Hilt, Navigation Compose, Coroutines y Flow |
| Datos en el teléfono | Room (fuente de verdad), DataStore, WorkManager |
| Red en Android | Retrofit, OkHttp y kotlinx.serialization |
| Seguridad en Android | BiometricPrompt, Android Keystore, EncryptedSharedPreferences |
| Backend | Laravel (última estable), PHP 8.3 o superior, PostgreSQL |
| Autenticación | Laravel Sanctum con tokens por dispositivo |
| Tareas del servidor | Scheduler y colas de Laravel |
| Panel del dueño (opcional) | Filament |
| Pruebas | JUnit, Turbine y Compose tests (Android); Pest (Laravel) |
| CI y releases | GitHub Actions |
| Desarrollo local | Docker Compose para el backend |

**Estructura del repositorio**

```text
finanzas/
├── android/              # proyecto Gradle (Kotlin DSL)
│   └── app/src/main/java/.../
│       ├── core/         # red, base de datos, seguridad, diseño
│       ├── data/         # repositorios, DAOs, DTOs, sync
│       ├── domain/       # modelos y casos de uso (cálculo de cuotas, conversión)
│       └── feature/      # home, currencies, debts, settings, admin, update
├── backend/              # proyecto Laravel
├── .github/workflows/    # android-release.yml, backend-ci.yml
├── docs/                 # DECISIONS.md, API (OpenAPI)
└── AGENTS.md             # reglas del proyecto para el agente
```

**Reglas de trabajo**

- Trabaja por fases (sección 10). Cada fase debe compilar y pasar sus pruebas antes de pasar a la siguiente.
- Haz commits pequeños con Conventional Commits (`feat:`, `fix:`, `test:`).
- Nunca guardes secretos en el repositorio: usa `.env` (con `.env.example`) y secretos de GitHub Actions.
- No inventes datos reales. Los datos de ejemplo van en seeders y son ficticios.
- Si una decisión de negocio no está cubierta aquí, elige la opción más simple, anótala en `docs/DECISIONS.md` y continúa.

## 3. Backend Laravel

El backend expone una API JSON, guarda usuarios, dispositivos, tasas y los datos sincronizados, y es la única autoridad sobre roles y bloqueos.

**Tablas principales**

| Tabla | Campos clave |
| --- | --- |
| `users` | name, email, password, `role` (`owner` o `user`) |
| `devices` | user\_id, device\_uuid, name, model, android\_version, app\_version, `status` (`pending`, `active`, `blocked`), first\_seen\_at, last\_seen\_at, blocked\_at, blocked\_reason |
| `exchange_rates` | currency, source, buy (nullable), sell (nullable), average, source\_updated\_at, fetched\_at |
| `categories` | user\_id, name, kind |
| `transactions` | user\_id, uuid (generado en el cliente), type, amount, currency, rate\_used, category\_id, note, occurred\_at, updated\_at, deleted\_at |
| `debts` | user\_id, uuid, direction (`owed_by_me` o `owed_to_me`), counterparty, principal, currency, interest\_rate, rate\_period (`annual` o `monthly`), interest\_type, installments\_count, frequency, start\_date, late\_fee\_rate, status |
| `installments` | debt\_id, number, due\_date, amount, principal\_part, interest\_part, status (`pending`, `paid`, `late`), paid\_at, paid\_amount, paid\_currency, rate\_used, late\_fee\_applied |
| `app_config` | latest\_version\_name, latest\_version\_code, min\_version\_code, release\_url, apk\_url, apk\_sha256, notes |

Los montos se guardan como enteros en unidades menores o como `decimal`, nunca como `float`. Las tablas sincronizables usan `uuid` del cliente, `updated_at` y borrado lógico.

**Endpoints**

| Método y ruta | Acceso | Función |
| --- | --- | --- |
| `POST /api/auth/register`, `/login`, `/logout` | público / autenticado | Sesión; el token queda ligado a un dispositivo |
| `GET /api/rates` | autenticado | Últimas tasas guardadas |
| `POST /api/sync/push`, `GET /api/sync/pull?since=` | autenticado | Sincronización de movimientos, deudas y cuotas (gana el `updated_at` más reciente) |
| `POST /api/devices/register`, `/heartbeat` | autenticado | Alta y señal de vida del dispositivo |
| `GET /api/app/version` | autenticado | Versión más reciente, versión mínima, notas, URL y SHA-256 del APK |
| `GET /api/admin/devices`, `/stats` | solo `owner` | Lista y conteo de dispositivos |
| `POST /api/admin/devices/{id}/approve`, `/block`, `/unblock` | solo `owner` | Gestión de dispositivos |

**Reglas del servidor**

- Valida el rol siempre en el servidor con Policies o un middleware `role:owner`. Un `user` que llame a `/api/admin/*` recibe 403.
- Un middleware `EnsureDeviceIsActive` rechaza con 403 y el código `device_blocked` a cualquier dispositivo bloqueado. Al bloquear, revoca los tokens de ese dispositivo.
- Usa FormRequests para validar, limita los intentos de login y devuelve errores JSON con un campo `code` estable.
- Programa en el Scheduler: `rates:fetch` cada 30 minutos, `installments:mark-late` cada día y `installments:remind` cada día.
- Incluye migraciones, factories, seeders con datos ficticios y un `.env.example` completo.

## 4. App Android

La app es offline-first: Room es la fuente de verdad, la interfaz observa `Flow` desde Room y un `SyncWorker` (WorkManager, periódico y bajo demanda) envía y recibe cambios. Cada fila local lleva `uuid`, `updated_at` y una marca de cambio pendiente.

**Pantallas**

| Pantalla | Contenido |
| --- | --- |
| Inicio | Balance total con selector USD, EUR y Bs.; tasas del día; aviso de próxima cuota; ingresos y gastos del mes; movimientos recientes; estado de sincronización |
| Movimientos | Lista completa, filtros, crear y editar con moneda y categoría |
| Monedas y tasas | Tasas USD y EUR con fecha de actualización, convertidor, moneda base y aviso de funcionamiento sin conexión |
| Deudas y préstamos | Total por pagar, próxima cuota, pestañas Debo y Me deben, tarjetas con progreso, estado y mora |
| Detalle del préstamo | Monto, tasa, interés total, total a pagar, progreso, tabla de cuotas y botón para registrar el pago |
| Ajustes | Cuenta y rol, moneda base, notificaciones, PIN y huella, versión instalada, y la sección Administración solo si el rol es `owner` |
| Dispositivos (solo dueño) | Contadores, límite por cuenta, lista con estado y acciones aprobar, bloquear, revocar |
| Diálogo de actualización | Ventana flotante global, ver sección 8 |
| Login, registro y dispositivo bloqueado | Acceso y mensaje cuando el servidor rechaza el dispositivo |

La barra inferior tiene cuatro pestañas: Inicio, Monedas, Deudas y Ajustes. Dispositivos se abre desde Ajustes y no aparece en la barra.

**Diseño**

- Material 3 con estos colores base: fondo `#F4F3EE`, texto `#15211C`, acento `#0E6F55`, acento suave `#DDF0E8`, error `#B3261E`, aviso `#8A4B00` sobre `#FBEBD0`.
- Tipografía Inter. Objetivos táctiles de al menos 48 dp y contraste de texto de al menos 4.5:1.
- Usa cifras tabulares para los montos. Muestra los números con formato es-VE (por ejemplo `1.014,04`).
- Cada pantalla debe tener estados de carga, vacío, error y sin conexión.
- Si te adjunto capturas del boceto, replica su jerarquía y sus textos.

**Seguridad en el teléfono**

- Guarda el token en Android Keystore o EncryptedSharedPreferences.
- Pide PIN o huella al abrir la app y activa `FLAG_SECURE` para ocultar el contenido en la vista de apps recientes.
- Usa solo HTTPS (`networkSecurityConfig`) y desactiva `allowBackup`.

## 5. Monedas y tasas

Las tasas vienen de `https://ve.dolarapi.com/v1/cotizaciones`. El servidor las consulta y las guarda; la app solo consulta tu backend. Esa API devuelve un arreglo JSON con los campos `moneda`, `fuente`, `nombre`, `compra`, `venta`, `promedio` y `fechaActualizacion`. Ejemplo real consultado el 14 dic 2026:

```json
[
  {"moneda": "USD", "fuente": "oficial", "nombre": "Dólar", "compra": null, "venta": null,
   "promedio": 939.3233, "fechaActualizacion": "2026-12-11T00:00:00-04:00"},
  {"moneda": "EUR", "fuente": "oficial", "nombre": "Euro", "compra": null, "venta": null,
   "promedio": 1014.03707528, "fechaActualizacion": "2026-12-11T00:00:00-04:00"}
]
```

**Reglas**

- `compra` y `venta` pueden venir en `null`: usa `promedio` como tasa y trata esos campos como opcionales.
- La tasa significa bolívares por 1 unidad de la moneda. Muestra siempre la fecha `fechaActualizacion`, porque la tasa puede tener varios días.
- El comando `rates:fetch` usa timeout, reintentos y caché. Si la API falla, conserva la última tasa y no borra nada.
- No asumas solo dos monedas ni una sola fuente: el modelo acepta más monedas y fuentes (`fuente`) y guarda un historial de tasas.
- Sin internet, la app usa la última tasa guardada en Room y lo indica en pantalla.
- Todos los cálculos usan `BigDecimal` en Android y decimales en PHP. Nunca `Double` ni `float`. Redondeo a 2 decimales con `HALF_UP`.
- Cada movimiento y cada pago de cuota guarda la moneda original y la tasa usada (`rate_used`), para que el historial no cambie cuando cambie la tasa.
- Convierte entre dos monedas extranjeras pasando por bolívares: `monto × tasa_origen ÷ tasa_destino`.

**Prueba obligatoria:** con las tasas del ejemplo, 100 USD equivalen a Bs. 93.932,33 y a 92,63 EUR.

## 6. Deudas, préstamos y cuotas

Cada deuda o préstamo genera su tabla de cuotas al crearse. La tabla se guarda como filas para poder marcar pagos y detectar atrasos.

**Datos por préstamo:** dirección (`owed_by_me` o `owed_to_me`), persona o entidad, monto, moneda, porcentaje de interés, base de la tasa (`annual` o `monthly`), tipo de interés, número de cuotas, periodicidad (mensual, quincenal o semanal), fecha de inicio, porcentaje de mora y notas.

**Tipos de interés**

| Tipo | Cálculo |
| --- | --- |
| Cuota fija sobre saldo (por defecto) | Sistema francés, fórmula de abajo |
| Interés simple | Interés total = monto × tasa × tiempo; cuota = (monto + interés total) ÷ número de cuotas |
| Sin interés | Cuota = monto ÷ número de cuotas |

Para cuota fija, con `P` el monto, `n` el número de cuotas y `r` la tasa por periodo (tasa anual ÷ 12 si las cuotas son mensuales):

```latex
C = \frac{P \cdot r}{1 - (1 + r)^{-n}}
```

En cada cuota, el interés es `saldo anterior × r` y el capital es `C − interés`. Ajusta el redondeo en la última cuota para que el saldo final sea exactamente 0.

**Prueba obligatoria:** monto 2.200 USD, 18 % anual, 12 cuotas mensuales dan una cuota de 201,69 USD, un total a pagar de 2.420,28 USD y un interés total de 220,28 USD.

**Mora, estados y avisos**

- Una cuota vencida y sin pagar pasa a `late` y recibe una vez el porcentaje de mora configurado sobre el monto de la cuota.
- La app muestra por deuda: cuota actual de N, tasa, restante por pagar, progreso y estado (al día, vence en N días, atrasada).
- Avisos locales de cuotas: 3 días antes y el día del vencimiento.
- Al registrar un pago, guarda monto, moneda, fecha y tasa usada. Si se paga en otra moneda, convierte con la tasa del día.
- Pestañas Debo y Me deben, con el total por pagar y la próxima cuota arriba.

Por defecto la tasa se interpreta como anual y los pagos son por cuota completa. Ambas cosas se pueden cambiar por préstamo; anota en `docs/DECISIONS.md` cómo quedó.

## 7. Dispositivos y bloqueo (solo dueño)

El servidor sabe cuántos dispositivos usan la app y puede bloquear los no autorizados. Solo el dueño gestiona esto.

**Registro**

- En el primer inicio, la app genera un `device_uuid` aleatorio y lo guarda cifrado. No uses identificadores de hardware ni el IMEI.
- Llama a `POST /api/devices/register` con modelo, versión de Android y versión de la app.
- El primer dispositivo del dueño queda `active`. Los demás quedan `pending` hasta que el dueño los apruebe.
- Límite de dispositivos por cuenta configurable, con 3 por defecto. Si se supera, el nuevo queda `pending` y se avisa al dueño.

**Conteo y actividad**

- La app envía `heartbeat` al abrirse y en cada sincronización, y el servidor actualiza `last_seen_at`.
- «Activo ahora» significa visto en los últimos 5 minutos. «En uso» significa visto en los últimos 30 días.
- `GET /api/admin/stats` devuelve el total, los activos, pendientes y bloqueados.

**Bloqueo**

- Al bloquear, el servidor cambia el estado a `blocked`, guarda la razón y revoca todos los tokens de ese dispositivo.
- Cualquier petición posterior recibe 403 con el código `device_blocked`. La app cierra sesión y muestra la pantalla «Dispositivo bloqueado». No borra datos locales sin confirmación del usuario.
- El dueño puede aprobar, bloquear y desbloquear desde Ajustes, Administración, Dispositivos.

**Acceso solo para el dueño**

- Ocultar la sección en la app es solo cosmético. La protección real está en el servidor: Policy o middleware `role:owner` en todas las rutas `/api/admin/*`.
- Pruebas obligatorias: un `user` recibe 403 en cada ruta de administración; un `owner` recibe 200; un dispositivo bloqueado recibe `device_blocked`.
- Opcional: un panel web con Filament, también restringido al `owner`.

## 8. Actualizaciones con GitHub y ventana flotante

Cuando se publica un release en GitHub, la app muestra una ventana flotante que invita a actualizar. No existe una pantalla ni una pestaña de actualizaciones: la versión instalada solo se muestra como texto en Ajustes.

**Flujo de publicación**

1. Se publica un release con una etiqueta `vX.Y.Z` (por ejemplo `v1.5.0`).
2. GitHub Actions compila el APK `release` firmado con un keystore guardado en secretos, calcula su SHA-256 y adjunta `app-release.apk` y `app-release.apk.sha256` al release.
3. El mismo workflow avisa al backend con un webhook firmado para actualizar `app_config` (versión, notas, URL y SHA-256).
4. `versionName` es la etiqueta sin la `v`, y `versionCode` se calcula como `MAJOR*10000 + MINOR*100 + PATCH`.

**Comportamiento en la app**

1. Al abrir la app y al volver a primer plano (como máximo una vez cada 6 horas) llama a `GET /api/app/version`. El backend consulta GitHub con un token de solo lectura y lo cachea. Ese token nunca va dentro de la app.
2. Si `latest_version_code` es mayor que el instalado, muestra un diálogo global de Compose sobre cualquier pantalla, con la versión, las primeras líneas de las notas, «Actualizar ahora» y «Más tarde».
3. «Más tarde» silencia el aviso 12 horas.
4. Si la versión instalada es menor que `min_version_code`, el diálogo no se puede cerrar y no ofrece «Más tarde».
5. «Actualizar ahora» descarga el APK, verifica el SHA-256 contra el publicado y lo instala con `PackageInstaller`. Si falta el permiso para instalar apps desconocidas, explica al usuario cómo activarlo para esta app.
6. Muestra el progreso de descarga dentro del mismo diálogo y maneja errores de red y de verificación.

**Detalles importantes**

- Android solo acepta la actualización si el APK está firmado con la misma clave que la app instalada. Guarda el keystore con respaldo fuera del repositorio.
- Define dos product flavors: `github` (con auto-actualización) y `play` (sin ella), porque Google Play no permite que una app se actualice por fuera de Play.
- Opcional en una fase posterior: notificación push con FCM cuando salga una versión.

## 9. Seguridad, pruebas y calidad

Los datos son financieros y sensibles: trata la seguridad como requisito, no como mejora.

**Seguridad**

- Todo el tráfico va por HTTPS. Pinning de certificados es opcional.
- Contraseñas con el hash por defecto de Laravel (bcrypt o argon2). Tokens de Sanctum con expiración y ligados al dispositivo.
- CORS cerrado, límites de intentos en login y registro, y validación estricta de todas las entradas.
- No registres montos, deudas ni datos personales en logs del servidor ni de la app.
- Los secretos (keystore, token de GitHub, claves) viven solo en `.env` y en secretos de GitHub Actions.
- Mejora opcional: cifrar la base de datos local con SQLCipher.

**Pruebas obligatorias**

| Área | Qué probar |
| --- | --- |
| Android, unitarias | Cálculo de cuotas (los tres tipos de interés), conversión de monedas, formato es-VE, lógica de mora |
| Android, datos | DAOs de Room y cola de cambios pendientes del sync |
| Android, interfaz | ViewModels (con Turbine) y pantallas clave en Compose: Inicio, Deudas, diálogo de actualización, sección Administración oculta para `user` |
| Laravel, API | Autenticación, roles (403 para `user`), bloqueo de dispositivos, sync con conflictos, `rates:fetch` con la API caída |
| Laravel, cálculo | Mismo ejemplo de préstamo de la sección 6 con el mismo resultado |

**Calidad y CI**

- Android: `ktlint` y `detekt`. Laravel: Laravel Pint y Larastan.
- `backend-ci.yml` ejecuta lint y pruebas en cada pull request. `android-release.yml` compila y publica el APK en cada release.
- Documenta la API con OpenAPI en `docs/` y mantén un `README` con cómo levantar todo en local.

## 10. Plan por fases y forma de trabajar

Empieza por la Fase 0 y detente al terminar para que yo la revise. No avances a la siguiente fase hasta que la actual compile y pase sus pruebas.

| Fase | Entregable | Se considera lista cuando |
| --- | --- | --- |
| 0. Base | Monorepo, Docker Compose, CI, `AGENTS.md`, `docs/DECISIONS.md` | `docker compose up` levanta el backend y el proyecto Android compila vacío |
| 1. Backend núcleo | Auth con Sanctum, roles, dispositivos, bloqueo, `rates:fetch`, `/api/rates`, `/api/app/version` | Las pruebas Pest de roles, bloqueo y tasas pasan |
| 2. Android base | Tema, navegación, Room, login, registro de dispositivo, Inicio y Monedas | La app muestra tasas reales y funciona sin internet con la última tasa |
| 3. Movimientos y sync | Movimientos en varias monedas y sincronización offline-first | Un cambio hecho sin conexión aparece en el servidor al reconectar |
| 4. Deudas y préstamos | Cálculo de cuotas, pantallas de Deudas y detalle, mora y avisos locales | Los ejemplos de la sección 6 dan exactamente los resultados indicados |
| 5. Administración | Ajustes, sección Administración solo para `owner`, pantalla Dispositivos y pantalla de bloqueado | Un `user` recibe 403 y no ve la sección; un dispositivo bloqueado queda fuera |
| 6. Actualizaciones | Workflow de release, webhook, diálogo flotante y flavors `github` y `play` | Un release de prueba hace aparecer el diálogo y la instalación verifica el SHA-256 |
| 7. Pulido | Estados vacíos y de error, accesibilidad, seguridad, documentación | Lint y pruebas pasan en CI y el README permite repetir todo desde cero |

**Al terminar cada fase**

- Resume en máximo 10 líneas qué hiciste, cómo ejecutarlo y probarlo, y qué quedó pendiente.
- Lista los supuestos que tomaste y escríbelos en `docs/DECISIONS.md`.
- Indica cualquier cosa que no pudiste verificar; no digas que algo funciona si no lo ejecutaste.

**Supuestos iniciales que debes documentar**

- La tasa de interés es anual por defecto y se puede cambiar por préstamo.
- Los pagos son por cuota completa; los pagos parciales quedan para una versión futura.
- Los dispositivos nuevos de usuarios normales requieren aprobación del dueño.
- La moneda base inicial es USD y se puede cambiar en Ajustes.

**Primer paso:** lee este documento completo, crea `AGENTS.md` con un resumen de las reglas y escribe el plan detallado de la Fase 0 antes de generar código.
