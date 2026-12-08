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

public class GateCiLimitTest extends TestConfig {

    private String tokenPara(String emailKey, String userIdKey) {
        byte[] chave = get("jwt.secret").getBytes(StandardCharsets.UTF_8);

        return Jwts.builder()
                .subject(get(emailKey))
                .claim("userId", get(userIdKey))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis()
                        + 3600000))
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
    @DisplayName("PLAN-04: O endpoint de CI (/api-keys/ci) deve respeitar a cota diária e a restrição de plano para contas FREE")
    void deveValidarTravaDeCotaEPlanoNoEndpointDeCi() throws InterruptedException {
        String freeToken = tokenQaFree();
        String proToken = tokenQaPro();
        String healthUrl = "http://wiremock:8080/health";

        int attempts = 0;
        int maxAttempts = 30;
        boolean quotaExhausted = false;

        while (attempts < maxAttempts && !quotaExhausted) {
            attempts++;
            var response = given()
                    .header("Authorization", "Bearer " + freeToken)
                    .queryParam("url", healthUrl)
                    .when()
                    .get("/scan")
                    .then()
                    .extract()
                    .statusCode();

            if (response == 402) {
                quotaExhausted = true;
                break;
            } else if (response == 429) {
                Thread.sleep(12_000);
            } else {
                Thread.sleep(1_000);
            }
        }

        org.junit.jupiter.api.Assertions.assertTrue(
                quotaExhausted,
                "Falha ao esgotar a cota do qa-free no processo de preparação após " + attempts + " tentativas."
        );

        Thread.sleep(13_000);

        given()
                .header("Authorization", "Bearer " + freeToken)
                .queryParam("url", healthUrl)
                .queryParam("threshold", 0)
                .when()
                .get("/api-keys/ci")
                .then()
                .statusCode(402)
                .body("message", startsWith("Limite diário de 10 scans atingido."));

        Thread.sleep(13_000);

        given()
                .header("Authorization", "Bearer " + freeToken)
                .queryParam("url", "http://juice-shop:3000")
                .queryParam("active", true)
                .when()
                .get("/api-keys/ci")
                .then()
                .statusCode(402)
                .body("message", equalTo("Scan ativo requer plano PRO ou superior."));

        given()
                .header("Authorization", "Bearer " + proToken)
                .queryParam("url", healthUrl)
                .queryParam("threshold", 0)
                .when()
                .get("/api-keys/ci")
                .then()
                .statusCode(200)
                .body("pass", equalTo(true));

        given()
                .header("Authorization", "Bearer " + proToken)
                .queryParam("url", healthUrl)
                .queryParam("threshold", 100)
                .when()
                .get("/api-keys/ci")
                .then()
                .statusCode(422)
                .body("pass", equalTo(false));
    }
}

