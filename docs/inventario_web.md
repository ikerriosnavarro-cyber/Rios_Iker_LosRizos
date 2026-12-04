# Inventario de la web «Los Rizos Fit Hub» (Lovable) → app Android

Lista completa de rutas, pantallas, componentes y funciones de la web (código en
`_web_los-rizos-fit-hub/los-rizos-fit-hub-main/src`). Cada punto lleva su equivalente
en la app Android. Marca: `[ ]` pendiente · `[x]` hecho y probado en el emulador.

## Estado final (4/12/2026)

**Todo hecho y probado en el emulador (Android 16), con los 4 roles y sin ningún cierre inesperado.**
Las marcas con *(adaptado)* explican qué cambia respecto a la web y por qué.

## 0. Base común

- [x] Datos en Supabase/PostgreSQL (`drizzle/migrations`, diagrama E-R) → SQLite local con `DBHelper` (24 tablas: usuarios, user_roles, clientes, monitores, nutricionistas, actividades, salas, clases, reservas, espera, notificaciones, vinculos_nutricion, dietas, dieta_comidas, asignaciones_dieta, diario_comidas, cumplimiento_dieta, seguimientos_nutricion, recompensas, movimientos_puntos, canjes, recuperaciones, sesiones, configuracion). Ver `docs/base_de_datos.md`
- [x] Datos de demostración (`seed.ts`): 1 admin, 8 monitores (1 inactivo), clientes (algunos inactivos), 10 actividades con foto, 6 salas, 35 clases semanales, reservas al azar, clases llenas con lista de espera, notificaciones
- [x] Premios de ejemplo (plan Lovable): batido 500, día con amigo 1000, toalla 1500, botella+camiseta 2500, entrenamiento personal 4000, mes gratis 6000
- [x] Datos de nutrición de ejemplo (nutricionista de demo, dietas, comidas, diario, seguimiento)
- [x] Sesión: usuario logado guardado (en la web, localStorage + token) → variable estática `Utilidades.usuarioLogado`
- [x] Protección de rutas por rol (`AppShell`: sin sesión → login; rol distinto → su panel)
- [x] Colores de la web (`styles.css`): naranja primario, azul marino de texto, fondo gris azulado, verde/ámbar/rojo para estados
- [x] Logo (`logo-los-rizos.png`), foto del centro y 10 fotos de actividades (`src/assets`)
- [x] Tipografía: Barlow (títulos en negrita) y JetBrains Mono (etiquetas pequeñas en mayúsculas) → sans-serif-condensed y monospace del sistema

## 1. Estructura común de los paneles (`components/AppShell.tsx`)

- [x] Barra lateral con logo «LOS RIZOS · Gestión deportiva» → menú lateral (DrawerLayout) con botón hamburguesa
- [x] Caja «Panel de <rol>»
- [x] Menú de secciones por rol con contadores (clientes, monitores, nutricionistas, actividades, salas, horarios, reservas activas, mis clases, mis reservas, lista de espera, notificaciones sin leer)
- [x] Sección activa resaltada en naranja
- [x] Pie del menú: avatar con iniciales + nombre + «Cerrar sesión»
- [x] Cabecera: título de la sección + fecha larga de hoy + «Semana en curso»
- [x] Campana de notificaciones con número sin leer; al abrirla se marcan como leídas; «Ver todas» (admin → Configuración)
- [x] Selector de idioma en la cabecera
- [x] Avatar + nombre + rol en la cabecera *(adaptado: en el móvil no caben en la barra de arriba; están en el menú lateral, en «Panel de <rol>» y en el pie con el avatar)*
- [x] «Cargando Los Rizos…» mientras carga *(adaptado: no hace falta, los datos están en el móvil y salen al instante)*

## 2. Idiomas (`lib/i18n.tsx`, `lib/i18n-extra.ts`)

- [x] 5 idiomas: Castellano, English, Français, Català, Euskara → `values`, `values-en`, `values-fr`, `values-ca`, `values-eu`
- [x] Selector en el login y en todos los paneles; se recuerda el idioma elegido
- [x] Fechas y días en el idioma elegido

## 3. Pantallas públicas

### 3.1 Login `/` (`routes/index.tsx`)
- [x] Foto del centro con degradado, logo, «Centro deportivo · Gestión», titular «Entrena, reserva y progresa con nosotros» y texto
- [x] 4 contadores del centro: actividades, monitores, salas, nutricionistas activos
- [x] Aviso «Retos y premios para clientes: suma puntos con cada clase» con icono de trofeo
- [x] Formulario: correo + contraseña, «Iniciar sesión», error «El correo electrónico o la contraseña no son correctos.»
- [x] Usuarios inactivos no pueden entrar
- [x] Cuentas de demostración (Administrador, Monitor, Cliente, Nutricionista) con botón «Usar» que rellena los campos
- [x] «¿Has olvidado tu contraseña?» → ventana de recuperación (correo, validación, «Enviar enlace»)
- [x] Enlace «Soy nutricionista · Crear cuenta profesional»
- [x] Si ya hay sesión, va directo al panel del rol
- [x] Rellena el correo tras registrarse

