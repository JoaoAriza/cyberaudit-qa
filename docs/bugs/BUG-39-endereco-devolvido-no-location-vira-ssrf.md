# BUG-39 — Endereço devolvido no redirecionamento é acusado de SSRF crítico

Achado lateral em 2026-12-23, no fix do BUG-38 (HANDOFF §12, Etapa W).
**✅ Corrigido em 2026-12-24** (HANDOFF §12, Etapa X). Formato conforme `../template-bug.md`.

```markdown
## Resumo

O módulo de SSRF acusa quando a resposta redireciona para um endereço interno. Mas o endereço interno
foi o próprio scan que mandou. Um site que manda o **visitante** para a URL recebida, ou que a guarda no
`next` do login, sai com SSRF CRITICAL. Nos dois casos o servidor não buscou nada.

## Severidade

P2, como o BUG-38: falso achado CRITICAL no laudo, que sobe o risco. Só em scan ativo, com um dos
parâmetros que o módulo testa, e quando o endereço volta sem codificar no `Location`.

## Ambiente

- Commit/versão testada: Backend `d7f4468`, igual com o fix do BUG-38
- Ambiente: docker-compose de teste, stubs temporários no WireMock. Nunca produção.
- Ferramenta que encontrou: scan, ao conferir o fix do BUG-38.

## Passos para reproduzir

1. No WireMock, host `spa-mock`, um caminho que responde 200 a `?url=b` e, quando `url` começa com `http`, 302 com:
   - A: `Location: <valor do url>`
   - B: `Location: /entrar?next=<valor do url>`
2. Scan ativo do caminho com `?url=b`, qa-enterprise.

## Resultado esperado

`ssrfFindings` vazio nos dois. O A é um open redirect (HIGH), que tem módulo próprio. O B não é falha.

## Resultado obtido

Nos dois, um achado CRITICAL com `indicator` `INTERNAL_REDIRECT`, e `SSRF` em `score.issues`. No A, o
módulo de open redirect não acusou: no scan ativo ele só testa a raiz do site, não o caminho pedido.

## Caso de teste relacionado

Nenhum ainda. Sugestão: SCAN-27 (Postman), com o contrato no `HANDOFF.md`, Etapa X.

## Causa raiz

`SsrfService.probeParam` procura um endereço interno em qualquer ponto do `Location`, sem descontar o
que ele mesmo enviou.

O open redirect real não aparecia por dois motivos:
- o `OpenRedirectService` só testava a raiz do site;
- o scan segue os redirecionamentos e entrega aos módulos o endereço de chegada. A página que redireciona é
  justamente a que tem a falha, e ela ficava para trás.

## Correção

Aprovada pelo dono em 2026-12-24, nas duas partes:
- **`SsrfService`:** no `Location`, só conta um endereço interno que o scan não mandou. O que voltou igual, com uma
  query a mais, em https ou só com o começo é o endereço enviado. Um caminho ou uma porta a mais não é: um
  `http://127.0.0.1/login` quando o scan mandou `http://127.0.0.1/` é o servidor interno respondendo.
- **`OpenRedirectService`:** além da raiz, testa a página pedida e a de chegada, com os parâmetros que já estão na
  URL. Troca um por vez e mantém os outros. São dois pedidos a mais por parâmetro.

Limite: numa página fora da raiz e sem parâmetro na URL, o módulo continua testando só a raiz.

## Teste de regressão

- Backend, 24 testes. No código antigo, 17 vermelhos; os 7 verdes são os que têm de continuar iguais.
  - `SsrfEnderecoNoLocationTest` (13): nove formas de devolver o endereço e quatro SSRF de verdade.
  - `OpenRedirectPaginaPedidaTest` (9): a página pedida, a de chegada, a raiz e o que não é achado.
  - `OpenRedirectPaginaPedidaIntegrationTest` (2): o scan inteiro, com open redirect no laudo e sem SSRF.
- Suíte do Backend: 1124 → 1148, verde.
- Ao vivo, com a qa-enterprise, na imagem de antes e na corrigida:

  | Página | Antes | Depois |
  |---|---|---|
  | A: manda o visitante para a URL recebida | SSRF CRITICAL, nota 49, HIGH | OPEN_REDIRECT HIGH, nota 44, HIGH |
  | A, pedida com `?url=/inicio` (já redireciona) | nenhum, nota 64, MEDIUM | OPEN_REDIRECT HIGH, nota 44, HIGH |
  | B: guarda no `next` do login | SSRF CRITICAL, nota 49, HIGH | nenhum, nota 64, MEDIUM |
  | Servidor interno responde com o `/login` dele | SSRF CRITICAL | SSRF CRITICAL |
  | `furado-mock` (SCAN-21) | SSRF CRITICAL | SSRF CRITICAL |
  | `furado-mock` com `?redirect=b` | OPEN_REDIRECT, um item | OPEN_REDIRECT, um item |
  | `spa-mock` (SCAN-21) | nenhum | nenhum |
- Suítes do dono com a imagem corrigida: Postman 20 requests e 55 asserções, sem falha; RestAssured 105 / 0 / 0.
```
