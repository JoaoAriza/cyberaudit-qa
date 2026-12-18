package com.qa;

import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.*;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

public class PlanoCotaScanTest extends TestConfig {

    private static String tokenPara(String email, String userId) {
        byte [] secret = get("jwt.secret")
                .getBytes(StandardCharsets.UTF_8);

        SecretKey key = new SecretKeySpec(secret, "HmacSHA256");

        return Jwts.builder()
                .setSubject(email)
                .claim("email", email)
                .claim("userId", userId)
                .setIssuedAt(new Date())
                .setExpiration(new Date(
                        System.currentTimeMillis()
                        + 60 * 60 * 1000
                ))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    @DisplayName("PLAN-02: Conta FREE consome 10 scans (403) antes do 402 com backoff em 429 e cota zerada ao final")
    void deveBloquearScanAoAtingirCotaDiariaFree() throws InterruptedException {
        String tokenPlan02 = tokenPara(
                get("emailPlan02").trim(),
                get("userIdPlan02").trim()
        );

        Response meInicial = given()
                .header("Authorization", "Bearer " + tokenPlan02)
                .when()
                .get("/auth/me")
                .then()
                .statusCode(200)
                .extract()
                .response();

        Integer remainingInicial = meInicial.path("remainingScans");
        Integer dailyLimitInicial = meInicial.path("dailyLimit");

        if (!Integer.valueOf(10).equals(remainingInicial) || !Integer.valueOf(10).equals(dailyLimitInicial)){
            fail(
                    "cota já gasta: reinicie o backend (docker restart env-backend-1). "
                    + "Esperado remainingScans=10 e dailyLimit=10, mas veio: "
                    + meInicial.asString()
            );
        }

        Response resposta402 = null;
        int count403 = 0;
        int retries429 = 0;
        int maxRetries429 = 60;
        int maxIteracoes = 200;

        for (int iter = 1; iter <= maxIteracoes; iter++) {
            Response resposta = given()
                    .header("Authorization", "Bearer " + tokenPlan02)
                    .queryParam("url", "http://127.0.0.1")
                    .queryParam("active", false)
                    .when()
                    .get("/scan")
                    .then()
                    .extract()
                    .response();

            int status = resposta.statusCode();

            if(status ==429) {
                retries429++;
                if (retries429 > maxRetries429) {
                    fail(
                            "Limite de retries em 429(" + maxRetries429
                            + ") excedido após " + count403 + " respostas 403. Corpo: "
                            + resposta.asString()
                    );
                }
                Thread.sleep(13_000);
                continue;
            }
            if(status == 403) {
                count403++;
                continue;
            }

            if (status == 402) {
                resposta402 = resposta;
                break;
            }

            fail(
                    "Status inesperado na iteração" + iter
                    + "(403 acumulados: " + count403 + ") " + status
                    + "- Corpo " + resposta.asString()
            );
        }

        assertNotNull(
                resposta402,
                "Nenhuma resposta 402 foi recebida após " + count403 + " respostas 403"
        );

        assertEquals(
                10,
                count403,
                "Deve haver exatamente 10 respostas 403 antes do 402"
        );

        resposta402.then()
                .statusCode(402)
                .body("error", equalTo("402 PAYMENT_REQUIRED"))
                .body("message", containsString("Limite diário de 10 scans atingido"));

        given()
                .header("Authorization", "Bearer " + tokenPlan02)
                .when()
                .get("/auth/me")
                .then()
                .statusCode(200)
                .body("remainingScans", equalTo(0));
    }
}
