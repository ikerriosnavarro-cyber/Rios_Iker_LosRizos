# Base de datos de la app Los Rizos

La web guardaba los datos en Supabase (PostgreSQL). La app guarda **los mismos datos** en una
base de datos **SQLite** que vive dentro del móvil: el archivo `losrizos.db`.

- La crea y la rellena la clase `bbdd/DBHelper.java` (hereda de `SQLiteOpenHelper`).
- Todas las consultas (leer, insertar, modificar y borrar) están en `bbdd/Consultas.java`.
  Las pantallas (`controladores/`) nunca escriben SQL: siempre llaman a un método de `Consultas`.
- Las filas se convierten en objetos de `modelo/` (`Usuario`, `Clase`, `Reserva`, `Dieta`…).

## 1. Cómo se crea

1. La primera vez que se abre la app, Android llama a `DBHelper.onCreate()`.
2. `crearTablas()` crea las 24 tablas, sus restricciones y sus índices.
3. `datosDeEjemplo()` mete los datos de demostración (los mismos que el `seed.ts` de la web).
4. `onConfigure()` activa las **claves foráneas**: en SQLite vienen apagadas por defecto,
   y sin esto `REFERENCES` y `ON DELETE CASCADE` no harían nada.
5. El administrador puede volver a los datos de ejemplo en **Configuración → Restablecer datos**
   (`DBHelper.reiniciar()`: borra las tablas y las vuelve a crear dentro de una transacción).

## 2. Tablas

Todas las tablas tienen `id INTEGER PRIMARY KEY AUTOINCREMENT`, salvo `sesiones` (clave: `token`)
y `configuracion` (clave: `clave`). Las fechas se guardan como texto `yyyy-MM-dd` y las horas como `HH:mm`.

### Usuarios y roles

| Tabla | Para qué sirve | Restricciones importantes |
|---|---|---|
| `usuarios` | Todas las personas que entran en la app (correo, contraseña, nombre, teléfono) | `email` UNIQUE · `rol` CHECK (admin, monitor, cliente, nutricionista) · `estado` CHECK (activo, inactivo) |
| `user_roles` | El rol de cada usuario (en la web el rol "bueno" está aquí) | FK `user_id` → usuarios, CASCADE · UNIQUE (user_id, role) |
| `clientes` | Datos extra del cliente: nacimiento y fecha de alta | FK `usuario_id` → usuarios UNIQUE, CASCADE |
| `monitores` | Especialidad, descripción y horario del monitor | FK `usuario_id` → usuarios UNIQUE, CASCADE |
| `nutricionistas` | Número de colegiado, especialidad y presentación | FK `usuario_id` UNIQUE, CASCADE · `numero_colegiado` UNIQUE |

### Centro: actividades, salas, clases y reservas

| Tabla | Para qué sirve | Restricciones importantes |
|---|---|---|
| `actividades` | Catálogo (Spinning, Yoga…): duración, plazas, nivel y foto | `duracion` 15–180 · `capacidad_maxima` 1–60 · `nivel` CHECK · `estado` CHECK |
| `salas` | Espacios del centro | `capacidad` 1–80 · `estado` CHECK |
| `clases` | El horario semanal: qué actividad, qué monitor, qué sala, qué día y a qué hora | FK actividad, monitor y sala (CASCADE) · `dia_semana` 1–7 · `capacidad` > 0 |
| `reservas` | Plaza de un cliente en una clase | FK cliente y clase (CASCADE) · `estado` CHECK (confirmada, cancelada, asistio, no_asistio) |
| `espera` | Lista de espera de las clases llenas | FK cliente y clase · UNIQUE (cliente_id, clase_id): no te puedes apuntar dos veces |
| `notificaciones` | Avisos de la campana | FK usuario · `tipo` CHECK (exito, info, aviso, error) · `leida` 0/1 |

### Nutrición

