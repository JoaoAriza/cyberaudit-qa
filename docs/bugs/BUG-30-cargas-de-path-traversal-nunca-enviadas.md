# BUG-30 — Duas das dez cargas de path traversal nunca são enviadas

Achado lateral em 2026-12-18, no fix do BUG-25 (HANDOFF §12, Etapa Q).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

A sonda de path traversal tem dez cargas. As duas com barra invertida pura
(`..\..\..\windows\win.ini` e a versão com um nível a mais) não formam uma URL válida, então o
pedido nem sai. O erro é engolido, e o módulo diz que testou.

## Severidade

P3. É cobertura menor do que a anunciada, só para alvo Windows. A terceira carga de Windows, com
`%5C`, é enviada e cobre três níveis; a de quatro níveis não tem substituta.

## Ambiente

- Commit/versão testada: Backend `643b112` com o fix do BUG-25 (a montagem da carga não mudou)
- Ambiente: docker-compose de teste, backend 18081, alvo `limpo-mock`. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada no registro de pedidos do WireMock.

## Passos para reproduzir

1. Scan ativo de `http://limpo-mock:8080/?file=a&url=b`, qa-enterprise.
2. `GET http://localhost:8082/__admin/requests` e separar os pedidos com `file=`.

## Resultado esperado

As dez cargas da lista `PAYLOADS` no registro.

## Resultado obtido

Oito. Faltam `..\..\..\windows\win.ini` e `..\..\..\..\windows\win.ini`.

## Caso de teste relacionado

Nenhum. O SCAN-20 (path traversal) usa uma carga de Unix e não é afetado.

## Causa raiz

`PathTraversalService.encodePayload` codifica a carga e depois desfaz o `%5C`, trocando por `\`. O
`URI.create` recusa a barra invertida com `IllegalArgumentException`, e o `catch` da sonda segue em
frente.

## Correção

Pendente. Caminho provável: não desfazer o `%5C`. O servidor decodifica o parâmetro e recebe a barra
invertida do mesmo jeito.

## Teste de regressão

Pendente.
```
