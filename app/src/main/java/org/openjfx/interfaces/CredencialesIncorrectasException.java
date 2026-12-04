package org.openjfx.interfaces;

public class CredencialesIncorrectasException extends Exception {
  public CredencialesIncorrectasException() {
    super("Nombre o contraseña incorrectos");
  }
}