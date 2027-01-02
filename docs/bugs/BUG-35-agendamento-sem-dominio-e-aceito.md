# BUG-35 — Agendamento sem domínio é aceito

Achado lateral em 2026-12-21, no fix do BUG-28 (HANDOFF §12, Etapa T).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

`POST /scheduled-scans` sem `host`, ou só com espaços, cria um agendamento com o domínio vazio.

## Severidade

P3. A tela não deixa enviar vazio; acontece só pela API. O agendamento ocupa uma vaga do plano e nunca vai
produzir laudo.

## Ambiente

- Commit/versão testada: Backend `7afef37` mais o fix do BUG-28
- Ambiente: docker-compose de teste, backend 18081 e tela 8090. Nunca produção.
- Ferramenta que encontrou: chamada direta à API.

## Passos para reproduzir

1. Com a qa-enterprise: `POST /scheduled-scans` com `{"frequency":"WEEKLY","preferredHour":3}`.
2. Apagar o agendamento criado.

## Resultado esperado

400, como `POST /domains` com o host vazio.

## Resultado obtido

201, com `"host":""`.

Medido em 2026-12-29, no Backend `45b1732`, ao preparar o AGEN-01:
- `Https://…`, com maiúscula, vira um agendamento com `"host":"https:"`, como no BUG-49;
- `host` com mais de 255 letras, caminho com mais de 300 ou texto com o caractere nulo dão **500**, e não 400.

## Caso de teste relacionado

Nenhum. Serve ao bloco B do Postman (agendamentos).

## Causa raiz

O `sanitizeHost` do `ScheduledScanService` troca o valor ausente por texto vazio, e ninguém confere depois.

## Correção

Pendente. Caminho provável: 400 "Informe o domínio." antes de gravar.

## Teste de regressão

Pendente.
```
