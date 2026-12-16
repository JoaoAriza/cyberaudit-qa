package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

public class PagamentoValidacaoTest extends TestConfig{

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
    @DisplayName("PAY-03: Checkout de cartão sem cardTokenId retorna 400 BAD_REQUEST antes de acionar gateway")
    void deveRecusarCheckoutCartaoSemCardTokenId() {
        String proToken = tokenQaPro();

        given()
                .header("Authorization", "Bearer " + proToken)
                .contentType(ContentType.JSON)
                .body(Map.of("plan", "PRO"))
                .when()
                .post("/billing/checkout/card")
                .then()
                .statusCode(400)
                .body("error", equalTo("400 BAD_REQUEST"))
                .body("message", containsString("cardTokenId ausente"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "123456789012"})
    @DisplayName("PAY-05: Checkout Pix com CPF fora de 11 dígitos retorna 400 BAD_REQUEST com mensagem de tamanho")
    void deveRecusarCheckoutPixComCpfDeTamanhoInvalido(String cpfInvalido) {
        String proToken = tokenQaPro();

        given()
                .header("Authorization", "Bearer " + proToken)
                .contentType(ContentType.JSON)
                .body(Map.of("plan", "PRO", "cpf", cpfInvalido))
                .when()
                .post("/billing/checkout/pix")
                .then()
                .statusCode(400)
                .body("error", equalTo("400 BAD_REQUEST"))
                .body("message", containsString("informe os 11 dígitos"));
    }
}
