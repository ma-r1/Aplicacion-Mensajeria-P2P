package org.openjfx;

import java.rmi.registry.LocateRegistry;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

import org.openjfx.interfaces.ServidorChat;
import org.openjfx.servidor.Servidor;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.GridPane;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.stage.Stage;


public class MainApp extends Application {

  private static class Acceso {
    final boolean registrado;
    final String nombre;
    final String contrasena;

    Acceso(boolean registrado, String nombre, String contrasena){
      this.registrado = registrado;
      this.nombre = nombre;
      this. contrasena = contrasena;
    }
  }

  private FXMLController controlador;

  @Override
  public void start(Stage stage) throws Exception {
    List<String> args = getParameters().getRaw();
    String host = args.isEmpty() ? "localhost" : args.get(0);

    ServidorChat servidor;
    try {
      servidor = (ServidorChat) LocateRegistry.getRegistry(host, ServidorChat.PUERTO).lookup(ServidorChat.NOMBRE);
    } catch (Exception e) {
      new Alert(Alert.AlertType.ERROR, "No se pudo contatar con el servidor: " + e.getMessage()).showAndWait();
      Platform.exit();
      return;
    }

    FXMLLoader loader = new FXMLLoader(getClass().getResource("scene.fxml"));
    Parent root = loader.load();
    controlador = loader.getController();

    String nombreantes = "";
    while(true) {
      Optional<Acceso> acceso = pedirAcceso(nombreantes);
      if(acceso.isEmpty()) {
        Platform.exit();
        return;
      }
      Acceso a = acceso.get();
      nombreantes = a.nombre;

      try {
        if (a.registrado) {
          servidor.registrar(a.nombre, a.contrasena);
          new Alert(Alert.AlertType.INFORMATION, "Cuenta creada.").showAndWait();
        } 
        controlador.conectar(servidor, a.nombre, a.contrasena);
        stage.setTitle("Practica 5 Marina");
        stage.setScene(new Scene(root));
        stage.show();
        return;
      } catch (Exception e) {
        new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
      }
    }
  }

  private Optional<Acceso> pedirAcceso(String nombrePrevio){
    Dialog<ButtonType> dialogo = new Dialog<>();
    dialogo.setTitle("Chat");
    dialogo.setHeaderText("Entra o crea tu cuenta.");

    ButtonType entrar = new ButtonType("Entrar", ButtonData.OK_DONE);
    ButtonType registrar = new ButtonType("Registrarse", ButtonData.OTHER);
    dialogo.getDialogPane().getButtonTypes().addAll(entrar, registrar, ButtonType.CANCEL);

    TextField camponombre = new TextField(nombrePrevio);
    PasswordField campocontrasena = new PasswordField();

    GridPane rejilla = new GridPane();
    rejilla.setHgap(10);
    rejilla.setVgap(10);
    rejilla.setPadding(new Insets(10));
    rejilla.add(new Label("Nombre:"), 0, 0);
    rejilla.add(camponombre, 1, 0);
    rejilla.add(new Label("Contraseña: "), 0, 1);
    rejilla.add(campocontrasena, 1, 1);
    dialogo.getDialogPane().setContent(rejilla);
  
    Optional<ButtonType> pulsado = dialogo.showAndWait();
    if (pulsado.isEmpty() || pulsado.get() == ButtonType.CANCEL) {
      return Optional.empty();
    }

    return Optional.of(new Acceso(pulsado.get() == registrar, camponombre.getText().trim(), campocontrasena.getText()));
  }


  @Override 
  public void stop() {
    if (controlador != null) {
      controlador.desconectar();
    }
  }
  public static void main(String[] args) {
    launch(args);
  }

}