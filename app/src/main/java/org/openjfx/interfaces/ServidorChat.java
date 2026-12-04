package org.openjfx.interfaces;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.Map;

public interface ServidorChat extends Remote {
  String NOMBRE = "Servidor";
  int PUERTO = 1099;
  int MIN_CARACTERES_BUSQUEDA = 3;

  Map<String, ClienteChat> conectar(String nombre, String contrasena, ClienteChat cliente) throws RemoteException, NombreEnUsoException, CredencialesIncorrectasException;

  void desconectar(String nombre, String contrasena) throws RemoteException, CredencialesIncorrectasException;

  void registrar(String nombre, String contrasena) throws RemoteException, NombreEnUsoException;
  
  void enviarSolicitud(String emisor, String contrasena, String receptor) throws RemoteException, CredencialesIncorrectasException, SolicitudInvalidaException;

  void aceptarSolicitud(String usuario, String contrasena, String emisor) throws RemoteException, CredencialesIncorrectasException, SolicitudInvalidaException;

  void rechazarSolicitud(String usuario, String contrasena, String emisor) throws RemoteException, CredencialesIncorrectasException, SolicitudInvalidaException;

  String[] buscarUsuarios(String usuario, String contrasena, String texto) throws RemoteException, CredencialesIncorrectasException, BusquedaInvalidaException;

  String[] obtenerSolicitudes(String usuario, String contrasena) throws RemoteException, CredencialesIncorrectasException;

  void cambiarContrasena(String usuario, String contrasena, String nueva) throws RemoteException, CredencialesIncorrectasException, ContrasenaInvalidaException;

}