### 3.2 Recuperar contraseña `/recuperar` (`routes/recuperar.tsx`, `lib/recuperacion.functions.ts`, `lib/correos.tsx`)
- [x] Envío de enlace por correo con token (Gmail) → correo real por SMTP con Gmail (JavaMail) con un código de 6 cifras de la tabla `recuperaciones`; si no se puede enviar, se explica el motivo y se muestra como «correo simulado»
- [x] Pantalla «Restablecer contraseña»: contraseña nueva + confirmar, validaciones, mensajes de enlace inválido / caducado (30 min) / usado
- [x] «Tu contraseña se ha cambiado correctamente» + «Ir a iniciar sesión»

### 3.3 Registro de nutricionistas `/registro-nutricionista`
- [x] Formulario: nombre, apellidos, correo, teléfono (9 cifras), nº de colegiado, especialidad, presentación (mín. 20), contraseña, confirmar
- [x] Validaciones en vivo y errores de correo / colegiado duplicado
- [x] Al terminar vuelve al login con el correo rellenado

## 4. Cliente

### 4.1 Inicio `/cliente`
- [x] Tarjeta de puntos (saldo, siguiente premio y cuántos faltan) que lleva a Premios
- [x] «Hola, <nombre> 👋» + nº de reservas activas
- [x] Estadísticas: próxima reserva, reservas de hoy, reservas este mes, actividad favorita
- [x] Tarjeta «Tu próxima reserva» (actividad, fecha larga, hora, monitor, sala, «Ver mis reservas»)
- [x] Accesos directos: Reservar clase, Mis reservas, Horarios, Mi perfil
- [x] «Mis próximas clases» (hasta 6) con etiqueta Confirmada y botón «Reservar clase»
- [x] Puntos automáticos: 100 puntos por hora de clase reservada y terminada

### 4.2 Clases `/cliente/clases`
- [x] Filtros: buscar actividad, día, actividad; contador de clases
- [x] Tarjeta con foto, actividad, monitor, sala, hora, descripción, día y fecha, barra de plazas
- [x] Etiquetas COMPLETA / Últimas plazas / N plazas libres
- [x] Botones: RESERVAR · Ya reservada · En lista de espera · Apuntarme a lista de espera
- [x] Diálogo «¿Quieres reservar esta clase?» con actividad, monitor, fecha, hora, sala → «Confirmar reserva»
- [x] Reglas: no repetir reserva, no superar el aforo, notificación «Reserva confirmada» (+ correo en la web)

### 4.3 Horarios `/cliente/horarios`
- [x] Programación semanal de todas las actividades por día, «Hoy» marcado, plazas libres / completa

### 4.4 Nutrición `/cliente/nutricion`
- [x] Pestañas: Mi nutricionista · Mi dieta · Diario de comidas · Seguimiento
- [x] Mi nutricionista: ficha del vinculado (estado) o lista de nutricionistas con «Solicitar seguimiento»
- [x] Mi dieta: plan asignado (nombre, objetivo, observaciones) y comidas con casilla de cumplida hoy
- [x] Diario: registrar fecha, momento, alimentos, cantidad, comentario; lista con «Eliminar»
- [x] Seguimiento: % de cumplimiento del plan con barra y comentarios del nutricionista

### 4.5 Mis reservas `/cliente/reservas`
- [x] Próximas (con «Cancelar reserva») e Historial (pasadas y canceladas) con estado de color
- [x] Confirmación «¿Seguro que quieres cancelar esta reserva?»
- [x] Al cancelar, la plaza pasa al primero de la lista de espera (con aviso «Plaza disponible»)

### 4.6 Lista de espera `/cliente/lista-espera`
- [x] Clases en espera con posición «N de M», barra de plazas y «Salir de la lista» con confirmación

### 4.7 Notificaciones `/cliente/notificaciones` (también monitor)
- [x] Lista con título, tipo (éxito/info/aviso/error), «Nueva», hace cuánto; «Marcar todas como leídas»

### 4.8 Premios `/cliente/premios`
- [x] Saldo de puntos, explicación (100 por hora), barra hasta el siguiente premio
- [x] Recompensas con «Canjear» (o «Te faltan N»), confirmación «¿Canjear este premio?»
- [x] Canje: descuenta puntos y da un código LR-XXXX
- [x] Mis canjes (código, premio, fecha, Pendiente/Entregado) e Historial de puntos (+/−)

### 4.9 Mi perfil `/cliente/perfil` (componente común `PaginaPerfil`)
- [x] Avatar, nombre y correo; «Editar perfil» (nombre, apellidos, correo, teléfono) con validaciones
- [x] Fecha de nacimiento y alta (solo lectura)
- [x] «Cambiar contraseña»: actual, nueva (6, mayúscula, número), confirmar

