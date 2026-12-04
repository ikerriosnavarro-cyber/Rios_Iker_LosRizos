package com.example.rios_iker_losrizos.controladores;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.bbdd.ApiClient;
import com.example.rios_iker_losrizos.bbdd.Consultas;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Correo;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

/**
 * Pantalla de acceso (routes/index.tsx de la web)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class LoginActivity extends AppCompatActivity {

    // Cuentas de demostración: rol, correo y contraseña (las mismas que la web)
    private static final String[][] DEMOS = {
            {"admin", "admin@losrizos.com", "admin123"},
            {"monitor", "monitor@losrizos.com", "monitor123"},
            {"cliente", "cliente@losrizos.com", "cliente123"},
            {"nutricionista", "nutricionista@losrizos.com", "Nutri123"},
    };

    private Consultas bd;
    private EditText etEmail, etPassword;
    private TextView tvError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bd = new Consultas(this);
        ApiClient.despertar(); // Render tarda en arrancar si estaba dormida

        // Si ya había una sesión guardada (y no ha caducado), entra directamente
        if (Utilidades.usuarioLogado == null) {
            String token = Utilidades.leerToken(this);
            if (!token.isEmpty()) Utilidades.usuarioLogado = bd.usuarioDeSesion(token);
        }
        if (Utilidades.usuarioLogado != null) {
            entrar();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return insets;
        });

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        tvError = findViewById(R.id.tvError);

        // Datos del centro
        ((TextView) findViewById(R.id.tvNumActividades)).setText(String.valueOf(bd.numero("SELECT COUNT(*) FROM actividades")));
        ((TextView) findViewById(R.id.tvNumMonitores)).setText(String.valueOf(bd.numero("SELECT COUNT(*) FROM monitores")));
        ((TextView) findViewById(R.id.tvNumSalas)).setText(String.valueOf(bd.numero("SELECT COUNT(*) FROM salas")));
        ((TextView) findViewById(R.id.tvNumNutris)).setText(String.valueOf(bd.numero(
                "SELECT COUNT(*) FROM nutricionistas n JOIN usuarios u ON u.id = n.usuario_id WHERE u.estado = 'activo'")));

        TextView tvIdioma = findViewById(R.id.tvIdioma);
        tvIdioma.setText(Utilidades.nombreIdiomaActual(this));
        tvIdioma.setOnClickListener(v -> Utilidades.elegirIdioma(this));

        // Botones de las cuentas de demostración: rellenan el correo y la contraseña
        LinearLayout llDemos = findViewById(R.id.llDemos);
        for (String[] d : DEMOS) {
            View fila = LayoutInflater.from(this).inflate(R.layout.fila_demo, llDemos, false);
            ((TextView) fila.findViewById(R.id.tvRolDemo)).setText(Utilidades.nombreRol(this, d[0]));
            ((TextView) fila.findViewById(R.id.tvDatosDemo)).setText(getString(R.string.dos_datos, d[1], d[2]));
            fila.setOnClickListener(v -> {
                etEmail.setText(d[1]);
                etPassword.setText(d[2]);
                tvError.setVisibility(View.GONE);
            });
            llDemos.addView(fila);
        }

        // Si viene del registro de nutricionistas, se rellena el correo
        String email = getIntent().getStringExtra("email");
        if (email != null) {
            etEmail.setText(email);
            TextView tvAviso = findViewById(R.id.tvAviso);
            tvAviso.setText(R.string.ok_cuenta_creada);
            tvAviso.setVisibility(View.VISIBLE);
        }

        findViewById(R.id.btnEntrar).setOnClickListener(v -> iniciarSesion());
        findViewById(R.id.tvOlvido).setOnClickListener(v -> ventanaRecuperar());
        findViewById(R.id.tvRegistroNutri).setOnClickListener(v -> startActivity(new Intent(this, RegistroNutriActivity.class)));
    }

    private void iniciarSesion() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        if (email.isEmpty() || password.isEmpty()) {
            tvError.setText(R.string.err_login_vacio);
            tvError.setVisibility(View.VISIBLE);
            return;
        }
        Usuario u = bd.login(email, password);
        if (u == null) {
            tvError.setText(R.string.err_login);
            tvError.setVisibility(View.VISIBLE);
            return;
        }
        Utilidades.usuarioLogado = u;
        Utilidades.guardarToken(this, bd.crearSesion(u.id));
        entrar();
    }

    /**
     * Antes de entrar se pone al día la semana y se dan los puntos de las clases ya terminadas
     * (en la web lo hacía una tarea programada del servidor)
     */
    private void entrar() {
        bd.actualizarSemana();
        bd.otorgarPuntos();
        Utilidades.irAInicio(this);
        finish();
    }

    /**
     * Ventana "Recuperar contraseña"
     */
    private void ventanaRecuperar() {
        View vista = LayoutInflater.from(this).inflate(R.layout.dialogo_recuperar, null);
        EditText etCorreo = vista.findViewById(R.id.etCorreoRecuperar);
        TextView tvErr = vista.findViewById(R.id.tvErrCorreoRecuperar);
        etCorreo.setText(etEmail.getText());
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(R.string.recuperar_password)
                .setView(vista)
                .setPositiveButton(R.string.enviar_enlace, null)
                .setNegativeButton(R.string.cancelar, null)
                .create();
        d.show();
        // El botón no cierra la ventana si hay error
        Button enviar = d.getButton(AlertDialog.BUTTON_POSITIVE);
        enviar.setOnClickListener(v -> {
            String correo = etCorreo.getText().toString().trim();
            String error = Validacion.email(this, correo);
            String token = error == null ? bd.crearRecuperacion(correo) : null;
            if (error == null && token == null) error = getString(R.string.err_correo_no_existe);
            if (error != null) {
                tvErr.setText(error);
                tvErr.setVisibility(View.VISIBLE);
                etCorreo.setBackgroundResource(R.drawable.bg_campo_error);
                return;
            }
            d.dismiss();
            if (Consultas.CODIGO_POR_API.equals(token)) {
                // Con la API el correo lo manda el servidor
                new AlertDialog.Builder(this)
                        .setTitle(R.string.correo_enviado)
                        .setMessage(getString(R.string.correo_enviado_texto, correo))
                        .setPositiveButton(R.string.escribir_codigo, (x, w) -> startActivity(new Intent(this, RecuperarActivity.class)))
                        .setNegativeButton(R.string.cerrar, null)
                        .show();
                return;
            }
            enviarCorreo(correo, token);
        });
    }

    /**
     * Envía el código por Gmail en segundo plano. Si no se puede (sin configurar, sin internet,
     * Gmail rechaza los datos o no responde) se explica por qué y se enseña el correo simulado.
     */
    private void enviarCorreo(String correo, String token) {
        // Ventana "Enviando el correo…" con la rueda de carga (no se puede cerrar mientras envía)
        LinearLayout fila = new LinearLayout(this);
        fila.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int m = Utilidades.dp(this, 24);
        fila.setPadding(m, m, m, m);
        fila.addView(new android.widget.ProgressBar(this));
        TextView tv = new TextView(this);
        tv.setText(R.string.enviando_correo);
        tv.setPadding(m, 0, 0, 0);
        fila.addView(tv);
        AlertDialog espera = new AlertDialog.Builder(this).setView(fila).setCancelable(false).show();
        Correo.enviarRecuperacion(this, correo, bd.nombrePorEmail(correo), token, resultado -> {
            espera.dismiss();
            if (isFinishing() || isDestroyed()) return;
            if (resultado == Correo.ENVIADO) {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.correo_enviado)
                        .setMessage(getString(R.string.correo_enviado_texto, correo))
                        .setPositiveButton(R.string.escribir_codigo, (x, w) ->
                                startActivity(new Intent(this, RecuperarActivity.class)))
                        .setNegativeButton(R.string.cerrar, null)
                        .show();
                return;
            }
            int motivo;
            if (resultado == Correo.SIN_CONFIGURAR) motivo = R.string.err_correo_sin_configurar;
            else if (resultado == Correo.SIN_INTERNET) motivo = R.string.err_correo_sin_internet;
            else if (resultado == Correo.CREDENCIALES_MAL) motivo = R.string.err_correo_credenciales;
            else motivo = R.string.err_correo_envio;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.correo_no_enviado)
                    .setMessage(motivo)
                    .setPositiveButton(R.string.ver_correo, (x, w) -> correoSimulado(correo, token))
                    .setCancelable(false)
                    .show();
        });
    }

    /**
     * No hay servidor de correo: se enseña el correo que se habría enviado, con su código
     */
    private void correoSimulado(String correo, String token) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.correo_simulado)
                .setMessage(getString(R.string.correo_simulado_texto, correo, token))
                .setPositiveButton(R.string.abrir_enlace, (x, w) -> {
                    Intent i = new Intent(this, RecuperarActivity.class);
                    i.putExtra("token", token);
                    startActivity(i);
                })
                .setNegativeButton(R.string.cerrar, null)
                .show();
    }
}
