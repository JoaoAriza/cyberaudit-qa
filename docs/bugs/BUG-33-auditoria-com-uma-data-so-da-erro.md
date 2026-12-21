# BUG-33 — Filtrar a auditoria com uma data só dá erro, e a tela não avisa

Achado lateral em 2026-12-21, no fix do BUG-28 (HANDOFF §12, Etapa T).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Na aba Auditoria, preencher só "De" ou só "Até" e clicar em Filtrar dá erro no servidor. A tela não mostra
nada: a lista sem filtro continua ali, como se fosse o resultado.

## Severidade

P2. A pessoa lê um registro de auditoria que acha que está filtrado, e não está. Antes do fix do BUG-28 era
pior: o mesmo clique deslogava.

## Ambiente

- Commit/versão testada: Backend `7afef37` mais o fix do BUG-28; Frontend `b8d5106`
- Ambiente: docker-compose de teste, backend 18081 e tela 8090. Nunca produção.
- Ferramenta que encontrou: chamadas diretas à API, confirmado na tela.

## Passos para reproduzir

1. Com a qa-enterprise, abrir Admin, aba Auditoria.
2. Preencher só a data inicial e clicar em Filtrar.
3. Controle: preencher as duas datas.

## Resultado esperado

Os registros a partir da data (ou até ela).

## Resultado obtido

| Pedido | Obtido |
|---|---|
| `GET /admin/audit-logs?from=2026-01-01` | 500 (401 antes do BUG-28) |
| `GET /admin/audit-logs?to=2026-12-31` | 500 (401 antes do BUG-28) |
| Tela, só com "De" | as mesmas 50 linhas, sem aviso |

## Caso de teste relacionado

Nenhum. Serve ao bloco B do Postman (`../handoff-proxima-fase.md`, auditoria).

## Causa raiz

O `AuditController` completa a data que falta com `LocalDateTime.MIN` ou `MAX`. O Postgres não aceita esses
valores: `timestamp out of range`. O H2 dos testes do Backend pode não acusar. No Frontend, o `loadLogs`
engole o erro (`catch {}`).

## Correção

Pendente. Caminho provável: usar limites que o Postgres aceita, ou uma consulta para cada caso, e mostrar o
erro na tela.

## Teste de regressão

Pendente.
```
