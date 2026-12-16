# BUG-24 — Mensagem de falha da busca sai em português no laudo em inglês

Achado lateral em 2026-12-16, na conferência ao vivo do SCAN-02 (ficha 28). **🔲 Aberto.**
Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando o scan não consegue ler a página do alvo, o laudo traz o motivo em `headers.error`.
Esse texto está fixo em português no código: quem pede o laudo em inglês recebe
"Erro ao conectar: o servidor aceitou a conexão, mas não respondeu a tempo" no meio de um
laudo em inglês.

No mesmo card da tela há um segundo defeito, que vale nos dois idiomas: a falha aparece
como se fosse um header chamado "error", com o selo `WEAK` e o convite "click to see how to
fix". O clique não mostra correção nenhuma, só a mensagem.

## Severidade

P3. É texto errado diante do cliente. A nota, os achados e o status do módulo estão certos.

## Ambiente

- Commit/versão testada: Backend `11fd610`, Frontend `a88d471`
- Ambiente: docker-compose de teste, backend 18081, tela 8090, alvo `lento-mock` (WireMock
  local). Nunca produção.
- Ferramenta que encontrou: conferência ao vivo da API; tela conferida com um spec
  temporário do Cypress, fora do repo.

## Passos para reproduzir

API:
1. `GET /scan?url=http://lento-mock:8080/&active=false`, qa-pro, `Accept-Language: en`
   (leva uns 54 s).
2. Ler `headers.error`.

Tela:
1. Entrar com a conta qa-pro, trocar o idioma para EN e escanear `http://lento-mock:8080/`.
2. Abrir o módulo "Security Headers" e clicar no card "error".

Relatórios, com `Accept-Language: en`:
1. `GET /scan/report?url=http://lento-mock:8080/&active=false` (texto, qa-pro).
2. `GET /scan/report/pdf?url=http://lento-mock:8080/&active=false` (PDF, qa-enterprise: no
   PRO o PDF só vale para domínio verificado).

## Resultado esperado

O motivo da falha no idioma de quem pediu o laudo, como os outros textos. Na tela, a falha
aparece como "não foi possível verificar", e não como um header fraco.

## Resultado obtido

Com `Accept-Language: en`:

| Onde | O que sai |
|---|---|
| `headers.error` do JSON | `Erro ao conectar: o servidor aceitou a conexão, mas não respondeu a tempo` |
| Relatório em texto, "Security Headers" | linha `error` com a mesma frase |
| PDF, "SECURITY HEADERS" | linha `ERROR` com a mesma frase |
| Tela, card fechado | `error` / `error` / `⚠ WEAK` / `click to see how to fix` |
| Tela, card aberto | `Value:` e a mesma frase em português |

Foi o único texto em português no JSON desse laudo. A nota do score, por exemplo, sai "Security
headers not verified (failed to fetch the page): -35". O visitante não vê o card: para ele
o módulo fica bloqueado.

## Caso de teste relacionado

SCAN-02 (ficha 28). O caso manda `Accept-Language: pt-BR` e afirma a frase em português, que
continua certa depois do fix. O laudo em inglês não tem caso na matriz.

## Causa raiz (preencher após investigar)

Leitura do código, ainda sem fix:
- `HttpFetchService.fetchHeaders` monta `"Erro ao conectar: " + motivo(e)`, e o método
  estático `motivo` devolve seis frases fixas em português (DNS, conexão que não abriu, sem
  rota, recusada, sem resposta a tempo, TLS). Nenhuma passa pelo `MessageCatalog`, de onde
  vêm os outros textos do laudo. O prefixo é de 2026-02; os motivos entraram no fix do
  BUG-16 (`efb73db`).
- O `ScanOrchestrator` põe a frase no mapa de headers com a chave `error`. No Frontend, o
  `HeaderCardsPanel` trata toda chave do mapa como header e marca como `WEAK` o valor que
  não começa com `OK` nem com `MISSING`.

## Correção

Pendente, e o dono ainda não decidiu quando. Pontos para a hora do fix:
- Backend: levar o prefixo e as seis frases para os dois arquivos de mensagens. O
  `HttpFetchSemConexaoTest` afirma as frases em português e muda junto.
- Quando o motivo não é um dos seis, sai a mensagem crua do Java, em inglês. Decidir se
  fica assim.
- "Erro ao conectar" também não descreve este caso: a conexão abriu, e o que faltou foi a
  resposta.
- Frontend: dar um card próprio para a chave `error`, sem selo `WEAK` e sem o convite para
  corrigir.

Fora deste bug, só observado: a recusa do PDF por plano (403 do `PlanLimitService`) também
respondeu em português com `Accept-Language: en`. Não investiguei as outras mensagens de
erro da API.

## Teste de regressão

Pendente.
```
