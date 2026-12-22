package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

public class ErroDoPedidoTest extends TestConfig {

    private static final String SCHEDULED_SCAN_INEXISTENTE = "00000000-0000-0000-0000-000000000000";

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
    @DisplayName("API-01 #1: DELETE de agendamento inexistente retorna 404")
    void deveRetornar404AoDeletarAgendamentoInexistente() {
        given()
                .header("Authorization", "Bearer " + tokenQaPro())
                .header("Accept-Language", "pt-BR")
                .when()
                .delete("/scheduled-scans/" + SCHEDULED_SCAN_INEXISTENTE)
                .then()
                .statusCode(404)
                .body("message", equalTo("Agendamento não encontrado."));
    }

    @Test
    @DisplayName("API-01 #2: POST /domains com JSON quebrado retorna 400")
    void deveRetornar400ParaJsonQuebradoEmDomains() {
        given()
                .header("Authorization", "Bearer " + tokenQaPro())
                .header("Accept-Language", "pt-BR")
                .contentType(ContentType.JSON)
                .body("{\"host\": ")
                .when()
                .post("/domains")
                .then()
                .statusCode(400)
                .body("message", equalTo("Pedido inválido. Confira os dados enviados."));
    }

    @Test
    @DisplayName("API-01 #3: PUT /domains sem corpo retorna 405 com Allow contendo GET e POST")
    void deveRetornar405ComAllowParaPutEmDomains() {
        given()
                .header("Authorization", "Bearer " + tokenQaPro())
                .header("Accept-Language", "pt-BR")
                .when()
                .put("/domains")
                .then()
                .statusCode(405)
                .header("Allow", containsString("GET"))
                .header("Allow", containsString("POST"))
                .body("message", equalTo("Método não permitido neste endereço."));
    }

    @Test
    @DisplayName("API-01 #4: POST /domains com text/plain retorna 415")
    void deveRetornar415ParaContenTypeNaoSuportadoEmDomains() {
        given()
                .header("Authorization", "Bearer " + tokenQaPro())
                .header("Accept-Language", "pt-br")
                .contentType(ContentType.TEXT)
                .body("payload-invalido-sem-host")
                .when()
                .post("/domains")
                .then()
                .statusCode(415)
                .body("message", equalTo("Formato não suportado. Envie e aceite application/json."));
    }

    @Test
    @DisplayName("API-01 #5: Controle GET /auth/me com sessão qa-pro retorna 200")
    void deveConfirmarSessaoVallidaNoAuthMe() {
        String emailPro = get("emailPro");

        given()
                .header("Authorization", "Bearer " + tokenQaPro())
                .header("Accept-Language", "pt-BR")
                .when()
                .get("/auth/me")
                .then()
                .statusCode(200)
                .body("email", equalTo(emailPro));
    }

    @Test
    @DisplayName("API-01 #6: Controle DELETE /scheduled-scans sem token retorna 401")
    void deveRetornar401SemTokenAoDeletarAgendamento() {
        given()
                .header("Accept-Language", "pt-BR")
                .when()
                .delete("/scheduled-scans/" + SCHEDULED_SCAN_INEXISTENTE)
                .then()
                .statusCode(401)
                .body("error", equalTo("Autenticação necessária."));
    }
}
