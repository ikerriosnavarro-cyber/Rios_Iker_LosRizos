# Explicación técnica de la app Los Rizos

Este documento explica cómo está hecha la app y, sobre todo, las piezas un poco más avanzadas:
**qué son**, **por qué se usan** y **dónde están en el código**.

La app es la web «Los Rizos Fit Hub» pasada a Android nativo: **Java + XML**, base de datos **SQLite**,
mínimo Android 7 (API 24) y probada en Android 16 (API 36).

## 1. Organización del proyecto

Todo el código está en `app/src/main/java/com/example/rios_iker_losrizos/`:

| Paquete | Qué hay | Ejemplos |
|---|---|---|
| `modelo` | Clases simples con los datos (una por cada cosa del gimnasio) | `Usuario`, `Clase`, `Reserva`, `Dieta`, `Recompensa` |
| `bbdd` | La base de datos | `DBHelper` (crea las tablas y los datos de ejemplo), `Consultas` (todo el SQL) |
| `controladores` | Una Activity por pantalla (33) | `LoginActivity`, `ClasesActivity`, `AdminHorariosActivity`… |
| `adaptadores` | Cómo se pinta cada fila de una lista | `TarjetaAdapter`, `SeccionAdapter`, `Tarjetas` |
| `utilidades` | Código que usan muchas pantallas | `Utilidades`, `Formulario`, `Validacion`, `Cifrado` |

Los diseños están en `res/layout/`, los textos en `res/values*/strings.xml` (5 idiomas),
los colores en `res/values/colors.xml` y las fotos de la web en `res/drawable-nodpi/`.

**Regla de oro:** las pantallas no escriben SQL. Siempre piden los datos a `Consultas`.
Así, si cambia una tabla, solo hay que tocar un sitio.

## 2. El usuario logado y la sesión

- **Qué es:** `Utilidades.usuarioLogado` es una variable `static` con el usuario que ha entrado.
  Cualquier pantalla la puede leer sin pasarla de una a otra.
- **Para no tener que entrar cada vez** se guarda un *token* (un código al azar) en la tabla `sesiones`
  y en `SharedPreferences` (un pequeño archivo de ajustes de la app). Al abrir la app, `LoginActivity`
  lee el token, busca la sesión y, si sigue valiendo (30 días), entra directamente.
- **Dónde:** `Utilidades.guardarToken()`, `leerToken()`, `cerrarSesion()`; `Consultas.crearSesion()`, `usuarioDeSesion()`.

## 3. Pantallas con herencia: `PanelActivity` y `ListaActivity`

- **Qué es:** clases "madre" (abstractas) de las que heredan las pantallas.
- **Por qué:** las 30 pantallas de los paneles hacen lo mismo al abrirse: comprobar que hay sesión y que
  el rol es el correcto, poner la cabecera, el menú lateral, la campana y el idioma. En la web esto lo hacía
  `AppShell.tsx`. Con la herencia ese código está **una sola vez**.
- **Cómo:** cada pantalla solo dice su `layout()`, su `titulo()`, su `rol()` y qué datos carga en `cargar()`.
  `PanelActivity` vuelve a cargar los datos en `onResume()`, así al volver de otra pantalla todo está al día.
- **Protección por rol:** si un cliente intentara abrir una pantalla del administrador, `prepararPantalla()`
  le manda a su propio inicio.
- **Dónde:** `controladores/PanelActivity.java`, `controladores/ListaActivity.java`, `Utilidades.prepararPantalla()`.

## 4. Menú lateral (`DrawerLayout`)

- **Qué es:** el menú que sale desde la izquierda con el botón ☰ (como la barra lateral de la web).
- **Detalles:** la sección actual sale en naranja, cada sección lleva su contador (reservas, clientes…)
  y el botón "atrás" primero cierra el menú si está abierto (`OnBackPressedCallback`).
- **Dónde:** `res/layout/lateral.xml`, `adaptadores/SeccionAdapter.java`, `Utilidades.secciones()`.

## 5. Pantalla completa (*edge-to-edge*) e *insets*

- **Qué es:** desde Android 15 las apps se dibujan detrás de la barra de estado y la de navegación.
  Los *insets* son el tamaño de esas barras.
- **Por qué:** sin tenerlos en cuenta, la cabecera quedaría debajo de la hora y la batería.
- **Cómo:** `EdgeToEdge.enable()` y luego se añade a cada vista el hueco de las barras con
  `ViewCompat.setOnApplyWindowInsetsListener`. El `DrawerLayout` no hace caso a su propio *padding*,
  así que el hueco se pone en cada uno de sus hijos.
- **Dónde:** `Utilidades.prepararPantalla()` y `Utilidades.prepararPublica()`.

## 6. Listas: `ListView` + adaptador propio

- **Qué es:** un adaptador decide cómo se pinta cada elemento de una lista.
- **Por qué:** casi todas las listas de la web son "tarjetas" (foto, título, subtítulo, etiqueta de color
  y botón). Con un solo adaptador (`TarjetaAdapter`) y una sola fila (`fila_tarjeta.xml`) se pintan
  clientes, monitores, clases, reservas, premios, notificaciones…
