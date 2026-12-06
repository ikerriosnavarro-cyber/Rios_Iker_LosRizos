# API REST de Los Rizos Fit Hub

Hasta ahora cada móvil tenía su propia base de datos SQLite. Si un cliente reservaba en su móvil,
la administradora no lo veía en el suyo. Para arreglarlo he hecho una API REST con Spring Boot
que guarda los datos en PostgreSQL (Supabase). Así todos los móviles comparten la misma base de datos.

El código está en la carpeta `api/` del repositorio. Es un proyecto Maven aparte de la app.

## 1. Conceptos básicos

**API REST.** Es un programa que está en un servidor y que contesta peticiones por internet.
La app no toca la base de datos directamente: le pide las cosas a la API con una dirección y un método.
Por ejemplo `GET /api/clases` es "dame el horario" y `POST /api/reservas` es "quiero reservar".
Los métodos que uso son GET (leer), POST (crear o hacer una acción), PUT (modificar) y DELETE (borrar).
La API contesta con un código: 200 o 201 si ha ido bien, 400 si los datos están mal, 401 si no has
iniciado sesión, 403 si no tienes permiso, 404 si no existe y 409 si choca con otra cosa (clase llena, correo repetido…).

**JSON.** Es el formato de texto en el que se mandan los datos. Por ejemplo, una clase se ve así:

```json
{ "id": 1, "actividad": "Spinning", "horaInicio": "09:00", "capacidad": 15, "ocupadas": 6 }
```

**JWT (JSON Web Token).** Cuando haces login, la API te da un "pase" (el token). Es un texto con tus datos
(tu id y tu rol) firmado con una clave secreta que solo tiene el servidor. En cada petición la app lo manda
en la cabecera `Authorization: Bearer <token>`. Si alguien lo cambia, la firma ya no cuadra y la API lo rechaza.
Además guardo el identificador de cada token en la tabla `sesiones`. Así, al cerrar sesión, el token deja de valer
aunque no haya caducado.

**Supabase.** Es un servicio que te da una base de datos PostgreSQL en internet. Tiene un plan gratis.
PostgreSQL es más completo que SQLite: tiene tipos de verdad para fechas, horas y booleanos.

**Render.** Es la web donde está la API. Lee el `Dockerfile` de la carpeta `api/`, construye la imagen y la arranca.
El plan gratis tiene una pega: si nadie usa la API en 15 minutos se apaga, y la primera petición tarda casi un minuto.
Por eso, al abrir la app, `ApiClient.despertar()` le hace una petición sin esperar la respuesta.

## 2. Cómo está organizada la API

Todo está en `api/src/main/java/com/losrizos/api/`:

| Paquete | Qué hay |
|---|---|
| `controlador` | Las rutas (`/api/...`). Reciben la petición, comprueban los datos y llaman al servicio |
| `servicio` | Las reglas del gimnasio: reservar, lista de espera, puntos, dietas… |
| `bd` | `Bd`, unos atajos para hacer SQL con JdbcClient, y `Fechas` (hora de España) |
| `seguridad` | `Jwt`, `FiltroToken` (comprueba el token y el rol), `@Roles` y `Yo` (quién hace la petición) |
| `dto` | `Peticiones`: los datos que llegan en el JSON, con sus reglas de validación |
| `error` | `ErrorApi` y `ManejadorErrores`: cualquier error sale como JSON con un mensaje claro |
| `config` | CORS y Swagger |

La base de datos se crea sola al arrancar con `src/main/resources/schema.sql`. Son las mismas 24 tablas
que `DBHelper`, con las mismas claves foráneas, CHECK, UNIQUE e índices. He añadido un índice único parcial
nuevo: un cliente no puede tener dos reservas vivas en la misma clase.

### ¿Por qué JdbcClient y no JPA?

