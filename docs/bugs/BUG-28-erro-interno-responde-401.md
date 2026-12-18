# BUG-28 — Erro do pedido ou do servidor responde 401 "Autenticação necessária" para quem está logado

Achado lateral em 2026-12-18, ao medir o contrato dos módulos sem teste de QA. **🔲 Aberto.**
Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando o Backend não trata um erro, a resposta que chega é 401 "Autenticação necessária", mesmo com
a sessão válida. Vale para id inexistente de agendamento, JSON quebrado e método errado. O Frontend
trata 401 como sessão expirada e apaga o token.

## Severidade

P2. A mensagem é falsa e esconde o erro de verdade. Pelo código do Frontend, um erro interno em
qualquer rota fechada desloga o usuário.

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

## Caso de teste relacionado

Nenhum na matriz. Caso novo: API-01, em RestAssured (`../handoff-proxima-fase.md`).

## Causa raiz (preencher após investigar)

Log do Backend e leitura do código, ainda sem fix. O erro sem tratador é despachado para `/error`.
Essa rota cai no `anyRequest().authenticated()` da configuração de segurança, e o despacho perde a
sessão: sai 401. O BUG-07 já registrava esse efeito. No agendamento, o `ScheduledScanService` lança
`RuntimeException("Agendamento não encontrado")`.

O lado do Frontend (`api/client.ts`, 401 apaga o token e dispara `auth:logout`) é leitura de código.
Falta reproduzir na tela: apagar, numa aba, um agendamento que já foi apagado em outra.

## Correção

Pendente.

## Teste de regressão

Pendente.
```
