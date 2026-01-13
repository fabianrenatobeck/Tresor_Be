package ch.bbw.pr.tresorbackend.model;

import lombok.Data;

@Data
public class NewPasswordRequest {
    private String token;
    private String newPassword;
}