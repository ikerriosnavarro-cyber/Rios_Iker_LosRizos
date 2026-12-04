package com.losrizos.api.servicio;

import static com.losrizos.api.servicio.AuthServicio.BCRYPT;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;

/**
 * Mete los mismos datos de ejemplo que DBHelper.datosDeEjemplo en la app, para que el móvil
 * enseñe lo mismo con SQLite que con la API.
 * <p>Lo hago en Java y no en un data.sql porque:</p>
 * <ul>
 *   <li>las contraseñas se tienen que guardar cifradas con BCrypt (no se pueden escribir a mano en el SQL),</li>
 *   <li>las fechas de las clases y reservas dependen de la semana en la que se arranque,</li>
 *   <li>y las reservas "al azar" salen de un Random con semilla fija, igual que en la app.</li>
 * </ul>
 * Solo se ejecuta si la tabla usuarios está vacía (o si el administrador restablece los datos).
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class DatosEjemplo implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DatosEjemplo.class);

    /** Tablas en el orden en que se vacían al restablecer. */
    private static final String TABLAS = "sesiones, recuperaciones, configuracion, movimientos_puntos, canjes, recompensas, "
            + "seguimientos_nutricion, cumplimiento_dieta, diario_comidas, asignaciones_dieta, dieta_comidas, dietas, "
            + "vinculos_nutricion, notificaciones, espera, reservas, clases, salas, actividades, nutricionistas, monitores, "
            + "clientes, user_roles, usuarios";

    private final Bd bd;
    private final TransactionTemplate transaccion;
    private final boolean activado;

    /**
     * @param bd base de datos
     * @param transaccion para cargar todo en una transacción al arrancar
     * @param activado propiedad losrizos.datos-ejemplo
     */
    public DatosEjemplo(Bd bd, TransactionTemplate transaccion, @Value("${losrizos.datos-ejemplo:true}") boolean activado) {
        this.bd = bd;
        this.transaccion = transaccion;
        this.activado = activado;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (activado && bd.numero("SELECT COUNT(*) FROM usuarios") == 0) {
            LOG.info("La base de datos está vacía: meto los datos de ejemplo...");
            // Todo en una transacción: si algo falla no se queda a medias
            transaccion.executeWithoutResult(estado -> cargarSinTransaccion());
            LOG.info("Datos de ejemplo cargados.");
        }
    }

    /** Borra todo y vuelve a los datos de ejemplo (Configuración → Restablecer datos). */
    @Transactional
    public void restablecer() {
        bd.ejecutar("TRUNCATE " + TABLAS + " RESTART IDENTITY CASCADE");
        cargarSinTransaccion();
    }

    private void usuario(long id, String email, String pass, String rol, String nombre, String apellidos, String telefono, String estado) {
        bd.ejecutar("INSERT INTO usuarios (id, email, password, rol, nombre, apellidos, telefono, estado) VALUES (?,?,?,?,?,?,?,?)",
                id, email, BCRYPT.encode(pass), rol, nombre, apellidos, telefono, estado);
        bd.ejecutar("INSERT INTO user_roles (user_id, role) VALUES (?, ?)", id, rol);
    }

    private static String sinTildes(String s) {
        return s.toLowerCase(Locale.ROOT).replace("á", "a").replace("é", "e").replace("í", "i")
                .replace("ó", "o").replace("ú", "u").replace("ñ", "n");
    }

    private static String dos(int n) {
        return n < 10 ? "0" + n : "" + n;
    }

    private void cargarSinTransaccion() {
        Random r = new Random(20260917); // misma semilla que la app: salen los mismos datos
        LocalDateTime ahora = Fechas.ahora();

        // ---- Administradora
        usuario(1, "admin@losrizos.com", "admin123", "admin", "Laura", "Martín Vega", "611200340", "activo");

        // ---- Monitores (8)
        String[][] monitores = {
                {"Carlos", "García Ruiz", "Spinning y ciclo indoor", "Lunes a viernes, 09:00 - 18:00"},
                {"Ana", "Torres Gil", "Yoga y Pilates", "Lunes a viernes, 08:00 - 15:00"},
                {"Diego", "Soto Ramos", "CrossFit y funcional", "Lunes a sábado, 10:00 - 20:00"},
                {"Marta", "Ruiz Navarro", "Zumba y baile fitness", "Martes a sábado, 16:00 - 22:00"},
                {"Sergio", "Domínguez Gil", "Boxeo y defensa personal", "Lunes a viernes, 15:00 - 22:00"},
                {"Elena", "Vázquez Moreno", "GAP y tonificación", "Lunes a viernes, 09:00 - 17:00"},
                {"Pablo", "Muñoz Romero", "Body Pump y musculación", "Lunes a viernes, 11:00 - 20:00"},
                {"Nuria", "Gómez Pérez", "Aquagym y natación", "Miércoles a domingo, 08:00 - 16:00"}};
        for (int i = 0; i < monitores.length; i++) {
            String[] m = monitores[i];
            String email = i == 0 ? "monitor@losrizos.com" : sinTildes(m[0]) + "." + sinTildes(m[1].split(" ")[0]) + "@losrizos.com";
            usuario(10 + i, email, "monitor123", "monitor", m[0], m[1], "62" + i + "100" + (200 + i * 7), i == 7 ? "inactivo" : "activo");
            bd.ejecutar("INSERT INTO monitores (id, usuario_id, especialidad, descripcion, horario) VALUES (?,?,?,?,?)", i + 1, 10 + i, m[2],
                    "Monitor especializado en " + m[2].toLowerCase(Locale.ROOT) + " con amplia experiencia en clases dirigidas.", m[3]);
        }

        // ---- Clientes (30)
        String[] chicos = {"Javier", "Carlos", "Miguel", "Alejandro", "Pablo", "Sergio", "Daniel", "Adrián", "Rubén", "Iván",
                "Óscar", "Hugo", "Álvaro", "Marcos", "Raúl"};
        String[] chicas = {"María", "Lucía", "Carmen", "Laura", "Marta", "Ana", "Elena", "Sara", "Paula", "Cristina",
                "Beatriz", "Nuria", "Irene", "Rocío", "Alba"};
        String[] apellidos = {"García", "López", "Martínez", "Sánchez", "Rodríguez", "Fernández", "Gómez", "Pérez", "Ruiz",
                "Díaz", "Moreno", "Muñoz", "Álvarez", "Romero", "Navarro", "Torres", "Domínguez", "Vázquez", "Ramos", "Gil"};
        int numClientes = 30;
        for (int i = 0; i < numClientes; i++) {
            String nombre = i % 2 == 0 ? chicos[(i / 2) % chicos.length] : chicas[(i / 2) % chicas.length];
            String ap1 = apellidos[(i * 3) % apellidos.length];
            String ap2 = apellidos[(i * 7 + 5) % apellidos.length];
            String email = i == 0 ? "cliente@losrizos.com" : sinTildes(nombre) + "." + sinTildes(ap1) + i + "@correo.es";
            usuario(100 + i, email, "cliente123", "cliente", nombre, ap1 + " " + ap2,
                    "6" + (10 + i) + "" + (100 + i) + "" + (200 + i * 3), i % 11 == 7 ? "inactivo" : "activo");
            String nacimiento = (1975 + r.nextInt(30)) + "-" + dos(1 + r.nextInt(12)) + "-" + dos(1 + r.nextInt(28));
            String alta = "2026-" + dos(1 + r.nextInt(11)) + "-" + dos(1 + r.nextInt(27));
            bd.ejecutar("INSERT INTO clientes (id, usuario_id, fecha_nacimiento, fecha_alta) VALUES (?,?,?,?)",
                    i + 1, 100 + i, LocalDate.parse(nacimiento), LocalDate.parse(alta));
        }

        // ---- Nutricionistas (2)
        usuario(200, "nutricionista@losrizos.com", "Nutri123", "nutricionista", "Irene", "Lozano Prieto", "633445566", "activo");
        usuario(201, "jorge.nutri@losrizos.com", "Nutri123", "nutricionista", "Jorge", "Herrera Sanz", "644556677", "activo");
        bd.ejecutar("INSERT INTO nutricionistas (id, usuario_id, numero_colegiado, especialidad, presentacion, creado_en) VALUES "
                + "(1, 200, 'AR00123', 'Nutrición deportiva', 'Ayudo a deportistas a comer mejor para rendir más y recuperarse antes, "
                + "sin dietas imposibles.', ?)", ahora);
        bd.ejecutar("INSERT INTO nutricionistas (id, usuario_id, numero_colegiado, especialidad, presentacion, creado_en) VALUES "
                + "(2, 201, 'AR00456', 'Pérdida de peso y hábitos', 'Planes sencillos y realistas para perder grasa y crear hábitos "
                + "que duren toda la vida.', ?)", ahora);

        // ---- Actividades (10)
        Object[][] actividades = {
                {"Spinning", "Ciclo indoor de alta intensidad con música y trabajo por intervalos.", 50, 15, "Intermedio", "spinning"},
                {"Yoga", "Sesión de posturas, respiración y relajación para mejorar la flexibilidad.", 60, 18, "Principiante", "yoga"},
                {"Pilates", "Trabajo de core, control postural y fuerza profunda sobre colchoneta.", 55, 16, "Principiante", "pilates"},
                {"CrossFit", "Entrenamiento funcional de alta intensidad con cargas y cronómetro.", 60, 14, "Avanzado", "crossfit"},
                {"Zumba", "Clase de baile fitness con ritmos latinos y coreografías sencillas.", 50, 25, "Principiante", "zumba"},
                {"Entrenamiento funcional", "Circuitos de fuerza y movilidad con el propio peso corporal.", 45, 20, "Intermedio", "funcional"},
                {"GAP", "Glúteos, abdomen y piernas: tonificación localizada del tren inferior.", 45, 20, "Intermedio", "gap"},
                {"Body Pump", "Trabajo de fuerza con barra guiada y repeticiones altas.", 55, 18, "Intermedio", "bodypump"},
                {"Boxeo", "Técnica de golpeo, trabajo de saco y acondicionamiento físico.", 60, 12, "Avanzado", "boxeo"},
                {"Aquagym", "Ejercicio aeróbico en piscina, de bajo impacto articular.", 45, 20, "Principiante", "aquagym"}};
        for (int i = 0; i < actividades.length; i++) {
            Object[] a = actividades[i];
            bd.ejecutar("INSERT INTO actividades (id, nombre, descripcion, duracion, capacidad_maxima, nivel, imagen, estado) "
                    + "VALUES (?,?,?,?,?,?,?,'activo')", i + 1, a[0], a[1], a[2], a[3], a[4], a[5]);
        }

        // ---- Salas (6)
        Object[][] salas = {
                {"Sala 1", 20, "Planta baja", "Colchonetas, espejos, equipo de sonido"},
                {"Sala 2", 25, "Planta baja", "Step, mancuernas, proyector"},
                {"Sala de musculación", 30, "Planta 1", "Máquinas guiadas, peso libre, racks"},
                {"Sala de spinning", 15, "Planta 1", "15 bicicletas indoor, pantalla e iluminación"},
                {"Sala de actividades dirigidas", 28, "Planta 2", "Suelo técnico, barras, bosus"},
                {"Piscina climatizada", 20, "Sótano", "3 calles, material de flotación"}};
        for (int i = 0; i < salas.length; i++) {
            Object[] s = salas[i];
            bd.ejecutar("INSERT INTO salas (id, nombre, capacidad, ubicacion, equipamiento, estado) VALUES (?,?,?,?,?,'activo')",
                    i + 1, s[0], s[1], s[2], s[3]);
        }

        // ---- Clases de la semana: {día, hora, actividad, monitor, sala}
        Object[][] plantilla = {
                {1, "09:00", 1, 1, 4}, {1, "10:30", 2, 2, 1}, {1, "12:00", 3, 2, 1}, {1, "17:00", 4, 3, 3}, {1, "18:00", 1, 1, 4}, {1, "19:00", 5, 4, 5},
                {2, "09:00", 6, 3, 5}, {2, "10:30", 2, 2, 1}, {2, "12:00", 10, 8, 6}, {2, "17:00", 7, 6, 2}, {2, "18:00", 9, 5, 3}, {2, "19:00", 1, 1, 4},
                {3, "09:00", 1, 1, 4}, {3, "10:30", 3, 2, 1}, {3, "12:00", 8, 7, 3}, {3, "17:00", 5, 4, 5}, {3, "18:00", 4, 3, 3}, {3, "19:00", 2, 2, 1},
                {4, "09:00", 6, 3, 5}, {4, "10:30", 7, 6, 2}, {4, "12:00", 10, 8, 6}, {4, "17:00", 8, 7, 3}, {4, "18:00", 1, 1, 4}, {4, "19:00", 9, 5, 2},
                {5, "09:00", 2, 2, 1}, {5, "10:30", 1, 1, 4}, {5, "12:00", 6, 3, 5}, {5, "17:00", 5, 4, 5}, {5, "18:00", 4, 3, 3}, {5, "19:00", 7, 6, 2},
                {6, "10:00", 1, 1, 4}, {6, "11:30", 5, 4, 5}, {6, "13:00", 2, 2, 1},
                {7, "10:00", 10, 8, 6}, {7, "11:30", 6, 3, 5}};
        int[] capacidadSala = {0, 20, 25, 30, 15, 28, 20};
        List<Integer> capacidades = new ArrayList<>();
        for (int i = 0; i < plantilla.length; i++) {
            Object[] p = plantilla[i];
            int dia = (int) p[0];
            LocalTime hora = LocalTime.parse((String) p[1]);
            int act = (int) p[2];
            int duracion = (int) actividades[act - 1][2];
            int capacidad = Math.min((int) actividades[act - 1][3], capacidadSala[(int) p[4]]);
            capacidades.add(capacidad);
            bd.ejecutar("INSERT INTO clases (id, actividad_id, monitor_id, sala_id, dia_semana, hora_inicio, hora_fin, fecha, capacidad) "
                    + "VALUES (?,?,?,?,?,?,?,?,?)", i + 1, act, p[3], p[4], dia, hora, hora.plusMinutes(duracion), Fechas.fechaDeDia(dia), capacidad);
        }

        // ---- Reservas y lista de espera (al azar, pero siempre igual)
        int[] clasesDemo = {1, 6, 13, 23, 25};
        for (int clase = 1; clase <= plantilla.length; clase++) {
            int capacidad = capacidades.get(clase - 1);
            boolean llena = (clase - 1) % 7 == 3;
            int objetivo = llena ? capacidad : (int) (capacidad * (0.35 + r.nextDouble() * 0.5));
            for (int c : clasesDemo) {
                if (c == clase) objetivo = Math.min(objetivo, capacidad - 1);
            }
            List<Integer> usados = new ArrayList<>();
            usados.add(1); // el cliente de demostración va aparte
            for (int n = 0; n < objetivo; n++) {
                int cliente = clienteLibre(r, usados, numClientes);
                if (cliente == 0) break;
                bd.ejecutar("INSERT INTO reservas (cliente_id, clase_id, estado, creada_en) VALUES (?,?,'confirmada',?)", cliente, clase, ahora);
            }
            if (llena) {
                for (int n = 0; n < 2; n++) {
                    int cliente = clienteLibre(r, usados, numClientes);
                    if (cliente == 0) break;
                    // un segundo más cada uno para que el orden de la cola sea el mismo que en la app
                    bd.ejecutar("INSERT INTO espera (cliente_id, clase_id, creada_en) VALUES (?,?,?)", cliente, clase, ahora.plusSeconds(n + 1L));
                }
            }
        }
        for (int c : clasesDemo) {
            bd.ejecutar("INSERT INTO reservas (cliente_id, clase_id, estado, creada_en) VALUES (1,?,'confirmada',?)", c, ahora);
        }
        bd.ejecutar("INSERT INTO espera (cliente_id, clase_id, creada_en) VALUES (1, 4, ?)", ahora);

        // ---- Notificaciones
        Object[][] avisos = {
                {100, "Reserva confirmada", "Tu reserva de Spinning ha sido confirmada.", "exito", false},
                {100, "Plaza disponible", "Una plaza de Yoga está disponible.", "info", false},
                {100, "Tu clase empieza pronto", "Tu clase comienza dentro de 1 hora.", "aviso", true},
                {10, "Nuevo alumno inscrito", "Javier García se ha inscrito en tu clase de Spinning.", "info", false},
                {10, "Clase completa", "Tu clase de Spinning del jueves ha alcanzado el aforo máximo.", "aviso", false},
                {1, "Ocupación alta", "La sala de spinning supera el 90 % de ocupación esta semana.", "aviso", false},
                {1, "Nuevos clientes", "Se han dado de alta 5 clientes nuevos esta semana.", "exito", false},
                {1, "Cancelaciones", "Se han registrado 3 cancelaciones en las últimas 24 horas.", "info", true},
                {200, "Nueva solicitud", "María Sánchez quiere empezar un seguimiento contigo.", "info", false}};
        for (Object[] a : avisos) {
            bd.ejecutar("INSERT INTO notificaciones (usuario_id, titulo, mensaje, tipo, leida, creada_en) VALUES (?,?,?,?,?,?)",
                    a[0], a[1], a[2], a[3], a[4], ahora);
        }

        // ---- Premios
        Object[][] recompensas = {
                {"Batido de proteínas", "Un batido a elegir en la barra del centro.", 500},
                {"Un día gratis con un amigo", "Trae a quien quieras a entrenar contigo un día.", 1000},
                {"Toalla Los Rizos", "Toalla de microfibra con el logo del centro.", 1500},
                {"Botella deportiva + camiseta", "Pack con botella de 750 ml y camiseta técnica.", 2500},
                {"Sesión de entrenamiento personal", "Una hora con el monitor que elijas.", 4000},
                {"Un mes gratis", "La cuota de un mes completo te sale gratis.", 6000}};
        for (Object[] p : recompensas) {
            bd.ejecutar("INSERT INTO recompensas (nombre, descripcion, puntos, activa, creada_en) VALUES (?,?,?,true,?)", p[0], p[1], p[2], ahora);
        }
        Object[][] historial = {{"Yoga", 100, 21}, {"Spinning", 83, 19}, {"Pilates", 92, 14}, {"Body Pump", 92, 12},
                {"Zumba", 83, 9}, {"Yoga", 100, 8}, {"Spinning", 83, 7}, {"Boxeo", 100, 5}, {"Pilates", 92, 3}, {"GAP", 75, 2}};
        for (Object[] h : historial) {
            bd.ejecutar("INSERT INTO movimientos_puntos (cliente_id, puntos, motivo, fecha) VALUES (1,?,?,?)", h[1], h[0], Fechas.haceDias((int) h[2]));
        }

        // ---- Nutrición: el cliente 1 sigue a Irene, el 2 lo ha solicitado y el 4 también la sigue
        bd.ejecutar("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, creado_en) VALUES (1,1,'activo',?,?)",
                Fechas.haceDias(20), ahora);
        bd.ejecutar("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, creado_en) VALUES (2,1,'solicitado',?,?)",
                Fechas.hoy(), ahora);
        bd.ejecutar("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, creado_en) VALUES (4,1,'activo',?,?)",
                Fechas.haceDias(10), ahora);
        long dieta1 = bd.insertar("INSERT INTO dietas (nutricionista_id, nombre, objetivo, observaciones, estado, creada_en) VALUES "
                + "(1, 'Plan rendimiento', 'Ganar energía para entrenar 4 días a la semana', 'Beber 2 litros de agua al día.', 'activa', ?) "
                + "RETURNING id", ahora);
        long dieta2 = bd.insertar("INSERT INTO dietas (nutricionista_id, nombre, objetivo, observaciones, estado, creada_en) VALUES "
                + "(1, 'Plan definición', 'Perder grasa manteniendo el músculo', 'Evitar ultraprocesados y bebidas azucaradas.', 'activa', ?) "
                + "RETURNING id", ahora);
        String[][] comidas = {
                {"Desayuno", "Avena con leche y plátano", "60 g avena, 250 ml leche"},
                {"Comida", "Arroz con pollo y verduras", "80 g arroz, 150 g pollo"},
                {"Merienda", "Yogur natural con nueces", "1 yogur, 20 g nueces"},
                {"Cena", "Tortilla francesa y ensalada", "2 huevos, ensalada al gusto"}};
        long[][] idsComida = new long[8][4]; // [día][comida]
        for (int dia = 1; dia <= 7; dia++) {
            for (int k = 0; k < comidas.length; k++) {
                idsComida[dia][k] = bd.insertar("INSERT INTO dieta_comidas (dieta_id, dia_semana, momento, alimentos, cantidades, indicaciones) "
                        + "VALUES (?,?,?,?,?,'') RETURNING id", dieta1, dia, comidas[k][0], comidas[k][1], comidas[k][2]);
            }
        }
        bd.ejecutar("INSERT INTO dieta_comidas (dieta_id, dia_semana, momento, alimentos, cantidades, indicaciones) VALUES "
                + "(?, 1, 'Comida', 'Merluza a la plancha con patata cocida', '200 g merluza, 150 g patata', '')", dieta2);
        long asignacion1 = bd.insertar("INSERT INTO asignaciones_dieta (cliente_id, nutricionista_id, dieta_id, fecha_inicio, estado, creada_en) "
                + "VALUES (1, 1, ?, ?, 'vigente', ?) RETURNING id", dieta1, Fechas.haceDias(14), ahora);
        bd.ejecutar("INSERT INTO asignaciones_dieta (cliente_id, nutricionista_id, dieta_id, fecha_inicio, estado, creada_en) "
                + "VALUES (4, 1, ?, ?, 'vigente', ?)", dieta2, Fechas.haceDias(7), ahora);
        bd.ejecutar("INSERT INTO diario_comidas (cliente_id, fecha, momento, alimentos, cantidades, comentario, creada_en) VALUES "
                + "(1, ?, 'Desayuno', 'Tostadas con tomate y café', '2 tostadas', 'Con prisa', ?)", Fechas.haceDias(1), ahora);
        bd.ejecutar("INSERT INTO diario_comidas (cliente_id, fecha, momento, alimentos, cantidades, comentario, creada_en) VALUES "
                + "(1, ?, 'Comida', 'Lentejas con verduras', '1 plato', '', ?)", Fechas.haceDias(1), ahora);
        // Comidas marcadas como hechas los últimos 3 días (las 3 primeras de cada día)
        for (int d = 1; d <= 3; d++) {
            LocalDate fecha = Fechas.haceDias(d);
            int dia = fecha.getDayOfWeek().getValue();
            for (int k = 0; k < 3; k++) {
                bd.ejecutar("INSERT INTO cumplimiento_dieta (asignacion_id, comida_id, fecha, cumplida, comentario) VALUES (?,?,?,true,'')",
                        asignacion1, idsComida[dia][k], fecha);
            }
        }
        bd.ejecutar("INSERT INTO seguimientos_nutricion (cliente_id, nutricionista_id, comentario, creado_en) VALUES "
                + "(1, 1, 'Muy bien la primera semana. Intenta no saltarte la merienda los días de clase.', ?)", ahora);

        // ---- Datos del centro
        bd.ejecutar("INSERT INTO configuracion (clave, valor) VALUES ('nombre', 'Centro deportivo Los Rizos'), "
                + "('correo', 'info@losrizos.com'), ('telefono', '955 123 456'), ('horario', '07:00 – 22:00'), ('semana', ?)",
                Fechas.fechaDeDia(1).toString());

        // Como he metido algunos id a mano, pongo los contadores (secuencias) detrás del último id
        for (String t : List.of("usuarios", "monitores", "clientes", "nutricionistas", "actividades", "salas", "clases")) {
            bd.texto("SELECT setval(pg_get_serial_sequence('" + t + "', 'id'), (SELECT MAX(id) FROM " + t + "))");
        }
    }

    /** Un cliente al azar que no esté ya en la lista (0 si no encuentra), igual que en DBHelper. */
    private static int clienteLibre(Random r, List<Integer> usados, int total) {
        for (int intento = 0; intento < 60; intento++) {
            int c = 1 + r.nextInt(total);
            if (!usados.contains(c)) {
                usados.add(c);
                return c;
            }
        }
        return 0;
    }
}
