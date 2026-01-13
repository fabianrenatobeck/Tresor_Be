package ch.bbw.pr.tresorbackend.service;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import java.util.Map;

@Service
public class CaptchaService {

    private static final String GOOGLE_VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";
    // PRÜFE GENAU: Ist das der GEHEIME Schlüssel (Secret Key)?
    private static final String RECAPTCHA_SECRET = "6LcprR0sAAAAAJ38Z9j0v8nFI6oIT4Ohx_UgCCt4";

    public boolean verifyCaptcha(String captchaToken) {
        if (captchaToken == null || captchaToken.isEmpty()) {
            System.out.println("CaptchaService: Token ist leer/null");
            return false;
        }

        try {
            RestTemplate restTemplate = new RestTemplate();
            MultiValueMap<String, String> requestMap = new LinkedMultiValueMap<>();
            requestMap.add("secret", RECAPTCHA_SECRET);
            requestMap.add("response", captchaToken);

            Map<String, Object> response = restTemplate.postForObject(
                    GOOGLE_VERIFY_URL, requestMap, Map.class);

            // --- DEBUGGING AUSGABE ---
            System.out.println("------------------------------------------------");
            System.out.println("GOOGLE ANTWORT: " + response);
            System.out.println("Genutzter Secret Key: " + RECAPTCHA_SECRET);
            System.out.println("------------------------------------------------");
            // -------------------------

            if (response != null && Boolean.TRUE.equals(response.get("success"))) {
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
        return false;
    }
}