# BUG-51 — Agendamento ativo em domínio sem posse é aceito e nunca entrega laudo

Achado lateral em 2026-12-29, ao medir o AGEN-01 (ficha 51).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

`POST /scheduled-scans` com `active` = `true` aceita qualquer domínio. Na hora de rodar, o motor recusa por falta de posse, o
agendamento tenta de novo a cada 30 minutos, e a pessoa nunca é avisada.

## Severidade

P2. **Não é falha de segurança:** o scan ativo não roda, porque o motor confere a posse antes das sondas ativas. O problema é a
pessoa achar que o site está sendo monitorado, e não está.

## Ambiente

- Commit/versão testada: Backend `45b1732`, Frontend `cca8242`
- Ambiente: docker-compose de teste, backend 18081, conta `qa-agen01` (PRO, sem domínio), alvo `furado-mock`. Nunca produção.
- Ferramenta que encontrou: medição do AGEN-01, com pedido direto na API.

## Passos para reproduzir

1. Com uma conta PRO sem domínio verificado, pedir o scan ativo direto: `GET /scan?active=true&url=…`. Dá 403.
2. Agendar o mesmo alvo: `POST /scheduled-scans` com `"active":true`.
3. Esperar a hora do agendamento.

## Resultado esperado

A mesma recusa do scan direto, já ao agendar, com a mesma mensagem.

## Resultado obtido

201. Na hora de rodar, o log do servidor diz `Scan ativo não autorizado para este domínio`, a próxima execução vai para 30
minutos depois, o `lastRun` continua vazio e o histórico também. Pela API, nada diz que falhou. A parte passiva roda
inteira antes da recusa, a cada tentativa, e o resultado dela é jogado fora.

Na tela, a caixa ACTIVE fica livre para qualquer conta que agenda (`App.tsx`, aba de agendamentos). Na tela, li só o código.

## Caso de teste relacionado

Nenhum. O AGEN-01 agenda só scan passivo.

## Causa raiz

O `create` do `ScheduledScanService` confere o limite do plano e a regra do e-mail, mas não chama o `checkActiveScan`, que os
endpoints de scan chamam. A recusa do motor cai no mesmo tratamento de uma falha de rede: tenta de novo em 30 minutos.

## Correção

Pendente. Caminho provável: chamar o `checkActiveScan` ao agendar. Falta decidir o que fazer com quem perde a posse depois de
agendar.

## Teste de regressão

Pendente.
```
