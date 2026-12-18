# BUG-23 — Sonda que não responde a tempo é lida como "não encontrado", e o módulo sai OK

Achado lateral em 2026-11-26, na conferência ao vivo do SCAN-02 (caso novo da fila, ficha
28), com mapeamentos temporários do WireMock. **✅ Corrigido em 2026-12-18** (HANDOFF §12,
Etapa P). Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando o `security.txt` ou o `robots.txt` do alvo demora mais que o timeout da sonda, o
scan conclui que o arquivo não existe:
- `security.txt` que existe, com `Contact`, sai "security.txt ausente: -1" e
  `SECURITY_TXT_MISSING` (LOW);
- `robots.txt` com caminho sensível no `Disallow` sai sem `SENSITIVE_ROBOTS_PATHS`.

Nos dois, o `moduleStatus` do módulo continua `OK`, e o aviso "Resultado parcial" não cita
o módulo. O laudo afirma um fato ("ausente", "nada sensível") sobre um arquivo que o scan
não conseguiu ler.

É o mesmo padrão do BUG-16, que corrigiu isso para o CT e o CVE (serviço de fora sem
resposta → `ERROR`). O `security.txt` e o `robots.txt` ficaram com a regra antiga.

## Severidade

P2. O erro no `security.txt` custa 1 ponto e mostra um achado LOW falso. O do `robots.txt`
é falso negativo: o achado some, e o módulo diz que verificou. Nos dois, o cliente lê como
verificado o que não foi.

## Ambiente

- Commit/versão testada: Backend `11fd610`
- Ambiente: docker-compose de teste, backend 8081, alvos `limpo-mock` e `pesos-mock`
  (WireMock local). Nunca produção.
- Ferramenta que encontrou: conferência ao vivo, com mapeamento temporário do WireMock
  (`POST /__admin/mappings`, desfeito com `POST /__admin/mappings/reset`).

## Passos para reproduzir

security.txt:
1. Mapeamento temporário: `GET /.well-known/security.txt` no Host `limpo-mock`, `200`,
   corpo `Contact: mailto:security@limpo-mock.test`, `fixedDelayMilliseconds` 7000
   (o timeout da sonda é 5 s).
2. `GET /scan?url=http://limpo-mock:8080/&active=false`, qa-enterprise, pt-BR.

robots.txt:
1. Mapeamento temporário: `GET /robots.txt` no Host `pesos-mock`, `200`, corpo
   `User-agent: *` / `Disallow: /admin/`, `fixedDelayMilliseconds` 10000 (o timeout é 8 s).
2. `GET /scan?url=http://pesos-mock:8080/&active=false`, qa-enterprise, pt-BR.

## Resultado esperado

O módulo que não conseguiu ler o arquivo sai `ERROR` (ou `TIMEOUT`), entra no aviso de
resultado parcial e não gera achado nem desconto sobre o arquivo. É o que o BUG-16
decidiu para o CT e o CVE.

## Resultado obtido

- security.txt: `securityTxtPresent` false, `SECURITY_TXT_MISSING` LOW, nota
  "security.txt ausente: -1" (64 em vez de 65), `moduleStatus.SECURITY_TXT` = `OK`.
  Sem o atraso, o mesmo alvo dá `securityTxtPresent` true e 65.
- robots.txt: sem `SENSITIVE_ROBOTS_PATHS` (50 em vez de 48), `moduleStatus.ROBOTS` =
  `OK`. Sem o atraso: `SENSITIVE_ROBOTS_PATHS` LOW, "Paths sensíveis em robots.txt: -2".

## Caso de teste relacionado

SCAN-02 (alvo com atraso forçado). A ficha 28 cobre o atraso na raiz, que já sai `ERROR`.
O atraso no `security.txt` e no `robots.txt` virou um caso próprio, o SCAN-17 (ficha 34).

## Causa raiz

- `SecurityTxtService.probe` pega qualquer exceção e devolve
  `SecurityTxtResult(false, null, null)`, a mesma resposta de um 404.
- `RobotsTxtService.fetchRobots` pega qualquer exceção e devolve `null`, que o `check`
  transforma em `RobotsTxtResult.ausente()`.
- No `ScanOrchestrator`, os dois usam `moduleState(future)`, que diz `OK` para todo
  future terminado. O `moduleStateVerificado` do BUG-16 só foi aplicado ao CT e ao CVE.

