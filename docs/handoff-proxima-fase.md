# HANDOFF — bugs abertos e casos novos (para o próximo chat)

Criado em 2026-12-18. Complementa o `HANDOFF.md` da raiz: as regras da §0, o ritmo e as armadilhas da
§13 continuam valendo. Este arquivo diz **o que fazer agora e em que ordem**.

## 1. Decisões do dono (2026-12-18)

- **Ferramentas:** só Postman, Playwright e RestAssured, com foco maior no Postman.
- **Cypress:** nenhum caso novo por enquanto. Os 12 testes atuais continuam rodando na CI.
- **Selenium:** fora.
- **Ordem:** corrigir os bugs, passar os casos que saírem deles, depois casos novos em outros módulos:
  Postman primeiro, Playwright em seguida, RestAssured por fim.
- **Um caso por vez:** o Claude passa, o dono escreve e diz "valide", o Claude revisa numa cópia.
- **O código de teste é do dono.** O Claude corrige o produto, escreve a regressão do Backend, monta
  o ambiente, revisa e documenta. Commit e push são do dono.

## 2. A ordem

| Etapa | O quê | Quem | Estado |
|---|---|---|---|
| Q | BUG-25 (P2): sondas sem resposta saem `OK` | Claude | ✅ 2026-12-18 |
| R | BUG-26 (P3): "Voltar ao login" prende o token do 2FA | Claude | ✅ 2026-12-19 |
| S | BUG-27 (P2): achado crítico não sobe o risco | Claude | ✅ 2026-12-20 |
| T | BUG-28 (P2): erro não tratado responde 401 | Claude | ✅ 2026-12-21 |
| U | BUG-29 (P3): marca do relatório aceita conta individual | Claude | ✅ 2026-12-21, só Empresa |
| V | BUG-36 (P1): dois PDFs ao mesmo tempo falham ou misturam dados | Claude | ✅ 2026-12-21 |
| W | BUG-38 (P2): página que repete o endereço vira SSRF crítico | Claude | ✅ 2026-12-23 |
| X | BUG-39 (P2): endereço devolvido no redirecionamento vira SSRF crítico | Claude | ✅ 2026-12-24 |
| Y | BUG-40 (P1): redirecionamento dispensa a prova de posse no scan ativo | Claude | ✅ 2026-12-24 |
| Z | BUG-42 (P1): arquivo de posse de um cliente vale para qualquer conta | Claude | ✅ 2026-12-24 |
| AA | BUG-43 (P3): CORS com `*` sem credenciais tem três vereditos no laudo | Claude | ✅ 2026-12-24 |
| AB | BUG-44 (P1): o PDF dá 500 com achado de Host Header ou Path Traversal | Claude | ✅ 2026-12-24 |
| AC | BUG-45 (P2): o PDF corta frases no meio e esconde o rótulo de gravidade | Claude | ✅ 2026-12-24 |
| AD | BUG-46 (P2): host repetido só no texto da página sai como falha grave no laudo | Claude | ✅ 2026-12-28 |
| AE | BUG-52 (P2): endereço com mais de 255 letras não entrava no Histórico | Claude | ✅ 2027-01-02 |
| 1 | Casos dos bugs: SCAN-18 e SCORE-02 (Postman), API-01, PLAN-05 e REP-03 (RestAssured) | dono | ✅ 2026-12-22: SCAN-18 ✅ 2026-12-21 (ficha 35); SCORE-02 ✅ 2026-12-21 (ficha 36); API-01 ✅ 2026-12-22 (ficha 37); PLAN-05 ✅ 2026-12-22 (ficha 38); REP-03 ✅ 2026-12-22 (ficha 39) |
| 2 | Postman, bloco A: módulos de segurança do scan | dono | ✅ 2026-12-29: alvos prontos (2026-12-22); SCAN-19 ✅ 2026-12-23 (ficha 40); SCAN-20 ✅ 2026-12-23 (ficha 41); SCAN-21 ✅ 2026-12-24 (ficha 42); SCAN-22 ✅ 2026-12-26 (ficha 43); SCAN-23 ✅ 2026-12-26 (ficha 44); SCAN-24 ✅ 2026-12-28 (ficha 45); SCAN-25 ✅ 2026-12-28 (ficha 46). Os sete casos do bloco estão prontos. Dos bugs: SCAN-26 (BUG-38) ✅ 2026-12-28 (ficha 47); SCAN-27 (BUG-39) ✅ 2026-12-28 (ficha 48); REP-04 (BUG-44) ✅ 2026-12-29 (ficha 49) |
| 3 | Postman, bloco B: módulos da conta | dono | 🔲 **em andamento:** DOM-03 (domínios) ✅ 2026-12-29 (ficha 50); AGEN-01 (agendamentos) ✅ 2027-01-02 (ficha 51); HIST-01 (histórico) ✅ 2027-01-02 (ficha 52) |
| 4 | Playwright: decisões, scaffold, UI-05 (BUG-26) e os casos portados | os dois | 🔲 |
| 5 | RestAssured: o que o Postman faz mal | dono | 🔲 |

