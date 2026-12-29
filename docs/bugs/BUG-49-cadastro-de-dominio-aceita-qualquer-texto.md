# BUG-49 — O cadastro de domínio aceita qualquer texto

Achado lateral em 2026-12-29, ao medir o DOM-03 (ficha 50).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

`POST /domains` guarda quase qualquer texto como domínio. Um endereço com `Https://`, com a primeira letra maiúscula, vira um
domínio chamado `https:`. Três entradas dão erro 500.

## Severidade

P3. Fica dentro da própria conta: o domínio errado nunca passa na verificação, e dá para apagar. Mas quem cola o endereço com
`Https://`, como o teclado do celular costuma escrever, fica com um domínio que nunca verifica e sem explicação.

## Ambiente

- Commit/versão testada: Backend `45b1732`, Frontend `cca8242`
- Ambiente: docker-compose de teste, backend 18081, conta `qa-dom03`. Nunca produção.
- Ferramenta que encontrou: medição do DOM-03, com pedido direto na API.

## Passos para reproduzir

1. Com uma conta PRO: `POST /domains` com `{"host":"Https://exemplo.cyberaudit.test"}`.
2. Olhar o `host` da resposta. Apagar o domínio criado.

## Resultado esperado

`Https://` tratado como `https://`. O que não é um domínio: 400, com uma mensagem que diga o que corrigir.

## Resultado obtido

| `host` enviado | Resposta | `host` guardado |
|---|---|---|
| `Https://exemplo…` ou `HTTPS://exemplo…` | 201 | `https:` |
| `https://` | 201 | vazio |
| `ftp://exemplo…` | 201 | `ftp:` |
| `exemplo…?a=1`, `exemplo…#x`, `user@exemplo…` | 201 | igual ao enviado |
| `qualquer coisa` | 201 | `qualquer coisa` |
| `localhost`, `127.0.0.1` | 201 | igual ao enviado |
| `/` ou `https:///` | **500** | — |
| mais de 253 letras | **500** | — |
| texto com o caractere nulo | **500** | — |

Vazio, só espaços ou sem o campo dá 400, como deve ser. A tela manda o texto como foi digitado (`App.tsx`, aba Domínios), então
os casos valem para ela também; na tela, li só o código.

A verificação de posse não é enganada: com host interno ou malformado, `POST /domains/{id}/verify` respondeu 417 nos nove que
testei. Pelo código, a proteção contra SSRF confere o endereço montado antes de sair qualquer pedido.

## Caso de teste relacionado

Nenhum. O DOM-03 manda o endereço com `https://` em minúsculas, que funciona.

## Causa raiz

O `normalize` do `DomainService` só tira `http://` e `https://` em minúsculas, corta na primeira barra e não confere o que
sobrou. Com `/`, o corte não deixa nenhum pedaço, e a leitura do primeiro falha. O tamanho só é conferido pelo banco.

## Correção

Pendente. Caminho provável: tirar o esquema sem olhar maiúsculas, conferir se o que sobrou é um domínio e responder 400 quando
não for. O BUG-35 (agendamento sem domínio) pede a mesma conferência.

## Teste de regressão

Pendente.
```