Al principio iba a usar Spring Data JPA, pero en la app ya tenía todas las consultas escritas en SQL en
`Consultas.java`. Con JdbcClient las he podido pasar casi igual, y con JPA tendría que haber hecho una clase
por cada una de las 24 tablas solo para luego hacer consultas con JOIN a mano. La clase `Bd` convierte los nombres
de columna a camelCase (`hora_inicio` pasa a `horaInicio`) y las fechas a texto, para que el móvil reciba
lo mismo que tenía en SQLite.

### ¿Por qué los datos de ejemplo van en Java y no en un data.sql?

`DatosEjemplo` mete los mismos datos que `DBHelper.datosDeEjemplo`. No lo he hecho con un `data.sql` porque:

- las contraseñas se guardan con BCrypt y no se pueden escribir a mano en SQL,
- las fechas de las clases dependen de la semana en la que se arranca,
- las reservas salen de un `Random` con la misma semilla que la app (20260917), así que salen las mismas.

Solo se ejecuta si la tabla `usuarios` está vacía, o si el administrador pulsa "Restablecer datos".

## 3. Seguridad

- **Contraseñas con BCrypt.** En la app usaba SHA-256 con sal. BCrypt también lleva sal y además es lento a propósito,
  así que probar contraseñas a lo bruto cuesta mucho más.
- **Login sin pistas.** Si el correo no existe o la contraseña está mal, el mensaje es el mismo. En "recuperar contraseña"
  la API siempre contesta igual, exista o no el correo.
- **Roles.** Cada ruta lleva `@Roles(...)` y `FiltroToken` comprueba el rol antes de entrar. Por ejemplo, un cliente que
  pide `/api/clientes` recibe un 403.
- **Validación.** Los datos se validan con las mismas reglas que `Validacion.java` (nombre solo con letras, teléfono de 9 cifras,
  contraseña con mayúscula y número…). Si algo falla, el JSON dice qué campo está mal.
- **Claves fuera del código.** La contraseña de la base de datos y la clave del JWT van en variables de entorno.
  En mi PC están en `api/.env`, que está en `.gitignore`. En Render se ponen en "Environment". En GitHub solo está
  `api/.env.ejemplo`, sin valores.
- **Reservas a la vez.** Ahora muchos móviles pueden reservar al mismo tiempo. Antes de contar las plazas bloqueo la fila de
  la clase con `SELECT ... FOR UPDATE`. Si dos personas van a por la última plaza, la segunda espera y ya ve la clase llena.
  Lo mismo al canjear puntos, para que el saldo no quede en negativo.

## 4. Cómo la usa la app Android

No he querido cambiar las 35 pantallas, porque todas leen de SQLite a través de `Consultas`. Lo que he hecho es:

1. `ApiClient` (paquete `bbdd`) habla con la API con `HttpURLConnection`, que ya viene en Android. No he usado Retrofit
   para no meter otra librería. Android no deja usar internet en el hilo principal (da `NetworkOnMainThreadException`),
   así que la petición va en otro hilo y se espera la respuesta.
2. Al hacer login con internet, la app entra contra la API, guarda el token y descarga una copia de los datos con
   `GET /api/sync`. `Sincronizacion` mete esa copia en SQLite. Cada rol solo descarga lo que necesita y las contraseñas
   nunca salen de la API.
3. Los métodos de `Consultas` que guardan algo (reservar, cancelar, crear una clase…) mandan el cambio a la API y después
   vuelven a descargar la copia. Los que leen siguen leyendo de SQLite como antes.
4. Cada vez que vuelves a una pantalla, `PanelActivity` sincroniza en segundo plano (como mucho cada 15 segundos)
   y la vuelve a pintar. Así ves lo que han hecho los demás móviles.
5. Sin internet se sigue viendo la última copia. Si intentas guardar algo, sale "No se puede conectar con el servidor".

La dirección de la API va en `local.properties` (`API_URL=https://...onrender.com`) y llega a la app por `BuildConfig`.
Si no se pone, la app funciona igual que antes, solo con SQLite.

### Limitaciones que conozco