- **Rendimiento:** el adaptador reutiliza las filas que ya no se ven (`convertView`), en vez de crear una nueva.
- **Dónde:** `adaptadores/TarjetaAdapter.java`, `adaptadores/Tarjeta.java`, `adaptadores/Tarjetas.java`.

## 7. Formularios con validación en directo

- **Qué es:** cada caja tiene debajo un texto rojo con el error (como el componente `Campo` de la web).
- **Cómo funciona:**
  - mientras escribes (`TextWatcher`), el error aparece o desaparece al momento;
  - al pulsar Guardar se comprueban **todas** las cajas y se marcan las que están mal;
  - en las listas desplegables, el error se quita en cuanto eliges una opción válida.
- **Las reglas** (nombre, correo, teléfono español de 9 cifras, contraseña con mayúscula y número, fechas,
  números entre un mínimo y un máximo…) son las mismas que `validacion.ts` de la web.
- **Fechas y horas:** las cajas de fecha y hora abren el calendario y el reloj de Android
  (`DatePickerDialog`, `TimePickerDialog`), así no se puede escribir una fecha mal.
- **Dónde:** `utilidades/Formulario.java` y `utilidades/Validacion.java`.

## 8. Cinco idiomas, plurales e idioma por app

- **Textos:** no hay ningún texto escrito en el código. Todos están en `strings.xml`, en castellano (`values/`),
  inglés (`values-en/`), francés (`values-fr/`), catalán (`values-ca/`) y euskera (`values-eu/`),
  con las traducciones del diccionario de la web.
- **Plurales (`<plurals>`):** Android elige la forma según el número: «1 reserva» / «3 reservas».
  `Utilidades.plural()` lo usa en toda la app.
- **Idioma por app:** con `AppCompatDelegate.setApplicationLocales()` la app cambia de idioma al momento
  sin tocar el idioma del móvil, y Android lo recuerda (`localeConfig` en el `AndroidManifest.xml`
  y `res/xml/locales_config.xml`). En Android 13 o superior también se puede cambiar desde
  Ajustes → Aplicaciones → Los Rizos → Idioma.
- **Dónde:** `Utilidades.elegirIdioma()`, el globo de la cabecera y el selector del login.

## 9. Gráficas sin librerías

- **Qué es:** las barras de "Reservas por día", "Actividades populares", "Clientes nuevos por mes"…
- **Por qué:** no hace falta añadir una librería externa: cada barra es una vista con un ancho proporcional
  a su valor (`layout_weight`). Así la app pesa menos y no depende de nadie.
- **Dónde:** `Utilidades.grafica()` y `Utilidades.estadisticas()` (las tarjetas de números).

## 10. Base de datos: claves foráneas, transacciones y contraseñas cifradas

Está explicado con detalle en [`base_de_datos.md`](base_de_datos.md). En resumen:

- **Claves foráneas** activadas en `DBHelper.onConfigure()`, con `ON DELETE CASCADE`.
- **`CHECK` y `UNIQUE`** para que no se puedan guardar datos imposibles (un nivel que no existe,
  un premio de 0 puntos, dos reservas iguales…).
- **Índices únicos parciales**: un cliente solo puede tener un nutricionista y una dieta vigente a la vez.
- **Transacciones** (`beginTransaction` / `setTransactionSuccessful` / `endTransaction`): cuando una operación
  cambia varias tablas (canjear un premio, cancelar y dar la plaza al siguiente de la cola, empezar semana nueva),
  o se hace todo o no se hace nada.
- **Consultas con parámetros** (`?`), que evitan la inyección SQL.
- **Contraseñas cifradas** con SHA-256 y una sal al azar por contraseña (`utilidades/Cifrado.java`).

## 11. Cosas de la web que funcionan de otra forma en el móvil

| En la web | En la app | Por qué |
|---|---|---|
| Supabase (PostgreSQL en internet) | SQLite dentro del móvil | La app funciona sin internet y sin servidor |
| Correo real para recuperar la contraseña | Ventana "Correo enviado (simulado)" con el código y el botón para abrir el enlace | El móvil no tiene servidor de correo |
| Función de servidor `otorgar_puntos` (cada cierto tiempo) | `Consultas.otorgarPuntos()` se ejecuta al entrar, al abrir el inicio del cliente y la pantalla de premios | No hay servidor que lo lance |
| Tipografías Barlow y JetBrains Mono | `sans-serif-condensed` y `monospace` del sistema | Se parecen mucho y no hace falta incluir archivos de fuentes |
| Choques de horario: solo misma hora de inicio | Se mira toda la duración de la clase | Así no se pueden pisar dos clases (mejora) |

## 12. Calidad

- Compila sin avisos con `-Xlint:deprecation` y `-Xlint:unchecked` (ver `app/build.gradle.kts`).
- **Lint** de Android sin errores. Solo quedan 3 avisos que dicen que hay versiones más nuevas
  de Android/Gradle, que no se tocan para no romper el proyecto.
- Probada en el emulador con los 4 roles, en todas las pantallas y en los 5 idiomas.
