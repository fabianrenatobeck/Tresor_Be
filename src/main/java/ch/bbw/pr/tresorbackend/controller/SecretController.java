package ch.bbw.pr.tresorbackend.controller;

import ch.bbw.pr.tresorbackend.model.Secret;
import ch.bbw.pr.tresorbackend.model.NewSecret;
import ch.bbw.pr.tresorbackend.model.User;
import ch.bbw.pr.tresorbackend.service.SecretService;
import ch.bbw.pr.tresorbackend.service.UserService;
import ch.bbw.pr.tresorbackend.util.EncryptUtil;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.jasypt.exceptions.EncryptionOperationNotPossibleException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * SecretController (Refactored for JWT + Hybrid Encryption)
 * @author Peter Rutschmann / Adapted
 */
@RestController
@AllArgsConstructor
@RequestMapping("api/secrets")
public class SecretController {

   private SecretService secretService;
   private UserService userService;

   // -------------------------------------------------------------------------
   // 1. SECRET ERSTELLEN
   // Authentifizierung: JWT (Header)
   // Verschlüsselung: Passwort (Body)
   // -------------------------------------------------------------------------
   @CrossOrigin(origins = "${CROSS_ORIGIN}")
   @PostMapping
   public ResponseEntity<String> createSecret(@RequestBody NewSecret newSecret, Authentication authentication) {
      // User aus dem Token holen
      String email = authentication.getName();
      System.out.println("SecretController.createSecret: Request von " + email);

      User user = userService.findByEmail(email);
      if (user == null) return ResponseEntity.notFound().build();

      // Verschlüsseln mit dem Passwort aus dem Request-Body
      String password = newSecret.getEncryptPassword();
      if (password == null || password.isEmpty()) {
         return createErrorResponse("Encryption password is required", HttpStatus.BAD_REQUEST);
      }

      String encryptedContent = new EncryptUtil(password).encrypt(newSecret.getContent());

      // Secret Objekt bauen
      Secret secret = new Secret(
              null,
              user.getId(),
              encryptedContent
      );

      // Speichern
      secretService.createSecret(secret);
      System.out.println("SecretController.createSecret: Secret gespeichert.");

      return createSuccessResponse("Secret saved");
   }

   // -------------------------------------------------------------------------
   // 2. MEINE SECRETS LADEN & ENTSCHLÜSSELN
   // WICHTIG: POST statt GET, damit wir das Passwort sicher im Body senden können!
   // -------------------------------------------------------------------------
   @CrossOrigin(origins = "${CROSS_ORIGIN}")
   @PostMapping("/my-secrets")
   public ResponseEntity<List<Secret>> getMySecrets(@RequestBody NewSecret decryptRequest, Authentication authentication) {
      String email = authentication.getName();
      System.out.println("SecretController.getMySecrets: Lade Secrets für " + email);

      User user = userService.findByEmail(email);
      if (user == null) return ResponseEntity.notFound().build();

      List<Secret> secrets = secretService.getSecretsByUserId(user.getId());

      // Passwort zum Entschlüsseln aus dem Body holen
      String password = decryptRequest.getEncryptPassword();

      // Alle Secrets versuchen zu entschlüsseln
      for(Secret secret: secrets) {
         try {
            String decrypted = new EncryptUtil(password).decrypt(secret.getContent());
            secret.setContent(decrypted);
         } catch (Exception e) {
            // Wenn das Passwort falsch ist oder Encryption nicht klappt
            secret.setContent("Kann nicht entschlüsselt werden (Falsches Passwort?)");
         }
      }

      return ResponseEntity.ok(secrets);
   }

   // -------------------------------------------------------------------------
   // 3. SECRET UPDATE
   // -------------------------------------------------------------------------
   @CrossOrigin(origins = "${CROSS_ORIGIN}")
   @PutMapping("{id}")
   public ResponseEntity<String> updateSecret(
           @PathVariable("id") Long secretId,
           @RequestBody NewSecret newSecret,
           Authentication authentication) {

      // Secret laden
      Secret dbSecret = secretService.getSecretById(secretId);
      if(dbSecret == null){
         return createErrorResponse("Secret not found", HttpStatus.NOT_FOUND);
      }

      // Check: Gehört das Secret dem eingeloggten User?
      String email = authentication.getName();
      User user = userService.findByEmail(email);

      if (!dbSecret.getUserId().equals(user.getId())) {
         return createErrorResponse("Not allowed (Wrong User)", HttpStatus.FORBIDDEN);
      }

      // Prüfen, ob das alte Secret mit dem neuen Passwort entschlüsselbar wäre
      // (Oder ob wir es einfach überschreiben. Hier überschreiben wir es sicherheitshalber neu)
      String password = newSecret.getEncryptPassword();
      String encryptedContent = new EncryptUtil(password).encrypt(newSecret.getContent());

      // Update durchführen
      Secret secretToUpdate = new Secret(
              secretId,
              user.getId(),
              encryptedContent
      );

      secretService.updateSecret(secretToUpdate);

      return createSuccessResponse("Secret updated");
   }

   // -------------------------------------------------------------------------
   // 4. SECRET LÖSCHEN
   // -------------------------------------------------------------------------
   @CrossOrigin(origins = "${CROSS_ORIGIN}")
   @DeleteMapping("{id}")
   public ResponseEntity<String> deleteSecret(@PathVariable("id") Long secretId, Authentication authentication) {

      Secret dbSecret = secretService.getSecretById(secretId);
      if (dbSecret == null) return ResponseEntity.notFound().build();

      // Sicherheits-Check: Gehört das Secret mir?
      String email = authentication.getName();
      User user = userService.findByEmail(email);

      if (!dbSecret.getUserId().equals(user.getId())) {
         return createErrorResponse("You are not allowed to delete this secret", HttpStatus.FORBIDDEN);
      }

      secretService.deleteSecret(secretId);
      System.out.println("SecretController.deleteSecret: Erfolgreich gelöscht: " + secretId);

      return createSuccessResponse("Secret successfully deleted!");
   }

   // -------------------------------------------------------------------------
   // HILFSMETHODEN FÜR JSON ANTWORTEN (Gson)
   // -------------------------------------------------------------------------
   private ResponseEntity<String> createSuccessResponse(String message) {
      JsonObject obj = new JsonObject();
      obj.addProperty("answer", message);
      return ResponseEntity.ok(new Gson().toJson(obj));
   }

   private ResponseEntity<String> createErrorResponse(String message, HttpStatus status) {
      JsonObject obj = new JsonObject();
      obj.addProperty("message", message); // Frontend erwartet oft "message" bei Fehlern
      return ResponseEntity.status(status).body(new Gson().toJson(obj));
   }
}