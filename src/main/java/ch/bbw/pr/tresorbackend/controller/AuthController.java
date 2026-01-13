package ch.bbw.pr.tresorbackend.controller;

import ch.bbw.pr.tresorbackend.model.User;
import ch.bbw.pr.tresorbackend.security.JwtUtil;
import ch.bbw.pr.tresorbackend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserService userService;

    // Dieser Endpoint wird per Basic Auth aufgerufen (Email:Passwort im Header)
    @GetMapping("/token")
    public ResponseEntity<?> getToken(Authentication authentication) {
        // Authentication Objekt wird von Spring automatisch befüllt durch Basic Auth
        String email = authentication.getName();

        // Rolle aus DB laden
        User user = userService.findByEmail(email);
        String role = user.getRole(); // Stelle sicher, dass User.java dieses Feld hat

        // Token generieren
        String token = jwtUtil.generateToken(email, role);

        return ResponseEntity.ok(Map.of(
                "token", token,
                "role", role
        ));
    }
}