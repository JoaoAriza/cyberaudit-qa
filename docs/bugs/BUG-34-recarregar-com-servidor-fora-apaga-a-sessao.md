# BUG-34 — Recarregar a página com o servidor fora do ar apaga a sessão

Achado lateral em 2026-12-21, no fix do BUG-28 (HANDOFF §12, Etapa T).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Ao abrir, a tela confere a sessão em `/auth/me`. Se a chamada falhar por qualquer motivo, o token guardado é
apagado. Um reinício do Backend basta para deslogar quem recarregar a página naquele momento.

## Severidade

P3. A pessoa entra de novo e segue. Acontece a cada deploy, para quem recarregar na hora.

## Ambiente

- Commit/versão testada: Frontend `b8d5106`
- Ambiente: docker-compose de teste, backend 18081 e tela 8090. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada na tela.

## Passos para reproduzir

1. Com um token guardado, parar o backend de teste.
2. Recarregar a página e olhar o `localStorage`.

## Resultado esperado

O token continua guardado. Só um 401 encerra a sessão.

## Resultado obtido

O token some, sem nenhum 401: a chamada nem chegou ao servidor.

## Caso de teste relacionado

Nenhum. Serve ao Playwright, que consegue simular a queda da API.

## Causa raiz

Em `AuthContext.tsx`, a conferência inicial termina em `.catch(() => clearToken())`. O interceptor já apaga o
token no 401, então esse `catch` só acrescenta os casos em que não devia apagar.

## Correção

Pendente. Caminho provável: deixar a limpeza só com o interceptor e decidir o que a tela mostra enquanto o
servidor não responde.

## Teste de regressão

Pendente.
```
