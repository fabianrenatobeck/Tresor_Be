package ch.bbw.pr.tresorbackend.model;

import lombok.Data;
import jakarta.validation.constraints.NotEmpty;

@Data
public class NewSecret {

   @NotEmpty(message = "Content darf nicht leer sein")
   private String content;

   // Das brauchen wir jetzt wieder zum Verschlüsseln!
   @NotEmpty(message = "Passwort zum Verschlüsseln fehlt")
   private String encryptPassword;

   // Email brauchen wir NICHT im Body (kommt aus dem Token)
   private String email;
}