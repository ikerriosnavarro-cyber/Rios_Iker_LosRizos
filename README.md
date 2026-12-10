# Los Rizos Fit Hub

App Android para gestionar el centro deportivo Los Rizos: clases, reservas, horarios, nutrición y puntos.
Es mi Trabajo de Fin de Grado de 2º de DAM (Desarrollo de Aplicaciones Multiplataforma).

**Autor:** Iker Ríos Navarro · **Curso:** 2026-2027

## Qué hace la app

Al entrar, cada usuario va a su panel según su rol, con su propio menú lateral. En total hay 33 pantallas.

- **Cliente:** ve los horarios de la semana, reserva clases y las cancela. Si una clase está llena se apunta
  a la lista de espera, y cuando alguien cancela la plaza pasa a ser suya automáticamente. Gana puntos por
  las clases a las que va y los canjea por premios. También ve su dieta, marca lo que ha comido y sigue
  su progreso.
- **Monitor:** ve sus clases de hoy, su horario semanal en cuadrícula, sus alumnos y sus horas libres.
  Pasa lista (presente o ausente) en cada clase.
- **Nutricionista:** acepta clientes, crea dietas con sus comidas, se las asigna y hace el seguimiento.
- **Administrador:** gestiona clientes, monitores, nutricionistas, actividades, salas, horarios, reservas
  y premios, y ve estadísticas del centro con gráficas.

Además:

- **5 idiomas:** castellano, inglés, francés, catalán y euskera. Se cambian desde la propia app.
- **Correos al cliente:** al reservar, al conseguir plaza desde la lista de espera, al cancelar o si el
  centro cancela la clase. Van en el idioma del cliente. También se manda un código por correo para
  recuperar la contraseña.
- **Horarios sin choques:** no deja poner al mismo monitor ni la misma sala en dos clases que se pisen.
- **Funciona sin conexión:** la app guarda una copia de los datos en SQLite y sigue funcionando sin internet.

## Tecnologías

| Parte | Tecnologías |
|---|---|
| App Android | Java, diseños en XML, SQLite, Material Design. Mínimo Android 7 (API 24), probada en Android 16 |
| API REST | Spring Boot (Java 21), JdbcClient, PostgreSQL en Supabase, publicada en Render con Docker |
| Seguridad | Login con JWT, contraseñas cifradas (BCrypt en la API, SHA-256 con sal en la app), permisos por rol |
| Documentación | Swagger (OpenAPI) para la API y JavaDoc para la app |
| Pruebas | JUnit y Testcontainers (PostgreSQL de verdad en Docker) |
| Correo | JavaMail en la app y un relé con Google Apps Script para la API |

## Estructura del repositorio

```
app/    App Android (Java + XML)
        modelo/        clases de datos (Usuario, Clase, Reserva, Dieta...)
        bbdd/          DBHelper, Consultas (todo el SQL), ApiClient y Sincronizacion
        controladores/ las pantallas (PanelActivity y ListaActivity son las clases madre)
        adaptadores/   cómo se pintan las listas
        utilidades/    validaciones, cifrado, correo, idiomas y fechas
api/    API REST con Spring Boot (controladores, servicios, seguridad, schema.sql y tests)
docs/   documentación del proyecto y el JavaDoc
```

## Cómo ejecutarlo

### App Android

1. Abrir la carpeta del proyecto con Android Studio y esperar a que sincronice Gradle.
2. Opcional: en `local.properties` se pueden poner estas claves (este archivo no se sube a GitHub):
   - `API_URL`: dirección de la API (por ejemplo `https://losrizos-api.onrender.com`). Si no está, la app
     funciona sola con SQLite en el móvil.
   - `MAIL_USER` y `MAIL_APP_PASSWORD`: cuenta de Gmail y contraseña de aplicación para mandar los correos
     cuando la app funciona sin API. Si no están, la app enseña un «correo simulado» en pantalla.
3. Ejecutar en un emulador o en un móvil con Android 7 o superior.

### API

Hace falta Java 21 y Docker (para la base de datos y para los tests).

```
cd api
mvnw spring-boot:run
```

Variables de entorno que usa (hay un ejemplo en `api/.env.ejemplo`):
`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` y, para los correos, `MAIL_RELAY_URL` y `MAIL_RELAY_SECRET`.

- Tests: `mvnw test` (arranca un PostgreSQL en Docker con Testcontainers).
- Swagger en local: http://localhost:8080/swagger-ui.html

### API publicada

- Swagger: https://losrizos-api.onrender.com/swagger-ui.html
- Estado: https://losrizos-api.onrender.com/actuator/health

Está en el plan gratis de Render, así que si nadie la ha usado en un rato se apaga y la primera petición
tarda alrededor de un minuto en responder.

## Usuarios de prueba

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | admin@losrizos.com | admin123 |
| Monitor | monitor@losrizos.com | monitor123 |
| Cliente | cliente@losrizos.com | cliente123 |
| Nutricionista | nutricionista@losrizos.com | Nutri123 |

En la pantalla de login aparecen también y se rellenan solas al pulsar «Usar».

## Documentación

- [Base de datos](docs/base_de_datos.md): las 24 tablas, relaciones, restricciones y datos de ejemplo.
- [Explicación técnica](docs/explicacion_tecnica.md): cómo está hecha la app y por qué.
- [API](docs/api.md): seguridad, rutas, despliegue en Render y correos.
- [JavaDoc](docs/javadoc/index.html): documentación del código de la app. Para verlo, descarga el repo y abre docs/javadoc/index.html en el navegador (GitHub solo muestra el código HTML).

---

Iker Ríos Navarro · TFG de 2º de DAM
