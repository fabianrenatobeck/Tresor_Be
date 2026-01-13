package ch.bbw.pr.tresorbackend.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {
    private String message;
    private Long userId;
    private String role;
    private String token;

    // Hilfs-Konstruktor für 2 Parameter (Fehlermeldungen / Alter Login)
    public LoginResponse(String message, Long userId) {
        this.message = message;
        this.userId = userId;
        this.role = "USER";
        this.token = null;
    }

    // Hilfs-Konstruktor für 3 Parameter (Google Login Vorbereitung)
    public LoginResponse(String message, Long userId, String role) {
        this.message = message;
        this.userId = userId;
        this.role = role;
        this.token = null;
    }
}