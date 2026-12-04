
package org.openjfx;
 
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import org.openjfx.cliente.ClienteChatImpl;
import org.openjfx.cliente.ListenerCliente;
import org.openjfx.interfaces.*;

import java.rmi.RemoteException;
import java.util.HashMap;
import java.util.Map;

public class FXMLController implements ListenerCliente {
  private final Map<String, Button> botonesAmigos = new HashMap<>();
  private final Map<String, String> chats = new HashMap<>();
  private String chatActual = "";

  @FXML
  private TextArea areaTexto;
 
  @FXML
  private TextField campoMensaje;

  @FXML 
  private TextField campoAmigo;

  @FXML 
  private VBox listaAmigos;
 
  private ClienteChatImpl cliente;
 
  public void conectar(ServidorChat servidor, String nombre, String contrasena) throws Exception {
    ClienteChatImpl nuevo = new ClienteChatImpl(nombre,contrasena, servidor, this);
    campoMensaje.setDisable(true);
    nuevo.conectar();
    cliente = nuevo;
  }
 
  public void desconectar() {
    if (cliente != null) {
      cliente.desconectar();
    }
  }

  @FXML 
  private void buscarAmigo() {
    String texto = campoAmigo.getText().trim();
    if (texto.isEmpty() || cliente == null) {
      return;
    }
    campoAmigo.clear();
    enSegundoPlano(() -> {
      try {
        String[] resultados = cliente.buscarUsuarios(texto);
        Platform.runLater(() -> elegirYEnviar(resultados));
      } catch (RemoteException | CredencialesIncorrectasException | BusquedaInvalidaException e) {
        aviso ("No se pudo buscar: " + e.getMessage());
      }
    });
  }
 
  private void elegirYEnviar(String[] resultados) {
    if (resultados.length == 0) {
      aviso("No se ha encontrado ningún usuario");
      return;
    }
    ChoiceDialog<String> dialogo = new ChoiceDialog<>(resultados[0], resultados);
    dialogo.setTitle("Buscar amigo");
    dialogo.setHeaderText("Elige a quién enviar la solicitud de amistad");
    dialogo.showAndWait().ifPresent(elegido -> enSegundoPlano(() -> cliente.enviarSolicitud(elegido)));
  }

  @FXML
  private void enviar() {
    String texto = campoMensaje.getText().trim();
    if (texto.isEmpty() || cliente == null) {
      return;
    }
    cliente.enviarA(chatActual, texto);
    actualizarHistorial(chatActual, "Yo: " + texto);
    campoMensaje.clear();
  }

  @FXML
  private void anadirAmigo() {
    String destinatario = campoAmigo.getText().trim();
    if (destinatario.isEmpty() || cliente == null){
      return;
    }
    campoAmigo.clear();
    enSegundoPlano(() -> cliente.enviarSolicitud(destinatario));
  }

  @FXML 
  private void cambiarContrasena() {
    if (cliente == null) return;
    PasswordField actual = new PasswordField();
    PasswordField nueva = new PasswordField();
    PasswordField repetir = new PasswordField();

    GridPane rejilla = new GridPane();
    rejilla.setHgap(10);
    rejilla.setVgap(10);
    rejilla.setPadding(new Insets(10));
    rejilla.add(new Label("Contraseña actual:"), 0, 0);
    rejilla.add(actual, 1, 0);
    rejilla.add(new Label("Contraseña nueva:"), 0, 1);
    rejilla.add(nueva, 1, 1);
    rejilla.add(new Label("Repite la nueva:"), 0, 2);
    rejilla.add(repetir, 1, 2);

    Dialog<ButtonType> dialogo = new Dialog<>();
    dialogo.setTitle("Cambiar contraseña");
    dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    dialogo.getDialogPane().setContent(rejilla);

    dialogo.showAndWait().ifPresent(boton -> {
      if (boton != ButtonType.OK) return;
      if (!nueva.getText().equals(repetir.getText())) {
        aviso("Repite la contraseña");
        return;
      }
      enSegundoPlano(() -> cliente.cambiarContrasena(actual.getText(), nueva.getText()));
    });
  }

  private static void enSegundoPlano(Runnable tarea) {
    Thread hilo = new Thread(tarea, "tarea");
    hilo.setDaemon(true);
    hilo.start();
  }
 
  private void seleccionarChat(String nombre){
    chatActual = nombre;
    campoMensaje.setDisable(false);
    areaTexto.setText(chats.getOrDefault(nombre,""));
  }
 
  private void actualizarHistorial(String usuario, String linea){
    Platform.runLater(() -> {
      chats.merge(usuario, linea, (antes, nuevo) -> antes + "\n" + nuevo);
      if(usuario.equals(chatActual)) {areaTexto.setText(chats.get(usuario));}
    });
  }

  @Override
  public void mensajeRecibido(String emisor, String mensaje) {
    actualizarHistorial(emisor, emisor + ": " + mensaje);
  }
 
  @Override
  public void clienteConectado(String nombre) {
    Platform.runLater(() -> {
      Button boton = new Button(nombre);
      boton.setMaxWidth(Double.MAX_VALUE);
      boton.setOnAction(e -> seleccionarChat(nombre));
      botonesAmigos.put(nombre, boton);
      listaAmigos.getChildren().add(boton);
    });
    actualizarHistorial(nombre, "* " + nombre + " está en línea");
  }
 
  @Override
  public void clienteDesconectado(String nombre) {
    Platform.runLater(() -> {
      Button boton = botonesAmigos.remove(nombre);
      if (boton != null) {
        listaAmigos.getChildren().remove(boton);
      }
      if (nombre.equals(chatActual)) campoMensaje.setDisable(true);
    });
    actualizarHistorial(nombre, "* " + nombre + " se ha desconectado");
  }

  @Override 
  public void solicitudRecibida(String emisor){
    Platform.runLater(() -> {
      ButtonType aceptar = new ButtonType("Aceptar", ButtonData.YES);
      ButtonType rechazar = new ButtonType("Rechazar", ButtonData.NO);
      ButtonType luego = new ButtonType("Decidir después", ButtonData.CANCEL_CLOSE);

      Alert alerta = new Alert(Alert.AlertType.CONFIRMATION);
      alerta.setTitle("Solicitud de amistad");
      alerta.setHeaderText(emisor + " quiere ser tu amigo");
      alerta.getButtonTypes().setAll(aceptar, rechazar, luego);
      alerta.setOnHidden(e -> {
        ButtonType elegido = alerta.getResult();
        if (elegido == aceptar) enSegundoPlano(() -> cliente.aceptarSolicitud(emisor));
        else if (elegido == rechazar) enSegundoPlano(() -> cliente.rechazarSolicitud(emisor));
      });
      alerta.show();
    });
  }
 
  @Override
  public void aviso(String texto) {
    Platform.runLater(() -> {
      Alert alerta = new Alert(Alert.AlertType.INFORMATION, texto);
      alerta.setHeaderText(null);
      alerta.show();
    });
  }
}
 