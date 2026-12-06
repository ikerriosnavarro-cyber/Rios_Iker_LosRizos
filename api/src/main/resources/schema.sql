-- =====================================================================
-- Base de datos de Los Rizos Fit Hub en PostgreSQL (Supabase)
-- Son las mismas 24 tablas que crea DBHelper en la app Android, con las
-- mismas reglas (FK, CHECK, UNIQUE e índices). Cambia el tipo de algunas
-- columnas porque PostgreSQL tiene tipos de verdad para fechas, horas y
-- booleanos (en SQLite todo eran textos y enteros).
-- Se ejecuta al arrancar la API; "IF NOT EXISTS" hace que no borre nada.
-- =====================================================================

-- ---------- Usuarios y roles ----------
CREATE TABLE IF NOT EXISTS usuarios (
    id         BIGSERIAL PRIMARY KEY,
    email      TEXT NOT NULL UNIQUE,
    password   TEXT NOT NULL,                       -- BCrypt, nunca la contraseña tal cual
    rol        TEXT NOT NULL CHECK (rol IN ('admin','monitor','cliente','nutricionista')),
    nombre     TEXT NOT NULL,
    apellidos  TEXT NOT NULL,
    telefono   TEXT NOT NULL DEFAULT '',
    estado     TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('activo','inactivo'))
);

-- Idioma de la app de cada usuario (es, en, fr, ca, eu): los correos de reservas van en su idioma.
-- Con ALTER ... IF NOT EXISTS se añade también en la base de datos de Supabase, que ya existía.
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS idioma TEXT NOT NULL DEFAULT 'es';

CREATE TABLE IF NOT EXISTS user_roles (
    id       BIGSERIAL PRIMARY KEY,
    user_id  BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    role     TEXT NOT NULL CHECK (role IN ('admin','monitor','cliente','nutricionista')),
    UNIQUE (user_id, role)
);

CREATE TABLE IF NOT EXISTS clientes (
    id                BIGSERIAL PRIMARY KEY,
    usuario_id        BIGINT NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE,
    fecha_nacimiento  DATE,
    fecha_alta        DATE NOT NULL
);

CREATE TABLE IF NOT EXISTS monitores (
    id            BIGSERIAL PRIMARY KEY,
    usuario_id    BIGINT NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE,
    especialidad  TEXT NOT NULL DEFAULT '',
    descripcion   TEXT NOT NULL DEFAULT '',
    horario       TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS nutricionistas (
    id                BIGSERIAL PRIMARY KEY,
    usuario_id        BIGINT NOT NULL UNIQUE REFERENCES usuarios(id) ON DELETE CASCADE,
    numero_colegiado  TEXT NOT NULL UNIQUE,
    especialidad      TEXT NOT NULL,
    presentacion      TEXT NOT NULL DEFAULT '',
    creado_en         TIMESTAMP NOT NULL DEFAULT now()
);

-- ---------- Centro: actividades, salas, clases y reservas ----------
CREATE TABLE IF NOT EXISTS actividades (
    id                BIGSERIAL PRIMARY KEY,
    nombre            TEXT NOT NULL,
    descripcion       TEXT NOT NULL DEFAULT '',
    duracion          INTEGER NOT NULL DEFAULT 45 CHECK (duracion BETWEEN 15 AND 180),
    capacidad_maxima  INTEGER NOT NULL DEFAULT 20 CHECK (capacidad_maxima BETWEEN 1 AND 60),
    nivel             TEXT NOT NULL DEFAULT 'Principiante' CHECK (nivel IN ('Principiante','Intermedio','Avanzado')),
    imagen            TEXT NOT NULL DEFAULT '',
    estado            TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('activo','inactivo'))
);

CREATE TABLE IF NOT EXISTS salas (
    id            BIGSERIAL PRIMARY KEY,
    nombre        TEXT NOT NULL,
    capacidad     INTEGER NOT NULL DEFAULT 20 CHECK (capacidad BETWEEN 1 AND 80),
    ubicacion     TEXT NOT NULL DEFAULT '',
    equipamiento  TEXT NOT NULL DEFAULT '',
    estado        TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('activo','inactivo'))
);

CREATE TABLE IF NOT EXISTS clases (
    id            BIGSERIAL PRIMARY KEY,
    actividad_id  BIGINT NOT NULL REFERENCES actividades(id) ON DELETE CASCADE,
    monitor_id    BIGINT NOT NULL REFERENCES monitores(id) ON DELETE CASCADE,
    sala_id       BIGINT NOT NULL REFERENCES salas(id) ON DELETE CASCADE,
    dia_semana    INTEGER NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),
    hora_inicio   TIME NOT NULL,
    hora_fin      TIME NOT NULL,
    fecha         DATE NOT NULL,
    capacidad     INTEGER NOT NULL DEFAULT 20 CHECK (capacidad > 0),
    CHECK (hora_fin > hora_inicio)
);

