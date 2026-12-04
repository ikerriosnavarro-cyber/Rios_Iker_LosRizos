package com.example.rios_iker_losrizos.bbdd;

import java.util.Locale;
import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.rios_iker_losrizos.utilidades.Cifrado;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;
import java.util.Random;

/**
 * Crea la base de datos losrizos.db con las tablas de las migraciones de Supabase y del diagrama E-R
 * y la rellena con datos de ejemplo (los mismos que la web).
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class DBHelper extends SQLiteOpenHelper {

    public static final String NOMBRE = "losrizos.db";
    // Versión 2: las contraseñas pasan a guardarse cifradas. Al subir la versión, onUpgrade
    // vuelve a crear la base de datos con los datos de ejemplo.
    private static final int VERSION = 2;

    /**
     * Abre (o crea) el archivo losrizos.db.
     * @param context contexto de la app
     */
    public DBHelper(Context context) {
        super(context, NOMBRE, null, VERSION);
    }

    private static DBHelper unico;

    /**
     * Toda la app usa la misma conexión. Así, cuando la sincronización con la API escribe
     * en otro hilo, las pantallas esperan a que acabe en vez de dar "database is locked".
     * @param context contexto
     * @return el DBHelper compartido
     */
    public static synchronized DBHelper de(Context context) {
        if (unico == null) unico = new DBHelper(context.getApplicationContext());
        return unico;
    }

    /**
     * Activa las claves foráneas (en SQLite vienen apagadas por defecto)
     */
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        crearTablas(db);
        datosDeEjemplo(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        borrarTodo(db);
        onCreate(db);
    }

    /**
     * Lo usa el administrador en Configuración para volver a los datos de ejemplo
     */
    public void reiniciar() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            borrarTodo(db);
            onCreate(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Se borran en orden inverso (primero las tablas que apuntan a otras)
     */
    private void borrarTodo(SQLiteDatabase db) {
        db.execSQL("PRAGMA foreign_keys = OFF");
        String[] tablas = {"sesiones", "recuperaciones", "movimientos_puntos", "canjes", "recompensas",
                "seguimientos_nutricion", "cumplimiento_dieta", "diario_comidas", "asignaciones_dieta",
                "dieta_comidas", "dietas", "vinculos_nutricion", "notificaciones", "espera", "reservas",
                "clases", "salas", "actividades", "nutricionistas", "monitores", "clientes", "user_roles",
                "usuarios", "configuracion"};
        for (String t : tablas) db.execSQL("DROP TABLE IF EXISTS " + t);
        db.execSQL("PRAGMA foreign_keys = ON");
    }

    /**
     * Las 24 tablas, igual que las migraciones de Supabase y el diagrama E-R
     */
    private void crearTablas(SQLiteDatabase db) {
        // ---------- Usuarios y roles ----------
        db.execSQL("CREATE TABLE usuarios ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "email TEXT NOT NULL UNIQUE, "
                + "password TEXT NOT NULL, "
                + "rol TEXT NOT NULL CHECK (rol IN ('admin','monitor','cliente','nutricionista')), "
                + "nombre TEXT NOT NULL, "
                + "apellidos TEXT NOT NULL, "
                + "telefono TEXT NOT NULL DEFAULT '', "
                + "estado TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('activo','inactivo')))");
        // En la web el rol "de verdad" está en user_roles (usuarios.rol quedó como antiguo)
        db.execSQL("CREATE TABLE user_roles ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE, "
                + "role TEXT NOT NULL CHECK (role IN ('admin','monitor','cliente','nutricionista')), "
                + "UNIQUE (user_id, role))");
        db.execSQL("CREATE TABLE clientes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "usuario_id INTEGER NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE, "
                + "fecha_nacimiento TEXT, "
                + "fecha_alta TEXT NOT NULL)");
        db.execSQL("CREATE TABLE monitores ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "usuario_id INTEGER NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE, "
                + "especialidad TEXT NOT NULL DEFAULT '', "
                + "descripcion TEXT NOT NULL DEFAULT '', "
                + "horario TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE TABLE nutricionistas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "usuario_id INTEGER NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE, "
                + "numero_colegiado TEXT NOT NULL UNIQUE, "
                + "especialidad TEXT NOT NULL, "
                + "presentacion TEXT NOT NULL DEFAULT '', "
                + "creado_en TEXT NOT NULL)");

        // ---------- Centro: actividades, salas y clases ----------
        db.execSQL("CREATE TABLE actividades ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nombre TEXT NOT NULL, "
                + "descripcion TEXT NOT NULL DEFAULT '', "
                + "duracion INTEGER NOT NULL DEFAULT 45 CHECK (duracion BETWEEN 15 AND 180), "
                + "capacidad_maxima INTEGER NOT NULL DEFAULT 20 CHECK (capacidad_maxima BETWEEN 1 AND 60), "
                + "nivel TEXT NOT NULL DEFAULT 'Principiante' CHECK (nivel IN ('Principiante','Intermedio','Avanzado')), "
                + "imagen TEXT NOT NULL DEFAULT '', "
                + "estado TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('activo','inactivo')))");
        db.execSQL("CREATE TABLE salas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nombre TEXT NOT NULL, "
                + "capacidad INTEGER NOT NULL DEFAULT 20 CHECK (capacidad BETWEEN 1 AND 80), "
                + "ubicacion TEXT NOT NULL DEFAULT '', "
                + "equipamiento TEXT NOT NULL DEFAULT '', "
                + "estado TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('activo','inactivo')))");
        db.execSQL("CREATE TABLE clases ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "actividad_id INTEGER NOT NULL REFERENCES actividades(id) ON DELETE CASCADE, "
                + "monitor_id INTEGER NOT NULL REFERENCES monitores(id) ON DELETE CASCADE, "
                + "sala_id INTEGER NOT NULL REFERENCES salas(id) ON DELETE CASCADE, "
                + "dia_semana INTEGER NOT NULL CHECK (dia_semana BETWEEN 1 AND 7), "
                + "hora_inicio TEXT NOT NULL, "
                + "hora_fin TEXT NOT NULL, "
                + "fecha TEXT NOT NULL, "
                + "capacidad INTEGER NOT NULL DEFAULT 20 CHECK (capacidad > 0))");
        db.execSQL("CREATE TABLE reservas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "clase_id INTEGER NOT NULL REFERENCES clases(id) ON DELETE CASCADE, "
                + "estado TEXT NOT NULL DEFAULT 'confirmada' CHECK (estado IN ('confirmada','cancelada','asistio','no_asistio')), "
                + "creada_en TEXT NOT NULL)");
        db.execSQL("CREATE TABLE espera ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "clase_id INTEGER NOT NULL REFERENCES clases(id) ON DELETE CASCADE, "
                + "creada_en TEXT NOT NULL, "
                + "UNIQUE (cliente_id, clase_id))");
        db.execSQL("CREATE TABLE notificaciones ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE, "
                + "titulo TEXT NOT NULL, "
                + "mensaje TEXT NOT NULL DEFAULT '', "
                + "tipo TEXT NOT NULL DEFAULT 'info' CHECK (tipo IN ('exito','info','aviso','error')), "
                + "leida INTEGER NOT NULL DEFAULT 0 CHECK (leida IN (0,1)), "
                + "creada_en TEXT NOT NULL)");

        // ---------- Nutrición ----------
        db.execSQL("CREATE TABLE vinculos_nutricion ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "nutricionista_id INTEGER NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE, "
                + "estado TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('solicitado','activo','finalizado')), "
                + "inicio TEXT NOT NULL, "
                + "fin TEXT, "
                + "creado_en TEXT NOT NULL)");
        // Un cliente solo puede tener un nutricionista a la vez
        db.execSQL("CREATE UNIQUE INDEX vinculo_activo_cliente ON vinculos_nutricion(cliente_id) "
                + "WHERE estado IN ('solicitado','activo')");
        db.execSQL("CREATE TABLE dietas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nutricionista_id INTEGER NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE, "
                + "nombre TEXT NOT NULL, "
                + "objetivo TEXT NOT NULL DEFAULT '', "
                + "observaciones TEXT NOT NULL DEFAULT '', "
                + "estado TEXT NOT NULL DEFAULT 'activa' CHECK (estado IN ('activa','archivada')), "
                + "creada_en TEXT NOT NULL)");
        db.execSQL("CREATE TABLE dieta_comidas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "dieta_id INTEGER NOT NULL REFERENCES dietas(id) ON DELETE CASCADE, "
                + "dia_semana INTEGER NOT NULL CHECK (dia_semana BETWEEN 1 AND 7), "
                + "momento TEXT NOT NULL CHECK (momento IN ('Desayuno','Media mañana','Comida','Merienda','Cena')), "
                + "alimentos TEXT NOT NULL, "
                + "cantidades TEXT NOT NULL DEFAULT '', "
                + "indicaciones TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE TABLE asignaciones_dieta ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "nutricionista_id INTEGER NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE, "
                + "dieta_id INTEGER NOT NULL REFERENCES dietas(id) ON DELETE CASCADE, "
                + "fecha_inicio TEXT NOT NULL, "
                + "fecha_fin TEXT, "
                + "estado TEXT NOT NULL DEFAULT 'vigente' CHECK (estado IN ('vigente','finalizada')), "
                + "creada_en TEXT NOT NULL)");
        // Un cliente solo tiene una dieta vigente
        db.execSQL("CREATE UNIQUE INDEX asignacion_vigente_cliente ON asignaciones_dieta(cliente_id) "
                + "WHERE estado = 'vigente'");
        db.execSQL("CREATE TABLE diario_comidas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "fecha TEXT NOT NULL, "
                + "momento TEXT NOT NULL CHECK (momento IN ('Desayuno','Media mañana','Comida','Merienda','Cena','Otro')), "
                + "alimentos TEXT NOT NULL, "
                + "cantidades TEXT NOT NULL DEFAULT '', "
                + "comentario TEXT NOT NULL DEFAULT '', "
                + "creada_en TEXT NOT NULL)");
        db.execSQL("CREATE TABLE cumplimiento_dieta ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "asignacion_id INTEGER NOT NULL REFERENCES asignaciones_dieta(id) ON DELETE CASCADE, "
                + "comida_id INTEGER NOT NULL REFERENCES dieta_comidas(id) ON DELETE CASCADE, "
                + "fecha TEXT NOT NULL, "
                + "cumplida INTEGER NOT NULL DEFAULT 0 CHECK (cumplida IN (0,1)), "
                + "comentario TEXT NOT NULL DEFAULT '', "
                + "UNIQUE (asignacion_id, comida_id, fecha))");
        db.execSQL("CREATE TABLE seguimientos_nutricion ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "nutricionista_id INTEGER NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE, "
                + "comentario TEXT NOT NULL, "
                + "creado_en TEXT NOT NULL)");

        // ---------- Retos y premios ----------
        db.execSQL("CREATE TABLE recompensas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nombre TEXT NOT NULL, "
                + "descripcion TEXT NOT NULL DEFAULT '', "
                + "puntos INTEGER NOT NULL CHECK (puntos > 0), "
                + "activa INTEGER NOT NULL DEFAULT 1 CHECK (activa IN (0,1)), "
                + "creada_en TEXT NOT NULL)");
        db.execSQL("CREATE TABLE canjes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "recompensa_id INTEGER NOT NULL REFERENCES recompensas(id) ON DELETE CASCADE, "
                + "puntos INTEGER NOT NULL, "
                + "codigo TEXT NOT NULL UNIQUE, "
                + "estado TEXT NOT NULL DEFAULT 'pendiente' CHECK (estado IN ('pendiente','entregado')), "
                + "creado_en TEXT NOT NULL)");
        // reserva_id es UNIQUE: una reserva solo da puntos una vez
        db.execSQL("CREATE TABLE movimientos_puntos ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "cliente_id INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE, "
                + "reserva_id INTEGER UNIQUE REFERENCES reservas(id) ON DELETE SET NULL, "
                + "canje_id INTEGER REFERENCES canjes(id) ON DELETE SET NULL, "
                + "puntos INTEGER NOT NULL, "
                + "motivo TEXT NOT NULL DEFAULT '', "
                + "fecha TEXT NOT NULL)");

        // ---------- Acceso ----------
        db.execSQL("CREATE TABLE recuperaciones ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE, "
                + "token TEXT NOT NULL UNIQUE, "
                + "caduca_en INTEGER NOT NULL, " // milisegundos (ahora + 30 minutos)
                + "usada INTEGER NOT NULL DEFAULT 0 CHECK (usada IN (0,1)), "
                + "creada_en TEXT NOT NULL)");
        db.execSQL("CREATE TABLE sesiones ("
                + "token TEXT PRIMARY KEY, "
                + "usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE, "
                + "creada_en TEXT NOT NULL, "
                + "caduca_en INTEGER NOT NULL)"); // milisegundos (ahora + 30 días)
        // Datos del centro que se ven en Configuración
        db.execSQL("CREATE TABLE configuracion (clave TEXT PRIMARY KEY, valor TEXT NOT NULL)");

        // Índices (los mismos que la web) para que las búsquedas vayan rápidas
        db.execSQL("CREATE INDEX idx_clases_monitor ON clases(monitor_id)");
        db.execSQL("CREATE INDEX idx_clases_sala ON clases(sala_id)");
        db.execSQL("CREATE INDEX idx_reservas_cliente ON reservas(cliente_id)");
        db.execSQL("CREATE INDEX idx_reservas_clase ON reservas(clase_id)");
        db.execSQL("CREATE INDEX idx_espera_clase ON espera(clase_id)");
        db.execSQL("CREATE INDEX idx_notificaciones_usuario ON notificaciones(usuario_id)");
        db.execSQL("CREATE INDEX idx_movimientos_cliente ON movimientos_puntos(cliente_id)");
        db.execSQL("CREATE INDEX idx_diario_cliente ON diario_comidas(cliente_id, fecha)");
    }

    // ------------------------------------------------------------------
    // DATOS DE EJEMPLO
    // ------------------------------------------------------------------

    private void usuario(SQLiteDatabase db, int id, String email, String pass, String rol, String nombre,
                         String apellidos, String telefono, String estado) {
        ContentValues v = new ContentValues();
        v.put("id", id);
        v.put("email", email);
        v.put("password", Cifrado.cifrar(pass)); // se guarda cifrada, nunca tal cual
        v.put("rol", rol);
        v.put("nombre", nombre);
        v.put("apellidos", apellidos);
        v.put("telefono", telefono);
        v.put("estado", estado);
        db.insert("usuarios", null, v);
        db.execSQL("INSERT INTO user_roles (user_id, role) VALUES (?, ?)", new Object[]{id, rol});
    }

    /**
     * Quita las tildes para montar los correos (María -&gt; maria)
     */
    private String sinTildes(String s) {
        return s.toLowerCase(Locale.ROOT).replace("á", "a").replace("é", "e").replace("í", "i")
                .replace("ó", "o").replace("ú", "u").replace("ñ", "n");
    }

    private void datosDeEjemplo(SQLiteDatabase db) {
        Random r = new Random(20260917); // siempre salen los mismos datos
        String ahora = Utilidades.ahora();

        // ---- Administradora
        usuario(db, 1, "admin@losrizos.com", "admin123", "admin", "Laura", "Martín Vega", "611200340", "activo");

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
            String email = i == 0 ? "monitor@losrizos.com"
                    : sinTildes(m[0]) + "." + sinTildes(m[1].split(" ")[0]) + "@losrizos.com";
            usuario(db, 10 + i, email, "monitor123", "monitor", m[0], m[1], "62" + i + "100" + (200 + i * 7),
                    i == 7 ? "inactivo" : "activo");
            db.execSQL("INSERT INTO monitores (id, usuario_id, especialidad, descripcion, horario) VALUES (?,?,?,?,?)",
                    new Object[]{i + 1, 10 + i, m[2],
                            "Monitor especializado en " + m[2].toLowerCase(Locale.ROOT) + " con amplia experiencia en clases dirigidas.", m[3]});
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
            usuario(db, 100 + i, email, "cliente123", "cliente", nombre, ap1 + " " + ap2,
                    "6" + (10 + i) + "" + (100 + i) + "" + (200 + i * 3), i % 11 == 7 ? "inactivo" : "activo");
            String nacimiento = (1975 + r.nextInt(30)) + "-" + dos(1 + r.nextInt(12)) + "-" + dos(1 + r.nextInt(28));
            String alta = "2026-" + dos(1 + r.nextInt(11)) + "-" + dos(1 + r.nextInt(27));
            db.execSQL("INSERT INTO clientes (id, usuario_id, fecha_nacimiento, fecha_alta) VALUES (?,?,?,?)",
                    new Object[]{i + 1, 100 + i, nacimiento, alta});
        }

        // ---- Nutricionistas (2)
        usuario(db, 200, "nutricionista@losrizos.com", "Nutri123", "nutricionista", "Irene", "Lozano Prieto", "633445566", "activo");
        usuario(db, 201, "jorge.nutri@losrizos.com", "Nutri123", "nutricionista", "Jorge", "Herrera Sanz", "644556677", "activo");
        db.execSQL("INSERT INTO nutricionistas VALUES (1, 200, 'AR00123', 'Nutrición deportiva', "
                + "'Ayudo a deportistas a comer mejor para rendir más y recuperarse antes, sin dietas imposibles.', ?)", new Object[]{ahora});
        db.execSQL("INSERT INTO nutricionistas VALUES (2, 201, 'AR00456', 'Pérdida de peso y hábitos', "
                + "'Planes sencillos y realistas para perder grasa y crear hábitos que duren toda la vida.', ?)", new Object[]{ahora});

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
            db.execSQL("INSERT INTO actividades VALUES (?,?,?,?,?,?,?,'activo')",
                    new Object[]{i + 1, a[0], a[1], a[2], a[3], a[4], a[5]});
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
            db.execSQL("INSERT INTO salas VALUES (?,?,?,?,?,'activo')", new Object[]{i + 1, s[0], s[1], s[2], s[3]});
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
        ArrayList<Integer> capacidades = new ArrayList<>();
        for (int i = 0; i < plantilla.length; i++) {
            Object[] p = plantilla[i];
            int dia = (int) p[0];
            String hora = (String) p[1];
            int act = (int) p[2];
            int duracion = (int) actividades[act - 1][2];
            int capacidad = Math.min((int) actividades[act - 1][3], capacidadSala[(int) p[4]]);
            capacidades.add(capacidad);
            db.execSQL("INSERT INTO clases VALUES (?,?,?,?,?,?,?,?,?)", new Object[]{i + 1, act, p[3], p[4], dia, hora,
                    Utilidades.sumarMinutos(hora, duracion), Utilidades.fechaDeDia(dia), capacidad});
        }

        // ---- Reservas y lista de espera (al azar, pero siempre igual)
        // El cliente de demostración tiene sus reservas (la 4 está llena, así que va a la lista de espera)
        int[] clasesDemo = {1, 6, 13, 23, 25};
        for (int clase = 1; clase <= plantilla.length; clase++) {
            int capacidad = capacidades.get(clase - 1);
            boolean llena = (clase - 1) % 7 == 3; // algunas clases completas
            int objetivo = llena ? capacidad : (int) (capacidad * (0.35 + r.nextDouble() * 0.5));
            // Si el cliente de demostración va a esta clase, se le deja su plaza (nunca más reservas que plazas)
            for (int c : clasesDemo) {
                if (c == clase) objetivo = Math.min(objetivo, capacidad - 1);
            }
            ArrayList<Integer> usados = new ArrayList<>();
            usados.add(1); // el cliente de demostración lo apunto aparte
            for (int n = 0; n < objetivo; n++) {
                int cliente = clienteLibre(r, usados, numClientes);
                if (cliente == 0) break;
                db.execSQL("INSERT INTO reservas (cliente_id, clase_id, estado, creada_en) VALUES (?,?,'confirmada',?)",
                        new Object[]{cliente, clase, ahora});
            }
            if (llena) {
                for (int n = 0; n < 2; n++) {
                    int cliente = clienteLibre(r, usados, numClientes);
                    if (cliente == 0) break;
                    db.execSQL("INSERT INTO espera (cliente_id, clase_id, creada_en) VALUES (?,?,?)",
                            new Object[]{cliente, clase, ahora + n});
                }
            }
        }
        for (int c : clasesDemo) {
            db.execSQL("INSERT INTO reservas (cliente_id, clase_id, estado, creada_en) VALUES (1,?,'confirmada',?)",
                    new Object[]{c, ahora});
        }
        db.execSQL("INSERT INTO espera (cliente_id, clase_id, creada_en) VALUES (1, 4, ?)", new Object[]{ahora});

        // ---- Notificaciones
        String[][] avisos = {
                {"100", "Reserva confirmada", "Tu reserva de Spinning ha sido confirmada.", "exito", "0"},
                {"100", "Plaza disponible", "Una plaza de Yoga está disponible.", "info", "0"},
                {"100", "Tu clase empieza pronto", "Tu clase comienza dentro de 1 hora.", "aviso", "1"},
                {"10", "Nuevo alumno inscrito", "Javier García se ha inscrito en tu clase de Spinning.", "info", "0"},
                {"10", "Clase completa", "Tu clase de Spinning del jueves ha alcanzado el aforo máximo.", "aviso", "0"},
                {"1", "Ocupación alta", "La sala de spinning supera el 90 % de ocupación esta semana.", "aviso", "0"},
                {"1", "Nuevos clientes", "Se han dado de alta 5 clientes nuevos esta semana.", "exito", "0"},
                {"1", "Cancelaciones", "Se han registrado 3 cancelaciones en las últimas 24 horas.", "info", "1"},
                {"200", "Nueva solicitud", "María Sánchez quiere empezar un seguimiento contigo.", "info", "0"}};
        for (String[] a : avisos) {
            db.execSQL("INSERT INTO notificaciones (usuario_id, titulo, mensaje, tipo, leida, creada_en) VALUES (?,?,?,?,?,?)",
                    new Object[]{a[0], a[1], a[2], a[3], a[4], ahora});
        }

        // ---- Premios (catálogo de la web)
        Object[][] recompensas = {
                {"Batido de proteínas", "Un batido a elegir en la barra del centro.", 500},
                {"Un día gratis con un amigo", "Trae a quien quieras a entrenar contigo un día.", 1000},
                {"Toalla Los Rizos", "Toalla de microfibra con el logo del centro.", 1500},
                {"Botella deportiva + camiseta", "Pack con botella de 750 ml y camiseta técnica.", 2500},
                {"Sesión de entrenamiento personal", "Una hora con el monitor que elijas.", 4000},
                {"Un mes gratis", "La cuota de un mes completo te sale gratis.", 6000}};
        for (Object[] p : recompensas) {
            db.execSQL("INSERT INTO recompensas (nombre, descripcion, puntos, activa, creada_en) VALUES (?,?,?,1,?)",
                    new Object[]{p[0], p[1], p[2], ahora});
        }
        // Puntos ganados en semanas anteriores por el cliente de demostración, para poder probar los canjes
        Object[][] historial = {{"Yoga", 100, 21}, {"Spinning", 83, 19}, {"Pilates", 92, 14}, {"Body Pump", 92, 12},
                {"Zumba", 83, 9}, {"Yoga", 100, 8}, {"Spinning", 83, 7}, {"Boxeo", 100, 5}, {"Pilates", 92, 3}, {"GAP", 75, 2}};
        for (Object[] h : historial) {
            db.execSQL("INSERT INTO movimientos_puntos (cliente_id, puntos, motivo, fecha) VALUES (1,?,?,?)",
                    new Object[]{h[1], h[0], Utilidades.haceDias((int) h[2])});
        }

        // ---- Nutrición: el cliente 1 sigue a Irene, el 2 lo ha solicitado
        String hoy = Utilidades.hoy();
        db.execSQL("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, fin, creado_en) VALUES (1,1,'activo',?,'',?)",
                new Object[]{Utilidades.haceDias(20), ahora});
        db.execSQL("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, fin, creado_en) VALUES (2,1,'solicitado',?,'',?)",
                new Object[]{hoy, ahora});
        db.execSQL("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, fin, creado_en) VALUES (4,1,'activo',?,'',?)",
                new Object[]{Utilidades.haceDias(10), ahora});
        db.execSQL("INSERT INTO dietas (nutricionista_id, nombre, objetivo, observaciones, estado, creada_en) VALUES "
                + "(1, 'Plan rendimiento', 'Ganar energía para entrenar 4 días a la semana', 'Beber 2 litros de agua al día.', 'activa', ?)", new Object[]{ahora});
        db.execSQL("INSERT INTO dietas (nutricionista_id, nombre, objetivo, observaciones, estado, creada_en) VALUES "
                + "(1, 'Plan definición', 'Perder grasa manteniendo el músculo', 'Evitar ultraprocesados y bebidas azucaradas.', 'activa', ?)", new Object[]{ahora});
        String[][] comidas = {
                {"Desayuno", "Avena con leche y plátano", "60 g avena, 250 ml leche"},
                {"Comida", "Arroz con pollo y verduras", "80 g arroz, 150 g pollo"},
                {"Merienda", "Yogur natural con nueces", "1 yogur, 20 g nueces"},
                {"Cena", "Tortilla francesa y ensalada", "2 huevos, ensalada al gusto"}};
        for (int dia = 1; dia <= 7; dia++) {
            for (String[] c : comidas) {
                db.execSQL("INSERT INTO dieta_comidas (dieta_id, dia_semana, momento, alimentos, cantidades, indicaciones) VALUES (1,?,?,?,?,'')",
                        new Object[]{dia, c[0], c[1], c[2]});
            }
        }
        db.execSQL("INSERT INTO dieta_comidas (dieta_id, dia_semana, momento, alimentos, cantidades, indicaciones) VALUES "
                + "(2, 1, 'Comida', 'Merluza a la plancha con patata cocida', '200 g merluza, 150 g patata', '')");
        db.execSQL("INSERT INTO asignaciones_dieta (cliente_id, nutricionista_id, dieta_id, fecha_inicio, fecha_fin, estado, creada_en) VALUES "
                + "(1, 1, 1, ?, '', 'vigente', ?)", new Object[]{Utilidades.haceDias(14), ahora});
        db.execSQL("INSERT INTO asignaciones_dieta (cliente_id, nutricionista_id, dieta_id, fecha_inicio, fecha_fin, estado, creada_en) VALUES "
                + "(4, 1, 2, ?, '', 'vigente', ?)", new Object[]{Utilidades.haceDias(7), ahora});
        db.execSQL("INSERT INTO diario_comidas (cliente_id, fecha, momento, alimentos, cantidades, comentario, creada_en) VALUES "
                + "(1, ?, 'Desayuno', 'Tostadas con tomate y café', '2 tostadas', 'Con prisa', ?)", new Object[]{Utilidades.haceDias(1), ahora});
        db.execSQL("INSERT INTO diario_comidas (cliente_id, fecha, momento, alimentos, cantidades, comentario, creada_en) VALUES "
                + "(1, ?, 'Comida', 'Lentejas con verduras', '1 plato', '', ?)", new Object[]{Utilidades.haceDias(1), ahora});
        // Comidas marcadas como hechas los últimos días (la asignación 1 tiene las comidas 1..28)
        for (int d = 1; d <= 3; d++) {
            int dia = Utilidades.diaSemanaDe(Utilidades.haceDias(d));
            int primera = (dia - 1) * 4 + 1;
            for (int k = 0; k < 3; k++) {
                db.execSQL("INSERT INTO cumplimiento_dieta (asignacion_id, comida_id, fecha, cumplida, comentario) VALUES (1,?,?,1,'')",
                        new Object[]{primera + k, Utilidades.haceDias(d)});
            }
        }
        db.execSQL("INSERT INTO seguimientos_nutricion (cliente_id, nutricionista_id, comentario, creado_en) VALUES "
                + "(1, 1, 'Muy bien la primera semana. Intenta no saltarte la merienda los días de clase.', ?)", new Object[]{ahora});

        // ---- Datos del centro (pantalla Configuración)
        db.execSQL("INSERT INTO configuracion VALUES ('nombre', 'Centro deportivo Los Rizos')");
        db.execSQL("INSERT INTO configuracion VALUES ('correo', 'info@losrizos.com')");
        db.execSQL("INSERT INTO configuracion VALUES ('telefono', '955 123 456')");
        db.execSQL("INSERT INTO configuracion VALUES ('horario', '07:00 – 22:00')");
        db.execSQL("INSERT INTO configuracion VALUES ('semana', ?)", new Object[]{Utilidades.fechaDeDia(1)});
    }

    /**
     * Devuelve un cliente al azar que no esté ya en la lista (0 si no encuentra)
     */
    private int clienteLibre(Random r, ArrayList<Integer> usados, int total) {
        for (int intento = 0; intento < 60; intento++) {
            int c = 1 + r.nextInt(total);
            if (!usados.contains(c)) {
                usados.add(c);
                return c;
            }
        }
        return 0;
    }

    private String dos(int n) {
        return n < 10 ? "0" + n : "" + n;
    }
}
