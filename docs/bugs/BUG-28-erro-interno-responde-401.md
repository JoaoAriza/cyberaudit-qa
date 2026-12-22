# BUG-28 — Erro do pedido ou do servidor responde 401 "Autenticação necessária" para quem está logado

Achado lateral em 2026-12-18, ao medir o contrato dos módulos sem teste de QA.
**✅ Corrigido em 2026-12-21** (HANDOFF §12, Etapa T).
Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando o Backend não trata um erro, a resposta que chega é 401 "Autenticação necessária", mesmo com
a sessão válida. Vale para id inexistente de agendamento, JSON quebrado e método errado. O Frontend
trata 401 como sessão expirada e apaga o token.

## Severidade

P2. A mensagem é falsa e esconde o erro de verdade, e a tela desloga o usuário. Se o banco cair por
alguns segundos, todo mundo que estiver usando perde a sessão.

## Ambiente

- Commit/versão testada: Backend `643b112`
- Ambiente: docker-compose de teste, backend 18081. Nunca produção.
- Ferramenta que encontrou: chamadas diretas à API

## Passos para reproduzir

1. Com a sessão da qa-pro: `DELETE /scheduled-scans/00000000-0000-0000-0000-000000000000`.
2. Controle: `GET /auth/me` com a mesma sessão.

## Resultado esperado

404 "Agendamento não encontrado", como `DELETE /domains/{id}` já faz. Nos outros casos, o 4xx certo.

## Resultado obtido

| Pedido (sessão válida) | Obtido | Esperado |
|---|---|---|
| `DELETE /scheduled-scans/{id inexistente}` | 401 | 404 |
| `PATCH /scheduled-scans/{id inexistente}/toggle` | 401 | 404 |
| `DELETE /domains/abc` (não é UUID) | 401 | 400 |
| `POST /domains` e `POST /billing/checkout/pix` com JSON quebrado | 401 | 400 |
| `POST /domains` com `Content-Type: text/plain` | 401 | 415 |
| `PUT /domains` (método que não existe) | 401 | 405 |
| `POST /admin/invite` com `role` inválido | 401 | 400 |
| `POST /auth/login` com JSON quebrado, sem sessão | 401 | 400 |
| `DELETE /domains/{id inexistente}` (controle) | 404 | 404 |
| `GET /auth/me` depois de todos (controle) | 200 | 200 |

Medido em 2026-12-21, na imagem `7afef37`. Também saíam 401, com sessão válida:

| Pedido | Esperado |
|---|---|
| `GET /admin/users` por quem não tem o papel (membro comum) | 403 |
| `GET /domains` com o banco parado | 500 |
| `POST /scheduled-scans` com frequência inválida ou hora 99 | 400 e 201 |
| `GET /admin/audit-logs` com `page=-1` ou `from=abc` | 400 |
| Rota que não existe | 404 |

Na tela (8090): com o agendamento já apagado em outra aba, clicar em "Remover" desloga o usuário e deixa a
página em branco.

## Caso de teste relacionado

Nenhum na matriz. Caso novo: API-01, em RestAssured (`../handoff-proxima-fase.md`).

## Causa raiz (preencher após investigar)

O erro sem tratador é despachado pelo servidor para `/error`. Essa rota caía no
`anyRequest().authenticated()` da configuração de segurança, e o despacho não carrega a sessão: saía 401.
O BUG-07 já registrava esse efeito. O Frontend trata 401 como sessão expirada (`api/client.ts`).

No agendamento, o `ScheduledScanService` lançava um `RuntimeException` para o id inexistente.

## Correção

O plano era tratar os erros um a um no `GlobalExceptionHandler`. A medição mostrou que isso não bastava:
o 403 por papel e a queda do banco acontecem num filtro, antes do controller, e nunca passam por lá.

- `ApiErrorController` (novo): responde o `/error` com o status verdadeiro, no formato `error` + `message`
  das outras respostas, em português e inglês. A mensagem depende só do status: o detalhe fica no log.
- `SecurityConfig`: libera só o despacho interno de erro. `GET /error` direto continua 401.
- `JwtAuthFilter`: token de conta apagada vale como token inválido. O 401 desse caso vinha do próprio defeito.
- `ScheduledScanService`: id inexistente dá 404 e frequência inválida dá 400. A hora fora de 0 a 23, que já
  era ajustada no campo gravado, agora é ajustada também no cálculo do próximo scan.
- Datas dos filtros (auditoria, histórico e PDF executivo) e página da auditoria: valor inválido dá 400.
- `GlobalExceptionHandler`: responde JSON mesmo a quem só aceita PDF. Antes, a recusa virava 406 e o
  motivo se perdia.

Efeito colateral esperado: em rota pública, sem sessão, método errado dá 405 e endereço que não existe dá
404. Em rota fechada, sem sessão, tudo continua com o mesmo 401.

## Teste de regressão

- Backend, `ErroNaoTratadoIntegrationTest`, 28 testes. No código antigo, 22 falham; os 6 que passam são os
  controles de 401. Sobe o servidor de verdade: o MockMvc não faz o despacho para `/error`, e com ele o bug
  não aparece.
- Suíte do Backend: 1065 → 1093, verde.
- Ao vivo, na 18081, os mesmos 39 pedidos: 27 fora do esperado antes, 2 depois. Os 2 são o BUG-33, que era
  outro defeito escondido atrás do 401.
- Banco parado, com sessão válida: 401 antes, 500 depois. Com o banco de volta, 200 com o mesmo token.
- Na tela (8090): remover e pausar o agendamento já apagado mostram o aviso de erro, e a sessão continua. O
  item velho fica na lista até recarregar.
- Suítes do dono com a imagem nova: RestAssured 94 / 0 / 0 (em duas partes, 60 + 34), Cypress 12 de 12, Postman 10 requests sem falha.
- Caso de QA: **API-01** (RestAssured), ✅ 2026-12-22, ficha 37 em `../fichas-da-fila.md`. Contrato no `HANDOFF.md`, Etapa T.
- Correção do teste em 2026-12-21: um dos 28 falhava às vezes. Ele simulava o `ScheduledScanService`, que tem uma
  tarefa agendada rodando em paralelo. Passou a simular o `DomainService`, que não tem. Com a tarefa acelerada:
  2 falhas em 200 antes, 0 em 200 depois.
```