CREATE TABLE IF NOT EXISTS reservas (
    id          BIGSERIAL PRIMARY KEY,
    cliente_id  BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    clase_id    BIGINT NOT NULL REFERENCES clases(id) ON DELETE CASCADE,
    estado      TEXT NOT NULL DEFAULT 'confirmada' CHECK (estado IN ('confirmada','cancelada','asistio','no_asistio')),
    creada_en   TIMESTAMP NOT NULL DEFAULT now()
);
-- Un cliente no puede tener dos reservas vivas en la misma clase
CREATE UNIQUE INDEX IF NOT EXISTS reserva_unica_cliente_clase ON reservas(cliente_id, clase_id)
    WHERE estado <> 'cancelada';

CREATE TABLE IF NOT EXISTS espera (
    id          BIGSERIAL PRIMARY KEY,
    cliente_id  BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    clase_id    BIGINT NOT NULL REFERENCES clases(id) ON DELETE CASCADE,
    creada_en   TIMESTAMP NOT NULL DEFAULT now(),
    UNIQUE (cliente_id, clase_id)
);

CREATE TABLE IF NOT EXISTS notificaciones (
    id          BIGSERIAL PRIMARY KEY,
    usuario_id  BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    titulo      TEXT NOT NULL,
    mensaje     TEXT NOT NULL DEFAULT '',
    tipo        TEXT NOT NULL DEFAULT 'info' CHECK (tipo IN ('exito','info','aviso','error')),
    leida       BOOLEAN NOT NULL DEFAULT false,
    creada_en   TIMESTAMP NOT NULL DEFAULT now()
);

-- ---------- Nutrición ----------
CREATE TABLE IF NOT EXISTS vinculos_nutricion (
    id                BIGSERIAL PRIMARY KEY,
    cliente_id        BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    nutricionista_id  BIGINT NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE,
    estado            TEXT NOT NULL DEFAULT 'activo' CHECK (estado IN ('solicitado','activo','finalizado')),
    inicio            DATE NOT NULL,
    fin               DATE,
    creado_en         TIMESTAMP NOT NULL DEFAULT now()
);
-- Un cliente solo puede tener un nutricionista a la vez (índice único parcial)
CREATE UNIQUE INDEX IF NOT EXISTS vinculo_activo_cliente ON vinculos_nutricion(cliente_id)
    WHERE estado IN ('solicitado','activo');

