package com.example.rios_iker_losrizos.controladores;

import java.util.Locale;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Mi perfil de cliente, monitor y nutricionista (PaginaPerfil y * /perfil.tsx en la web)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class PerfilActivity extends PanelActivity {

    // Tramos horarios de los monitores (HORARIOS_MONITOR en la web)
    public static final String[] HORARIOS_MONITOR = {
            "Lunes a viernes, 07:00 - 15:00",
            "Lunes a viernes, 09:00 - 17:00",
            "Lunes a viernes, 14:00 - 22:00",
            "Lunes, miércoles y viernes, 08:00 - 16:00",
            "Martes y jueves, 10:00 - 18:00",
            "Fines de semana, 09:00 - 14:00",
    };

    private EditText etNombre, etApellidos, etEmail, etTelefono;
    private EditText etDescripcion, etColegiado, etEspecialidadNutri, etPresentacion;
    private Spinner spEspecialidad, spHorario;
    private TextView tvErrEspecialidad, tvErrHorario;
    private Button btnPrincipal, btnSecundario;
    private Formulario form;
    private ArrayList<String> especialidades;
    private boolean editando = false;

    @Override
    protected int layout() { return R.layout.activity_perfil; }

    @Override
    protected int titulo() { return R.string.mi_perfil; }

    @Override
    protected String rol() { return null; }

    @Override
    protected void iniciar() {
        if (yo.esAdmin()) { // el administrador edita su cuenta en Configuración
            startActivity(new android.content.Intent(this, ConfiguracionActivity.class));
            finish();
            return;
        }
        etNombre = findViewById(R.id.etNombre);
        etApellidos = findViewById(R.id.etApellidos);
        etEmail = findViewById(R.id.etEmail);
        etTelefono = findViewById(R.id.etTelefono);
        btnPrincipal = findViewById(R.id.btnPrincipal);
        btnSecundario = findViewById(R.id.btnSecundario);
        ((TextView) findViewById(R.id.tvTituloSeccion)).setText(R.string.mi_perfil);

        form = new Formulario()
                .campo(etNombre, findViewById(R.id.tvErrNombre), v -> Validacion.nombre(this, v, false))
                .campo(etApellidos, findViewById(R.id.tvErrApellidos), v -> Validacion.nombre(this, v, true))
                .campo(etEmail, findViewById(R.id.tvErrEmail), v -> Validacion.email(this, v))
                .campo(etTelefono, findViewById(R.id.tvErrTelefono), v -> Validacion.telefono(this, v));

        if (yo.esCliente()) {
            findViewById(R.id.grupoCliente).setVisibility(View.VISIBLE);
        } else if (yo.esMonitor()) {
            View g = findViewById(R.id.grupoMonitor);
            g.setVisibility(View.VISIBLE);
            spEspecialidad = g.findViewById(R.id.spEspecialidad);
            spHorario = g.findViewById(R.id.spHorario);
            tvErrEspecialidad = g.findViewById(R.id.tvErrEspecialidad);
            tvErrHorario = g.findViewById(R.id.tvErrHorario);
            etDescripcion = g.findViewById(R.id.etDescripcion);
            // Especialidad: las actividades del centro
            especialidades = new ArrayList<>();
            especialidades.add(getString(R.string.selecciona_especialidad));
            for (Actividad a : bd.listaActividades()) especialidades.add(a.nombre);
            if (!especialidades.contains(yo.especialidad)) especialidades.add(yo.especialidad);
            Utilidades.rellenarLista(this, spEspecialidad, especialidades);
            ArrayList<String> horarios = new ArrayList<>();
            horarios.add(getString(R.string.selecciona_horario));
            horarios.addAll(Arrays.asList(HORARIOS_MONITOR));
            if (!horarios.contains(yo.horario)) horarios.add(yo.horario);
            Utilidades.rellenarLista(this, spHorario, horarios);
            Formulario.quitarErrorAlElegir(spEspecialidad, tvErrEspecialidad);
            Formulario.quitarErrorAlElegir(spHorario, tvErrHorario);
            form.campo(etDescripcion, g.findViewById(R.id.tvErrDescripcion), v -> Validacion.texto(this, v, 20, R.string.la_descripcion));
        } else if (yo.esNutri()) {
            View g = findViewById(R.id.grupoNutri);
            g.setVisibility(View.VISIBLE);
            etColegiado = g.findViewById(R.id.etColegiado);
            etEspecialidadNutri = g.findViewById(R.id.etEspecialidad);
            etPresentacion = g.findViewById(R.id.etPresentacion);
            form.campo(etColegiado, g.findViewById(R.id.tvErrColegiado), v -> Validacion.texto(this, v, 4, R.string.el_colegiado))
                    .campo(etEspecialidadNutri, g.findViewById(R.id.tvErrEspecialidadNutri), v -> Validacion.texto(this, v, 3, R.string.la_especialidad))
                    .campo(etPresentacion, g.findViewById(R.id.tvErrPresentacion), v -> Validacion.texto(this, v, 20, R.string.la_presentacion));
        }

        btnPrincipal.setOnClickListener(v -> {
            if (editando) guardar();
            else modoEdicion(true);
        });
        btnSecundario.setOnClickListener(v -> {
            if (editando) {
                modoEdicion(false);
                cargar(); // deja los datos como estaban
            } else {
                cambiarPassword(this);
            }
        });
    }

    @Override
    protected void cargar() {
        if (editando || etNombre == null) return; // no borra lo que está escribiendo
        yo = bd.buscarUsuario(yo.id);
        Utilidades.usuarioLogado = yo;
        String sub;
        if (yo.esCliente()) sub = getString(R.string.cliente_desde, Utilidades.fechaCorta(yo.fechaAlta));
        else if (yo.esMonitor()) sub = getString(R.string.monitor_de, yo.especialidad);
        else sub = getString(R.string.nutri_colegiado, yo.especialidad, yo.colegiado);
        ((TextView) findViewById(R.id.tvDescripcionSeccion)).setText(sub);
        ((TextView) findViewById(R.id.tvAvatarPerfil)).setText(Utilidades.iniciales(yo.nombre, yo.apellidos));
        ((TextView) findViewById(R.id.tvNombrePerfil)).setText(yo.nombreCompleto());
        ((TextView) findViewById(R.id.tvEmailPerfil)).setText(yo.email);
        etNombre.setText(yo.nombre);
        etApellidos.setText(yo.apellidos);
        etEmail.setText(yo.email);
        etTelefono.setText(yo.telefono);
        if (yo.esCliente()) {
            View g = findViewById(R.id.grupoCliente);
            ((EditText) g.findViewById(R.id.etNacimiento)).setText(Utilidades.fechaCorta(yo.fechaNacimiento));
            ((EditText) g.findViewById(R.id.etAlta)).setText(Utilidades.fechaCorta(yo.fechaAlta));
            g.findViewById(R.id.etNacimiento).setEnabled(false);
            g.findViewById(R.id.etAlta).setEnabled(false);
        } else if (yo.esMonitor()) {
            spEspecialidad.setSelection(Math.max(0, especialidades.indexOf(yo.especialidad)));
            int h = Arrays.asList(HORARIOS_MONITOR).indexOf(yo.horario);
            spHorario.setSelection(h < 0 ? spHorario.getCount() - 1 : h + 1);
            etDescripcion.setText(yo.descripcion);
        } else if (yo.esNutri()) {
            etColegiado.setText(yo.colegiado);
            etEspecialidadNutri.setText(yo.especialidad);
            etPresentacion.setText(yo.presentacion);
        }
        modoEdicion(false);
    }

    /**
     * Activa o desactiva las cajas y cambia los botones (Editar perfil / Guardar)
     */
    private void modoEdicion(boolean si) {
        editando = si;
        View[] cajas = {etNombre, etApellidos, etEmail, etTelefono, etDescripcion, etColegiado, etEspecialidadNutri,
                etPresentacion, spEspecialidad, spHorario};
        for (View v : cajas) if (v != null) v.setEnabled(si);
        btnPrincipal.setText(si ? R.string.guardar : R.string.editar_perfil);
        btnSecundario.setText(si ? R.string.cancelar : R.string.cambiar_contrasena);
        if (!si) {
            form.limpiar();
            if (tvErrEspecialidad != null) {
                tvErrEspecialidad.setVisibility(View.GONE);
                tvErrHorario.setVisibility(View.GONE);
            }
        }
    }

    private void guardar() {
        boolean bien = form.validar();
        if (yo.esMonitor()) {
            boolean esp = spEspecialidad.getSelectedItemPosition() > 0;
            boolean hor = spHorario.getSelectedItemPosition() > 0;
            tvErrEspecialidad.setText(R.string.selecciona_especialidad_punto);
            tvErrEspecialidad.setVisibility(esp ? View.GONE : View.VISIBLE);
            tvErrHorario.setText(R.string.selecciona_horario_punto);
            tvErrHorario.setVisibility(hor ? View.GONE : View.VISIBLE);
            bien = bien && esp && hor;
        }
        if (!bien) {
            Utilidades.toast(this, getString(R.string.revisa_campos));
            return;
        }
        yo.nombre = etNombre.getText().toString().trim();
        yo.apellidos = etApellidos.getText().toString().trim();
        yo.email = etEmail.getText().toString().trim().toLowerCase(Locale.ROOT);
        yo.telefono = etTelefono.getText().toString().trim();
        String error = bd.actualizarDatosUsuario(yo);
        if (error == null && yo.esMonitor()) {
            bd.guardarPerfilMonitor(yo.idPerfil, spEspecialidad.getSelectedItem().toString(),
                    spHorario.getSelectedItem().toString(), etDescripcion.getText().toString());
        } else if (error == null && yo.esNutri()) {
            error = bd.guardarPerfilNutri(yo.idPerfil, etColegiado.getText().toString(),
                    etEspecialidadNutri.getText().toString(), etPresentacion.getText().toString());
        }
        if (error != null) {
            Utilidades.aviso(this, getString(R.string.mi_perfil), error);
            return;
        }
        Utilidades.toast(this, getString(R.string.ok_perfil));
        editando = false;
        cargar();
    }

    /**
     * Ventana "Cambiar contraseña" (la usa también Configuración del administrador)
     */
    public static void cambiarPassword(android.app.Activity a) {
        View v = LayoutInflater.from(a).inflate(R.layout.dialogo_password, null);
        EditText etActual = v.findViewById(R.id.etActual);
        EditText etNueva = v.findViewById(R.id.etNueva);
        EditText etRepetida = v.findViewById(R.id.etRepetida);
        Formulario f = new Formulario()
                .campo(etActual, v.findViewById(R.id.tvErrActual), x -> x.isEmpty() ? a.getString(R.string.v_password_actual) : null)
                .campo(etNueva, v.findViewById(R.id.tvErrNueva), x -> Validacion.password(a, x, false))
                .campo(etRepetida, v.findViewById(R.id.tvErrRepetida), x -> Validacion.confirmacion(a, etNueva.getText().toString(), x));
        AlertDialog d = new AlertDialog.Builder(a).setTitle(R.string.cambiar_contrasena).setView(v)
                .setPositiveButton(R.string.guardar_contrasena, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (!f.validar()) return;
            com.example.rios_iker_losrizos.bbdd.Consultas bd = new com.example.rios_iker_losrizos.bbdd.Consultas(a);
            int id = Utilidades.usuarioLogado.id;
            if (!bd.passwordCorrecta(id, etActual.getText().toString())) {
                TextView err = v.findViewById(R.id.tvErrActual);
                err.setText(R.string.err_password_actual);
                err.setVisibility(View.VISIBLE);
                etActual.setBackgroundResource(R.drawable.bg_campo_error);
                return;
            }
            String error = bd.cambiarPassword(id, etActual.getText().toString(), etNueva.getText().toString());
            if (error != null) {
                Utilidades.aviso(a, a.getString(R.string.cambiar_contrasena), error);
                return;
            }
            d.dismiss();
            Utilidades.toast(a, a.getString(R.string.ok_password_actualizada));
        });
    }
}
