# BUG-31 — Subdomain takeover crítico não muda a nota nem o risco

Achado lateral em 2026-12-20, no fix do BUG-27 (HANDOFF §12, Etapa S).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

O módulo de subdomain takeover classifica o achado como CRITICAL ou HIGH, mas a nota não o conhece. O laudo
não desconta nada, não lista o achado e não sobe o risco.

## Severidade

P2. Um subdomínio que qualquer um pode registrar sai com nota e risco de alvo limpo. O card do módulo e a
conformidade (ISO A.5.23) mostram a falha.

## Ambiente

- Commit/versão testada: Backend `69ab96f`, com o fix do BUG-27
- Ferramenta que encontrou: leitura do código. **Não reproduzido ao vivo:** pede um CNAME no DNS falso e um
  alvo HTTPS com a página de "não reivindicado".

## Passos para reproduzir

1. Ver a assinatura de `ScoreService.calculate`: não há parâmetro para o takeover.
2. Ver `SubdomainTakeoverService`: a severidade vem da lista `FINGERPRINTS` (CRITICAL, HIGH ou MEDIUM).

## Resultado esperado

A decidir com o dono: quanto desconta e se entra em `score.issues`. O histórico do git e os documentos não
dizem que ficar de fora foi decisão.

## Resultado obtido

Nada muda na nota, no risco nem na lista.

## Caso de teste relacionado

Nenhum.

## Causa raiz

O módulo foi criado sem ser ligado ao `ScoreService`.

## Correção

Pendente. Muda a nota de laudos, então a regra é do dono. Há dois estados: `VULNERABLE` (página de "não
reivindicado" confirmada) e `POTENTIAL` (o serviço não respondeu, MEDIUM). Só o primeiro é prova.

## Teste de regressão

Pendente.
```
