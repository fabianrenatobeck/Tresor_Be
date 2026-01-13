package ch.bbw.pr.tresorbackend.controller;

import ch.bbw.pr.tresorbackend.model.*;
import ch.bbw.pr.tresorbackend.repository.PasswordResetTokenRepository;
import ch.bbw.pr.tresorbackend.security.JwtUtil;
import ch.bbw.pr.tresorbackend.service.CaptchaService;
import ch.bbw.pr.tresorbackend.service.UserService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * UserController
 * Komplett inkl. Registrierung, Login, Captcha und Passwort-Reset
 *
 * @author Peter Rutschmann (angepasst)
 */
@RestController
@AllArgsConstructor
@RequestMapping("api/users")
public class UserController {

    private final UserService userService;
    private final JwtUtil jwtUtil; // <--- MUSS HIER STEHEN
    private final PasswordEncoder passwordEncoder;          // <--- NEU: Das Spring Ding
    private final CaptchaService captchaService;
    private final PasswordResetTokenRepository tokenRepository; // <--- NEU: Repository injizieren

    private static final Logger logger = LoggerFactory.getLogger(UserController.class);

    // --------------------------------------------------------------------------------
    // 1. REGISTRIERUNG (Create User)
    // --------------------------------------------------------------------------------
    @CrossOrigin(origins = "${CROSS_ORIGIN}")

    @PostMapping
    public ResponseEntity<String> createUser(@Valid @RequestBody RegisterUser registerUser, @RequestParam(name = "captchaToken", required = false) String captchaToken, BindingResult bindingResult) {


        // A. CAPTCHA PRÜFUNG
        boolean isCaptchaValid = captchaService.verifyCaptcha(captchaToken);
        if (!isCaptchaValid) {
            logger.warn("UserController.createUser: Captcha invalid or missing.");
            return createErrorResponse("Captcha verification failed. Are you a robot?", HttpStatus.BAD_REQUEST);
        }

        // B. INPUT VALIDATION
        if (bindingResult.hasErrors()) {
            List<String> errors = bindingResult.getFieldErrors().stream().map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage()).collect(Collectors.toList());

            // Error JSON bauen
            JsonArray arr = new JsonArray();
            errors.forEach(arr::add);
            JsonObject obj = new JsonObject();
            obj.add("message", arr);

            logger.warn("UserController.createUser: validation fails: {}", errors);
            return ResponseEntity.badRequest().body(new Gson().toJson(obj));
        }

        // C. PASSWORT STÄRKE PRÜFUNG (Regex: Min 8, 1 Zahl, 1 Klein, 1 Gross)
        String passwordPattern = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$";
        if (!registerUser.getPassword().matches(passwordPattern)) {
            logger.warn("UserController.createUser: Password too weak.");
            return createErrorResponse("Password too weak. Needs 8 chars, 1 upper, 1 lower, 1 number.", HttpStatus.BAD_REQUEST);
        }
        System.out.println("--- DEBUG CHECK ---");
        System.out.println("Vorname vom Frontend: " + registerUser.getFirstName());
        System.out.println("Email vom Frontend:   " + registerUser.getEmail());
        System.out.println("Passwort (Raw):       " + registerUser.getPassword());

        User user = User.builder().firstName(registerUser.getFirstName()).lastName(registerUser.getLastName()).email(registerUser.getEmail()).password(passwordEncoder.encode(registerUser.getPassword())).role("USER").build();

        User savedUser = userService.createUser(user);

