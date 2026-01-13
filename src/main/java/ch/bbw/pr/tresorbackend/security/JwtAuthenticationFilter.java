package ch.bbw.pr.tresorbackend.security;

import ch.bbw.pr.tresorbackend.model.User;
import ch.bbw.pr.tresorbackend.service.UserService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserService userService; // Brauchen wir, um Rollen für Google-User zu laden

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);

            // PFAD A: Lokales JWT prüfen
            if (jwtUtil.validateToken(token)) {
                setLocalAuthentication(token, request);
            }
            // PFAD B: Wenn A fehlschlägt, Firebase/Google prüfen
            else {
                try {
                    FirebaseToken decodedToken = FirebaseAuth.getInstance().verifyIdToken(token);
                    setFirebaseAuthentication(decodedToken, request);
                } catch (Exception e) {
                    // Weder lokales JWT noch Firebase Token sind gültig
                    logger.debug("Keine gültige Authentifizierung gefunden");
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private void setLocalAuthentication(String jwt, HttpServletRequest request) {
        String email = jwtUtil.extractEmail(jwt);
        String role = jwtUtil.extractRole(jwt);

        List<SimpleGrantedAuthority> authorities =
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role));

        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                email, null, authorities);
        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authToken);
    }

    private void setFirebaseAuthentication(FirebaseToken decodedToken, HttpServletRequest request) {
        String email = decodedToken.getEmail();

        // Wir holen den User aus der DB, um seine Rolle zu erfahren (Wichtig für RBAC!)
        User user = userService.findByEmail(email);
        String role = (user != null) ? user.getRole() : "USER";

        List<SimpleGrantedAuthority> authorities =
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role));

        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                email, null, authorities);
        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authToken);
    }
}