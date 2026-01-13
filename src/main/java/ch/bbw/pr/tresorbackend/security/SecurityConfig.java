package ch.bbw.pr.tresorbackend.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // CSRF deaktivieren (nicht nötig bei JWT)
                .csrf(csrf -> csrf.disable())

                // CORS erlauben (wichtig für React!)
                .cors(cors -> cors.configurationSource(request -> {
                    var configuration = new CorsConfiguration();
                    configuration.setAllowedOrigins(List.of("http://localhost:3000")); // Dein Frontend
                    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
                    configuration.setAllowedHeaders(List.of("*"));
                    configuration.setAllowCredentials(true); // <--- HILFREICH: Erlaubt Credentials (Cookies/Auth Header)
                    return configuration;
                }))

                // Regeln definieren
                // ... (Rest bleibt gleich)

// Regeln definieren
                .authorizeHttpRequests(auth -> auth
                        // 1. Öffentlich zugänglich (Login, Register, PW Reset UND GOOGLE/2FA)
                        .requestMatchers(HttpMethod.POST,
                                "/api/users",
                                "/api/users/login",
                                "/api/users/forgot-password",
                                "/api/users/reset-password",
                                "/api/users/google-login", // <--- NEU: Google SSO erlauben
                                "/api/users/verify-2fa"    // <--- NEU: 2FA-Check erlauben
                        ).permitAll()

                        .requestMatchers(HttpMethod.POST, "/api/users/google-login").permitAll()
                        // 2. Token holen (Basic Auth)
                        .requestMatchers(HttpMethod.GET, "/api/auth/token").authenticated()

                        // 3. Secrets
                        .requestMatchers("/api/secrets/**").authenticated()

                        // 4. Admin Zeugs
                        .requestMatchers(HttpMethod.GET, "/api/users").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/users/**").hasRole("ADMIN")

                        // 5. OPTIONS Requests (Pre-flight)
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // 6. Alles andere
                        .anyRequest().authenticated()
                )

// ... (Rest bleibt gleich)
                // Unseren JWT Filter VOR den Standard Filter schalten
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)

                // Basic Auth aktivieren (für den /token Endpoint)
                .httpBasic(basic -> {});

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}