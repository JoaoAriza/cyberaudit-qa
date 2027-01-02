# BUG-50 — Retomar um agendamento vencido roda o scan na hora

Achado lateral em 2026-12-29, ao medir o AGEN-01 (ficha 51).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Se o horário do agendamento passa enquanto ele está pausado, retomar roda o scan em até um minuto, e não no horário escolhido.

## Severidade

P3. O scan sai uma vez fora de hora, e o seguinte volta ao horário certo. Mas quem agenda de madrugada, para não pesar no site,
recebe um scan no meio do expediente.

## Ambiente

- Commit/versão testada: Backend `45b1732`
- Ambiente: docker-compose de teste, backend 18081, conta `qa-agen01`, alvo `limpo-mock`. Nunca produção.
- Ferramenta que encontrou: medição do AGEN-01, com pedido direto na API.

## Passos para reproduzir

1. Com uma conta PRO, criar um agendamento diário para as 8h e pausar.
2. Deixar o horário passar. No teste, pus a próxima execução três dias atrás, direto no banco.
3. Retomar: `PATCH /scheduled-scans/{id}/toggle`.

## Resultado esperado

A próxima execução é a próxima 8h.

## Resultado obtido

O `PATCH` devolve `enabled` = `true` com o `nextRun` de três dias atrás. O scan rodou 49 segundos depois, às 17h32 no fuso da
conta, e entrou no histórico. Só então a próxima execução foi para as 8h do dia seguinte.

## Caso de teste relacionado

Nenhum. O AGEN-01 retoma logo depois de pausar, antes de vencer.

## Causa raiz

O `toggleEnabled` do `ScheduledScanService` só recalcula a próxima execução quando ela está vazia, e a pausa não a esvazia. O
agendador pega todo agendamento ligado com a data vencida.

## Correção

Pendente. Caminho provável: ao retomar, recalcular também quando a próxima execução já passou.

## Teste de regressão

Pendente.
```
