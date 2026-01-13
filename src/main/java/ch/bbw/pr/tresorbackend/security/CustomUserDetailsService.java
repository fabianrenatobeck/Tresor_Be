package ch.bbw.pr.tresorbackend.security;

import ch.bbw.pr.tresorbackend.model.User;
import ch.bbw.pr.tresorbackend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        System.out.println("--> LOGIN VERSUCH: Suche User mit Email: " + email); // <--- DEBUG 1

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    System.out.println("--> FEHLER: User nicht in DB gefunden!"); // <--- DEBUG 2
                    return new UsernameNotFoundException("User not found");
                });

        System.out.println("--> USER GEFUNDEN. DB-Passwort-Hash: " + user.getPassword()); // <--- DEBUG 3
        System.out.println("--> Rolle: " + user.getRole());

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPassword())
                .roles(user.getRole())
                .build();
    }
}