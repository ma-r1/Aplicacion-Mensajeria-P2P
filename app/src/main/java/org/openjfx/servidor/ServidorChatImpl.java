package org.openjfx.servidor;

import org.openjfx.interfaces.*;

import java.io.IOException;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ServidorChatImpl extends UnicastRemoteObject implements ServidorChat {
  private final Map<String, ClienteChat> conectados = new ConcurrentHashMap<>();

  private final ControladorBD controladorBD;

  public ServidorChatImpl(ControladorBD controladorBD) throws RemoteException {
    super();
    this.controladorBD = controladorBD;
  }

  @Override 
  public Map<String, ClienteChat> conectar(String nombre, String contrasena, ClienteChat cliente) throws NombreEnUsoException, CredencialesIncorrectasException, RemoteException {    
    if (nombre == null || nombre.isBlank() || cliente == null || contrasena == null || contrasena.isBlank()){
      throw new IllegalArgumentException("Nombre, contraseña o cliente no válidos");
    }

    final Set<String> amigos;
    try {
      if(!controladorBD.comprobarLogin(nombre, contrasena)) throw new CredencialesIncorrectasException();
      amigos = amigosDe(nombre);
    } catch (IOException e) {
      throw errorInterno(e);
    }
    
    if (conectados.putIfAbsent(nombre, cliente) != null) {
      throw new NombreEnUsoException(nombre);
    }
    System.out.println("Conectado: " + nombre);

    Map<String, ClienteChat> amigosenlinea = new HashMap<>();
    for(Map.Entry<String, ClienteChat> e : conectados.entrySet()) {
      if (amigos.contains(e.getKey())) {
        amigosenlinea.put(e.getKey(), e.getValue());
      }
    }

    for (Map.Entry<String, ClienteChat> e : amigosenlinea.entrySet()) {
      notificar(e.getKey(), e.getValue(), c->c.clienteConectado(nombre, cliente));
    }
    return amigosenlinea;
  }

  @Override
  public void desconectar(String nombre, String contrasena) throws CredencialesIncorrectasException, RemoteException {
    try {
      if (!controladorBD.comprobarLogin(nombre, contrasena)) {
        throw new CredencialesIncorrectasException();
      }
    } catch (IOException e) {
      throw errorInterno(e);
    }
    quitar(nombre);
  }

  @Override 
  public void registrar(String nombre, String contrasena) throws NombreEnUsoException, RemoteException {
    try {
      controladorBD.registrarUsuario(nombre, contrasena);
      System.out.println("Usuario registrado: " + nombre);
    } catch (IOException e) {throw errorInterno(e);}
  }

  @Override 
  public void enviarSolicitud(String emisor, String contrasena, String receptor) throws RemoteException, CredencialesIncorrectasException, SolicitudInvalidaException {
    try {
      if (!controladorBD.comprobarLogin(emisor, contrasena)) {
        throw new CredencialesIncorrectasException();
      }
      controladorBD.guardarSolicitud(emisor, receptor);

      ClienteChat destino = conectados.get(receptor);
      if (destino != null) notificar(receptor, destino, c -> c.solicitudRecibida(emisor));
    } catch (IOException e) {
      throw errorInterno(e);
    }
  }

  @Override 
  public void aceptarSolicitud(String usuario, String contrasena, String emisor) throws RemoteException, CredencialesIncorrectasException, SolicitudInvalidaException{
    try {
      if(!controladorBD.comprobarLogin(usuario, contrasena)) {
        throw new CredencialesIncorrectasException();
      }
      controladorBD.aceptarSolicitud(usuario, emisor);
      ClienteChat clienteusuario = conectados.get(usuario);
      ClienteChat clienteemisor = conectados.get(emisor);
      if (clienteusuario != null && clienteemisor != null) {
        notificar(usuario, clienteusuario, c -> c.clienteConectado(emisor, clienteemisor));
        notificar(emisor, clienteemisor, c -> c.clienteConectado(usuario, clienteusuario));
      }
    } catch (IOException e) {
      throw errorInterno(e);
    }
  }

  @Override 
  public void rechazarSolicitud(String usuario, String contrasena, String emisor) throws RemoteException, CredencialesIncorrectasException, SolicitudInvalidaException{
    try {
      if(!controladorBD.comprobarLogin(usuario, contrasena)) {
        throw new CredencialesIncorrectasException();
      }
      controladorBD.rechazarSolicitud(usuario, emisor);
    } catch (IOException e) {
      throw errorInterno(e);
    }
  }

  @Override 
  public String[] buscarUsuarios(String usuario, String contrasena, String texto) throws RemoteException, CredencialesIncorrectasException, BusquedaInvalidaException {
    try {
      if (!controladorBD.comprobarLogin(usuario, contrasena)) {
        throw new CredencialesIncorrectasException();
      }
      if (texto == null || texto.trim().length() < MIN_CARACTERES_BUSQUEDA) {
        throw new BusquedaInvalidaException("Escribe al menos " + MIN_CARACTERES_BUSQUEDA + " caracteres");
      }
      return controladorBD.buscarUsuarios(usuario, texto.trim());
    } catch (IOException e) {
      throw errorInterno(e);
    }
  }

  @Override
  public String[] obtenerSolicitudes(String usuario, String contrasena) throws RemoteException, CredencialesIncorrectasException {
    try {
      if(!controladorBD.comprobarLogin(usuario, contrasena)) {
        throw new CredencialesIncorrectasException();
      }
      return controladorBD.obtenerSolicitudes(usuario);
    } catch (IOException e) {
      throw errorInterno(e);
    }
  }

  @Override 
  public void cambiarContrasena(String usuario, String contrasena, String nueva) throws RemoteException, CredencialesIncorrectasException, ContrasenaInvalidaException {
    try {
      if (!controladorBD.comprobarLogin(usuario, contrasena)) {
        throw new CredencialesIncorrectasException();
      }
      controladorBD.cambiarContrasena(usuario, nueva);
    } catch (IOException e) {
      throw errorInterno(e);
    }
  }
  private void quitar(String nombre){
    if (nombre == null || conectados.remove(nombre) == null) {
      return;
    }
    System.out.println("Desconectado: " + nombre);

    Set<String> amigos;
    try {
      amigos = amigosDe(nombre);
    } catch (IOException e) {
      System.err.println("No se pudo avisar de la desconexión de " + nombre + ": " + e);
      return;
    }

    for (Map.Entry<String, ClienteChat> e : new HashMap<>(conectados).entrySet()) {
      if (amigos.contains(e.getKey())) {
        notificar(e.getKey(), e.getValue(), c -> c.clienteDesconectado(nombre));
      }
    }
  }

  private void notificar(String destino, ClienteChat cliente, Notificacion n){
    try {
      n.enviar(cliente);
    } catch (RemoteException e){
      System.out.println("No responde: " + destino);
      quitar(destino);
    }
  }

  private RemoteException errorInterno(IOException e) {
    System.err.println("Error accediendo a la base de datos: " + e);
    return new RemoteException("Error interno del servidor");
  }

  @FunctionalInterface 
  private interface Notificacion {
    void enviar(ClienteChat cliente) throws RemoteException;
  }
  
  private Set<String> amigosDe(String nombre) throws IOException {
    return new HashSet<>(Arrays.asList(controladorBD.obtenerAmigos(nombre)));
  }
}
