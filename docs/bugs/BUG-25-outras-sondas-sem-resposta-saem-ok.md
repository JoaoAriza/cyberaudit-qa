# BUG-25 — Outras sondas sem resposta ainda saem "nada encontrado", com o módulo OK

Achado lateral em 2026-12-18, na busca pela "terceira cópia" do BUG-23 (HANDOFF §12, Etapa P).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

O BUG-23 corrigiu o `security.txt` e o `robots.txt`. Outros módulos passivos têm o mesmo
defeito: quando o alvo não responde à sonda, ela devolve "nada encontrado", e o módulo sai `OK`.

Reproduzido em dois:
- **Documentação de API** (`API_DOCS`): um `/v3/api-docs` exposto, que é achado HIGH, some do
  laudo se demorar mais de 6 s;
- **Métodos HTTP** (`HTTP_METHODS`): nenhum pedido teve resposta, e o módulo saiu `OK`.

## Severidade

P2. É falso negativo: o laudo diz que verificou a documentação de API e não achou nada, quando
ela está exposta. O achado perdido é HIGH (-3 na nota). Depende de o alvo demorar só naquele
caminho, ou de derrubar a conexão.

## Ambiente

- Commit/versão testada: Backend `11fd610` (métodos HTTP) e o mesmo com o fix do BUG-23
  (documentação de API; o fix não mexe neste módulo)
- Ambiente: docker-compose de teste, backend 18081, alvos do WireMock local. Nunca produção.
- Ferramenta que encontrou: conferência ao vivo, com mapeamentos temporários do WireMock,
  apagados no fim.

## Passos para reproduzir

1. Mapeamento temporário: `GET /v3/api-docs` no Host `limpo-mock`, `200`,
   `Content-Type: application/json`, corpo
   `{"openapi":"3.0.1","info":{"title":"qa","version":"1"},"paths":{"/x":{"get":{}}}}`,
   `fixedDelayMilliseconds` 8000.
2. `GET /scan?url=http://limpo-mock:8080/&active=false`, qa-enterprise, pt-BR.
3. Ler `moduleStatus.API_DOCS`, `apiDocsExposure` e `score.notes`.
4. Controle: o mesmo mapeamento sem atraso. Na medição usei o Host `textos-mock`.

## Resultado esperado

O de BUG-16 e BUG-23: módulo `ERROR`, citado no aviso de resultado parcial.

## Resultado obtido

- Sem atraso: `apiDocsExposure` com `/v3/api-docs`, HIGH, e a nota "API docs expostos (1
  endpoint(s)): -3".
- Com 8 s de atraso: `apiDocsExposure` `[]`, `moduleStatus.API_DOCS` `OK`, e o aviso parcial não
  cita o módulo.
- Métodos HTTP (`critico-mock`, com todo pedido que não fosse o `GET /` em 12 s): lista vazia,
  `moduleStatus.HTTP_METHODS` `OK`.

## Caso de teste relacionado

Nenhum na matriz. O SCAN-17 cobre só o `security.txt` e o `robots.txt`. Caso novo sugerido: SCAN-18
(`../handoff-proxima-fase.md`).

## Causa raiz (preencher após investigar)

Leitura do código, ainda sem fix. Cada sonda tem um `catch` que devolve `null` ou lista vazia, e
o `ScanOrchestrator` usa `moduleState`, que diz `OK` para todo módulo que terminou. O mesmo
`catch` existe em directory listing, source maps, GraphQL e host header. Não reproduzi esses
quatro. Também não li as sondas do scan ativo.

Um cuidado para o fix: esses módulos fazem muitos pedidos. Se um único pedido sem resposta já
marcar `ERROR`, um alvo instável pode encher o laudo de "não verificado". Decidir a regra antes.

## Correção

Pendente.

## Teste de regressão

Pendente.
```