O BUG-28 e o BUG-29 vêm antes do bloco B porque, sem o conserto, os casos de agendamento e de marca
nascem vermelhos. O dono aprovou os dois em 2026-12-18, com os casos deles em **RestAssured**.

O BUG-24 (P3, texto em português no laudo em inglês) e o BUG-30 (P3, duas cargas de path traversal que
nunca são enviadas) continuam abertos, sem data. Também sem data, achados no fix do BUG-27: BUG-31 (P2,
subdomain takeover não pesa na nota, pede decisão do dono) e BUG-32 (P3, alerta de piora repetido).
Achados no fix do BUG-28: BUG-33 (P2, auditoria com uma data só dá erro), BUG-34 (P3, recarregar com o
servidor fora do ar apaga a sessão) e BUG-35 (P3, agendamento sem domínio é aceito). Achados no fix do BUG-29:
BUG-36 (P1, corrigido na Etapa V) e BUG-37 (P3, nome da marca com 101 a 120 letras dá 500). Achado ao medir o SCAN-21:
BUG-38 (P2, corrigido na Etapa W). Achado no fix dele: BUG-39 (P2, o mesmo engano no
`Location`, corrigido na Etapa X). Achados no fix do BUG-39: BUG-40 (P1, corrigido na Etapa Y) e BUG-41 (P2, site que
sempre redireciona para um endereço interno vira SSRF). Achado no fix do BUG-40: BUG-42 (P1, corrigido na Etapa Z).
Achado ao medir o SCAN-22: BUG-43 (P3, corrigido na Etapa AA). Achado no fix dele: BUG-44 (P1, corrigido na Etapa AB).
Achado no fix do BUG-44: BUG-45 (P2, desenho do PDF, corrigido na Etapa AC). Achado ao medir o SCAN-24: BUG-46 (P2, host
repetido só no texto da página saía como HIGH no PDF e na tela, e reprovava na conformidade; corrigido na Etapa AD).
Achados ao medir o SCAN-25, os dois P3 e abertos: BUG-47 (a comparação de scans ignora a gravidade do item) e BUG-48 (textos
sem acento no laudo em português). Achado ao medir o DOM-03: BUG-49 (P3, o cadastro de domínio aceita qualquer texto; aberto).
Achados ao medir o AGEN-01, os dois abertos: BUG-50 (P3, retomar um agendamento vencido roda na hora) e BUG-51 (P2, agendamento
ativo em domínio sem posse é aceito e nunca entrega laudo). Achados ao medir o HIST-01: BUG-52 (P2, endereço com mais
de 255 letras não entrava no Histórico, corrigido na Etapa AE) e BUG-53 (P3, com redirecionamento para outro domínio, as mudanças são calculadas
contra o domínio errado; aberto). Achados no fix do BUG-52: BUG-54 (P2, aberto; a ficha sobe depois do conserto) e BUG-55 (P3, no celular, com a
sessão aberta, o cabeçalho deixa a página toda reduzida; aberto).

## 3. Ponto de partida (conferido em 2026-12-18)

- **Commits, todos no `origin/main`:** Backend `643b112` (suíte 1001), Frontend `9e205d2` (Vitest 53),
  cyberaudit-qa `c215635` mais o commit deste handoff.
- **Suítes do dono:** RestAssured 94 / 0 / 0; Cypress 12 de 12. A collection do Postman tem 10
  requests (AUTH-01, AUTH-05, DOM-01, PAY-03 e PAY-05).
