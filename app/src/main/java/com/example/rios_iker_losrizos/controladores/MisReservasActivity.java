package com.example.rios_iker_losrizos.controladores;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Mis reservas: próximas (se pueden cancelar) e historial (routes/cliente.reservas.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class MisReservasActivity extends ListaActivity {

    private int pestana = 0; // 0 = próximas, 1 = historial

    @Override
    protected int titulo() { return R.string.mis_reservas; }

    @Override
    protected String rol() { return "cliente"; }

    @Override
    protected void preparar() {
        Utilidades.pestanas(this, rgPestanas, new String[]{getString(R.string.proximas), getString(R.string.historial)}, 0, p -> {
            pestana = p;
            cargar();
        });
    }

    @Override
    protected void cargar() {
        ArrayList<Tarjeta> proximas = new ArrayList<>(), historial = new ArrayList<>();
        for (Reserva r : bd.reservasDeCliente(yo.idPerfil)) {
            Tarjeta t = Tarjetas.reserva(this, r);
            t.foto = 0;
            if (r.estado.equals("confirmada") && !Tarjetas.empezada(r.fecha, r.horaInicio)) {
                t.accion = getString(R.string.cancelar_reserva);
                proximas.add(t);
            } else {
                historial.add(t);
            }
        }
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.proximas_historial, 1, proximas.size(), historial.size()));
        if (pestana == 0) mostrar(proximas, getString(R.string.sin_reservas_proximas_largo));
        else mostrar(historial, getString(R.string.sin_historial));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        if (pestana != 0) return;
        Utilidades.confirmar(this, getString(R.string.seguro_cancelar), getString(R.string.seguro_cancelar_desc),
                getString(R.string.si_cancelar), () -> {
                    Utilidades.toast(this, bd.cancelarReserva(t.id));
                    refrescar();
                });
    }
}
