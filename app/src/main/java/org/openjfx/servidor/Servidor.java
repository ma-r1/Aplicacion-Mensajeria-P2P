package org.openjfx.servidor;

import org.openjfx.interfaces.*;

import java.nio.file.Path;
import java.rmi.Remote;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class Servidor {
  public static void main(String[] args) throws Exception {
    Registry registro = LocateRegistry.createRegistry(ServidorChat.PUERTO);
    ControladorBD controladorBD = new ControladorBD("usuarios.txt");
    registro.rebind(ServidorChat.NOMBRE, (Remote) new ServidorChatImpl(controladorBD));
    System.out.println("Servidor listo en el puerto " + ServidorChat.PUERTO);
  }
}