- Mientras se guarda algo, la pantalla espera a la API (como mucho 20 segundos). Lo correcto sería hacerlo todo asíncrono
  con un aviso de "cargando", pero habría tenido que rehacer todas las pantallas.
- Si entras sin internet la primera vez, entras con la copia local y lo que cambies no se sube.
- Con Render gratis no puedo asegurar que salga el correo de recuperar contraseña. Por defecto está en modo simulado
  (`CORREO_SIMULADO=true`) y el código sale en el log de la API.

## 5. Problemas que me he encontrado

- start.spring.io me generó el `pom.xml` con la versión `4.2.0.RELEASE`, que no existe en Maven Central. Era `4.2.0`.
- Edité el `pom.xml` con PowerShell y me rompió las tildes (lo guardó con otra codificación). Lo arreglé guardándolo en UTF-8.
- `@Transactional` no funcionaba cuando un método llamaba a otro de la misma clase. Spring solo lo aplica cuando la llamada
  viene de otra clase, así que separé el cambio de semana en `SemanaServicio`.
- `HttpURLConnection` de Android no sabe hacer PATCH, así que los cambios de estado aceptan también PUT.
- Al sincronizar en otro hilo podía salir "database is locked", porque cada `Consultas` abría su propio `DBHelper`.
  Ahora toda la app comparte uno (`DBHelper.de(context)`).
- Render gratis no deja usar SMTP, así que los correos de las reservas no podían salir desde la API.
  Lo resolví con un relé de Google Apps Script que los envía por HTTPS (apartado 7).

## 6. Arrancarla en mi PC

Necesito Java 21 (vale el de Android Studio) y Docker para la base de datos:

```
docker run -d --name losrizos-pg -e POSTGRES_DB=losrizos -e POSTGRES_USER=losrizos -e POSTGRES_PASSWORD=<la que quiera> -p 5433:5432 postgres:17
cd api
copy .env.ejemplo .env      (y relleno DB_URL, DB_USER, DB_PASSWORD y JWT_SECRET)
mvnw spring-boot:run
```

- La documentación interactiva está en http://localhost:8080/swagger-ui.html. Primero haces `POST /api/auth/login`,
  copias el token y lo pegas en el botón "Authorize".
- Los tests (`mvnw test`) arrancan un PostgreSQL de verdad con Testcontainers. Hace falta tener Docker abierto.
- Para probar la app del emulador contra la API de mi PC compilo con `-PAPI_URL=http://10.0.2.2:8080`.
  `10.0.2.2` es el PC visto desde el emulador. Es la única dirección sin HTTPS que deja `network_security_config.xml`.

## 7. Desplegarla en Render

1. New > Web Service > repositorio `Rios_Iker_LosRizos`.
2. Root Directory `api`, Language `Docker`, región Frankfurt, plan Free.
3. Health Check Path: `/actuator/health`.
4. Variables de entorno: `DB_URL` (la de Supabase con `?sslmode=require`), `DB_USER`, `DB_PASSWORD` y `JWT_SECRET`
   (con el botón Generate). Opcionales: `CORREO_SIMULADO`, `MAIL_USER` y `MAIL_PASSWORD`.
5. Para los correos de las reservas: `MAIL_RELAY_URL` y `MAIL_RELAY_SECRET` (ver el apartado siguiente).

### Correos al cliente sobre sus reservas

Cuando un cliente reserva una clase le llega un correo con la actividad, el día, la hora, la sala y el monitor.
También cuando estaba en la lista de espera y alguien cancela (ahora la plaza es suya), y cuando se apunta a la
lista de espera (le dice en qué posición está). El correo va en el idioma que usa en la app: la app lo manda en
la cabecera `Accept-Language` y la API lo guarda en la columna `usuarios.idioma`.