- **Ambiente no ar:** 7 containers, 28 mapeamentos no WireMock. Backend na 18081, tela na 8090.
- **Depois da Etapa Q:** Backend com suíte 1053, Frontend com Vitest 59, WireMock com 31 mapeamentos.
- **Antes de qualquer fix,** guarde a imagem atual, que é o "antes" do vermelho. As de antes da Etapa Q
  já estão guardadas: `env-backend-643b112` e `env-frontend-9e205d2`. As de antes da Etapa R:
  `env-backend-69ab96f` e `env-frontend-750a9ae`.
- **Depois da Etapa R:** Vitest 68.
- **Depois da Etapa S:** Backend com suíte 1065, WireMock com 34 mapeamentos. O "antes" da Etapa S é a mesma
  imagem `env-backend-69ab96f`.
- **Depois da Etapa T:** Backend com suíte 1093. O "antes" da Etapa T é a imagem `env-backend-7afef37`.
- **Depois da Etapa U:** Backend com suíte 1107. O "antes" da Etapa U é a imagem `env-backend-145cf81`.
- **Depois da Etapa V:** Backend com suíte 1108. O "antes" da Etapa V é a imagem `env-backend-bcc4d36`.
- **Depois da Etapa W:** Backend com suíte 1124. O "antes" da Etapa W é a imagem `env-backend-d7f4468`.
- **Depois da Etapa X:** Backend com suíte 1148. O "antes" da Etapa X é a imagem `env-backend-9fe0033`.
- **Depois da Etapa Y:** Backend com suíte 1176. O "antes" da Etapa Y é a imagem `env-backend-3b84c31`.
- **Depois da Etapa Z:** Backend com suíte 1187. O "antes" da Etapa Z é a imagem `env-backend-1b5b531`. A versão
  desta etapa é a `env-backend-5b30546`.
- **Depois da Etapa AA:** Backend com suíte 1206, Vitest 74. O "antes" da Etapa AA são as imagens `env-backend-5b30546` e
  `env-frontend-b8d5106`.
- **Depois da Etapa AB:** Backend com suíte 1214. O "antes" da Etapa AB é a imagem `env-backend-bug43`; a corrigida,
  `env-backend-bug44`, tem as Etapas AA e AB.
- **Depois da Etapa AC:** Backend com suíte 1221. O "antes" da Etapa AC é a imagem `env-backend-bug44`; a corrigida,
  `env-backend-bug45`, tem as Etapas AA a AC.
- **Depois da Etapa AD:** Backend com suíte 1228, Vitest 78. O "antes" da Etapa AD são as imagens `env-backend-d6ebfb0` e
  `env-frontend-47145a5`.
- **Depois da Etapa AE:** Backend com suíte 1232, Vitest 78. O "antes" da Etapa AE são as imagens `env-backend-45b1732` e
  `env-frontend-cca8242`.
- **No ar desde 2027-01-02:** a 18081 roda o Backend `2d38d25` (`env-backend-2d38d25`) e a 8090, o Frontend `ee055b2`
  (`env-frontend-ee055b2`), as versões da Etapa AE. A 8099 roda o mesmo Backend `2d38d25`, sem a allowlist. Para voltar,
  `docker tag` da imagem antiga e `up -d --no-deps --no-build`.
- **Versão antiga no mesmo banco:** a 18081 e a 8099 dividem o banco. Um Backend anterior ao `2d38d25` devolve a coluna `url` para 255
  letras ao subir, e o BUG-52 volta na 18081. Depois de usar uma imagem antiga, reinicie a 18081: ela aumenta a coluna de novo.
- **Tela nova, aba velha:** o nginx de teste não manda `Cache-Control`, e o navegador pode ficar com o
  pacote antigo depois do `up frontend`. Recarregue sem cache antes de concluir que o fix não funcionou.
- A máquina tem pouca memória livre (2 a 3 GB): no máximo dois Mavens ao mesmo tempo.

## 4. Os consertos

### Etapa Q — BUG-25 ✅ 2026-12-18

**Feito.** O dono escolheu a opção A. O que mudou e o que foi medido estão no arquivo do bug e na Etapa Q
do `HANDOFF.md`. O texto abaixo é o plano de antes.

