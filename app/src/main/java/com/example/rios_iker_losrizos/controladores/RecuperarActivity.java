package com.example.rios_iker_losrizos.controladores;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.bbdd.Consultas;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

/**
 * Restablecer la contraseña con el código de recuperación (routes/recuperar.tsx).
 * En la web el código venía en el enlace del correo; aquí llega desde el "correo simulado".
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class RecuperarActivity extends AppCompatActivity {

    private EditText etToken, etNueva, etRepetida;
    private Formulario form;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Utilidades.prepararPublica(this, R.layout.activity_recuperar);
        ((TextView) findViewById(R.id.tvSubMarca)).setText(R.string.restablecer_password);

        etToken = findViewById(R.id.etToken);
        etNueva = findViewById(R.id.etNueva);
        etRepetida = findViewById(R.id.etRepetida);
        String token = getIntent().getStringExtra("token");
        if (token != null) etToken.setText(token);

        form = new Formulario()
                .campo(etToken, findViewById(R.id.tvErrToken),
                        v -> v.trim().length() == 6 ? null : getString(R.string.v_codigo))
                .campo(etNueva, findViewById(R.id.tvErrNueva), v -> Validacion.password(this, v, false))
                .campo(etRepetida, findViewById(R.id.tvErrRepetida),
                        v -> Validacion.confirmacion(this, etNueva.getText().toString(), v));

        findViewById(R.id.btnVolver).setOnClickListener(v -> finish());
        findViewById(R.id.filaMarca).setOnClickListener(v -> finish());
        findViewById(R.id.btnIrLogin).setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });
        findViewById(R.id.btnGuardar).setOnClickListener(v -> guardar());
    }

    private void guardar() {
        if (!form.validar()) {
            Utilidades.toast(this, getString(R.string.revisa_campos));
            return;
        }
        String r = new Consultas(this).usarRecuperacion(etToken.getText().toString(), etNueva.getText().toString());
        switch (r) {
            case "ok":
                findViewById(R.id.grupoFormulario).setVisibility(android.view.View.GONE);
                findViewById(R.id.grupoHecho).setVisibility(android.view.View.VISIBLE);
                Utilidades.toast(this, getString(R.string.ok_password_cambiada));
                break;
            case "caducado":
                Utilidades.aviso(this, getString(R.string.restablecer_password), getString(R.string.err_enlace_caducado));
                break;
            case "usado":
                Utilidades.aviso(this, getString(R.string.restablecer_password), getString(R.string.err_enlace_usado));
                break;
            default:
                Utilidades.aviso(this, getString(R.string.restablecer_password), getString(R.string.err_enlace_invalido));
        }
    }
}