        if (savedUser != null) {
            logger.info("UserController.createUser: user saved in db");
            return createSuccessResponse("User saved");
        } else {
            logger.error("UserController.createUser: user not saved (maybe email exists?)");
            return createErrorResponse("User could not be saved (Email might already exist)", HttpStatus.BAD_REQUEST);
        }
    }

    // --------------------------------------------------------------------------------
    // 2. PASSWORT VERGESSEN (Schritt A: Email anfordern & Token generieren)
    // --------------------------------------------------------------------------------
    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @PostMapping("/forgot-password")
    public ResponseEntity<String> forgotPassword(@RequestBody EmailAdress emailDto) {
        logger.info("UserController.forgotPassword: Anfrage für {}", emailDto.getEmail());

        User user = userService.findByEmail(emailDto.getEmail());

        // SECURITY: Wir antworten IMMER mit OK, auch wenn die Email nicht existiert.
        if (user == null) {
            logger.warn("User nicht gefunden, sende Fake-Success.");
            return createSuccessResponse("Falls diese E-Mail existiert, wurde ein Link gesendet.");
        }

        // Altes Token löschen falls vorhanden
        PasswordResetToken oldToken = tokenRepository.findByUser(user);
        if (oldToken != null) {
            tokenRepository.delete(oldToken);
        }

        // Neuen Token generieren
        String tokenString = UUID.randomUUID().toString();
        PasswordResetToken myToken = new PasswordResetToken(tokenString, user);
        tokenRepository.save(myToken);

        //[Image of email sending process flow]

        // SIMULATION E-Mail Versand
        String resetLink = "http://localhost:3000/reset-password?token=" + tokenString;
        System.out.println(">>> EMAIL SIMULATION >>> An: " + user.getEmail() + " | Link: " + resetLink);

        return createSuccessResponse("Falls diese E-Mail existiert, wurde ein Link gesendet.");
    }

    // --------------------------------------------------------------------------------
    // 3. PASSWORT ZURÜCKSETZEN (Schritt B: Token prüfen & Passwort ändern)
    // --------------------------------------------------------------------------------
    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @PostMapping("/reset-password")
    @Transactional // Wichtig für Datenbank-Löschung
    public ResponseEntity<String> resetPassword(@RequestBody NewPasswordRequest request) {

        String token = request.getToken();
        String newPassword = request.getNewPassword();

        // Token prüfen
        PasswordResetToken resetToken = tokenRepository.findByToken(token);
        if (resetToken == null) {
            return createErrorResponse("Ungültiger Token.", HttpStatus.BAD_REQUEST);
        }

        // Ablaufdatum prüfen
        if (resetToken.isExpired()) {
            tokenRepository.delete(resetToken);
            return createErrorResponse("Der Link ist abgelaufen.", HttpStatus.BAD_REQUEST);
        }

        // Stärke prüfen
        String passwordPattern = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$";
        if (!newPassword.matches(passwordPattern)) {
            return createErrorResponse("Neues Passwort zu schwach.", HttpStatus.BAD_REQUEST);
        }

        // Passwort ändern
        User user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userService.updateUser(user);

        // Token verbrauchen (löschen)
        tokenRepository.delete(resetToken);

        logger.warn("User {} hat Passwort resettet. Alte Secrets evtl. verloren.", user.getId());
        return createSuccessResponse("Passwort erfolgreich geändert.");
    }


    // --------------------------------------------------------------------------------
    // 4. LOGIN & GET ID
    // --------------------------------------------------------------------------------

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> doLoginUser(@RequestBody LoginUser loginUser, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ResponseEntity.badRequest().body(new LoginResponse("Validation Error", null));
        }

        User user = userService.findByEmail(loginUser.getEmail());
        if (user == null) {
            return ResponseEntity.badRequest().body(new LoginResponse("No user found with this email", null));
        }

        boolean passwordMatches = passwordEncoder.matches(loginUser.getPassword(), user.getPassword());
        if (!passwordMatches) {
            return ResponseEntity.badRequest().body(new LoginResponse("Invalid password", null));
        }

        return ResponseEntity.ok(new LoginResponse("Login successful", user.getId()));
    }

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @PostMapping("/byemail")
    public ResponseEntity<String> getUserIdByEmail(@RequestBody EmailAdress email, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ResponseEntity.badRequest().body("Invalid Email format");
        }
        User user = userService.findByEmail(email.getEmail());
        if (user == null) {
            return createErrorResponse("No user found with this email", HttpStatus.BAD_REQUEST);
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("answer", user.getId());
        return ResponseEntity.accepted().body(new Gson().toJson(obj));
    }

    // --------------------------------------------------------------------------------
    // 5. STANDARD CRUD (Get, List, Update, Delete)
    // --------------------------------------------------------------------------------

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @GetMapping("{id}")
    public ResponseEntity<User> getUserById(@PathVariable("id") Long userId) {
        User user = userService.getUserById(userId);
        if (user == null) return ResponseEntity.notFound().build();
        return new ResponseEntity<>(user, HttpStatus.OK);
    }

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @GetMapping
    public ResponseEntity<List<User>> getAllUsers() {
        List<User> users = userService.getAllUsers();
        if (users.isEmpty()) return ResponseEntity.notFound().build();
        return new ResponseEntity<>(users, HttpStatus.OK);
    }

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @PutMapping("{id}")
    public ResponseEntity<User> updateUser(@PathVariable("id") Long userId, @RequestBody User user) {
        user.setId(userId);
        User updatedUser = userService.updateUser(user);
        if (updatedUser == null) return ResponseEntity.notFound().build();
        return new ResponseEntity<>(updatedUser, HttpStatus.OK);
    }

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @DeleteMapping("{id}")
    public ResponseEntity<String> deleteUser(@PathVariable("id") Long userId) {
        if (userService.deleteUser(userId)) return new ResponseEntity<>("User successfully deleted!", HttpStatus.OK);
        return ResponseEntity.notFound().build();
    }

    // --------------------------------------------------------------------------------
    // HELPER METHODEN (JSON Responses)
    // --------------------------------------------------------------------------------

    private ResponseEntity<String> createErrorResponse(String message, HttpStatus status) {
        JsonObject obj = new JsonObject();
        obj.addProperty("message", message);
        return ResponseEntity.status(status).body(new Gson().toJson(obj));
    }

    private ResponseEntity<String> createSuccessResponse(String message) {
        JsonObject obj = new JsonObject();
        obj.addProperty("answer", message); // Frontend erwartet oft "answer" bei Erfolg
        return ResponseEntity.ok(new Gson().toJson(obj));
    }

