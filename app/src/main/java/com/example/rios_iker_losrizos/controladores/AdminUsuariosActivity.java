package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Gestión de clientes y de monitores del administrador (admin.clientes.tsx y admin.monitores.tsx).
 * Las dos pantallas son casi iguales, así que comparten esta clase; cada una dice su rol.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public abstract class AdminUsuariosActivity extends ListaActivity {

    /**
     * Dice si la pantalla gestiona clientes o monitores.
     * @return true para clientes, false para monitores
     */
    protected abstract boolean esCliente();

    private ArrayList<Usuario> usuarios = new ArrayList<>();

    @Override
    protected int titulo() { return esCliente() ? R.string.clientes : R.string.monitores; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void preparar() {
        ver(etBuscar);
        etBuscar.setHint(esCliente() ? R.string.buscar_cliente_largo : R.string.buscar_monitor_largo);
        Utilidades.alEscribir(etBuscar, this::cargar);
        if (esCliente()) {
            ver(spFiltro1);
            Utilidades.rellenarLista(this, spFiltro1, Arrays.asList(getString(R.string.todos_estados),
                    getString(R.string.activos), getString(R.string.inactivos)));
            Utilidades.alElegir(spFiltro1, this::cargar);
        }
        ver(btnAccion);
        btnAccion.setText(esCliente() ? R.string.nuevo_cliente_mas : R.string.nuevo_monitor_mas);
        btnAccion.setOnClickListener(v -> formulario(null));
    }

    @Override
    protected void cargar() {
        String b = etBuscar.getText().toString();
        int total;
        if (esCliente()) {
            int e = spFiltro1.getSelectedItemPosition();
            usuarios = bd.listaClientes(b, e == 1 ? "activo" : e == 2 ? "inactivo" : "");
            total = bd.numero("SELECT COUNT(*) FROM clientes");
            tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_clientes_registrados, 1, total));
        } else {
            usuarios = bd.listaMonitores(b);
            total = bd.numero("SELECT COUNT(*) FROM monitores");
            tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_monitores_plantilla, 1, total));
        }
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Usuario u : usuarios) {
            Tarjeta t = new Tarjeta(u.id, u.nombreCompleto());
            t.avatar = Utilidades.iniciales(u.nombre, u.apellidos);
            t.subtitulo = u.email + " · " + u.telefono;
            t.fecha = esCliente() ? getString(R.string.alta_fecha, Utilidades.fechaCorta(u.fechaAlta)) : u.especialidad + " · " + u.horario;
            t.etiqueta = getString(u.activo() ? R.string.activo : R.string.inactivo);
            t.tono = u.activo() ? "ok" : "neutro";
            t.accion = getString(R.string.gestionar);
            lista.add(t);
        }
        mostrar(lista, getString(esCliente() ? R.string.sin_clientes_busqueda : R.string.sin_monitores_busqueda));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        Usuario u = null;
        for (Usuario x : usuarios) if (x.id == t.id) u = x;
        if (u == null) return;
        final Usuario us = u;
        ArrayList<String> opciones = new ArrayList<>();
        if (esCliente()) opciones.add(getString(R.string.ver_ficha));
        opciones.add(getString(R.string.editar));
        opciones.add(getString(us.activo() ? R.string.desactivar : R.string.activar));
        opciones.add(getString(R.string.eliminar));
        new AlertDialog.Builder(this).setTitle(us.nombreCompleto())
                .setItems(opciones.toArray(new String[0]), (d, i) -> {
                    String op = opciones.get(i);
                    if (op.equals(getString(R.string.ver_ficha))) ficha(us);
                    else if (op.equals(getString(R.string.editar))) formulario(us);
                    else if (op.equals(getString(R.string.eliminar))) eliminar(us);
                    else {
                        bd.alternarEstado(us.id);
                        Utilidades.toast(this, getString(esCliente()
                                ? (us.activo() ? R.string.ok_cliente_desactivado : R.string.ok_cliente_activado)
                                : R.string.ok_estado));
                        refrescar();
                    }
                }).show();
    }

    /**
     * Ficha del cliente (solo lectura)
     */
    private void ficha(Usuario u) {
        String texto = getString(R.string.dato_correo, u.email) + "\n"
                + getString(R.string.dato_telefono, u.telefono) + "\n"
                + getString(R.string.dato_nacimiento, Utilidades.fechaCorta(u.fechaNacimiento)) + "\n"
                + getString(R.string.dato_alta, Utilidades.fechaCorta(u.fechaAlta)) + "\n"
                + getString(R.string.dato_estado, getString(u.activo() ? R.string.activo : R.string.inactivo)) + "\n"
                + getString(R.string.dato_reservas_activas, bd.reservasActivasCliente(u.idPerfil)) + "\n"
                + getString(R.string.dato_puntos, bd.saldo(u.idPerfil));
        Utilidades.aviso(this, u.nombreCompleto(), texto);
    }

    private void eliminar(Usuario u) {
        Utilidades.confirmar(this, getString(esCliente() ? R.string.eliminar_cliente_pregunta : R.string.eliminar_monitor_pregunta),
                getString(esCliente() ? R.string.eliminar_cliente_desc : R.string.eliminar_monitor_desc),
                getString(R.string.eliminar), () -> {
                    bd.borrarUsuario(u.id);
                    Utilidades.toast(this, getString(esCliente() ? R.string.ok_cliente_eliminado : R.string.ok_monitor_eliminado));
                    refrescar();
                });
    }

    /**
     * Formulario de nuevo (u == null) o editar
     */
    private void formulario(Usuario u) {
        boolean nuevo = u == null;
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_usuario, null);
        EditText etNombre = v.findViewById(R.id.etNombre), etApellidos = v.findViewById(R.id.etApellidos),
                etEmail = v.findViewById(R.id.etEmail), etTelefono = v.findViewById(R.id.etTelefono),
                etNacimiento = v.findViewById(R.id.etNacimiento), etAlta = v.findViewById(R.id.etAlta),
                etDescripcion = v.findViewById(R.id.etDescripcion), etPassword = v.findViewById(R.id.etPassword);
        Spinner spEspecialidad = v.findViewById(R.id.spEspecialidad), spHorario = v.findViewById(R.id.spHorario),
                spEstado = v.findViewById(R.id.spEstado);
        TextView tvErrEsp = v.findViewById(R.id.tvErrEspecialidad), tvErrHor = v.findViewById(R.id.tvErrHorario);
        v.findViewById(esCliente() ? R.id.grupoMonitor : R.id.grupoCliente).setVisibility(View.GONE);
        ((TextView) v.findViewById(R.id.tvEtiquetaPassword)).setText(nuevo ? R.string.contrasena : R.string.nueva_contrasena_opcional);
        Utilidades.rellenarLista(this, spEstado, Arrays.asList(getString(R.string.activo), getString(R.string.inactivo)));
        Formulario.cajaFecha(this, etNacimiento);
        Formulario.cajaFecha(this, etAlta);

        ArrayList<String> especialidades = new ArrayList<>();
        especialidades.add(getString(R.string.selecciona_especialidad));
        for (Actividad a : bd.listaActividades()) especialidades.add(a.nombre);
        ArrayList<String> horarios = new ArrayList<>();
        horarios.add(getString(R.string.selecciona_horario));
        horarios.addAll(Arrays.asList(PerfilActivity.HORARIOS_MONITOR));
        if (!nuevo && !esCliente()) {
            if (!especialidades.contains(u.especialidad)) especialidades.add(u.especialidad);
            if (!horarios.contains(u.horario)) horarios.add(u.horario);
        }
        Utilidades.rellenarLista(this, spEspecialidad, especialidades);
        Utilidades.rellenarLista(this, spHorario, horarios);
        Formulario.quitarErrorAlElegir(spEspecialidad, tvErrEsp);
        Formulario.quitarErrorAlElegir(spHorario, tvErrHor);

        if (nuevo) {
            etNacimiento.setText(R.string.nacimiento_por_defecto);
            etAlta.setText(Utilidades.hoy());
            spHorario.setSelection(2); // "Lunes a viernes, 09:00 - 17:00", como en la web
        } else {
            etNombre.setText(u.nombre);
            etApellidos.setText(u.apellidos);
            etEmail.setText(u.email);
            etTelefono.setText(u.telefono);
            etNacimiento.setText(u.fechaNacimiento);
            etAlta.setText(u.fechaAlta);
            etDescripcion.setText(u.descripcion);
            spEspecialidad.setSelection(Math.max(0, especialidades.indexOf(u.especialidad)));
            spHorario.setSelection(Math.max(0, horarios.indexOf(u.horario)));
            spEstado.setSelection(u.activo() ? 0 : 1);
            etAlta.setEnabled(false); // la fecha de alta no se cambia al editar
        }

        Formulario f = new Formulario()
                .campo(etNombre, v.findViewById(R.id.tvErrNombre), x -> Validacion.nombre(this, x, false))
                .campo(etApellidos, v.findViewById(R.id.tvErrApellidos), x -> Validacion.nombre(this, x, true))
                .campo(etEmail, v.findViewById(R.id.tvErrEmail), x -> Validacion.email(this, x))
                .campo(etTelefono, v.findViewById(R.id.tvErrTelefono), x -> Validacion.telefono(this, x))
                .campo(etPassword, v.findViewById(R.id.tvErrPassword), x -> Validacion.password(this, x, !nuevo));
        if (esCliente()) {
            f.campo(etNacimiento, v.findViewById(R.id.tvErrNacimiento), x -> Validacion.fechaNacimiento(this, x));
            if (nuevo) f.campo(etAlta, v.findViewById(R.id.tvErrAlta), x -> Validacion.fechaAlta(this, x));
        } else {
            f.campo(etDescripcion, v.findViewById(R.id.tvErrDescripcion), x -> Validacion.texto(this, x, 20, R.string.la_descripcion));
        }

        int titulo = esCliente() ? (nuevo ? R.string.nuevo_cliente : R.string.editar_cliente) : (nuevo ? R.string.nuevo_monitor : R.string.editar_monitor);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(titulo).setView(v)
                .setPositiveButton(esCliente() ? R.string.guardar_cliente : R.string.guardar_monitor, null)
                .setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            boolean bien = f.validar();
            if (!esCliente()) {
                boolean esp = spEspecialidad.getSelectedItemPosition() > 0, hor = spHorario.getSelectedItemPosition() > 0;
                tvErrEsp.setText(R.string.selecciona_especialidad_punto);
                tvErrEsp.setVisibility(esp ? View.GONE : View.VISIBLE);
                tvErrHor.setText(R.string.selecciona_horario_punto);
                tvErrHor.setVisibility(hor ? View.GONE : View.VISIBLE);
                bien = bien && esp && hor;
            }
            if (!bien) {
                Utilidades.toast(this, getString(R.string.revisa_campos));
                return;
            }
            Usuario g = nuevo ? new Usuario() : u;
            g.rol = esCliente() ? "cliente" : "monitor";
            g.nombre = etNombre.getText().toString();
            g.apellidos = etApellidos.getText().toString();
            g.email = etEmail.getText().toString();
            g.telefono = etTelefono.getText().toString();
            g.password = etPassword.getText().toString();
            g.estado = spEstado.getSelectedItemPosition() == 0 ? "activo" : "inactivo";
            g.fechaNacimiento = etNacimiento.getText().toString();
            g.fechaAlta = etAlta.getText().toString();
            g.especialidad = spEspecialidad.getSelectedItem().toString();
            g.horario = spHorario.getSelectedItem().toString();
            g.descripcion = etDescripcion.getText().toString();
            String error = bd.guardarUsuario(g);
            if (error != null) {
                TextView err = v.findViewById(R.id.tvErrEmail);
                err.setText(error);
                err.setVisibility(View.VISIBLE);
                return;
            }
            d.dismiss();
            Utilidades.toast(this, getString(esCliente() ? (nuevo ? R.string.ok_cliente_creado : R.string.ok_cliente_guardado)
                    : (nuevo ? R.string.ok_monitor_creado : R.string.ok_monitor_guardado)));
            refrescar();
        });
    }
}
