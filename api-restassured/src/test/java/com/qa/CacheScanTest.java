package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class CacheScanTest extends TestConfig {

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

    private String tokenQaEnterprise() {
        return tokenPara("emailEnterprise", "userIdEnterprise");
    }

    private String tokenQaPro() {
        return tokenPara("emailPro", "userIdPro");
    }

    @Test
    @DisplayName("SCAN-12 (Parte A): Cache de scan deve separar resultados por caminho e query string completos")
    void deveSepararCachePorEnderecoCompleto() {
        String enterpriseToken = tokenQaEnterprise();
        String homeUrl = "http://juice-shop:3000/";
        String searchUrl = "http://juice-shop:3000/rest/products/search?q=apple";

        given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .queryParam("url", homeUrl)
                .queryParam("active", true)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(homeUrl));

        given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .queryParam("url", searchUrl)
                .queryParam("active", true)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(searchUrl))
                .body("dbErrorLeakageSuspected", equalTo(true));
    }

    @Test
    @DisplayName("SCAN-12 (Parte B): Cache de scan deve isolar resultados por conta e registrar no histórico individual")
    void deveSepararCachePorContaEManterCacheParaMesmaConta() {
        String enterpriseToken = tokenQaEnterprise();
        String proToken = tokenQaPro();
        String uniqueUrl = "http://juice-shop:3000/?scan12=" + System.nanoTime();

        given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .queryParam("url", uniqueUrl)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(uniqueUrl));

        given()
                .header("Authorization", "Bearer " + proToken)
                .queryParam("url", uniqueUrl)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(uniqueUrl));

        List<String> urlsHistoricoPro = given()
                .header("Authorization", "Bearer " + proToken)
                .when()
                .get("/history/juice-shop")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("url");

        assertEquals(
                1,
                Collections.frequency(urlsHistoricoPro, uniqueUrl),
                "O histórico da conta PRO deveria conter exatamente 1 registro para a URL " + uniqueUrl
        );

        given()
                .header("Authorization", "Bearer " + proToken)
                .queryParam("url", uniqueUrl)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(uniqueUrl));

        List<String> urlsHistoricoProAposCache = given()
                .header("Authorization", "Bearer " + proToken)
                .when()
                .get("/history/juice-shop")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("url");

        assertEquals(
                1,
                Collections.frequency(urlsHistoricoProAposCache, uniqueUrl),
                "A segunda chamada da mesma conta PRO deveria bater no cache sem duplicar o histórico para " + uniqueUrl
        );
    }
}