También le llega un correo cuando se cancela su reserva: si la cancela él, si la cancela el centro (administrador)
o si el centro borra la clase (o la actividad o la sala de esa clase). Y uno corto cuando sale de la lista de espera.
En el caso de borrar la clase, los datos se leen antes de borrarla y el correo sale cuando el borrado ya está guardado.

**El problema:** Render, en el plan gratis, tiene cerrados los puertos de SMTP (25, 465 y 587), así que la API no
puede conectarse a Gmail como hace la app para recuperar la contraseña.

**La solución:** un "relé" con Google Apps Script. Es un pequeño programa que se guarda en mi cuenta de Google
(`api/apps-script/Codigo.gs`). La API le manda el correo por HTTPS (eso sí está permitido) y él lo envía con mi
Gmail. Tiene un límite de unos 100 correos al día con una cuenta normal, que para el centro sobra.

- `CorreoServicio` lo manda en un hilo aparte y solo cuando la reserva ya está guardada, para que reservar no tarde.
- Si faltan `MAIL_RELAY_URL` o `MAIL_RELAY_SECRET`, o el cliente no tiene correo, no se manda nada y se apunta en el log.
- La clave (`MAIL_RELAY_SECRET`) es para que nadie más pueda usar el relé para mandar correos con mi cuenta.
  Está en `api/apps-script/SECRETO_LEEME.txt`, que no se sube a GitHub.
- Sin API (modo local) la app manda el mismo correo con JavaMail si tiene configurado el correo en `local.properties`.

Cómo se publica el relé:

1. Entro en https://script.google.com con mi Gmail > **Nuevo proyecto**. Le pongo de nombre `Relé Los Rizos`.
2. Borro lo que trae y pego el contenido de `api/apps-script/Codigo.gs`. Guardo.
3. Arriba elijo la función `probar` y pulso **Ejecutar**. Google pide permiso para enviar correos en mi nombre:
   lo acepto (sale el aviso de "aplicación no verificada" porque es mía: Configuración avanzada > Ir a...).
   Me llega un correo de prueba.
4. **Configuración del proyecto** (rueda dentada) > **Propiedades del script** > Añadir: nombre `SECRET`,
   valor la clave de `SECRETO_LEEME.txt`.
5. **Implementar > Nueva implementación** > tipo **Aplicación web**. Ejecutar como: **yo**.
   Quién tiene acceso: **cualquier usuario**. Implementar y copio la URL (acaba en `/exec`).
6. En Render > `losrizos-api` > **Environment** añado `MAIL_RELAY_URL` (la URL) y `MAIL_RELAY_SECRET` (la clave).
   Render vuelve a arrancar la API solo.

Si cambio el código del script, tengo que hacer **Implementar > Gestionar implementaciones > Editar > Nueva versión**
para que la URL use el código nuevo.

## 8. Rutas de la API

Todas empiezan por `/api` y necesitan token menos las cuatro primeras de Acceso.