Arquivo: `docs/bugs/BUG-25-outras-sondas-sem-resposta-saem-ok.md`. Modelo: Etapa P do `HANDOFF.md`
(BUG-23), que criou `moduleStateVerificado` no `ScanOrchestrator` e `completo` no `RobotsTxtResult`.

**Decidir com o dono antes de codar: quando um pedido sem resposta marca o módulo como `ERROR`?**

| Opção | Efeito |
|---|---|
| **A (recomendada):** o módulo não achou nada **e** algum pedido ficou sem resposta → `ERROR` | Mesma regra do `robots.txt`. Resolve os dois casos reproduzidos. Num alvo instável, mais módulos saem "não verificado" |
| B: só se **nenhum** pedido teve resposta | Menos avisos, mas não resolve o `/v3/api-docs` lento, que é o caso reproduzido |
| C: a opção A com uma segunda tentativa no pedido que falhou | Menos avisos falsos e scan mais lento. Só se a A incomodar na medição |

Se o módulo **achou** algo, a recomendação é manter `OK`: o card precisa mostrar a falha. Conferir
antes como a tela trata um módulo `ERROR` que tem achados.

Onde está o defeito (o `catch` que devolve vazio):
- **Scan passivo:** `ApiDocsExposureService`, `HttpMethodService`, `DirectoryListingService`,
  `SourceMapService`, `GraphQlIntrospectionService`, `HostHeaderService`. Só os dois primeiros foram
  reproduzidos.
- **Scan ativo, ainda não reproduzidos:** `SensitiveFileService`, `OpenRedirectService`,
  `CrlfService`, `PathTraversalService`, `SsrfService`, `XssProbeService`, `ErrorDisclosureService`,
  `WafDetectionService`. O `CorsAnalyzerService` já devolve `tested: false`; conferir o estado do módulo.

Infra para o caso do dono: um host novo no WireMock (alias e allowlist), com a página rápida e
`/v3/api-docs` em 8 s. O limite dessa sonda é 6 s.

### Etapa R — BUG-26 ✅ 2026-12-19

**Feito.** A hipótese da terceira cópia se confirmou, e havia uma quarta: abrir o site em outra aba. O que
mudou e o que foi medido estão no arquivo do bug. O texto abaixo é o plano de antes.

Arquivo: `docs/bugs/BUG-26-voltar-ao-login-mantem-o-token-do-2fa.md`.

- O botão está no `App.tsx`, perto da linha 1621: `onClick` zera `pending2fa`, `twoFaCode` e `error`,
  mas não chama `clearToken()`.
- O `login()` do `AuthContext` guarda o token provisório. O interceptor do `api/client.ts` o manda em
  todo pedido, inclusive no do login. O `JwtAuthFilter` responde 403 `2FA_PENDING`.
- **Procurar a terceira cópia:** quem sai da etapa do 2FA por outro caminho (voltar para a home, por
  exemplo) também leva o token. É hipótese, não foi medido: o scan de visitante responderia 403.
- A imagem do frontend precisa ser refeita (`build frontend`), e o teste de regressão é Vitest.
- **O caso do dono é de tela (UI-05).** Ele fica para o Playwright, porque o Cypress está parado.

### Etapa S — BUG-27 ✅ 2026-12-20

**Feito.** O dono escolheu incluir os cinco tipos. O que mudou e o que foi medido estão no arquivo do bug e na
Etapa S do `HANDOFF.md`. O efeito colateral do alerta se confirmou e virou o BUG-32. O texto abaixo é o plano
de antes.

Arquivo: `docs/bugs/BUG-27-achado-critico-fora-da-lista-de-achados.md`.

- Incluir path traversal e SSRF em `score.issues`. Decidir junto se CRLF, host header e source map
  entram também, porque estão no mesmo caso, e por que o subdomain takeover não pesa na nota.
- Cada id novo pede `issue.<ID>.title`, `.impact` e `.recommendation` nos dois arquivos de mensagens.
- A nota não pode mudar: o desconto já existe. Só o risco e a lista mudam.
- Efeito colateral a conferir: o aviso de piora do scan agendado (`DegradationNotificationService`)
  dispara sempre que o resultado atual tem um CRITICAL em `score.issues`, sem comparar com o anterior.
  Depois do fix, um alvo com path traversal passa a gerar e-mail a cada scan, como o JWT já faz. Se
  isso se confirmar, é outro bug, para registrar.

