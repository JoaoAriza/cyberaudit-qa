# BUG-44 — O PDF dá erro 500 em todo laudo com achado de Host Header ou Path Traversal

Achado lateral em 2026-12-24, ao conferir o fix do BUG-43 (HANDOFF §12, Etapa AA).
**✅ Corrigido em 2026-12-24** (HANDOFF §12, Etapa AB). Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando o laudo tem um achado de Host Header ou de Path Traversal, o PDF não sai. A rota responde 500, sempre.

## Severidade

P1. O PDF é recurso pago, e falha justamente nos laudos com achado HIGH ou CRITICAL. A mensagem manda tentar de novo,
mas tentar de novo nunca resolve. Na rota que refaz o scan, cada tentativa ainda gasta um scan do dia.

## Ambiente

- Commit/versão testada: Backend `5b30546`; o trecho existe desde `ec2195c`, de 2026-06-11
- Ambiente: docker-compose de teste, alvos do WireMock. Nunca produção.
- Ferramenta que encontrou: comparação do laudo antes e depois do BUG-43.

## Passos para reproduzir

1. `GET /scan/report/pdf?url=http://furado-mock:8080/`, qa-enterprise. O scan é passivo, com um achado de Host Header.
2. `GET /scan/report/pdf?url=http://traversal-mock:8080/?file=a&active=true`, qa-enterprise. Um achado de Path Traversal.
3. Controle: `GET /scan/report/pdf?url=http://critico-mock:8080/`, sem nenhum dos dois achados.

## Resultado esperado

200 e `application/pdf` nos três.

## Resultado obtido

| Alvo | Achado | PDF |
|---|---|---|
| `furado-mock`, passivo ou ativo | Host Header | 500, "Erro interno. Tente novamente em alguns instantes." |
| `traversal-mock`, ativo | Path Traversal | 500, a mesma mensagem |
| `critico-mock`, passivo | nenhum dos dois | 200 |

No log: `U+2192 ('arrowright') is not available in the font Helvetica-Bold, encoding: WinAnsiEncoding`.

## Caso de teste relacionado

Nenhum pegava. O SCAN-24 (Host Header) e o SCORE-02 (Path Traversal) leem o JSON, e os casos de PDF usam alvos sem esses
achados. Caso sugerido: REP-04, em RestAssured (contrato na Etapa AB do HANDOFF).

## Causa raiz

Em `PdfReportService`, o título das linhas de `hostHeaderSection` e de `pathTraversalSection` tem uma seta (`→`) escrita
direto no código. A fonte do PDF não tem esse sinal. O texto que vem do alvo passa pela função `s()`, que troca o que a
fonte não tem; a seta ficou fora dela. Nenhum teste do PDF tinha um desses dois achados.

As duas rotas de PDF usam o mesmo código: a do scan já feito (por `scanId`) e a que refaz o scan.

O mesmo erro tinha mais duas entradas, achadas ao escrever os testes:

- **Nome da marca** (conta Empresa) com emoji, seta ou letra fora do alfabeto ocidental: todo PDF da conta dava 500.
- **Nome da conta** no relatório executivo, pelo mesmo motivo.

## Correção

O texto passa a ser limpo no ponto em que é desenhado e medido, em `PdfTexto.paraFonte`, usado pelos dois PDFs. A seta
vira `->`, o sinal de aviso vira `!`, caractere de controle vira espaço, e o resto que a fonte não tem vira `?`. Acento
e travessão continuam iguais. Uma seção nova não tem como repetir o erro.

De quebra, o aviso das notas ("⚠ Resultado parcial") e a seta das mudanças ("de 64 → 49") saíam como `?`. Agora saem
como `!` e `->`.

Medido ao vivo, versão antiga e corrigida lado a lado:

| Alvo | Antes | Depois |
|---|---|---|
| `furado-mock`, passivo | 500 | 200, "X-Forwarded-Host -> reflected in LOCATION" |
| `furado-mock`, ativo | 500 | 200, com Host Header e Path Traversal |
| `furado-mock`, ativo, pela rota do `scanId` | 500 | 200, os mesmos dois achados |
| `traversal-mock`, ativo | 500 | 200, "param: file -> /etc/passwd" |
| `critico-mock`, passivo | 200 | 200, o mesmo texto, com `!` no lugar do `?` |
| Relatório executivo da qa-enterprise | 200 | 200, o mesmo texto |

## Teste de regressão

- `PdfTextoForaDaFonteTest` (8). No código antigo, 7 vermelhos; o outro só garante que o acento da marca continua. Um dos
  testes lê os títulos no código e falha se uma seção ficar de fora do cenário completo.
- `PdfReportLayoutTest` agora desenha todas as seções. Antes desenhava parte delas.
- Seis partes do fix desfeitas uma por vez, numa cópia: os testes acusaram as seis.
```
