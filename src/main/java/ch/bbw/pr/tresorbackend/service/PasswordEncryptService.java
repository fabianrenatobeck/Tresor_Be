package ch.bbw.pr.tresorbackend.service;

import org.springframework.stereotype.Service;
import org.springframework.security.crypto.bcrypt.BCrypt;
/**
 * PasswordEncryptService
 *   used to hash password and verify match
 * @author Peter Rutschmann
 */
@Service
public class PasswordEncryptService {
   //todo add implementation here
   private static final String PEPPER = "s3cr3tP3pp3r";

   public PasswordEncryptService() {
      //todo add implementation here
   }

   public String hashPassword(String password) {
       String pepperedPassword = password + PEPPER;
       return BCrypt.hashpw(pepperedPassword, BCrypt.gensalt());
   }

   public boolean doPasswordMatch(String password, String hashedPassword) {
        String pepperedPassword = password + PEPPER;
        return BCrypt.checkpw(pepperedPassword, hashedPassword);
    }

}