### Etapa T — BUG-28 ✅ 2026-12-21

**Feito.** O conserto ficou no `/error`, e não no `GlobalExceptionHandler`: o motivo está no arquivo do bug e na
Etapa T do `HANDOFF.md`. O texto abaixo é o plano de antes.

Arquivo: `docs/bugs/BUG-28-erro-interno-responde-401.md`. Duas partes:

- **O id inexistente do agendamento:** trocar o `RuntimeException` do `ScheduledScanService` por 404,
  como o `DomainService` já faz.
- **A causa geral:** o erro sem tratador vai para `/error`, que pede login. Opções: tratar no
  `GlobalExceptionHandler` os erros do próprio Spring (JSON ilegível, tipo errado, método, mídia) e o
  erro inesperado (500 com mensagem neutra, sem detalhe interno); ou liberar `/error` na segurança. A
  recomendação é a primeira, porque mantém o formato `error` + `message` das outras respostas.
- Conferir que rota fechada **sem** sessão continua 401, e que rota que não existe não passa a revelar nada.
- Reproduzir na tela antes do fix: apagar, numa aba, um agendamento já apagado em outra.

### Etapa U — BUG-29 ✅ 2026-12-21

**Feito.** O dono escolheu só Empresa. O que mudou está no arquivo do bug e na Etapa U do `HANDOFF.md`. O texto abaixo
é o plano de antes.

Arquivo: `docs/bugs/BUG-29-recurso-de-empresa-aberto-para-conta-individual.md`.

- **Confirmar a regra com o dono antes de codar:** a marca é só de conta Empresa, como a tela e a
  mensagem dizem, ou o PRO individual também deve ter? A recomendação é só Empresa.
- O defeito está no `AccountController.checkCompany`. A enumeração de subdomínios, no `DomainService`,
  tem a mesma condição: corrigir junto.
- Conferir o que acontece com conta individual que já tenha marca gravada em produção.

### Etapa V — BUG-36 ✅ 2026-12-21

**Feito.** O que mudou está no arquivo do bug e na Etapa V do `HANDOFF.md`. O texto abaixo é o plano de antes.

Arquivo: `docs/bugs/BUG-36-pdfs-simultaneos-falham-ou-se-misturam.md`.

- Caminho provável: `synchronized` no `PdfReportService.generatePdf`, como o PDF executivo já faz.
- Regressão: vários laudos em duas threads, com clientes diferentes, conferindo o texto de cada PDF.
- Medir quanto tempo um PDF leva, para saber quanto o segundo pedido espera.

## 5. Casos dos bugs (etapa 1)

Os ids são sugestão: antes de usar, confira o maior número da área em `casos-de-teste.md`.

| ID | Bug | Ferramenta | O que afirma |
|---|---|---|---|
| SCAN-18 | BUG-25 | Postman | `docs-lento-mock`: `moduleStatus.API_DOCS` = `ERROR` e "Documentação de API" na nota "Resultado parcial". Controle, `docs-rapido-mock`: `API_DOCS` = `OK` e `/v3/api-docs` em `apiDocsExposure`. Contrato no `HANDOFF.md`, Etapa Q |
| SCORE-02 | BUG-27 | Postman | `traversal-mock` com `?file=a`, scan ativo: `riskLevel` = `HIGH` e `PATH_TRAVERSAL` em `score.issues`. Controle: o mesmo alvo sem `?file=a`, em MEDIUM. Contrato no `HANDOFF.md`, Etapa S |
| API-01 | BUG-28 | RestAssured | Com sessão válida: agendamento inexistente → 404, JSON quebrado → 400, método errado → 405, mídia errada → 415. Controles: `GET /auth/me` segue 200, e sem sessão a rota fechada segue 401. Contrato no `HANDOFF.md`, Etapa T |
| PLAN-05 | BUG-29 | RestAssured | Conta individual não grava a marca do relatório: 403. Controle: a qa-enterprise grava, lê e limpa com `null`. Contrato no `HANDOFF.md`, Etapa U |
| REP-03 | BUG-36 | RestAssured | Dois downloads do laudo ao mesmo tempo dão 200 os dois, cinco vezes seguidas. Controle: um download sozinho. Contrato no `HANDOFF.md`, Etapa V |
| SCAN-26 | BUG-38 | Postman | `spa-mock` em `/login?url=b`, que só repete o endereço: `ssrfFindings` vazia e nenhum `SSRF` na nota. O par, `furado-mock` em `/proxy?url=b`: um `GCP_METADATA` CRITICAL. Ficha 47 |
| SCAN-27 | BUG-39 | Postman | `spa-mock` em `/ir?url=b`, que manda o visitante para a URL recebida: um `OPEN_REDIRECT` HIGH e nenhum `SSRF`. O par, `/buscar?url=b`: um `INTERNAL_REDIRECT` CRITICAL e nenhum open redirect. Ficha 48 |
| REP-04 | BUG-44 | RestAssured | O PDF do `furado-mock` sai com 200 e traz a seção de Host Header, e o do `traversal-mock`, a de Path Traversal. Controle: o `limpo-mock`, sem as duas. Ficha 49 |
| UI-05 | BUG-26 | Playwright (etapa 4) | Depois de "Voltar ao login", outra conta chega à etapa do código. Segunda parte, que o Playwright faz bem: com outra aba aberta no meio da etapa, o código certo ainda entra |

