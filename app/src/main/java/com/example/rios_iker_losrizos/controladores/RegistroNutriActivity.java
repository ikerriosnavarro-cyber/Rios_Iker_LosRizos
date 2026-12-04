package com.example.rios_iker_losrizos.controladores;

import java.util.Locale;
import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.bbdd.Consultas;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

/**
 * Registro público de nutricionistas (routes/registro-nutricionista.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class RegistroNutriActivity extends AppCompatActivity {

    private EditText etNombre, etApellidos, etEmail, etTelefono, etColegiado, etEspecialidad, etPresentacion, etPassword, etConfirmar;
    private Formulario form;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Utilidades.prepararPublica(this, R.layout.activity_registro_nutri);
        ((TextView) findViewById(R.id.tvSubMarca)).setText(R.string.gestion_deportiva);

        etNombre = findViewById(R.id.etNombre);
        etApellidos = findViewById(R.id.etApellidos);
        etEmail = findViewById(R.id.etEmail);
        etTelefono = findViewById(R.id.etTelefono);
        etColegiado = findViewById(R.id.etColegiado);
        etEspecialidad = findViewById(R.id.etEspecialidad);
        etPresentacion = findViewById(R.id.etPresentacion);
        etPassword = findViewById(R.id.etPassword);
        etConfirmar = findViewById(R.id.etConfirmar);
        etEspecialidad.setText(R.string.nutricion_deportiva); // valor inicial de la web

        form = new Formulario()
                .campo(etNombre, findViewById(R.id.tvErrNombre), v -> Validacion.nombre(this, v, false))
                .campo(etApellidos, findViewById(R.id.tvErrApellidos), v -> Validacion.nombre(this, v, true))
                .campo(etEmail, findViewById(R.id.tvErrEmail), v -> Validacion.email(this, v))
                .campo(etTelefono, findViewById(R.id.tvErrTelefono), v -> Validacion.telefono(this, v))
                .campo(etColegiado, findViewById(R.id.tvErrColegiado), v -> Validacion.texto(this, v, 4, R.string.el_colegiado))
                .campo(etEspecialidad, findViewById(R.id.tvErrEspecialidad), v -> Validacion.texto(this, v, 3, R.string.la_especialidad))
                .campo(etPresentacion, findViewById(R.id.tvErrPresentacion), v -> Validacion.texto(this, v, 20, R.string.la_presentacion))
                .campo(etPassword, findViewById(R.id.tvErrPassword), v -> Validacion.password(this, v, false))
                .campo(etConfirmar, findViewById(R.id.tvErrConfirmar),
                        v -> Validacion.confirmacion(this, etPassword.getText().toString(), v));

        findViewById(R.id.btnCancelar).setOnClickListener(v -> finish());
        findViewById(R.id.filaMarca).setOnClickListener(v -> finish());
        findViewById(R.id.btnCrear).setOnClickListener(v -> crear());
    }

    private void crear() {
        if (!form.validar()) {
            Utilidades.toast(this, getString(R.string.revisa_campos));
            return;
        }
        Usuario u = new Usuario();
        u.nombre = etNombre.getText().toString();
        u.apellidos = etApellidos.getText().toString();
        u.email = etEmail.getText().toString();
        u.telefono = etTelefono.getText().toString();
        u.colegiado = etColegiado.getText().toString();
        u.especialidad = etEspecialidad.getText().toString();
        u.presentacion = etPresentacion.getText().toString();
        u.password = etPassword.getText().toString();
        String error = new Consultas(this).registrarNutricionista(u);
        if (error != null) {
            Utilidades.aviso(this, getString(R.string.registro_nutri), error);
            return;
        }
        Utilidades.toast(this, getString(R.string.ok_cuenta_creada));
        // Vuelve al login con el correo ya escrito
        Intent i = new Intent(this, LoginActivity.class);
        i.putExtra("email", u.email.trim().toLowerCase(Locale.ROOT));
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
