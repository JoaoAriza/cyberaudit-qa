package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;

public class RateLimitPlanoTest extends TestConfig {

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
    @DisplayName("RATE-01: Limite por minuto aplica ao plano FREE, isola por usuário e repõe fichas ao longo do tempo")
    void deveAplicarLimitePorMinutoPorPlanoEIsolarPorConta() throws InterruptedException {
        String freeToken = tokenQaFree();
        String proToken = tokenQaPro();
        String targetHost = "juice-shop:3000";

        Thread.sleep(60_000);

        for (int i = 1; i <=5; i++) {
            given()
                    .header("Authorization", "Bearer " + freeToken)
                    .queryParam("host", targetHost)
                    .when()
                    .get("/scan/verify-check")
                    .then()
                    .statusCode(200)
                    .body("verified", equalTo(false));
        }

        given()
                .header("Authorization", "Bearer " + freeToken)
                .queryParam("host", targetHost)
                .when()
                .get("/scan/verify-check")
                .then()
                .statusCode(429)
                .body("error", equalTo("429 TOO_MANY_REQUESTS"))
                .body("message", startsWith("Muitas requisições."));

        given()
                .header("Authorization", "Bearer " + proToken)
                .queryParam("host", targetHost)
                .when()
                .get("/scan/verify-check")
                .then()
                .statusCode(200);

        Thread.sleep(15_000);

        given()
                .header("Authorization", "Bearer " + freeToken)
                .queryParam("host", targetHost)
                .when()
                .get("/scan/verify-check")
                .then()
                .statusCode(200)
                .body("verified", equalTo(false));

        given()
                .header("Authorization", "Bearer " + freeToken)
                .queryParam("host", targetHost)
                .when()
                .get("/scan/verify-check")
                .then()
                .statusCode(429)
                .body("error", equalTo("429 TOO_MANY_REQUESTS"))
                .body("message", startsWith("Muitas requisições."));
    }
}
