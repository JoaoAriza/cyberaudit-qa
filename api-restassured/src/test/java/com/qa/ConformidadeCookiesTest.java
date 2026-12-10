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

public class ConformidadeCookiesTest extends TestConfig {

    private static final String ART_49_FINDINGS_PATH =
            "compliance.lgpdItems.find { it.reference == 'Art. 49' }.findings";

    private static final String ITEM_SAMESITE =
            "Cookies sem atributo SameSite — vulneráveis a CSRF";

    private static final String ITEM_HTTPONLY =
            "Cookies sem flag HttpOnly — acessíveis via JavaScript";

    private static final String ITEM_SECURE =
            "Cookies sem flag Secure — transmitidos em conexões HTTP";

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
    @DisplayName("SCAN-14: Relatório de conformidade (Art. 49) e cookieIssues concordam com o card de cookies")
    void deveConcordarConformidadeComCardDeCookies() {
        String proToken = tokenQaPro();
        String urlA = "http://cookies-mock:8080/";
        String urlB = "http://cookies-mock:8080/so-csrf";

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", urlA)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(urlA))
                .body(ART_49_FINDINGS_PATH, hasItem(ITEM_SAMESITE))
                .body(ART_49_FINDINGS_PATH, hasItem(ITEM_HTTPONLY));

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", urlB)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(urlB))
                .body(ART_49_FINDINGS_PATH, hasItem(ITEM_SECURE))
                .body(ART_49_FINDINGS_PATH, hasItem(ITEM_SAMESITE))
                .body(ART_49_FINDINGS_PATH, not(hasItem(ITEM_HTTPONLY)))
                .body("cookieIssues.size()", equalTo(1))
                .body("cookieIssues[0].name", equalTo("XSRF-TOKEN"))
                .body("cookieIssues[0].problems", containsInAnyOrder("COOKIE_SEM_SECURE", "COOKIE_SEM_SAMESITE"));
    }
}
