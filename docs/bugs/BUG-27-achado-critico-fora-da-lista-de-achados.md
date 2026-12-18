# BUG-27 — Path traversal e SSRF críticos não sobem o risco do laudo

Achado lateral em 2026-12-18, no levantamento dos módulos do scan sem teste de QA. **🔲 Aberto.**
Formato conforme `../template-bug.md`.

```markdown
## Resumo

Um achado CRITICAL deveria garantir risco HIGH no laudo (é o contrato do SCORE-01). Path traversal
e SSRF saem com severidade CRITICAL e tiram 15 pontos, mas não entram em `score.issues`. O piso de
risco só olha essa lista, então o laudo fica em MEDIUM.

## Severidade

P2. Duas das falhas mais graves que o scan procura saem com o risco errado. A nota e o card do
módulo estão certos.

## Ambiente

- Commit/versão testada: Backend `643b112`
- Ambiente: docker-compose de teste, backend 18081, alvo do WireMock local. Nunca produção.
- Ferramenta que encontrou: conferência ao vivo, com mapeamentos temporários do WireMock, apagados
  no fim

## Passos para reproduzir

1. Mapeamento temporário no Host `limpo-mock`: `GET /` com `file` contendo `passwd` devolve 200,
   `text/plain`, `root:x:0:0:root:/root:/bin/bash`. Um segundo, com `urlPath` `/`, devolve a página
   limpa para qualquer outra query (o mapeamento atual do `limpo-mock` só casa `/` sem query).
2. `GET /scan?url=http://limpo-mock:8080/?file=a&active=true` (com a `url` codificada),
   qa-enterprise, pt-BR.
3. Ler `pathTraversal`, `score.score`, `score.riskLevel` e `score.issues`.
4. Controle: `http://critico-mock:8080/`, que tem um JWT `alg:none`, também CRITICAL.

## Resultado esperado

`score.riskLevel` = `HIGH`, e o achado em `score.issues`, como acontece com o JWT.

## Resultado obtido

| Falha, sozinha no alvo limpo | Severidade | Nota | `riskLevel` | Em `score.issues` |
|---|---|---|---|---|
| nenhuma (controle) | — | 64 | MEDIUM | — |
| JWT `alg:none` | CRITICAL | 49 | **HIGH** | `JWT_CRITICAL` |
| Path traversal | CRITICAL | 49 | **MEDIUM** | não |
| SSRF | CRITICAL | 49 | **MEDIUM** | não |

## Caso de teste relacionado

O SCORE-01 cobre o piso só com o JWT. Caso novo sugerido: SCORE-02.

## Causa raiz (preencher após investigar)

Leitura do código, ainda sem fix. No `ScoreService`, os blocos de path traversal, SSRF, host header,
source map e CRLF descontam pontos e escrevem em `notes`, mas não chamam `issues.add(...)`. O piso,
no fim do método, usa `issues.stream().anyMatch(... "CRITICAL" ...)`.

Pelo código, quem lê só `score.issues` também deixa essas falhas de fora: o e-mail do scan agendado,
o aviso de piora, o PDF executivo e a página pública de status. Não reproduzi essa parte. O subdomain
takeover não aparece no `ScoreService`: não desconta nada nem entra na lista. Conferir se é decisão.

## Correção

Pendente.

## Teste de regressão

Pendente.
```