Havia uma terceira cópia no próprio `RobotsTxtService`, achada antes do fix. Depois de ler o
`robots.txt`, o serviço sonda cada caminho sensível do `Disallow` (limite de 6 s). O caminho
que não respondia contava como "não existe". Medido: `robots.txt` rápido com `/admin/` lento
→ 37 em vez de 35, sem o achado e com o módulo `OK`.

Fora destes dois módulos, outras sondas têm o mesmo padrão. Viraram o BUG-25 (aberto).

## Correção

Decisão do dono (2026-11-26): corrigir depois da fila das fichas, antes do Playwright. O fix
de 2026-12-18 segue a proposta registrada aqui, o padrão do BUG-16.

Backend:
- `SecurityTxtService.check` devolve `null` quando o arquivo não foi achado e pelo menos um
  dos dois endereços (`/.well-known/security.txt` e `/security.txt`) não respondeu. "Ausente"
  só sai com as duas respostas na mão. Achado em um deles vale, mesmo com o outro mudo.
- `RobotsTxtService.check` devolve `null` quando o `robots.txt` não respondeu, ou quando
  nenhum caminho foi confirmado e alguma sonda ficou sem resposta. Com um caminho confirmado e
  outro sem resposta, o confirmado fica no laudo, e o resultado sai marcado como incompleto
  (campo `completo`).
- `ScanOrchestrator`: os dois módulos passam a usar `moduleStateVerificado`. Sem resposta, saem
  `ERROR` e entram no aviso de resultado parcial. O laudo, a nota e a conformidade já tratavam
  `null` como "não verificado".

Frontend: o card de um arquivo não verificado dizia "a consulta DNS não foi concluída", mas os
dois arquivos são lidos por HTTP. Ganhou texto próprio, em português e em inglês.

O que não mudou: 404, 500 e qualquer outra resposta que chega continuam valendo como "ausente".

## Teste de regressão

- Backend, 14 testes novos:
  - `SondaSemRespostaTest` (10): as duas sondas contra um servidor local que derruba a conexão,
    com controles (404 continua "ausente"; arquivo achado no segundo endereço vale; robots
    completo continua igual). Um deles espera o limite real das sondas (8 s).
  - `SondaSemRespostaIntegrationTest` (4): o scan inteiro, com os módulos que saem para a
    internet trocados por mocks. Confere estado, aviso parcial, achado, nota e conformidade.
  - Contra o comportamento antigo: 9 vermelhos, e os 5 controles verdes. Com as sondas
    corrigidas e só a ligação do estado antiga: 3 vermelhos, os do scan inteiro.
  - Suíte do Backend: 987 → 1001, verde. Vitest do Frontend: 53, verde.
- Ao vivo (18081, qa-enterprise, pt-BR, mapeamentos temporários):

  | Alvo e atraso | Antes | Depois |
  |---|---|---|
  | `limpo-mock`, `security.txt` em 7 s | 64; `OK`; `SECURITY_TXT_MISSING`; "security.txt ausente: -1" | 65; `ERROR`; `securityTxtPresent` null; no aviso parcial |
  | `pesos-mock`, `robots.txt` em 10 s | 50; `OK`; `robotsTxtPresent` false | 50; `ERROR`; `robotsTxtPresent` null; no aviso parcial |
  | `textos-mock`, `/admin/` do `Disallow` em 8 s | 37; `OK`; nenhum caminho | 37; `ERROR`; `robotsTxtPresent` null; no aviso parcial |
  | `eco-mock`, `/admin/` confirmado e `/backup/` em 8 s | 30; `OK`; `["/admin/"]` | 30; `ERROR`; `["/admin/"]`; no aviso parcial |
  | Controle: os três primeiros sem atraso | 65 / 48 / 35 | 65 / 48 / 35, com os dois módulos `OK` |

  No `robots.txt` a nota não muda: o scan continua sem saber se há caminho sensível. O que muda
  é que o laudo diz isso, em vez de dizer que conferiu.
- Na tela (8090, qa-pro): os cards Security.txt e robots.txt saem "NÃO VERIFICADO", com "o site
  não respondeu a tempo", e o aviso parcial cita os dois.
- Suítes do dono contra o Backend corrigido: RestAssured 93 testes, 0 falhas, 0 pulados
  (em duas partes, em paralelo); Cypress 12 de 12.
- Caso de QA: **SCAN-17** (P2, ✅ 2026-12-18), ficha 34, com o stub novo `arquivo-lento-mock`.
```
