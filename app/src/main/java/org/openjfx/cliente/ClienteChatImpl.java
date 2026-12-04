package org.openjfx.cliente;

import org.openjfx.interfaces.*;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ClienteChatImpl extends UnicastRemoteObject implements ClienteChat{
  private final String nombre;
  private volatile String contrasena;
  private final ServidorChat servidor;
  private final ListenerCliente listener;

  private final Map<String, ClienteChat> amigos = new ConcurrentHashMap<>();

  private final ExecutorService envios = Executors.newSingleThreadExecutor(r -> {
    Thread t = new Thread(r, "envios");
    t.setDaemon(true);
    return t;
  });

  public ClienteChatImpl(String nombre, String contrasena, ServidorChat servidor, ListenerCliente listener) throws RemoteException{
    super();
    this.nombre=nombre;
    this.contrasena=contrasena;
    this.servidor=servidor;
    this.listener=listener;
  }

  public String getNombre() {
    return nombre;
  }

  public void conectar() throws RemoteException, NombreEnUsoException, CredencialesIncorrectasException {
    try {
      Map<String, ClienteChat> existentes = servidor.conectar(nombre, contrasena, (ClienteChat) this);
      for (Map.Entry<String, ClienteChat> e : existentes.entrySet()){
        amigos.put(e.getKey(), e.getValue());
        listener.clienteConectado(e.getKey());
      }
    } catch (RemoteException | NombreEnUsoException | CredencialesIncorrectasException | RuntimeException e) {
      cerrar();
      throw e;
    }
    try {
      for (String emisor : servidor.obtenerSolicitudes(nombre, contrasena)) {
        listener.solicitudRecibida(emisor);
      }
    } catch (RemoteException | CredencialesIncorrectasException e) {
      listener.aviso("No se pudieron cargar las solicitudes pendientes: " + e.getMessage());
    }
  }

  public void desconectar() {
    try {
      servidor.desconectar(nombre, contrasena);
    } catch (RemoteException | CredencialesIncorrectasException e) {

    }
    cerrar();
  }

  public void enviarATodos(String mensaje){
    for (String destinatario : amigos.keySet()) {
      enviarA(destinatario, mensaje);
    }
  }

  public void enviarA(String destinatario, String mensaje){
    ClienteChat destino = amigos.get(destinatario);
    if (destino == null) return;
    envios.submit(()->{
      try {
        destino.recibirMensaje(nombre, mensaje);
      } catch (RemoteException e){
        listener.aviso("No se pudo entregar el mensaje a " + destinatario);
      }
    });
  }

  public String[] buscarUsuarios(String texto) throws RemoteException, CredencialesIncorrectasException, BusquedaInvalidaException {
    return servidor.buscarUsuarios(nombre, contrasena, texto);
  }

  public void enviarSolicitud(String destinatario) {
    try {
      servidor.enviarSolicitud(nombre, contrasena, destinatario);
      listener.aviso("Solicitud enviada a "+ destinatario);
    } catch (RemoteException | SolicitudInvalidaException | CredencialesIncorrectasException e){
      listener.aviso("No se pudo enviar la solicitud a " + destinatario + ": "+ e.getMessage()); 
    }
  }

  public void aceptarSolicitud(String emisor){
    try {
      servidor.aceptarSolicitud(nombre, contrasena, emisor);
    } catch (RemoteException | SolicitudInvalidaException | CredencialesIncorrectasException e){
      listener.aviso("No se pudo aceptar la solicitud de " + emisor + ": " + e.getMessage());
    }
  }

  public void rechazarSolicitud(String emisor){
    try {
      servidor.rechazarSolicitud(nombre, contrasena, emisor);
    } catch (RemoteException | SolicitudInvalidaException | CredencialesIncorrectasException e){
      listener.aviso("No se pudo rechazar la solicitud de " + emisor + ": " + e.getMessage());
    }
  }

  public void cambiarContrasena(String actual, String nueva) {
    try {
      servidor.cambiarContrasena(nombre, actual, nueva);
      contrasena = nueva;
      listener.aviso("Contraseña cambiada");
    } catch (RemoteException | CredencialesIncorrectasException | ContrasenaInvalidaException e){
      listener.aviso("No se pudo cambiar la contraseña: " + e.getMessage());
    }
  }

  @Override 
  public void recibirMensaje(String emisor, String mensaje){
    listener.mensajeRecibido(emisor, mensaje);
  }

  @Override 
  public void clienteConectado(String otro, ClienteChat referencia){
    amigos.put(otro, referencia);
    listener.clienteConectado(otro);
  }

  @Override 
  public void clienteDesconectado(String otro){
    amigos.remove(otro);
    listener.clienteDesconectado(otro);
  }

  @Override 
  public void solicitudRecibida(String emisor){
    listener.solicitudRecibida(emisor);
  }

  private void cerrar() {
    envios.shutdown();
    try {
      UnicastRemoteObject.unexportObject(this, true);
    } catch (RemoteException e) {}
  }
}