CREATE TABLE IF NOT EXISTS dietas (
    id                BIGSERIAL PRIMARY KEY,
    nutricionista_id  BIGINT NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE,
    nombre            TEXT NOT NULL,
    objetivo          TEXT NOT NULL DEFAULT '',
    observaciones     TEXT NOT NULL DEFAULT '',
    estado            TEXT NOT NULL DEFAULT 'activa' CHECK (estado IN ('activa','archivada')),
    creada_en         TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS dieta_comidas (
    id            BIGSERIAL PRIMARY KEY,
    dieta_id      BIGINT NOT NULL REFERENCES dietas(id) ON DELETE CASCADE,
    dia_semana    INTEGER NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),
    momento       TEXT NOT NULL CHECK (momento IN ('Desayuno','Media mañana','Comida','Merienda','Cena')),
    alimentos     TEXT NOT NULL,
    cantidades    TEXT NOT NULL DEFAULT '',
    indicaciones  TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS asignaciones_dieta (
    id                BIGSERIAL PRIMARY KEY,
    cliente_id        BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    nutricionista_id  BIGINT NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE,
    dieta_id          BIGINT NOT NULL REFERENCES dietas(id) ON DELETE CASCADE,
    fecha_inicio      DATE NOT NULL,
    fecha_fin         DATE,
    estado            TEXT NOT NULL DEFAULT 'vigente' CHECK (estado IN ('vigente','finalizada')),
    creada_en         TIMESTAMP NOT NULL DEFAULT now()
);
-- Un cliente solo tiene una dieta vigente
CREATE UNIQUE INDEX IF NOT EXISTS asignacion_vigente_cliente ON asignaciones_dieta(cliente_id)
    WHERE estado = 'vigente';

CREATE TABLE IF NOT EXISTS diario_comidas (
    id          BIGSERIAL PRIMARY KEY,
    cliente_id  BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    fecha       DATE NOT NULL,
    momento     TEXT NOT NULL CHECK (momento IN ('Desayuno','Media mañana','Comida','Merienda','Cena','Otro')),
    alimentos   TEXT NOT NULL,
    cantidades  TEXT NOT NULL DEFAULT '',
    comentario  TEXT NOT NULL DEFAULT '',
    creada_en   TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS cumplimiento_dieta (
    id             BIGSERIAL PRIMARY KEY,
    asignacion_id  BIGINT NOT NULL REFERENCES asignaciones_dieta(id) ON DELETE CASCADE,
    comida_id      BIGINT NOT NULL REFERENCES dieta_comidas(id) ON DELETE CASCADE,
    fecha          DATE NOT NULL,
    cumplida       BOOLEAN NOT NULL DEFAULT false,
    comentario     TEXT NOT NULL DEFAULT '',
    UNIQUE (asignacion_id, comida_id, fecha)
);

CREATE TABLE IF NOT EXISTS seguimientos_nutricion (
    id                BIGSERIAL PRIMARY KEY,
    cliente_id        BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    nutricionista_id  BIGINT NOT NULL REFERENCES nutricionistas(id) ON DELETE CASCADE,
    comentario        TEXT NOT NULL,
    creado_en         TIMESTAMP NOT NULL DEFAULT now()
);

-- ---------- Puntos y premios ----------
CREATE TABLE IF NOT EXISTS recompensas (
    id           BIGSERIAL PRIMARY KEY,
    nombre       TEXT NOT NULL,
    descripcion  TEXT NOT NULL DEFAULT '',
    puntos       INTEGER NOT NULL CHECK (puntos > 0),
    activa       BOOLEAN NOT NULL DEFAULT true,
    creada_en    TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS canjes (
    id             BIGSERIAL PRIMARY KEY,
    cliente_id     BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    recompensa_id  BIGINT NOT NULL REFERENCES recompensas(id) ON DELETE CASCADE,
    puntos         INTEGER NOT NULL,
    codigo         TEXT NOT NULL UNIQUE,
    estado         TEXT NOT NULL DEFAULT 'pendiente' CHECK (estado IN ('pendiente','entregado')),
    creado_en      TIMESTAMP NOT NULL DEFAULT now()
);

-- reserva_id es UNIQUE: una clase nunca da puntos dos veces
CREATE TABLE IF NOT EXISTS movimientos_puntos (
    id          BIGSERIAL PRIMARY KEY,
    cliente_id  BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    reserva_id  BIGINT UNIQUE REFERENCES reservas(id) ON DELETE SET NULL,
    canje_id    BIGINT REFERENCES canjes(id) ON DELETE SET NULL,
    puntos      INTEGER NOT NULL,
    motivo      TEXT NOT NULL DEFAULT '',
    fecha       DATE NOT NULL
);

-- ---------- Acceso ----------
CREATE TABLE IF NOT EXISTS recuperaciones (
    id          BIGSERIAL PRIMARY KEY,
    usuario_id  BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    token       TEXT NOT NULL UNIQUE,
    caduca_en   TIMESTAMP NOT NULL,
    usada       BOOLEAN NOT NULL DEFAULT false,
    creada_en   TIMESTAMP NOT NULL DEFAULT now()
);

-- En la API la sesión es un JWT. Aquí se guarda su identificador (jti) para poder
-- cerrar la sesión de verdad: si la fila no está, el token ya no vale.
CREATE TABLE IF NOT EXISTS sesiones (
    token       TEXT PRIMARY KEY,
    usuario_id  BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    creada_en   TIMESTAMP NOT NULL DEFAULT now(),
    caduca_en   TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS configuracion (
    clave  TEXT PRIMARY KEY,
    valor  TEXT NOT NULL
);

-- ---------- Índices (los mismos que la app) ----------
CREATE INDEX IF NOT EXISTS idx_clases_monitor ON clases(monitor_id);
CREATE INDEX IF NOT EXISTS idx_clases_sala ON clases(sala_id);
CREATE INDEX IF NOT EXISTS idx_reservas_cliente ON reservas(cliente_id);
CREATE INDEX IF NOT EXISTS idx_reservas_clase ON reservas(clase_id);
CREATE INDEX IF NOT EXISTS idx_espera_clase ON espera(clase_id);
CREATE INDEX IF NOT EXISTS idx_notificaciones_usuario ON notificaciones(usuario_id);
CREATE INDEX IF NOT EXISTS idx_movimientos_cliente ON movimientos_puntos(cliente_id);
CREATE INDEX IF NOT EXISTS idx_diario_cliente ON diario_comidas(cliente_id, fecha);
