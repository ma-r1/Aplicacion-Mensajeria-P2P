package org.openjfx.cliente;

public interface ListenerCliente {
  void mensajeRecibido(String emisor, String mensaje);

  void clienteConectado(String nombre);

  void clienteDesconectado(String nombre);

  void solicitudRecibida(String emisor);

  void aviso(String texto);
}
