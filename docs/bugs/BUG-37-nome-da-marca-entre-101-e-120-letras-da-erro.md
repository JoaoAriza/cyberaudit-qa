# BUG-37 — Nome da marca com 101 a 120 letras dá erro no servidor

Achado lateral em 2026-12-21, no fix do BUG-29 (HANDOFF §12, Etapa U).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

A API aceita nome de relatório com até 120 letras, mas o banco só guarda 100. Entre 101 e 120, o pedido passa
na checagem e quebra ao gravar.

## Severidade

P3. Só conta Empresa, com um nome muito longo. A pessoa vê um erro genérico, e não o motivo.

## Ambiente

- Commit/versão testada: Backend `145cf81`
- Ambiente: docker-compose de teste, backend 18081. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada na API.

## Passos para reproduzir

1. Com a qa-enterprise: `PUT /account/branding` com `brandReportName` de 110 letras.
2. Controle: 17 letras.

## Resultado esperado

200 com o nome gravado, ou 400 dizendo o limite.

## Resultado obtido

500 "Erro interno. Tente novamente em alguns instantes." com 110 letras; 200 com 17.

## Caso de teste relacionado

Nenhum. Serve ao bloco B do Postman (marca, nome no limite).

## Causa raiz

O `AccountController` compara com 120, e a coluna `brandReportName` da conta tem 100.

## Correção

Pendente. Caminho provável: a checagem usar 100. Aumentar a coluna exige mexer no banco de produção.

## Teste de regressão

Pendente.
```