// --------------------------------------------------------------------------------
// 6. GOOGLE SSO LOGIN (+ Rollen & 2FA Vorbereitung)
// --------------------------------------------------------------------------------

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @PostMapping("/google-login")
    public ResponseEntity<?> googleLogin(@RequestHeader("Authorization") String idToken) {
        try {
            // 1. Token von "Bearer <token>" säubern
            String token = idToken.replace("Bearer ", "");

            // 2. Token bei Firebase verifizieren
            FirebaseToken decodedToken = FirebaseAuth.getInstance().verifyIdToken(token);
            String email = decodedToken.getEmail();
            String name = (String) decodedToken.getClaims().get("name");

            // 3. User in MariaDB suchen oder neu anlegen
            User user = userService.findByEmail(email);
            if (user == null) {
                // Auto-Registrierung für SSO
                user = User.builder().email(email).firstName(name != null ? name.split(" ")[0] : "Google").lastName(name != null && name.contains(" ") ? name.split(" ")[1] : "User").password("SSO_USER_NO_PASSWORD") // Platzhalter
                        .role("USER") // Standardrolle
                        .isTwoFactorEnabled(false) // Standardmäßig aus
                        .build();
                user = userService.createUser(user);
            }

            // 4. ROLLENBASIERTER ZUGRIFF (+1)
            // Wir geben die Rolle im Response zurück, damit das Frontend darauf reagieren kann
            String role = user.getRole();

            // 5. 2FA CHECK (+1)
            if (user.isTwoFactorEnabled()) {
                // Wenn 2FA an ist, geben wir nur eine Info zurück, kein finales OK
                JsonObject obj = new JsonObject();
                obj.addProperty("status", "2FA_REQUIRED");
                obj.addProperty("email", user.getEmail());
                return ResponseEntity.ok(new Gson().toJson(obj));
            }

            // Finaler Login-Response (Erfolg)
            return ResponseEntity.ok(new LoginResponse(
                    "Google login successful",
                    user.getId(),
                    user.getRole(),
                    token // Das gesäuberte Firebase-Token, das du am Anfang der Methode aus dem Header geholt hast
            ));
        } catch (FirebaseAuthException e) {
            logger.error("Firebase Auth Error: {}", e.getMessage());
            return createErrorResponse("Invalid Google Token", HttpStatus.UNAUTHORIZED);
        }
    }

    @CrossOrigin(origins = "${CROSS_ORIGIN}")
    @PostMapping("/verify-2fa")
    public ResponseEntity<?> verify2fa(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        String pin = request.get("pin");

        User user = userService.findByEmail(email);

        // 1. PIN-Vergleich
        if (user != null && pin != null && pin.equals(user.getTwoFactorPin())) {

            // 2. EIN ECHTES TOKEN GENERIEREN
            // Wir nutzen dein JwtUtil (stelle sicher, dass es oben mit @Autowired drin ist)
            String realToken = jwtUtil.generateToken(user.getEmail(), user.getRole());

            // 3. Erfolg: Wir schicken das ECHTE Token zurück
            return ResponseEntity.ok(new LoginResponse(
                    "2FA successful",
                    user.getId(),
                    user.getRole(),
                    realToken // <--- Hier darf kein Platzhalter mehr stehen!
            ));
        }

        return createErrorResponse("Falscher PIN", HttpStatus.UNAUTHORIZED);
    }
}