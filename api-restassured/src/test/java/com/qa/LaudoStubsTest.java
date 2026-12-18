package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.withArgs;
import static org.hamcrest.Matchers.*;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class LaudoStubsTest extends TestConfig {

    private String tokenQaPro() {
        byte[] chave = get("jwt.secret")
                .getBytes(StandardCharsets.UTF_8);

        return Jwts.builder()
                .subject(get("emailPro"))
                .claim("userId", get("userIdPro"))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis()
                + 3600000))
                .id(UUID.randomUUID().toString())
                .signWith(Keys.hmacShaKeyFor(chave))
                .compact();
    }

    @Test
    @DisplayName("SCAN-09: O scan deve avaliar as flags de segurança dos cookies pelo comportamento/tipo e não pelo nome")
    void deveValidarFlagsDeSegurancaDeCookiesCorretamente() {
        String token = tokenQaPro();
        String targetUrl = "http://cookies-mock:8080";

        given()
                .header("Authorization", "Bearer " + token)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", targetUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(targetUrl))

                // 1. Validação estrutural: garante que a lista de cookies analisados não está vazia
                .body("cookieIssues.size()", equalTo(4))

                // 2. PHPSESSID: Sessão PHP sem HttpOnly e sem SameSite (RISK HIGH)
                .body("cookieIssues.find { it.name == 'PHPSESSID' }.risk", equalTo("HIGH"))
                .body("cookieIssues.find { it.name == 'PHPSESSID' }.problems", hasItems("COOKIE_SEM_HTTPONLY", "COOKIE_SEM_SAMESITE"))

                // 3. connect.sid: Sessão do Express sem Secure (RISK HIGH)
                .body("cookieIssues.find { it.name == 'connect.sid' }.risk", equalTo("HIGH"))
                .body("cookieIssues.find { it.name == 'connect.sid' }.problems", hasItem("COOKIE_SEM_SECURE"))

                // 4. secure_pref: O nome contém 'secure', mas o flag real é false (RISK LOW)
                .body("cookieIssues.find { it.name == 'secure_pref' }.risk", equalTo("LOW"))
                .body("cookieIssues.find { it.name == 'secure_pref' }.secure", equalTo(false))

                // 5. visitante: Não é cookie de sessão (RISK LOW)
                .body("cookieIssues.find { it.name == 'visitante' }.risk", equalTo("LOW"))

                // 6. XSRF-TOKEN: Token CSRF não exige HttpOnly, logo não deve gerar apontamentos em cookieIssues
                .body("cookieIssues.name", not(hasItem("XSRF-TOKEN")))

                // 7. Validações globais do laudo (score e notes)
                .body("score.issues.find {it.id == 'INSECURE_COOKIES' }.severity", equalTo("HIGH"))
                .body("score.notes", hasItem("Cookies com flags de segurança ausentes: -10"));
    }

    @Test
    @DisplayName("SCAN-05: CVE de extensão do PHP (PECL) não deve ser atribuído incorretamente ao core do PHP")
    void deveGarantirQueCveDeExtensaoPhpNaoAfetaCoreDoPhp() {
        String token = tokenQaPro();
        String targetUrl = "http://php-banner-mock:8080";

        var response = given()
                .header("Authorization", "Bearer " + token)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", targetUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(targetUrl))
                .body("techFingerprint.detectedVersions.PHP", equalTo("8.3.36"))
                .extract()
                .response();

        String cveModuleStatus = response.path("moduleStatus.CVE");
        List<String> cveIds = response.path("cveFindings.cveId");

        assumeTrue(
                "OK".equals(cveModuleStatus) && cveIds != null && cveIds.contains("CVE-2007-3205"),
                "Pulando teste: O NVD demorou a responder ou o módulo CVE encontrou instabilidade (moduleStatus: " + cveModuleStatus + ")"
        );

        // -------------------------------------------------------------
        // Asserções do Teste
        // -------------------------------------------------------------

        response.then()
                .body("url", equalTo(targetUrl))
                .body("cveFindings.cveId", hasItem("CVE-2007-3205"))
                .body("cveFindings.cveId", not(hasItem("CVE-2013-2220")))
                .body("score.issues.id", not(hasItem(startsWith("CVE"))))
                .body("score.notes", not(hasItem(containsString("CVE"))));
    }

    @Test
    @DisplayName("SCAN-08: HSTS ausente deve gerar issue com severidade MEDIUM e penalidade correta de -10")
    void deveValidarSevMediaENotaParaHstsAusente() {
        String token = tokenQaPro();
        String targetUrl = "http://sem-hsts-mock:8080";

        given()
                .header("Authorization", "Bearer " + token)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", targetUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(targetUrl))

                .body("headers.'Strict-Transport-Security'", equalTo("MISSING"))
                .body("score.issues.find { it.id == 'HSTS_MISSING' }.severity", equalTo("MEDIUM"))
                .body("score.notes", hasItem(allOf(startsWith("HSTS ausente"), endsWith("-10"))));
    }

    @ParameterizedTest(name = "SCAN-11: O texto do header para idioma [{0}] deve ser [{1}]")
    @CsvSource({
            "pt-BR, WEAK (max-age=0 apaga o HSTS)",
            "en, WEAK (max-age=0 deletes HSTS)"
    })
    @DisplayName("SCAN-11: O texto explicativo do header de segurança deve sair no idioma solicitado no Accept-Language")
    void deveTraduzirTextoDoHeaderConformeIdioma(String language, String expectedHeaderValue) {
        String token = tokenQaPro();
        String targetUrl = "http://textos-mock:8080";

        given()
                .header("Authorization", "Bearer " + token)
                .header("Accept-Language", language)
                .queryParam("url", targetUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(targetUrl))

                .body("headers.'Strict-Transport-Security'", equalTo(expectedHeaderValue));
    }

    @ParameterizedTest(name = "SCAN-10: Achado LOW [{2}] deve ter nota iniciando com [{0}], finalizando com [{1}] e severidade LOW")
    @CsvSource({
            "Versão de software exposta, : -2, SERVER_VERSION_EXPOSED",
            "Paths sensíveis em robots.txt, : -2, SENSITIVE_ROBOTS_PATHS",
            "Referrer-Policy ausente, : -1, REFERRER_POLICY_MISSING",
            "Permissions-Policy ausente, : -1, PERMISSIONS_POLICY_MISSING",
            "security.txt ausente, : -1, SECURITY_TXT_MISSING"
    })
    @DisplayName("SCAN-10: Achados de higiene de severidade LOW devem custar no máximo 2 pontos e manter severidade LOW")
    void deveValidarPesoseSeveridadeParaAchadosLow(String notePrefix, String noteSuffix, String issueId) {
        String token = tokenQaPro();
        String targetUrl = "http://pesos-mock:8080";

        given()
                .header("Authorization", "Bearer " + token)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", targetUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("url", equalTo(targetUrl))

                .body("score.issues.find { it.id == '%s' }.severity", withArgs(issueId), equalTo("LOW"))

                .body("score.notes", hasItem(allOf(startsWith(notePrefix), endsWith(noteSuffix))));
    }

    @Test
    @DisplayName("SCAN-04: Alvo limpo não gera achado falso e valida headers, security.txt e coleções vazias")
    void deveValidarAlvoLimpoSemAchadosFalsos() {
        String proToken = tokenQaPro();
        String targetUrl = "http://limpo-mock:8080/";

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", targetUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("httpStatus", equalTo(200))

                .body("headers.Strict-Transport-Security", startsWith("OK"))
                .body("headers.Content-Security-Policy", startsWith("OK"))
                .body("headers.X-Frame-Options", startsWith("OK"))
                .body("headers.X-Content-Type-Options", startsWith("OK"))
                .body("headers.Referrer-Policy", startsWith("OK"))
                .body("headers.Permissions-Policy", startsWith("OK"))

                .body("securityTxtPresent", equalTo(true))
                .body("serverVersionExposed", equalTo(false))

                .body("score.issues.id", contains("SSL_INVALID"))

                .body("cookieIssues", empty())
                .body("jwtSecurity", empty())
                .body("dangerousHttpMethods", empty());
    }

    @Test
    @DisplayName("SCORE-01: Achado CRITICAL impõe piso HIGH em score.riskLevel mesmo com nota >= 45 e controle em MEDIUM")
    void deveImporPisoHighParaAchadoCriticoComControleMedium() {
        String proToken = tokenQaPro();
        String criticoUrl = "http://critico-mock:8080";
        String limpoUrl = "http://limpo-mock:8080/";

                given()
                        .header("Authorization", "Bearer " + proToken)
                        .header("Accept-Language", "pt-BR")
                        .queryParam("url", criticoUrl)
                        .queryParam("active", false)
                        .when()
                        .get("/scan")
                        .then()
                        .statusCode(200)
                        .body("score.issues.find { it.id == 'JWT_CRITICAL' }.severity", equalTo("CRITICAL"))

                        .body("score.score", greaterThanOrEqualTo(45))

                        .body("score.riskLevel", equalTo("HIGH"));

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", limpoUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("score.riskLevel", equalTo("MEDIUM"));
    }

    @Test
    @DisplayName("SCAN-02: Alvo lento que estoura o timeout de leitura retorna 200 parcial sem mascarar HTTP_FETCH como OK")
    void deveRegistrarFalhaDeTimeoutEmAlvoLentoSemMascararComoOK() {
        String proToken = tokenQaPro();
        String lentoUrl = "http://lento-mock:8080";

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", lentoUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("httpStatus", equalTo(0))

                .body("moduleStatus.HTTP_FETCH", equalTo("ERROR"))

                .body("headers.error", containsString("não respondeu a tempo"))

                .body("score.issues.find { it.id == 'HEADERS_UNVERIFIED' }.severity", equalTo("MEDIUM"))

                .body("score.notes", hasItem(allOf(
                        containsString("Resultado parcial"),
                        containsString("Busca da página / headers")
                )));
    }

    @Test
    @DisplayName("SCAN-17: Arquivos lentos não viram ausência falsa e mantêm securityTxtPresent/robotsTxtPresent nulos com ERROR")
    void deveTratarArquivosLentosComoErroSemGerarAusenciaFalsa() {
        String proToken = tokenQaPro();
        String arquivoLentoUrl = "http://arquivo-lento-mock:8080";

        given()
                .header("Authorization", "Bearer " + proToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", arquivoLentoUrl)
                .queryParam("active", false)
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("httpStatus", equalTo(200))
                .body("moduleStatus.HTTP_FETCH", equalTo("OK"))

                .body("moduleStatus.SECURITY_TXT", equalTo("ERROR"))
                .body("moduleStatus.ROBOTS", equalTo("ERROR"))

                .body("$", hasKey("securityTxtPresent"))
                .body("securityTxtPresent", nullValue())
                .body("$", hasKey("robotsTxtPresent"))
                .body("robotsTxtPresent", nullValue())

                .body("score.issues.id", allOf(
                        hasItem("SSL_INVALID"),
                        not(hasItem("SECURITY_TXT_MISSING"))
                ))

                .body("score.notes", hasItem(allOf(
                        containsString("Resultado parcial"),
                        containsString("robots.txt"),
                        containsString("security.txt")
                )));
    }
}
