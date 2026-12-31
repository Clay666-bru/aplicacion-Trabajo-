# Taller Arechigas: app de servicio técnico

App Android para **Taller Eléctrico y Refrigeración Arechigas** (Mazatlán, Sinaloa). Controla órdenes de trabajo, clientes, agenda a domicilio, mantenimiento preventivo, inventario, cotizaciones y cobros. Es sólo para el personal del taller: se entra con el PIN del taller.

- **Lenguaje:** Kotlin, vistas XML con ViewBinding y Material 3.
- **Datos:** Firebase Realtime Database, usada por su API REST (sin SDK de Firebase), con Firebase Authentication y reglas cerradas.
- **Sin conexión:** todo se guarda primero en el teléfono y se sube solo cuando regresa la señal.
- **Recursos:** todo está separado en `res` (textos, colores, medidas, listas, imágenes e iconos).

**⬇️ Descargar la app:** [versión más reciente](https://github.com/Clay666-bru/aplicacion-Trabajo-/releases/latest). Sólo abre con el PIN del taller. Los teléfonos que sigan con la versión 1.0 ya no sincronizan y hay que actualizarlos.

| Primera vez en el teléfono | PIN de cada día | Inicio |
|---|---|---|
| ![Primera entrada](docs/capturas/01-primera-entrada.jpg) | ![PIN](docs/capturas/02-pin.jpg) | ![Inicio](docs/capturas/03-inicio.jpg) |

| Mantenimiento preventivo | Programar mantenimiento | Recordatorio diario |
|---|---|---|
| ![Mantenimientos](docs/capturas/04-mantenimiento.jpg) | ![Formulario](docs/capturas/05-programar-mantenimiento.jpg) | ![Notificación](docs/capturas/06-recordatorio.jpg) |

---

## Funciones

### Navegación
- **Barra de abajo** siempre a la vista: Inicio, Órdenes, Agenda, Clientes y Más.
- **Inicio** muestra botones grandes para lo de diario (Recibir equipo, Agendar cita, Cobrar, Mantenimiento), los pendientes con su número y las citas de hoy.
- **Más** reúne mantenimiento, cotizaciones, cobros, inventario y seguridad.

### Órdenes de trabajo
- **Alta de orden:** cliente, tipo de aparato, marca, modelo, número de serie, falla reportada y ubicación (taller o domicilio). El folio se genera solo (`TA-aaMMdd-NNNN`).
- **Fotos opcionales al crear la orden:** desde la cámara o la galería. Se guardan en Firebase como JPEG reducido (máx. 1024 px).
- **Estados con historial:** Recibido → Diagnóstico → Esperando refacción → En reparación → Listo para entrega → Entregado.
- **Botón "Siguiente paso"** en la orden: avanza el estado con un toque.
- **Alta rápida:** al crear una orden sólo se ve lo indispensable; modelo, serie, estado y garantía están en "Más datos (opcional)".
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
- Inicio muestra cuántos mantenimientos hay por atender.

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

### Modo sin conexión
- Cada cambio se guarda en el teléfono y queda en una cola.
- WorkManager lo sube a Firebase en cuanto hay internet.
- Inicio avisa cuando hay cambios pendientes o cuando Firebase niega el permiso.
- Si Firebase no acepta un cambio, se aparta sin detener a los demás y se puede reintentar desde **Más**.

---

## Seguridad

### En la base de datos
- **Nadie entra sin cuenta.** Firebase rechaza cualquier lectura o escritura sin sesión de Firebase Authentication.
- **El PIN es la llave.** Hay una sola cuenta del taller y su contraseña es el PIN. Lo comprueba Firebase, no la app, y Firebase frena a quien prueba muchos PIN seguidos.
- **Lista de acceso.** Además del PIN correcto, la cuenta debe estar en `/taller/tecnicos/{uid}`. Esa lista sólo se cambia desde la consola de Firebase.
- **Sin borrados masivos.** Se escribe registro por registro: no se puede borrar una colección completa de un golpe.
- **Validación.** Se rechazan registros incompletos, textos enormes, pagos negativos y fotos de más de 3 MB.

### En la app
- **Un solo PIN** de 6 a 12 números para todo el taller, sin correo ni contraseña. También se puede abrir con huella digital.
- **La primera vez en cada teléfono necesita internet.** Después el PIN también funciona sin señal.
- **Cambiar el PIN** (en **Más**) lo cambia para todos: los demás teléfonos piden el nuevo. No acepta fechas ni números seguidos o repetidos.
- **Se bloquea sola** al reiniciarse o tras 3 minutos fuera, sin perder lo que se estaba escribiendo.
- **5 PIN incorrectos** obligan a comprobarlo otra vez en Firebase, con internet.
- **Datos cifrados en el teléfono** (AES-256-GCM, llave protegida por el Android Keystore).
- **Sin respaldos en la nube** de Google ni copia al cambiar de teléfono.
- **Sin capturas de pantalla** ni vista previa en aplicaciones recientes.
- **Sólo HTTPS** y sólo certificados del sistema.
- **Cerrar sesión** borra del teléfono todos los datos del taller.

> Lo que no cubre: quien tenga el PIN puede ver y editar todos los registros, y no queda anotado qué técnico hizo cada cambio. Si alguien deja el taller, hay que cambiar el PIN.

---

## Configuración

### 1. Datos de Firebase (no se suben al repo)

La dirección de la base va en `local.properties`:

```properties
firebase.url=https://TU-BASE-default-rtdb.firebaseio.com
```

La clave de API se toma del archivo `google-services.json`: descárgalo en **Configuración del proyecto → General → Tus apps** y guárdalo en la carpeta `app/`. También puedes escribirla en `local.properties` como `firebase.apikey=...`. Los dos archivos están en `.gitignore`. Sin estos datos la app abre, pero no deja entrar.

### 2. PIN y reglas

Haz los pasos en este orden. Si publicas las reglas antes de actualizar los teléfonos, las versiones viejas dejan de sincronizar.

1. **Authentication → Método de acceso:** habilita **Correo electrónico/contraseña**.
2. **Authentication → Usuarios:** agrega el usuario `tecnicos@ID-DEL-PROYECTO.firebaseapp.com`. Como contraseña pon el **PIN del taller**, de 6 a 12 números. Copia el **UID** que aparece. Para usar otro correo, escríbelo en `local.properties` como `firebase.cuenta=...`. En un teléfono que viene de la versión 2.0 no hace falta este paso: la app pide crear el PIN y muestra el código.
3. **Realtime Database → Datos:** dentro de `taller` crea `tecnicos` y agrega un renglón: la clave es el UID y el valor es el nombre con el que saluda la app.
4. Compila e instala la app en todos los teléfonos y comprueba que se puede entrar.
5. **Realtime Database → Reglas:** publica [`database.rules.json`](database.rules.json).
6. Revisa que en `tecnicos` sólo esté la cuenta del taller y borra `taller/config` (PIN compartido de la versión 1).

**Dar de baja a un técnico:** cambia el PIN en **Más → Cambiar el PIN del taller**. Su teléfono deja de sincronizar en una hora como máximo y pide el PIN nuevo.

**No borres la cuenta `tecnicos@…` en Authentication:** ahí vive el PIN. Sin ella los teléfonos dejan de sincronizar.

**PIN olvidado:** si ningún teléfono lo recuerda, borra el usuario en Authentication, créalo otra vez con un PIN nuevo y actualiza el UID en `tecnicos`.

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
/taller/tecnicos/{uid}               cuenta autorizada (sólo desde la consola)
```

---

## Compilar e instalar

**Sin compilar:** descarga el APK más reciente en [Releases](https://github.com/Clay666-bru/aplicacion-Trabajo-/releases/latest) e instálalo encima de la versión anterior, sin desinstalarla.

**Compilando tú mismo:** requisitos: Android Studio reciente (AGP 9.x, Gradle 9.x), JDK 17+ y un SDK con API 37.

1. Compila el APK:

   ```powershell
   .\gradlew.bat assembleRelease
   ```

   El archivo queda en `app/build/outputs/apk/release/app-release.apk`. Usa siempre **release** en los teléfonos del taller: la versión debug permite capturas y sacar datos por cable.

2. Instálalo en un teléfono conectado (USB o depuración inalámbrica):

   ```powershell
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

   Sin computadora: manda el APK por WhatsApp (como documento) o por Drive, ábrelo en el teléfono y permite "Instalar apps de origen desconocido". Se actualiza encima y conserva lo que falte por subir.

> **Firma:** se usa la llave `debug.keystore` de la computadora donde se compila, la misma de la versión 1. Guarda una copia de `%USERPROFILE%\.android\debug.keystore`: sin ella habría que desinstalar la app para actualizarla. Para Play Store hace falta una llave propia.

**Probar sin tocar los datos reales:** la versión debug puede usar los emuladores de Firebase con `adb reverse`, pasando `-Pfirebase.url`, `-Pfirebase.identidad` y `-Pfirebase.token`.

---

## Estructura del proyecto

```
app/src/main/
├── java/com/example/tallerelectricojesusarechiga/
│   ├── TallerApp.kt                 inicia cifrado, sesión, repositorio y tareas en segundo plano
│   ├── data/
│   │   ├── model/Modelos.kt          Cliente, Orden, Cita, Mantenimiento, Refaccion, Cotizacion, Pago…
│   │   ├── remote/                   FirebaseRest (base de datos) y FirebaseAuthRest (PIN)
│   │   ├── local/AlmacenOffline.kt   copia local cifrada + cola de cambios pendientes
│   │   ├── seguridad/                Cifrado, Boveda, Sesion y Candado (PIN y huella)
│   │   ├── Repositorio.kt            punto único de acceso a los datos
│   │   └── sync/                     SyncWorker (sube pendientes) y RecordatorioWorker (aviso diario)
│   ├── ui/
│   │   ├── BaseActivity.kt           barra, márgenes, candado y navegación
│   │   ├── ListaActivity.kt          lista genérica con búsqueda y filtros
│   │   ├── SplashActivity, MainActivity (Inicio), MasActivity
│   │   ├── acceso/                   LoginActivity y PinActivity
│   │   ├── ordenes/  clientes/  agenda/  mantenimiento/
│   │   ├── inventario/  cotizaciones/  cobros/  firma/
│   │   └── acerca/
│   └── util/                         formatos, WhatsApp y mapas, imágenes, recibo PDF
└── res/
    ├── layout/          pantallas, filas y diálogos
    ├── values/          strings, colors, dimens, arrays (tareas de mantenimiento), styles, themes
    ├── drawable/        iconos vectoriales y fondos
    ├── drawable-nodpi/  fotos del taller (splash, bienvenida, encabezado, publicidad)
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
8. **Versión 1.0.** Su APK se publicó en Releases y se retiró al salir la 2.1, porque ya no sincroniza.
9. **Versión 2.0: seguridad y navegación.**
   - Cuentas de Firebase Authentication, lista de técnicos y reglas cerradas. Sustituyen al PIN compartido.
   - PIN por teléfono, huella digital, bloqueo automático y datos cifrados.
   - Se quitó el modo cliente: ya no hay portal ni opción "Soy cliente". El módulo Clientes del taller sigue igual.
   - Barra de navegación, Inicio con acciones y pendientes, botón "Siguiente paso" y alta rápida de órdenes.
10. **Versión 2.1: sólo PIN.** Se quitaron el correo y la contraseña. Se entra con un PIN único del taller, de 6 a 12 números, que Firebase comprueba. El APK está en [Releases](https://github.com/Clay666-bru/aplicacion-Trabajo-/releases/latest).

## Pendientes conocidos

- **Videos de evidencia:** necesitan Firebase Storage. Hoy solo hay fotos.
- **Avisos al cliente:** se abren en WhatsApp ya escritos, pero el técnico los envía. No hay envío automático.
- **Factura CFDI:** el recibo solo registra el RFC.
- **Permisos por puesto:** hoy todos los que tienen el PIN pueden ver y editar todo.
