package com.example.rios_iker_losrizos.utilidades;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.SeccionAdapter;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.TarjetaAdapter;
import com.example.rios_iker_losrizos.bbdd.Consultas;
import com.example.rios_iker_losrizos.controladores.*;
import com.example.rios_iker_losrizos.modelo.Seccion;
import com.example.rios_iker_losrizos.modelo.Usuario;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Cosas que usan muchas pantallas: la sesión, el "esqueleto" de los paneles
 * (barra lateral + cabecera, como AppShell.tsx en la web), avisos, idiomas y fechas.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Utilidades {

    /**
     * Usuario que ha iniciado sesión (en la web se guardaba en el navegador)
     */
    public static Usuario usuarioLogado;

    // ==================================================================
    // SESIÓN
    // ==================================================================

    private static final String PREFS = "losrizos";

    /**
     * Guarda el token de la tabla sesiones para no tener que volver a entrar (30 días)
     */
    public static void guardarToken(Context c, String token) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        p.edit().putString("token", token).apply();
    }

    /**
     * Lee el token de sesión guardado en SharedPreferences.
     * @param c contexto
     * @return el token o ""
     */
    public static String leerToken(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("token", "");
    }

    /**
     * Pantalla de inicio de cada rol (INICIO_ROL en la web)
     */
    public static Class<?> inicioDe(Usuario u) {
        if (u.esAdmin()) return AdminInicioActivity.class;
        if (u.esMonitor()) return MonitorInicioActivity.class;
        if (u.esNutri()) return NutriInicioActivity.class;
        return ClienteInicioActivity.class;
    }

    /**
     * Abre la pantalla de inicio del rol del usuario logado y cierra las anteriores.
     * @param a pantalla actual
     */
    public static void irAInicio(Activity a) {
        Intent i = new Intent(a, inicioDe(usuarioLogado));
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        a.startActivity(i);
    }

    /**
     * Borra la sesión y vuelve al login.
     * @param a pantalla actual
     */
    public static void cerrarSesion(Activity a) {
        new Consultas(a).cerrarSesion(leerToken(a));
        guardarToken(a, "");
        usuarioLogado = null;
        Intent i = new Intent(a, LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        a.startActivity(i);
    }

    // ==================================================================
    // ESQUELETO DE LOS PANELES
    // ==================================================================

    /**
     * Lo que hacen todas las pantallas de los paneles al abrirse:
     * 1) comprueba que hay sesión y que el rol es el de la pantalla (si no, fuera)
     * 2) pone el layout, la cabecera y la barra lateral
     * "seccion" es la pantalla del menú que se marca en naranja.
     * Devuelve false si la pantalla se tiene que cerrar.
     */
    public static boolean prepararPantalla(AppCompatActivity a, int layout, int titulo, String rol, Class<?> seccion) {
        if (usuarioLogado == null) {
            Intent i = new Intent(a, LoginActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            a.startActivity(i);
            a.finish();
            return false;
        }
        if (rol != null && !usuarioLogado.rol.equals(rol)) {
            irAInicio(a); // un rol no puede entrar en las pantallas de otro
            a.finish();
            return false;
        }
        EdgeToEdge.enable(a);
        a.setContentView(layout);
        // El DrawerLayout no hace caso a su propio padding, así que el hueco de las barras
        // del sistema se deja dentro de cada hijo (el contenido y el menú lateral)
        DrawerLayout raiz = a.findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            for (int i = 0; i < raiz.getChildCount(); i++) {
                View hijo = raiz.getChildAt(i);
                int[] base = (int[]) hijo.getTag(R.id.main);
                if (base == null) {
                    base = new int[]{hijo.getPaddingLeft(), hijo.getPaddingTop(), hijo.getPaddingRight(), hijo.getPaddingBottom()};
                    hijo.setTag(R.id.main, base);
                }
                hijo.setPadding(base[0] + barras.left, base[1] + barras.top, base[2] + barras.right, base[3] + barras.bottom);
            }
            return insets;
        });

        // Cabecera: título de la sección y "jueves, 3 de diciembre · Semana en curso"
        Toolbar toolbar = a.findViewById(R.id.toolbar);
        a.setSupportActionBar(toolbar);
        a.getSupportActionBar().setTitle(titulo);
        a.getSupportActionBar().setSubtitle(a.getString(R.string.dos_datos, fechaLarga(a, hoy()), a.getString(R.string.semana_en_curso)));

        // Barra lateral (es la misma vista raíz de antes)
        DrawerLayout drawer = raiz;
        toolbar.setNavigationOnClickListener(v -> drawer.openDrawer(GravityCompat.START));
        toolbar.setNavigationContentDescription(R.string.abrir_menu);
        pintarLateral(a, seccion);
        // Cada vez que se abre, se actualizan los contadores
        drawer.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerOpened(View drawerView) {
                pintarLateral(a, seccion);
            }
        });
        // El botón "atrás" primero cierra el menú si está abierto
        a.getOnBackPressedDispatcher().addCallback(a, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    a.getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });
        return true;
    }

    /**
     * Pantallas sin sesión (recuperar contraseña y registro): layout y márgenes de las barras del sistema
     */
    public static void prepararPublica(AppCompatActivity a, int layout) {
        EdgeToEdge.enable(a);
        a.setContentView(layout);
        ViewCompat.setOnApplyWindowInsetsListener(a.findViewById(R.id.main), (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return insets;
        });
    }

    /**
     * Secciones de cada rol con sus contadores (NAV en AppShell.tsx)
     */
    public static ArrayList<Seccion> secciones(Context c) {
        Consultas bd = new Consultas(c);
        Usuario u = usuarioLogado;
        ArrayList<Seccion> s = new ArrayList<>();
        int noLeidas = bd.noLeidas(u.id);
        if (u.esAdmin()) {
            s.add(new Seccion(R.string.dashboard, AdminInicioActivity.class, null, 0));
            s.add(new Seccion(R.string.clientes, AdminClientesActivity.class, null, bd.numero("SELECT COUNT(*) FROM clientes")));
            s.add(new Seccion(R.string.monitores, AdminMonitoresActivity.class, null, bd.numero("SELECT COUNT(*) FROM monitores")));
            s.add(new Seccion(R.string.nutricionistas, AdminNutriActivity.class, null, bd.numero("SELECT COUNT(*) FROM nutricionistas")));
            s.add(new Seccion(R.string.actividades, ActividadesActivity.class, null, bd.numero("SELECT COUNT(*) FROM actividades")));
            s.add(new Seccion(R.string.salas, SalasActivity.class, null, bd.numero("SELECT COUNT(*) FROM salas")));
            s.add(new Seccion(R.string.horarios, AdminHorariosActivity.class, null, bd.numero("SELECT COUNT(*) FROM clases")));
            s.add(new Seccion(R.string.reservas, AdminReservasActivity.class, null,
                    bd.numero("SELECT COUNT(*) FROM reservas WHERE estado <> 'cancelada'")));
            s.add(new Seccion(R.string.premios, AdminPremiosActivity.class, null, 0));
            s.add(new Seccion(R.string.estadisticas, EstadisticasActivity.class, null, 0));
            s.add(new Seccion(R.string.configuracion, ConfiguracionActivity.class, null, 0));
        } else if (u.esMonitor()) {
            s.add(new Seccion(R.string.inicio, MonitorInicioActivity.class, null, 0));
            s.add(new Seccion(R.string.mi_horario, MiHorarioActivity.class, null, 0));
            s.add(new Seccion(R.string.mis_clases, MonitorClasesActivity.class, null,
                    bd.numero("SELECT COUNT(*) FROM clases WHERE monitor_id = ?", String.valueOf(u.idPerfil))));
            s.add(new Seccion(R.string.mis_alumnos, MonitorAlumnosActivity.class, null, 0));
            s.add(new Seccion(R.string.disponibilidad, DisponibilidadActivity.class, null, 0));
            s.add(new Seccion(R.string.notificaciones, NotificacionesActivity.class, null, noLeidas));
            s.add(new Seccion(R.string.mi_perfil, PerfilActivity.class, null, 0));
        } else if (u.esNutri()) {
            s.add(new Seccion(R.string.inicio, NutriInicioActivity.class, null, 0));
            s.add(new Seccion(R.string.mis_clientes, NutriClientesActivity.class, null, 0));
            s.add(new Seccion(R.string.dietas, DietasActivity.class, null, 0));
            s.add(new Seccion(R.string.seguimiento, SeguimientoActivity.class, null, 0));
            s.add(new Seccion(R.string.notificaciones, NotificacionesActivity.class, null, noLeidas));
            s.add(new Seccion(R.string.mi_perfil, PerfilActivity.class, null, 0));
        } else {
            String cliente = String.valueOf(u.idPerfil);
            s.add(new Seccion(R.string.inicio, ClienteInicioActivity.class, null, 0));
            s.add(new Seccion(R.string.clases, ClasesActivity.class, null, 0));
            s.add(new Seccion(R.string.horarios, HorariosActivity.class, null, 0));
            s.add(new Seccion(R.string.nutricion, NutricionActivity.class, null, 0));
            s.add(new Seccion(R.string.mis_reservas, MisReservasActivity.class, null,
                    bd.numero("SELECT COUNT(*) FROM reservas WHERE cliente_id = ? AND estado = 'confirmada'", cliente)));
            s.add(new Seccion(R.string.lista_espera, ListaEsperaActivity.class, null,
                    bd.numero("SELECT COUNT(*) FROM espera WHERE cliente_id = ?", cliente)));
            s.add(new Seccion(R.string.notificaciones, NotificacionesActivity.class, null, noLeidas));
            s.add(new Seccion(R.string.premios, PremiosActivity.class, null, 0));
            s.add(new Seccion(R.string.mi_perfil, PerfilActivity.class, null, 0));
        }
        return s;
    }

    private static void pintarLateral(AppCompatActivity a, Class<?> seccion) {
        Usuario u = usuarioLogado;
        if (u == null) return;
        DrawerLayout drawer = a.findViewById(R.id.main);
        ArrayList<Seccion> lista = secciones(a);
        int activa = -1;
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).destino == seccion) activa = i;
        }
        ListView lv = a.findViewById(R.id.lvSecciones);
        lv.setAdapter(new SeccionAdapter(a, lista, activa));
        final int actual = activa;
        lv.setOnItemClickListener((parent, view, position, id) -> {
            drawer.closeDrawer(GravityCompat.START);
            if (position == actual) return;
            Seccion s = lista.get(position);
            Intent i = new Intent(a, s.destino);
            if (position == 0) i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            a.startActivity(i);
        });

        ((TextView) a.findViewById(R.id.tvPanelDe)).setText(a.getString(R.string.panel_de, nombreRol(a, u.rol)));
        ((TextView) a.findViewById(R.id.tvAvatarLateral)).setText(iniciales(u.nombre, u.apellidos));
        ((TextView) a.findViewById(R.id.tvNombreLateral)).setText(u.nombreCompleto());
        TextView tvIdioma = a.findViewById(R.id.tvIdiomaLateral);
        tvIdioma.setText(a.getString(R.string.dato_idioma, nombreIdiomaActual(a)));
        tvIdioma.setOnClickListener(v -> elegirIdioma(a));
        a.findViewById(R.id.filaSalir).setOnClickListener(v -> preguntarSalir(a));
    }

    /**
     * Nombre del rol en el idioma de la app.
     * @param c contexto
     * @param rol admin, monitor, cliente o nutricionista
     * @return el nombre traducido
     */
    public static String nombreRol(Context c, String rol) {
        switch (rol) {
            case "admin": return c.getString(R.string.rol_admin);
            case "monitor": return c.getString(R.string.rol_monitor);
            case "nutricionista": return c.getString(R.string.rol_nutri);
            default: return c.getString(R.string.rol_cliente);
        }
    }

    /**
     * Iniciales para el avatar.
     * @param nombre nombre
     * @param apellidos apellidos
     * @return dos letras en mayúscula
     */
    public static String iniciales(String nombre, String apellidos) {
        String n = nombre.isEmpty() ? "" : nombre.substring(0, 1);
        String a = apellidos.isEmpty() ? "" : apellidos.substring(0, 1);
        return (n + a).toUpperCase(Locale.getDefault());
    }

    /**
     * Pregunta si se quiere cerrar la sesión.
     * @param a pantalla actual
     */
    public static void preguntarSalir(Activity a) {
        new AlertDialog.Builder(a)
                .setTitle(R.string.cerrar_sesion)
                .setMessage(R.string.salir_texto)
                .setPositiveButton(R.string.cerrar_sesion, (d, w) -> cerrarSesion(a))
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    // ==================================================================
    // CABECERA: IDIOMA Y CAMPANA
    // ==================================================================

    /**
     * Crea el menú de la cabecera (campana con número e idioma).
     * @param a pantalla actual
     * @param menu menú de la barra
     */
    public static void crearMenu(AppCompatActivity a, Menu menu) {
        if (usuarioLogado == null) return;
        a.getMenuInflater().inflate(R.menu.menu_cabecera, menu);
        MenuItem campana = menu.findItem(R.id.opCampana);
        View vista = campana.getActionView();
        TextView insignia = vista.findViewById(R.id.tvInsignia);
        int sinLeer = new Consultas(a).noLeidas(usuarioLogado.id);
        insignia.setText(String.valueOf(sinLeer));
        insignia.setVisibility(sinLeer > 0 ? View.VISIBLE : View.GONE);
        vista.setOnClickListener(v -> abrirCampana(a));
    }

    /**
     * Responde a los botones de la cabecera.
     * @param a pantalla actual
     * @param id botón pulsado
     * @return true si se ha tratado aquí
     */
    public static boolean opcionMenu(AppCompatActivity a, int id) {
        if (id == R.id.opIdioma) {
            elegirIdioma(a);
            return true;
        }
        return false;
    }

    /**
     * Ventanita con los últimos avisos. Al abrirla se marcan como leídos (como en la web).
     */
    private static void abrirCampana(AppCompatActivity a) {
        Consultas bd = new Consultas(a);
        ArrayList<String[]> avisos = bd.notificaciones(usuarioLogado.id, 8);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(R.string.notificaciones);
        if (avisos.isEmpty()) {
            b.setMessage(R.string.sin_notificaciones);
        } else {
            b.setAdapter(new TarjetaAdapter(a, tarjetasAvisos(a, avisos)), null);
        }
        b.setPositiveButton(R.string.ver_todas, (d, w) -> {
            // El administrador ve sus avisos en Configuración
            Class<?> destino = usuarioLogado.esAdmin() ? ConfiguracionActivity.class : NotificacionesActivity.class;
            if (a.getClass() != destino) a.startActivity(new Intent(a, destino));
        });
        b.setNegativeButton(R.string.cerrar, null);
        b.setOnDismissListener(d -> {
            bd.marcarLeidas(usuarioLogado.id);
            a.invalidateOptionsMenu();
        });
        b.show();
    }

    /**
     * Convierte notificaciones {titulo, mensaje, tipo, leida, fecha} en tarjetas
     */
    public static ArrayList<Tarjeta> tarjetasAvisos(Context c, ArrayList<String[]> avisos) {
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (String[] n : avisos) {
            Tarjeta t = new Tarjeta(0, n[0]);
            t.subtitulo = n[1];
            t.derecha = haceCuanto(c, n[4]);
            switch (n[2]) {
                case "exito": t.etiqueta = c.getString(R.string.tipo_exito); t.tono = "ok"; break;
                case "aviso": t.etiqueta = c.getString(R.string.tipo_aviso); t.tono = "warn"; break;
                case "error": t.etiqueta = c.getString(R.string.tipo_error); t.tono = "bad"; break;
                default: t.etiqueta = c.getString(R.string.tipo_info); t.tono = "primary";
            }
            if (n[3].equals("0")) {
                t.etiqueta2 = c.getString(R.string.nueva);
                t.tono2 = "primary";
            }
            lista.add(t);
        }
        return lista;
    }

    // ==================================================================
    // IDIOMA (los 5 de la web)
    // ==================================================================

    public static final String[] CODIGOS_IDIOMA = {"es", "en", "fr", "ca", "eu"};
    public static final String[] NOMBRES_IDIOMA = {"Castellano", "English", "Français", "Català", "Euskara"};

    /**
     * Enseña la lista de idiomas y cambia el de la app al momento.
     * @param a pantalla actual
     */
    public static void elegirIdioma(Activity a) {
        int actual = 0;
        String codigo = codigoIdiomaActual(a);
        for (int i = 0; i < CODIGOS_IDIOMA.length; i++) if (CODIGOS_IDIOMA[i].equals(codigo)) actual = i;
        new AlertDialog.Builder(a)
                .setTitle(R.string.idioma)
                .setSingleChoiceItems(NOMBRES_IDIOMA, actual, (d, posicion) -> {
                    d.dismiss();
                    // AppCompat guarda el idioma elegido y vuelve a pintar las pantallas
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(CODIGOS_IDIOMA[posicion]));
                })
                .show();
    }

    /**
     * Código del idioma actual (es, en, fr, ca o eu).
     * @param c contexto
     * @return el código
     */
    public static String codigoIdiomaActual(Context c) {
        return c.getResources().getConfiguration().getLocales().get(0).getLanguage();
    }

    /**
     * Nombre del idioma actual.
     * @param c contexto
     * @return el nombre (Castellano, English...)
     */
    public static String nombreIdiomaActual(Context c) {
        String codigo = codigoIdiomaActual(c);
        for (int i = 0; i < CODIGOS_IDIOMA.length; i++) if (CODIGOS_IDIOMA[i].equals(codigo)) return NOMBRES_IDIOMA[i];
        return NOMBRES_IDIOMA[0];
    }

    // ==================================================================
    // AVISOS
    // ==================================================================

    /**
     * Texto con singular y plural ("1 clase" / "3 clases").
     * posicion dice cuál de los datos es el número que decide (1 = el primero).
     */
    public static String plural(Context c, int id, int posicion, Object... datos) {
        int cantidad = ((Number) datos[posicion - 1]).intValue();
        return c.getResources().getQuantityString(id, cantidad, datos);
    }

    /**
     * Mensaje corto abajo (los toast de la web)
     */
    public static void toast(Context c, String texto) {
        Toast.makeText(c, texto, Toast.LENGTH_LONG).show();
    }

    /**
     * Ventana de aviso con un solo botón Aceptar.
     * @param a pantalla actual
     * @param titulo título
     * @param texto mensaje
     */
    public static void aviso(Activity a, String titulo, String texto) {
        new AlertDialog.Builder(a)
                .setTitle(titulo)
                .setMessage(texto)
                .setPositiveButton(R.string.vale, null)
                .show();
    }

    /**
     * Confirmación (componente Confirmacion de la web)
     */
    public static void confirmar(Activity a, String titulo, String texto, String boton, Runnable accion) {
        new AlertDialog.Builder(a)
                .setTitle(titulo)
                .setMessage(texto)
                .setPositiveButton(boton, (d, w) -> accion.run())
                .setNegativeButton(R.string.volver, null)
                .show();
    }

    // ==================================================================
    // PIEZAS DE LOS PANELES: estadísticas, gráficas y tarjetas
    // ==================================================================

    /**
     * Cuadros de estadística de dos en dos. Cada dato: {etiqueta, valor, pie, progreso (o "")}
     */
    public static void estadisticas(Activity a, LinearLayout contenedor, String[][] datos) {
        contenedor.removeAllViews();
        LinearLayout fila = null;
        for (int i = 0; i < datos.length; i++) {
            if (i % 2 == 0) {
                fila = new LinearLayout(a);
                fila.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = dp(a, 10);
                contenedor.addView(fila, lp);
            }
            View cuadro = LayoutInflater.from(a).inflate(R.layout.estadistica, fila, false);
            ((TextView) cuadro.findViewById(R.id.tvEtiquetaStat)).setText(datos[i][0]);
            ((TextView) cuadro.findViewById(R.id.tvValorStat)).setText(datos[i][1]);
            TextView pie = cuadro.findViewById(R.id.tvPieStat);
            pie.setText(datos[i][2]);
            pie.setVisibility(datos[i][2].isEmpty() ? View.GONE : View.VISIBLE);
            if (!datos[i][3].isEmpty()) {
                ProgressBar pb = cuadro.findViewById(R.id.pbStat);
                pb.setVisibility(View.VISIBLE);
                pb.setProgress(Integer.parseInt(datos[i][3]));
                ((TextView) cuadro.findViewById(R.id.tvValorStat)).setTextColor(a.getColor(R.color.naranja));
            }
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cuadro.getLayoutParams();
            if (i % 2 == 0 && i + 1 < datos.length) lp.setMarginEnd(dp(a, 10));
            fila.addView(cuadro);
            // Si el número de datos es impar, el último ocupa la fila entera
        }
    }

    /**
     * Gráfica de barras horizontales (sustituye a las de recharts)
     */
    public static void grafica(Activity a, LinearLayout contenedor, String[] etiquetas, int[] valores, int color, String sufijo) {
        contenedor.removeAllViews();
        int maximo = 1;
        for (int v : valores) maximo = Math.max(maximo, v);
        for (int i = 0; i < etiquetas.length; i++) {
            LinearLayout fila = new LinearLayout(a);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            fila.setGravity(android.view.Gravity.CENTER_VERTICAL);
            fila.setPadding(0, dp(a, 3), 0, dp(a, 3));

            TextView nombre = new TextView(a);
            nombre.setText(etiquetas[i]);
            nombre.setTextSize(12);
            nombre.setTextColor(a.getColor(R.color.texto_suave));
            nombre.setMaxLines(1);
            nombre.setEllipsize(android.text.TextUtils.TruncateAt.END);
            fila.addView(nombre, new LinearLayout.LayoutParams(dp(a, 96), -2));

            // La barra es una vista de color con peso proporcional al valor
            LinearLayout pista = new LinearLayout(a);
            View barra = new View(a);
            barra.setBackgroundColor(a.getColor(color));
            pista.addView(barra, new LinearLayout.LayoutParams(0, dp(a, 14), Math.max(0.001f, valores[i])));
            pista.addView(new View(a), new LinearLayout.LayoutParams(0, dp(a, 14), Math.max(0.001f, maximo - valores[i])));
            fila.addView(pista, new LinearLayout.LayoutParams(0, -2, 1));

            TextView valor = new TextView(a);
            valor.setText(a.getString(R.string.valor_sufijo, valores[i], sufijo));
            valor.setTextSize(12);
            valor.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
            valor.setTextColor(a.getColor(R.color.marino));
            valor.setGravity(android.view.Gravity.END);
            fila.addView(valor, new LinearLayout.LayoutParams(dp(a, 44), -2));
            contenedor.addView(fila);
        }
    }

    /**
     * Añade tarjetas al final de un LinearLayout (para listas cortas dentro de un ScrollView).
     * No borra lo que ya hubiera en el contenedor.
     */
    public static void pintarTarjetas(Activity a, LinearLayout contenedor, ArrayList<Tarjeta> lista, IntConsumer alPulsar) {
        TarjetaAdapter adaptador = new TarjetaAdapter(a, lista);
        for (int i = 0; i < lista.size(); i++) {
            View v = adaptador.getView(i, null, contenedor);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(a, 10);
            if (alPulsar != null) {
                final int posicion = i;
                v.setOnClickListener(x -> alPulsar.accept(posicion));
            }
            contenedor.addView(v, lp);
        }
    }

    /**
     * Título de sección con descripción (TituloSeccion en la web). Devuelve el contenedor para seguir añadiendo.
     */
    public static void tituloSeccion(Activity a, LinearLayout contenedor, String titulo, String descripcion) {
        View v = LayoutInflater.from(a).inflate(R.layout.titulo_seccion, contenedor, false);
        ((TextView) v.findViewById(R.id.tvTituloSeccion)).setText(titulo);
        TextView desc = v.findViewById(R.id.tvDescripcionSeccion);
        desc.setText(descripcion);
        desc.setVisibility(descripcion.isEmpty() ? View.GONE : View.VISIBLE);
        contenedor.addView(v);
    }

    /**
     * Tarjeta blanca vacía (Panel) para meter cosas dentro
     */
    public static LinearLayout panel(Activity a, LinearLayout contenedor) {
        LinearLayout p = new LinearLayout(a);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundResource(R.drawable.bg_panel);
        int m = dp(a, 16);
        p.setPadding(m, m, m, m);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, 12);
        contenedor.addView(p, lp);
        return p;
    }

    /**
     * Texto sencillo dentro de un contenedor. estilo: 0 normal, 1 negrita grande, 2 gris pequeño
     */
    public static TextView texto(Activity a, LinearLayout contenedor, String texto, int estilo) {
        TextView tv = new TextView(a);
        tv.setText(texto);
        if (estilo == 1) {
            tv.setTextSize(20);
            tv.setTypeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD));
            tv.setTextColor(a.getColor(R.color.marino));
        } else if (estilo == 2) {
            tv.setTextSize(12);
            tv.setTextColor(a.getColor(R.color.texto_suave));
        } else {
            tv.setTextSize(14);
            tv.setTextColor(a.getColor(R.color.marino));
        }
        tv.setPadding(0, dp(a, 2), 0, dp(a, 2));
        contenedor.addView(tv);
        return tv;
    }

    /**
     * Mensaje de lista vacía (componente Vacio de la web)
     */
    public static void vacio(Activity a, LinearLayout contenedor, String mensaje) {
        TextView tv = new TextView(a);
        tv.setText(mensaje);
        tv.setBackgroundResource(R.drawable.bg_caja_gris);
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setTextColor(a.getColor(R.color.texto_suave));
        tv.setTextSize(13);
        int p = dp(a, 20);
        tv.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, 12);
        contenedor.addView(tv, lp);
    }

    /**
     * Rellena un Spinner con textos
     */
    public static void rellenarLista(Context c, android.widget.Spinner sp, java.util.List<String> opciones) {
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(c, android.R.layout.simple_spinner_item, opciones);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
    }

    /**
     * Lista de días con una primera opción (por ejemplo "Todos los días")
     */
    public static ArrayList<String> listaDias(Context c, String primera) {
        ArrayList<String> l = new ArrayList<>();
        if (primera != null) l.add(primera);
        for (int d = 1; d <= 7; d++) l.add(nombreDia(c, d));
        return l;
    }

    /**
     * Llama a la acción cuando cambia la opción elegida de un Spinner
     */
    public static void alElegir(android.widget.Spinner sp, Runnable accion) {
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                accion.run();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
    }

    /**
     * Llama a la acción cada vez que se escribe en una caja (buscadores)
     */
    public static void alEscribir(android.widget.EditText et, Runnable accion) {
        et.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                accion.run();
            }
        });
    }

    /**
     * Crea pestañas dentro de un RadioGroup. Al cambiar de pestaña llama a alCambiar con su posición.
     */
    public static void pestanas(Activity a, android.widget.RadioGroup grupo, String[] textos, int elegida, IntConsumer alCambiar) {
        grupo.removeAllViews();
        grupo.setVisibility(View.VISIBLE);
        for (int i = 0; i < textos.length; i++) {
            android.widget.RadioButton rb = (android.widget.RadioButton) LayoutInflater.from(a).inflate(R.layout.pestana, grupo, false);
            rb.setId(View.generateViewId());
            rb.setText(textos[i]);
            rb.setTag(i);
            grupo.addView(rb);
            if (i == elegida) rb.setChecked(true);
        }
        grupo.setOnCheckedChangeListener((g, id) -> {
            View rb = g.findViewById(id);
            if (rb == null) return;
            // Si las pestañas están dentro de un scroll horizontal, se enseña entera la elegida
            if (g.getParent() instanceof android.widget.HorizontalScrollView) {
                ((android.widget.HorizontalScrollView) g.getParent()).smoothScrollTo(Math.max(0, rb.getLeft() - dp(a, 16)), 0);
            }
            alCambiar.accept((Integer) rb.getTag());
        });
    }

    /**
     * Crea un botón con uno de los estilos de la web (R.layout.boton, boton_suave o boton_peligro)
     */
    public static android.widget.Button boton(Activity a, LinearLayout contenedor, String texto, int estilo, View.OnClickListener accion) {
        android.widget.Button b = (android.widget.Button) LayoutInflater.from(a).inflate(estilo, contenedor, false);
        b.setText(texto);
        b.setOnClickListener(accion);
        contenedor.addView(b);
        return b;
    }

    /**
     * Pasa de dp a píxeles según la pantalla.
     * @param c contexto
     * @param valor medida en dp
     * @return medida en píxeles
     */
    public static int dp(Context c, int valor) {
        return Math.round(valor * c.getResources().getDisplayMetrics().density);
    }

    /**
     * Cambia el color de una barra de progreso.
     * @param pb barra
     * @param c contexto
     * @param color id del color (R.color...)
     */
    public static void colorBarra(ProgressBar pb, Context c, int color) {
        pb.setProgressTintList(ColorStateList.valueOf(c.getColor(color)));
    }

    // ==================================================================
    // FECHAS (en la base de datos van como yyyy-MM-dd y yyyy-MM-dd HH:mm:ss)
    // ==================================================================

    private static final SimpleDateFormat FORMATO = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    /**
     * @return la fecha de hoy en formato yyyy-MM-dd
     */
    public static String hoy() {
        return FORMATO.format(new Date());
    }

    /**
     * @return fecha y hora actuales (yyyy-MM-dd HH:mm:ss)
     */
    public static String ahora() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    /**
     * @return la hora actual (HH:mm)
     */
    public static String horaActual() {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
    }

    /**
     * Fecha de hace unos días.
     * @param dias días hacia atrás
     * @return la fecha (yyyy-MM-dd)
     */
    public static String haceDias(int dias) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -dias);
        return FORMATO.format(c.getTime());
    }

    /**
     * 1 = lunes ... 7 = domingo
     */
    public static int diaSemanaHoy() {
        return diaSemanaDe(hoy());
    }

    /**
     * Día de la semana de una fecha.
     * @param fecha fecha yyyy-MM-dd
     * @return 1 = lunes ... 7 = domingo
     */
    public static int diaSemanaDe(String fecha) {
        Calendar c = Calendar.getInstance();
        try {
            c.setTime(FORMATO.parse(fecha));
        } catch (Exception e) {
            return 1;
        }
        int d = c.get(Calendar.DAY_OF_WEEK); // en Java el domingo es 1
        return d == Calendar.SUNDAY ? 7 : d - 1;
    }

    /**
     * Fecha del día indicado (1 lunes ... 7 domingo) de la semana actual
     */
    public static String fechaDeDia(int diaSemana) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, diaSemana - diaSemanaHoy());
        return FORMATO.format(c.getTime());
    }

    /**
     * "09:00" + 50 minutos = "09:50"
     */
    public static String sumarMinutos(String hora, int minutos) {
        String[] p = hora.split(":");
        int total = Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]) + minutos;
        return String.format(Locale.US, "%02d:%02d", (total / 60) % 24, total % 60);
    }

    /**
     * Nombre del día en el idioma elegido
     */
    public static String nombreDia(Context c, int diaSemana) {
        return c.getResources().getStringArray(R.array.dias)[diaSemana - 1];
    }

    /**
     * Nombre corto del día en el idioma de la app.
     * @param c contexto
     * @param diaSemana 1 = lunes ... 7 = domingo
     * @return por ejemplo «Lun»
     */
    public static String diaCorto(Context c, int diaSemana) {
        return nombreDia(c, diaSemana).substring(0, 3);
    }

    /**
     * Nombre corto del mes (1 = enero) para las gráficas. En castellano, las 3 primeras letras como
     * la web (ene, feb… sep); en los otros idiomas, la abreviatura propia sin el punto (juin / juil.)
     */
    public static String mesCorto(Context c, int mes) {
        Locale idioma = c.getResources().getConfiguration().getLocales().get(0);
        java.text.DateFormatSymbols nombres = new java.text.DateFormatSymbols(idioma);
        if (idioma.getLanguage().equals("es")) return nombres.getMonths()[mes - 1].substring(0, 3);
        return nombres.getShortMonths()[mes - 1].replace(".", "");
    }

    /**
     * "jueves, 3 de diciembre" en el idioma de la app (fechaLarga en la web)
     */
    public static String fechaLarga(Context c, String fecha) {
        try {
            Locale idioma = c.getResources().getConfiguration().getLocales().get(0);
            String patron = android.text.format.DateFormat.getBestDateTimePattern(idioma, "EEEEdMMMM");
            return new SimpleDateFormat(patron, idioma).format(FORMATO.parse(fecha));
        } catch (Exception e) {
            return fecha;
        }
    }

    /**
     * 2026-12-03 -&gt; 03/12/2026
     */
    public static String fechaCorta(String fecha) {
        if (fecha == null || fecha.length() < 10) return "";
        return fecha.substring(8, 10) + "/" + fecha.substring(5, 7) + "/" + fecha.substring(0, 4);
    }

    /**
     * "hace 5 min", "hace 2 h"... (haceCuanto en la web)
     */
    public static String haceCuanto(Context c, String fechaHora) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(fechaHora);
            long minutos = (System.currentTimeMillis() - d.getTime()) / 60000;
            if (minutos < 1) return c.getString(R.string.ahora_mismo);
            if (minutos < 60) return c.getString(R.string.hace_min, minutos);
            long horas = Math.round(minutos / 60.0);
            if (horas < 24) return c.getString(R.string.hace_h, horas);
            return c.getString(R.string.hace_d, Math.round(horas / 24.0));
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Texto de cada estado de reserva y su color
     */
    public static String estadoReserva(Context c, String estado) {
        switch (estado) {
            case "cancelada": return c.getString(R.string.estado_cancelada);
            case "asistio": return c.getString(R.string.estado_asistio);
            case "no_asistio": return c.getString(R.string.estado_no_asistio);
            default: return c.getString(R.string.estado_confirmada);
        }
    }

    /**
     * Color de la etiqueta según el estado de la reserva.
     * @param estado confirmada, cancelada, asistio o no_asistio
     * @return tono (primary, bad, ok o warn)
     */
    public static String tonoReserva(String estado) {
        switch (estado) {
            case "cancelada": return "bad";
            case "asistio": return "ok";
            case "no_asistio": return "warn";
            default: return "primary";
        }
    }
}
