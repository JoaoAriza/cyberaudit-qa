# BUG-36 — Dois PDFs gerados ao mesmo tempo falham ou misturam os dados

Achado lateral em 2026-12-21, no fix do BUG-29 (HANDOFF §12, Etapa U).
**✅ Corrigido em 2026-12-21** (HANDOFF §12, Etapa V). Formato conforme `../template-bug.md`.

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

**REP-03** (RestAssured), ✅ 2026-12-22, ficha 39 em `../fichas-da-fila.md`. Contrato no `HANDOFF.md`, Etapa V.

## Causa raiz

`PdfReportService` é um serviço compartilhado que guardava o documento, a página, a marca e o fuso em campos da
classe. O segundo pedido trocava esses campos no meio do primeiro. O PDF executivo tem o mesmo desenho, mas o método
dele já era `synchronized`; este não era.

Procurei o mesmo defeito nos outros serviços e controllers do Backend: não há outro.

## Correção

`synchronized` no `PdfReportService.generatePdf`, como no PDF executivo: um PDF por vez, e o próximo pedido espera.
O download inteiro leva cerca de 20 ms na máquina local, então a espera é pequena.

## Teste de regressão

- Backend, `PdfSimultaneoTest`: dois clientes, 50 laudos cada, ao mesmo tempo. Cada PDF é aberto e lido. No código
  antigo, falhou em 10 de 10 rodadas.
- Suíte do Backend: 1107 → 1108, verde.
- Ao vivo, na 18081, com a qa-enterprise (com marca) e a qa-pro (sem marca), em endereços diferentes:

  | Cenário | Antes | Depois |
  |---|---|---|
  | Um por vez (10 PDFs) | 10 certos | 10 certos |
  | Dois no mesmo instante (24) | 13 certos, 11 com erro 500 | 24 certos |
  | Dois com chegada espalhada em 40 ms (24) | 13 certos, 11 com erro 500 | 24 certos |
  | Tempo do download, dois juntos | mediana de 19 a 21 ms | mediana de 15 a 17 ms |

  "Certo" quer dizer 200, com o endereço e a marca de quem pediu e nada do outro cliente.
- Suítes do dono com a imagem nova: RestAssured 94 / 0 / 0, Cypress 12 de 12, Postman 10 requests sem falha.
```
