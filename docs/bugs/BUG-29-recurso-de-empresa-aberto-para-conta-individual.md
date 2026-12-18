# BUG-29 — Marca do relatório, anunciada só para Empresa, aceita qualquer conta individual

Achado lateral em 2026-12-18, ao medir o contrato dos módulos sem teste de QA. **🔲 Aberto.**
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

## Caso de teste relacionado

Nenhum na matriz. Caso novo: PLAN-05, em RestAssured (`../handoff-proxima-fase.md`).

## Causa raiz (preencher após investigar)

Leitura do código, ainda sem fix. `AccountController.checkCompany` só recusa se a conta **não é
Empresa e o usuário não é OWNER/ADMIN**. É a mesma família do BUG-18 e do BUG-20: ser OWNER valia como
passe livre.

A enumeração de subdomínios (`DomainService`, "disponível apenas para contas Empresa") tem a mesma
condição. Não reproduzi: ela exige um domínio verificado e consulta serviço externo.

Confirmar a regra com o dono antes do fix: pode ser que o PRO individual deva ter a marca.

## Correção

Pendente.

## Teste de regressão

Pendente.
```
