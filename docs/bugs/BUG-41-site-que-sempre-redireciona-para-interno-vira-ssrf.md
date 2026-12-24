# BUG-41 — Site que sempre redireciona para um endereço interno é acusado de SSRF

Achado lateral em 2026-12-24, no fix do BUG-39 (HANDOFF §12, Etapa X).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Um site atrás de um proxy mal configurado pode mandar todo mundo para o endereço interno dele, como
`http://10.0.0.5:8080/login`. O parâmetro não tem nada a ver com isso. O módulo de SSRF acusa mesmo assim,
porque não compara com a resposta normal da página.

## Severidade

P2, como o BUG-38 e o BUG-39: falso achado CRITICAL no laudo. Só em scan ativo, com um dos parâmetros que o
módulo testa. O site tem um problema real, que é revelar o endereço interno, mas não é SSRF.

## Ambiente

- Commit/versão testada: Backend `9fe0033`, igual com o fix do BUG-39
- Ambiente: docker-compose de teste, stub temporário no WireMock. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada com scan.

## Passos para reproduzir

1. No WireMock, host `spa-mock`, um caminho que responde sempre 302 com `Location: http://10.0.0.5:8080/login`.
2. Scan ativo do caminho com `?url=b`, qa-enterprise.

## Resultado esperado

`ssrfFindings` vazio.

## Resultado obtido

Um achado CRITICAL, `INTERNAL_REDIRECT`, com a evidência `Location: http://10.0.0.5:8080/login`.

## Caso de teste relacionado

Nenhum.

## Causa raiz

`SsrfService.probeParam` não sabe para onde a página já redirecionava antes da carga.

## Correção

Pendente. Caminho provável: quando houver suspeita, pedir a página com o valor original e descartar o achado
se o `Location` for o mesmo.

## Teste de regressão

Pendente.
```