| Método y ruta | Quién | Qué hace |
|---|---|---|
| `POST /auth/login` | todos | Login: devuelve el token y el usuario |
| `POST /auth/registro-nutricionista` | todos | Registro público de nutricionistas |
| `POST /auth/recuperar` | todos | Manda un código de 6 cifras que vale 30 minutos |
| `POST /auth/restablecer` | todos | Contraseña nueva con el código |
| `POST /auth/logout` | con sesión | El token deja de valer |
| `GET` y `PUT /auth/yo` | con sesión | Ver y guardar mi perfil |
| `PUT /auth/password` | con sesión | Cambiar mi contraseña (cierra las otras sesiones) |
| `GET/POST /clientes`, `GET/PUT/DELETE /clientes/{id}`, `PUT /clientes/{id}/estado` | admin | Clientes |
| Lo mismo con `/monitores` | admin | Monitores |
| `GET /nutricionistas`, `GET /nutricionistas/{id}` | con sesión | Nutricionistas (el cliente solo ve los activos) |
| `PUT /nutricionistas/{id}/estado`, `DELETE /nutricionistas/{id}` | admin | Activar o borrar nutricionistas |
| `GET /actividades`, `GET /salas` | con sesión | Catálogo |
| `POST`, `PUT`, `DELETE` en `/actividades` y `/salas` | admin | Gestión del catálogo |
| `GET /clases?dia=&actividad=&monitor=&q=` | con sesión | Horario con plazas ocupadas y gente en espera |
| `GET /clases/mias` | monitor | Mis clases |
| `GET /clases/{id}/alumnos` | admin o su monitor | Alumnos apuntados |
| `POST`, `PUT`, `DELETE` en `/clases` | admin | No deja que un monitor o una sala tengan dos clases a la vez |
| `GET /reservas` | admin | Todas, con filtros |
| `GET /reservas/mias`, `POST /reservas` | cliente | Mis reservas y reservar |
| `POST /reservas/{id}/cancelar` | cliente o admin | Cancela y el primero de la lista de espera se queda la plaza |
| `PUT /reservas/{id}/estado` | admin o monitor | Pasar lista (asistió o no) |
| `GET /espera`, `POST /espera`, `DELETE /espera/{claseId}` | cliente | Lista de espera |
| `GET /notificaciones`, `POST /notificaciones/leidas` | con sesión | La campana |
| `GET /puntos` | cliente | Saldo y movimientos |
| `GET /recompensas`, `POST /recompensas/{id}/canjear` | con sesión / cliente | Premios y canje con código LR-XXXX |
| `POST`, `PUT`, `DELETE` en `/recompensas`, `POST /canjes/{id}/entregado` | admin | Gestión de premios |
| `GET /canjes` | cliente o admin | Canjes (el cliente solo los suyos) |
| `GET/POST/DELETE /nutricion/vinculo` | cliente | Pedir o dejar nutricionista |
| `GET /nutricion/mi-dieta`, `PUT /nutricion/cumplimiento` | cliente | Mi plan y marcar comidas hechas |
| `GET/POST /nutricion/diario`, `DELETE /nutricion/diario/{id}` | cliente | Diario de comidas |
| `GET /nutricion/clientes`, `GET /nutricion/clientes/{id}` | nutricionista | Mis clientes y su ficha |
| `POST /nutricion/vinculos/{id}/aceptar` | nutricionista | Aceptar una solicitud |
| `GET/POST/PUT /dietas`, `POST/PUT/DELETE /dietas/{id}/comidas` | nutricionista | Dietas y sus comidas |
| `POST /dietas/asignar`, `POST /nutricion/seguimientos` | nutricionista | Asignar plan y comentar |
| `POST /admin/vinculos`, `POST /admin/asignaciones` | admin | Vincular cliente y asignar plan desde el panel |
| `GET /configuracion`, `PUT /configuracion` | todos / admin | Datos del centro |
| `GET /estadisticas` | admin | Números del panel |
| `POST /admin/restablecer` | admin | Vuelve a los datos de ejemplo |
| `GET /sync` | con sesión | Copia de los datos para el SQLite del móvil |

Fuera de `/api` están `/actuator/health` (para Render) y `/swagger-ui.html` (documentación).

## 9. Pruebas contra Render

Con la API ya en Render (https://losrizos-api.onrender.com) probé:

- `/actuator/health` da `UP` y Swagger abre.
- Login con los 4 usuarios de prueba y sus pantallas principales.
- Desde el emulador reservé Aquagym y la reserva salió en `GET /api/reservas`.
- Con un cliente de prueba creado desde la API llené una clase de 1 plaza. En el emulador salió llena, me apunté
  a la lista de espera, el otro canceló y la plaza pasó al cliente del emulador con su notificación.
- Canjeé un batido desde el móvil y el canje salió en el panel del administrador con su código LR-XXXX.
- Quitando el wifi y los datos del emulador, la app seguía enseñando la copia de SQLite y al reservar salía
  «No se puede conectar con el servidor».

Luego borré la clase y el cliente de prueba.