O SCAN-18 é o irmão do SCAN-17, que o dono escreveu em RestAssured. No Postman ele serve de ponte para
o bloco A.

No vermelho do PLAN-05, o Backend sem o fix **grava** a marca na conta de teste. Limpar depois com `PUT`
e os três campos `null`, e conferir no banco.

## 6. Postman, bloco A: módulos de segurança do scan

Dos 25 módulos de `moduleStatus`, **8 têm caso de QA:** `HTTP_FETCH`, `ROBOTS`, `SECURITY_TXT`,
`DNS_EMAIL`, `TECH_FINGERPRINT`, `CVE`, `REFLECTED_XSS` e `DB_ERROR`. Os outros 17 não têm nenhum que
prove que acham a falha.

Em 2026-12-18 um alvo temporário do WireMock imitou uma falha por módulo, num scan ativo com a
qa-enterprise (22 s). Doze acusaram:

| Ordem | ID | Módulo | O que o alvo devolveu | Campo que acusou |
|---|---|---|---|---|
| 1 | SCAN-19 | `SENSITIVE_FILES` (ativo) | `GET /.env`, `text/plain`: `APP_ENV=production`, `DB_PASSWORD=valor-de-teste` | `sensitiveFiles[].path` `/.env`, `CRITICAL`; `score.issues` `SENSITIVE_FILE_EXPOSED` |
| 2 | SCAN-20 | `PATH_TRAVERSAL` (ativo) | `GET /?file=` contendo `passwd`: `root:x:0:0:root:/root:/bin/bash` | `pathTraversal[]`: `parameter` `file`, `target` `/etc/passwd` |
| 3 | SCAN-21 | `SSRF` (ativo) | `GET /?url=` contendo `169.254.169.254`: `local-ipv4`, `public-hostname`, `security-credentials/` | `ssrfFindings[]`: `parameter` `url`, `indicator` `AWS_METADATA` |
| 4 | SCAN-22 | `CORS` (ativo) | `Access-Control-Allow-Origin: {{request.headers.Origin}}` e `Allow-Credentials: true` | `corsResult.reflectsOrigin` true; `CORS_REFLECTION_WITH_CREDENTIALS` |
| 5 | SCAN-23 | `OPEN_REDIRECT` (ativo) | `GET /?redirect=`: 302 com `Location` igual ao parâmetro | `openRedirectFindings[].parameter`; `OPEN_REDIRECT` |
| 6 | SCAN-24 | `HOST_HEADER` (passivo) | Com `X-Forwarded-Host`: 302 para esse host | `hostHeaderFindings[]`: `injectedHeader`, `reflectionPoint` `LOCATION` |
| 7 | SCAN-25 | `API_DOCS` e `HTTP_METHODS` (passivos) | `/v3/api-docs` com JSON OpenAPI; `PUT`, `DELETE` e `TRACE` em `/` com 200 `text/plain` | `apiDocsExposure[].path`; `dangerousHttpMethods[].method` |
| opcional | — | `GRAPHQL`, `SOURCE_MAPS`, `DIRECTORY_LISTING` (passivos) e `WAF` (ativo) | `POST /graphql` com `__schema`; `/app.js.map` e `/actuator/env`; `/uploads/` com "Index of /"; `Server: cloudflare` | `graphQlIntrospection`, `sourceMapFindings`, `directoryListingFindings`, `wafDetectionResult.detected` |

