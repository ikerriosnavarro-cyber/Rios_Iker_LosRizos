package com.example.rios_iker_losrizos.controladores;

/**
 * Clientes del centro (administrador)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class AdminClientesActivity extends AdminUsuariosActivity {
    @Override
    protected boolean esCliente() { return true; }
}
