package org.openjfx.servidor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.openjfx.interfaces.ContrasenaInvalidaException;
import org.openjfx.interfaces.NombreEnUsoException;
import org.openjfx.interfaces.SolicitudInvalidaException;

public class ControladorBD {
  private static final int MAX_RESULTADOS = 10;

  private final Path path;

  public ControladorBD(String ruta) throws IOException {
    Path p = Path.of(ruta);
    if (!Files.exists(p)) {
      Files.createFile(p);
    }
    this.path = p;
  }

  public synchronized void registrarUsuario(String nombre, String contrasena) throws NombreEnUsoException, IOException {
    validar(nombre, contrasena);
    if (existeUsuario(nombre)) throw new NombreEnUsoException(nombre);
    String linea = nombre + ";" + contrasena + ";;\n";
    Files.writeString(path, linea, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
  }

  public synchronized boolean existeUsuario(String nombre) throws IOException {
    return nombre != null && buscar(nombre) != null;
  }

  public synchronized boolean comprobarLogin(String nombre, String contrasena) throws IOException {
    if (nombre == null || contrasena == null) {
      return false;
    }
    String[] columnas = buscar(nombre);
    return columnas != null && columnas[1].equals(contrasena);
  }

  public synchronized void cambiarContrasena(String nombre, String contrasena) throws IOException, ContrasenaInvalidaException {
    if (contrasena == null || contrasena.isBlank() || tieneCaracteresProhibidos(contrasena)) {
      throw new ContrasenaInvalidaException();
    }
    reescribircolumnas(Map.of(nombre, Map.of(1, contrasena)));
  }


  public synchronized String[] obtenerAmigos(String usuario) throws IOException{
    return lista(buscar(usuario), 2);
  }

  public synchronized String[] obtenerSolicitudes(String usuario) throws IOException {
    return lista(buscar(usuario), 3);
  }

  public synchronized String[] buscarUsuarios(String solicitante, String texto) throws IOException {
    String patron = texto.toLowerCase(Locale.ROOT);
    String[] amigos = lista(buscar(solicitante), 2);
    
    List<String> resultado = new ArrayList<>();
    for (String l : Files.readAllLines(path)) {
      if (l.isBlank()) continue;
      String[] columnas = l.split(";", -1);
      if (columnas.length < 2) continue;
      String nombre = columnas[0];
      if (nombre.equals(solicitante) || contiene(amigos, nombre)) continue;
      if (nombre.toLowerCase(Locale.ROOT).contains(patron)) resultado.add(nombre);
    }
    Collections.sort(resultado, String.CASE_INSENSITIVE_ORDER);
    if (resultado.size() > MAX_RESULTADOS) resultado = resultado.subList(0, MAX_RESULTADOS);
    return resultado.toArray(new String[0]);
  }

  public synchronized void guardarSolicitud(String emisor, String receptor) throws SolicitudInvalidaException, IOException{
    if (emisor == null || emisor.equals(receptor)) {
      throw new SolicitudInvalidaException("No puedes enviarte una solicitud a ti mismo");
    }

    String[] columnasdestino = buscar(receptor);
    if (columnasdestino == null) {
      throw new SolicitudInvalidaException("El usuario no existe");
    }
    if (contiene(lista(columnasdestino, 2), emisor)) {
      throw new SolicitudInvalidaException("Ya sois amigos");
    }
    String[] pendientesdestino = lista(columnasdestino, 3);
    if (contiene(pendientesdestino, emisor)) {
      throw new SolicitudInvalidaException("Ya has enviado una solicitud de amistad a " + receptor);
    }
    if (contiene(lista(buscar(emisor), 3), receptor)){
      throw new SolicitudInvalidaException("Este usuario ya te ha enviado una solicitud, acéptala");
    }

    List<String> nuevas = new ArrayList<>(Arrays.asList(pendientesdestino));
    nuevas.add(emisor);
    reescribircolumnas(Map.of(receptor, Map.of(3, String.join("#", nuevas))));
  }

  public synchronized void aceptarSolicitud(String receptor, String emisor) throws SolicitudInvalidaException, IOException{
    String[] columnasReceptor = buscar(receptor);
    String[] columnasEmisor = buscar(emisor);
    if (columnasReceptor == null || columnasEmisor == null || !contiene(lista(columnasReceptor, 3), emisor)) {
      throw new SolicitudInvalidaException("No hay ninguna solicitud pendiente de ese usuario.");
    }

    reescribircolumnas(Map.of(
      receptor, Map.of(
        2, anadirALista(lista(columnasReceptor, 2), emisor),
        3, quitarDeLista(lista(columnasReceptor, 3), emisor)),
      emisor, Map.of(
        2, anadirALista(lista(columnasEmisor, 2), receptor),
        3, quitarDeLista(lista(columnasEmisor, 3), receptor))));
  }

  public synchronized void rechazarSolicitud(String receptor, String emisor) throws SolicitudInvalidaException, IOException{
    String[] columnasReceptor = buscar(receptor);
    if (columnasReceptor == null || !contiene(lista(columnasReceptor, 3), emisor)) {
      throw new SolicitudInvalidaException("No hay ninguna solicitud pendiente de ese usuario.");
    }

    reescribircolumnas(Map.of(receptor, Map.of(
      3, quitarDeLista(lista(columnasReceptor, 3), emisor))));
  }

  private String[] buscar(String nombre) throws IOException {
    for (String l : Files.readAllLines(path)) {
      if (l.isBlank()) {
        continue;
      }
      String[] columnas = l.split(";", -1);
      if (columnas.length >= 2 && columnas[0].equals(nombre)) {
        return columnas;
      }
    }
    return null;
  }

  private static String[] lista(String[] columnas, int indice){
    if (columnas == null || columnas.length <= indice || columnas[indice].isEmpty()) {
      return new String[0];
    }
    return columnas[indice].split("#");
  }

  private static boolean contiene(String[] lista, String valor) {
    return Arrays.asList(lista).contains(valor);
  }

  private void reescribircolumnas(Map<String, Map<Integer, String>> cambios) throws IOException {
    List<String> lineas = new ArrayList<>();
    for (String l : Files.readAllLines(path)) {
      if(!l.isBlank()) {
        String[] columnas = l.split(";", -1);
        if (columnas.length >= 2 && cambios.containsKey(columnas[0])) {
          if (columnas.length < 4) {
            String[] completas = new String[4];
            Arrays.fill(completas,"");
            System.arraycopy(columnas, 0, completas, 0, columnas.length);
            columnas = completas;
          }
          for (Map.Entry<Integer, String> c : cambios.get(columnas[0]).entrySet()) {
            columnas[c.getKey()] = c.getValue();
          }
          l = String.join(";", columnas);
        }
      }
      lineas.add(l);
    }
    Path temp = path.resolveSibling(path.getFileName() + ".tmp");
    Files.write(temp, lineas);
    Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
  }

  private static void validar(String nombre, String contrasena) {
    if (nombre == null || contrasena == null || nombre.isBlank() || contrasena.isBlank()
        || tieneCaracteresProhibidos(nombre) || tieneCaracteresProhibidos(contrasena)) {
      throw new IllegalArgumentException("Nombre o contraseña no válidos");
    }
  }
 
  private static boolean tieneCaracteresProhibidos(String s) {
    return s.contains(";") || s.contains("#") || s.contains("\n") || s.contains("\r");
  }

  private static String anadirALista(String[] lista, String valor){
    List<String> nueva = new ArrayList<>(Arrays.asList(lista));
    if (!nueva.contains(valor)) {
      nueva.add(valor);
    }
    return String.join("#", nueva);
  }

  private static String quitarDeLista(String[] lista, String valor){
    List<String> nueva = new ArrayList<>(Arrays.asList(lista));
    nueva.removeAll(List.of(valor));
    return String.join("#", nueva);
  }
}
