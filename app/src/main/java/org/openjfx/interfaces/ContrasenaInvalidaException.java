package org.openjfx.interfaces;

public class ContrasenaInvalidaException extends Exception {
  public ContrasenaInvalidaException() {
    super("La contraseña nueva no es válida: no puede estar vacía ni contener ; # ni saltos de línea");
  }
}