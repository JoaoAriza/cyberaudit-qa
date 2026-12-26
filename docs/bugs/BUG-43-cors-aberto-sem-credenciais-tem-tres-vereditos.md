# BUG-43 — CORS com `*` sem credenciais recebe três vereditos diferentes no mesmo laudo

Achado lateral em 2026-12-24, ao medir o SCAN-22 (ficha 43).
**✅ Corrigido em 2026-12-24** (HANDOFF §12, Etapa AA). Formato conforme `../template-bug.md`.

```markdown
## Resumo

Um site que responde `Access-Control-Allow-Origin: *`, sem credenciais, deixa qualquer site ler o que já é público.
É comum em página estática, CDN e API pública. O laudo diz três coisas sobre ele: a nota não acusa nada, a
conformidade reprova, e o texto do módulo diz "origem específica: *".

## Severidade

P3. Não é falha de segurança, e o scan não deixa de achar nada. Mas o cliente lê um laudo que se contradiz, e a
frase "origem específica: *" está errada: `*` é qualquer origem.

## Ambiente

- Commit/versão testada: Backend `5b30546`
- Ambiente: docker-compose de teste, Juice Shop local. Nunca produção.
- Ferramenta que encontrou: medição do SCAN-22, com pedido direto na API.

## Passos para reproduzir

1. `GET /scan?url=http://juice-shop:3000/&active=true`, qa-enterprise, `Accept-Language: pt-BR`.

## Resultado esperado

As três partes do laudo dizem a mesma coisa.

## Resultado obtido

| Parte do laudo | O que diz |
|---|---|
| `score.issues` | nada de CORS |
| `compliance`, item A.8.20 | `FAIL`, "CORS mal configurado — permite origens arbitrárias" (é o único motivo do item) |
| `corsResult.message` | "CORS configurado para origem específica: *" |

## Caso de teste relacionado

O SCAN-22 passa no mesmo alvo e afirma que `score.issues` não acusa. Ele não afirma a mensagem nem a conformidade.

## Causa raiz

- `CorsAnalyzerService.buildMessage` não tem um texto para `*` sem credenciais, e cai no de origem específica.
- `ComplianceMappingService` reprova com `wildcardOrigin`, sem olhar as credenciais. O `ScoreService` olha.

## Correção

Decisão do dono em 2026-12-24: `*` sem credenciais não é achado. A regra da nota vale para o laudo inteiro.

- **Backend:** a regra ficou num lugar só, `CorsResult.temProblema()`: origem devolvida, `*` com credenciais ou origem
  `null` aceita. A conformidade, o PDF, o laudo em texto e o próprio módulo passam por ela. O texto de `*` sem
  credenciais agora é "CORS aberto a qualquer origem (*), sem credenciais: outro site só lê o que já é público".
- **Tela:** o cartão "Wildcard Origin" sai verde, com "Aberto, sem credenciais" (`corsAvisos.ts`).

**O engano era maior que o da ficha.** Cada parte tinha a própria regra, e a mesma correção mudou mais dois casos:

- **Site que só aceita a origem `null`:** a nota acusava, mas a conformidade passava e o PDF não mostrava. Agora os dois
  acusam. Um laudo assim pode ganhar um item reprovado na A.8.20.
- **Credenciais com uma origem fixa, que é o uso certo:** o PDF, o laudo em texto e a tela mostravam como problema. Agora não.

O JSON do `corsResult` não mudou de campos.

## Teste de regressão

- Backend: `CorsVereditoUnicoTest`, 19 testes. As 16 combinações possíveis de CORS passam pela nota, pela conformidade,
  pelo PDF e pelo laudo em texto, e as quatro têm de concordar. No código antigo, 8 vermelhos. Suíte 1187 → 1206.
- Tela: `corsAvisos.test.ts`, 6 testes. Vitest 68 → 74.
- Ao vivo, scan ativo, qa-enterprise:

  | Alvo | Parte | Antes | Depois |
  |---|---|---|---|
  | `juice-shop` (`*`) | nota | não acusa | não acusa |
  | `juice-shop` | A.8.20 | FAIL | PASS |
  | `juice-shop` | texto do módulo | "origem específica: *" | "aberto a qualquer origem (*), sem credenciais…" |
  | `juice-shop` | seção no PDF e no laudo em texto | aparece | não aparece |
  | `furado-mock` | nota, A.8.20 e tela | acusam | acusam |
  | `spa-mock` | todas | não acusam | não acusam |

- Suítes do dono com a imagem corrigida: Postman 20 requests e 55 asserções, sem falha; RestAssured 105 / 0 / 0.
- Achado ao conferir: BUG-44 (P1), o PDF do `furado-mock` dá 500, antes e depois deste fix.
```
