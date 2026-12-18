# BUG-26 — "Voltar ao login" na etapa do 2FA bloqueia o próximo login

Achado lateral em 2026-12-18, ao conferir o BUG-23 na tela. **🔲 Aberto.** Formato conforme
`../template-bug.md`.

```markdown
## Resumo

Na etapa do código 2FA, o link "← Voltar ao login" volta para o formulário, mas não apaga o token
provisório. Ele vai junto no próximo login, e o Backend recusa: "Complete a verificação 2FA antes
de continuar." Quem errou de conta não consegue entrar com a outra.

## Severidade

P3. Recarregar a página resolve. Mas a mensagem não diz isso, e manda completar uma etapa que não
está mais na tela.

## Ambiente

- Commit/versão testada: Backend `11fd610` e Frontend `46cddf3`, os dois com o fix do BUG-23
- Ambiente: docker-compose de teste, tela 8090, backend 18081. Nunca produção.
- Ferramenta que encontrou: conferência na tela

## Passos para reproduzir

1. Entrar com a qa-enterprise (senha certa). A tela pede o código 2FA.
2. Clicar em "← Voltar ao login".
3. Trocar o e-mail para o da qa-pro, com a senha certa, e clicar em "Entrar".

## Resultado esperado

A etapa do código 2FA da qa-pro.

## Resultado obtido

Aviso vermelho "Complete a verificação 2FA antes de continuar.", e o formulário não sai do lugar.
Depois de recarregar a página, o mesmo login funciona.

## Caso de teste relacionado

Nenhum na matriz. Caso novo sugerido: UI-05, no Playwright (`../handoff-proxima-fase.md`).

## Causa raiz (preencher após investigar)

Leitura do código, ainda sem fix. O login guarda o token provisório no `localStorage`
(`AuthContext`, "pode ser pre-auth ou token completo"), e o `api/client.ts` manda o token guardado
em todo pedido, inclusive no do login. O "Voltar ao login" só troca a etapa na tela.

## Correção

Pendente.

## Teste de regressão

Pendente.
```
