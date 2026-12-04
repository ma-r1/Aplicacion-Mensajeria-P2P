package org.openjfx.interfaces;

public class NombreEnUsoException extends Exception {
  public NombreEnUsoException(String nombre) {
    super("El nombre '" + nombre + "' ya está en uso.");
  }
}