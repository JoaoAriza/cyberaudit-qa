# BUG-25 — Outras sondas sem resposta ainda saem "nada encontrado", com o módulo OK

Achado lateral em 2026-12-18, na busca pela "terceira cópia" do BUG-23 (HANDOFF §12, Etapa P).
**✅ Corrigido em 2026-12-18** (Etapa Q). Formato conforme `../template-bug.md`.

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

SCAN-18 (Postman), na fila dos casos dos bugs (`../handoff-proxima-fase.md`). Os alvos já existem:
`docs-lento-mock` e `docs-rapido-mock`.

## Causa raiz

Cada sonda tinha um `catch` que devolvia o mesmo valor do "respondeu e não tem nada": lista vazia,
`false` ou `null`. O `ScanOrchestrator` usava `moduleState`, que diz `OK` para todo módulo que
terminou. Na medição, com só a página respondendo, saíram `OK` e sem achado 15 módulos: os 6 passivos
e os 8 ativos previstos, e o CORS.

Dois casos iam além do silêncio e afirmavam o que ninguém viu:
- **CORS:** o registro dizia que ele já devolvia `tested: false`. Não devolvia: o `fetchWithOrigin`
  engolia a falha, e o laudo saía com "Sem CORS headers — padrão seguro".
- **WAF:** "Nenhum WAF detectado", com 1 ponto a menos.

E o painel de mudanças comparava o vazio com o scan anterior: um `PUT` achado antes virava "melhorou"
quando os métodos deixavam de responder.

## Correção

Regra decidida pelo dono em 2026-12-18 (opção A):
- não achou nada e algum pedido ficou sem resposta: `ERROR`, "não verificado";
- achou algo: continua `OK`, mesmo com outro pedido sem resposta. Na tela, "não verificado" toma o
  lugar da contagem e esconderia o achado;
- "sem resposta" é só falha de rede. Um redirect recusado pela proteção de SSRF conta como resposta.

Backend:
- `Sondagem`, classe nova, guarda os achados e a falta de resposta de um módulo, e dá o veredito. As
  11 sondas que devolvem lista usam essa classe. XSS refletido, erro de banco e WAF seguem a mesma
  regra: `null` é "não verificado".
- `CorsAnalyzerService`: `tested: false` quando não há problema e uma das duas origens não respondeu.
- `ScanOrchestrator`: os 15 módulos passam pelo `moduleStateVerificado`. No JSON, as listas continuam
  `[]`, sem mudança de contrato. `wafDetectionResult` passa a sair `null` quando não há veredito.
- `ScanChangeDetector`: WAF, métodos, portas e arquivos só são comparados quando os dois scans têm
  veredito.
- `PdfReportService`: XSS refletido e erro de banco sem resposta saem "not verified". Antes saíam
  "false", em verde.

Frontend:
- o painel do módulo não verificado sai amarelo, com ⚠. Antes, até o aviso de "não verificado" saía em
  cartão verde com ✓;
- vale para todos os módulos com lista, e não só para os quatro de antes;
- no painel Active, o aviso vem do estado de cada verificação, porque as seis dividem um módulo só na
  barra lateral;
- o texto do aviso diz que a verificação não foi concluída: não rodou, ou o site não respondeu.

## Teste de regressão

- Backend, 52 testes novos:
  - `SondasDoModuloSemRespostaTest` (39): cada sonda contra um servidor local que derruba a conexão,
    com os controles (tudo respondeu; achou e faltou resposta);
  - `SondasDoModuloSemRespostaIntegrationTest` (5): o scan inteiro, passivo e ativo;
  - `ScanChangeDetectorNaoVerificadoTest` (6): o painel de mudanças;
  - `PdfNaoVerificadoTest` (2): o laudo em PDF.
  - Contra o código antigo: 28 vermelhos e 24 verdes, que são os controles.
  - Dois cenários do `HttpMethodControlProbeTest` não davam resposta para todos os métodos e
    dependiam do defeito. Ganharam as respostas que faltavam; as asserções não mudaram.
  - Suíte do Backend: 1001 → 1053, verde. Vitest do Frontend: 53 → 59, verde.
- Ao vivo (18081, qa-enterprise, pt-BR):

  | Alvo | Antes | Depois |
  |---|---|---|
  | Só a página responde, scan ativo | 15 módulos `OK` sem achado; "padrão seguro"; "Nenhum WAF" | Os 15 `ERROR`, citados no aviso parcial; CORS `tested: false`; WAF `null`, sem desconto |
  | `/v3/api-docs` em 8 s | `OK`, `[]`, fora do aviso | `ERROR`, `[]`, "Documentação de API" no aviso |
  | Controle: o mesmo arquivo sem atraso | 1 achado, -3 | 1 achado, -3, `OK` |
  | Um achado e outro caminho sem resposta | 1 achado, `OK` | 1 achado, `OK` |
  | `PUT` achado e, no scan seguinte, métodos sem resposta | "Melhorou: PUT" | Nada sobre métodos; `HTTP_METHODS` `ERROR` |
  | Cinco scans ativos de alvos sãos (WireMock e Juice Shop) | — | Nenhum desses módulos em `ERROR` |

- Na tela (8090, qa-enterprise): os dez módulos sem resposta saem com o cartão amarelo; no painel
  Active, WAF, CORS, arquivos sensíveis, XSS e erro de banco saem "não verificado", e as portas, que
  responderam, continuam verdes.
- Suítes do dono contra o Backend corrigido: Postman 22 de 22 asserções, RestAssured 94 testes com 0 falhas e 0
  pulados, Cypress 12 de 12. O RestAssured inteiro rodou antes da mudança no PDF; na imagem final, só a
  classe do relatório foi repetida, verde.

## O que ficou de fora

- A linha da **nota** no painel de mudanças ainda pode dizer "melhorou" quando a nota subiu só porque
  um módulo não respondeu (33 → 48 na medição do `PUT`).
- `SUBDOMAIN_TAKEOVER`, `RELATED_HOSTS`, `PORT_SCAN`, `TECH_FINGERPRINT` e `DNS_EMAIL` continuam no
  `moduleState` e não foram reproduzidos. A porta que não responde é resultado normal do port scan.
- Achado lateral: BUG-30, duas cargas de path traversal que nunca são enviadas.
```
