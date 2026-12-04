package com.example.rios_iker_losrizos.controladores;

import java.util.Locale;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

/**
 * Configuración del administrador (routes/admin.configuracion.tsx): datos del centro, mi cuenta,
 * cambiar contraseña, notificaciones y restablecer los datos de demostración
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class ConfiguracionActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.configuracion; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        Utilidades.tituloSeccion(this, c, getString(R.string.configuracion),
                getString(R.string.cuenta_de, yo.nombreCompleto(), getString(R.string.rol_admin)));

        // --- Datos del centro (tabla configuracion) ---
        LinearLayout p = Utilidades.panel(this, c);
        Utilidades.texto(this, p, getString(R.string.datos_centro), 1).setTextSize(17);
        Utilidades.texto(this, p, getString(R.string.datos_centro_desc), 2);
        dato(p, R.string.nombre_centro, bd.config("nombre"));
        dato(p, R.string.telefono, bd.config("telefono"));
        dato(p, R.string.correo_contacto, bd.config("correo"));
        dato(p, R.string.horario_apertura, bd.config("horario"));
        TextView resumen = Utilidades.texto(this, p, getString(R.string.resumen_centro,
                bd.numero("SELECT COUNT(*) FROM usuarios"), bd.numero("SELECT COUNT(*) FROM clases"),
                bd.numero("SELECT COUNT(*) FROM salas")), 2);
        resumen.setTypeface(android.graphics.Typeface.MONOSPACE);
        resumen.setPadding(0, Utilidades.dp(this, 10), 0, 0);

        // --- Mi cuenta ---
        p = Utilidades.panel(this, c);
        Utilidades.texto(this, p, getString(R.string.mi_cuenta), 1).setTextSize(17);
        View form = LayoutInflater.from(this).inflate(R.layout.form_perfil, p, false);
        p.addView(form);
        EditText etNombre = form.findViewById(R.id.etNombre), etApellidos = form.findViewById(R.id.etApellidos),
                etEmail = form.findViewById(R.id.etEmail), etTelefono = form.findViewById(R.id.etTelefono);
        etNombre.setText(yo.nombre);
        etApellidos.setText(yo.apellidos);
        etEmail.setText(yo.email);
        etTelefono.setText(yo.telefono);
        Formulario f = new Formulario()
                .campo(etNombre, form.findViewById(R.id.tvErrNombre), x -> Validacion.nombre(this, x, false))
                .campo(etApellidos, form.findViewById(R.id.tvErrApellidos), x -> Validacion.nombre(this, x, true))
                .campo(etEmail, form.findViewById(R.id.tvErrEmail), x -> Validacion.email(this, x))
                .campo(etTelefono, form.findViewById(R.id.tvErrTelefono), x -> Validacion.telefono(this, x));
        Utilidades.boton(this, p, getString(R.string.guardar_cambios), R.layout.boton, v -> {
            if (!f.validar()) {
                Utilidades.toast(this, getString(R.string.revisa_campos));
                return;
            }
            yo.nombre = etNombre.getText().toString().trim();
            yo.apellidos = etApellidos.getText().toString().trim();
            yo.email = etEmail.getText().toString().trim().toLowerCase(Locale.ROOT);
            yo.telefono = etTelefono.getText().toString().trim();
            String error = bd.actualizarDatosUsuario(yo);
            if (error != null) {
                Utilidades.aviso(this, getString(R.string.mi_cuenta), error);
                return;
            }
            Utilidades.toast(this, getString(R.string.ok_perfil));
            refrescar();
        });
        Utilidades.boton(this, p, getString(R.string.cambiar_contrasena), R.layout.boton_suave, v -> PerfilActivity.cambiarPassword(this));

        // --- Notificaciones del administrador ---
        LinearLayout espacio = new LinearLayout(this);
        espacio.setPadding(0, Utilidades.dp(this, 8), 0, 0);
        c.addView(espacio);
        Utilidades.tituloSeccion(this, c, getString(R.string.notificaciones),
                getString(R.string.avisos_admin) + " · " + getString(R.string.n_sin_leer, bd.noLeidas(yo.id)));
        Utilidades.boton(this, c, getString(R.string.marcar_leidas), R.layout.boton_suave, v -> {
            bd.marcarLeidas(yo.id);
            Utilidades.toast(this, getString(R.string.ok_leidas));
            refrescar();
        });
        LinearLayout avisos = new LinearLayout(this);
        avisos.setOrientation(LinearLayout.VERTICAL);
        avisos.setPadding(0, Utilidades.dp(this, 10), 0, 0);
        c.addView(avisos);
        java.util.ArrayList<String[]> lista = bd.notificaciones(yo.id, 12);
        if (lista.isEmpty()) Utilidades.vacio(this, avisos, getString(R.string.sin_notificaciones));
        Utilidades.pintarTarjetas(this, avisos, Utilidades.tarjetasAvisos(this, lista), null);

        // --- Datos de demostración ---
        p = Utilidades.panel(this, c);
        Utilidades.texto(this, p, getString(R.string.datos_demo), 1).setTextSize(17);
        Utilidades.texto(this, p, getString(R.string.datos_demo_desc), 2);
        Utilidades.boton(this, p, getString(R.string.restablecer_datos), R.layout.boton_peligro, v ->
                Utilidades.confirmar(this, getString(R.string.restablecer_pregunta), getString(R.string.restablecer_desc),
                        getString(R.string.restablecer), () -> {
                            boolean conApi = bd.remoto();
                            bd.reiniciarDatos();
                            if (conApi) {
                                // La API cierra todas las sesiones al restablecer: se vuelve al login
                                Utilidades.toast(this, getString(R.string.ok_restablecido));
                                Utilidades.cerrarSesion(this);
                                return;
                            }
                            // Se vuelve a crear la sesión del administrador (la tabla sesiones se ha vaciado)
                            Utilidades.usuarioLogado = bd.buscarUsuario(yo.id);
                            if (Utilidades.usuarioLogado == null) {
                                Utilidades.cerrarSesion(this);
                                return;
                            }
                            yo = Utilidades.usuarioLogado;
                            Utilidades.guardarToken(this, bd.crearSesion(yo.id));
                            Utilidades.toast(this, getString(R.string.ok_restablecido));
                            refrescar();
                        }));
    }

    /**
     * Etiqueta y valor de solo lectura
     */
    private void dato(LinearLayout p, int etiqueta, String valor) {
        TextView et = Utilidades.texto(this, p, getString(etiqueta), 2);
        et.setTypeface(null, android.graphics.Typeface.BOLD);
        et.setPadding(0, Utilidades.dp(this, 8), 0, 0);
        TextView v = Utilidades.texto(this, p, valor, 0);
        v.setBackgroundResource(R.drawable.bg_caja_gris);
        int pad = Utilidades.dp(this, 10);
        v.setPadding(pad, pad, pad, pad);
    }
}
