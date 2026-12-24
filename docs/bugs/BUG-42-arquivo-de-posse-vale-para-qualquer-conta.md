# BUG-42 — O arquivo de posse de um cliente vale para qualquer conta

Achado lateral em 2026-12-24, no fix do BUG-40 (HANDOFF §12, Etapa Y).
**✅ Corrigido em 2026-12-24** (HANDOFF §12, Etapa Z). Formato conforme `../template-bug.md`.

```markdown
## Resumo

O código do arquivo `/.well-known/cyberaudit.txt` depende só do domínio, não da conta. Quando um cliente publica
o arquivo, qualquer outra conta com plano pago cadastra o mesmo domínio, passa na verificação e roda scan ativo nele.

## Severidade

P1, como o BUG-40: a trava que impede atacar terceiros não segura entre clientes da plataforma. O arquivo
precisa continuar no ar para o scan ativo do dono funcionar, então todo cliente que usa scan ativo está exposto.

## Ambiente

- Commit/versão testada: Backend `3b84c31` com o fix do BUG-40. O código do arquivo não mudou nele.
- Ambiente: contêineres temporários com HTTPS válido. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada pela API.

## Passos para reproduzir

1. Com a qa-enterprise, `POST /domains` com um domínio, publicar o arquivo e `POST /domains/{id}/verify`: 200.
2. Com a qa-pro, `POST /domains` com o mesmo domínio e `POST /domains/{id}/verify`, sem publicar nada.
3. Com a qa-pro, scan ativo do domínio.

## Resultado esperado

A verificação da qa-pro falha: ela não publicou nada.

## Resultado obtido

O código é o mesmo nas duas contas. A verificação da qa-pro dá 200, e o scan ativo dela roda.

## Caso de teste relacionado

Nenhum.

## Causa raiz

`DomainProtectionService.generateVerificationToken(host)` usa só o host. `DomainService.verify` e a conferência no scan
ativo não sabem de qual conta é o arquivo.

## Correção

Aprovada pelo dono em 2026-12-24, com transição para não derrubar os clientes de hoje:
- **Código por conta:** o código usa a conta e o domínio. Verificação do domínio, scan ativo, `/scan/verify-token` e
  `/scan/verify-check` conferem na conta de quem pediu. Visitante recebe `false`, sem pedido ao site.
- **Transição:** o arquivo antigo só vale em domínio que a conta já tinha verificado, e nos subdomínios que ele libera.
  A coluna nova `domains.account_bound_token` marca isso: vazia nas linhas de antes, `true` em quem provou com o código
  novo. Depois da prova nova, o antigo deixa de valer para a conta.
- **Tela:** não mudou. Ela só mostra o código que a API manda.

**Limite da transição:** se duas contas já tinham verificado o mesmo domínio antes do deploy, as duas continuam
liberadas enquanto o arquivo antigo estiver no ar. O código não sabe dizer qual é a dona. Esta consulta, no banco de
produção, mostra se há algum caso:

    select host, count(*) from domains where verified group by host having count(*) > 1;

Se houver, voltar essas linhas para `verified = false` obriga as duas a provar com o código novo.

## Teste de regressão

- Backend, 11 testes novos: `PosseValeSoParaAContaIntegrationTest` (9, pelas rotas e com o banco),
  um no `DomainProtectionServiceTest` e um no `PosseNoEnderecoDeChegadaIntegrationTest` (o scan usa a conta de quem pediu).
  Com o comportamento antigo, 8 dos 10 primeiros falham; os 2 verdes são os que têm de continuar iguais.
- Suíte do Backend: 1176 → 1187, verde.
- Ao vivo, com a versão nova subindo no banco que a antiga deixou:

  | Situação | Antes | Depois |
  |---|---|---|
  | Outra conta verifica o domínio sem publicar nada | 200 | 417 |
  | Outra conta roda scan ativo nele | roda, 16 pedidos de ataque | 403, nenhum |
  | A dona, com o arquivo antigo no ar | roda | roda, no domínio e no subdomínio |
  | A dona publica o código novo e verifica | – | roda |
  | A dona volta para o arquivo antigo depois disso | – | 403 |

- Suítes do dono com a imagem corrigida: Postman 20 requests e 55 asserções, sem falha; RestAssured 105 / 0 / 0.
```