**Cada caso tem duas partes:** o alvo com a falha, que o módulo tem de acusar, e um alvo limpo, que ele
não pode acusar. Para arquivo sensível e documentação de API, o controle melhor é um alvo que responde
200 com a mesma página HTML em qualquer caminho: é o falso positivo clássico, e o código se defende dele.

**Infra que o Claude monta:**
- ✅ `jwtEnterprise` no script da collection, ao lado do `jwtPro` (2026-12-18). Scan ativo em domínio sem
  posse verificada só passa na qa-enterprise, que é da equipe da plataforma no ambiente.
- ✅ `docs-lento-mock` e `docs-rapido-mock`, os alvos do SCAN-18 (2026-12-18).
- ✅ `traversal-mock`, o alvo do SCORE-02: só path traversal, em `?file=` (2026-12-20).
- ✅ `furado-mock` e `spa-mock`, os alvos do bloco A inteiro (2026-12-22): stubs `furado.json` e `spa.json`, alias e
  `SSRF_TEST_ALLOWLIST`. O `furado-mock` tem a falha dos sete casos, e os oito módulos acusaram a falha plantada.
  O `spa-mock` é o controle: a mesma página com 200 em qualquer caminho, e nenhum dos oito acusou. Desde 2026-12-26
  há exceções: `/?next=` manda para o `/entrar` do próprio site (SCAN-23), e o `X-Forwarded-Host` volta no `canonical`
  da página (SCAN-24). Desde 2026-12-28, a raiz aceita qualquer método além do `GET`, com 200 e JSON (SCAN-25), e
  `/login?url=` repete o endereço recebido (SCAN-26; o par é o `/proxy?url=` do `furado-mock`).
  Em `/ir?url=` e `/buscar?url=` ele tem falha de propósito, só nesses caminhos (SCAN-27). Para o SCAN-20 e o
  SCAN-21, a URL leva `?file=a&url=b`, nos dois alvos. Com o ambiente novo,
  as suítes seguiram verdes: Postman com 14 requests e 37 asserções, RestAssured com 105 testes.
- Armadilha já paga: o mapeamento do `limpo-mock` usa `"url": "/"` e não casa `/?file=a`. Nos novos, use
  `"urlPath": "/"`.

**Fora por enquanto:** `PORT_SCAN` (as portas sondadas não incluem a 8080; pede um container numa porta
da lista), `CRLF` (o WireMock não parte um header ao meio, mas devolver pronto o header que a
sonda procura funciona, medido em 2026-12-20), `SUBDOMAIN_TAKEOVER`,
`CERT_TRANSPARENCY` e `RELATED_HOSTS` (DNS ou serviço externo).

## 7. Postman, bloco B: módulos da conta

Respostas medidas em 2026-12-18 na 18081, em pt-BR, com pedidos negativos. O caminho feliz ainda precisa
ser medido antes de cada caso.

