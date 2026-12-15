# Decisions (Kuotix)

Registro de decisiones y supuestos. Si una decisión no estaba cubierta por el prompt, se eligió la opción más simple.

## Fase 0 - Base (2026-12-14)

### Confirmadas por usuario
- Raíz del monorepo: `C:\Users\Alan\Documents\Program FULL\Kuotix` (se mantiene `prompt/`).
- Nombre del proyecto/app: `Kuotix`.
- Repo enlazado con GitHub Desktop (se inicializó `.git` local si faltaba).
- Herramientas: usar lo instalado; backend local con Docker.
- Versiones: últimas estables al momento de implementación (verificar compatibilidad).
- Despliegue: solo local por ahora.
- Dispositivos: primer dispositivo del owner `active`; los demás `pending` hasta aprobación; límite por defecto 3 por cuenta.
- Moneda base inicial: `USD` (cambiable en Ajustes). Formato es-VE, 2 decimales.
- Actualizaciones: planificado flavor `github`/`play` desde el inicio; auto-update se implementa en Fase 6.

### Supuestos iniciales (del prompt)
- La tasa de interés es anual por defecto y se puede cambiar por préstamo.
- Los pagos son por cuota completa; pagos parciales quedan para una versión futura.
- Los dispositivos nuevos de usuarios normales requieren aprobación del dueño.
- La moneda base inicial es USD y se puede cambiar en Ajustes.

### Decisiones técnicas Fase 0
- Android `applicationId` / namespace: `com.kuotix.app` (nombre app: Kuotix).
- Backend: Laravel en `backend/` con namespace estándar `App\`; URL local por Docker `http://localhost:8080`.
- Versión inicial: `versionName=1.0.0`, `versionCode=10000` (`MAJOR*10000 + MINOR*100 + PATCH`).
- Base de datos local: PostgreSQL 16 (Docker). Credenciales de desarrollo solo en `.env`/`.env.example`.
- Owner seed ficticio: `owner@kuotix.local` (rol owner). Usuario seed: `user@kuotix.local`. Passwords de dev solo en `.env.example`.
- Símbolos de moneda (UI): `US$` (USD), `€` (EUR), `Bs.` (VES/Bs) con formato numérico es-VE.
- Keystore de release: se generará localmente fuera del repo; no se commitea. Secrets en GitHub Actions.
- `gh` instalado pero puede no estar en PATH en algunas terminales; usar ruta completa si hace falta.
- PHP/Composer no instalados en host; se usarán vía Docker para backend.

### Pendientes / por confirmar
- URL remota GitHub (owner/repo) para workflows de release/webhook.
- Confirmación final de `applicationId` y símbolos de moneda.
- Definición exacta de comportamiento de mora (cargo único al pasar a `late`) se detallará en Fase 4.

## Fase 4 (en progreso)
- Pagos de deudas: solo pago por cuota completa en esta fase (parciales quedan para futuro), como indica el prompt.
- Mora: se marca late al detectar vencimiento y se aplica el porcentaje de mora una sola vez por cuota (al detectarla vencida).
- Cálculo de cuota fija: se usa amortización tipo francés; para coincidir con el ejemplo obligatorio (2200 USD, 18% anual, 12 meses => 201,69 USD) se redondea la cuota base a 2 decimales con FLOOR y se ajusta la última cuota para cerrar saldo en 0,00.
- Base de tasa soportada por préstamo: nnual y monthly (por defecto anual). Periodicidad: mensual/quincenal/semanal.