| Tabla | Para qué sirve | Restricciones importantes |
|---|---|---|
| `vinculos_nutricion` | Qué cliente sigue a qué nutricionista | `estado` CHECK (solicitado, activo, finalizado) · **índice único parcial**: un cliente solo puede tener un vínculo solicitado o activo |
| `dietas` | Planes que crea el nutricionista | FK nutricionista · `estado` CHECK (activa, archivada) |
| `dieta_comidas` | Las comidas de cada dieta (día y momento) | FK dieta CASCADE · `dia_semana` 1–7 · `momento` CHECK |
| `asignaciones_dieta` | Qué dieta tiene cada cliente | 3 FK · **índice único parcial**: un cliente solo tiene una dieta vigente |
| `diario_comidas` | Lo que el cliente apunta que ha comido | FK cliente · `momento` CHECK |
| `cumplimiento_dieta` | Comidas de la dieta marcadas como hechas | FK asignación y comida · UNIQUE (asignacion_id, comida_id, fecha) |
| `seguimientos_nutricion` | Comentarios del nutricionista sobre el cliente | FK cliente y nutricionista |

### Puntos y premios

| Tabla | Para qué sirve | Restricciones importantes |
|---|---|---|
| `recompensas` | Catálogo de premios | `puntos` > 0 · `activa` 0/1 |
| `canjes` | Premios canjeados, con su código LR-XXXX | `codigo` UNIQUE · `estado` CHECK (pendiente, entregado) |
| `movimientos_puntos` | Cada suma o resta de puntos | `reserva_id` **UNIQUE**: una clase nunca da puntos dos veces · FK con `ON DELETE SET NULL` para no perder el historial |

### Acceso y centro

| Tabla | Para qué sirve | Restricciones importantes |
|---|---|---|
| `recuperaciones` | Enlaces para cambiar la contraseña (caducan a los 30 minutos y solo sirven una vez) | `token` UNIQUE · `usada` 0/1 |
| `sesiones` | Sesión guardada para no tener que entrar cada vez (30 días) | `token` PRIMARY KEY · FK usuario CASCADE |
| `configuracion` | Datos del centro (nombre, dirección, horario) y la semana actual | `clave` PRIMARY KEY |

### Índices

Los mismos que la web, para que las búsquedas más usadas vayan rápidas:
`clases(monitor_id)`, `clases(sala_id)`, `reservas(cliente_id)`, `reservas(clase_id)`, `espera(clase_id)`,
`notificaciones(usuario_id)`, `movimientos_puntos(cliente_id)` y `diario_comidas(cliente_id, fecha)`.

## 3. Relaciones (resumen del diagrama E-R)

```
usuarios 1──1 clientes / monitores / nutricionistas      usuarios 1──N notificaciones, sesiones, recuperaciones
actividades 1──N clases N──1 monitores                    salas 1──N clases
clientes 1──N reservas N──1 clases                        clientes 1──N espera N──1 clases
clientes 1──N vinculos_nutricion N──1 nutricionistas      nutricionistas 1──N dietas 1──N dieta_comidas
clientes 1──N asignaciones_dieta N──1 dietas              asignaciones_dieta 1──N cumplimiento_dieta
clientes 1──N movimientos_puntos                          clientes 1──N canjes N──1 recompensas
```

Si se borra un usuario, `ON DELETE CASCADE` borra también su ficha de cliente, monitor o nutricionista,
y con ella sus reservas, notificaciones, etc. Así no quedan filas "huérfanas".

## 4. Reglas que se comprueban además en el código

Algunas reglas no se pueden poner como `CHECK` porque dependen de otras tablas. Las comprueba `Consultas`:

- **Plazas**: `reservar()` no deja reservar una clase llena. En ese caso se ofrece la lista de espera.
- **Lista de espera**: al cancelar, `cancelarReserva()` da la plaza al primero de la cola y le avisa.
  Lo hace dentro de una **transacción**: o se hace todo o no se hace nada.
- **Horarios sin choques**: `guardarClase()` no deja poner al mismo monitor ni la misma sala en dos clases
  que se pisen el mismo día (mira toda la duración de la clase, no solo la hora de inicio).
- **Correo y colegiado repetidos**: `emailExiste()` y `colegiadoExiste()` se comprueban antes de guardar.
- **Canjes**: `canjear()` mira el saldo, crea el canje y resta los puntos en una sola transacción.
- **Puntos**: `otorgarPuntos()` da 100 puntos por hora de clase ya terminada (como la función de la web).
- **Semana nueva**: `actualizarSemana()` pone las clases en las fechas de esta semana y pasa
  las reservas de la semana anterior al historial (también en una transacción).
- **Borrar**: antes de borrar siempre se pide confirmación, y el aviso explica qué más se borra
  (por ejemplo, al borrar una sala se borran sus clases por `ON DELETE CASCADE`).
  La lista de salas enseña cuántas clases tiene cada una (`clasesDeSala()`) y la ficha del cliente
  sus reservas activas (`reservasActivasCliente()`).

