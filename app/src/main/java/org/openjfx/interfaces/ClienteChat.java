package org.openjfx.interfaces;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface ClienteChat extends Remote{
  void recibirMensaje(String emisor, String mensaje) throws RemoteException;

  void clienteConectado(String nombre, ClienteChat cliente) throws RemoteException;

  void clienteDesconectado(String nombre) throws RemoteException;

  void solicitudRecibida(String emisor) throws RemoteException;
}
