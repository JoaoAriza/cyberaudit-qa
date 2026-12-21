# BUG-27 — Path traversal e SSRF críticos não sobem o risco do laudo

Achado lateral em 2026-12-18, no levantamento dos módulos do scan sem teste de QA. **✅ Corrigido em 2026-12-20** (Etapa S).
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

## Causa raiz

No `ScoreService`, os blocos de path traversal, SSRF, host header, source map e CRLF descontavam pontos e
escreviam em `notes`, mas não chamavam `issues.add(...)`. O piso de risco usa só a lista `issues`.

Quem lê só `score.issues` também não via essas falhas: os dois e-mails do scan, o PDF executivo e a página
pública de status.

## Correção

O dono escolheu incluir os cinco tipos (2026-12-20).
- `ScoreService`: cada achado entra em `score.issues` com a severidade do módulo. A nota não muda.
  - Ids novos: `PATH_TRAVERSAL`, `SSRF`, `HOST_HEADER`, `CRLF`, `SOURCE_MAP_HEADER`, `SOURCE_MAP_FILE`,
    `ACTUATOR` e `DEBUG_ENDPOINT`. Título, impacto e recomendação em português e inglês.
  - Host refletido só no corpo é informativo (LOW, sem desconto) e continua fora da lista.
  - `/.env`, `/actuator/env` e `/phpinfo.php` são testados por dois módulos. O endereço que já está na lista
    como arquivo sensível não entra de novo, a não ser que o source map o julgue mais grave.
- `EmailService`: os e-mails mostram cinco achados e pegavam os cinco primeiros da lista. Um crítico no fim
  dela não aparecia. Agora os mais graves vêm primeiro.

O subdomain takeover ficou de fora de propósito: ele não desconta nada, então incluí-lo mudaria a nota.
Virou o BUG-31.

## Teste de regressão

- Backend, `AchadosNaListaTest`, 12 testes. No código antigo, 9 falham; os 3 que passam são controles. Só com
  o conserto do `ScoreService`, o teste do e-mail continua vermelho.
- Suíte do Backend: 1053 → 1065, verde.
- Ao vivo, na 18081, uma falha por alvo limpo:

  | Falha | Nota (antes = depois) | Risco antes | Risco depois | Na lista agora |
  |---|---|---|---|---|
  | nenhuma (dois controles) | 64 | MEDIUM | MEDIUM | — |
  | JWT `alg:none` (já funcionava) | 49 | HIGH | HIGH | `JWT_CRITICAL` |
  | Path traversal | 49 | MEDIUM | **HIGH** | `PATH_TRAVERSAL` |
  | SSRF | 49 | MEDIUM | **HIGH** | `SSRF` |
  | Host header no `Location` | 54 | MEDIUM | MEDIUM | `HOST_HEADER` |
  | Source map | 56 | MEDIUM | MEDIUM | `SOURCE_MAP_FILE` |
  | CRLF | 52 | MEDIUM | MEDIUM | `CRLF` |
  | Host header só no corpo | 64 | MEDIUM | MEDIUM | — |
  | `/.env` (dois módulos) | 30 | HIGH | HIGH | só `SENSITIVE_FILE_EXPOSED` |

- Na tela (8090), com a qa-enterprise: o path traversal aparece em Issues como CRITICAL.
- Suítes do dono com a imagem nova: RestAssured 94 / 0 / 0, Cypress 12 de 12.
- Caso de QA: **SCORE-02** (Postman), ✅ 2026-12-21, ficha 36 em `../fichas-da-fila.md`. Contrato no `HANDOFF.md`, Etapa S.
```
