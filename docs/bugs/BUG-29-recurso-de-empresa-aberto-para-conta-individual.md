# BUG-29 — Marca do relatório, anunciada só para Empresa, aceita qualquer conta individual

Achado lateral em 2026-12-18, ao medir o contrato dos módulos sem teste de QA.
**✅ Corrigido em 2026-12-21** (HANDOFF §12, Etapa U).
Formato conforme `../template-bug.md`.

```markdown
## Resumo

A regra diz "Branding disponível apenas para contas Empresa", mas a API deixa passar qualquer dono de
conta. Como todo cadastro é dono da própria conta, o bloqueio nunca acontece para eles. A tela está
certa: só mostra o recurso para Empresa.

## Severidade

P3. Recurso de conta Empresa aberto pela API, inclusive no FREE. Não expõe dado de ninguém.

## Ambiente

- Commit/versão testada: Backend `643b112`
- Ambiente: docker-compose de teste, backend 18081. Nunca produção.
- Ferramenta que encontrou: chamadas diretas à API. As duas gravações foram desfeitas no banco.

## Passos para reproduzir

1. Com a sessão da qa-free (INDIVIDUAL, FREE): `PUT /account/branding` com
   `{"brandColor":"#112233"}`.
2. Repetir com a qa-pro (INDIVIDUAL, PRO).
3. Desfazer: `PUT` com os três campos `null`.

## Resultado esperado

403 "Branding disponível apenas para contas Empresa."

## Resultado obtido

200 nas duas contas, com a cor gravada.

Medido de novo em 2026-12-21, na imagem `145cf81`: a busca de subdomínios (`POST /domains/{id}/enumerate`)
também passava da checagem nas duas contas. E a marca gravada numa conta individual saía no PDF dela.

## Caso de teste relacionado

Nenhum na matriz. Caso novo: PLAN-05, em RestAssured (`../handoff-proxima-fase.md`).

## Causa raiz

`AccountController.checkCompany` só recusava se a conta **não era
Empresa e o usuário não era OWNER/ADMIN**. É a mesma família do BUG-18 e do BUG-20: ser OWNER valia como
passe livre.

A enumeração de subdomínios (`DomainService`, "disponível apenas para contas Empresa") tinha a mesma
condição.

## Correção

O dono decidiu em 2026-12-21: os dois recursos são só de conta Empresa.
- `AccountController` e `DomainService`: quem decide é o tipo da conta. O papel só conta dentro da Empresa:
  OWNER e ADMIN gravam a marca, qualquer membro lê.
- `PdfReportService`: a marca só sai no PDF de conta Empresa. Se alguma conta individual gravou uma pela API
  antes do fix, ela continua no banco, mas não vale mais.
- A tela não mudou: já mostrava os dois recursos só para Empresa.

## Teste de regressão

- Backend, `RecursoSoEmpresaTest`, 14 testes. No código antigo, 7 falham; os 7 que passam são controles.
- Suíte do Backend: 1093 → 1107, verde.
- Ao vivo, na 18081:

  | Pedido | Antes | Depois |
  |---|---|---|
  | qa-free e qa-pro: gravar ou ler a marca | 200 | 403 |
  | qa-free e qa-pro: buscar subdomínios, id inexistente | 404 (passou da regra) | 403 |
  | qa-pro com marca já gravada: PDF | sai a marca | sai "CYBERAUDIT" |
  | qa-enterprise: gravar, ler e limpar a marca | 200 | 200 |
  | qa-enterprise com marca: PDF | sai a marca | sai a marca |
  | Membro comum da Empresa: ler e gravar | 200 e 403 | 200 e 403 |

- Na tela (8090): a qa-enterprise vê a Identidade Visual e salva; a qa-pro não vê, e a tela nem chama a API.
- Suítes do dono com a imagem nova: RestAssured 94 / 0 / 0, Cypress 12 de 12, Postman 10 requests sem falha.
- Caso de QA: **PLAN-05** (RestAssured), ✅ 2026-12-22, ficha 38 em `../fichas-da-fila.md`. Contrato no `HANDOFF.md`, Etapa U.
```