## 5. Monitor

- [x] Inicio `/monitor`: saludo con especialidad, clases de hoy, próxima clase, alumnos de hoy, horas semanales, próxima hora libre; «Mis clases de hoy» con barra de plazas
- [x] Mi horario `/monitor/horario`: cuadrícula semanal 07:00–21:00 con horas ocupadas/libres y hoy resaltado
- [x] Mis clases `/monitor/clases`: filtro por día, barra de plazas, «Ver alumnos» → lista con teléfono y botones Presente / Ausente (marca asistencia)
- [x] Mis alumnos `/monitor/alumnos`: buscador, alumnos con sus clases, nº de clases y asistencias
- [x] Disponibilidad `/monitor/disponibilidad`: horas ocupadas, libres, clases semanales, % de carga y cuadrícula 🔴/🟢
- [x] Notificaciones `/monitor/notificaciones`
- [x] Mi perfil `/monitor/perfil`: datos comunes + especialidad (lista de actividades), horario (6 tramos) y descripción (mín. 20)

## 6. Nutricionista

- [x] Inicio: saludo, especialidad y colegiado; clientes activos, dietas activas, anotaciones de hoy
- [x] Mis clientes: vinculaciones con estado, «Aceptar» solicitudes, dieta vigente, asignar/cambiar dieta, últimas 3 anotaciones del diario
- [x] Dietas: crear dieta (nombre, objetivo, observaciones) y añadir comidas por día (y momento) a cada dieta
- [x] Seguimiento: cumplimiento medio semanal, clientes con dieta, «necesitan revisión»; por cliente barras de los últimos 7 días, «N días sin anotar», % semanal y comentarios
- [x] Mi perfil: datos comunes + nº de colegiado, especialidad, presentación

## 7. Administrador

- [x] Dashboard: clientes, monitores (activos), actividades (salas), reservas hoy (sobre plazas), clases hoy (completas), ocupación %
- [x] Gráficas: reservas por día, evolución de clientes (acumulado), actividades más reservadas, ocupación por actividad
- [x] Clases de hoy (con «Gestionar horarios») y Últimas reservas
- [x] Clientes: buscador, filtro de estado, tabla, ficha (ver), nuevo/editar (validaciones de nombre, correo, teléfono, nacimiento no futuro, alta no anterior a hoy, contraseña), activar/desactivar, eliminar con confirmación
- [x] Monitores: buscador, nuevo/editar (especialidad, horario, descripción, contraseña, estado), activar/desactivar, eliminar (borra sus clases y reservas)
- [x] Nutricionistas: «Asignar plan a un cliente», lista con clientes activos, activar/desactivar, eliminar, asignar cliente
- [x] Actividades: tarjetas con foto, duración, plazas, nivel, estado; nueva/editar (nombre, imagen, descripción ≥15, duración 15–180, capacidad 1–60, nivel, estado); eliminar
- [x] Salas: capacidad, ubicación, equipamiento, nº de clases, Operativa/Cerrada; nueva/editar (nombre tipo «Sala 1», capacidad 1–80, ubicación, equipamiento); eliminar
- [x] Horarios: planificación por día, «+» por día *(adaptado: filtro de día + «Nuevo horario» con ese día ya elegido)*, editar/eliminar; formulario actividad, monitor, sala, día, hora, capacidad; impide mismo monitor o misma sala a la misma hora *(mejorado: tampoco deja clases que se pisen aunque empiecen a distinta hora)*
- [x] Reservas: filtros (cliente, actividad, monitor, estado, fecha) y «Limpiar filtros»; cambiar estado (confirmada, asistió, no asistió, cancelada con confirmación y paso de la lista de espera)
- [x] Premios: recompensas (nueva, editar, activar/desactivar) y canjes con buscador de código y «Marcar entregado»
- [x] Estadísticas: reservas/día, /semana, totales, ocupación media, asistencia, cancelaciones; reservas por día, horarios con mayor demanda, actividades populares, estado de las reservas, clientes nuevos por mes
- [x] Configuración: datos del centro, Mi cuenta (editar y cambiar contraseña), notificaciones del admin con «Marcar todas como leídas», «Restablecer datos» de demostración

## 8. Funciones de servidor que no existen en el móvil

- [x] Correos reales (Gmail) de reserva, cancelación, plaza liberada y recuperación → recuperación: correo real por Gmail (SMTP); reserva, cancelación y plaza liberada: notificaciones dentro de la app
- [x] Tarea programada que da los puntos (`otorgar_puntos`) → se ejecuta al iniciar sesión y al abrir el panel del cliente
- [x] Seguridad por filas (RLS) y bloqueo de acceso directo → cada pantalla comprueba el rol del usuario logado
- [x] Contraseñas guardadas por Supabase Auth (cifradas) → `utilidades/Cifrado.java`: SHA-256 con sal al azar por contraseña
