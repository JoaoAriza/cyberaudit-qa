# BUG-36 — Dois PDFs gerados ao mesmo tempo falham ou misturam os dados

Achado lateral em 2026-12-21, no fix do BUG-29 (HANDOFF §12, Etapa U).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

O laudo em PDF usa um gerador único para todos os clientes, sem trava. Se dois pedidos chegam juntos, um
estraga o outro: quase sempre um deles dá erro, e às vezes sai um PDF com dado do outro cliente.

## Severidade

P1. É dado de um cliente no laudo de outro. O mais comum é o erro 500, mas a mistura também foi reproduzida.
Depende de dois downloads quase no mesmo instante, então com poucos usuários é raro.

## Ambiente

- Commit/versão testada: Backend `145cf81`
- Ambiente: docker-compose de teste, backend 18081. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada pela API e com um teste JUnit descartável.

## Passos para reproduzir

1. Com a qa-enterprise, dois `GET /scan/report/pdf?url=http://limpo-mock:8080/` ao mesmo tempo, dez vezes.
2. Controle: os mesmos pedidos, um por vez.
3. No JUnit: dois clientes com marca e endereço diferentes, 200 laudos em duas threads, três rodadas. Procurar o
   nome de um no PDF do outro.

## Resultado esperado

Todos 200, cada PDF só com os dados de quem pediu.

## Resultado obtido

| Cenário | Certos | Erro 500 | Com dado do outro cliente |
|---|---|---|---|
| API, um por vez (10) | 10 | 0 | não medido |
| API, dois juntos (20) | 10 | 10 | não medido |
| JUnit, uma thread (60) | 60 | 0 | 0 |
| JUnit, duas threads sem pausa (60) | 1 | 59 | 0 |
| JUnit, duas threads com chegada variada (600) | 561 | 34 | **5** |

## Caso de teste relacionado

Nenhum. Caso novo possível, em RestAssured: dois downloads em paralelo, os dois 200 e cada um com a sua marca.

## Causa raiz

`PdfReportService` é um serviço compartilhado que guarda o documento, a página, a marca e o fuso em campos da
classe. O segundo pedido troca esses campos no meio do primeiro. O PDF executivo tem o mesmo desenho, mas o método
dele é `synchronized`; este não é.

## Correção

Pendente. Caminho provável: `synchronized` no `generatePdf`, como no PDF executivo. Os pedidos passam a esperar
a vez.

## Teste de regressão

Pendente.
```
