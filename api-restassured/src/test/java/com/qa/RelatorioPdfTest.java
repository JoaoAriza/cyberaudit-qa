package com.qa;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.restassured.response.Response;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

public class RelatorioPdfTest extends TestConfig{

    private String tokenQaEnterprise() {
        byte [] chave = get("jwt.secret").getBytes(StandardCharsets.UTF_8);

        return Jwts.builder()
                .subject(get("emailEnterprise"))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis()
                + 3600000))
                .id(UUID.randomUUID().toString())
                .signWith(Keys.hmacShaKeyFor(chave))
                .compact();
    }

    private Response baixarPdfEnterprise(String enterpriseToken) {
        return baixarPdfEnterprise(enterpriseToken, "http://limpo-mock:8080/", null);
    }

    private Response baixarPdfEnterprise(String enterpriseToken, String url, Boolean active) {
        var req = given()
                .header("Authorization", "Bearer " + enterpriseToken)
                .header("Accept-Language", "pt-BR")
                .queryParam("url", url);

        if (active != null) {
            req.queryParam("active", active);
        }

        return req
                .when()
                .get("/scan/report/pdf")
                .then()
                .extract()
                .response();
    }

    private byte[] baixarPdfEnterpriseBytes(String url, boolean active) {
        Response resposta = baixarPdfEnterprise(tokenQaEnterprise(), url, active);
        assertPdfValido(resposta, "REP-04 (" + url + ", active=" + active + ")");
        return resposta.asByteArray();
    }

    private void assertPdfValido (Response resposta, String contexto) {
        assertEquals(
                200,
                resposta.statusCode(),
                contexto + " - esperado HTTP 200, mas veio " + resposta.statusCode()
                                + ". Corpo: " + resposta.asString()
        );
        assertTrue(
                resposta.contentType() != null && resposta.contentType().contains("application/pdf"),
                contexto + " - esperado Content-Type application/pdf, mas veio: " + resposta.contentType()
        );
    }

    private String extrairTextoNormalizado(byte[] pdfBytes) {
        try (PDDocument doc = PDDocument.load(pdfBytes)){
            String bruto = new PDFTextStripper().getText(doc);
            return bruto.replaceAll("\\s+", " ").trim();
        } catch (IOException e) {
            throw new AssertionError("Falha ao ler texto do PDF", e);
        }
    }

    @Test
    @DisplayName("REP-01: Usuário Enterprise/Pro com permissão deve baixar um PDF válido contendo os achados do scan")
    void testDownloadRelatorioPdf() {
        String token = tokenQaEnterprise();

        byte[] pdfBytes = given()
                .header("Authorization", "Bearer " + token)
                .queryParam("url", "http://wiremock:8080/health")
                .queryParam("active", "false")
                .when()
                .get("/scan/report/pdf")
                .then()
                .statusCode(200)
                .contentType("application/pdf")
                .extract()
                .asByteArray();

        assertTrue(pdfBytes.length > 4, "O arquivo retornado está vazio");
        String magicBytes = new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII);
        assertEquals("%PDF", magicBytes, "O arquivo retornado não é um PDF válido");

        try (PDDocument document = PDDocument.load(pdfBytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            assertTrue(text.contains("wiremock:8080/health"), "O PDF não contém o alvo esperado");
            assertTrue(
                    text.contains("SCORE") || text.contains("Strict-Transport-Security") || text.contains("Security"),
                    "O PDF não contem os achados esperados do laudo."
            );
        } catch (Exception e) {
            throw new RuntimeException("Erro ao processar e extrair texto do PDF via PDFBox", e);
        }
    }

    @Test
    @DisplayName("REP-02: O resultado do scan deve conter o mapeamento de compliance da LGPD e ISO 27001 com status coerentes")
    void testMapeamentoComplianceScan() {
        String token = tokenQaEnterprise();

        given()
                .header("Authorization", "Bearer " + token)
                .queryParam("url", "http://wiremock:8080/health")
                .queryParam("active", "false")
                .when()
                .get("/scan")
                .then()
                .statusCode(200)
                .body("compliance", notNullValue())
                .body("compliance.lgpdItems.size()", greaterThan(0))
                .body("compliance.isoItems.size()", greaterThan(0))
                .body("compliance.lgpdItems.find { it.reference == 'Art. 46' }.status", equalTo("FAIL"))
                .body("compliance.isoItems.find { it.reference == 'A.8.24' }.status", equalTo("FAIL"));
    }

    @Test
    @DisplayName("REP-03 #1: Controle - um download de PDF retorna 200 e application/pdf")
    void deveBaixarUmPdfComSucesso() {
        String enterpriseToken = tokenQaEnterprise();

        Response resposta = baixarPdfEnterprise(enterpriseToken);
        assertPdfValido(resposta, "Controle (1 download)");
    }

    @Test
    @DisplayName("REP-03 #2: Cinco pares simultâneos de PDF retornam 200 e application/pdf em todas as 10 respostas")
    void deveSuportarCincoParesSimultaneosDePdf() throws Exception {
        String enterpriseToken = tokenQaEnterprise();
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            for (int rodada = 1; rodada <= 5; rodada++) {
                List<Callable<Response>> tarefas = List.of(
                        () -> baixarPdfEnterprise(enterpriseToken),
                        () -> baixarPdfEnterprise(enterpriseToken)
                );

                List<Future<Response>> futuros = executor.invokeAll(tarefas);

                for (int i = 0; i < futuros.size(); i++) {
                    Response resposta = futuros.get(i).get();
                    assertPdfValido(resposta, "Rodada " + rodada + " / requisição " + (i + 1));
                }
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("REP-04 (furado-mock) - PDF inclui HOST HEADER INJECTION e reflexão em Location")
    void rep04_pdfComHostHeaderInjection_furadoMock() {
        byte [] pdf = baixarPdfEnterpriseBytes("http://furado-mock:8080/", false);
        String texto = extrairTextoNormalizado(pdf);

        assertAll(
                () -> assertTrue(texto.contains("HOST HEADER INJECTION"), texto),
                () -> assertTrue(
                        texto.contains("X-Forwarded-Host -> reflected in LOCATION"),
                        texto
                )
        );
    }

    @Test
    @DisplayName("REP-04 (traversal-mock) - PDF inclui PATH TRAVERSAL / LFI e param file -> /etc/passwd")
    void rep04_pdfComPathTraversal_traversalMock() {
        byte[] pdf = baixarPdfEnterpriseBytes("http://traversal-mock:8080/?file=a", true);
        String texto = extrairTextoNormalizado(pdf);

        assertAll(
                () -> assertTrue(texto.contains("PATH TRAVERSAL / LFI"), texto),
                () -> assertTrue(texto.contains("param: file -> /etc/passwd"), texto)
        );
    }

    @Test
    @DisplayName("REP-04 (limpo-mock) - PDF mantém URL e omite títulos de Host Header e Path Traversal")
    void rep04_pdfSemAchados_limpoMock() {
        byte[] pdf = baixarPdfEnterpriseBytes("http://limpo-mock:8080/", false);
        String texto = extrairTextoNormalizado(pdf);

        assertAll(
                () -> assertTrue(texto.contains("http://limpo-mock:8080/"), texto),
                () -> assertFalse(texto.contains("HOST HEADER INJECTION"), texto),
                () -> assertFalse(texto.contains("PATH TRAVERSAL / LFI"), texto)
        );
    }
}
