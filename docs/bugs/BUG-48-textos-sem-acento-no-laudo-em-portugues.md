# BUG-48 — Textos sem acento no laudo em português

Achado lateral em 2026-12-28, ao medir o SCAN-25 (ficha 46).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Algumas mensagens do laudo em português foram escritas sem acento, ao lado de outras com acento.

## Severidade

P3: só texto.

## Ambiente

- Commit/versão testada: Backend `45b1732`
- Ambiente: docker-compose de teste, `furado-mock`. Nunca produção.
- Ferramenta que encontrou: medição do SCAN-25, com pedido direto na API.

## Passos para reproduzir

1. `GET /scan?url=http://furado-mock:8080/&active=false`, qa-enterprise, `Accept-Language: pt-BR`.
2. Ler `title` e `recommendation` do `API_DOCS_OPENAPI_JSON` em `score.issues`.

## Resultado esperado

"Documentação de API exposta: /v3/api-docs".

## Resultado obtido

"Documentacao de API exposta: /v3/api-docs" e "Restringir acesso a documentacao de API em producao via autenticacao…".

Uma busca no `messages.properties` achou seis chaves assim. Pode haver outras:
`issue.JWT.recommendation`, `issue.GRAPHQL_PLAYGROUND.impact`, `issue.GRAPHQL_INTROSPECTION.impact`,
`issue.GRAPHQL.recommendation`, `issue.API_DOCS.title` e `issue.API_DOCS.recommendation`.

O PDF sai sem acento em todas as frases, por outro motivo: ele tira os acentos ao desenhar. Não faz parte deste bug.

## Caso de teste relacionado

Nenhum. O SCAN-25 não afirma `title` nem `recommendation`.

## Causa raiz

Texto escrito sem acento no `messages.properties`.

## Correção

Pendente.

## Teste de regressão

Pendente.
```
