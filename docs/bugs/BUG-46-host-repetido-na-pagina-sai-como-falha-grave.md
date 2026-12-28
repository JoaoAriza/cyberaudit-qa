# BUG-46 — Host repetido só no texto da página sai como falha grave no laudo

Achado lateral em 2026-12-26, ao medir o SCAN-24 (ficha 45).
**✅ Corrigido em 2026-12-28** (HANDOFF §12, Etapa AD). Formato conforme `../template-bug.md`.

```markdown
## Resumo

Muitos sites repetem o host do pedido no `canonical` ou no `og:url` da página. Isso não é explorável sozinho, e o módulo
sabe disso: registra como `LOW` e "informativo", e a nota não desconta. O resto do laudo ignora essa gravidade: o PDF, o
laudo em texto e a tela mostram `HIGH`, e a conformidade reprova o item A.8.23.

## Severidade

P2. É um falso `HIGH` no documento que o cliente entrega, num comportamento comum, e basta o scan passivo. O laudo ainda se
contradiz: no PDF, o selo diz `HIGH` e a evidência logo abaixo diz "informativo". A nota do site está certa.

## Ambiente

- Commit/versão testada: Backend `d6ebfb0`, Frontend `47145a5`
- Ambiente: docker-compose de teste, `spa-mock` no WireMock. Nunca produção.
- Ferramenta que encontrou: medição do SCAN-24, com pedido direto na API.

## Passos para reproduzir

1. `GET /scan?url=http://spa-mock:8080/&active=false`, qa-enterprise, `Accept-Language: pt-BR`.
2. `GET /scan/report/pdf` com os mesmos parâmetros.

## Resultado esperado

Todas as partes do laudo tratam o achado como `LOW`, informativo, e a conformidade não reprova por ele.

## Resultado obtido

| Parte do laudo | O que diz | Como conferi |
|---|---|---|
| `hostHeaderFindings` | `BODY`, `LOW`, "informativo, requer validação manual" | ao vivo |
| `score.issues` | nada de Host Header (certo) | ao vivo |
| `compliance`, item A.8.23 | `FAIL`, "Host header injection — permite cache poisoning e redirecionamentos" (é o único motivo do item) | ao vivo |
| `compliance.overallScore` | 67; o `limpo-mock`, que não repete o host, tem 73 | ao vivo |
| PDF | selo `HIGH`, "X-Forwarded-Host -> reflected in BODY" | ao vivo |
| Laudo em texto | `[HIGH] header='X-Forwarded-Host'` | no código |
| Tela | card do módulo com a cor e o selo `HIGH` | no código |

## Caso de teste relacionado

O SCAN-24 usa o mesmo alvo como controle e afirma a parte certa: `LOW` na lista e nada na nota. Ele não afirma a
conformidade nem o PDF.

## Causa raiz

A regra "só `HIGH` ou `CRITICAL` conta" existe só no `ScoreService`. O `ComplianceMappingService` olha apenas se a lista tem
algum item. O `PdfReportService`, o `ReportService` e o `App.tsx` têm `HIGH` escrito fixo, em vez de usar a gravidade do
achado.

## Correção

- **Uma regra só:** `HostHeaderFinding.exploravel()`, a que a nota já usava. A conformidade passou a usar a mesma.
- **PDF e laudo em texto:** mostram a gravidade do próprio achado. A reflexão na página continua aparecendo, como `LOW`.
- **Tela:** `hostHeader.ts` separa limpo, informativo e falha. Só com reflexão na página, o menu sai como `LOW`, em verde
  claro, e não mais como `VULNERABLE`. O selo do cartão é a gravidade do achado.
- **Texto de ajuda do módulo:** dizia que aparecer no corpo da página "confirma vulnerabilidade". Agora explica a
  diferença, em português e em inglês.

O JSON do achado não mudou de campos, e a nota não mudou. CRLF, SSRF e Path Traversal também têm a gravidade escrita fixa nos
laudos, mas os módulos deles só emitem aquela, então não há engano.

## Teste de regressão

- Backend: `HostHeaderVereditoUnicoTest`, 7 testes. Cinco listas de achados passam pela nota, pela conformidade, pelo PDF e
  pelo laudo em texto. Os outros dois conferem o JSON e o módulo, contra um servidor local. No código antigo, 2 vermelhos.
  Suíte 1221 → 1228.
- Tela: `hostHeader.test.ts`, 4 testes. Vitest 74 → 78.
- Estraguei o código de propósito, um ponto por vez: 7 no Backend e 3 no `hostHeader.ts`. Os testes perceberam os 10. O uso
  da regra no `App.tsx` (cor, rótulo e selo) não tem teste automático: foi conferido ao vivo.
- Ao vivo, scan passivo, qa-enterprise:

  | Alvo | Parte | Antes | Depois |
  |---|---|---|---|
  | `spa-mock` (só na página) | nota | 65, não acusa | 65, não acusa |
  | `spa-mock` | A.8.23 | FAIL | PASS |
  | `spa-mock` | conformidade | 67 | 73, igual ao `limpo-mock` |
  | `spa-mock` | PDF e laudo em texto | HIGH | LOW |
  | `spa-mock` | tela | `VULNERABLE`, HIGH (pelo código) | `LOW`, LOW |
  | `furado-mock` (redireciona) | todas | acusam, HIGH | acusam, HIGH |
  | `limpo-mock` | todas | não acusam | não acusam |

- Suítes do dono com a imagem corrigida: Postman 25 requests e 67 asserções, sem falha; RestAssured 105 / 0 / 0.
```
