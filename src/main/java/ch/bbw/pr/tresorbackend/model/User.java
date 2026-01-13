package ch.bbw.pr.tresorbackend.model;

import jakarta.persistence.*;
import lombok.*;

/**
 * User
 * @author Peter Rutschmann
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder // <--- DAS HIER
@Entity
@Table(name = "users")
public class User {
   @Id
   @GeneratedValue(strategy = GenerationType.IDENTITY)
   private Long id;

   // In User.java hinzufügen
   @Column(nullable = false)
   private String role = "USER"; // Default Rolle

   @Column(nullable = false, name="first_name")
   private String firstName;

   @Column(nullable = false, name="last_name")
   private String lastName;

   @Column(nullable = false, unique = true)
   private String email;

   @Column(nullable = false)
   private String password;

   private boolean isTwoFactorEnabled;
   private String twoFactorPin; // Ein einfacher 4-stelliger Code in der DB
}