## 5. Uso de las operaciones (CRUD)

| Operación | Dónde se usa (ejemplos) |
|---|---|
| **Crear** (INSERT) | Alta de clientes, monitores y nutricionistas · actividades, salas y horarios · reservas y lista de espera · dietas y comidas · diario · seguimientos · premios y canjes · notificaciones · registro de nutricionista · recuperación de contraseña |
| **Leer** (SELECT) | Todas las listas con búsqueda y filtros · paneles de inicio y estadísticas · campana · saldo de puntos |
| **Modificar** (UPDATE) | Editar cualquier ficha · activar/desactivar usuarios · perfil y contraseña · cancelar reserva · pasar lista (asistió / no asistió) · marcar canje como entregado · aceptar vínculo · archivar dieta · marcar notificaciones como leídas |
| **Borrar** (DELETE) | Eliminar usuarios, actividades, salas y horarios · salir de la lista de espera · borrar comidas de una dieta y del diario · cerrar sesión |

### Contraseñas cifradas

Las contraseñas **no se guardan tal cual**. La clase `utilidades/Cifrado.java` guarda en `usuarios.password`
un texto `sal:resumen`:

- la **sal** son 16 bytes al azar, distintos para cada contraseña;
- el **resumen** es SHA-256 de la sal y la contraseña, y no se puede dar la vuelta.

Para entrar, `login()` busca al usuario por su correo y `Cifrado.coincide()` vuelve a calcular el resumen
con la misma sal y lo compara. Se cifra en todos los sitios donde se guarda una contraseña: datos de ejemplo,
alta de usuarios, registro de nutricionista, cambiar contraseña y recuperar contraseña.
(Por este cambio la base de datos está en la **versión 2**: al actualizar la app se vuelve a crear.)

Todas las consultas usan **parámetros** (`?`) en vez de pegar el texto en el SQL, para que un nombre
con comillas no rompa nada (y para evitar inyección SQL).

## 6. Datos de ejemplo

Se generan con un `Random` con semilla fija, así que **siempre salen los mismos**:

- 1 administradora, 8 monitores (1 inactivo), 30 clientes (algunos inactivos) y 2 nutricionistas.
- 10 actividades con su foto, 6 salas y 35 clases a la semana.
- Reservas en todas las clases. Algunas clases están llenas y tienen lista de espera.
  Ninguna clase tiene más reservas que plazas.
- Notificaciones, 6 premios, puntos ya ganados por el cliente de demostración,
  y datos de nutrición (vínculo, dieta, comidas, diario, seguimiento).

### Usuarios de prueba

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | admin@losrizos.com | admin123 |
| Monitor | monitor@losrizos.com | monitor123 |
| Cliente | cliente@losrizos.com | cliente123 |
| Nutricionista | nutricionista@losrizos.com | Nutri123 |

## 7. Comprobación de la base de datos (4/12/2026)

Copié `losrizos.db` del emulador recién restablecida y lancé estas comprobaciones. Todas salieron bien:

| Comprobación | Resultado |
|---|---|
| `PRAGMA integrity_check` (archivo sano) | ok |
| `PRAGMA foreign_key_check` (filas que apuntan a algo que no existe) | ninguna |
| Clases con más reservas que plazas | ninguna |
| Lista de espera en clases que no están llenas | ninguna |
| Clientes en la lista de espera y con reserva a la vez | ninguno |
| Reservas repetidas del mismo cliente en la misma clase | ninguna |
| Clases con más plazas que su sala | ninguna |
| Mismo monitor o misma sala dos veces a la misma hora | ninguno |
| Clientes con saldo de puntos negativo | ninguno |
| Usuarios sin su ficha de cliente, monitor o nutricionista | ninguno |

Filas: 41 usuarios, 30 clientes, 8 monitores, 2 nutricionistas, 10 actividades, 6 salas, 35 clases,
412 reservas, 11 en lista de espera (5 clases llenas, y las 5 tienen cola), 6 premios y 29 comidas de dieta.

## 8. Cómo ver la base de datos

En Android Studio: **View → Tool Windows → App Inspection → Database Inspector**, con la app abierta en el emulador.
Ahí se ve `losrizos.db` con todas las tablas y se pueden lanzar consultas.
