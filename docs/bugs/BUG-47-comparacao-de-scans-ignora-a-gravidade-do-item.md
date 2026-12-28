# BUG-47 — A comparação com o scan anterior ignora a gravidade do item

Achado lateral em 2026-12-28, ao medir o SCAN-25 (ficha 46).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando um método HTTP, um arquivo exposto ou uma porta aparece de um scan para o outro, a comparação grava a mudança sempre
como `HIGH`. O próprio achado pode ser mais leve ou mais grave que isso.

## Severidade

P3: a nota, a lista de achados e a conformidade estão certas. O engano fica na seção de mudanças.

## Ambiente

- Commit/versão testada: Backend `45b1732`, Frontend `cca8242`
- Ambiente: docker-compose de teste, `furado-mock`. Nunca produção.
- Ferramenta que encontrou: medição do SCAN-25, com pedido direto na API.

## Passos para reproduzir

1. Fazer um scan passivo de um alvo que recusa o `TRACE`.
2. Ligar o `TRACE` no alvo e repetir o scan, passados os 2 min do cache.
3. No PDF ou no laudo em texto, comparar a seção de métodos com a de mudanças.

## Resultado esperado

A mudança com a gravidade do item que apareceu.

## Resultado obtido

| Item novo | Gravidade do achado | Gravidade da mudança | Como vi |
|---|---|---|---|
| `TRACE` | LOW | HIGH | PDF e laudo em texto |
| `/.env` | CRITICAL | HIGH | código |
| porta 25 (SMTP) | LOW | HIGH | código |

A tela lê o mesmo campo (`App.tsx`, lista de mudanças). No mesmo laudo em texto aparecem `[LOW] TRACE (HTTP 200)` e `[HIGH] [DEGRADED] HTTP METHODS: TRACE`.

## Caso de teste relacionado

Nenhum. O SCAN-25 usa o mesmo alvo, mas não olha as mudanças.

## Causa raiz

Em `ScanChangeDetector`, os blocos de método, porta e arquivo comparam só os nomes e gravam `.severity("HIGH")` fixo.

## Correção

Pendente. Caminho provável: usar a gravidade do achado do scan atual.

## Teste de regressão

Pendente.
```
