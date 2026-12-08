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
import static org.junit.jupiter.api.Assertions.assertEquals;

public class AlvoInexistenteTest extends TestConfig {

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

    private String tokenQaFree() {
        return tokenPara("emailFree", "userIdFree");
    }

    private String tokenQaPro() {
        return tokenPara("emailPro", "userIdPro");
    }

    @Test
    @DisplayName("SCAN-13: Alvo inexistente ou inacessível retorna 422 sem consumir cota, enquanto erro HTTP continua escaneável")
    void deveRetornar422SemConsumirCotaParaAlvoInexistenteOuInacessivel() throws InterruptedException {
        String freeToken = tokenQaFree();
        String proToken = tokenQaPro();

        Integer remainingBefore = given()
                .header("Authorization", "Bearer " + freeToken)
                .header("Accept-Language", "pt-BR")
                .when()
                .get("/auth/me")
                .then()
                .statusCode(200)
                .extract()
                .path("remainingScans");

        Thread.sleep(13_000);

        String invalidHost = "nao-existe-qa.invalid";
        given()
                .header("Authorization", "Bearer " + freeToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", "http://" + invalidHost)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(422)
                .body("error", equalTo("TARGET_NOT_FOUND"))
                .body("host", equalTo(invalidHost))
                .body("message", containsString(invalidHost));

        Integer remainingAfter = given()
                .header("Authorization", "Bearer " + freeToken)
                .header("Accept-Language", "pt-BR")
                .when()
                .get("/auth/me")
                .then()
                .statusCode(200)
                .extract()
                .path("remainingScans");

        assertEquals(
                remainingBefore,
                remainingAfter,
                "A recusa de domínio inexistente deve ocorrer antes de consumir a cota diária"
        );

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", "http://wiremock:9")
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(422)
                .body("error", equalTo("TARGET_UNREACHABLE"))
                .body("host", equalTo("wiremock"))
                .body("message", not(containsString("null")));

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", "http://wiremock:8080/nao-existe-qa")
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("httpStatus", equalTo(404));
    }
}
