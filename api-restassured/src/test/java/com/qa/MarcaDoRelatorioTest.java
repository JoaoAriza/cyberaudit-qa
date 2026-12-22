package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

public class MarcaDoRelatorioTest extends TestConfig {

    private static final String BRANDING_PATH = "/account/branding";
    private static final String BRAND_COLOR = "#112233";
    private static final String MSG_APENAS_EMPRESA = "Branding disponível apenas para contas Empresa.";
    private static final String PAYLOAD_LIMPAR_BRANDING =
            "{\"brandLogoBase64\":null,\"brandColor\":null,\"brandReportName\":null}";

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

    private String tokenQaEnterprise() {
        return tokenPara("emailEnterprise", "userIdEnterprise");
    }

    private String payloadMarca(String reportName) {
        return "{\"brandColor\":\"" + BRAND_COLOR + "\",\"brandReportName\":\"" + reportName + "\"}";
    }

    @AfterEach
    void limparBrandingPosTeste() {
        limparBrandingSilencioso(tokenQaEnterprise());
        limparBrandingSilencioso(tokenQaPro());
    }

    private void limparBrandingSilencioso(String token) {
        try {
            given()
                    .header("Authorization", "Bearer " + token)
                    .header("Accept-Language", "pt-BR")
                    .contentType(ContentType.JSON)
                    .body(PAYLOAD_LIMPAR_BRANDING)
                    .when()
                    .put(BRANDING_PATH);
        } catch (RuntimeException ex) {
            System.err.println("Aviso na limpeza de branding" + ex.getMessage());
        }
    }

    @Test
    @DisplayName("PLAN-05 #1: qa-pro não pode gravar marca via PUT /account/branding")
    void deveBloquearPutDeMarcaParaQaPro() {
        String reportName = "MARCA QA" + UUID.randomUUID();

        given()
                .header("Authorization", "Bearer " + tokenQaPro())
                .header("Accept-Language", "pt-BR")
                .contentType(ContentType.JSON)
                .body(payloadMarca(reportName))
                .when()
                .put(BRANDING_PATH)
                .then()
                .statusCode(403)
                .body("message", equalTo(MSG_APENAS_EMPRESA));
    }

    @Test
    @DisplayName("PLAN-05 #2: qa-pro não pode ler marca via GET /account/branding")
    void deveBloquearGetDeMarcaParaQaPro() {
        given()
                .header("Authorization", "Bearer " + tokenQaPro())
                .header("Accept-Language", "pt-BR")
                .when()
                .get(BRANDING_PATH)
                .then()
                .statusCode(403)
                .body("message", equalTo(MSG_APENAS_EMPRESA));
    }

    @Test
    @DisplayName("PLAN-05 #3: qa-enterprise grava, lê e limpa marca com campos nulos preservados")
    void deveGravarLerELimparMarcaParaQaEnterprise() {
        String enterpriseToken = tokenQaEnterprise();
        String reportName = "MARCA QA" + UUID.randomUUID();

        given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .header("Accept-Language", "pt-BR")
                .contentType(ContentType.JSON)
                .body(payloadMarca(reportName))
                .when()
                .put(BRANDING_PATH)
                .then()
                .statusCode(200);


        given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .header("Accept-Language", "pt-BR")
                .when()
                .get(BRANDING_PATH)
                .then()
                .statusCode(200)
                .body("brandColor", equalTo(BRAND_COLOR))
                .body("brandReportName", equalTo(reportName));


        given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .header("Accept-Language", "pt-BR")
                .contentType(ContentType.JSON)
                .body(PAYLOAD_LIMPAR_BRANDING)
                .when()
                .put(BRANDING_PATH)
                .then()
                .statusCode(200);

        given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .header("Accept-Language", "pt-BR")
                .when()
                .get(BRANDING_PATH)
                .then()
                .statusCode(200)
                .body("$", hasKey("brandLogoBase64"))
                .body("brandLogoBase64", nullValue())
                .body("$", hasKey("brandColor"))
                .body("brandColor", nullValue())
                .body("$", hasKey("brandReportName"))
                .body("brandReportName", nullValue());
    }
}
