# BUG-26 — "Voltar ao login" na etapa do 2FA bloqueia o próximo login

Achado lateral em 2026-12-18, ao conferir o BUG-23 na tela. **✅ Corrigido em 2026-12-19** (Etapa R).
Formato conforme `../template-bug.md`.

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

## Causa raiz

Com 2FA, o Backend responde ao login com um token provisório. Ele só vale para conferir ou reenviar o
código: qualquer outra rota responde 403 `2FA_PENDING`. A tela guardava esse token no `localStorage`,
no lugar da sessão, e o `api/client.ts` manda o que está ali em todo pedido, inclusive no do login. O
botão era só uma das saídas. Três caminhos quebravam:

1. **"Voltar ao login" e entrar com outra conta:** o login leva o token provisório e recebe 403. Cadastro
   e "esqueci minha senha" também recebem 403.
2. **"Voltar ao login" e "Voltar sem autenticação":** o scan de visitante recebe 403.
3. **Abrir o site em outra aba durante a etapa do código** (achado na investigação): a aba nova testa o
   token guardado, recebe 403 e o apaga. Na primeira aba, o código vai sem token nenhum, e a resposta é
   "Não autenticado.", com qualquer código. Limpar o token no botão não resolveria este caminho.

## Correção

Só no Frontend. O token provisório deixou de ser guardado como sessão:
- `src/api/entrada.ts`, novo, faz o login, a conferência e o reenvio do código. O token provisório vai
  dentro do `TwoFactorPending`, que a tela segura. Saiu da etapa, acabou.
- `src/api/client.ts`: pedido que já traz o próprio token fica com ele. E um 401 só derruba a sessão
  guardada quando o token recusado foi o da sessão.
- `App.tsx`: "Voltar ao login" também limpa o aviso de "código reenviado", que apareceria na etapa da
  conta seguinte.

A regra do Backend (token provisório não abre outra rota) está certa e não mudou.

## Teste de regressão

- Vitest, `src/api/entrada.test.ts`, 9 testes: os três caminhos, o código errado seguido de nova
  tentativa, a etapa vencida e dois controles da sessão normal.
  - Com o comportamento antigo: 5 vermelhos e 4 verdes. Tirando só uma parte do conserto, pelo menos
    um fica vermelho.
  - Vitest do Frontend: 59 → 68, verde.
- Na tela (8090), com a qa-enterprise e a qa-pro:

  | Caminho | Antes | Depois |
  |---|---|---|
  | Voltar ao login e entrar com a qa-pro | "Complete a verificação 2FA antes de continuar." | Etapa do código da qa-pro |
  | Voltar sem autenticação e escanear o `limpo-mock` | A mesma mensagem, sem scan | Laudo, com a cota de visitante |
  | Segunda aba aberta, código errado na primeira | "Não autenticado." | "Código TOTP inválido." |

- Suíte do dono na tela nova: Cypress 12 de 12.
- Caso de QA: **UI-05**, no Playwright, na etapa 4 do `../handoff-proxima-fase.md`.
```
