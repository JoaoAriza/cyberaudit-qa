package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

public class CookieAnalyticsTest extends TestConfig {

    private String tokenPara(String emailLey, String userIdKey) {
        byte[] chave = get("jwt.secret").getBytes(StandardCharsets.UTF_8);

        return Jwts.builder()
                .subject(get(emailLey))
                .claim("userId", get(userIdKey))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .id(UUID.randomUUID().toString())
                .signWith(Keys.hmacShaKeyFor(chave))
                .compact();
    }

    private String tokenQaPro() {
        return tokenPara("emailPro", "userIdPro");
    }

    @Test
    @DisplayName("SCAN-16: Cookies de analytics com cara de sessão ficam em LOW sem gerar achado nem indicador no painel")
    void deveManterCookiesAnalyticsEmLowSemAchadoOuPainel() {
        String proToken = tokenQaPro();
        String targetUrl = "http://cookies-mock:8080/analytics";

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", targetUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(targetUrl))

                .body("cookieIssues.find { it.name == 'AMP_TOKEN' }.risk", equalTo("LOW"))
                .body("cookieIssues.find { it.name == 's_sess' }.risk", equalTo("LOW"))
                .body("cookieIssues.find { it.name == '_pin_unauth' }.risk", equalTo("LOW"))

                .body("score.issues.id", not(hasItem("INSECURE_COOKIES")))

                .body("impactIndicators.source", not(hasItem("COOKIES")));
    }
}
