# Taller Arechigas: app de servicio técnico

App Android para **Taller Eléctrico y Refrigeración Arechigas** (Mazatlán, Sinaloa). Controla órdenes de trabajo, clientes, agenda a domicilio, mantenimiento preventivo, inventario, cotizaciones y cobros. Incluye un portal para que el cliente consulte el estatus de su equipo.

- **Lenguaje:** Kotlin, vistas XML con ViewBinding y Material 3.
- **Datos:** Firebase Realtime Database, usada por su API REST (sin SDK de Firebase).
- **Sin conexión:** todo se guarda primero en el teléfono y se sube solo cuando regresa la señal.
- **Recursos:** todo está separado en `res` (textos, colores, medidas, listas, imágenes e iconos).

**⬇️ Descargar la app:** [TallerArechigas-v1.0.apk](https://github.com/Clay666-bru/aplicacion-Trabajo-/releases/latest/download/TallerArechigas-v1.0.apk) · [todas las versiones](https://github.com/Clay666-bru/aplicacion-Trabajo-/releases)

| Bienvenida | PIN de técnicos | Panel |
|---|---|---|
| ![Bienvenida](docs/capturas/01-bienvenida.jpg) | ![PIN](docs/capturas/02-pin-tecnicos.jpg) | ![Panel](docs/capturas/03-panel.jpg) |

| Mantenimiento preventivo | Programar mantenimiento | Recordatorio diario |
|---|---|---|
| ![Mantenimientos](docs/capturas/04-mantenimiento.jpg) | ![Formulario](docs/capturas/05-programar-mantenimiento.jpg) | ![Notificación](docs/capturas/06-recordatorio.jpg) |

---

## Funciones

### Órdenes de trabajo
- **Alta de orden:** cliente, tipo de aparato, marca, modelo, número de serie, falla reportada y ubicación (taller o domicilio). El folio se genera solo (`TA-aaMMdd-NNNN`).
- **Fotos opcionales al crear la orden:** desde la cámara o la galería. Se guardan en Firebase como JPEG reducido (máx. 1024 px).
- **Estados con historial:** Recibido → Diagnóstico → Esperando refacción → En reparación → Listo para entrega → Entregado.
- **Evidencias:** fotos de antes y después, notas de diagnóstico y firma digital del cliente.
- **Garantía:** se cuenta desde la entrega (90 días por defecto).
- **Aviso por WhatsApp** al cliente cuando el equipo cambia de estado o ya está listo.

### Clientes
- Historial por cliente y por aparato: reparaciones pasadas, garantías vigentes, notas técnicas y mantenimientos programados.
- Botones para llamar, mandar WhatsApp o abrir la dirección en mapas.

### Agenda y rutas
- Citas a domicilio por fecha, hora y zona de Mazatlán.
- Ruta en Google Maps con las citas pendientes de la zona.
- Mensajes de "cita confirmada" y "técnico en camino" por WhatsApp.

### Mantenimiento preventivo
- **Cualquier equipo:** minisplit, lavadora, secadora, refrigerador, boiler, estufa o el que se escriba.
- **Tareas y frecuencia sugeridas** según el equipo, editables:

  | Equipo | Frecuencia sugerida |
  |---|---|
  | Minisplit y aire de ventana | cada 4 meses (clima de Mazatlán) |
  | Lavadora y secadora | cada 6 meses |
  | Refrigerador, boiler y estufa | cada año |

- **Próximo servicio calculado solo** a partir del último servicio y la frecuencia.
- **Filtros:** Por atender, Vencidos, Próximos 30 días, Todos, Pausados, y por tipo (Minisplit, Lavadora, Secadora, Refrigerador).
- **Acciones sobre cada equipo:**
  - Recordar al cliente por WhatsApp.
  - Agendar cita (se abre la agenda con los datos ya llenos).
  - Marcar como realizado, con notas y precio: guarda el historial y programa el siguiente servicio.
  - Ver servicios anteriores, pausar o reanudar.
- **Aviso diario** (alrededor de las 8:00) con los mantenimientos vencidos o que tocan en los próximos 3 días.
- El panel muestra un aviso con los mantenimientos de esta semana.

### Inventario
- Refacciones del **taller** y de la **unidad móvil**, con stock mínimo y aviso de "por pedir".
- Mover piezas entre el taller y la unidad.

### Cotizaciones
- **Cotización rápida:** mano de obra + refacciones del inventario, con o sin IVA (16 %).
- Se manda al cliente por WhatsApp para que la apruebe.
- Al aprobarse, descuenta las piezas del inventario.

### Cobros
- Pagos en efectivo, transferencia o tarjeta.
- Recibo en PDF con el logo, listo para compartir.

### Portal del cliente
- Con su **folio** y los **últimos 4 dígitos de su teléfono**, el cliente ve el estatus y el historial de su equipo.
- También ve sus garantías y sus próximos mantenimientos.

### Modo sin conexión
- Cada cambio se guarda en el teléfono y queda en una cola.
- WorkManager lo sube a Firebase en cuanto hay internet.
- El panel avisa cuando hay cambios pendientes o cuando Firebase niega el permiso.

---

## Seguridad: PIN de técnicos

- **Qué protege:** el apartado del taller (órdenes, clientes, agenda, mantenimiento, inventario, cotizaciones y cobros). Si un cliente descarga la app, solo puede usar el portal.
- **Un solo PIN para todo el taller:** en Firebase solo se guarda su huella, SHA-256 repetido con sal, en `/taller/config/pinTecnico`. Nunca se guarda el número.
- **Se pide una vez por teléfono.** Se vuelve a pedir si alguien cambia el PIN o si se toca **Bloquear y salir**.
- **Límite de intentos:** después de 5 PIN incorrectos se bloquea un minuto.
- **Cambiar el PIN:** botón del candado 🔒 en el panel. El cambio aplica en todos los teléfonos.
- **Aviso diario:** el recordatorio de mantenimientos solo llega a teléfonos desbloqueados con el PIN.

> El PIN **no** está en este repositorio. Pídelo al encargado del taller.

> **Limitación:** el PIN protege la app, pero las reglas de Firebase siguen abiertas (`.read`/`.write: true` en `/taller`). Para proteger también la base hay que agregar Firebase Authentication y reglas por usuario.

---

## Configuración

### 1. URL de Firebase (no se sube al repo)

La dirección de la base se lee de `local.properties`, que está en `.gitignore`. Agrega esta línea:

```properties
firebase.url=https://TU-BASE-default-rtdb.firebaseio.com
```

Al compilar, Gradle la convierte en el recurso `@string/firebase_url` (`resValue` en `app/build.gradle.kts`). Sin esa línea, la app abre pero no se conecta.

El nodo raíz (`taller`) y un token opcional están en `res/values/strings.xml` (`firebase_nodo` y `firebase_auth`).

### 2. Reglas de Firebase

Copia [`database.rules.json`](database.rules.json) en **Firebase Console → Realtime Database → Reglas** y publícalas.

### 3. Estructura de datos

```
/taller/clientes/{id}
/taller/ordenes/{id}
/taller/evidencias/{ordenId}/{id}    fotos en base64
/taller/firmas/{ordenId}
/taller/citas/{id}
/taller/mantenimientos/{id}
/taller/refacciones/{id}
/taller/cotizaciones/{id}
/taller/pagos/{id}
/taller/config/pinTecnico            huella del PIN de técnicos
```

---

## Compilar e instalar

**Sin compilar:** descarga el APK más reciente en [Releases](https://github.com/Clay666-bru/aplicacion-Trabajo-/releases).

**Compilando tú mismo:** requisitos: Android Studio reciente (AGP 9.x, Gradle 9.x), JDK 17+ y un SDK con API 37.

1. Compila el APK de prueba:

   ```powershell
   .\gradlew.bat assembleDebug
   ```

   El archivo queda en `app/build/outputs/apk/debug/app-debug.apk`.

2. Instálalo en un teléfono conectado (USB o depuración inalámbrica):

   ```powershell
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   Para instalarlo sin computadora, manda el APK por WhatsApp (como documento) o por Drive, ábrelo en el teléfono y permite "Instalar apps de origen desconocido". Si ya estaba instalado, se actualiza encima y conserva los datos.

> Es un APK de prueba (debug). Para Play Store hay que generar uno firmado: **Build → Generate Signed App Bundle / APK**.

---

## Estructura del proyecto

```
app/src/main/
├── java/com/example/tallerelectricojesusarechiga/
│   ├── TallerApp.kt                 inicia el repositorio, la sincronización y el recordatorio
│   ├── data/
│   │   ├── model/Modelos.kt          Cliente, Orden, Cita, Mantenimiento, Refaccion, Cotizacion, Pago…
│   │   ├── remote/FirebaseRest.kt    GET / PUT / DELETE a la API REST de Firebase
│   │   ├── local/AlmacenOffline.kt   copia local + cola de cambios pendientes
│   │   ├── Repositorio.kt            punto único de acceso a los datos
│   │   ├── Acceso.kt                 PIN de técnicos
│   │   └── sync/                     SyncWorker (sube pendientes) y RecordatorioWorker (aviso diario)
│   ├── ui/
│   │   ├── BaseActivity.kt           barra, márgenes edge-to-edge y candado de PIN
│   │   ├── ListaActivity.kt          lista genérica con búsqueda y filtros
│   │   ├── SplashActivity, BienvenidaActivity, PinActivity, MainActivity
│   │   ├── ordenes/  clientes/  agenda/  mantenimiento/
│   │   ├── inventario/  cotizaciones/  cobros/  firma/
│   │   └── portal/  acerca/
│   └── util/                         formatos, WhatsApp y mapas, imágenes, recibo PDF
└── res/
    ├── layout/          pantallas, filas y diálogos
    ├── values/          strings, colors, dimens, arrays (tareas de mantenimiento), styles, themes
    ├── drawable/        iconos vectoriales y fondos
    ├── drawable-nodpi/  fotos del taller (splash, bienvenida, encabezado, portal, publicidad)
    ├── mipmap-*/        icono de la app (personaje del taller)
    ├── menu/  xml/
```

---

## Historial de cambios

1. **Primera versión de la app.**
   - Módulos de órdenes, estados, historial por cliente, agenda y rutas, evidencias con firma, modo sin conexión, inventario taller/unidad, cotizaciones, cobros con recibo PDF, avisos por WhatsApp y portal del cliente.
   - Las fotos del taller se usan como icono, pantalla de entrada, encabezado del panel, portal y publicidad.
2. **Reglas de Firebase.** Se agregó `database.rules.json` con permisos para el nodo `/taller` e índices por folio, cliente, estado, fecha y zona.
3. **Fotos en órdenes nuevas.** Al crear una orden se pueden agregar fotos opcionales (cámara o galería); se suben a `/taller/evidencias`.
4. **APK de prueba.** Se generó el APK debug y se instaló en un teléfono del taller.
5. **Mantenimiento preventivo.** Módulo nuevo para cualquier equipo, con:
   - Tareas y frecuencia sugeridas por equipo.
   - Cálculo del próximo servicio e historial de servicios.
   - Recordatorio y agradecimiento por WhatsApp, y cita prellenada en la agenda.
   - Aviso en el panel y notificación diaria.
   - Sección en el detalle del cliente y botón desde la orden.
   - Próximos mantenimientos en el portal del cliente.
6. **PIN de seguridad para técnicos.**
   - El apartado del taller pide un PIN compartido, guardado como huella en Firebase.
   - Límite de intentos y bloqueo manual.
   - Cambio de PIN desde el panel.
   - El recordatorio diario solo llega a teléfonos del taller.
7. **Repositorio.** La URL de Firebase se movió a `local.properties` para no publicarla. La configuración local queda fuera de git. Se agregó este README con capturas.
8. **Release v1.0.** El APK más reciente se publica en [Releases](https://github.com/Clay666-bru/aplicacion-Trabajo-/releases), no dentro del código.

## Pendientes conocidos

- **Videos de evidencia:** necesitan Firebase Storage. Hoy solo hay fotos.
- **Avisos al cliente:** se abren en WhatsApp ya escritos, pero el técnico los envía. No hay envío automático.
- **Factura CFDI:** el recibo solo registra el RFC.
- **Seguridad de la base:** agregar Firebase Authentication y reglas por usuario.
