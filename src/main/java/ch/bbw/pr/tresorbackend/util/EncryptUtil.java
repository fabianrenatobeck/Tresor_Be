package ch.bbw.pr.tresorbackend.util;

import org.jasypt.exceptions.EncryptionOperationNotPossibleException;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Base64;

public class EncryptUtil {

   // PBKDF2 Parameter
   private static final String PBKDF2_ALGO = "PBKDF2WithHmacSHA256";
   private static final int PBKDF2_ITERATIONS = 65536;
   private static final int KEY_LEN_BITS = 256;

   // Fuer die erste Implementierung: fixer Salt (spaeter pro User speichern)
   private static final byte[] FIXED_SALT = Base64.getDecoder().decode(
           "bWl0LXNpY2hlci1ub2NoLWJlc3NlcmVzLXNhbHQ=" // "mit-sicher-noch-besseres-salt"
   );

   // AES-GCM Parameter
   private static final int GCM_TAG_LEN_BITS = 128;
   private static final int IV_LEN_BYTES = 12;

   private final SecretKey secretKey;
   private final SecureRandom secureRandom = new SecureRandom();

   public EncryptUtil(String password) {
      try {
         KeySpec spec = new PBEKeySpec(password.toCharArray(), FIXED_SALT, PBKDF2_ITERATIONS, KEY_LEN_BITS);
         SecretKeyFactory factory = SecretKeyFactory.getInstance(PBKDF2_ALGO);
         byte[] keyBytes = factory.generateSecret(spec).getEncoded();
         this.secretKey = new SecretKeySpec(keyBytes, "AES");
      } catch (Exception e) {
         throw new IllegalStateException("Konnte SecretKey nicht ableiten", e);
      }
   }

   public String encrypt(String data) {
      try {
         byte[] iv = new byte[IV_LEN_BYTES];
         secureRandom.nextBytes(iv);

         Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
         cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LEN_BITS, iv));
         byte[] cipherText = cipher.doFinal(data.getBytes(StandardCharsets.UTF_8));

         String ivB64 = Base64.getEncoder().encodeToString(iv);
         String ctB64 = Base64.getEncoder().encodeToString(cipherText);
         return ivB64 + ":" + ctB64;
      } catch (Exception e) {
         throw new IllegalStateException("Verschluesselung fehlgeschlagen", e);
      }
   }

   public String decrypt(String data) {
      try {
         String[] parts = data.split(":");
         if (parts.length != 2) {
            throw new IllegalArgumentException("Ungueltiges Ciphertext-Format");
         }
         byte[] iv = Base64.getDecoder().decode(parts[0]);
         byte[] cipherBytes = Base64.getDecoder().decode(parts[1]);

         Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
         cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LEN_BITS, iv));
         byte[] plain = cipher.doFinal(cipherBytes);
         return new String(plain, StandardCharsets.UTF_8);
      } catch (Exception e) {
         // Damit SecretController seine bekannte Exception erhaelt
         throw new EncryptionOperationNotPossibleException(e);
      }
   }
}
