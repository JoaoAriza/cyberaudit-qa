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

public class CookieSessaoTest extends TestConfig {

    private String tokenPara(String emailKey, String userIdKey) {
        byte[] chave = get("jwt.secret").getBytes(StandardCharsets.UTF_8);

        return Jwts.builder()
                .subject(get(emailKey))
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
    @DisplayName("SCAN-15: Painel de impacto e card de cookies concordam sobre quais cookies são de sessão")
    void deveConcordarPainelECardSobreCookiesDeSessao() {
        String proToken = tokenQaPro();
        String targetUrl = "http://cookies-mock:8080/nomes";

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

                .body("impactIndicators.findAll { it.source == 'COOKIES' }.detail", contains("laravel_session"))

                .body("cookieIssues.find { it.name == '_hjSession_1873402' }.risk", equalTo("LOW"))
                .body("cookieIssues.find { it.name == 'laravel_session' }.risk", equalTo("HIGH"))
                .body("cookieIssues.find { it.name == 'csrftoken' }.risk", equalTo("LOW"))
                .body("cookieIssues.find { it.name == 'inside_banner' }.risk", equalTo("LOW"))
                .body("cookieIssues.find { it.name == 'user_pref' }.risk", equalTo("LOW"))

                .body("score.issues.find { it.id == 'INSECURE_COOKIES' }.title", startsWith("1 cookie(s)"));
    }
}