| Módulo | Recusas já medidas | Ideia de caso |
|---|---|---|
| Domínios (`/domains`) | FREE cadastra → 402; host vazio → 400; id inexistente → 404 | ✅ DOM-03, ficha 50: cadastrar, repetir (409), listar, apagar, conferir que sumiu e que o domínio fixo ficou |
| Agendamentos (`/scheduled-scans`) | FREE cria → 402 "Limite de 0 agendamentos"; id inexistente → 404; frequência inválida → 400; sem domínio → 201 (BUG-35, aberto) | ✅ AGEN-01, ficha 51: criar, repetir (409), pausar, conferir na lista, retomar, apagar, conferir que sumiu e que o agendamento fixo ficou |
| Histórico (`/history`) | id inexistente → 404; visitante → 401 | ✅ HIST-01, ficha 52: `recent`, `overview`, `paths` e `/{host}?path=` depois de dois scans; a outra conta só vê o dela |
| Feedback | sem host ou sem mensagem → 400; triagem por quem não é da equipe → 403 | A conta envia, a equipe responde, a conta vê a resposta |
| Convites e usuários (`/admin`) | conta individual → 403; convidar OWNER → 403; e-mail já usado → 409; desativar a si mesmo → 403 | Convidar, aceitar pelo `acceptLink` da resposta, trocar o papel, desativar. Não precisa de e-mail |
| Isolamento entre contas | enterprise tenta desativar o usuário da qa-pro → 404 | Repetir em domínio, agendamento e convite. É o IDOR do AUTHZ-01 nos outros módulos |
| Auditoria (`/admin/audit-logs`) | visitante → 401; FREE → 402; PRO → 200; data ou página inválida → 400; uma data só → 500 (BUG-33, aberto) | Uma ação conhecida aparece no registro, com autor e data |
| Marca (`/account/branding`) | cor inválida → 400; logo que não é imagem → 400; conta individual → 403; nome com 101 a 120 letras → 500 (BUG-37, aberto) | Logo válido, cor e nome no limite, com a qa-enterprise. A recusa por tipo de conta é o PLAN-05 |
| Fuso (`/user/timezone`) | inválido ou vazio → 400; visitante → 401 | Gravar, ler no `/auth/me`, apagar |
| Cadastro (`/auth/register`) | sem termos → 400; e-mail repetido → 409; senha curta → 400; CNPJ inválido → 400 | Cadastrar com e-mail único e entrar |
| Conta (`/user/data-export` e `DELETE /user/account`) | — | Exportar (LGPD), apagar e provar que o login não entra mais. Só com conta descartável |
| Recuperar senha | sem token → 400; token falso → 422 | O caminho feliz pede uma caixa de e-mail falsa |
| Selo e página pública (`/badge`, `/public/status`) | token inexistente → 404 | Ligar a página, abrir sem login, desligar, 404 |

Cuidados:
- **Caso que grava ou apaga usa conta própria.** Conta nova no `env/seed.sql`, criada pelo Claude, ou
  cadastro com e-mail único no próprio caso. Nunca apagar `qa-free`, `qa-pro` ou `qa-enterprise`.
  ✅ `qa-dom03` (PRO), do DOM-03, com o token `jwtDom03` no script da collection (2026-12-29).
  ✅ `qa-agen01` (PRO, fuso de São Paulo), do AGEN-01, com o token `jwtAgen01` (2026-12-29).
  ✅ `qa-hist01` e `qa-hist01b` (PRO), do HIST-01, com os tokens `jwtHist01` e `jwtHist01b` (2027-01-02).
- **Caixa de e-mail falsa:** hoje `MAIL_ENABLED` é `false`. A ideia é um serviço como o Mailpit no
  compose, com a autenticação e o STARTTLS desligados por configuração. Não testado. Baixar a imagem
  pede o OK do dono, e ligar o e-mail pede a suíte inteira de novo.
- O "esqueci a senha" tem espera por IP, e o login tem bloqueio por falhas: não repetir em sequência.

**O que cada bloco ensina no Postman,** para subir a dificuldade aos poucos: variáveis entre requests,
pasta com ordem, `pm.sendRequest`, tabela de dados com `-d`, validação de schema, limpeza no fim.

## 8. Playwright e RestAssured

- **Playwright:** o plano é o `docs/handoff-playwright.md`. Começa pelas decisões da §3 (Etapa P0). A
  versão estável em 2026-12-18 é a 1.66.1, que pede Node 20 ou mais (aqui é o 22, na CI o 20). Nada foi
  rodado ainda. O primeiro caso novo é o UI-05.
- **RestAssured:** fica para o que depende de cálculo, de vários alvos no mesmo teste ou de tipos (nota,
  compliance, PDF). Escolher a lista quando o Playwright terminar.

## 9. Primeira mensagem sugerida para o próximo chat

> Leia o `HANDOFF.md` do `cyberaudit-qa` (regras da §0 e ritmo da §13) e o
> `docs/handoff-proxima-fase.md`. Começa o BUG-25 (Etapa Q): me traga a decisão da regra com a sua
> recomendação e, depois que eu decidir, corrija. Na sequência vêm o BUG-26, o BUG-27, o
> BUG-28 e o BUG-29, um por vez. Depois você me passa os casos, um de cada vez. Foco em Postman, Playwright e RestAssured; Cypress e
> Selenium ficam de fora. Lembre: o código de teste é meu; você corrige o produto, cuida do ambiente,
> revisa numa cópia e documenta.
