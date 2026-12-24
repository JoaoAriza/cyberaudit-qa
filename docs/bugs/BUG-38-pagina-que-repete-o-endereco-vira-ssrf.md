# BUG-38 — Página que só repete o endereço é acusada de SSRF crítico

Achado lateral em 2026-12-23, ao medir o SCAN-21.
**✅ Corrigido em 2026-12-23** (HANDOFF §12, Etapa W). Formato conforme `../template-bug.md`.

```markdown
## Resumo

O scan ativo põe endereços internos no parâmetro e procura na resposta um texto que prove que o
servidor foi buscar aquele endereço. Um desses textos, `computemetadata`, está no próprio endereço
enviado. Se a página repete o parâmetro, o scan acha o texto que ele mesmo mandou e acusa SSRF.

## Severidade

P2. É um falso achado CRITICAL no laudo, e um achado crítico sobe o risco. Repetir a URL é comum:
`canonical`, `og:url`, campo escondido de login com `?next=`. Só acontece em scan ativo, com um dos
24 parâmetros que o módulo testa na URL.

## Ambiente

- Commit/versão testada: Backend `d7f4468`
- Ambiente: docker-compose de teste, backend 18081, stub temporário no WireMock. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada com scan.

## Passos para reproduzir

1. No WireMock, um stub `GET /tmp-repete` no host `spa-mock`, 200 HTML, com
   `<link rel="canonical" href="http://spa-mock:8080{{request.url}}">`.
2. Scan ativo de `http://spa-mock:8080/tmp-repete?url=b`, qa-enterprise.

## Resultado esperado

`ssrfFindings` vazio: a página não buscou endereço nenhum.

## Resultado obtido

Um achado CRITICAL, e `SSRF` em `score.issues`:
- `indicator`: `GCP_METADATA`
- `payload`: `http://metadata.google.internal/computeMetadata/v1/`
- `evidence`: `nternal%2FcomputeMetadata%2Fv1%2F"></head>…`, que é o endereço enviado pelo scan

## Caso de teste relacionado

Nenhum ainda. O controle do SCAN-21 não repete o parâmetro e não percebe. Sugestão: SCAN-26 (Postman), com o contrato
no `HANDOFF.md`, Etapa W.

## Causa raiz

`SsrfService.GCP_STRONG` tem `computemetadata`, que confirma sozinho. As duas cargas de GCP levam
`computeMetadata/v1/` no caminho.

## Correção

`SsrfService` tira do corpo da resposta o endereço que ele enviou, e só depois procura os textos. O endereço é
reconhecido puro, codificado na URL (uma ou mais vezes), em entidade HTML, em JSON e em JavaScript, com ou sem a barra
final. Vale para todas as cargas: antes, o `meta-data` da carga da AWS também contava como um dos dois textos fracos.

Só sai o endereço completo. O caminho sozinho continua valendo, porque a página de recusa do servidor de metadados do
GCP cita `/computeMetadata/v1/`, e isso é prova de SSRF de verdade.

## Teste de regressão

- Backend, `SsrfEnderecoRepetidoTest`, 16 testes: 12 formas de repetir a URL, uma com texto fraco ao lado e 3 SSRF de
  verdade que têm de continuar. No código antigo, 13 vermelhos e os 3 de verdade verdes.
- Suíte do Backend: 1108 → 1124, verde.
- Ao vivo, com a qa-enterprise, na imagem de antes e na corrigida:

  | Página | Antes | Depois |
  |---|---|---|
  | Repete a URL no `canonical` | SSRF CRITICAL, nota 49, HIGH | nenhum, nota 64, MEDIUM |
  | Repete a URL num campo escondido | SSRF CRITICAL | nenhum |
  | Recusa do servidor de metadados do GCP | SSRF CRITICAL | SSRF CRITICAL |
  | `furado-mock` (SCAN-21) | SSRF CRITICAL | SSRF CRITICAL |
  | `spa-mock` (SCAN-21) | nenhum | nenhum |
- Suítes do dono com a imagem corrigida: Postman 18 requests e 49 asserções, sem falha; RestAssured 105 / 0 / 0.
```
