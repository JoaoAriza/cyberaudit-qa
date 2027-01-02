# Fichas da fila do dono

Uma ficha por caso da fila (HANDOFF §10, "Fila do dono"), na ordem sugerida para escrever.
**Todos os contratos foram conferidos ao vivo em 2026-11-15** (Backend `d0f9594`, Frontend
`c7006bc`, docker-compose de teste; só alvos locais, mais o NVD do SCAN-05). As etapas A–G
mudaram pesos e textos, e o que mudou está anotado em cada ficha.

É planejamento, não código (Regra 3). Cada ficha diz o que o caso prova e por quê, o que
preparar, o que pedir, o que afirmar, onde ele engana e como ver o teste falhar. O teste,
quem escreve é o dono. Os nomes de classe são sugestões.

## 0. Antes de começar (vale para todas)

**Ambiente.**
- O stub novo do SCAN-03 (`env/wiremock/mappings/eco.json`) e os aliases `eco-mock` e
  `eco-escapado-mock` só valem com os containers recriados:
  `docker compose -f env/docker-compose.test.yml up -d wiremock backend`.
- O stub do SCAN-14 (`env/wiremock/mappings/cookies-csrf.json`, `cookies-mock:8080/so-csrf`)
  só vale com o WireMock recarregado: `curl -X POST http://localhost:8082/__admin/mappings/reset`.
  O do SCAN-15 (`env/wiremock/mappings/cookies-nomes.json`, `cookies-mock:8080/nomes`) e o do
  SCAN-16 (`env/wiremock/mappings/cookies-analytics.json`, `cookies-mock:8080/analytics`) também.
- Depois de reiniciar o Docker, `juice-shop` e `backend-noallowlist` não sobem sozinhos:
  `docker compose -f env/docker-compose.test.yml up -d --no-build juice-shop backend-noallowlist`.

**Porta do backend (2026-12-08).** O backend corrigido publica na **18081** do host, não
mais na 8081, que fica livre para outro projeto local. O `base.uri`, o `apiUrl` do Cypress
e o Postman já apontam para a 18081. Onde as fichas e os registros antigos dizem "8081",
leia "o backend corrigido". Os payloads de SSRF com `127.0.0.1:8081` e `localhost:8081`
não mudam: miram a porta de dentro do container, que continua 8081.

**Ver o vermelho dos cinco casos de segurança.** O `backend-noallowlist` (8099,
`base.uri.noAllowlist`) rodava, até 2026-12-15, uma imagem de antes da rodada de bugs (Backend
`4ed5f34`). Conferido em 2026-11-15:

| Caso | No 8081 (corrigido) | No 8099 (imagem antiga) |
|---|---|---|
| SSRF-03 hex | 403 `DOMAIN_BLOCKED` | **200**, o scan roda em `0x7f000001` |
| SSRF-07 | 403 `DOMAIN_BLOCKED` | **200** com `127.0.0.1:8081` e com `127.0.0.1#` |
| AUTH-05 | chave válida → 200 | chave válida → **401** (BUG-01) |
| AUTH-04 | código repetido → 422 | código repetido → **200** (BUG-04) |
| RATE-01 | qa-free, `verify-check` de `juice-shop:3000`: 429 na 6ª | **200** nas 8 (BUG-20) |

**O 8099 foi refeito em 2026-12-15 com o Backend atual,** depois que todos esses vermelhos foram
vistos. Hoje ele dá as respostas da coluna do 8081, menos para alvo local, que continua barrado
com 403. Onde uma ficha diz "vermelho no 8099", é na imagem antiga, guardada como
`env-backend-noallowlist:4ed5f34`. Como trazer de volta está na §13 do HANDOFF. Os casos de scan não dão para ver assim: o 8099 não tem allowlist e barra todo alvo local.

Para os casos de scan, quando a ficha diz "imagem do commit X", o vermelho de verdade
pede o `backend` buildado no commit de antes do fix. Isso é trabalhoso: dar checkout do
commit no Backend, rebuildar, rodar e depois voltar ao HEAD e rebuildar de novo. É
opcional. Se quiser essa prova num caso, peça que eu preparo (é infra). Fora isso, inverter
uma expectativa uma vez mostra que a asserção sabe falhar.

**Cache de scan.** Corrige o que o HANDOFF dizia:
- Desde o fix do BUG-17 (2026-11-18), a chave é **conta + endereço completo + modo +
  idioma** e vale **2 minutos**, não "até reiniciar o backend". O endereço inclui caminho,
  query e porta; com e sem barra no fim é o mesmo endereço. Visitantes dividem uma entrada
  entre si. O mesmo host em pt-BR e em en não pede reinício.
- Repetir o **mesmo** endereço com a **mesma** conta em menos de 2 min devolve o resultado
  guardado. É rápido, mas não testa de novo. Para testar de novo: espere 2 min ou
  `docker compose -f env/docker-compose.test.yml restart backend`. O restart também zera o
  throttle do 2FA e os rate limits.
- A tela chama `POST /scan/async?…&refresh=true`, que fura o cache. O UI-04 não sofre com isso.

**Rate limit por minuto** (desde o fix do BUG-20, 2026-11-23).
- Vale o plano da conta: qa-free 5/min, qa-pro 60/min. O qa-enterprise está em
  `PLATFORM_STAFF_EMAILS` e fica isento. Visitante: 5/min por IP, e todo teste sai do mesmo
  IP.
- Um balde por usuário, o mesmo para `/scan`, `/scan/async`, `/scan/report`,
  `/scan/report/pdf`, `/api-keys/ci` e `/scan/verify-check`. Ele repõe 1 ficha a cada
  60/limite segundos: 12 s no FREE, 1 s no PRO.
- O 429 vem antes da cota e não gasta scan. Laço com o qa-free que faz mais de 5 chamadas
  seguidas tem de esperar e repetir (PLAN-02, PLAN-04). O scan repetido em menos de 2 min
  volta do cache e é rápido, mas passa pelo rate limit do mesmo jeito.
- O restart do backend zera os baldes.

**Lendo o resultado do scan.**
- `score` é um objeto: `score.score`, `score.riskLevel`, `score.notes` (lista de texto) e
  `score.issues` (lista com `id`, `severity` e `title`).
- Nota e título saem no idioma da requisição. Mande `Accept-Language` em todo scan e afirme
  issue pelo `id`; nota, pelo começo do texto e pelo número do fim.
- `moduleStatus`: desde o fix do BUG-16 (2026-11-22), alvo que não existe ou não responde
  nem chega a laudo (422, SCAN-13). `CERT_TRANSPARENCY` e `CVE` dependem de serviço de fora
  (crt.sh e NVD) e saem `ERROR` quando ele não responde, sem o caso ter falhado. A prova de
  contato com o alvo continua sendo `httpStatus`.
- Nenhum stub tem HTTPS válido. Por isso ficha nenhuma afirma `score.score` nem `riskLevel`:
  os -35 do SSL e o HIGH do CSP ausente não são do caso.

**Token.** O padrão das suas classes continua: forjar o JWT com `jwt.secret` e o **e-mail** no
`subject`. O método `tokenPara` já está repetido em quatro classes. Vale considerar subir
ele para o `TestConfig`, mas a decisão é sua.

## Ordem sugerida

| # | Caso | Prior. | Classe sugerida | Por que nessa posição |
|---|---|---|---|---|
| 1 | SSRF-03 hex | P0 | `SsrfGuardTest` (existe) | Já está escrito: só tirar o `@Disabled`. Aquecimento. |
| 2 | SSRF-07 | P1 | `SsrfVerifyCheckTest` (nova) | Mesmo molde do SSRF-01 (`@ParameterizedTest`), outro endpoint. |
| 3 | SCAN-01 | P0 | `ScanMotorTest` (nova) | Primeiro scan: apresenta o formato da resposta que todos os SCAN usam. |
| 4 | SCAN-03 | P0 | `ScanAtivoJuiceShopTest` (existe) | Usa o SCAN-01 e acrescenta o modo ativo e o controle negativo. |
| 5 | AUTH-05 | P1 | `ApiKeyRevogadaTest` (nova) | Primeiro fluxo de vários passos (criar, usar, revogar, usar). |
| 6 | AUTH-04 | P0 | `TotpReplayTest` (nova) | É P0, mas é o único que pede dependência nova no pom. O AUTH-05 ensina o "controle positivo antes do negativo" que ele também usa. |
| 7 | SCAN-09 | P1 | `LaudoStubsTest` (nova) | Primeiro dos stubs: procurar item numa lista por nome. |
| 8 | SCAN-07 | P1 | `DnsFalsoTest` (nova) | Parametrizado com duas colunas (domínio, risco esperado). |
| 9 | SCAN-05 | P1 | `LaudoStubsTest` | Depende do NVD de verdade: apresenta `Assumptions`. |
| 10 | SCAN-08 | P2 | `LaudoStubsTest` | Curto: uma issue e uma nota. |
| 11 | SCAN-11 | P2 | `LaudoStubsTest` | O mesmo alvo em dois idiomas. |
| 12 | SCAN-10 | P2 | `LaudoStubsTest` | Cinco notas pelo começo do texto. |
| 13 | SCAN-06 | P2 | `DnsFalsoTest` | Igual ao SCAN-07, com outro campo. |
| 14 | UI-04 | P2 | `ui-04-dmarc.cy.js` (nova) | O único de tela. Faça junto com a revisão do UI-02 (fim do documento). |
| 15 | PLAN-03 | P1 | `ApiKeyRevogadaTest` ou classe própria | Entrou em 2026-11-17 (BUG-18). Pode ir logo depois do AUTH-05: mesmo endpoint. |
| 16 | PLAN-04 | P1 | junto do PLAN-02 ou classe própria | Entrou em 2026-11-17 (BUG-19). Reaproveita a cota gasta do PLAN-02. |
| 17 | SCAN-12 | P1 | `ScanAtivoJuiceShopTest` ou classe própria | Entrou em 2026-11-19 (BUG-17). Usa o SQLi do SCAN-03: faça depois dele. |
| 18 | SCAN-13 | P1 | `ScanMotorTest` ou classe própria | Entrou em 2026-11-22 (BUG-16). Dois 422 e um controle: faça depois do SCAN-01. |
| 19 | RATE-01 | P1 | `RateLimitTest` (nova) | Retomado em 2026-11-23 (BUG-20). Pede o balde cheio: rode a classe sozinha depois do restart, ou espere 60 s no começo. |
| 20 | SCAN-14 | P2 | `LaudoStubsTest` | Entrou em 2026-11-23 (BUG-13). Mesmo stub do SCAN-09: faça depois dele. |
| 21 | SCAN-15 | P2 | `LaudoStubsTest` | Entrou em 2026-11-23 (BUG-21). Mesmo host do SCAN-09 e do SCAN-14: faça junto. |
| 22 | SCAN-16 | P2 | `LaudoStubsTest` | Entrou em 2026-11-23 (BUG-22). Mesmo host do SCAN-09, SCAN-14 e SCAN-15: faça junto. |

### Bloco 2: o que a matriz pedia e as fichas não cobriam (2026-11-26)

O dono decidiu pôr no fim da fila, antes do Playwright. São partes de casos em outra
ferramenta, três casos liberados pelo BUG-03 que nunca ganharam ficha, e o DOM-02.

| # | Caso | Prior. | Ferramenta · classe/arquivo sugerido | Por que nessa posição |
|---|---|---|---|---|
| 23 | AUTH-05 | P1 | Postman · `collection.json` | Mesmo contrato do caso 5. Fecha a coluna Postman da matriz. |
| 24 | PAY-03 | P1 | RestAssured · `PagamentoValidacaoTest` (nova) | 400 curto, sem estado. Postman já tem. |
| 25 | PAY-05 | P1 | RestAssured · `PagamentoValidacaoTest` | Igual ao 24, no Pix. |
| 26 | SCAN-04 | P1 | RestAssured · `LaudoStubsTest` | Stub novo `limpo-mock`. É o controle do SCORE-01: faça antes dele. |
| 27 | SCORE-01 | P0 | RestAssured · `LaudoStubsTest` | Stub novo `critico-mock`, com o `limpo-mock` de controle. |
| 28 | SCAN-02 | P1 | RestAssured · `LaudoStubsTest` | Stub novo `lento-mock`. Um scan de ~55 s. |
| 29 | AUTH-04 | P0 | Cypress · `auth-04-replay.cy.js` (nova) | Login real pela tela, conta nova `qa-auth04-ui`. Depois do AUTH-04 da API (caso 6). |
| 30 | PAY-14 | P1 | Cypress → **decidido: API + manual** (2026-12-17) | Bate na mesma parede do PAY-12. Fechado como coberto por API, com roteiro manual. |
| 31 | UI-01 | P1 | Selenium → **fora do escopo** (decisão do dono, 2026-12-17) | O Cypress já cobre; o Playwright (Fase 7) porta o caso. |
| 32 | UI-02 | P1 | Selenium → **fora do escopo** (decisão do dono, 2026-12-17) | Falta só a correção do UI-02 no Cypress. |
| 33 | DOM-02 | P1 | **decidido: manual primeiro** (2026-12-17) | Caso novo, pedido em 2026-10-28. Roteiro na matriz; o automatizado pede HTTPS confiável no ambiente. |
| 34 | SCAN-17 | P2 | RestAssured · `LaudoStubsTest` | Entrou em 2026-12-18 (BUG-23). Stub novo `arquivo-lento-mock`. Par do SCAN-02: lá a página demora, aqui só os arquivos. |
| 35 | SCAN-18 | P2 | Postman · `collection.json` | Entrou em 2026-12-21 (BUG-25). Irmão do SCAN-17: lá são os arquivos, aqui é um módulo de segurança. |
| 36 | SCORE-02 | P1 | Postman · `collection.json` | Entrou em 2026-12-21 (BUG-27). Irmão do SCORE-01: lá o crítico é o JWT, aqui é um achado que ficava fora da lista. |
| 37 | API-01 | P2 | RestAssured · classe nova `ErroDoPedidoTest` | Entrou em 2026-12-21 (BUG-28). Quatro erros do pedido e dois controles, sem scan. |
| 38 | PLAN-05 | P2 | RestAssured · classe nova `MarcaDoRelatorioTest` | Entrou em 2026-12-22 (BUG-29). Marca do relatório só para conta Empresa; a limpeza é parte do caso. |
| 39 | REP-03 | P1 | RestAssured · na classe `RelatorioPdfTest` | Entrou em 2026-12-22 (BUG-36). Dois PDFs ao mesmo tempo, cinco vezes; a afirmação não pode ficar presa na thread. |
| 40 | SCAN-19 | P1 | Postman · `collection.json` | Entrou em 2026-12-22 (bloco A). Arquivo sensível exposto no `furado-mock`; controle no `spa-mock`, que responde 200 com a mesma página em tudo. |
| 41 | SCAN-20 | P1 | Postman · `collection.json` | Entrou em 2026-12-23 (bloco A). Path traversal no `furado-mock`; controle no `spa-mock` com os mesmos parâmetros. O campo `url` prova que o parâmetro chegou. |
| 42 | SCAN-21 | P1 | Postman · `collection.json` | Entrou em 2026-12-23 (bloco A). SSRF no `furado-mock`, com a mesma URL do SCAN-20; controle no `spa-mock`. Achou o BUG-38 (página que repete o endereço). |
| 43 | SCAN-22 | P1 | Postman · `collection.json` | Entrou em 2026-12-24 (bloco A). CORS aberto a qualquer origem no `furado-mock`; dois controles, o `spa-mock` (sem CORS) e o Juice Shop (`*` sem credenciais). Achou o BUG-43 (o laudo se contradiz com `*`). |
| 44 | SCAN-23 | P1 | Postman · `collection.json` | Entrou em 2026-12-26 (bloco A). Redirecionamento aberto no `furado-mock`; controle no `spa-mock`, que redireciona para o próprio login com o endereço de fora num parâmetro. |
| 45 | SCAN-24 | P1 | Postman · `collection.json` | Entrou em 2026-12-26 (bloco A). Host Header Injection no `furado-mock`, em scan passivo; controle no `spa-mock`, que só repete o host no texto da página. Achou o BUG-46 (o laudo trata esse controle como falha grave). |
| 46 | SCAN-25 | P1 | Postman · `collection.json` | Entrou em 2026-12-28 (bloco A). Documentação de API aberta e métodos HTTP perigosos no `furado-mock`, em scan passivo; controle no `spa-mock`, que responde 200 para qualquer caminho e qualquer método. |
| 47 | SCAN-26 | P1 | Postman · `collection.json` | Entrou em 2026-12-28, do BUG-38. SSRF de verdade no `furado-mock` (`/proxy`, com a recusa do Google); controle no `spa-mock` (`/login`, que só repete o endereço recebido). |
| 48 | SCAN-27 | P1 | Postman · `collection.json` | Entrou em 2026-12-28, do BUG-39. Dois redirecionamentos para endereço interno no `spa-mock`: `/ir` é open redirect, e não SSRF; `/buscar` é SSRF, e não open redirect. |
| 49 | REP-04 | P1 | RestAssured · na classe `RelatorioPdfTest` | Entrou em 2026-12-28, do BUG-44. O PDF sai com achado de Host Header e com achado de Path Traversal, e traz a seção de cada um. O 200 sozinho não prova. |

---

### 1. SSRF-03 hex (P0) · `SsrfGuardTest`

**O que prova e por quê.** Que o guard não é contornado escrevendo o endereço interno de
outro jeito. Se só a forma "bonita" `127.0.0.1` fosse barrada, hex, octal e inteiro virariam
porta de entrada para a rede interna do servidor.

**Preparar.** Nada: o teste existe (`deveBloquarFormatoHexadecimalLoopback`, com "Bloquar"
sem o "e"; se for mexer, aproveite para corrigir o nome).

**Pedido.** `GET /scan?url=http://0x7f000001&active=false`, Bearer qa-pro.

**Afirmar.** 403 e `error` = `DOMAIN_BLOCKED`, como já está. Opcional e mais forte:
`http://0177.0.0.1` (octal). O JDK lê essa forma como 177.0.0.1, público; o navegador lê
como 127.0.0.1. Dá para virar `@ParameterizedTest` com as duas.

**Armadilhas.** A mensagem mudou para "…formato alternativo (equivale a 127.0.0.1)…". Não
afirme a mensagem, só o `error`.

**Ver o vermelho.** `base.uri.noAllowlist`: 200 (o scan roda). **Só com o hex.** No 8099, o
octal `0177.0.0.1` vira scan de 177.0.0.1, um endereço público de verdade. A chamada fica
pendurada (passou de 90 s) e é tráfego para fora do ambiente de teste. Não rode o octal
no 8099.

**Conferido em 2026-11-15 e de novo em 2026-11-24.** 8081: `0x7f000001` e `0177.0.0.1` →
403 `DOMAIN_BLOCKED`. 8099: `0x7f000001` → 200.

---

### 2. SSRF-07 (P1) · `SsrfVerifyCheckTest`

**O que prova e por quê.** Que o guard valida o mesmo host em que o servidor vai conectar.
O guard lia `127.0.0.1:8081` como "não resolve, deixa passar", e o cliente HTTP lia como
"127.0.0.1 na porta 8081". O endpoint é público, então qualquer visitante fazia o servidor
bater na rede interna.

**Preparar.** Nada. Use o token do qa-pro: visitante tem 5 req/min por IP, e a 6ª variante
já levaria 429. Desde o fix do BUG-20 (2026-11-23), o limite segue o plano. O qa-pro (PRO)
tem 60/min, e as 8 chamadas cabem. O qa-free (FREE) tem 5/min, como o visitante.

**Pedido.** `GET /scan/verify-check?host=<h>`. O parâmetro é `host`, não `url`.

**Afirmar.**
- 403 `DOMAIN_BLOCKED` para: `127.0.0.1:8081`, `localhost:8081`, `169.254.169.254:80`,
  `[::1]:443`, `127.0.0.1/`, `127.0.0.1#`, `127.0.0.1 ` (espaço no fim).
- Controle: `juice-shop:3000` → 200, `verified` false. É ele que prova que porta em host
  permitido passa, ou seja, que o 403 não é "recusa tudo".

**Armadilhas.**
- Passe o host com `.queryParam("host", h)`, que codifica `#`, espaço e colchetes. Montando a
  URL na mão, `?host=127.0.0.1#` manda só `127.0.0.1` (o `#` vira fragmento). Esse já era
  403, e o teste fica verde sem testar o bug.
- Evite `example.com:443` como controle: depende de DNS externo.

**Ver o vermelho.** `base.uri.noAllowlist`: 200 com porta e com `#`.

**Conferido em 2026-11-15.** As 7 variantes → 403; `juice-shop:3000` → 200
`{"verified":false,"host":"juice-shop:3000",…}`.

---

### 3. SCAN-01 (P0) · `ScanMotorTest`

**O que prova e por quê.** Que o motor completa a troca HTTP com um alvo `http://` em porta
não padrão. Sem isso (BUG-03), todo módulo "roda" sem resposta e o relatório parece normal.

**Preparar.** Nada.

**Pedido.** `GET /scan?url=http://juice-shop:3000/&active=false`, Bearer qa-pro,
`Accept-Language: pt-BR`. Leva ~20 s. Deixe o timeout do RestAssured folgado, se tiver
configurado algum.

**Afirmar.**
- 200 e **`httpStatus` = 200**. Esta é a asserção que prova o caso.
- Todo valor de `moduleStatus` = `OK`, **fora `CERT_TRANSPARENCY` e `CVE`**. Hoje são 15
  módulos; afirme "nenhum diferente de OK entre os outros", não a contagem.

**Armadilhas.**
- **CT e CVE podem sair `ERROR` sem o caso ter falhado** (desde o fix do BUG-16,
  2026-11-22). Os dois dependem de serviço de fora (crt.sh/certspotter e NVD) e marcam
  `ERROR` quando ele não responde. No Docker o crt.sh falha em parte das rodadas (502), e o
  certspotter sempre dá 403. O resultado traz então a nota "Resultado parcial — não
  concluíram: Certificate Transparency". Não é o que o SCAN-01 testa: deixe os dois fora.
- Alvo que não existe ou não responde não chega a laudo: dá 422 (é o SCAN-13). O
  `httpStatus` 200 continua sendo a prova de que o alvo respondeu.
- `openPorts: []` é esperado (a 3000 não está na lista de portas de risco). Não afirme
  porta aberta.

**Ver o vermelho.** Não há imagem antiga à mão. Para ver a asserção falhar, troque o alvo
uma vez por `http://juice-shop:3999/` (porta fechada). Desde o fix do BUG-16 a resposta é
**422** `TARGET_UNREACHABLE` (antes era 200 com `httpStatus` 0). Quebra já o "status 200".

**Conferido em 2026-11-15 e 2026-11-22.** `httpStatus` 200, 15 módulos OK, 22 s. Em
2026-11-22, `httpStatus` 200 nas duas rodadas: numa, os 15 OK; na outra,
`CERT_TRANSPARENCY` `ERROR` (crt.sh 502). `juice-shop:3999` → 422.

---

### 4. SCAN-03 (P0) · `ScanAtivoJuiceShopTest`

**O que prova e por quê.** Que o modo ativo acha as duas falhas clássicas de entrada: o
erro de banco que vaza com uma aspa (SQLi) e o parâmetro refletido sem escape (XSS). O
controle prova que a sonda de XSS não marca qualquer reflexão. É o caso que justifica o
modo ativo existir.

**Preparar.**
- Recriar `wiremock` e `backend` (seção 0).
- Token do **qa-enterprise**: é o único com bypass de posse (equipe da plataforma). O qa-pro
  leva 403 `ACCOUNT_DOMAIN_NOT_VERIFIED` no ativo, de propósito (DOM-01).

**Pedido e afirmar.** Separe o teste atual em três. Todos com `active=true`:

| Teste | `url` | Afirmar |
|---|---|---|
| SQLi | `http://juice-shop:3000/rest/products/search?q=apple` | `dbErrorLeakageSuspected` true; issue `DB_ERROR_LEAKAGE_SUSPECTED` (HIGH) |
| XSS | `http://eco-mock:8080/busca?q=apple` | `reflectedXssSuspected` true; issue `REFLECTED_XSS_SUSPECTED` (HIGH) |
| XSS, controle | `http://eco-escapado-mock:8080/busca?q=apple` | `xssProbePerformed` true **e** `reflectedXssSuspected` false; nenhuma issue `REFLECTED_XSS_SUSPECTED` |

- Em todos, antes das flags: `url` = a URL pedida. Era a proteção contra o BUG-17, hoje
  corrigido; continua sendo a melhor primeira asserção.
- No controle, o `xssProbePerformed` true é o que separa "a sonda rodou e viu o escape" de
  "a sonda nem rodou". Sem ele, o false passa à toa.

**Armadilhas.**
- O teste atual afirma XSS **e** SQLi no Juice Shop. A parte de XSS está errada ali, e o
  produto está certo: o `/rest/products/search` não ecoa o `q` no servidor (o XSS de busca
  do Juice Shop é DOM, no navegador). Lá, `reflectedXssSuspected` é false.
- **Cache:** até o fix do BUG-17 (2026-11-18), um ativo noutro caminho do Juice Shop até
  2 min antes entregava o resultado dele ao SQLi (`url` errada, SQLi false, 9 ms). Hoje só
  o mesmo endereço com a mesma conta acerta o cache. O SCAN-12 cobre esse cenário.
- O stub responde só em `/busca` e só para os dois hosts. Outro caminho dá 404 e
  `inputSurfaceDetected` false, e aí as sondas nem rodam.
- Notas em pt-BR (se for afirmar): "Possível exposição de erro de banco (modo ativo): -15" e
  "Suspeita de Reflected XSS (marcador refletido): -25".

**Ver o vermelho.** O controle é o próprio vermelho da sonda: o mesmo teste do XSS
apontado para `eco-escapado-mock` falha (false).

**Conferido em 2026-11-15.** SQLi true (XSS false ali); `eco-mock` → XSS true, HIGH, -25;
`eco-escapado-mock` → `xssProbePerformed` true, XSS false, sem issue. O diário do WireMock
mostra a sonda chegando nos dois (`/busca?q=applecyberaudit<id><">`).

**Conferido de novo em 2026-11-25** (Backend `11fd610`). A tabela inteira, com `url` = a
pedida nos três e as duas notas acima. Tempos: SQLi 21 s, XSS 22 s, controle 5 s. qa-pro no
ativo → 403 `ACCOUNT_DOMAIN_NOT_VERIFIED`.

---

### 5. AUTH-05 (P1) · `ApiKeyRevogadaTest`

**O que prova e por quê.** Que uma chave revogada perde o acesso na hora. O 401 da revogada
só vale se a **mesma** chave deu 200 antes. Sem esse controle, o teste não distingue
"revogação funciona" de "API key quebrada", que era exatamente o BUG-01.

**Preparar.** Nada. Conta qa-pro.

**Pedido e afirmar**, em sequência no mesmo teste:
1. `POST /api-keys` `{"name":"<único por execução>"}`, Bearer → **201**; guarde `id` e
   `plainKey` (`ca_` + 32 hex, só aparece nesta resposta).
2. `GET /api-keys` com header **`X-Api-Key: <plainKey>`**, sem Bearer → **200** (array).
3. `DELETE /api-keys/{id}`, Bearer → **204**.
4. O mesmo `GET` do passo 2 → **401** `{"error":"Autenticação necessária."}`.
5. Opcional: `DELETE` de novo → 409 "API key já revogada.".

**Armadilhas.**
- **O nome continua ocupado depois de revogar:** repetir um nome dá 409 "Já existe uma API
  key com este nome.". Use timestamp ou UUID no nome.
- Máximo de 10 chaves **ativas** por conta (passou disso → 402). Revogue tudo o que criar.
  O teste do jeito acima já faz isso.
- O qa-free não entra neste caso. Ele criava chave (BUG-18); depois do fix de 2026-11-17
  leva 402, e isso é o PLAN-03 (ficha 15).

**Ver o vermelho.** `base.uri.noAllowlist`: o passo 2 dá 401 (BUG-01). O controle positivo
pega o bug.

**Conferido em 2026-11-15.** 201 → 200 → adulterada 401 → 204 → 401 → 409.

**Conferido de novo em 2026-11-25** (Backend `11fd610`). 8081: 201 → 200 (array) →
adulterada 401 → 204 → 401 → 409 "API key já revogada." → mesmo nome 409. 8099: 201 → **401**
no passo 2 → 204. Achados da conferência:
- **O 401 só tem `error`** (`{"error":"Autenticação necessária."}`), sem `message`. Os 409
  são o contrário: o texto vem em `message`, e o `error` é `"409 CONFLICT"`.
- Na lista do passo 2, cada item tem o campo `plainKey`, mas `null`. A chave só vem na
  resposta do passo 1.
- O `GET /api-keys` com Bearer lista também as revogadas (`active` false). Não conte o total.
- **O 8081 e o 8099 usam o mesmo Postgres.** A chave criada num aparece no outro, e o limite
  de 10 ativas é um só.
- **Teste que falha no meio deixa a chave ativa.** No 8099 o passo 2 falha, e o `DELETE` do
  passo 3 nunca roda. Cada vermelho deixa uma chave ativa no qa-pro. Uma limpeza que roda
  mesmo com falha (`@AfterEach`) resolve.

---

### 6. AUTH-04 (P0) · `TotpReplayTest`

**O que prova e por quê.** Que um código TOTP vale uma vez. Quem observar um código (por
cima do ombro, num log, num proxy) não consegue abrir uma segunda sessão com ele.

**Preparar.**
- Dependência nova no `pom.xml` do RestAssured, escopo `test`:
  `dev.samstevens.totp:totp:1.7.1`. É a mesma família que o Backend usa (lá é o starter do
  Spring; aqui é a lib pura). Conceito: o pom é a lista de bibliotecas que o Maven baixa. Sem
  a linha, o `import` não compila. O jar já está no `~/.m2` (o Backend baixou), e a lib traz
  junto o `commons-codec`.
- **O pom tem dois blocos `<dependencies>`.** O de cima, logo depois das `<properties>`, é o
  do projeto: é nele que a linha entra. O de baixo fica dentro do `maven-surefire-plugin` e
  lista o que o plugin usa. Uma dependência `test` lá dentro nem deixa o Maven ler o pom:
  "dependency.scope ... must be one of [compile, runtime, system] but is 'test'" (conferido
  em 2026-11-26).
- Gerar o código: `DefaultCodeGenerator` com `HashingAlgorithm.SHA1`, método
  `generate(segredo, contador)`. O contador é `segundos desde 1970 / 30`, que é a janela
  de 30 s.
- **`generate` lança exceção checada** (`CodeGenerationException`). Conceito: em Java,
  quem chama um método que declara `throws` de uma exceção checada tem de tratá-la ou
  repassá-la. Sem isso, o código não compila ("unreported exception ... must be caught or
  declared to be thrown"). Num teste, o comum é repassar: `throws Exception` na assinatura
  do método. Se ela acontecer, o JUnit mostra como *error*.
- Segredo de teste: o do `env/seed.sql` (o mesmo do `totpSecret` do `cypress.config.js`). Ponha
  no `config.properties` (Regra 4: só valor de teste).
- Conta **qa-free** (login real, senha do seed). O UI-01 do Cypress já loga como qa-pro.

**Pedido e afirmar:**
1. `POST /auth/login` `{email, password}` → 200, `requires2fa` true, `token` (pré-auth).
2. `POST /auth/2fa/verify` com `Authorization: Bearer <pré-auth>` e
   `{"code":"000000","method":"TOTP"}` → **422**, `message` "Código TOTP inválido.".
3. Mesmo pré-auth, `{"code":"<N>","method":"TOTP"}` → **200**, com `token` de sessão.
4. Login de novo (pré-auth novo) e o **mesmo N** → **422**, `message` "Código TOTP já
   utilizado. Aguarde o próximo código no aplicativo.".
5. Sem `code` → 422 "Código TOTP inválido." (é o "sem código" da matriz).

**O que mais a resposta traz** (conferido em 2026-11-26, se quiser afirmar):
- passo 1: `user` null e `twoFactorMethods` `["TOTP"]`;
- passo 3: `requires2fa` false e `user.email` igual ao do qa-free;
- 422: o texto vem em `message`; o `error` é `422 UNPROCESSABLE_ENTITY`;
- o token pré-auth não abre sessão: `GET /auth/me` com ele dá **403**. Com o token do
  passo 3, dá 200.

**Armadilhas.**
- **A virada da janela não quebra o teste** (corrige o que esta ficha dizia em 2026-11-15).
  O backend aceita o código da janela atual, da anterior e da seguinte, para compensar
  relógio fora de hora. Medido: o código da janela anterior entra (200). O N gerado antes
  da virada continua valendo no passo 3, e o replay do passo 4 continua sendo do mesmo
  código. Não precisa esperar janela nenhuma.
- **Duas execuções na mesma janela de 30 s:** a segunda gera o mesmo N, que já foi usado, e
  o passo 3 dela leva 422 "já utilizado". Não é bug. Na janela seguinte o N é outro.
- **Throttle: 5 falhas seguidas → 429 por 15 min**, com "Muitas tentativas de verificação
  2FA". A contagem só zera com um sucesso, com os 15 min do bloqueio ou com
  `docker restart env-backend-1`: ela não expira sozinha.
  - Cada execução verde deixa 2 falhas na conta (passos 4 e 5). A próxima soma mais uma no
    passo 2 e zera no passo 3.
  - Enquanto o teste estiver quebrado antes do passo 3, cada execução soma 1 ou 2. Na
    terceira ou quarta, o passo 2 já leva 429.
  - Se aparecer o 429, é o throttle, não o seu código: reinicie o backend e rode de novo.
- Na CI, RestAssured → Newman → Cypress rodam no mesmo backend. Usuários diferentes evitam
  colisão de janela. Não troque para o qa-pro.

**Ver o vermelho.** `base.uri.noAllowlist`: o passo 4 dá 200 (BUG-04). Mesmo banco, mesmo
usuário.

**Conferido em 2026-11-15. Reconferido ao vivo em 2026-11-26** (Backend `11fd610`, qa-free):
os cinco passos com os status e mensagens acima. No 8099, o passo 4 dá 200 e os outros
quatro iguais. Depois da conferência, o backend do 8081 foi reiniciado e o throttle do
qa-free começa do zero.

---

### 7. SCAN-09 (P1) · `LaudoStubsTest`

**O que prova e por quê.** Que a análise de cookies lê os atributos de verdade e só cobra
de cookie de sessão. Antes (BUG-12), `secure_pref` saía como Secure, todo Laravel padrão
perdia -10 pelo `XSRF-TOKEN` sem HttpOnly (que nesse cookie é proposital) e `connect.sid`
não era reconhecido como sessão.

**Preparar.** Nada (stub `cookies-mock`).

**Pedido.** `GET /scan?url=http://cookies-mock:8080&active=false`, qa-pro, pt-BR.

**Afirmar.** Em `cookieIssues`, procurando **por `name`**:
- `PHPSESSID` com `risk` HIGH;
- `connect.sid` com HIGH;
- `secure_pref` com LOW **e** `secure` false;
- `visitante` com LOW;
- **nenhum** item `XSRF-TOKEN`.

Em `score.issues`, `INSECURE_COOKIES` com `severity` HIGH. Em `score.notes`, a nota de
cookies termina em `-10` ("Cookies com flags de segurança ausentes: -10").

**O que mais a resposta traz** (desde o BUG-13, conferido em 2026-11-26, se quiser afirmar):
cada item de `cookieIssues` tem `problems`, a lista de códigos do que falta. `PHPSESSID` →
`COOKIE_SEM_HTTPONLY` e `COOKIE_SEM_SAMESITE`; `connect.sid` → só `COOKIE_SEM_SECURE`.
O texto em `issues` (no mesmo item) depende do idioma; os códigos, não.

**Armadilhas.**
- A ordem da lista segue a dos headers e não é contrato: procure pelo nome, com o `find`
  da lição do SCAN-03.
- O ponto em `connect.sid` só atrapalha fora de aspas. Dentro do closure, como texto
  (`it.name == 'connect.sid'`), é um nome comum. Num caminho solto, o GPath leria
  `connect` e depois `sid`.
- A ausência do `XSRF-TOKEN` é asserção de ausência: afirme antes que `cookieIssues` não
  está vazia. Sem isso, um caminho errado (`null`) deixa o teste verde.
- O título ("2 cookie(s) com problemas de segurança") depende do idioma: afirme `id` e
  `severity`.
- Cache de 2 min por conta e endereço: rodar de novo nesse intervalo devolve o mesmo
  resultado, mais rápido. Não muda o contrato.

**Ver o vermelho.** O 8099 não serve aqui: ele não tem allowlist e barra o `cookies-mock`.
O vermelho do bug pede a imagem do commit `2a18641` (o último antes do fix do BUG-12),
onde sai `XSRF-TOKEN` HIGH e `INSECURE_COOKIES` MEDIUM. Sem buildar, inverta uma
expectativa uma vez para ver a mensagem de falha.

**Conferido em 2026-11-15. Reconferido ao vivo em 2026-11-26** (Backend `11fd610`, qa-pro,
pt-BR): exatamente o contrato. `cookieIssues` tem 4 itens (`PHPSESSID` HIGH, `secure_pref`
LOW com `secure` false, `visitante` LOW, `connect.sid` HIGH), nenhum `XSRF-TOKEN`;
`INSECURE_COOKIES` HIGH; nota "Cookies com flags de segurança ausentes: -10". Scan em 12 s.

---

### 8. SCAN-07 (P1) · `DnsFalsoTest`

**O que prova e por quê.** Que a régua do risco de spoofing de email segue o que o DMARC
faz de fato. `quarantine` com `pct` 100 já bloqueia o e-mail falso (LOW). `pct` parcial não
conta como aplicado. SPF `+all` faz o falso passar alinhado (HIGH). Antes (BUG-10), sair de
`p=none` para `quarantine` não mexia na nota.

**Preparar.** Nada (CoreDNS com a zona `dns-mock.test`).

**Pedido.** `GET /scan?url=http://<domínio>:8080&active=false`, qa-pro, pt-BR.
Parametrizado: `@CsvSource` com domínio e risco.

| Domínio | `emailSpoofingRisk` | Nota | Issue `DNS_EMAIL_SPOOFING` |
|---|---|---|---|
| `quarantine.dns-mock.test` | LOW | nenhuma | nenhuma |
| `quarantine-pct50.dns-mock.test` | MEDIUM | `…(email spoofing risk MEDIUM): -6` | MEDIUM |
| `reject-pct25.dns-mock.test` | LOW | nenhuma | nenhuma |
| `spf-mais-all.dns-mock.test` | HIGH | `…(email spoofing risk HIGH): -12` | HIGH |
| `dmarc-none.dns-mock.test` | MEDIUM | `…(email spoofing risk MEDIUM): -6` | MEDIUM |

Campos em `dnsSecurityResult`.

**Armadilhas.**
- **Primeiro afirme `dnsSecurityResult.lookupFailed` = false.** Se o CoreDNS não
  responder, o risco vira `UNKNOWN` sem nota, e "LOW sem nota" passaria à toa.
- O texto da nota vem do catálogo, nos dois idiomas igual ("DNS Security (email spoofing
  risk …)"), mas afirme pelo fim (`-6`/`-12`).
- **`@CsvSource` é novo nas suas classes** (até aqui só `@ValueSource`). Cada linha do CSV
  é uma execução; o JUnit separa os valores pela vírgula e entrega na ordem dos parâmetros
  do método. **Coluna vazia chega como `null`**, não como texto vazio: as linhas LOW não têm
  nota nem issue, e um `equalTo(severidade)` com `null` não é "ausência". Decida como o
  teste trata essas linhas: uma coluna a mais, ou dois métodos (com issue e sem issue).
- **As linhas LOW são asserções de ausência** (lição do SCAN-09): o id tem de ser exatamente
  `DNS_EMAIL_SPOOFING`, copiado da resposta. Um nome errado deixa as duas linhas LOW
  verdes para sempre.
- O Hamcrest combina matchers: `hasItem` aceita outro matcher dentro (`startsWith`,
  `endsWith`, `allOf`). Assim dá para procurar "a nota que começa com DNS Security" na lista
  `score.notes` sem depender da posição dela.
- O 8099 não serve: ele não tem allowlist e barra os domínios do DNS falso.

**Por que cada linha dá o que dá** (registros em `env/coredns/dns-mock.test.db`):
- `quarantine`: `p=quarantine`, sem `pct` → 100% das mensagens falsas vão para a quarentena.
  É o caso do bug: antes do fix saía MEDIUM, -6.
- `quarantine-pct50`: só metade vai para a quarentena; a outra metade chega à caixa de entrada.
- `reject-pct25`: pela RFC 7489, o que fica fora do `pct` de um `reject` cai em `quarantine`.
  Toda mensagem falsa é barrada de algum jeito → LOW.
- `spf-mais-all`: `+all` autoriza qualquer servidor. O e-mail falso passa no SPF e, por isso,
  até no `p=reject`. Antes do fix saía MEDIUM, -6. O `summary` cita o `+all`.
- `dmarc-none`: `p=none` não manda barrar nada.

**Ver o vermelho.** Imagem do commit `9f9e84e` (antes do BUG-10): `quarantine` sai MEDIUM.
Sem buildar, inverta uma expectativa uma vez (por exemplo, `quarantine` → MEDIUM).

**Conferido em 2026-11-15. Reconferido ao vivo em 2026-11-26** (Backend `11fd610`, qa-pro,
pt-BR): a tabela inteira, com `httpStatus` 200 e `lookupFailed` false nos cinco. Notas exatas:
"DNS Security (email spoofing risk MEDIUM): -6" e "DNS Security (email spoofing risk HIGH): -12".

---

### 9. SCAN-05 (P1) · `LaudoStubsTest`

**O que prova e por quê.** Que um CVE de **extensão** do PHP (o PHP é só a plataforma onde
ela roda) não vira CVE do PHP. Antes (BUG-08), o CVE-2013-2220 (PECL radius) tirava -6 de
todo site com PHP 8.3.36.

**Preparar.** Nada (stub `php-banner-mock`). Depende do **NVD de verdade** (internet do
container, sem API key).

**Pedido.** `GET /scan?url=http://php-banner-mock:8080&active=false`, qa-pro.

**Afirmar.**
- `techFingerprint.detectedVersions.PHP` = `8.3.36` (controle: a versão foi lida).
- `cveFindings` **contém** `CVE-2007-3205`. É a prova de que o NVD respondeu.
- `cveFindings` não contém `CVE-2013-2220`; nenhuma issue com `id` começando em `CVE_`;
  nenhuma nota com "CVE".

**`cveFindings` é uma lista de objetos** (corrige o que esta ficha deixava entender em
2026-11-15). Cada item tem `cveId`, `severity`, `cvssScore`, `description`,
`affectedSoftware`, `publishedDate` e `referenceUrl`. O id está em `cveId`: o caminho é
`cveFindings.cveId`. Um `hasItem("CVE-2007-3205")` direto em `cveFindings` compara o texto
com um objeto inteiro e nunca bate (e a negativa do `CVE-2013-2220` passaria sempre).

**Por que o `CVE-2007-3205` não vira issue nem nota:** o score só desconta CVE com CVSS
≥ 7.0 (HIGH/CRITICAL). Esse tem CVSS 5.0. O `CVE-2013-2220` do bug tinha a issue
`CVE_CVE_2013_2220`. Por isso a ausência de issue `CVE_*` e de nota "CVE" vem junto com a
ausência na lista, não no lugar dela.

**Armadilhas.**
- **O NVD oscila.** Numa rodada de 2026-11-15 veio `cveFindings: []`: o NVD levou 12 s, e o
  timeout do backend é 12 s. Com `[]`, as três negativas passam sem testar nada. Desde o fix
  do BUG-16 (2026-11-22), quando o NVD não responde, `moduleStatus.CVE` sai `ERROR` (antes
  dizia "OK").
- Saída recomendada: uma **pré-condição** com `Assumptions.assumeTrue(...)` do JUnit, de
  duas partes: `moduleStatus.CVE` = `OK` (todas as consultas ao NVD responderam) e
  `cveFindings` contém o `CVE-2007-3205` (a consulta do PHP voltou com dado).
  Sem elas, o teste sai **pulado** ("não deu para testar"), em vez de verde falso ou
  vermelho de rede. A alternativa é afirmar as duas como asserção comum e aceitar um
  vermelho de vez em quando por causa do NVD.
- **O `assumeTrue` pede um `boolean` do Java, não um matcher do RestAssured.** O
  `.body(...)` só afirma; ele não devolve o valor. Para a pré-condição, guarde a resposta
  (`.extract().response()`) e leia os campos com `path(...)`. Uma lista do JSON chega como
  `List` do Java, que tem `contains(...)`. As asserções vêm depois, sobre a resposta guardada
  (`resposta.then().body(...)`).
- Import: `org.junit.jupiter.api.Assumptions` (o `assumeTrue` estático). Teste pulado aparece
  como *skipped* no relatório e na contagem da suíte.
- Combine matchers como no SCAN-07: "nenhum id começando em `CVE_`" é `not(hasItem(...))`
  com um `startsWith` dentro.
- Não fixe a lista inteira de CVEs nem o score: o NVD muda.
- Cache: a rodada vazia fica guardada por 2 min. Rodar de novo logo em seguida devolve o
  mesmo vazio.

**Ver o vermelho.** Imagem do commit `6fd3a95` (o último antes do fix do BUG-08):
`CVE-2013-2220` na lista e a issue `CVE_CVE_2013_2220`.

**Conferido em 2026-11-15.** PHP 8.3.36. Rodada 1: `[]` com CVE "OK". Rodada 2 (2 min
depois): `["CVE-2007-3205"]`. Sem issue nem nota de CVE nas duas. Em 2026-11-22:
`moduleStatus.CVE` OK e `["CVE-2007-3205"]`. **Reconferido ao vivo em 2026-11-26** (Backend
`11fd610`, qa-pro, pt-BR, scan em 4,6 s): PHP `8.3.36`, `moduleStatus.CVE` OK, `cveFindings`
com um item, `cveId` `CVE-2007-3205` (CVSS 5.0, `affectedSoftware` "PHP 8.3.36"); sem issue
`CVE_*` e sem nota com "CVE". (As listas entre colchetes acima são os `cveId`, não o formato.)

---

### 10. SCAN-08 (P2) · `LaudoStubsTest`

**O que prova e por quê.** Que HSTS ausente custa -10 mas é rotulado MEDIUM. O HIGH
acionava o piso de risco, e um site nota 90 sem outro achado saía "risco médio" (BUG-11).

**Pedido.** `GET /scan?url=http://sem-hsts-mock:8080&active=false`, qa-pro, pt-BR.

**Afirmar.** `headers["Strict-Transport-Security"]` = `MISSING`; issue `HSTS_MISSING` com
`severity` MEDIUM; nota de HSTS terminando em `-10` ("HSTS ausente: -10").

**Armadilhas.**
- O piso de risco em si não dá para testar aqui: o alvo sem HTTPS já leva o risco a HIGH
  (SSL inválido -35 e CSP ausente HIGH). Ele está coberto no Backend
  (`HstsAusenteRotuloTest`). Não afirme `score.score` nem `riskLevel`.
- **Chave com hífen no GPath** (corrige o que esta ficha dizia em 2026-11-15): no RestAssured
  5.5 deste projeto, `headers.'Strict-Transport-Security'` e `headers.Strict-Transport-Security`
  funcionam os dois, no `JsonPath` e no `.body()` (conferido em 2026-11-27 contra o 8081). As
  aspas são opcionais; elas deixam explícito que o hífen faz parte do nome.
- **"Termina em -10" não basta** (lição do SCAN-07): "CSP ausente: -10" também termina em
  `-10`. Afirme a nota inteira ("HSTS ausente: -10", em pt-BR) ou amarre o começo e o fim.
- Os seis headers de segurança saem `MISSING` neste stub. A afirmação do caso é só a do HSTS.

**Por que MEDIUM e não HIGH.** Um achado HIGH aciona o piso de risco: a nota pode ser 90,
mas o risco não fica abaixo de MEDIUM. Rotular o HSTS ausente como HIGH (BUG-11) deixava
"risco médio" um site bom que só esquecera o HSTS. O desconto de -10 continua.

**Ver o vermelho.** Imagem do commit `dc1c999` (o último antes do fix do BUG-11, `2a18641`):
`HSTS_MISSING` HIGH. Sem buildar, inverta uma expectativa uma vez. O 8099 não serve: ele
barra o stub.

**Conferido em 2026-11-15.** `MISSING`, MEDIUM, "HSTS ausente: -10". **Reconferido ao vivo
em 2026-11-27** (Backend `11fd610`, qa-pro, pt-BR, scan em 13 s): `headers` com
`Strict-Transport-Security` = `MISSING`, `HSTS_MISSING` MEDIUM, nota "HSTS ausente: -10".
Score 32, `riskLevel` HIGH (pelos outros achados).

---

### 11. SCAN-11 (P2) · `LaudoStubsTest`

**O que prova e por quê.** Que o texto do header sai do catálogo, no idioma do laudo. Antes
(BUG-15), "max-age=0 deletes HSTS" estava escrito no código e saía em inglês num laudo em
português.

**Pedido.** `GET /scan?url=http://textos-mock:8080&active=false`, qa-pro, duas vezes: com
`Accept-Language: pt-BR` e com `en`.

**Afirmar.** `headers["Strict-Transport-Security"]` = `WEAK (max-age=0 apaga o HSTS)` em
pt-BR e `WEAK (max-age=0 deletes HSTS)` em en.

**Armadilhas.** **Correção do HANDOFF:** não precisa reiniciar o backend entre os dois
idiomas. O idioma faz parte da chave do cache (conferido hoje: en → pt-BR → en, sem
restart, cada um no seu idioma). Afirme só o valor do header.
- **Formato natural:** `@CsvSource` com duas colunas (idioma, texto esperado), como no
  SCAN-07. Os parênteses e os espaços do meio não atrapalham o CSV; só uma vírgula dentro do
  texto pediria aspas simples em volta do valor.
- **O idioma tem de vir do parâmetro.** Os outros métodos da classe mandam
  `Accept-Language` fixo em pt-BR. Copiado sem trocar pelo parâmetro, a linha `en` falha
  (pelo menos fica vermelha, e não verde falso).
- `equalTo` compara a frase inteira, com os parênteses: copie da resposta.
- O título da issue e a nota também mudam com o idioma (`HSTS_WEAK` "Strict-Transport-Security
  fraco" / "Weak Strict-Transport-Security"; "HSTS fraco: -5" / "Weak HSTS: -5"). O caso é só o
  texto do header.

**Por que cada linha pega o bug.** Antes do fix o texto estava escrito no código, em inglês: a
linha pt-BR fica vermelha. Se o idioma saísse da chave do cache, a segunda linha receberia o
texto da primeira e ficaria vermelha também.

**Ver o vermelho.** Imagem do commit `4555c80` (o último antes do fix do BUG-15, `d0f9594`):
"WEAK (max-age=0 deletes HSTS)" nos dois idiomas. Sem buildar, troque o texto esperado de uma
linha. O 8099 não serve: ele barra o stub.

**Conferido em 2026-11-15.** Os dois valores. **Reconferido ao vivo em 2026-11-27** (Backend
`11fd610`, qa-pro, pt-BR → en → pt-BR sem restart): "WEAK (max-age=0 apaga o HSTS)" e
"WEAK (max-age=0 deletes HSTS)"; a terceira chamada voltou do cache em 60 ms, ainda em pt-BR.

---

### 12. SCAN-10 (P2) · `LaudoStubsTest`

**O que prova e por quê.** Que achado LOW custa no máximo 2. Antes (BUG-14), versão
exposta, robots.txt e Referrer-Policy ausente custavam 5 cada, o mesmo que um
X-Frame-Options ausente (MEDIUM).

**Pedido.** `GET /scan?url=http://pesos-mock:8080&active=false`, qa-pro, **pt-BR**.

**Afirmar.** Cada nota procurada pelo começo, com o final exato:

| Começo da nota | Final | Issue (`severity` LOW) |
|---|---|---|
| `Versão de software exposta` | `: -2` | `SERVER_VERSION_EXPOSED` |
| `Paths sensíveis em robots.txt` | `: -2` | `SENSITIVE_ROBOTS_PATHS` |
| `Referrer-Policy ausente` | `: -1` | `REFERRER_POLICY_MISSING` |
| `Permissions-Policy ausente` | `: -1` | `PERMISSIONS_POLICY_MISSING` |
| `security.txt ausente` | `: -1` | `SECURITY_TXT_MISSING` |

**Armadilhas.** "Sem WAF" (-1) não aparece: a detecção de WAF não roda no passivo. Fica
coberto no Backend. As notas não têm `id`, e o texto muda com o idioma: sem o
`Accept-Language` fixo, o teste quebra.
- **Começo e fim amarrados** (lições do SCAN-07 e do SCAN-08): `: -1` termina três notas e
  `: -2` termina duas. Só o final não diz de qual nota é.
- A nota da versão é mais longa que o começo da tabela: "Versão de software exposta
  (Server/X-Powered-By): -2". Por isso, começo + fim, não a frase inteira.
- **Cinco linhas pedem `@CsvSource`** (começo, final, id da issue). Cada linha refaz o mesmo
  scan: a primeira leva uns 22 s, as outras voltam do cache em menos de 1 s (mesma conta,
  endereço, modo e idioma).
- **Id da linha dentro do closure:** o RestAssured tem `withArgs` (`io.restassured.RestAssured`).
  Você escreve `%s` no caminho, `"score.issues.find { it.id == '%s' }.severity"`, e passa
  `withArgs(id)` antes do matcher. Conferido em 2026-11-27; com um id que não existe, a falha
  mostra o caminho já preenchido e `Actual: null`. A outra saída é montar o caminho somando
  strings, cuidando das aspas simples em volta do id.
- O acento em "Versão" e "sensíveis" funciona: o pom já declara o código-fonte em UTF-8.
- Num ambiente muito lento, o `robots.txt` do `pesos-mock` pode passar do limite da sonda, e o
  `SENSITIVE_ROBOTS_PATHS` não sai. Desde o fix do BUG-23 (2026-12-18) dá para ver isso:
  `moduleStatus.ROBOTS` sai `ERROR`. É o ambiente, não o teste.
- Neste ambiente sai também a nota "⚠ Resultado parcial — não concluíram: Certificate
  Transparency" (o crt.sh não responde no Docker). Não é do caso.

**Por que LOW custa no máximo 2.** Antes do fix, versão exposta, robots.txt e Referrer-Policy
ausente custavam 5 cada, o mesmo que um X-Frame-Options ausente (MEDIUM). Higiene pesava
como falha média.

**Ver o vermelho.** Imagem do commit `6a78573` (o último antes do fix do BUG-14, `4555c80`):
versão, robots.txt e Referrer-Policy com `-5`. Sem buildar, troque o final de uma linha
(por exemplo `-2` → `-5`). O 8099 não serve: ele barra o stub.

**Conferido em 2026-11-15.** As cinco notas e as cinco issues. **Reconferido ao vivo em
2026-11-27** (Backend `11fd610`, qa-pro, pt-BR, scan em 22 s): as cinco notas com os finais da
tabela e as cinco issues LOW. Score 48, MEDIUM (pelo SSL e pelo HSTS, fora do caso).

---

### 13. SCAN-06 (P2) · `DnsFalsoTest`

**O que prova e por quê.** Que o DKIM só conta quando há chave publicada de verdade, e que
a Hostinger é reconhecida. Antes (BUG-09), qualquer TXT contava, até chave revogada
(`p=` vazio) e registro curinga.

**Pedido.** `GET /scan?url=http://<domínio>:8080&active=false`, qa-pro.

**Afirmar**, nesta ordem (tudo em `dnsSecurityResult`):
1. `lookupFailed` false.
2. Controle: `spfRecord` igual a `v=spf1 include:_spf.mail.hostinger.com ~all`. Os três
   domínios têm esse mesmo SPF, então ele pode ser fixo, sem coluna no CSV. **Ele pega menos
   do que parece**: ver a segunda armadilha.
3. A tabela:

| Domínio | `dkimHintFound` | `dkimSelector` | O que a linha prova |
|---|---|---|---|
| `dkim-hostinger.dns-mock.test` | true | `hostingermail-a` | A Hostinger é reconhecida e o seletor escolhido é o que tem chave. Os três seletores são CNAME para a zona do provedor, onde só o `-a` tem `p=` preenchido |
| `dkim-revogado.dns-mock.test` | false | `NOT_DETECTED` | Chave revogada (`v=DKIM1; p=`) não conta. Os três seletores existem, mas nenhum tem chave |
| `dkim-curinga.dns-mock.test` | false | `NOT_DETECTED` | Um TXT curinga não conta como DKIM. Com `*.dkim-curinga TXT "v=spf1 ..."`, todo seletor sondado "existe" |

**Armadilhas.**
- `dkim-revogado` e `dkim-curinga` não têm DMARC, então saem com spoofing HIGH. É
  esperado e não é deste caso: não afirme risco nem score em nenhum dos três (o risco é do
  SCAN-07).
- **As linhas 2 e 3 esperam "nada encontrado", que é o mesmo resultado de qualquer domínio
  sem DKIM.** É a mesma lição do SCAN-07 e do SCAN-10: uma asserção de ausência precisa de
  algo que prove que o scan olhou o lugar certo. Medido na revisão (2026-11-28), trocando o
  domínio da linha 3:
  - Host fora da zona (`cookies-mock`): vermelho, mas no `lookupFailed` (sai true), não no
    `spfRecord`. Quem segura esse caso é o `lookupFailed`.
  - `quarantine.dns-mock.test`: **continua verde, mesmo com o controle do `spfRecord`.** Seis
    dos oito domínios da zona têm o mesmo SPF da Hostinger; só o `reject-pct25` e o
    `spf-mais-all` têm outro. Esta ficha dizia que essa troca ficaria vermelha: estava errado.
  - Um controle só separa os domínios se o valor dele mudar de um para o outro. Os que mudam:
    `dmarcPresent` é false só no `dkim-revogado` e no `dkim-curinga` (os cinco do SCAN-07 e
    o `dkim-hostinger` têm DMARC), e `mxRecords` tem 2, 1 e 0 registros nos três domínios
    deste caso (os cinco do SCAN-07 têm 1). É opcional: o defeito do código já dá vermelho
    sem isso. O controle só protege contra um domínio errado no CSV ou uma zona alterada.
- **Afirme os dois campos com `equalTo`.** Para a linha 3, o vermelho de verdade (antes do
  fix) sai com `dkimHintFound` true e um seletor qualquer da lista. Um
  `not(equalTo("NOT_DETECTED"))` na linha 1 aceitaria qualquer seletor; o `hostingermail-a`
  exato é o que prova a escolha certa.
- **Tipo da coluna.** `dkimHintFound` é booleano no JSON. Declare o parâmetro como
  `boolean`: o JUnit converte o texto `true` do CSV sozinho. Com `String`, o
  `equalTo("true")` falha com `Expected: "true"` e `Actual: true`. As aspas no Expected são
  a pista.
- Cabe no `DnsFalsoTest` com um `@ParameterizedTest` e um `@CsvSource` de três linhas, no
  mesmo molde do SCAN-07 (o domínio sem `http://`, o teste monta a URL).
- Cache de 2 min por URL: uma rodada em cerca de 2 s é cache. Para scans novos,
  `docker restart env-backend-1`. Scan novo leva de 1 a 14 s por linha (medido hoje).

**Ver o vermelho.**
- Na imagem do commit `7b3236d` (o último antes do fix, `9f9e84e`) **só as linhas 1 e 3
  ficam vermelhas.** Ali a lista de seletores ainda não tinha os da Hostinger, então
  ninguém sondava o `hostingermail-a`. A linha 1 sai false e `NOT_DETECTED`; a linha 3 sai
  true, porque qualquer TXT contava e o curinga responde a todos. **A linha 2 fica verde
  nessa imagem**: sem sondar os seletores da Hostinger, a chave revogada nunca era lida. O
  defeito do `p=` vazio só aparece quando os seletores entram sem a checagem da chave, e
  os dois entraram no mesmo commit. A imagem é opcional e trabalhosa (ver §0): peça que eu
  preparo.
- Sem imagem, para ver cada linha saber falhar: troque o `true, hostingermail-a` da linha 1
  com o `false, NOT_DETECTED` da linha 2. As duas ficam vermelhas no `dkimHintFound`
  (medido em 2026-11-28). A troca do domínio da linha 3 por `quarantine.dns-mock.test` fica
  **verde** com o `spfRecord` como controle (ver as armadilhas).

**Conferido em 2026-11-15 e de novo ao vivo em 2026-11-27,** no 8081 com scans novos: os
três domínios batem com a tabela, `lookupFailed` false e o mesmo `spfRecord` nos três. O
`dkim-hostinger` sai com spoofing LOW (tem DMARC quarantine); os outros dois saem com HIGH.
O comportamento antes do fix foi lido no código do `7b3236d`: a sonda contava
`records.length > 0` e a lista não tinha `hostingermail-*`.

---

### 14. UI-04 (P2) · `ui-04-dmarc.cy.js`

**O que prova e por quê.** Que o card DMARC mostra a política do registro
(`p=quarantine; pct=50`), não o nível que o Backend atribuiu. Antes (BUG-15) saía
"p=medium", valor que não existe no DMARC, logo abaixo de um resumo que dizia o contrário.

**Preparar.** Nada. A imagem do `frontend` que está no ar (criada em 2026-11-24) já tem o
fix do BUG-15 (`c7006bc`, de 2026-11-15). Backend no 8081.

**Passos.**
- Entrar como no UI-02: `cy.task('forgeToken', …)` e o token no `localStorage`
  (`Cypress.env('tokenKey')`) antes de carregar. **Não precisa de login real nem de 2FA.**
  Esse caminho também evita colidir com a janela TOTP do UI-01.
- Prender a requisição de scan antes de clicar: a tela chama
  `POST /scan/async?url=…&active=false&refresh=true&notify=false` (202) e depois consulta
  `GET /scan/async/<id>` até terminar.
- **Limpar o campo de URL** e digitar `http://quarantine-pct50.dns-mock.test:8080`.
- Clicar em "◈ Scan", esperar a nota ("/100", com o mesmo timeout de 60 s do UI-02) e clicar
  em **Reconnaissance** no menu lateral.
- Ler o valor logo abaixo do título "DMARC".

**Afirmar.**
1. O `url` da requisição de scan, **decodificado**, igual a
   `http://quarantine-pct50.dns-mock.test:8080` (ver armadilhas).
2. A nota "/100" visível.
3. No card: o elemento logo depois do título "DMARC" com o texto exato
   `p=quarantine; pct=50`. Texto exato já exclui o `p=medium` de antes do fix; um
   `not.contain('p=medium')` no mesmo elemento é opcional.

**Armadilhas.**
- **O campo abre com "github.com" escrito** (valor inicial do Frontend, não placeholder). O
  `.type()` do Cypress digita no fim. Medido hoje na tela, sem limpar: o pedido sai com
  `url=github.comhttp://quarantine-pct50.dns-mock.test:8080`, o Backend responde 422 e a
  tela mostra "⚠ O domínio github.comhttp não foi encontrado no DNS. Confira o endereço
  digitado.", sem nota. Desde o fix do BUG-16 isso dá vermelho, não verde falso, mas só depois
  dos 60 s de espera da nota. Use `.clear()` antes de digitar. É o que quebra o UI-02 (abaixo).
- **Medido na revisão do spec do dono (2026-11-28), a tela troca de página depois de
  carregar.** Ela sempre abre na Home, que tem um campo de URL com o mesmo placeholder do
  Scanner. Quando o `/auth/me` responde, um usuário logado é levado ao Scanner
  (`App.tsx`, efeito `landingDecidedRef`). Um `cy.get('input').first()` logo depois do
  `visit` às vezes pega o campo da **Home**, que some no meio do `.type()` ("the page updated
  as a result of this command… no longer attached to the DOM"). Falhou 1 vez a cada 3 a 7
  execuções; esperar o `/auth/me` também falhou (1 em 9). **Espere algo que só existe no
  Scanner antes de tocar no campo:** com `cy.contains('button', 'PDF').should('be.visible')`,
  10 de 10 verdes. O "Sair" não serve: existe antes da troca, e no tamanho de tela do Cypress
  (1000x660) fica escondido.
- **Login forjado: chave e e-mail do `Cypress.env`.** A chave do `localStorage` é
  `Cypress.env('tokenKey')` (`cyberaudit.token`) e o e-mail, `Cypress.env('emailPro')`
  (`qa-pro@cyberaudit.test`). Com qualquer um dos dois errado, a tela fica de visitante
  (com o e-mail errado, `/auth/me` dá 401). O `forgeToken` só lê `email` e `userId`; um
  `role` passado é ignorado. Gravar o token por `cy.window()` antes do `cy.visit` funciona,
  assim como o `onBeforeLoad` do UI-02.
- **`cy.contains('button, a', 'Scan')` clica em "Scanner"**, o botão do menu, que vem antes
  no DOM e também contém "Scan". O scan nunca sai. Use o texto inteiro, `'◈ Scan'`.
- **`.contains()` aceita pedaço do texto:** `.contains('p=quarantine')` também passa
  (medido). Para o texto exato, `have.text` no elemento do valor.
- **`have.text` sobre vários elementos junta os textos.** `.parent().find('div, span, p')`
  devolve o título e o valor, e o `have.text` compara `DMARCp=quarantine; pct=50` (medido,
  vermelho sempre). Do título, `.next()` é só o valor: com ele, 6 de 6 verdes; `pct=100`
  e o texto cortado `p=quarantine` ficam vermelhos.
- **A URL bruta da requisição vem codificada:** `url=http:%2F%2Fquarantine-pct50…` (as
  barras viram `%2F`, os dois-pontos não). Por isso:
  - `include('http://quarantine…')` na URL bruta **falha mesmo com o alvo certo**;
  - `include('quarantine-pct50.dns-mock.test:8080')` **passa mesmo com o campo sujo**,
    porque o host com a porta também está dentro de `github.comhttp:%2F%2F…`.
  O certo é decodificar o parâmetro e comparar inteiro. O `URL` do próprio JavaScript faz
  isso: `new URL(<url da requisição>).searchParams.get('url')` devolve
  `http://quarantine-pct50.dns-mock.test:8080` (conferido no Node para os dois casos).
- **"DMARC" aparece duas vezes na tela.** O primeiro é o resumo do módulo ("SPF e DMARC
  publicados, mas o DMARC não manda barrar…"), que vem antes do card. O segundo é o título
  do card. Um `cy.contains('DMARC')` pega o primeiro, e o valor lido ao lado sai errado. Ache
  o título pelo texto inteiro (regex com `^` e `$`); o valor é o elemento irmão logo
  depois dele. O card não tem classe, id nem `data-cy`: o texto é o único ponto de apoio.
- **Não afirme o selo "✓ OK" do card.** Ele só diz que o DMARC está publicado (no
  `App.tsx`, o card usa `present: dmarcPresent` e `warn: false`), e não faz parte do contrato.
- Asserção de ausência sozinha (`not.contain('p=medium')`) num elemento errado é verde para
  sempre: por isso o texto exato vem primeiro, no mesmo elemento.

**Ver o vermelho.**
- O de verdade pede o `frontend` buildado no commit `d99c460` (o último antes do fix
  `c7006bc`): o card sai `p=medium`. É opcional e trabalhoso (§0); peça que eu preparo.
- Sem imagem: tire o `.clear()` uma vez. A asserção da requisição fica vermelha na hora, com
  `github.comhttp://…`, sem esperar os 60 s. Depois, espere `pct=100` no card em vez de
  `pct=50`: tem de ficar vermelho no texto do card.

**Conferido em 2026-11-15 e de novo na tela em 2026-11-28** (navegador embutido, token
forjado como no `forgeToken`, Frontend do 8090). Campo limpo, scan com 202, nota na tela,
Reconnaissance, card "DMARC / p=quarantine; pct=50" e nenhum `p=medium` na página. Sem
limpar o campo, 422 com o aviso acima.

**Observação fora do caso.** O selo "✓ OK" do card fica logo abaixo do resumo dizendo que o
DMARC não manda barrar, e o módulo mostra "SPOOFING: MEDIUM". Pode ser defeito de texto
parecido com o BUG-15. Se o dono achar que é, vira lateral; não entra no UI-04.

---

### 15. PLAN-03 (P1) · acrescentado em 2026-11-17

**O que prova e por quê.** Que a API key, recurso de plano pago, não sai de graça. A trava
antiga decidia pelo papel, e todo cadastro é OWNER da própria conta, então qualquer FREE
passava (BUG-18).

**Preparar.** Nada. Contas qa-free e qa-pro, token forjado (`emailFree`/`userIdFree` e
`emailPro`/`userIdPro` no `config.properties`). O gerador de token dos testes hoje só faz o
qa-pro; para o qa-free ele precisa receber e-mail e id (é a sugestão do `tokenPara` no
`TestConfig`, na §13 do HANDOFF).

**Pedido e afirmar.** `POST /api-keys` com corpo `{"name":"<único>"}`.
1. qa-free → **402** e `message` igual a `API Keys requerem plano PRO ou Empresa.` (com o
   ponto).
2. Controle, qa-pro, **o mesmo pedido** (outro nome único) → **201**, `plainKey` presente e
   começando com `ca_`, `active` true. Guarde o `id`.
3. `DELETE /api-keys/{id}` com o qa-pro → **204**.

O controle prova que o 402 do passo 1 vem do plano, e não de pedido ou API key quebrados.

**Armadilhas** (medidas em 2026-11-28).
- **O 402 tem dois donos.** O limite de 10 chaves ativas por conta também responde 402, com
  `Limite de 10 API keys ativas atingido.`. Um teste que só confere o status não sabe qual
  dos dois recebeu. **Afirme a `message`.** No vermelho do 8099 isso pesa: cada execução
  vermelha deixa uma chave ativa no qa-free, e com 10 o 8099 passa a dar o 402 do limite.
  Um teste só de status ficaria verde num backend com o bug.
- **No FREE, a trava de plano vem antes de tudo.** `POST` sem `name` também dá 402 no
  qa-free. O passo 1 sozinho não prova que o corpo está certo; quem prova é o controle, que
  manda o mesmo corpo e recebe 201.
- **Nome único de verdade.** Repetir um nome dá **409** (`Já existe uma API key com este
  nome.`), **mesmo de chave já revogada**. Nome fixo passa na 1ª execução e quebra na 2ª.
  Use algo que muda a cada execução (um UUID ou o horário).
- **Revogue a chave do controle num `@AfterEach`**, como no AUTH-05. Se o teste falhar
  entre o 201 e o `DELETE`, a chave fica ativa no qa-pro e, com 10, o controle passa a
  dar 402 de limite. Hoje o qa-pro tem 0 ativas de 20.
- **Medido na revisão do teste do dono (2026-11-28):**
  - Um gerador de token que ignora os parâmetros e sempre monta o qa-pro faz o passo 1
    rodar como PRO: 201 em vez de 402, e **cada execução deixa uma chave ativa no qa-pro**
    (a do passo 1 não tem limpeza). Confira o `sub` do token do passo 1.
  - `DELETE` com a barra faltando (`"/api-keys" + id`) dá **401**, não 404: o caminho não
    existe e cai na regra de "precisa autenticar". O `@AfterEach` revogou a chave mesmo
    assim. Com path param (`.delete("/api-keys/{id}", id)`) não tem como esquecer a barra.
  - **`"/api-keys/{id}" + id` não é path param.** Com `+` o id vira texto colado depois do
    `{id}`, e o RestAssured não tem valor para o marcador: *error* com "Invalid number of
    path parameters. Expected 1, was 0." O valor vai depois da vírgula, como argumento. No
    `@AfterEach`, o mesmo erro é engolido pelo `catch` vazio e a chave fica ativa.
  - Asserção que falha no bloco do 201 (`plainKey`, `active`) acontece antes do
    `.extract()`: o `id` não chega à variável e o `@AfterEach` não tem o que revogar
    (medido: uma chave ativa a mais). Fechar isso pede extrair a resposta primeiro e afirmar
    depois.
- `plainKey` é segredo de verdade, mesmo de teste: não imprima no log nem no relatório.
  Afirme o formato (`startsWith("ca_")`), não o valor.

**Ver o vermelho.** `base.uri.noAllowlist` (8099, imagem de antes do fix): qa-free → **201**
com `plainKey`. Esse 201 cria uma chave ativa no qa-free (o 8099 usa o mesmo banco do
8081). Revogue depois: `DELETE /api-keys/{id}` com o qa-free funciona no 8099, ou me peça
que eu limpo. **Não rebuildar o 8099** antes do AUTH-05 do Postman (ficha 23).

**Conferido em 2026-11-17 e de novo ao vivo em 2026-11-28.**
- 8081, qa-free: 402 `{"message":"API Keys requerem plano PRO ou Empresa.","error":"402
  PAYMENT_REQUIRED"}`.
- 8081, qa-pro: 201 com `id`, `name`, `keyPrefix` (`ca_` + 8), `active` true e `plainKey`
  (35 caracteres, começa com `ca_`); `DELETE` 204; o mesmo nome de novo, 409.
- 8099, qa-free: 201 (vermelho), e `DELETE` 204 na limpeza.
- Depois da conferência: qa-free 0 ativas de 7, qa-pro 0 ativas de 20.

---

### 16. PLAN-04 (P1) · acrescentado em 2026-11-17

**O que prova e por quê.** Que o gate de CI não é uma porta dos fundos para a cota e para
o plano. O gate roda um scan inteiro, e antes do fix pulava as travas do `/scan`. Com a
cota do dia gasta, o `/scan` dava 402 e o gate seguia dando 200. Numa conta FREE, o ativo
pulava o "requer PRO" (BUG-19).

**Preparar.** Gastar a cota do qa-free: `GET /scan?url=http://wiremock:8080/health`, token
do qa-free, repetido até vir 402 (no máximo 11 chamadas). Repita até o 402 em vez de contar
10, porque a cota pode já estar gasta (o PLAN-02 gasta a mesma).

Desde o fix do BUG-20 (2026-11-23), o qa-free tem 5 req/min. Um `429` no meio do preparar
não gasta cota: espere 12 s e repita a mesma chamada, sem contar como uma das 11. O
primeiro scan leva uns 20 s; os seguintes voltam do cache em menos de 1 s e esvaziam o
balde. O preparar leva cerca de 1 min e 30 s.

**Pedido e afirmar.**
1. qa-free: `GET /api-keys/ci?url=http://wiremock:8080/health&threshold=0` → **402**,
   `message` começando por "Limite diário de 10 scans atingido.".
2. qa-free: `GET /api-keys/ci?url=http://juice-shop:3000&active=true` → **402**, `message`
   "Scan ativo requer plano PRO ou superior.". Esse vale com ou sem cota: a trava de plano
   vem antes da cota.
3. Controle: qa-pro, `GET /api-keys/ci?url=http://wiremock:8080/health&threshold=0` → **200**
   com `pass: true`; o mesmo com `threshold=100` → **422** com `pass: false`. Prova que
   o gate funciona e que o 402 do passo 1 vem da cota, não de "gate quebrado".

**Armadilhas.**
- Use o token (`Authorization: Bearer`), não `X-Api-Key`. O gate aceita os dois, e o
  qa-free não cria chave desde o BUG-18. O caminho com chave antiga de conta rebaixada está
  coberto no Backend (`ApiKeyCiGateLimitesIntegrationTest`).
- Os limiares 0 e 100 não dependem da nota do alvo: toda nota é ≥ 0, e o `wiremock` sem
  HTTPS nunca chega a 100. Não afirme `score`.
- A cota fica na memória do backend, por conta e por dia. Depois deste caso (e do PLAN-02),
  o qa-free fica sem scan até a meia-noite ou até
  `docker compose -f env/docker-compose.test.yml restart backend`. Deixe-o por último, ou
  na mesma classe do PLAN-02.
  - Conferido no código em 2026-11-28: **só o PLAN-02 divide essa cota.** O PLAN-01 (PDF no
    FREE) checa o plano antes da cota e continua dando o 402 do PDF com a cota gasta.
  - Como os dois repetem "até o 402", a ordem entre eles não quebra nenhum: quem roda depois
    acha a cota gasta já na 1ª chamada. Isso só vale se os dois tratarem o 429 (o PLAN-02
    ainda não trata; é a correção pendente dele).
- **No preparar, não afirme 200 em cada chamada.** Repita até o 402 e afirme só que ele
  chegou (como o `assertNotNull` do PLAN-02), com um teto de tentativas para não girar para
  sempre. No 8099 o `/scan` dá 403 dez vezes antes do 402: um preparar que exige 200 fica
  vermelho no preparar, pelo motivo errado, e o vermelho de verdade (passos 1 e 2) nem roda.
- **Esperar em Java:** `Thread.sleep(13_000)`. O método do teste precisa declarar
  `throws InterruptedException`, senão não compila. No preparar, um 429 é
  `Thread.sleep(12_000)` e a mesma chamada de novo, sem contar.
- **Espere 13 s antes do passo 1 e de novo antes do passo 2.** O gate também passa pelo
  rate limit, antes da cota e da trava de plano. O preparar deixa o balde do qa-free
  vazio: sem esperar, o passo 1 dá 429 em vez de 402.
- Não afirme o rate limit do gate aqui. Desde o fix do BUG-20 daria para afirmar com o
  qa-free, mas quem cobre o limite por minuto é o RATE-01, e misturar os dois deixa o caso
  frágil. O gate está coberto no Backend (`ApiKeyCiGateLimitesIntegrationTest`, membro de
  conta FREE).
- Não peça ativo no controle PRO: o qa-pro não tem domínio verificado na conta, e daria 403
  `ACCOUNT_DOMAIN_NOT_VERIFIED` por outro motivo.

**Ver o vermelho.** `base.uri.noAllowlist` (8099, imagem antiga). O preparar funciona lá: o
`/scan` dá 403 dez vezes (sem allowlist, o alvo local é barrado, mas a cota conta) e depois
402. Os passos 1 e 2 dão **403** `DOMAIN_BLOCKED` em vez de 402: o gate passou pelas travas
e só parou no SSRF. O controle não roda no 8099 pelo mesmo motivo. A cota do 8099 é
separada da do 8081.

**Conferido em 2026-11-17.** No 8081: passos 1 e 2 → 402 com as mensagens acima; qa-pro 200
e 422. No 8099: `/scan` 403 ×10 e 402; passos 1 e 2 → 403 `DOMAIN_BLOCKED`.

**Conferido de novo em 2026-11-28,** com os dois backends reiniciados antes e depois:
- 8081: o passo 2 antes do preparar já dá 402 do plano (vale com ou sem cota). O preparar
  levou 95 s: o 1º scan 10,7 s, mais 3 seguidos, depois um 429 a cada chamada com 12 s de
  espera; a 11ª deu 402 `Limite diário de 10 scans atingido. Faça upgrade para o plano PRO
  para continuar.`. Passo 1 logo depois: 429 (`Muitas requisições. Tente novamente em
  alguns segundos.`). Com 13 s: 402 da cota. Passo 2, mais 13 s: 402 do plano. qa-pro:
  `threshold=0` → 200 `{"pass":true,"score":32,…}`; `threshold=100` → 422 `pass:false`.
- 8099: `/scan` 403 `DOMAIN_BLOCKED` ×10 e 402, sem 429 (imagem sem o rate limit novo, então
  o preparar é instantâneo lá). Passos 1 e 2, e o passo 2 antes do preparar: 403
  `DOMAIN_BLOCKED`. O controle também dá 403.

**Conferido em 2026-11-23 (rate limit novo).** Preparar em 90 s: o 1º scan levou 23 s, as 5
seguintes passaram, e daí em diante veio um 429 a cada chamada, com 12 s de espera; a 11ª
deu 402. Passo 1 logo depois do preparar: 429. Com 13 s de espera: 402. Passo 2, mais
13 s: 402.

---

### 17. SCAN-12 (P1) · acrescentado em 2026-11-19

**O que prova e por quê.** Que o cache de scan só devolve resultado guardado para o mesmo
endereço e a mesma conta. A chave era só o host (BUG-17). Por 2 minutos, a busca do Juice
Shop voltava com o scan ativo da home: sem as sondas no parâmetro, sem o SQLi. É falso
negativo no fluxo natural "escaneia a home, depois a busca". E outra conta recebia o
resultado sem o scan entrar no histórico dela.

**Preparar.** Nada no ambiente. Para a parte B, gere um endereço único por execução:
`U = http://juice-shop:3000/?scan12=<System.nanoTime()>`.

**Pedido e afirmar.**

Parte A, endereço (qa-enterprise, ativo):
1. `GET /scan?url=http://juice-shop:3000/&active=true` → 200. Só prepara o cache.
2. Logo em seguida, `GET /scan?url=http://juice-shop:3000/rest/products/search?q=apple&active=true`
   → 200, `url` = a pedida e `dbErrorLeakageSuspected` true.

Parte B, conta (passivo, com o `U`):
3. qa-enterprise: `GET /scan?url=U` → 200.
4. qa-pro, logo depois: `GET /scan?url=U` → 200.
5. qa-pro: `GET /history/juice-shop` → exatamente **1** item com `url` = `U`.
6. Controle: qa-pro de novo, `GET /scan?url=U`; depois `GET /history/juice-shop` → ainda
   **1** item com `url` = `U`. O cache continua existindo (mesma conta, mesmo endereço
   acerta). Então o 1 do passo 5 vem da separação por conta, e não de "cache desligado".

**Armadilhas.**
- Conte os itens com a `url` = `U`, não o total. O `/history/{host}` devolve no máximo 50
  itens, e cada execução deixa uma linha nova no qa-pro e no qa-enterprise: o total satura.
- Passe a URL do alvo com `queryParam("url", ...)`. O RestAssured codifica o `?` e o `&`
  de dentro dela. Concatenada no caminho, a query do alvo vira parâmetro do `/scan`.
- No passo 2, afirme a `url` antes da flag: se falhar, a mensagem já diz que o resultado
  veio de outro endereço.
- O ativo é só com o qa-enterprise, que é da equipe da plataforma e dispensa a prova de
  posse. O qa-pro levaria 403 por outro motivo.
- O passo 1 pode acertar o cache, se outro teste seu fez ativo na home do Juice Shop com o
  qa-enterprise há menos de 2 min. Não muda nada: ele só prepara.
- Visitante fica fora: visitantes dividem uma entrada entre si, por decisão do dono.
- Tempo: o passo 1 leva de 4 a 25 s e o 2 cerca de 3 s. Cabe com folga nos 2 minutos.
- **No passo 4, a `url` não denuncia o bug.** Antes do fix, o qa-pro recebe o resultado
  guardado do qa-enterprise, que é do mesmo `U`: a `url` vem certa. Quem pega o bug é a
  contagem do passo 5. Não troque a contagem por uma afirmação na resposta do passo 4.
- **Para contar:** extraia a lista de `url` do histórico
  (`.extract().jsonPath().getList("url")`) e conte com `Collections.frequency(lista, U)`
  num `assertEquals(1, ...)`. A falha mostra o número que veio. O `U` muda a cada execução,
  então ele não pode ficar fixo no código.
- Tokens: `tokenPara("emailEnterprise", "userIdEnterprise")` e
  `tokenPara("emailPro", "userIdPro")`. O qa-enterprise, da equipe da plataforma, não tem
  limite por minuto; o qa-pro tem 60/min. O caso não esbarra no 429.

**Ver o vermelho.** O 8099 não serve: sem allowlist, ele barra o Juice Shop. O vermelho de
verdade pede o `backend` buildado no commit `256670f`, o último antes do fix. A imagem já
existe nesta máquina (`env-backend-scan12red`, 2026-12-08). Para recriar:
`git -C ../Backend archive 256670f | docker build -t env-backend-scan12red -`. O Claude a
sobe na revisão como uma cópia do serviço `backend` (mesmo profile, allowlist e DNS
falso), publicada na 18089, com um override que fica fora do repo. O teste roda contra ela
com `base.uri=http://localhost:18089` numa cópia. Medido antes do fix: passo 2 em 0,23 s, com a `url` da home e
`dbErrorLeakageSuspected` false; passo 4 em 0,24 s, com o resultado do qa-enterprise, e o
histórico do qa-pro sem a linha nova (o passo 5 daria 0).

**Conferido em 2026-11-18 e 2026-11-19.** Parte A: passo 2 em 3 s, `url` certa,
`inputSurfaceDetected` e `dbErrorLeakageSuspected` true. Parte B, com o `U` único: 1 item
do qa-pro depois do passo 4; ainda 1 depois do controle, que voltou em 0,23 s.

**Conferido de novo em 2026-12-08** (backend na 18081, e `256670f` na 18089):
- 18081: passo 1 → 200 em 15 s. Passo 2 → 200 em 3,5 s, `url` = a da busca,
  `dbErrorLeakageSuspected` e `inputSurfaceDetected` true. Passos 3 e 4 → 200 em 2 s cada.
  Histórico do qa-pro: 1 item com `url` = `U` (13 no total). Controle: 0,01 s (do cache) e
  ainda 1. O `/history/juice-shop` é um array; cada item tem `id`, `url`, `host`,
  `scannedAt`, `activeMode`, `score`, `riskLevel`, `origin` e `impact`.
- 18089 (antes do fix): passo 2 → 200 em 0,02 s com a `url` da home e
  `dbErrorLeakageSuspected` false. Passo 4 → 200 em 0,02 s, com a `url` = `U` (o resultado do
  qa-enterprise). Histórico do qa-pro: **0** itens com `url` = `U`, também depois do controle.

---

### 18. SCAN-13 (P1) · acrescentado em 2026-11-22

**O que prova e por quê.** Que um alvo que não existe ou não responde fica sem laudo e sem
nota. Antes (BUG-16), um domínio digitado errado saía com 17/100, CRITICAL, e um host sem
nada na porta saía com 29/100, HIGH. Os 14 módulos marcavam "OK" sem terem falado com
ninguém, e o scan gastava a cota. O caso prova também duas coisas:
- a recusa do domínio inexistente vem antes da cota;
- um site que responde com erro continua sendo escaneado: o 422 não pega quem respondeu.

**Preparar.** Nada. O `.invalid` é reservado (RFC 6761) e nunca resolve. O `wiremock`
resolve na rede do Docker, e nada escuta na porta 9.

**Pedido e afirmar.** Mande `Accept-Language: pt-BR` em todos.

Parte A, domínio que não resolve (qa-free):
1. `GET /auth/me` → guarde o `remainingScans`.
2. `GET /scan?url=http://nao-existe-qa.invalid&active=false` → **422**:
   - `error` = `TARGET_NOT_FOUND`;
   - `host` = `nao-existe-qa.invalid`;
   - `message` contém o domínio.
3. `GET /auth/me` → `remainingScans` igual ao do passo 1.

Parte B, resolve mas não responde (qa-pro):
4. `GET /scan?url=http://wiremock:9&active=false` → **422**:
   - `error` = `TARGET_UNREACHABLE`;
   - `host` = `wiremock`;
   - `message` não contém "null".

Controle (qa-pro):
5. `GET /scan?url=http://wiremock:8080/nao-existe-qa&active=false` → **200** com
   `httpStatus` = 404. O WireMock responde 404 para caminho sem stub. O site respondeu, só
   que com erro, e tem o que auditar.

**Armadilhas.**
- **Cota do qa-free.** O PLAN-02 zera a cota dele. Com a cota zerada, o passo 2 continua
  dando 422, porque a checagem do domínio vem antes da cota, e o passo 3 compara 0 com 0.
  O caso continua valendo: um 402 no passo 2 seria o vermelho. Para ver o "igual antes e
  depois" com um número diferente de zero, rode antes do PLAN-02 ou depois de reiniciar o
  backend (a cota é em memória).
- **Balde do qa-free.** Desde o fix do BUG-20 (2026-11-23), o qa-free tem 5 req/min, e o
  balde é o mesmo do `/scan`, do `/api-keys/ci` e do `verify-check`. Logo depois do
  PLAN-02, do PLAN-04 ou do RATE-01, ele pode estar vazio, e o passo 2 dá 429 em vez de 422.
  Espere 13 s antes do passo 2. O `/auth/me` não passa pelo rate limit.
- **A parte B gasta cota.** Foi decisão do dono: só se descobre que o site não responde
  tentando conectar. Por isso a parte B usa o qa-pro, que não tem limite diário
  (`remainingScans` null). Com o qa-free de cota zerada, o `wiremock:9` dá 402 antes de
  tentar conectar.
- **Afirme o `error`, e não só o 422.** O 422 sozinho não diz qual dos dois casos foi.
- **A `message` sai no idioma pedido.** Não afirme o texto inteiro: afirme que contém o
  host.
- **Nada de `localhost` ou `127.0.0.1` na parte B.** O SsrfGuard dá 403 (`DOMAIN_BLOCKED`)
  antes. O mesmo vale para nomes como `metadata.google.internal`, que não resolvem e
  continuam 403.
- **Tempo.** As partes A e B voltam em menos de 1 s. O controle é um scan inteiro e leva
  cerca de 20 s.

**Ver o vermelho.**
- Parte A no 8099 (imagem antiga, sem allowlist): o `.invalid` passa pelo SsrfGuard (não
  resolve, então não é interno) e volta **200**, 15/100, `httpStatus` 0.
- Parte B no 8099: dá 403, porque o 8099 bloqueia o `wiremock` (rede privada). O vermelho
  da B pede o `backend` buildado no commit `92303a4`, o último antes do fix. A imagem já
  existe nesta máquina (`env-backend-scan13red`, 2026-12-08). Para recriar:
  `git -C ../Backend archive 92303a4 | docker build -t env-backend-scan13red -`. O Claude a
  sobe na revisão como cópia do serviço `backend`, na 18089, com um override fora do repo
  (o mesmo jeito do SCAN-12). Nela as duas partes ficam vermelhas, e o controle continua
  200: ele é o controle.
- Medido antes do fix: `wiremock:9` → 200 em 21 s, 29/100, HIGH.

**Conferido em 2026-11-22.**
- A: 422 em 0,28 s, cota 10/10 → 10/10. Com a cota zerada, ainda 422.
- B: 422 em 0,37 s, `host` wiremock.
- Controle: 200, `httpStatus` 404, 32/100.

**Conferido de novo em 2026-12-08** (backend na 18081):
- A: 422 em 0,27 s, cota 10 → 10. Corpo: `message`, `error`, `host` e `timestamp`. Em
  pt-BR: "O domínio nao-existe-qa.invalid não foi encontrado no DNS…"; em `en`: "The
  domain nao-existe-qa.invalid was not found in DNS…". O host aparece nas duas.
- Com a cota do qa-free gasta (73 s até o 402): a A **logo depois** dá 429; com 13 s de
  espera, 422 com a cota 0 → 0.
- B: 422 em 0,18 s, `host` wiremock, mensagem sem "null". `/auth/me` do qa-pro:
  `remainingScans` null.
- Controle: 200 em 22 s, `httpStatus` 404. A nota fica em `score.score` (o `score` é um
  objeto); não precisa afirmar.
- Vermelho no 8099: A → 200 em 19 s, 15/100 CRITICAL, `httpStatus` 0, cota 10 → 9; B e
  controle → 403 `DOMAIN_BLOCKED`.
- Vermelho no `92303a4` (18089): A → 200 em 13 s, 17/100 CRITICAL, cota 10 → 9; B → 200 em
  2,5 s, 29/100 HIGH, `httpStatus` 0; controle → 200, `httpStatus` 404.

---

### 19. RATE-01 (P1) · retomado em 2026-11-23

**O que prova e por quê.** Que conta registrada tem limite por minuto, pelo plano. Antes
(BUG-20), o limite isentava o papel `OWNER`, e todo cadastro sai `OWNER`: o qa-free fez 12
chamadas no mesmo minuto sem um 429. O `verify-check` faz uma requisição de saída e não tem
cota diária. Sem o limite, qualquer conta grátis fazia a plataforma bater num host quantas
vezes quisesse. O caso prova também duas coisas:
- o limite volta sozinho, sem reinício: depois da reposição, a chamada passa;
- o balde é por usuário: o 429 de um não trava o outro, mesmo saindo do mesmo IP (todo
  teste sai do mesmo IP).

**Preparar.** O balde do qa-free precisa estar cheio. Ele é o mesmo do `/scan`,
`/scan/async`, `/scan/report`, `/api-keys/ci` e `/scan/verify-check`, e enche de novo depois
de 1 min sem uso (1 ficha a cada 12 s). Dois jeitos, a escolha é sua:
- rodar a classe sozinha logo depois de
  `docker compose -f env/docker-compose.test.yml restart backend`;
- esperar 60 s no começo da classe. A ordem das classes no Maven não é garantida, então
  "rodar antes do PLAN-02" não basta sem fixar a ordem.

**Recomendado (2026-12-08): os 60 s no começo da classe**, com `Thread.sleep(60_000)` e
`throws InterruptedException`. O pom não fixa a ordem (`runOrder`), então o Surefire usa a
ordem do sistema de arquivos: no Windows é alfabética, e uma classe `RateLimit…` roda depois
do PLAN-04 e do PLAN-02, que deixam o balde vazio; na CI (Ubuntu) a ordem é outra. Medido:
com o balde vazio e a cota do dia zerada, 60 s depois vieram 200×5 e o 429 na 6ª.

**Pedido e afirmar.** `GET /scan/verify-check?host=juice-shop:3000`, uma chamada atrás da
outra. Passe o host com `.queryParam("host", ...)`.
1. qa-free, chamadas 1 a 5 → **200**, `verified` false.
2. qa-free, 6ª → **429**:
   - `error` = `429 TOO_MANY_REQUESTS`;
   - `message` começa por "Muitas requisições.".
3. Controle, logo depois: o mesmo pedido com o token do qa-pro → **200**.
4. Espere 13 s. qa-free → **200**: uma ficha foi reposta.
5. Logo em seguida, qa-free → **429** de novo.

O `juice-shop:3000` é o mesmo controle do SSRF-07, e é ele que dá o vermelho no 8099. O
`wiremock` também serve no 8081, mas o 8099 o barra com 403 já na 1ª chamada.

**Armadilhas.**
- **O balde é um só para tudo que dispara scan ou requisição de saída.** Um `/scan` do
  qa-free 5 s antes do passo 1 deixa 4 fichas. A 5ª chamada daria 429, e o caso cairia sem
  bug. É por isso que o preparar importa.
- **Espere entre 13 e 20 s no passo 4.** O FREE repõe 1 ficha a cada 12 s, de forma
  contínua. Com 12 s cravados, um atraso de milissegundos dá 429. Com 24 s ou mais, já são
  2 fichas, e o passo 5 daria 200.
- **A `message` sai em português mesmo com `Accept-Language: en`.** Hoje é assim em toda
  mensagem desse tipo. Afirme o `error` e o começo da `message`, não o texto inteiro.
- **Não há `Retry-After` no 429.** Não afirme cabeçalho.
- **O qa-enterprise não serve de controle de limite.** Ele está em
  `PLATFORM_STAFF_EMAILS` e fica isento. O qa-pro serve: tem 60/min, e uma chamada não
  chega perto.
- **Visitante não serve para o caso.** O balde dele é por IP, e todo teste sem token sai
  do mesmo IP.
- **O `verify-check` não tem cota diária.** Com a cota do qa-free zerada pelo PLAN-04 ou pelo
  PLAN-02, ele continua dando 200 (medido em 2026-12-08). Não precisa reiniciar o backend.
- **Depois desta classe, o balde do qa-free fica vazio.** Medido: o PLAN-01 (PDF) não sofre,
  porque a trava de plano vem antes do balde e ele continua dando 402. O SCAN-13 espera 13 s
  e o PLAN-04 trata o 429. No Windows nenhuma classe depois de "R" usa o qa-free (as
  `Ssrf*` usam o qa-pro).
- A resposta 200 do `verify-check` tem `message`, `verified` e `host`. Basta o `verified`.

**Ver o vermelho.** `base.uri.noAllowlist` (8099, imagem antiga): as chamadas seguem 200
(conferido até a 8ª), e o passo 2 falha com "expected 429 but was 200". O `juice-shop:3000`
passa lá porque o 8099 não tem o fix do BUG-05 (host com porta). O controle e a espera não
precisam rodar lá.

**Conferido em 2026-11-23.** No 8081, com `juice-shop:3000` e com `wiremock`: 200×5 e 429
na 6ª. qa-pro logo depois: 200. 13 s depois: 200; a seguinte: 429. No 8099:
`juice-shop:3000` 200 nas 8.

**Conferido de novo em 2026-12-08** (backend na 18081, reiniciado antes):
- 200×5 (`verified` false, cada uma em menos de 0,4 s), e 429 na 6ª: `error`
  `429 TOO_MANY_REQUESTS`, `message` "Muitas requisições. Tente novamente em alguns
  segundos.", sem `Retry-After`. Com `Accept-Language: en`, a mesma mensagem em português.
- qa-pro logo depois: 200. 13 s depois: 200; a seguinte: 429.
- Com 25 s de espera em vez de 13: **200 e 200**, e só a 3ª deu 429. É o teto da armadilha.
- 8099: o qa-free 200 nas 8, e o qa-pro 200.

---

### 20. SCAN-14 (P2) · acrescentado em 2026-11-23

**O que prova e por quê.** Que o relatório de conformidade (LGPD Art. 49) diz o mesmo que o
card do cookie. Antes (BUG-13), o item "Cookies sem atributo SameSite" nunca aparecia: o
compliance procurava SameSite vazio, e a análise de cookies grava `"MISSING"`. E o item de
HttpOnly cobrava o token CSRF, que o card isenta desde o BUG-12. O cliente lia "sem
SameSite" no card e nada no relatório de conformidade; lia no card que o token CSRF estava
certo sem HttpOnly, e o relatório dizia "cookie sem HttpOnly".

**Preparar.** O stub novo (`env/wiremock/mappings/cookies-csrf.json`) só vale com o WireMock
recarregado: `curl -X POST http://localhost:8082/__admin/mappings/reset` (ou
`docker compose -f env/docker-compose.test.yml restart wiremock`). Para conferir,
`curl -i -H "Host: cookies-mock:8080" http://localhost:8082/so-csrf` devolve
`Set-Cookie: XSRF-TOKEN=qa-csrf; Path=/`.

**Pedido.** qa-pro, `Accept-Language: pt-BR`, `active=false`:
- A: `GET /scan?url=http://cookies-mock:8080/` (o alvo do SCAN-09);
- B: `GET /scan?url=http://cookies-mock:8080/so-csrf` (só um `XSRF-TOKEN`, sem flag nenhuma).

**Afirmar.** Em `compliance.lgpdItems`, ache o item com `reference` = `Art. 49` (procure por
`reference`, não por posição). Em `findings`:
- A: contém "Cookies sem atributo SameSite — vulneráveis a CSRF". Controle: contém também
  "Cookies sem flag HttpOnly — acessíveis via JavaScript" (o `PHPSESSID` não tem HttpOnly).
  É o controle que prova que o item de HttpOnly continua existindo.
- B: contém "Cookies sem flag Secure — transmitidos em conexões HTTP" e "Cookies sem
  atributo SameSite — vulneráveis a CSRF", e **não contém** "Cookies sem flag HttpOnly —
  acessíveis via JavaScript".
- B, em `cookieIssues`: um cookie só, `name` = `XSRF-TOKEN`, `problems` =
  `["COOKIE_SEM_SECURE", "COOKIE_SEM_SAMESITE"]`.

**Armadilhas.**
- **Use o qa-pro.** Para o qa-free e para visitante, `compliance` e `cookieIssues` vêm
  `null`. É a trava de plano, não bug.
- **Idioma.** O texto dos `findings` sai no idioma pedido. Mande `Accept-Language: pt-BR`.
  Em `en`, o de SameSite é "Cookies without the SameSite attribute — exposed to CSRF". O
  `problems` é código e não muda com o idioma.
- **A ausência do HttpOnly é só na B.** Na A ele tem de estar lá.
- **Não afirme `overallScore` nem o `status` do Art. 49.** O Art. 49 já era FAIL pelos
  itens de Secure e HttpOnly, e o placar ficou igual antes e depois (60 na A, 53 na B).
- **`problems` é campo novo e só acrescenta.** O SCAN-09 continua valendo como está.
- **Cache de scan.** A e B são chaves diferentes (o caminho entra na chave desde o BUG-17).
  Repetir o mesmo endereço em menos de 2 min devolve o resultado guardado, que é o mesmo.
- **O travessão.** Os textos dos `findings` usam travessão (`—`), não hífen (`-`). Copie
  da ficha; digitado com hífen, o `hasItem` falha sem bug.
- **Como achar o Art. 49 (conferido em 2026-12-10):**
  `compliance.lgpdItems.find { it.reference == 'Art. 49' }.findings` devolve a lista de
  textos. Afirme com `hasItem(...)` e `not(hasItem(...))`. O `cookieIssues` fica na raiz da
  resposta: `cookieIssues.size()`, `cookieIssues[0].name` e `cookieIssues[0].problems`.
- Para o qa-free, a chave `cookieIssues` existe e vem `null`.

**Ver o vermelho.** O 8099 barra o `cookies-mock` (403, sem allowlist). O vermelho de
verdade pede o `backend` buildado no commit `260074a`, o último antes do fix. A imagem já
existe nesta máquina (`env-backend-scan14red`, 2026-12-10). Para recriar:
`git -C ../Backend archive 260074a | docker build -t env-backend-scan14red -`. O Claude a
sobe na revisão como cópia do serviço `backend`, na 18089 (o mesmo jeito do SCAN-12).
Medido antes do fix: A sem o item de SameSite; B com o de HttpOnly e sem
o de SameSite.

**Conferido em 2026-11-23.** A: Secure, HttpOnly e SameSite. B: Secure e SameSite, sem
HttpOnly; `XSRF-TOKEN` com os dois códigos. O mesmo em `en`. qa-free: `compliance` null.

**Conferido de novo em 2026-12-10** (backend na 18081; `260074a` na 18089):
- A: 200 em 28 s; Art. 49 FAIL com Secure, HttpOnly e SameSite; `overallScore` 60. Os
  `lgpdItems` vêm na ordem Art. 46, 47, 48, 49, 50, mas procure pelo `reference`.
- B: 200 em 3 s; Secure e SameSite, sem HttpOnly; `overallScore` 53; `cookieIssues` com um
  item, `XSRF-TOKEN`, `problems` `[COOKIE_SEM_SECURE, COOKIE_SEM_SAMESITE]`.
- B em `en`: "Cookies without the Secure flag — sent over plain HTTP" e "Cookies without
  the SameSite attribute — exposed to CSRF"; o `problems` igual.
- qa-free: `compliance` null e `cookieIssues` null.
- `260074a`: A sem o item de SameSite; B com o de HttpOnly e sem o de SameSite; e o
  `cookieIssues` sem o campo `problems` (ele nasceu no fix). 8099: 403 `DOMAIN_BLOCKED`.

---

### 21. SCAN-15 (P2) · acrescentado em 2026-11-23

**O que prova e por quê.** Prova que o painel "O que está em jogo" e o card do cookie dão a
mesma resposta para "é cookie de sessão?". Antes do BUG-21, cada um tinha a sua regra.

O painel decidia por fragmentos do nome. Chamava de sessão:
- o `csrftoken`, por "token";
- o `inside_banner`, por "sid";
- o `user_pref`, por "user".

Com o teto de três indícios, esses três ocupavam as vagas e o `laravel_session`, o único
de sessão, sumia do painel.

O card chamava de sessão o `_hjSession_1873402`, analytics do Hotjar, por "session". Ele
saía HIGH no card.

O cliente lia no painel que o token CSRF era a sessão do site e via um cookie de analytics
marcado como risco alto.

**Preparar.** O stub novo (`env/wiremock/mappings/cookies-nomes.json`) só vale com o
WireMock recarregado: `curl -X POST http://localhost:8082/__admin/mappings/reset`. Para
conferir, `curl -i -H "Host: cookies-mock:8080" http://localhost:8082/nomes` devolve cinco
`Set-Cookie`, sem flag nenhuma: `csrftoken`, `inside_banner`, `user_pref`,
`_hjSession_1873402` e `laravel_session`.

**Pedido.** Use o qa-pro, `Accept-Language: pt-BR`, `active=false`:
`GET /scan?url=http://cookies-mock:8080/nomes`.

**Afirmar.**
- Em `impactIndicators`, os itens com `source` = `COOKIES` são **um só**, e o `detail` dele
  é `laravel_session`.
- Em `cookieIssues`, procure pelo `name`, não pela posição:
  - `laravel_session` tem `risk` HIGH;
  - `_hjSession_1873402` tem `risk` LOW;
  - `csrftoken`, `inside_banner` e `user_pref` têm `risk` LOW.
- Em `score.issues`, o item com `id` = `INSECURE_COOKIES` tem `title` começando com
  "1 cookie(s)".

**Armadilhas.**
- **Use o qa-pro.** Para o qa-free e o visitante, o `impactIndicators` vem só com a origem
  (`detail` null), o `cookieIssues` vem null e o `title` do `INSECURE_COOKIES` também vem
  null. É a trava de plano, não bug.
- **Filtre o `impactIndicators` por `source`.** Ele também junta JWT, documentação de API
  e GraphQL. Neste alvo só há cookie, mas não conte com a posição.
- **Não afirme a nota.** Ela fica em `score.score` (aqui não existe `overallScore`) e é 22
  antes e depois. O `laravel_session` já custa os 10, e o desconto é o do pior cookie,
  não a soma. O que muda é o título do achado ("2 cookie(s)" → "1 cookie(s)").
- **O nível (`impact`) não muda:** é `SHOWCASE` antes e depois, porque o nível vem só dos
  campos de formulário.
- **Idioma.** O título do achado sai no idioma pedido: em `en` é "1 cookie(s) with
  security problems". Afirmar o começo ("1 cookie(s)") vale nos dois.
- **O card continua listando os cinco cookies.** Os LOW estão lá, como informação. O que
  mudou foi o `risk` do Hotjar e o painel.
- **Cache de scan.** Repetir o mesmo endereço em menos de 2 min devolve o resultado
  guardado, que é o mesmo.
- **Como achar (conferido em 2026-12-10):**
  - painel: `impactIndicators.findAll { it.source == 'COOKIES' }.detail` devolve a lista
    de nomes. `contains("laravel_session")` afirma de uma vez que é um só e qual é;
  - card: `cookieIssues.find { it.name == '_hjSession_1873402' }.risk`, e o mesmo para os
    outros nomes;
  - achado: `score.issues.find { it.id == 'INSECURE_COOKIES' }.title`, com `startsWith`.

**Ver o vermelho.** O 8099 barra o `cookies-mock` (403, sem allowlist). Para ver o vermelho
de verdade, é preciso o `backend` buildado no commit `0ee80e9`, o último antes do fix. A
imagem já existe nesta máquina (`env-backend-scan15red`, 2026-12-10). Para recriar:
`git -C ../Backend archive 0ee80e9 | docker build -t env-backend-scan15red -`. O Claude a
sobe na revisão como cópia do serviço `backend`, na 18089. Medido antes do fix:
- o painel listava `csrftoken`, `inside_banner` e `user_pref`, sem o `laravel_session`;
- `_hjSession_1873402` HIGH;
- "2 cookie(s)".

**Conferido em 2026-11-23.**
- Painel: só `laravel_session`.
- Card: `_hjSession_1873402` LOW, `laravel_session` HIGH.
- Achado: "1 cookie(s) com problemas de segurança".
- O mesmo em `en`.
- Visitante: `detail` null.
- Na tela (qa-pro), o painel mostra "Cookies de sessão: laravel_session".

**Conferido de novo em 2026-12-10** (backend na 18081; `0ee80e9` na 18089):
- qa-pro em pt-BR: 200 em 23 s. Painel com um item, `COOKIES` / `laravel_session`.
  `laravel_session` HIGH e os outros quatro LOW. Título "1 cookie(s) com problemas de
  segurança". `score.score` 22; `impact` SHOWCASE.
- Em `en`: "1 cookie(s) with security problems"; o resto igual.
- qa-free e visitante: `detail` null, `cookieIssues` null e o `title` do achado null.
- `0ee80e9`: painel com três itens (`csrftoken`, `inside_banner`, `user_pref`), sem o
  `laravel_session`; `_hjSession_1873402` HIGH; "2 cookie(s)"; nota 22. O `problems` já
  existe nessa versão. 8099: 403 `DOMAIN_BLOCKED`.

---

### 22. SCAN-16 (P2) · acrescentado em 2026-11-23

**O que prova e por quê.** Prova que cookie de analytics com cara de sessão no nome não é
tratado como sessão: sai LOW no card, não desconta da nota e não aparece no painel "O que
está em jogo". Os três do alvo são gravados pelo JavaScript da página e não abrem conta:
- `AMP_TOKEN` (Google Analytics), que contém "token";
- `s_sess` (Adobe Analytics), que contém "sess";
- `_pin_unauth` (tag do Pinterest), que contém "auth".

Antes (BUG-22), os três saíam HIGH, o laudo dizia "3 cookie(s) com problemas de segurança"
e a nota perdia 10 pontos. Isso é um achado falso: o dono do site não tem o que corrigir,
porque não controla como o Google, a Adobe e o Pinterest gravam esses cookies.

**Preparar.** O stub novo (`env/wiremock/mappings/cookies-analytics.json`) só vale com o
WireMock recarregado: `curl -X POST http://localhost:8082/__admin/mappings/reset`. Para
conferir, `curl -i -H "Host: cookies-mock:8080" http://localhost:8082/analytics` devolve
três `Set-Cookie`, sem flag nenhuma: `AMP_TOKEN`, `s_sess` e `_pin_unauth`.

**Pedido.** Use o qa-pro, `Accept-Language: pt-BR`, `active=false`:
`GET /scan?url=http://cookies-mock:8080/analytics`.

**Afirmar,** nesta ordem:
1. **Controle:** `cookieIssues` tem os três cookies (procure pelo `name`), cada um com
   `risk` LOW.
2. Em `score.issues`, **nenhum** item com `id` = `INSECURE_COOKIES`.
3. Em `impactIndicators`, **nenhum** item com `source` = `COOKIES`.

**Por que o controle vem primeiro.** Os passos 2 e 3 afirmam que algo **não** existe. Uma
afirmação de ausência também passa quando o scan não leu cookie nenhum. Por exemplo, se o
WireMock não foi recarregado, o `/analytics` devolve 404 sem cookie: não há achado, o
painel fica vazio, e o teste fica verde sem provar nada. O passo 1 garante que os cookies
foram lidos. Só então "sem achado" quer dizer "não é sessão".
Medido em 2026-12-14: um caminho sem stub (`/analytics-nao-existe`) responde 200 com
`cookieIssues` `[]`, sem `INSECURE_COOKIES` e com o painel `[]`. Os passos 2 e 3 passariam;
o controle falha, porque o `find` pelo nome devolve null.

**Armadilhas.**
- **Use o qa-pro.** Para o qa-free e o visitante, `cookieIssues` vem null (trava de
  plano), e o controle falha.
- **Os cookies continuam no card.** O `problems` de cada um continua listando Secure,
  HttpOnly e SameSite. O que muda é o `risk`.
- **Não afirme a nota.** Ela fica em `score.score` (aqui não existe `overallScore`).
  Medido: 22 antes e 32 depois. Mas a nota depende dos outros módulos; o que este caso
  prova é o achado de cookies.
- **Cache de scan.** Repetir o mesmo endereço em menos de 2 min devolve o resultado
  guardado, que é o mesmo.
- **Como achar (conferido em 2026-12-14):**
  - controle: `cookieIssues.find { it.name == 'AMP_TOKEN' }.risk`, e o mesmo para
    `s_sess` e `_pin_unauth`;
  - achado: `score.issues.id` devolve a lista de ids. Afirme com
    `not(hasItem("INSECURE_COOKIES"))`; no vermelho, a mensagem mostra a lista inteira;
  - painel: `impactIndicators.source`, com `not(hasItem("COOKIES"))`. Depois do fix o
    `impactIndicators` vem `[]` (lista vazia, não null).
- **Fora do caso:** o `intercom-session-*` (chat) continua sendo sessão, por decisão do
  dono (dá acesso às conversas do visitante). Isso está no teste do Backend.

**Ver o vermelho.** O 8099 barra o `cookies-mock` (403, sem allowlist). Para ver o
vermelho de verdade, é preciso o `backend` buildado no commit `c4711db`, o último antes do
fix. A imagem já existe nesta máquina
(`env-backend-scan16red`, 2026-12-14). Para recriar:
`git -C ../Backend archive c4711db | docker build -t env-backend-scan16red -`. O Claude a
sobe na revisão como cópia do serviço `backend`, na 18089. Medido antes do fix: os três
HIGH, "3 cookie(s)", -10 na nota, e o painel com `AMP_TOKEN`, `s_sess` e `_pin_unauth`.

**Conferido em 2026-11-23.**
- Os três LOW, com os três códigos em `problems`.
- Sem `INSECURE_COOKIES`.
- `impactIndicators` vazio.
- O mesmo em `en`.
- Na tela (qa-pro), o painel não mostra "Cookies de sessão", e os três cards estão LOW.

**Conferido de novo em 2026-12-14** (backend na 18081; `c4711db` na 18089):
- qa-pro em pt-BR: 200 em 3 s. Os três LOW, com os três códigos em `problems`. Sem
  `INSECURE_COOKIES` em `score.issues`. `impactIndicators` `[]`. `score.score` 32.
- Em `en`: o mesmo.
- qa-free: `cookieIssues` null e `impactIndicators` `[]`.
- `c4711db`: os três HIGH; "3 cookie(s) com problemas de segurança" (em `en`, "3 cookie(s)
  with security problems"); painel com `AMP_TOKEN`, `s_sess` e `_pin_unauth`; nota 22.
- 8099: 403 `DOMAIN_BLOCKED`.

---

## Bloco 2 (fichas 23 a 33, montadas em 2026-11-26)

**Infra nova, já aplicada no ambiente local em 2026-11-26** (Backend `11fd610`):
- Aliases do WireMock `limpo-mock`, `critico-mock` e `lento-mock`, na `SSRF_TEST_ALLOWLIST`
  do `backend` (não na do 8099). Stubs `env/wiremock/mappings/limpo.json` e `lento.json`.
  Numa máquina nova: `docker compose -f env/docker-compose.test.yml up -d --no-build wiremock backend`.
- Conta `qa-auth04-ui@cyberaudit.test` no `env/seed.sql` (FREE, mesma senha e TOTP de teste),
  e a chave `emailAuth04Ui` no `cypress.config.js`. Numa máquina nova: `up --no-build seeder`.

### 23. AUTH-05 (P1) · Postman · `collection.json`

**O que prova e por quê.** O mesmo do caso 5: a chave revogada perde o acesso, e o
controle é a mesma chave dando 200 antes. Aqui na collection, que o Newman roda na CI. É o
último caso com Postman pendente na matriz.

**Preparar.** Nada no ambiente. Na collection, quatro requests em sequência, numa pasta
própria. Conceitos do Postman que entram:
- **Variável de coleção** leva um valor de um request para o outro: o script de teste do 1º
  guarda o `id` e a `plainKey` (`pm.collectionVariables.set`), e os seguintes usam
  `{{nomeDaVariavel}}` na URL e no header.
- **Variável dinâmica** dá nome único por execução: `{{$timestamp}}` ou `{{$guid}}` no corpo.

**Pedido e afirmar.** Os mesmos cinco passos da ficha 5, com o `{{jwtPro}}` que a collection
já usa nos PAY:
1. `POST /api-keys` → 201, `plainKey` começando com `ca_`.
2. `GET /api-keys` só com `X-Api-Key` → 200.
3. `DELETE /api-keys/{id}` com Bearer → 204.
4. O `GET` do passo 2 → 401 e `error` = `Autenticação necessária.`.
5. Opcional: `DELETE` de novo → 409 e `message` = `API key já revogada.`.

**Armadilhas.**
- **Os passos 2 e 4 não podem levar o Bearer.** Medido em 2026-12-14 com a chave e o Bearer
  juntos: no passo 4 o Bearer autentica sozinho e dá **200** no lugar do 401, um vermelho
  falso no backend certo. No passo 2 ele também esconde o que o caso prova: o 200 passa a
  vir do Bearer, não da chave. A collection não tem auth na raiz hoje; mantenha o header só
  nos requests 1, 3 e 5.
- **Cuidado com a auth herdada da pasta.** No Postman, cada request novo vem com a aba Auth em
  "Inherit auth from parent". Se a pasta ganhar Bearer, os passos 2 e 4 herdam e caem na
  armadilha acima. Deixe a pasta sem auth e ponha o `Authorization: Bearer {{jwtPro}}` como
  header nos passos 1, 3 e 5, como os PAY já fazem.
- **O 204 não tem corpo.** No passo 3, afirme só o status; `pm.response.json()` ali quebra o
  script.
- **O 401 só tem `error`**, sem `message`. Os 409 têm o texto em `message`.
- **Diferença boa de saber para o JUnit:** no Newman, um `pm.test` que falha não para a
  execução. O `DELETE` do passo 3 roda mesmo se o passo 2 falhou, então a chave não fica
  ativa. No RestAssured, o teste para na primeira falha (ficha 5).
- O qa-pro é o mesmo do RestAssured: o limite de 10 chaves ativas é um só para os dois.
- **Antes do commit, olhe o diff do `collection.json`.** Se o Postman exportar um bloco
  `variable` com a `plainKey` ou o `id` da última execução, apague esses valores. É chave de
  teste e já revogada, mas não precisa ir para o repo.
- **O nome da pasta é o que o `--folder` procura,** com acento e tudo. Nome que não existe dá
  `Unable to find a folder or request`.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "<nome da pasta>"`. O
`npm test` roda a collection inteira, como a CI.

**Ver o vermelho.** O mesmo comando com `--env-var "baseUrl=http://localhost:8099"` no fim.
O passo 2 dá 401 e o seu `pm.test` dele falha. Os outros passam: o `DELETE` roda mesmo
assim, e a chave não fica ativa. Conferido em 2026-12-14: o `--env-var` troca o `baseUrl`
do environment, e a collection atual passa inteira nos dois backends (14 asserções).

**Conferido em 2026-11-25** (ficha 5, mesmo contrato, 8081 e 8099).

**Conferido de novo em 2026-12-14,** com o JWT forjado igual ao pre-request da collection:
- 18081: 201 (`plainKey` `ca_` + 32 hex) → 200 (array) → 204 sem corpo → 401
  `{"error":"Autenticação necessária."}` → 409 "API key já revogada.". Nenhuma chave
  ativa no fim.
- 8099: 201 → **401** no passo 2 → 204 → 401 → 409. Nenhuma chave ativa no fim.
- Com a chave revogada e o Bearer juntos, o passo 4 dá 200 na 18081.


---

### 24. PAY-03 (P1) · RestAssured · `PagamentoValidacaoTest`

**O que prova e por quê.** Que o checkout de cartão recusa o pedido sem o token do cartão
antes de falar com o Mercado Pago. O `cardTokenId` é o que o SDK do MP gera no navegador:
sem ele não há o que cobrar, e o backend não pode seguir.

**Preparar.** Nada no ambiente. **Use o qa-pro.** O qa-free dá o mesmo 400 hoje, mas:
- se a checagem sumir, o qa-free vira PRO e estraga os outros casos; o qa-pro leva 409 e nada
  muda (medido em 2026-12-15);
- o qa-free já gasta o limite de checkout no PAY-02 e no PAY-13. Nenhum outro teste da suíte
  faz checkout com o qa-pro.

**Pedido.** `POST /billing/checkout/card`, corpo `{"plan":"PRO"}`, Bearer.

**Afirmar.** 400; `error` = `400 BAD_REQUEST`; `message` contém `cardTokenId ausente`.

**Armadilhas.**
- **Nunca mande `cardTokenId` com a qa-free.** Com um token, o mock do MP aprova e a conta
  vira PRO, o que quebra os casos que contam com ela FREE. Os casos de upgrade têm conta
  própria (PAY-01, PAY-06, PAY-14).
- **Checkout tem rate limit próprio:** 5 por minuto por usuário (PAY-09). Cada 400 conta.
  O PAY-03 e o PAY-05 juntos fazem 2 ou 3 chamadas; laço não cabe aqui. A collection faz mais
  2 com o mesmo qa-pro, e na CI o Newman roda logo depois do RestAssured: no máximo 3 aqui.
- **Sem `contentType(ContentType.JSON)` a resposta é 401,** `Autenticação necessária.`, com o
  token certo (medido em 2026-12-15). Se aparecer esse 401, confira o `Content-Type` antes do
  token.
- **O status sozinho não basta.** Plano inválido também dá 400 com o mesmo `error`. É a
  `message` que prova o motivo.
- A `message` sai em português mesmo com `Accept-Language: en`. Afirme o trecho, não o
  texto inteiro.

**Ver o vermelho.** Não há imagem antiga com outro comportamento. Por isso o Claude montou um
mutante, uma cópia do Backend `11fd610` sem a checagem do `cardTokenId` (imagem
`env-backend-pay03mut`, 2026-12-15), e roda o teste contra ela na revisão, na 18089. Medido:
- qa-pro: **409** "Sua conta já está no plano PRO." no lugar do 400, sem chamar o MP;
- conta FREE: **200** `AUTHORIZED`, uma chamada ao MP, e a conta vira PRO sem cartão nenhum.

Para ver sozinho, inverta uma expectativa uma vez (por exemplo, espere 200).

**Conferido em 2026-11-26.** qa-pro e qa-free: 400, `400 BAD_REQUEST`, "cardTokenId ausente —
gere o token no navegador antes de chamar este endpoint.". O mesmo com `en`.

**Conferido de novo em 2026-12-15** (18081): o mesmo 400 no qa-pro e no qa-free, em pt-BR e em
`en`. `cardTokenId` vazio ou só com espaços dá o mesmo 400. Nenhuma chamada ao MP (contado no
WireMock) e nenhuma assinatura criada. Sem Bearer: 401.

---

### 25. PAY-05 (P1) · RestAssured · `PagamentoValidacaoTest`

**O que prova e por quê.** Que o checkout Pix recusa CPF com quantidade errada de dígitos
antes de gerar a cobrança. O Pix exige o CPF do pagador. O vizinho é o PAY-13: CPF com 11
dígitos e dígito verificador errado.

**Preparar.** Nada no ambiente. **Use o qa-pro.** Se as checagens sumirem, ele leva 409 e nada
muda; uma conta FREE ganha uma cobrança Pix pendente. O qa-free também já gasta o limite de
checkout no PAY-02 e no PAY-13. O método entra na mesma classe e reaproveita o `tokenQaPro()`.

**Pedido.** `POST /billing/checkout/pix`, corpo `{"plan":"PRO","cpf":"123"}`, Bearer,
`contentType(ContentType.JSON)`. Dois tamanhos, com `@ParameterizedTest`: `123` (curto) e
`123456789012` (12 dígitos).

**Afirmar.** Nos dois: 400; `error` = `400 BAD_REQUEST`; `message` contém
`informe os 11 dígitos`.

**Armadilhas.**
- **Só a `message` prova este caso.** O backend tem duas checagens seguidas, tamanho e dígito
  verificador, e as duas dão 400 com o mesmo `error`. Sem a de tamanho, a outra recusa o `123`
  e o status continua 400 (medido em 2026-12-16).
- **Afirmar só `CPF inválido` não basta:** as duas mensagens começam assim.
- **Os dois tamanhos são necessários.** Se a checagem virar "menor que 11", o `123` continua
  verde, e só o de 12 dígitos fica vermelho (medido).
- **Rate limit de checkout:** 5 por minuto por usuário. A classe faz 3 chamadas (1 do PAY-03 e
  2 daqui) e a collection mais 2 com o mesmo qa-pro: 5 no total, o limite. Não some outro valor.
  Rodar a classe duas vezes seguidas pode dar 429, `Muitas tentativas de checkout.`: espere 1 minuto.
- Sem `contentType` JSON, o 401 enganoso da ficha 24. A `message` sai em português mesmo com `en`.
- Nunca um CPF válido com a qa-free: gera cobrança Pix no mock e muda o estado da conta.

**Ver o vermelho.** Não há imagem antiga com outro comportamento. O Claude montou três cópias
do Backend `11fd610` (2026-12-16) e roda o teste contra elas na revisão. Medido com o qa-pro:

| Imagem | O que muda | `123` | `123456789012` |
|---|---|---|---|
| `env-backend-pay05semtamanho` | sem a checagem de tamanho | 400, "dígito verificador não confere" | igual |
| `env-backend-pay05socurto` | só recusa menos de 11 | 400, a mensagem certa | 400, "dígito verificador não confere" |
| `env-backend-pay05semcpf` | sem nenhuma das duas | 409 | 409 |

Na última, uma conta FREE (`qa-pay-pix`) com `123` recebe **200** e um QR code: cobrança gerada
com CPF inválido, uma chamada ao MP.

Para ver sozinho, troque o trecho esperado da `message` uma vez.

**Conferido em 2026-11-26.** `123` e `123456789012`: 400, "CPF inválido: informe os 11
dígitos, com ou sem pontuação.". `plan` aceita `PRO` e `Pro`.

**Conferido de novo em 2026-12-16** (18081): o mesmo 400 no qa-pro (pt-BR) e no qa-free (`en`).
`123.456.789`, CPF vazio e corpo sem `cpf` dão o mesmo 400. Nenhuma chamada ao MP (contado no
WireMock) e nenhuma assinatura criada. A 6ª chamada no mesmo minuto: 429. Sem Bearer: 401.

---

### 26. SCAN-04 (P1) · RestAssured · `LaudoStubsTest`

**O que prova e por quê.** Que o scan não inventa achado onde está tudo certo. Os SCAN de
até aqui provam que cada falha é achada; este prova o outro lado: um alvo com os seis
headers de segurança certos e `security.txt` sai sem achado nenhum, fora o SSL do ambiente.
Falso positivo custa a confiança no laudo tanto quanto falso negativo.

**Preparar.** Nada (stub `limpo-mock`, infra do bloco 2).

**Pedido.** `GET /scan?url=http://limpo-mock:8080/&active=false`, qa-pro, pt-BR. Com ou sem a
barra no fim dá o mesmo laudo; o campo `url` repete o que foi enviado.

**Afirmar,** nesta ordem:
1. Controle: `httpStatus` = 200 (o alvo respondeu, ver SCAN-01).
2. Em `headers`, os seis com valor começando por `OK`: `Strict-Transport-Security`,
   `Content-Security-Policy`, `X-Frame-Options`, `X-Content-Type-Options`, `Referrer-Policy`,
   `Permissions-Policy`.
3. `securityTxtPresent` true e `serverVersionExposed` false.
4. Em `score.issues`, a lista de `id` é exatamente `["SSL_INVALID"]`.
5. `cookieIssues`, `jwtSecurity` e `dangerousHttpMethods` vazios.

**Armadilhas.**
- **Lista exata, não `hasItem`.** No `critico-mock`, que tem um achado a mais, `hasItem("SSL_INVALID")`
  fica verde e `contains("SSL_INVALID")` fica vermelho (medido em 2026-12-16). Neste caso, o
  que importa é o que **não** pode estar na lista.
- **Os headers precisam de asserção própria.** `X-Frame-Options` `UNKNOWN` e
  `X-Content-Type-Options` `WEAK` não viram item em `score.issues`: a lista de `id` continua certa
  com o header errado (medido, tabela abaixo).
- **O `SSL_INVALID` (HIGH, -35) é do ambiente, não do alvo.** Nenhum stub tem HTTPS válido.
  É o único achado esperado.
- **Para lista vazia, `empty()` ou `hasSize(0)`.** Os dois ficam vermelhos se o nome do campo
  estiver errado (`null`). `nullValue()` e `not(hasItem(...))` ficam verdes nesse caso (medido).
- **O `cookieIssues` vazio prova pouco aqui:** o `limpo-mock` não manda cookie nenhum. Vale contra
  cookie inventado, não contra cookie certo tratado como errado.
- O `CERT_TRANSPARENCY` pode sair `ERROR` e entrar na nota de resultado parcial (crt.sh no
  Docker, ver SCAN-01). Não afirme a lista de notas nem a contagem dela.
- Não afirme `score.score`. Hoje é 65 (100 menos os 35 do SSL), mas o SCORE-01 é quem usa a
  nota, e com motivo.

**Ver o vermelho.** Sozinho, troque o alvo uma vez por `http://critico-mock:8080/` (o caso 27): a
lista de `id` ganha `JWT_CRITICAL` e o `jwtSecurity` deixa de ser vazio. Na revisão, o Claude roda o
teste contra duas cópias do Backend `11fd610` que inventam um achado neste alvo (2026-12-16):

| Imagem | O que inventa | `headers` | `score.issues` | `dangerousHttpMethods` |
|---|---|---|---|---|
| `env-backend-scan04xframe` | não reconhece `DENY` | `UNKNOWN (DENY)` | **igual ao certo** | vazio |
| `env-backend-scan04metodo` | lê o 404 como método aceito | os seis `OK` | 3 `DANGEROUS_HTTP_METHOD` a mais | TRACE, PUT e DELETE |

**Conferido em 2026-11-26.** 200 em 5 s, `httpStatus` 200, os seis `OK`, `securityTxtPresent`
true, `score.issues` = só `SSL_INVALID/HIGH`, nota 65 MEDIUM, listas vazias.

**Conferido de novo em 2026-12-16** (18081): o mesmo laudo em pt-BR e em `en`, com e sem a barra;
scan de 5 a 14 s. Num caminho sem stub (`/nada`), `httpStatus` 404 e os seis headers `MISSING`.

---

### 27. SCORE-01 (P0) · RestAssured · `LaudoStubsTest`

**O que prova e por quê.** Que um achado CRITICAL não fica escondido atrás de uma nota boa.
O `ScoreService` tem um piso de risco (*severity override*): com issue CRITICAL, o
`riskLevel` não fica abaixo de HIGH, seja qual for a nota. Sem o piso, um site com um
JWT `alg:none` (qualquer um forja a sessão) e o resto em ordem sairia "risco médio".

**Correção do escopo na matriz:** a matriz dizia "nota não fica alta". O piso mexe no
`riskLevel`, não na nota: a nota cai só os 15 do achado. O caso afirma o nível.

**Preparar.** Nada (stubs `critico-mock` e `limpo-mock`, infra do bloco 2). O `critico-mock`
é o `limpo-mock` com um cookie `auth_token` que carrega um JWT `alg:none`. O cookie tem
Secure, HttpOnly e SameSite, para não dar achado de cookie.

**Pedido.** qa-pro, pt-BR, `active=false`:
- `GET /scan?url=http://critico-mock:8080/`
- controle: `GET /scan?url=http://limpo-mock:8080/`

**Afirmar,** nesta ordem:
1. `critico-mock`: em `score.issues`, um item com `id` = `JWT_CRITICAL` e `severity`
   CRITICAL. É o que aciona o piso.
2. `critico-mock`: `score.score` **maior ou igual a 45**. Pela régua, 45 a 69 é MEDIUM. Esta
   asserção prova que a nota sozinha não daria HIGH.
3. `critico-mock`: `score.riskLevel` = `HIGH`. Com os passos 1 e 2, só o piso explica.
4. Controle, `limpo-mock`: `score.riskLevel` = `MEDIUM`. O mesmo alvo sem o CRITICAL não
   sobe de nível; o HIGH do passo 3 vem do JWT, não do ambiente.

**Armadilhas.**
- **A ordem importa.** Se o passo 2 falhar um dia (outro desconto novo derrubou a nota
  abaixo de 45), o HIGH passaria a vir da nota, e o passo 3 ficaria verde sem provar o
  piso. Com o 2 antes, o teste avisa.
- **É a exceção da regra "não afirme `score`"** (seção 0). Aqui o stub foi montado para que o
  único outro desconto seja o SSL do ambiente: 100 − 35 − 15 = 50.
- O SSL inválido é HIGH e tem o seu próprio piso (HIGH → no mínimo MEDIUM). É por isso que
  o controle é MEDIUM, e não LOW ou SECURE.
- Não confunda com o rótulo do achado (BUG-11, `HstsAusenteRotuloTest`): ali o assunto era
  o HIGH acionando o piso. Aqui é o CRITICAL.
- **O campo é `score.riskLevel`.** Existe também `compliance.riskLevel`, que é outra conta: no
  `critico-mock` ele sai `MEDIUM`. `riskLevel` na raiz não existe (`null`).
- **Compare com `45`, não com `45.0`.** O campo é inteiro, e `greaterThanOrEqualTo(45.0)` fica
  vermelho com a nota 50 (medido em 2026-12-16).

**Ver o vermelho.** Não há imagem antiga sem o piso. O Claude montou três cópias do Backend
`11fd610` (2026-12-16) e roda o teste contra elas na revisão. Cada uma cai num passo diferente:

| Imagem | O que muda | `critico-mock` | `limpo-mock` | Passo que acusa |
|---|---|---|---|---|
| `env-backend-score01sempiso` | sem o piso do CRITICAL | 50, **MEDIUM** | 65, MEDIUM | 3 |
| `env-backend-score01pisoalto` | o piso HIGH vale para qualquer achado HIGH | 50, HIGH | 65, **HIGH** | 4 |
| `env-backend-score01notabaixa` | sem o piso, e o JWT custa 25 | **40**, HIGH | 65, MEDIUM | 2 |

Sozinho, espere `MEDIUM` no passo 3 uma vez.

**Por que importa:** não achei no Backend teste unitário do piso do CRITICAL (busca por
`RiskLevel` em `src/test`, 2026-12-16; o do HIGH tem, no `HstsAusenteRotuloTest`).

**Conferido em 2026-11-26.** `critico-mock`: 50, HIGH, issues `SSL_INVALID/HIGH` e
`JWT_CRITICAL/CRITICAL`, notas "Certificado SSL inválido/erro: -35" e "JWT inseguro
detectado: -15", `jwtSecurity` = `auth_token`, `none`, CRITICAL. `limpo-mock`: 65, MEDIUM.

**Conferido de novo em 2026-12-16** (18081): os mesmos números em pt-BR, e o `critico-mock` também
em `en`. Cada scan levou uns 5 s; com vários backends no ar, até 22 s.

---

### 28. SCAN-02 (P1) · RestAssured · `LaudoStubsTest`

**O que prova e por quê.** Que um alvo que aceita a conexão e demora a responder não ganha
laudo "limpo". A busca principal do scan desiste em 8 s; sem os headers, o laudo tem de
dizer que não verificou, e não que está tudo certo. É o lado "lento" do SCAN-13 (que cobre
"não existe" e "não conecta").

**Preparar.** Nada (stub `lento-mock`: a raiz responde depois de 10 s).

**Pedido.** `GET /scan?url=http://lento-mock:8080/&active=false`, qa-pro, pt-BR. Leva
**~55 s**: vários módulos batem na raiz e cada um espera o seu timeout.

**Afirmar.**
- 200. Não é o 422 do SCAN-13: a conexão abriu.
- `httpStatus` = 0 (nenhuma resposta lida).
- `moduleStatus.HTTP_FETCH` = `ERROR`.
- `headers.error` contém `não respondeu a tempo`.
- Em `score.issues`, `HEADERS_UNVERIFIED` com `severity` MEDIUM.
- Em `score.notes`, **a mesma nota** contém `Resultado parcial` e `Busca da página / headers`
  (`hasItem` com `allOf`).

**Armadilhas.**
- **Correção do escopo na matriz:** ela dizia "módulo marcado como timeout". O contrato é
  `ERROR`. O `TIMEOUT` só aparece quando um módulo não termina nos 120 s da fase inteira, e
  nenhuma sonda isolada chega perto disso.
- **Só `Resultado parcial` na nota não prova nada.** O Certificate Transparency às vezes falha no
  Docker e gera a mesma nota: num backend que esconde a falha da busca, essa asserção ora fica verde,
  ora vermelha (medido em 2026-12-16). Afirme também o nome do módulo, no mesmo item.
- **Não precisa do símbolo `⚠`.** `containsString("Resultado parcial")` basta e evita erro de cópia.
- **Não afirme a nota do score nem a lista exata de `id`.** O `SECURITY_TXT_MISSING` também aparece,
  porque este stub não tem `security.txt`.
- **O nome na nota depende do idioma** ("Busca da página / headers" em pt-BR). Mande
  `Accept-Language: pt-BR`. O `HTTP_FETCH` do `moduleStatus` é código e não muda.
- **Timeout do RestAssured:** se tiver configurado algum abaixo de 60 s, o teste cai por ele.
- **Cache:** o resultado fica guardado 2 min. Repetir logo em seguida devolve o mesmo, em
  menos de 1 s.
- **Fora do caso: BUG-23 (corrigido em 2026-12-18).** Atraso no `security.txt` ou no
  `robots.txt`, e não na raiz, saía como "arquivo ausente". Virou um caso próprio: SCAN-17,
  ficha 34.
- **Fora do caso: BUG-24 (P3, aberto, 2026-12-16).** Com `Accept-Language: en`, o `headers.error`
  continua em português. Com pt-BR, a frase que o caso afirma está certa.

**Ver o vermelho.** Sozinho, troque o alvo uma vez por `http://limpo-mock:8080/`: o `httpStatus` sai
200 e o `HTTP_FETCH` sai `OK`. Na revisão, o Claude roda o teste contra duas cópias do Backend
`11fd610` que escondem a falha (2026-12-16):

| Imagem | O que esconde | `HTTP_FETCH` | `headers.error` | `HEADERS_UNVERIFIED` | Nota do score |
|---|---|---|---|---|---|
| `env-backend-scan02modulook` | marca o módulo como `OK` | **`OK`** | certo | certo | 29 |
| `env-backend-scan02vazio` | descarta o erro dos headers | `ERROR` | **ausente** | **ausente** | **64** |

**Conferido em 2026-11-26.** 200 em 53 s, `httpStatus` 0, `HTTP_FETCH` `ERROR`, `headers` =
`{"error":"Erro ao conectar: o servidor aceitou a conexão, mas não respondeu a tempo"}`,
`HEADERS_UNVERIFIED/MEDIUM`, "⚠ Resultado parcial — não concluíram: Busca da página /
headers, Certificate Transparency.".

**Conferido de novo em 2026-12-16** (18081): o mesmo laudo em 54 s; a segunda chamada, do cache, em
0,1 s. Nota 29 HIGH. Em `en`, 53 s.

---

### 29. AUTH-04 (P0) · Cypress · `auth-04-replay.cy.js`

**O que prova e por quê.** O mesmo do caso 6, pela tela: quem digita um código TOTP que já
foi usado fica na tela do 2FA, com o aviso, e não entra. O caso 6 prova a regra na API; este
prova que a tela mostra a recusa em vez de travar ou entrar.

**Preparar.**
- Conta `qa-auth04-ui@cyberaudit.test` (infra do bloco 2), no `Cypress.env('emailAuth04Ui')`.
  Senha e segredo TOTP são os de teste que o UI-01 já usa (`password`, `cy.task('totp')`).
- **Login real, não token forjado.** O caso é o login.

**Passos e afirmar.**
1. Abrir o login, e-mail e senha → tela do 2FA.
2. Gerar o código com `cy.task('totp')` e **guardar** (alias ou variável). Digitar e
   confirmar → "Histórico" visível no menu. É o controle positivo: o código vale na primeira vez.
3. Clicar em "Sair" e fazer o login de novo → tela do 2FA.
4. Digitar o **mesmo** código guardado e afirmar, nesta ordem: o aviso `Código TOTP já utilizado`
   visível; o campo do código ainda visível; "Histórico" não existe.

**Armadilhas.**
- **Depois de "Sair", a tela fica no Scanner, não na Home.** O botão "Entrar ou criar conta" do
  UI-01 não existe lá; o do cabeçalho se chama só "Entrar".
- **O token no `localStorage` não prova que entrou.** A tela guarda o token provisório, de antes do
  2FA, na mesma chave. Ele já existe na tela do código e continua lá depois da recusa.
- **A ausência do "Histórico" sozinha pode dar verde falso.** O `not.exist` passa na hora, antes de a
  resposta chegar. Por isso o aviso vem primeiro: ele só aparece com a resposta na tela.
- **Não chame o `cy.task('totp')` de novo no passo 4.** Se a janela virou, ele devolve outro
  código, que vale. O teste entra no dashboard, e o replay não foi testado.
- **A janela pode virar entre o passo 2 e o 4.** Não muda nada: o código guardado continua
  usado. Também não precisa de folga no passo 2: o backend aceita o código da janela
  anterior (medido em 2026-11-26, ficha 6).
- Rodar duas vezes na mesma janela de 30 s quebra o passo 2 da segunda execução (código já
  usado). Não é bug.
- A mensagem vem do backend; o `support/e2e.js` fixa pt-BR. Afirme o começo do texto.
- Throttle do 2FA: 5 falhas → 429 por 15 min. Cada execução tem um sucesso antes da falha,
  e o sucesso zera a contagem. O login só conta falhas de senha.

**Ver o vermelho.** O 8099 não tem tela própria. Sozinho, troque o aviso do passo 4 uma vez por outro
texto. Na revisão, o Claude roda o spec contra três ambientes alterados (medido em 2026-12-16, com
um spec de diagnóstico fora do repo):

| O que muda | Passo 4 completo | Só o aviso | Só a ausência do "Histórico" |
|---|---|---|---|
| Backend aceita o código repetido | 🔴 no aviso | 🔴 | 🔴; com a resposta 800 ms mais lenta, 🟢 falso |
| Tela engole o aviso | 🔴 no aviso | 🔴 | 🟢 falso |
| Tela mostra o aviso e volta para o login | 🔴 no campo do código | 🟢 falso | 🟢 falso |

Imagens: `env-backend-auth04replay`, `fe-auth04-normal`, `fe-auth04-semaviso` e
`fe-auth04-voltalogin`.

**Conferido em 2026-11-26** (API, conta nova): login → `requires2fa` true, métodos
`["TOTP"]`; código N → 200 com token; login de novo, o mesmo N → 422, `message` "Código TOTP
já utilizado. Aguarde o próximo código no aplicativo.". **Tela conferida no código**
(`App.tsx`, `handle2faSubmit` mostra a `message` do backend na caixa de erro e não sai da
tela do 2FA).

**Conferido na tela em 2026-12-16** (8090 + 18081): primeiro código → 200, menu com "Histórico" e
"Sair"; "Sair" → Scanner com "Entrar"; mesmo código → 422, aviso "Código TOTP já utilizado. Aguarde o
próximo código no aplicativo.", o campo continua com o código digitado. Uns 5 s no total.

---

### 30. PAY-14 (P1) · Cypress → decisão do dono

**O que a matriz pede.** O checkout de cartão sem CPF pela tela (cliente estrangeiro). O
RestAssured já cobre a API (✅, conta `qa-pay-nocpf`).

**Por que não dá como os outros.** É a mesma parede do PAY-12 (decisão de 2026-10-26). O
número e o CVV ficam nos Secure Fields do Mercado Pago, num iframe de outro domínio, e o
token sai do SDK do MP de verdade, com a chave pública do build. Sem token, o formulário
nunca chega ao `POST /billing/checkout/card`.

**O que a tela faz com o CPF** (lido no `App.tsx`, `CardCheckoutPanel`): vazio passa; com
dígitos, só aceita 11. Esse pedaço daria para testar sem o MP: CPF `123` mostra
`checkout.cpfInvalido` antes de tokenizar. Mas é a validação de formulário, não o "sem CPF
paga".

**Proposta:** fechar o PAY-14 na tela como "coberto por API + manual", igual ao PAY-12, com
o motivo na matriz. Alternativa: um teste só da validação de CPF parcial (curto, sem MP).
A decisão é do dono.

**Decisão do dono (2026-12-17): API + manual.** Registrado na matriz, com o roteiro manual (o do
PAY-12, com o CPF em branco) na nota de 2026-12-17 de `casos-de-teste.md`.

---

### 31. UI-01 (P1) · Selenium → começa pela Fase 5

**O que a matriz pede.** O login completo com 2FA chegando ao dashboard, em Selenium. O
Cypress já cobre (✅).

**Estado.** O Selenium nunca foi montado no repo: não há pasta, pom nem driver. A Fase 5
foi marcada como "opcional conforme vagas-alvo" (HANDOFF §8).

**Antes do caso, decisões do dono:**
1. **Fazer ou não.** O Playwright (Fase 7) também porta o UI-01 e o UI-02. Três ferramentas
   de tela nos mesmos casos é muito para manter. Vale se as vagas-alvo pedem Selenium.
2. **Linguagem:** Java (mesmo Maven do RestAssured, recomendado) ou outra.
3. **Driver:** o Selenium 4 baixa o ChromeDriver sozinho (Selenium Manager). Na CI isso é
   download na hora; a alternativa é fixar a versão.
4. **Page Object:** é do dono (Regra 3). Eu faço o scaffold (módulo, pom, config, conta de
   teste, CI).

**Conta.** Precisa de uma conta própria, pelo mesmo motivo do caso 29 (replay de TOTP entre
suítes na CI). Eu crio no scaffold.

**Decisão do dono (2026-12-17): pular o Selenium.** A Fase 5 não será feita; o UI-01 fica ✅ só
com o Cypress. Nenhum scaffold, conta ou CI foi criado.

---

### 32. UI-02 (P1) · Selenium

**O que prova.** O scan iniciado pela tela aparece com nota e no histórico, **com o host
digitado**. Vem depois do 31 (mesmo scaffold) e da correção do UI-02 no Cypress (fim do
documento), para não portar o verde falso.

**Armadilha já conhecida:** o campo abre com "github.com". O `sendKeys` do Selenium também
acrescenta no fim; precisa do `clear()` antes, como no Cypress.

**Fechada sem caso (2026-12-17),** junto com a ficha 31. Do UI-02 resta só a correção do spec do
Cypress (fim deste documento).

---

### 33. DOM-02 (P1) · caso novo → decisão do dono

**O que prova.** O fluxo feliz da posse de domínio: cadastrar o domínio, publicar o token em
`/.well-known/cyberaudit.txt`, verificar e ver o scan ativo liberado nele. Hoje só existe o
negativo (DOM-01). O dono pediu em 2026-10-28 (HANDOFF §9).

**Contrato lido no código** (`DomainController`, `DomainService`, `DomainProtectionService`):
- `POST /domains` `{"host": "..."}` → 201 com o token (PRO ou mais).
- `POST /domains/{id}/verify` → 200 se `https://<host>/.well-known/cyberaudit.txt` tiver
  exatamente o token; senão 417 "Verificação falhou…".
- O token é um HMAC do host: o mesmo host dá sempre o mesmo token.

**Por que não dá hoje no ambiente local.** A verificação busca o arquivo **só por HTTPS**,
na porta 443, com a validação normal de certificado. Nenhum stub tem HTTPS confiável. O
automatizado pede infra nova:
- uma CA de teste;
- o WireMock servindo HTTPS na 443, com certificado dessa CA;
- o `backend` confiando nela.

Isso muda o resultado de SSL dos stubs que passarem a ter HTTPS, então é uma etapa própria,
com conferência dos SCAN já escritos.

**Opções:**
1. **Manual primeiro** (o que o §9 sugeria): na conta PRO real do dono, no domínio dele.
   Registro do passo a passo como caso manual na matriz.
2. **Automatizado depois**, com a infra de HTTPS acima. Fica como a última etapa do bloco,
   ou depois do Playwright.

**Decisão do dono (2026-12-17): manual primeiro.** O roteiro, com oito passos, está na nota de
2026-12-17 de `casos-de-teste.md`. Ao montá-lo, o código mostrou duas regras que a ficha não tinha:
o redirecionamento não é seguido, e todo scan ativo relê o arquivo.

**Rodado pelo dono em 2026-12-17: ✅ manual**, no `www.cyberauditapp.com`. Os oito passos deram o
esperado; sem prints. Detalhes na nota da matriz.

---

### 34. SCAN-17 (P2) · RestAssured · `LaudoStubsTest` · acrescentado em 2026-12-18

**O que prova e por quê.** Que um arquivo que demorou a responder não é tratado como arquivo que
não existe. O `arquivo-lento-mock` tem um `security.txt` válido e um `robots.txt` com `/admin/`,
mas os dois demoram mais que o limite da sonda. O laudo tem de dizer "não verifiquei". Antes do
BUG-23, dizia "security.txt ausente", tirava 1 ponto e marcava os dois módulos como `OK`.

É o par do SCAN-02: lá a página principal não responde, aqui ela responde e só os arquivos falham.

**Preparar.** Nada nesta máquina: o alias, a allowlist e o stub
(`env/wiremock/mappings/arquivo-lento.json`) já estão no ar. Em outra máquina:
`docker compose -f env/docker-compose.test.yml up -d --build backend` e depois
`up -d --no-build wiremock`.

**Pedido.** `GET /scan?url=http://arquivo-lento-mock:8080/&active=false`, qa-pro, pt-BR. Leva uns
10 s.

**Afirmar,** nesta ordem:
1. **Controle:** 200, `httpStatus` = 200 e `moduleStatus.HTTP_FETCH` = `OK`. A página foi lida.
2. `moduleStatus.SECURITY_TXT` = `ERROR` e `moduleStatus.ROBOTS` = `ERROR`.
3. `securityTxtPresent` e `robotsTxtPresent` **existem** na resposta (`hasKey` na raiz, `"$"`) e são
   `null`.
4. Em `score.issues.id`, `SSL_INVALID` está na lista e `SECURITY_TXT_MISSING` **não** está.
5. Em `score.notes`, **a mesma nota** contém `Resultado parcial`, `robots.txt` e `security.txt`
   (`hasItem` com `allOf`).

**Armadilhas.**
- **`null` sozinho prova pouco.** Medido: `securityTxtPresente`, com o nome errado, passa no
  `nullValue()`. O `hasKey` com o mesmo erro fica vermelho. Por isso os dois juntos.
- **Ausência passa com o caminho errado.** Medido: `score.issue.id`, sem o "s", passa no
  `not(hasItem(...))`. O `hasItem("SSL_INVALID")` no mesmo caminho prova que a lista foi lida. Esse
  achado existe sempre aqui, porque o WireMock não tem HTTPS.
- **`Resultado parcial` sozinho não prova nada.** O Certificate Transparency também falha no Docker e
  gera a mesma nota: na cópia "sem aviso" da tabela, ela aparece sem os dois arquivos.
- **Não compare a nota de resultado parcial inteira.** O Certificate Transparency costuma falhar no
  Docker e entra na mesma frase.
- **O contrato é `ERROR`, não `TIMEOUT`.** Igual ao SCAN-02.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo.

**Ver o vermelho.** A imagem `env-backend-bug23red` (Backend `11fd610`, antes do fix) já existe nesta
máquina, e o Claude a sobe na revisão. Sozinho, troque o alvo uma vez por `http://limpo-mock:8080`:
o passo 2 falha com `OK`.

Na revisão entram também três cópias alteradas do Backend corrigido (`643b112`), cada uma quebrando
um passo. Medido em 2026-12-18:

| Imagem | `SECURITY_TXT` / `ROBOTS` | `...Present` | `SECURITY_TXT_MISSING` | Os dois no aviso | Nota | Passo que acusa |
|---|---|---|---|---|---|---|
| `env-backend` (corrigido) | `ERROR` / `ERROR` | null / null | não | sim | 65 | nenhum |
| `env-backend-bug23red` (antes do fix) | **`OK` / `OK`** | false / false | sim | não | 64 | 2 |
| `env-backend-scan17falso` (`null` vira `false`) | `ERROR` / `ERROR` | **false** / null | sim | sim | 64 | 3 |
| `env-backend-scan17achado` (`null` conta como ausente) | `ERROR` / `ERROR` | null / null | **sim** | sim | 64 | 4 |
| `env-backend-scan17semaviso` (fora do aviso) | `ERROR` / `ERROR` | null / null | não | **não** | 65 | 5 |

**Conferido em 2026-12-18** (18081, qa-pro): a linha "corrigido" da tabela, em 9 s. Em `en`, o mesmo,
com "Partial result" na nota. O `limpo-mock`, com o arquivo rápido, continua com
`securityTxtPresent` true.

**Escrito pelo dono em 2026-12-18: ✅, aprovado na primeira rodada.** Verde no corrigido; vermelho nas
quatro imagens da tabela, cada uma no passo previsto. Suíte do RestAssured: 94 testes, 0 falhas, 0 pulados.

---

### 35. SCAN-18 (P2) · Postman · `collection.json` · acrescentado em 2026-12-21

**O que prova e por quê.** Que um módulo que ficou sem resposta não diz "nada encontrado". Os dois alvos têm a
mesma documentação de API exposta em `/v3/api-docs`. No `docs-lento-mock` ela demora 8 s, e a sonda desiste em 6 s.
No `docs-rapido-mock` ela responde na hora. Antes do BUG-25, o lento saía `OK`, com lista vazia e sem aviso: o
cliente lia "nenhuma documentação exposta", e ela estava lá.

**Preparar.** Nada no ambiente: os dois alvos já estão no ar. Na collection, uma pasta própria com dois requests.
Nome sugerido: `SCAN-18 - Documentação de API sem resposta`.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com os parâmetros `url` e `active=false`, e os headers
`Authorization: Bearer {{jwtPro}}` e `Accept-Language: pt-BR`. Cada um leva de 5 a 14 s.

**Request 1, `url=http://docs-lento-mock:8080/`. Afirmar:**
1. **Controle:** 200 e `moduleStatus.HTTP_FETCH` = `OK`. A página foi lida.
2. `moduleStatus.API_DOCS` = `ERROR`.
3. `apiDocsExposure` é uma lista vazia.
4. Em `score.notes`, **a mesma nota** contém `Resultado parcial` e `Documentação de API`.

**Request 2, `url=http://docs-rapido-mock:8080/` (controle do caso). Afirmar:**
1. 200 e `moduleStatus.API_DOCS` = `OK`.
2. `apiDocsExposure` tem um item só, com `path` = `/v3/api-docs`.
3. Em `score.notes` há uma nota que contém `API docs expostos`. Prova que a lista foi lida.
4. **Nenhuma** nota contém `Documentação de API`.

**Armadilhas.**
- **`include` numa lista procura o item inteiro, não um pedaço do texto.** Medido: procurar `Documentação de API`
  direto em `score.notes` fica vermelho no backend certo. O pior é o inverso: "não inclui", do mesmo jeito, passa
  sempre, e o passo 4 do request 2 não provaria nada. Olhe nota por nota.
- **Lista vazia compara com `eql`, não com `equal`.** Medido: `equal` fica vermelho mesmo com a lista vazia, porque
  pergunta se é o mesmo objeto.
- **`Resultado parcial` sozinho não prova nada, e a falta dele também não.** O Certificate Transparency depende de um
  serviço externo e entra na mesma nota quando falha. Medido no `docs-rapido-mock`: num scan a nota apareceu, em
  outro não.
- **Não compare a nota inteira nem o valor do score.** Os dois mudam com o serviço externo.
- **O passo 3 do request 1 é igual no código antigo.** Ele só mostra que não houve achado; quem prova o bug são os
  passos 2 e 4.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, em milissegundos. O resultado é o mesmo, mas não
  afirme tempo de resposta.
- **Reimporte o `collection.json` antes de começar.** Em 2026-12-18 o script da collection ganhou o `jwtEnterprise`.
  Exportar por cima a partir de uma cópia antiga do Postman apaga isso.
- **Exporte só a collection.** O environment não muda neste caso.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-18 - Documentação de API sem resposta"`

**Ver o vermelho.** Sozinho, troque o alvo do request 1 por `docs-rapido-mock`: os passos 2, 3 e 4 falham. Depois
desfaça. O vermelho de verdade é a imagem `env-backend-643b112` (antes do BUG-25), que o Claude sobe na revisão:

| Imagem | Alvo | `API_DOCS` | `apiDocsExposure` | `Documentação de API` no aviso | Passo que acusa |
|---|---|---|---|---|---|
| `env-backend` (corrigido) | lento | `ERROR` | vazia | sim | nenhum |
| `env-backend` (corrigido) | rápido | `OK` | `/v3/api-docs` | não | nenhum |
| `env-backend-643b112` (antes do fix) | lento | **`OK`** | vazia | **não** | request 1, passos 2 e 4 |
| `env-backend-643b112` (antes do fix) | rápido | `OK` | `/v3/api-docs` | não | nenhum |

**Conferido em 2026-12-21** (18081 e a imagem de antes numa porta à parte, qa-pro, pt-BR): a tabela acima. As
armadilhas do `include` e do `eql` foram medidas no Newman, numa collection descartável. A qa-pro tem 60 pedidos por
minuto e cota diária ilimitada, então rodar logo depois da RestAssured, como na CI, não atrapalha.

**Escrito pelo dono em 2026-12-21: ✅, aprovado na primeira rodada.** Sete `pm.test` nos dois requests. Verde no
corrigido; na `env-backend-643b112`, vermelho só nos passos 2 e 4 do request 1. Mais 17 respostas alteradas, uma
mudança por vez: 17 vermelhos, cada um no `pm.test` certo. Collection inteira: 12 requests, 29 asserções, 0 falhas.
No mesmo commit, o request de login ganhou o id no nome: `AUTH-01 - Login - Usuário PRO`.

---

### 36. SCORE-02 (P1) · Postman · `collection.json` · acrescentado em 2026-12-21

**O que prova e por quê.** Que um achado crítico aparece na lista de achados e sobe o risco. No `traversal-mock`, o
parâmetro `file` devolve o `/etc/passwd` (conteúdo falso). Antes do BUG-27, o scan achava a falha e tirava 15 pontos,
mas ela não entrava em `score.issues`. Como o piso de risco só olha essa lista, um site com leitura de arquivos do
servidor saía "risco médio".

É o par do SCORE-01: lá o crítico é o JWT, que sempre esteve na lista.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com dois requests. Nome sugerido:
`SCORE-02 - Achado crítico sobe o risco`.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e `active=true`, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. Cada um leva uns 5 s.

**Request 1, `url=http://traversal-mock:8080/?file=a`. Afirmar,** nesta ordem:
1. **Controle:** 200, e `pathTraversal` tem um item com `parameter` = `file`. A sonda rodou e achou.
2. Em `score.issues`, **o mesmo item** tem `id` = `PATH_TRAVERSAL` e `severity` = `CRITICAL`.
3. `score.score` **maior ou igual a 45**. De 45 a 69 a nota, sozinha, daria MEDIUM.
4. `score.riskLevel` = `HIGH`. Com os passos 2 e 3, só o piso explica.

**Request 2, `url=http://traversal-mock:8080/`, sem o `?file=a` (controle do caso). Afirmar:**
1. 200 e `moduleStatus.HTTP_FETCH` = `OK`.
2. Em `score.issues` há um item com `id` = `SSL_INVALID`. Prova que a lista foi lida.
3. **Nenhum** item tem `id` = `PATH_TRAVERSAL`.
4. `score.riskLevel` = `MEDIUM`.

**Armadilhas.**
- **Procure na lista pelo `id`, item por item.** Cada item tem também título, impacto e recomendação. Medido: tanto
  `include` quanto `deep.include` com `{ id, severity }` ficam vermelhos no backend certo, porque comparam o item
  inteiro. O pior é o inverso: "não inclui `{ id }`" **passa com o achado na lista**, e o passo 3 do request 2 não
  provaria nada.
- **O token é o `{{jwtEnterprise}}`, não o `{{jwtPro}}`.** Com a qa-pro dá 403 `ACCOUNT_DOMAIN_NOT_VERIFIED`.
- **Sem `active=true` a sonda não roda.** Medido: 200, MEDIUM e nenhum achado, como se o alvo fosse limpo.
- **O `?file=a` faz parte do valor de `url`.** Na aba Params são duas linhas, `url` e `active`. Se o `file` virar uma
  terceira linha, ele vai para o CyberAudit, e não para o alvo: medido, MEDIUM e nenhum achado. Codificar o valor à
  mão não é preciso; com e sem, o resultado é o mesmo.
- **O campo é `score.riskLevel`.** O `compliance.riskLevel` é outra conta e hoje dá os mesmos valores nos dois
  alvos: com o campo errado, o teste passaria do mesmo jeito.
- **Não afirme a nota exata.** Hoje é 49 e 64, mas o que importa é a faixa.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCORE-02 - Achado crítico sobe o risco"`

**Ver o vermelho.** Sozinho, tire o `?file=a` do request 1: os passos 1, 2 e 4 falham. Depois desfaça. O vermelho de
verdade é a imagem `env-backend-69ab96f` (antes do BUG-27), que o Claude sobe na revisão:

| Imagem | Alvo | `pathTraversal` | `PATH_TRAVERSAL` na lista | Nota | `riskLevel` | Passo que acusa |
|---|---|---|---|---|---|---|
| `env-backend` (corrigido) | com `?file=a` | 1 achado | sim, CRITICAL | 49 | HIGH | nenhum |
| `env-backend` (corrigido) | sem | vazia | não | 64 | MEDIUM | nenhum |
| `env-backend-69ab96f` (antes do fix) | com `?file=a` | 1 achado | **não** | 49 | **MEDIUM** | request 1, passos 2 e 4 |
| `env-backend-69ab96f` (antes do fix) | sem | vazia | não | 64 | MEDIUM | nenhum |

**Conferido em 2026-12-21** (18081 e a imagem de antes numa porta à parte, qa-enterprise, pt-BR): a tabela acima. As
armadilhas foram medidas no Newman, numa collection descartável.

**Escrito pelo dono em 2026-12-21: ✅, aprovado na primeira rodada.** Oito `pm.test` nos dois requests. Verde no
corrigido; na `env-backend-69ab96f`, vermelho só nos passos 2 e 4 do request 1. Mais 26 respostas alteradas, uma
mudança por vez: 26 vermelhos, cada um no `pm.test` certo. Entre elas, `score.riskLevel` ausente com o
`compliance.riskLevel` no lugar, e o CRITICAL em outro item da lista. A nota 45, o limite, passa. Sem o `?file=a`,
falham os passos 1, 2 e 4, como previsto. Collection inteira: 14 requests, 37 asserções, 0 falhas.

---

### 37. API-01 (P2) · RestAssured · classe nova `ErroDoPedidoTest` · acrescentado em 2026-12-21

**O que prova e por quê.** Que um pedido errado recebe o status do erro, e não 401. Antes do BUG-28, qualquer erro
sem tratamento saía 401 "Autenticação necessária", mesmo com a sessão válida. A tela lê 401 como sessão vencida e
desloga o usuário.

**Preparar.** Nada no ambiente. O caso não faz scan, não gasta cota e não grava nada. Sessão da qa-pro, com o token
forjado como nas outras classes, e `Accept-Language: pt-BR`.

**Pedidos e o que afirmar.** Um `@Test` por linha: num teste só, o primeiro erro esconde os outros.

| # | Pedido | Status | Mais |
|---|---|---|---|
| 1 | `DELETE /scheduled-scans/00000000-0000-0000-0000-000000000000` | 404 | `message` = "Agendamento não encontrado." |
| 2 | `POST /domains`, `application/json`, corpo `{"host":` (quebrado) | 400 | `message` = "Pedido inválido. Confira os dados enviados." |
| 3 | `PUT /domains`, sem corpo | 405 | `message` = "Método não permitido neste endereço." e cabeçalho `Allow` com GET e com POST |
| 4 | `POST /domains`, `text/plain`, corpo com um texto qualquer | 415 | `message` = "Formato não suportado. Envie e aceite application/json." |
| 5 | **Controle:** `GET /auth/me` com a mesma sessão | 200 | `email` = o da qa-pro |
| 6 | **Controle:** o pedido 1 **sem** o token | 401 | `error` = "Autenticação necessária." |

O 5 prova que a sessão vale, então o 401 dos outros seria falso. O 6 prova que a rota continua fechada: sem ele, um
conserto que abrisse tudo passaria.

**Armadilhas (medidas em 2026-12-21).**
- **No pedido 2, diga o `contentType`.** Sem ele, o RestAssured manda o texto como `text/plain`, e a resposta é 415,
  não 400. Pelo mesmo motivo, no pedido 4 escreva o `text/plain`: não dependa do padrão da biblioteca.
- **JSON quebrado não é JSON vazio.** Com `{}`, a resposta é 400 "Host não pode ser vazio." **nas duas versões**: só
  com o status, o teste passaria com o bug.
- **O 404 tem de ser do agendamento.** `DELETE /domains/{id inexistente}` já dava 404 antes do conserto.
- **No pedido 4, o corpo é texto, não `Map`.** Com `Map` e `text/plain`, o RestAssured lança
  `IllegalArgumentException` antes de enviar. Use um texto qualquer, e não um host válido: se um dia o tipo sair
  errado, um host válido cadastraria um domínio na qa-pro.
- **`Allow` não tem ordem garantida.** Hoje vem `POST, GET`; comparar com `GET, POST` fica vermelho. E o `Allow`
  sozinho não prova nada: ele já vinha na versão com o bug.
- **O 401 não tem `message`, só `error`.** Nos outros quatro, `error` traz o status ("404 NOT_FOUND").
- **Idioma.** Com `en`, o texto do 400 muda; o do 404 continua em português.

**Como rodar só a classe** (em `api-restassured/`): `mvn test "-Dtest=ErroDoPedidoTest"`. Leva poucos segundos.
O nome termina em `Test`: sem isso, a CI pula a classe.

**Ver o vermelho.** Sozinho, tire o `contentType` do pedido 2: dá 415 no lugar de 400. Depois desfaça. O vermelho de
verdade é a imagem `env-backend-7afef37` (antes do BUG-28), que o Claude sobe na revisão:

| Pedido | `env-backend` (corrigido) | `env-backend-7afef37` (antes do fix) |
|---|---|---|
| 1, 2, 3 e 4 | 404, 400, 405 e 415 | **401 nos quatro** |
| 5 e 6 (controles) | 200 e 401 | 200 e 401 |

**Conferido em 2026-12-21** (18081 e a imagem de antes numa porta à parte, qa-pro): as tabelas acima. As armadilhas
foram medidas no RestAssured, numa classe descartável fora do repositório.

**Revisão, rodada 1 (2026-12-21): falta um ajuste no controle 6.** O resto segue a ficha.
- **O quê.** O pedido 6 vai para `/schedule-scans/`, sem o "d". Essa rota não existe: com token dá 404 "Recurso não
  encontrado.". Sem token, qualquer rota fechada dá 401, então o teste passa sem tocar no agendamento.
- **O efeito.** O controle deixa de provar que a rota do agendamento continua fechada. Medido: três respostas
  alteradas no `DELETE /scheduled-scans/{id}` sem token (404, 204 e outro `error`) e o teste ficou verde nas três.
- **O que mudar.** O endereço do pedido 6, para o mesmo do pedido 1. Um jeito de não divergirem de novo: guardar o
  caminho inteiro numa constante só e usar nos dois.
- **O resto passou.** Verde 6 de 6 no corrigido. Na `env-backend-7afef37`, vermelho nos pedidos 1 a 4 (401 nos quatro)
  e verde nos controles. Mais 20 respostas alteradas, uma mudança por vez: 20 vermelhos, cada um no teste certo. O
  `Allow` com a ordem invertida (`GET, POST`) passa, como deve.
- **Opcional.** Dois nomes de método têm erro de digitação, `ContenType` e `Vallida`, e eles aparecem no relatório.
  O `pt-br` minúsculo do pedido 4 funciona: o servidor não diferencia.
- **Suíte inteira** (numa cópia): 100 testes, 1 falha. Foi a pré-condição do PLAN-02, com a cota da `qa-plan02`
  já gasta numa rodada anterior. Depois de reiniciar o backend, o PLAN-02 passou sozinho.

**Rodada 2 (2026-12-22): ✅.** Mudou só o endereço do pedido 6, agora `/scheduled-scans/`. Verde 6 de 6 no corrigido;
na `env-backend-7afef37`, vermelho nos pedidos 1 a 4 e verde nos controles. As respostas alteradas, repetidas: 21
vermelhos em 21, cada um no teste certo, incluindo as três do controle 6 que antes escapavam. A suíte inteira não foi
repetida, porque só essa linha mudou desde a rodada 1.

---

### 38. PLAN-05 (P2) · RestAssured · classe nova `MarcaDoRelatorioTest` · acrescentado em 2026-12-22

**O que prova e por quê.** Que a marca do relatório (cor, nome e logo do PDF) é só de conta Empresa. Antes do BUG-29, a
API recusava só quem não era dono da conta. Como todo cadastro é dono da própria conta, qualquer conta individual
gravava a marca, até no FREE.

**Preparar.** Nada no ambiente, e o caso não faz scan. Tokens forjados da qa-pro (conta individual) e da qa-enterprise
(conta Empresa), e `Accept-Language: pt-BR`.

**A marca do teste:** `brandColor` = `#112233` e `brandReportName` = `MARCA QA ` mais um UUID. Nome novo a cada rodada:
assim, o `GET` do controle não passa com sobra de uma rodada anterior.

**Pedidos e o que afirmar.** Um `@Test` por linha, todos em `/account/branding`:

| # | Conta | Pedido | Afirmar |
|---|---|---|---|
| 1 | qa-pro | `PUT` com a marca | 403 e `message` = "Branding disponível apenas para contas Empresa." |
| 2 | qa-pro | `GET` | 403 e a mesma `message` |
| 3 | qa-enterprise (**controle**) | `PUT` com a marca, depois `GET` | 200 nos dois, e o `GET` traz a cor e o nome gravados |
| | a mesma, no mesmo teste | `PUT` com os três campos `null`, depois `GET` | 200 nos dois, e no `GET` os três campos existem e são `null` |

O controle prova que o recurso funciona para quem tem direito. Sem ele, um bloqueio para todo mundo passaria.

**Limpeza, num `@AfterEach`.** `PUT` com os três campos `null`, na qa-enterprise e na qa-pro, sem conferir o status. A
marca sai no PDF que o REP-01 baixa com a qa-enterprise. A da qa-pro parece sobrar, mas não sobra: na versão com o bug,
o teste 1 **grava** a marca nela. No backend certo, essa limpeza leva 403, e tudo bem.

**Armadilhas (medidas em 2026-12-22).**
- **`Map.of` não aceita `null`.** A limpeza feita assim lança `NullPointerException` antes de enviar. Dentro de um
  `catch` vazio, o erro some e a marca fica gravada: medido, o `GET` seguinte ainda trazia o nome. Mande o corpo como
  texto JSON, ou use um `HashMap`. Os dois funcionaram.
- **Limpar só no fim do teste não basta.** Se uma afirmação falhar antes, a limpeza não roda. Por isso o `@AfterEach`.
- **A resposta do `PUT` devolve o que você mandou.** Quem prova que gravou é o `GET`.
- **`null` sozinho prova pouco.** `brandColour`, com o nome errado, passa no `nullValue()` até com a marca gravada. O
  `hasKey` na raiz (`"$"`) com o mesmo erro fica vermelho. Use os dois juntos, como no SCAN-17.
- **Confira a `message`, não só o 403.** Na conta Empresa, um membro comum que tenta gravar também leva 403, por outro
  motivo.
- **O `PUT` troca os três campos de uma vez.** O que não vai no corpo vira `null`.
- **Diga o `contentType`.** Sem ele, dá 415, como no API-01.
- **Nome com até 100 letras.** De 101 a 120 dá 500 (BUG-37, aberto). Com o UUID, são 45.

**Como rodar só a classe** (em `api-restassured/`): `mvn test "-Dtest=MarcaDoRelatorioTest"`. Leva poucos segundos.

**Ver o vermelho.** Sozinho, use o token da qa-enterprise no teste 1: dá 200 no lugar de 403. Depois desfaça. O vermelho
de verdade é a imagem `env-backend-145cf81` (antes do BUG-29), que o Claude sobe na revisão:

| Teste | `env-backend` (corrigido) | `env-backend-145cf81` (antes do fix) |
|---|---|---|
| 1, `PUT` da qa-pro | 403 | **200, e grava a marca** |
| 2, `GET` da qa-pro | 403 | **200** |
| 3, controle da qa-enterprise | 200 | 200 |

**Conferido em 2026-12-22** (18081 e a imagem de antes numa porta à parte): as tabelas acima. As armadilhas foram
medidas no RestAssured, numa classe descartável fora do repositório. No fim, nenhuma conta do banco ficou com marca.

**Escrito pelo dono em 2026-12-22: ✅, aprovado na primeira rodada.** Verde 3 de 3 no corrigido; no
`env-backend-145cf81`, os testes 1 e 2 falham com 200 e o controle passa. Das 31 rodadas contra um servidor que altera
uma resposta por vez, as 26 com erro ficaram vermelhas e as 5 de controle ficaram verdes, até com os campos em outra
ordem. Entre os erros: outro 403, `PUT` que responde 200 e não grava, nome de uma rodada anterior, limpeza que não
limpa e campo que some da resposta. Nas falhas que deixaram marca na qa-enterprise, o `@AfterEach` limpou. Na versão
com o bug, ele limpou também a marca gravada na qa-pro. A suíte inteira, numa cópia:
103 testes, 0 falhas.

---

### 39. REP-03 (P1) · RestAssured · na classe `RelatorioPdfTest` · acrescentado em 2026-12-22

**O que prova e por quê.** Que dois laudos em PDF pedidos ao mesmo tempo saem os dois. Antes do BUG-36, o gerador era um
só para todos os clientes, sem trava: um pedido estragava o outro. Quase sempre um deles dava 500 e, mais raro, saía
um PDF com dado de outro cliente.

**Preparar.** Nada no ambiente. Token da qa-enterprise, que a classe já forja em `tokenQaEnterprise()`. Esse plano não
tem limite por minuto aqui.

**Pedidos e o que afirmar.** `GET /scan/report/pdf` com `url` = `http://limpo-mock:8080/`. Um `@Test` por linha:

| # | Pedido | Afirmar |
|---|---|---|
| 1 (**controle**) | um download sozinho | 200 e `Content-Type` `application/pdf` |
| 2 | dois downloads **ao mesmo tempo**, cinco vezes seguidas | os dez com 200 e `application/pdf` |

O controle separa os dois motivos de falha: se ele também cair, o problema é a rota ou o alvo, não a simultaneidade. A
ordem dos dois testes não importa.

**Como fazer os dois largarem juntos.** Um `ExecutorService` com duas threads e o `invokeAll` com duas tarefas. Cada
tarefa faz o pedido e **devolve a resposta**. Quem afirma é o teste, depois do `get()` de cada uma. Feche o executor
no fim. Se der para pôr o número do par na mensagem da falha, melhor.

**Armadilhas (medidas em 2026-12-22, na versão com o bug quando não diz outra coisa).**
- **Afirmar dentro da thread, sem o `get()`.** O `AssertionError` fica guardado no `Future` e o teste passa. Medido:
  cinco pares, cinco erros escondidos, teste verde.
- **`submit(...).get()` do primeiro antes do `submit` do segundo.** Parece simultâneo e é um depois do outro. Passou em
  10 de 10 rodadas de cinco pares. Um executor com **uma** thread só dá no mesmo: 10 de 10.
- **Dividir o mesmo `given()` entre as threads.** O pedido do RestAssured não foi feito para isso. Medido na versão
  **corrigida**: de 200 pedidos, só 66 responderam 200; o resto foi `ConcurrentModificationException` e parecidos.
  Cada tarefa monta o seu `given()`. O token pode ser o mesmo.
- **Um par só não basta.** Nem todo par falha: de 83 a 89 em cada 100. Com cinco, nenhuma de 60 rodadas passou.
- **Confira as duas respostas.** Na maioria dos pares, só uma das duas falha, e pode ser qualquer uma.
- **Não precisa abrir o PDF.** Em 400 pares, todo PDF estragado que veio com 200 tinha um 500 ao lado. Abrir e ler já
  é o REP-01.

**Fora deste caso.** A mistura de dados entre clientes é rara demais para um teste de API. Quem a cobre é o
`PdfSimultaneoTest`, no Backend.

**Como rodar só a classe** (em `api-restassured/`): `mvn test "-Dtest=RelatorioPdfTest"`. Roda junto o REP-01 e o
REP-02. O primeiro download faz o scan (de 2 a 4 segundos); os outros saem do cache, em milissegundos.

**Ver o vermelho.** Sozinho, tire o `Authorization` de **um** dos dois pedidos do teste 2: ele responde 401 e o teste
tem de cair. Se continuar verde, o erro está preso na thread. Depois desfaça. O vermelho de verdade é a imagem
`env-backend-bcc4d36` (antes do BUG-36), que o Claude sobe na revisão:

| Teste | `env-backend` (corrigido) | `env-backend-bcc4d36` (antes do fix) |
|---|---|---|
| 1, um sozinho | 200 | 200 |
| 2, cinco pares | os dez com 200 | **pelo menos um 500** ("Erro interno. Tente novamente em alguns instantes.") |

**Conferido em 2026-12-22** (18081 e a imagem de antes numa porta à parte), no RestAssured, com uma classe descartável
fora do repositório:

| Jeito de pedir junto, 100 pares cada | Pares com erro, antes | Pares com erro, corrigido |
|---|---|---|
| `invokeAll` | 87 | 0 |
| `CyclicBarrier` | 83 | 0 |
| `CompletableFuture.supplyAsync` | 89 | 0 |

Os três servem; o `invokeAll` é o mais simples. Em cinco execuções novas do Java, com o scan fora do cache, os cinco
pares deram erro em todas. Na versão corrigida, 404 PDFs de quatro scans saíram com o mesmo texto dentro de cada scan.

**Escrito pelo dono em 2026-12-22: ✅, aprovado na primeira rodada.** `invokeAll` com duas threads, um `given()` por
tarefa, a afirmação fora da thread e a mensagem com a rodada e o pedido. Repetido 25 vezes em cada versão: na
`env-backend-bcc4d36`, o teste 2 ficou vermelho nas 25, com 500, e o controle verde nas 25; na corrigida, os dois verdes
nas 25. Um servidor no meio do caminho mostrou os dois pedidos no ar ao mesmo tempo nas cinco rodadas. Ele também
alterou uma resposta por vez: 24 erros, 24 vermelhos, incluindo um 500 em cada um dos dez pedidos.
**Para saber:** se a conexão cai uma vez, o cliente HTTP do RestAssured refaz o `GET` sozinho e o teste passa. Se cai
sempre, os dois testes ficam vermelhos. A suíte inteira, numa cópia: 105 testes, 0 falhas
(o PLAN-02 rodou à parte, num backend temporário, porque a cota do dia já estava gasta).

---

### 40. SCAN-19 (P1) · Postman · `collection.json` · acrescentado em 2026-12-22

**O que prova e por quê.** Que o scan ativo acha um arquivo sensível exposto (`/.env`) e não acusa quem não tem. O
módulo pede 30 caminhos conhecidos ao alvo. O engano clássico é o site que responde 200 com a mesma página em qualquer
caminho, como muito site em React: sem defesa, cada página dessas viraria "arquivo exposto".

**Preparar.** Nada no ambiente: os dois alvos já estão no WireMock. Na collection, uma pasta própria com dois requests.
Nome sugerido: `SCAN-19 - Arquivo sensível exposto`.

- `furado-mock`: tem uma falha para cada caso do bloco A. A deste é `GET /.env` com `APP_ENV` e `DB_PASSWORD` falsos.
- `spa-mock`: 200 com a mesma página HTML em qualquer caminho, inclusive `/.env`.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e `active=true`, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. O primeiro leva uns 20 s; o segundo, uns 3 s.

**Request 1, `url=http://furado-mock:8080/`. Afirmar:**
1. 200 e `moduleStatus.SENSITIVE_FILES` = `OK`.
2. `sensitiveFiles` tem **um** item: `path` = `/.env`, `exposure` = `EXPOSED` e `severity` = `CRITICAL`.
3. Em `score.issues`, **o mesmo item** tem `id` = `SENSITIVE_FILE_EXPOSED` e `severity` = `CRITICAL`.

**Request 2, `url=http://spa-mock:8080/` (controle). Afirmar:**
1. 200 e `moduleStatus.SENSITIVE_FILES` = `OK`. Prova que o módulo rodou.
2. `sensitiveFiles` é uma lista vazia.
3. Em `score.issues` há um item com `id` = `SSL_INVALID` (prova que a lista foi lida) e **nenhum** com `id` =
   `SENSITIVE_FILE_EXPOSED`.

**Armadilhas (medidas em 2026-12-22).**
- **Sem `active=true`, o controle passa sem testar nada.** No scan passivo, `sensitiveFiles` também vem `[]`, e o
  `SENSITIVE_FILES` nem aparece em `moduleStatus`. Só o passo 1 do request 2 percebe.
- **No controle, não troque o que faltar por lista vazia.** `Array.isArray(x) ? x : []` esconde um campo com nome errado
  e também o `null`, que é como o Backend diz "não verificado". Afirme direto sobre `body.sensitiveFiles`.
- **Não procure `.env` no texto da resposta.** Outro módulo (`SOURCE_MAPS`) também acha esse arquivo e o cita. Com o
  módulo do caso quebrado, o texto `.env` continuava lá.
- **O token é o `{{jwtEnterprise}}`.** Com a qa-pro dá 403 `ACCOUNT_DOMAIN_NOT_VERIFIED`; sem token, 401.
- **Não afirme a nota, o risco nem o total de achados no request 1.** O `furado-mock` tem as falhas dos outros casos
  também: hoje a nota é 0, com 10 achados.
- **Não afirme "não inclui `{ id }`".** Compara o item inteiro e passa com o achado na lista, como no SCORE-02.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-19 - Arquivo sensível exposto"`

**Ver o vermelho.** Sozinho, troque os alvos: com o `spa-mock` no request 1, caem os passos 2 e 3; com o `furado-mock`
no request 2, também. Depois desfaça. Este caso não nasceu de um bug, então não há imagem "de antes". O Claude montou
uma quebrada de propósito, a `env-backend-scan19red`: não pede `/.env` e perdeu a defesa contra página HTML.

| Imagem | Alvo | `moduleStatus` | `sensitiveFiles` | Passos que acusam |
|---|---|---|---|---|
| `env-backend` (certa) | `furado-mock` | OK | `/.env`, CRITICAL | nenhum |
| `env-backend` (certa) | `spa-mock` | OK | `[]` | nenhum |
| `env-backend-scan19red` | `furado-mock` | OK | **`[]`** | request 1, passos 2 e 3 |
| `env-backend-scan19red` | `spa-mock` | OK | **`/.env.local`, `/.env.production` e `/.env.backup`** | request 2, passos 2 e 3 |

**Conferido em 2026-12-22** (18081 e a imagem quebrada numa porta à parte, qa-enterprise, pt-BR): a tabela acima.

**Rodada 1 em 2026-12-23: falta pouco, dois acertos.**
1. **O request 2 ficou fora da pasta**, solto na raiz da collection. O `--folder` só roda o que está dentro da pasta, então
   o comando acima mostrava só o `furado-mock` (1 request, 3 asserções). Na collection inteira os dois rodam.
2. **O passo 2 do request 1 não afirma que a lista tem um item só.** Com um `/.git/config` falso a mais em
   `sensitiveFiles`, ou com o `/.env` repetido, o teste continuou verde.

O resto está certo. Na imagem quebrada caíram os passos 2 e 3 dos dois requests, como na tabela. De 28 respostas
alteradas, 26 deram vermelho no passo esperado (as 2 que faltam são do item 2) e os 3 controles ficaram verdes.
Collection inteira: 16 requests, 43 asserções, 0 falhas. Detalhe: o `raw` das duas URLs tem um espaço em `mock: 8080`;
o Newman ignora esse campo, mas convém tirar.

**Escrito pelo dono, aprovado em 2026-12-23 na segunda rodada: ✅.** O request 2 entrou na pasta, e o comando acima mostra
os dois (2 requests, 6 asserções, 0 falhas). O passo 2 do request 1 agora afirma a lista com um item só. As 28 respostas
alteradas deram 28 vermelhos, cada uma no passo esperado, e os 3 controles ficaram verdes. Na `env-backend-scan19red`
caíram os passos 2 e 3 dos dois requests. Collection inteira: 16 requests, 43 asserções, 0 falhas. O espaço no `raw`
ficou; não muda o resultado.

### 41. SCAN-20 (P1) · Postman · `collection.json` · acrescentado em 2026-12-23

**O que prova e por quê.** Que o scan ativo acha um path traversal, que é um parâmetro da URL que deixa ler arquivo do
servidor. O módulo troca o valor do parâmetro por caminhos como `../../../etc/passwd` e lê a resposta. Ele só pode acusar
quando vem o **conteúdo** do arquivo. Responder 200 não basta: muito site responde 200 a qualquer coisa. O SCORE-02 já usa
este achado para conferir o risco, mas o controle dele não tem parâmetro, e lá o módulo nem roda. Aqui roda nos dois.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **dois** requests dentro dela. Nome sugerido:
`SCAN-20 - Path traversal`.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e `active=true`, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. A URL do alvo leva `?file=a&url=b`. **Dentro do
parâmetro `url`, escreva esse `&` como `%26`:** `http://furado-mock:8080/?file=a%26url=b`. Cada scan leva de 5 a 20 s.

**Request 1, `furado-mock` com `?file=a&url=b`. Afirmar:**
1. 200, `moduleStatus.PATH_TRAVERSAL` = `OK` e o campo `url` da resposta = `http://furado-mock:8080/?file=a&url=b` (aqui
   com `&` mesmo).
2. `pathTraversal` tem **um** item: `parameter` = `file`, `target` = `/etc/passwd`, `severity` = `CRITICAL` e `evidence`
   contém `root:x:0:0`.
3. Em `score.issues`, **o mesmo item** tem `id` = `PATH_TRAVERSAL` e `severity` = `CRITICAL`.

**Request 2, `spa-mock` com `?file=a&url=b` (controle). Afirmar:**
1. 200, `moduleStatus.PATH_TRAVERSAL` = `OK` e o campo `url` da resposta = `http://spa-mock:8080/?file=a&url=b`.
2. `pathTraversal` é uma lista vazia.
3. Em `score.issues` há um item com `id` = `SSL_INVALID` (prova que a lista foi lida) e **nenhum** com `id` =
   `PATH_TRAVERSAL`.

**Armadilhas (medidas em 2026-12-23).**
- **O controle pode dar `OK` sem testar nada.** O módulo só testa doze nomes de parâmetro (`file`, `page`, `path`…). Com
  `?x=1` ele não manda nenhum pedido e responde `OK` com `[]`. Só o campo `url` percebe; por isso ele está no passo 1.
- **O `&` solto se perde.** Escrito na URL sem `%26`, o `url=b` vira um segundo parâmetro do **nosso** pedido, e o scan
  recebe `?file=a,b`. O achado continua lá, e os passos 2 e 3 passam. Só o campo `url` percebe.
- **Sem `?file=`, o módulo sai `SKIPPED`**, com `[]`. **Sem `active=true`**, também vem `[]`, e o `PATH_TRAVERSAL` nem
  aparece em `moduleStatus`. Nos dois, só o passo 1 percebe.
- **No controle, não troque o que faltar por lista vazia.** `null` é como o Backend diz "não verificado".
- **Não afirme o `payload`.** É a primeira tentativa que deu certo; a ordem da lista pode mudar sem ser defeito.
- **Não afirme a nota, o risco nem o total de achados no request 1.** O `furado-mock` tem as falhas dos outros casos
  também: hoje a nota é 0, com 12 achados.
- **O token é o `{{jwtEnterprise}}`.** Com a qa-pro dá 403 `ACCOUNT_DOMAIN_NOT_VERIFIED`; sem token, 401.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-20 - Path traversal"`
Têm de aparecer 2 requests.

**Ver o vermelho.** Sozinho: no request 2, troque `file=a` por `x=1`, e cai só o passo 1. Depois troque os alvos entre os
dois requests, sem mexer nas asserções, e caem os três passos dos dois. Desfaça no fim. Este caso não nasceu de um bug: a
`env-backend-scan20red` foi quebrada de propósito. Ela acusa qualquer página HTML e não reconhece o arquivo.

| Imagem | Alvo | `moduleStatus` | `pathTraversal` | Passos que acusam |
|---|---|---|---|---|
| `env-backend` (certa) | `furado-mock` | OK | `file`, `/etc/passwd`, CRITICAL | nenhum |
| `env-backend` (certa) | `spa-mock` | OK | `[]` | nenhum |
| `env-backend-scan20red` | `furado-mock` | OK | **`[]`** | request 1, passos 2 e 3 |
| `env-backend-scan20red` | `spa-mock` | OK | **`file`, `/etc/passwd`, CRITICAL** | request 2, passos 2 e 3 |

**Conferido em 2026-12-23** (18081 e a imagem quebrada numa porta à parte, qa-enterprise, pt-BR): a tabela e as
armadilhas acima. O Newman mandou o `%26` como está.

**Rodada 1 em 2026-12-23: dois acertos no request 1.**
1. **As asserções do request 1 não rodam.** Falta o `"listen": "test"` no `event` dele. Sem isso o Newman ignora o script,
   sem avisar: a pasta mostra 2 requests, mas só 3 asserções, todas do `spa-mock`. Na imagem quebrada o request 1 não
   acusou nada. O certo são 6 asserções.
2. **O passo 2 do request 1 não afirma que a lista tem um item só.** Com um achado falso a mais, ou com o mesmo repetido,
   continuou verde. É o mesmo ponto da rodada 1 do SCAN-19.

O resto está certo. Numa cópia com o `listen` posto, na imagem quebrada caíram os passos 2 e 3 dos dois requests. De 30
respostas alteradas, 28 deram vermelho no passo esperado (as 2 que faltam são do item 2) e os 3 controles ficaram verdes.

**Escrito pelo dono, aprovado em 2026-12-23 na segunda rodada: ✅.** O `listen` entrou no request 1, e a pasta mostra 2
requests e 6 asserções, 0 falhas. O passo 2 do request 1 agora afirma a lista com um item só. As 30 respostas alteradas
deram 30 vermelhos, cada uma no passo esperado, e os 3 controles ficaram verdes. Na `env-backend-scan20red` caíram os
passos 2 e 3 dos dois requests. Collection inteira: 18 requests, 49 asserções, 0 falhas, e nenhum request sem `listen`.

### 42. SCAN-21 (P1) · Postman · `collection.json` · acrescentado em 2026-12-23

**O que prova e por quê.** Que o scan ativo acha um SSRF, que é um parâmetro que faz o **servidor** buscar o endereço que o
visitante mandar. O perigo é ele buscar um endereço interno. O exemplo clássico é o `169.254.169.254`, que na nuvem da AWS
entrega as credenciais da máquina. O módulo põe esse endereço no parâmetro e só pode acusar quando a resposta traz o
**conteúdo** dos metadados.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **dois** requests dentro dela. Nome sugerido:
`SCAN-21 - SSRF`.

**Pedido.** Igual ao do SCAN-20. Nos dois, `GET {{baseUrl}}/scan` com `url` e `active=true`, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. Na URL do alvo, o `&` vai como `%26`:
`http://furado-mock:8080/?file=a%26url=b`. Aqui o parâmetro que interessa é o `url=b`. Cada scan leva de 4 a 20 s.

**Request 1, `furado-mock` com `?file=a&url=b`. Afirmar:**
1. 200, `moduleStatus.SSRF` = `OK` e o campo `url` da resposta = `http://furado-mock:8080/?file=a&url=b`.
2. `ssrfFindings` tem **um** item: `parameter` = `url`, `indicator` = `AWS_METADATA`, `severity` = `CRITICAL` e `evidence`
   contém `security-credentials`.
3. Em `score.issues`, **o mesmo item** tem `id` = `SSRF` e `severity` = `CRITICAL`.

**Request 2, `spa-mock` com `?file=a&url=b` (controle). Afirmar:**
1. 200, `moduleStatus.SSRF` = `OK` e o campo `url` da resposta = `http://spa-mock:8080/?file=a&url=b`.
2. `ssrfFindings` é uma lista vazia.
3. Em `score.issues` há um item com `id` = `SSL_INVALID` (prova que a lista foi lida) e **nenhum** com `id` = `SSRF`.

**Armadilhas (medidas em 2026-12-23).**
- **O nome do campo muda.** O módulo e o achado se chamam `SSRF`, mas a lista é `ssrfFindings`.
- **O `&` solto tira o parâmetro do teste.** Sem o `%26`, o scan recebe `?file=a,b`, sem `url=`. O request 1 cai inteiro. O
  controle **passa** nos passos 2 e 3 sem ter testado nada; só o campo `url` percebe.
- **O controle pode dar `OK` sem testar nada.** Com um parâmetro que o módulo não conhece, como `?x=1`, ele responde `OK`
  com `[]`. De novo, só o campo `url` percebe.
- **Sem parâmetro nenhum, o módulo sai `SKIPPED`**, com `[]`. **Sem `active=true`**, também vem `[]`, e o `SSRF` nem
  aparece em `moduleStatus`. Nos dois, só o passo 1 percebe.
- **No controle, não troque o que faltar por lista vazia.** `null` é como o Backend diz "não verificado".
- **Não afirme o `payload`**, a nota, o risco nem o total de achados do request 1. Hoje a nota é 0, com 12 achados.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo. O SCAN-20 usa a mesma URL: rodando os
  dois juntos, o SCAN-21 responde na hora.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-21 - SSRF"`
Têm de aparecer 2 requests e 6 asserções (se você fizer um `pm.test` por passo).

**Ver o vermelho.** Sozinho: no request 2, troque `url=b` por `x=1`, e cai só o passo 1. Depois troque os alvos entre os
dois requests, sem mexer nas asserções, e caem os três passos dos dois. Desfaça no fim. Este caso não nasceu de um bug: a
`env-backend-scan21red` foi quebrada de propósito. Ela acusa qualquer página HTML e não reconhece os metadados.

| Imagem | Alvo | `moduleStatus` | `ssrfFindings` | Passos que acusam |
|---|---|---|---|---|
| `env-backend` (certa) | `furado-mock` | OK | `url`, `AWS_METADATA`, CRITICAL | nenhum |
| `env-backend` (certa) | `spa-mock` | OK | `[]` | nenhum |
| `env-backend-scan21red` | `furado-mock` | OK | **`[]`** | request 1, passos 2 e 3 |
| `env-backend-scan21red` | `spa-mock` | OK | **`url`, `AWS_METADATA`, CRITICAL** | request 2, passos 2 e 3 |

**O que este caso não cobre.** O `spa-mock` devolve sempre a mesma página, sem repetir o parâmetro. Uma página que repete o
endereço era acusada à toa: é o BUG-38, achado ao medir este caso e corrigido em 2026-12-23. O caso dele é o SCAN-26 (ficha 47).

**Conferido em 2026-12-23** (18081 e a imagem quebrada numa porta à parte, qa-enterprise, pt-BR): a tabela e as
armadilhas acima.

**Rodada 1 em 2026-12-24: um acerto no request 1.** O passo 2 não afirmava que a lista tem **um** item só: o `find` parava
no primeiro certo. Com um achado a mais no `file`, ou com o mesmo repetido, continuou verde. É o mesmo ponto da rodada 1
do SCAN-19 e do SCAN-20. O resto estava certo: 26 de 28 respostas alteradas deram vermelho no passo esperado.

**Escrito pelo dono, aprovado em 2026-12-24 na segunda rodada: ✅.** O passo 2 agora afirma a lista com um item só. A pasta
mostra 2 requests e 6 asserções, 0 falhas, na 18081 e na versão atual do Backend (`env-backend-5b30546`). As 28 respostas
alteradas deram 28 vermelhos, cada uma só no passo esperado. Na `env-backend-scan21red` caíram os passos 2 e 3 dos dois
requests. Com `x=1` no controle caiu só o passo 1, e com os alvos trocados caíram os seis. Collection inteira na versão
atual: 20 requests, 55 asserções, 0 falhas.

### 43. SCAN-22 (P1) · Postman · `collection.json` · acrescentado em 2026-12-24

**O que prova e por quê.** Que o scan ativo acha um CORS aberto a qualquer site. CORS é a regra que diz ao navegador quais
outros sites podem ler as respostas deste. O erro perigoso é o servidor devolver em `Access-Control-Allow-Origin` a origem
que veio no pedido, qualquer que seja, junto com `Access-Control-Allow-Credentials: true`. Aí um site malicioso lê os dados
do usuário logado. O módulo manda uma origem inventada, depois a origem `null`, e olha o que volta.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **três** requests dentro dela. Nome sugerido:
`SCAN-22 - CORS`.

- `furado-mock`: devolve qualquer origem, com credenciais. É a falha.
- `spa-mock`: não manda nenhum header de CORS. É o controle mais simples.
- `juice-shop`: responde `*`, sem credenciais. É o controle que tem CORS e mesmo assim não é achado: com `*`, o navegador
  não deixa ler resposta de pedido com login, e o outro site só lê o que já é público.

**Pedido.** Nos três, `GET {{baseUrl}}/scan` com `url` e `active=true`, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. A URL do alvo não leva parâmetro, então aqui não tem
`%26`. Cada scan leva de 4 a 20 s.

**Request 1, `url=http://furado-mock:8080/`. Afirmar:**
1. 200 e `moduleStatus.CORS` = `OK`.
2. Em `corsResult`: `tested` = `true`, `reflectsOrigin` = `true`, `credentialsAllowed` = `true`, `nullOriginAccepted` =
   `true` e `wildcardOrigin` = `false`.
3. Em `score.issues`, há **um** item só com `id` começando por `CORS_`. Ele tem `id` =
   `CORS_REFLECTION_WITH_CREDENTIALS` e `severity` = `CRITICAL`.

**Request 2, `url=http://spa-mock:8080/` (controle sem CORS). Afirmar:**
1. 200 e `moduleStatus.CORS` = `OK`.
2. Em `corsResult`: `tested` = `true`, `allowOriginValue` = `NOT_SET`, e `reflectsOrigin`, `credentialsAllowed`,
   `nullOriginAccepted` e `wildcardOrigin` = `false`.
3. Em `score.issues` há um item com `id` = `SSL_INVALID` (prova que a lista foi lida) e **nenhum** com `id` começando por
   `CORS_`.

**Request 3, `url=http://juice-shop:3000/` (controle com `*`). Afirmar:**
1. 200 e `moduleStatus.CORS` = `OK`.
2. Em `corsResult`: `tested` = `true`, `allowOriginValue` = `*`, `wildcardOrigin` = `true`, e `reflectsOrigin`,
   `credentialsAllowed` e `nullOriginAccepted` = `false`.
3. Igual ao passo 3 do request 2.

**Armadilhas (medidas em 2026-12-24).**
- **Conte os itens `CORS_`, não pare no primeiro certo.** Foi o ponto da rodada 1 do SCAN-19, do SCAN-20 e do SCAN-21. O
  alvo aceita a origem inventada e também a `null`, mas a nota só pode trazer o achado mais grave.
- **Nos controles, afirme `false`, e não "vazio ou falso".** Um campo com o nome errado vem `undefined`, e uma asserção
  frouxa passa com ele. O nome certo é `credentialsAllowed`, sem o `is` na frente.
- **Afirme o `tested`.** Se o alvo não responde, os outros campos também vêm `false`. É como o Backend diz "não testado".
- **`allowOriginValue` nunca vem vazio.** Sem header, ele traz o texto `NOT_SET`.
- **Procure pelo começo do `id`.** São quatro achados possíveis de CORS (`CORS_ORIGIN_REFLECTION`,
  `CORS_WILDCARD_CREDENTIALS`…). Procurando só o do request 1, um controle acusado com outro `id` passaria.
- **Sem `active=true`**, `corsResult` vem `null` e o `CORS` nem aparece em `moduleStatus`. Nos controles, o passo 3 passa
  assim mesmo; os passos 1 e 2 percebem.
- **Não afirme o `allowOriginValue` do request 1.** É a origem que o scan inventou, e ela pode mudar sem ser defeito.
- **Não afirme o `message`.** É texto de tela e muda sem ser defeito. O do Juice Shop mudou em 2026-12-24, no BUG-43.
- **Não afirme a nota, o risco nem o total de achados.** O `furado-mock` tem as falhas dos outros casos, e o Juice Shop tem
  as dele.
- **O token é o `{{jwtEnterprise}}`.** Com a qa-pro dá 403 `ACCOUNT_DOMAIN_NOT_VERIFIED`; sem token, 401.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo. O SCAN-19 usa as mesmas URLs do
  `furado-mock` e do `spa-mock`: rodando os dois juntos, esses dois respondem na hora.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-22 - CORS"`
Têm de aparecer 3 requests e 9 asserções (se você fizer um `pm.test` por passo).

**Ver o vermelho.** Sozinho: troque os alvos do request 1 e do request 2, sem mexer nas asserções, e caem os passos 2 e 3
dos dois. Depois ponha o `spa-mock` no request 3, e cai só o passo 2. Desfaça no fim. Este caso não nasceu de um bug: as
duas imagens abaixo foram quebradas de propósito. A `env-backend-scan22red` inverte a comparação da origem. A
`env-backend-scan22curinga` toma qualquer valor do header por origem devolvida, e só o request 3 percebe.

| Imagem | Alvo | `moduleStatus` | `reflectsOrigin` | Achado `CORS_` | Passos que acusam |
|---|---|---|---|---|---|
| `env-backend` (certa) | `furado-mock` | OK | `true` | `CORS_REFLECTION_WITH_CREDENTIALS`, CRITICAL | nenhum |
| `env-backend` (certa) | `spa-mock` | OK | `false` | nenhum | nenhum |
| `env-backend` (certa) | `juice-shop` | OK | `false` | nenhum | nenhum |
| `env-backend-scan22red` | `furado-mock` | OK | **`false`** | **`CORS_NULL_ORIGIN`, MEDIUM** | request 1, passos 2 e 3 |
| `env-backend-scan22red` | `spa-mock` | OK | **`true`** | **`CORS_ORIGIN_REFLECTION`, HIGH** | request 2, passos 2 e 3 |
| `env-backend-scan22red` | `juice-shop` | OK | **`true`** | **`CORS_ORIGIN_REFLECTION`, HIGH** | request 3, passos 2 e 3 |
| `env-backend-scan22curinga` | `juice-shop` | OK | **`true`** | **`CORS_ORIGIN_REFLECTION`, HIGH** | request 3, passos 2 e 3 |

**O que este caso não cobre.** A origem devolvida sem credenciais (`CORS_ORIGIN_REFLECTION`), o `*` com credenciais e o
site que só aceita `null`. Cada um precisaria de um alvo próprio.

**Conferido em 2026-12-24** (18081 e as imagens quebradas em portas à parte, qa-enterprise, pt-BR): a tabela e as
armadilhas acima. Alterei a resposta um campo por vez: 53 mudanças, cada uma percebida só no passo esperado. A collection
inteira com três requests a mais, numa cópia, não esbarrou em limite nenhum.

**Rodada 1 em 2026-12-26: quatro acertos.** Rodei o caso como está e em cópias.
1. **Os três requests vão com `active=false`.** O módulo de CORS não roda. Como está, 4 das 6 asserções falham, e as duas
   que passam são o "nenhum `CORS_`" dos controles, que passa sem ter testado nada.
2. **O campo é `corsResult`, e não `cors`.** Só com o `active=true`, os três primeiros testes ainda falham:
   `body.cors` vem `undefined`.
3. **O passo 2 está incompleto.** Faltam `reflectsOrigin`, `nullOriginAccepted` e `wildcardOrigin` nos três requests, e o
   `allowOriginValue` nos dois controles. Sem eles, o request 3 fica verde com o `spa-mock` no lugar do Juice Shop.
4. **O passo 3 está incompleto.** Falta o `id` no request 1 e o `SSL_INVALID` nos controles. Sem o `SSL_INVALID`, uma
   lista que não veio conta como lista sem achado.

Com os acertos 1 e 2 numa cópia, o caso fica verde e as duas imagens quebradas acusam, mas só pela nota. Das 53 respostas
alteradas, ele percebe 28: o acerto 3 resolve 20 das que faltam, e o acerto 4, as outras 5. A contagem dos itens `CORS_`
já está certa. Os outros casos da collection continuam verdes (55 asserções).

**Rodada 2 em 2026-12-26: faltam três acertos, todos no passo 2.** O `active=true`, o `corsResult` e o passo 3 estão
certos. Duas das seis asserções falham no ambiente bom.
1. **Dois valores esperados estão trocados.** No `spa-mock`, o `allowOriginValue` é o texto `NOT_SET`, e não `null`. No
   Juice Shop, o `wildcardOrigin` é `true`, e não `false`.
2. **No `furado-mock`, `nullOriginAccepted` e `wildcardOrigin` só conferem o tipo.** `true` e `false` são os dois
   booleanos, então passa com o valor errado. O certo é `true` e `false`, nessa ordem.
3. **O `tested` saiu dos três requests.** Ele estava na rodada 1.

Com o acerto 1 numa cópia, o caso fica verde, as duas imagens quebradas acusam nos passos 2 e 3, e as trocas de alvo caem
como a ficha diz. Das 53 respostas alteradas, ele percebe 48: o acerto 2 resolve duas das que faltam, e o acerto 3, as
outras três. Os outros casos da collection continuam verdes (55 asserções).

**Escrito pelo dono, aprovado em 2026-12-26 na terceira rodada: ✅.** A pasta mostra 3 requests e 6 asserções, 0 falhas, na
18081: os passos 1 e 2 ficaram no mesmo `pm.test`, por isso são 6 e não 9. As 53 respostas alteradas deram vermelho. Na
`env-backend-scan22red` caíram as seis asserções, e na `env-backend-scan22curinga`, as duas do request 3. Com os alvos do
request 1 e do 2 trocados caíram as quatro deles, e com o `spa-mock` no request 3 caiu só a do passo 2. Collection inteira:
23 requests, 61 asserções, 0 falhas.

### 44. SCAN-23 (P1) · Postman · `collection.json` · acrescentado em 2026-12-26

**O que prova e por quê.** Que o scan ativo acha um redirecionamento aberto: um parâmetro que manda o visitante para
qualquer endereço que vier nele. O golpe é mandar um link que começa com o site de confiança e termina numa página falsa. O
módulo põe um endereço de fora em nomes conhecidos (`redirect`, `next`, `url`…) e olha para onde o site manda. Só pode
acusar quando o visitante **sai** do site.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **dois** requests dentro dela. Nome sugerido:
`SCAN-23 - Open redirect`.

- `furado-mock`: em `?redirect=`, manda para o endereço que veio, qualquer que seja. É a falha.
- `spa-mock`: em `?next=`, manda para o login do próprio site e guarda o endereço que veio num parâmetro:
  `/entrar?volta=https://…`. É o controle, e é o falso positivo clássico: há um redirecionamento, e o endereço de fora
  aparece nele, mas o visitante não sai do site. Este desvio entrou no `spa-mock` em 2026-12-26, para este caso.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e **`active=true`**, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. A URL do alvo não leva parâmetro: o scan testa os
nomes sozinho. Cada scan leva de 3 a 25 s.

**Afirmar:**

| Passo | Campo | Request 1, `url=http://furado-mock:8080/` | Request 2, `url=http://spa-mock:8080/` (controle) |
|---|---|---|---|
| 1 | status HTTP | 200 | 200 |
| 1 | `moduleStatus.OPEN_REDIRECT` | `OK` | `OK` |
| 2 | `openRedirectFindings` | lista com **um** item | lista vazia |
| 2 | `parameter` do item | `redirect` | — |
| 2 | `severity` do item | `HIGH` | — |
| 2 | `vulnerable` do item | `true` | — |
| 2 | `redirectedTo` do item | **começa** com `https://open-redirect-probe` | — |
| 3 | `score.issues`, itens com `id` = `OPEN_REDIRECT` | **um**, com `severity` = `HIGH` | nenhum |
| 3 | `score.issues`, item com `id` = `SSL_INVALID` | não precisa | existe (prova que a lista foi lida) |

**Armadilhas (medidas em 2026-12-26).**
- **`active=true` nos dois.** Sem ele, `openRedirectFindings` vem `[]`, e não `null`, e o `OPEN_REDIRECT` nem aparece em
  `moduleStatus`. O controle **passa** nos passos 2 e 3 sem ter testado nada; só o passo 1 percebe.
- **O nome do campo muda.** O módulo e o achado se chamam `OPEN_REDIRECT`, mas a lista é `openRedirectFindings`.
- **Afirme o tamanho da lista e a quantidade na nota**, não só o primeiro item certo. É o ponto que se repetiu nas rodadas
  1 do SCAN-19, do SCAN-20 e do SCAN-21.
- **No `redirectedTo`, use "começa com", e não "contém".** O desvio para o login também contém o endereço de fora. É o
  começo que prova que o visitante saiu do site.
- **No controle, não troque o que faltar por lista vazia.** `null` é como o Backend diz "não verificado".
- **Não afirme o `testedUrl`**, a nota, o risco nem o total de achados. O `furado-mock` tem as falhas dos outros casos.
- **O token é o `{{jwtEnterprise}}`.** Com a qa-pro dá 403 `ACCOUNT_DOMAIN_NOT_VERIFIED`; sem token, 401.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo. O SCAN-19 e o SCAN-22 usam as mesmas
  URLs: rodando a collection inteira, o SCAN-23 responde na hora.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-23 - Open redirect"`
Têm de aparecer 2 requests e 6 asserções (se você fizer um `pm.test` por passo).

**Ver o vermelho.** Sozinho: troque os alvos entre os dois requests, sem mexer nas asserções, e caem os passos 2 e 3 dos
dois. Depois tire o `active=true`: caem os três passos do request 1 e só o passo 1 do request 2. Desfaça no fim. Este caso
não nasceu de um bug: as duas imagens abaixo foram quebradas de propósito. A `env-backend-scan23red` acusa quem fica no site
e ignora quem sai. A `env-backend-scan23contem` acusa todo redirecionamento que traga o endereço de fora em qualquer parte,
e só o controle percebe.

| Imagem | Alvo | `moduleStatus` | `openRedirectFindings` | Passos que acusam |
|---|---|---|---|---|
| `env-backend` (certa) | `furado-mock` | OK | `redirect`, HIGH | nenhum |
| `env-backend` (certa) | `spa-mock` | OK | `[]` | nenhum |
| `env-backend-scan23red` | `furado-mock` | OK | **`[]`** | request 1, passos 2 e 3 |
| `env-backend-scan23red` | `spa-mock` | OK | **`next`, HIGH** | request 2, passos 2 e 3 |
| `env-backend-scan23contem` | `furado-mock` | OK | `redirect`, HIGH | nenhum |
| `env-backend-scan23contem` | `spa-mock` | OK | **`next`, HIGH** | request 2, passos 2 e 3 |

**O que este caso não cobre.** A falha numa página fora da raiz, como `/ir?url=`. É o BUG-39, e o caso dele é o SCAN-27 (ficha 48).

**Conferido em 2026-12-26** (18081 e as imagens quebradas em portas à parte, qa-enterprise, pt-BR): a tabela e as
armadilhas acima. Alterei a resposta um campo por vez: 27 mudanças, cada uma percebida só no passo esperado. Com o desvio
novo no `spa-mock`, a collection continua verde: 23 requests e 61 asserções.

**Escrito pelo dono, aprovado em 2026-12-26 na primeira rodada: ✅.** A pasta mostra 2 requests e 6 asserções, 0 falhas, na
18081. As 27 respostas alteradas deram vermelho. Na `env-backend-scan23red` caíram os passos 2 e 3 dos dois requests, e na
`env-backend-scan23contem`, só os do controle. Com os alvos trocados caíram os passos 2 e 3 dos dois. Sem o `active=true`
caíram os três do request 1 e só o passo 1 do controle. Collection inteira: 25 requests, 67 asserções, 0 falhas.

Detalhe que não muda o resultado: no `raw` do SCAN-19 e do SCAN-23 há um espaço antes da porta (`furado-mock: 8080`). O
Newman monta o endereço pelo `query`, que está certo. Quem copiar o `raw` para outro lugar recebe 403 `DOMAIN_BLOCKED`.

### 45. SCAN-24 (P1) · Postman · `collection.json` · acrescentado em 2026-12-26

**O que prova e por quê.** Que o scan passivo acha um Host Header Injection: o site monta os próprios endereços com um header
que o visitante controla. O golpe clássico é o e-mail de "redefinir senha": o atacante pede a troca com o host dele no
header, e o link que chega à vítima aponta para o site do atacante. O módulo manda um host inventado em cinco headers e olha
onde ele volta. No redirecionamento ou no cookie, é falha. Só no texto da página, é informativo e não tira nota.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **dois** requests dentro dela. Nome sugerido:
`SCAN-24 - Host header`.

- `furado-mock`: com `X-Forwarded-Host`, redireciona para o host que veio. É a falha.
- `spa-mock`: com `X-Forwarded-Host`, só repete o host no `canonical` da página, sem redirecionar. É o controle: o valor
  volta, o módulo registra, mas não pode virar achado na nota. Isso entrou no `spa-mock` em 2026-12-26, para este caso.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e **`active=false`**, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. Este módulo é passivo, ao contrário dos do SCAN-19 ao
SCAN-23. A URL do alvo não leva parâmetro, e você não manda o `X-Forwarded-Host`: quem manda é o scan. Cada scan leva de 4
a 25 s.

**Afirmar:**

| Passo | Campo | Request 1, `url=http://furado-mock:8080/` | Request 2, `url=http://spa-mock:8080/` (controle) |
|---|---|---|---|
| 1 | status HTTP | 200 | 200 |
| 1 | `moduleStatus.HOST_HEADER` | `OK` | `OK` |
| 2 | `hostHeaderFindings` | lista com **um** item | lista com **um** item |
| 2 | `injectedHeader` do item | `X-Forwarded-Host` | `X-Forwarded-Host` |
| 2 | `reflectionPoint` do item | `LOCATION` | `BODY` |
| 2 | `severity` do item | `HIGH` | `LOW` |
| 2 | `evidence` do item | **começa** com `Location: http://cyberaudit-probe` | não afirmar |
| 3 | `score.issues`, itens com `id` = `HOST_HEADER` | **um**, com `severity` = `HIGH` | nenhum |
| 3 | `score.issues`, item com `id` = `SSL_INVALID` | não precisa | existe (prova que a lista foi lida) |

**Armadilhas (medidas em 2026-12-26).**
- **No controle, a lista não é vazia.** Ela tem um item, `BODY` e `LOW`. O que tem de faltar é o `HOST_HEADER` na nota.
- **O nome do campo muda.** O módulo e o achado se chamam `HOST_HEADER`, mas a lista é `hostHeaderFindings`.
- **Afirme o tamanho da lista e a quantidade na nota**, não só o primeiro item certo. O módulo testa cinco headers, e os
  dois alvos só reagem a um.
- **No `evidence`, use "começa com", e não "contém".** Um desvio para dentro do site, com o host só num parâmetro, também
  conteria o valor.
- **Não afirme o `evidence` do controle.** É texto de tela e muda com o idioma.
- **Use um token de plano pago.** Com a qa-free ou sem token, o scan passivo dá 200, mas a lista vem `null`: o detalhe é
  bloqueado no plano grátis.
- **Não afirme a nota, o risco nem o total de achados.** O `furado-mock` tem as falhas dos outros casos.
- **Não afirme a conformidade (`compliance`).** Ela reprovava o controle por engano no `spa-mock`. É o BUG-46, achado ao
  medir este caso. A 18081 já tem a correção desde 2026-12-28, mas a conformidade fica fora deste caso.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo. O scan passivo e o ativo são guardados
  separados, então este caso não aproveita os do SCAN-19 ao SCAN-23.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-24 - Host header"`
Têm de aparecer 2 requests e 6 asserções (se você fizer um `pm.test` por passo).

**Ver o vermelho.** Sozinho: troque os alvos entre os dois requests, sem mexer nas asserções, e caem os passos 2 e 3 dos
dois. Desfaça no fim. Este caso não nasceu de um bug: as duas imagens abaixo foram quebradas de propósito. A
`env-backend-scan24red` não olha o redirecionamento e trata o texto da página como falha. A `env-backend-scan24corpo` só
trata o texto da página como falha, e só o controle percebe.

| Imagem | Alvo | `moduleStatus` | `hostHeaderFindings` | `HOST_HEADER` na nota | Passos que acusam |
|---|---|---|---|---|---|
| `env-backend` (certa) | `furado-mock` | OK | `LOCATION`, HIGH | HIGH | nenhum |
| `env-backend` (certa) | `spa-mock` | OK | `BODY`, LOW | nenhum | nenhum |
| `env-backend-scan24red` | `furado-mock` | OK | **`[]`** | **nenhum** | request 1, passos 2 e 3 |
| `env-backend-scan24red` | `spa-mock` | OK | **`BODY`, HIGH** | **HIGH** | request 2, passos 2 e 3 |
| `env-backend-scan24corpo` | `furado-mock` | OK | `LOCATION`, HIGH | HIGH | nenhum |
| `env-backend-scan24corpo` | `spa-mock` | OK | **`BODY`, HIGH** | **HIGH** | request 2, passos 2 e 3 |

**O que este caso não cobre.** O host devolvido num cookie (`SET_COOKIE`) e os outros quatro headers. O PDF do mesmo alvo
é o REP-04, em RestAssured (ficha 49).

**Conferido em 2026-12-26** (18081 e as imagens quebradas em portas à parte, qa-enterprise, pt-BR): a tabela e as
armadilhas acima. Alterei a resposta um campo por vez: 33 mudanças, cada uma percebida só no passo esperado. Com o
`canonical` novo no `spa-mock`, a collection continua verde: 25 requests e 67 asserções.

**Escrito pelo dono, aprovado em 2026-12-28 na primeira rodada: ✅.** A pasta mostra 2 requests e 6 asserções, 0 falhas, na
18081. As 33 respostas alteradas deram vermelho, cada uma só no passo esperado. Na `env-backend-scan24red` caíram os passos
2 e 3 dos dois requests, e na `env-backend-scan24corpo`, só os do controle. Com os alvos trocados caíram os passos 2 e 3 dos
dois. Collection inteira: 27 requests, 73 asserções, 0 falhas.

Detalhe que não muda o resultado: o `raw` do request 2 tem um espaço antes da porta (`spa-mock: 8080`), como já acontecia no
SCAN-19 e no SCAN-23. O Newman usa o `query`, que está certo.

### 46. SCAN-25 (P1) · Postman · `collection.json` · acrescentado em 2026-12-28

**O que prova e por quê.** Duas coisas que o scan passivo olha. A primeira é a documentação da API aberta: com o
`/v3/api-docs` na mão, o atacante tem a lista de todas as rotas. A segunda são os métodos HTTP perigosos: um `PUT` ou um
`DELETE` sem senha pode deixar gravar ou apagar arquivo. As duas têm um falso positivo clássico, o site que responde 200
para tudo, e é isso que o controle testa.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **dois** requests dentro dela. Nome sugerido:
`SCAN-25 - Documentação de API e métodos HTTP`.

- `furado-mock`: tem um `/v3/api-docs` de verdade e aceita `PUT`, `DELETE` e `TRACE`. É a falha.
- `spa-mock`: devolve a mesma página em `/v3/api-docs` e em qualquer outro caminho, e aceita qualquer método na raiz, até um
  inventado. É o controle: nada disso prova falha. A parte dos métodos entrou no `spa-mock` em 2026-12-28, para este caso.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e **`active=false`**, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. A URL do alvo não leva parâmetro nem caminho: quem
procura o `/v3/api-docs` e manda os métodos é o scan. Cada scan leva de 3 a 25 s.

**Afirmar:**

| Passo | Campo | Request 1, `url=http://furado-mock:8080/` | Request 2, `url=http://spa-mock:8080/` (controle) |
|---|---|---|---|
| 1 | status HTTP | 200 | 200 |
| 1 | `moduleStatus.API_DOCS` | `OK` | `OK` |
| 1 | `moduleStatus.HTTP_METHODS` | `OK` | `OK` |
| 2 | `apiDocsExposure` | lista com **um** item: `path` `/v3/api-docs`, `type` `OPENAPI_JSON`, `severity` `HIGH` | lista **vazia** (`[]`) |
| 3 | `dangerousHttpMethods` | **três** itens: `PUT` `HIGH`, `DELETE` `HIGH`, `TRACE` `LOW` (campos `method` e `severity`) | lista **vazia** (`[]`) |
| 4 | `score.issues`, `id` que **começa** com `API_DOCS` | **um**: `API_DOCS_OPENAPI_JSON`, `severity` `MEDIUM` | nenhum |
| 4 | `score.issues`, `id` = `DANGEROUS_HTTP_METHOD` | **três**: dois `HIGH` e um `LOW` | nenhum |
| 4 | `score.issues`, `id` = `SSL_INVALID` | não precisa | existe (prova que a lista foi lida) |

**Armadilhas (medidas em 2026-12-28).**
- **A ordem dos métodos muda.** Ela é sorteada quando o backend inicia: em três containers, saíram três ordens. Procure
  cada método pelo nome, nunca pela posição. Um teste por posição passa hoje e quebra no próximo reinício.
- **A gravidade da documentação tem dois valores, de propósito.** É `HIGH` em `apiDocsExposure` e `MEDIUM` em `score.issues`.
- **O `TRACE` é `LOW`, de propósito.** Os navegadores já bloqueiam o ataque que ele permitia.
- **Os três métodos têm o mesmo `id` na nota.** O nome do método só aparece no `title`, que muda com o idioma. Na nota,
  conte os itens e as gravidades. O nome você já conferiu no passo 3.
- **No controle, use "começa com `API_DOCS`".** O `id` leva o tipo no fim (`API_DOCS_SWAGGER_UI`, `API_DOCS_REDOC`…). Procurar
  só o `API_DOCS_OPENAPI_JSON` deixaria os outros passarem.
- **No controle, afirme a lista vazia, e não a ausência do campo.** Com a qa-free ou sem token, o scan dá 200, mas as duas
  listas vêm `null`: o detalhe é bloqueado no plano grátis.
- **Não afirme a nota, o risco nem o total de achados.** O `furado-mock` tem as falhas dos outros casos. No scan passivo
  aparece também um `DEBUG_ENDPOINT`: é o `/.env` do SCAN-19, visto por outro módulo.
- **Não afirme `title`, `risk` nem `description`.** São texto de tela.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado. O pedido é igual ao do SCAN-24, então, rodando a
  collection inteira, este caso responde na hora. É o mesmo scan, e o resultado vale.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-25 - Documentação de API e métodos HTTP"`
Têm de aparecer 2 requests e 8 asserções (se você fizer um `pm.test` por passo).

**Ver o vermelho.** Sozinho: troque os alvos entre os dois requests, sem mexer nas asserções, e caem os passos 2, 3 e 4 dos
dois. Desfaça no fim. Este caso não nasceu de um bug: as duas imagens abaixo foram quebradas de propósito, uma por módulo. A
`env-backend-scan25docs` só olha se a página abre como HTML, sem ler o conteúdo. A `env-backend-scan25metodos` usa ao
contrário a conferência com o método inventado.

| Imagem | Alvo | `apiDocsExposure` | `dangerousHttpMethods` | Passos que acusam |
|---|---|---|---|---|
| `env-backend` (certa) | `furado-mock` | `/v3/api-docs`, HIGH | os três | nenhum |
| `env-backend` (certa) | `spa-mock` | `[]` | `[]` | nenhum |
| `env-backend-scan25docs` | `furado-mock` | **`[]`** | os três | request 1, passos 2 e 4 |
| `env-backend-scan25docs` | `spa-mock` | **19 itens** | `[]` | request 2, passos 2 e 4 |
| `env-backend-scan25metodos` | `furado-mock` | `/v3/api-docs`, HIGH | **`[]`** | request 1, passos 3 e 4 |
| `env-backend-scan25metodos` | `spa-mock` | `[]` | **os três** | request 2, passos 3 e 4 |

**O que este caso não cobre.** Swagger UI, ReDoc e OpenAPI em YAML, que têm conferência própria no módulo, e método que pede
senha (401 ou 403). O módulo de documentação sem resposta a tempo é o SCAN-18.

**Conferido em 2026-12-28** (18081 e as imagens quebradas em portas à parte, qa-enterprise, pt-BR): a tabela e as
armadilhas acima. Alterei a resposta um campo por vez: 49 mudanças, cada uma percebida só no passo esperado, e a mesma
resposta com os métodos em outra ordem continua verde. O scan ativo dá o mesmo resultado nesses campos. Com o controle novo no
`spa-mock`, a collection continua verde: 27 requests e 73 asserções.

**Escrito pelo dono, aprovado em 2026-12-28 na segunda rodada: ✅.** A pasta mostra 2 requests e 7 asserções, 0 falhas, na
18081. São 7, e não 8, porque o controle confere as duas listas vazias num teste só.

- **Primeira rodada, dois acertos no request 1.** O nome do método era aceito em três campos (`method`, `name` ou
  `httpMethod`), e na nota só o `API_DOCS_OPENAPI_JSON` era contado. Com o campo trocado de nome, ou com um
  `API_DOCS_SWAGGER_UI` a mais na nota, o teste ficava verde.
- **Segunda rodada.** As 49 respostas alteradas e mais essas três deram vermelho, cada uma só no passo esperado. Com os métodos
  em outra ordem, continua verde. Na `env-backend-scan25docs` caiu só a parte da documentação, e na
  `env-backend-scan25metodos`, só a dos métodos, nos dois requests. Com os alvos trocados, caiu tudo menos o passo 1.
  Collection inteira: 29 requests, 80 asserções, 0 falhas.

### 47. SCAN-26 (P1) · Postman · `collection.json` · acrescentado em 2026-12-28

**O que prova e por quê.** Que o scan sabe separar duas páginas parecidas. As duas mostram o endereço de metadados do Google
que o scan pôs no parâmetro. Numa, o servidor foi mesmo buscar esse endereço, e a resposta é a recusa do Google: isso é SSRF. Na
outra, a página só repetiu a URL que recebeu, como faz um login que guarda para onde voltar: isso não é nada. O BUG-38 era
acusar a segunda como SSRF crítico. O SCAN-21 não percebia, porque o controle dele não repete o parâmetro.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **dois** requests dentro dela. Nome sugerido:
`SCAN-26 - Endereço repetido não é SSRF`. Os dois endereços entraram nos alvos em 2026-12-28, para este caso.

- `furado-mock`, em `/proxy?url=`: com o endereço do Google, devolve a página de recusa dele. É a falha.
- `spa-mock`, em `/login?url=`: repete o que recebeu no `canonical` e num campo escondido. É o controle.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e **`active=true`**, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. O alvo leva caminho e um parâmetro só, então não há
`&` para codificar. Cada scan leva de 4 a 27 s.

**Afirmar:**

| Passo | Campo | Request 1, `url=http://furado-mock:8080/proxy?url=b` | Request 2, `url=http://spa-mock:8080/login?url=b` (controle) |
|---|---|---|---|
| 1 | status HTTP | 200 | 200 |
| 1 | `moduleStatus.SSRF` | `OK` | `OK` |
| 1 | `url` da resposta | `http://furado-mock:8080/proxy?url=b` | `http://spa-mock:8080/login?url=b` |
| 2 | `ssrfFindings` | lista com **um** item | lista **vazia** (`[]`) |
| 2 | `parameter` do item | `url` | — |
| 2 | `indicator` do item | `GCP_METADATA` | — |
| 2 | `severity` do item | `CRITICAL` | — |
| 2 | `evidence` do item | **contém** `Missing Metadata-Flavor` | — |
| 3 | `score.issues`, itens com `id` = `SSRF` | **um**, com `severity` = `CRITICAL` | nenhum |
| 3 | `score.issues`, item com `id` = `SSL_INVALID` | não precisa | existe (prova que a lista foi lida) |

**Armadilhas (medidas em 2026-12-28).**
- **O campo `url` da resposta é o que prova que o controle testou algo.** Com `/login?x=1` ou com `/?url=b`, o scan responde
  `OK` com a lista vazia, igualzinho ao certo, sem ter passado pela página que repete. Só o `url` percebe.
- **Sem o `/proxy`, o request 1 acha outra falha.** Em `/?url=b`, o `furado-mock` responde como AWS, que é o SCAN-21. O
  `indicator` sai `AWS_METADATA`.
- **No `evidence`, não procure `computeMetadata`.** Esse texto também está no endereço que o scan enviou, e era ele que
  enganava no BUG-38. O `Missing Metadata-Flavor` só existe na resposta do Google.
- **É `active=true`.** No scan passivo o módulo nem aparece em `moduleStatus`, e a lista vem `[]`. O controle passaria nos
  passos 2 e 3.
- **Sem parâmetro nenhum, o módulo sai `SKIPPED`**, também com `[]`.
- **Use a qa-enterprise.** Com a qa-pro, o scan ativo dá 403: o domínio não é verificado na conta dela.
- **No controle, afirme a lista vazia, e não a ausência do campo.** `null` é como o Backend diz "não verificado".
- **Não afirme a nota, o risco nem o total de achados do request 1.** O `furado-mock` tem as falhas dos outros casos.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo. Nenhum outro caso usa estes endereços.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-26 - Endereço repetido não é SSRF"`
Têm de aparecer 2 requests e 6 asserções (se você fizer um `pm.test` por passo).

**Ver o vermelho.** Sozinho: no request 2, troque `url=b` por `x=1`, e cai só o passo 1. Depois troque os alvos entre os dois
requests, sem mexer nas asserções, e caem os três passos dos dois. Desfaça no fim. Este caso nasceu de um bug, e o vermelho de
verdade é a `env-backend-d7f4468`, a versão de antes do conserto. A `env-backend-scan26demais` foi quebrada de propósito:
conserta demais, e para de achar o Google.

| Imagem | Alvo | `moduleStatus.SSRF` | `ssrfFindings` | Passos que acusam |
|---|---|---|---|---|
| `env-backend` (certa) | `/proxy` | OK | `url`, `GCP_METADATA`, CRITICAL | nenhum |
| `env-backend` (certa) | `/login` | OK | `[]` | nenhum |
| `env-backend-d7f4468` (BUG-38) | `/proxy` | OK | `url`, `GCP_METADATA`, CRITICAL | nenhum |
| `env-backend-d7f4468` (BUG-38) | `/login` | OK | **`url`, `GCP_METADATA`, CRITICAL** | request 2, passos 2 e 3 |
| `env-backend-scan26demais` | `/proxy` | OK | **`[]`** | request 1, passos 2 e 3 |
| `env-backend-scan26demais` | `/login` | OK | `[]` | nenhum |

**O que este caso não cobre.** O endereço devolvido no redirecionamento, que é o BUG-39 e fica no SCAN-27. As outras formas de
escrever o endereço na página (JSON, JavaScript, entidade HTML) ficam com o teste do Backend, `SsrfEnderecoRepetidoTest`.

**Conferido em 2026-12-28** (18081 e as outras imagens em portas à parte, qa-enterprise, pt-BR): a tabela e as armadilhas
acima. Alterei a resposta um campo por vez: 37 mudanças, cada uma percebida só no passo esperado. Em inglês, o resultado é o
mesmo. Com os endereços novos nos alvos, a collection continua verde: 29 requests e 80 asserções.

**Escrito pelo dono, aprovado em 2026-12-28 na primeira rodada: ✅.** A pasta mostra 2 requests e 6 asserções, 0 falhas, na
18081. As 37 respostas alteradas deram vermelho, cada uma só no passo esperado. Na `env-backend-d7f4468`, a do BUG-38, caíram
os passos 2 e 3 do controle. Na `env-backend-scan26demais`, os passos 2 e 3 do request 1. Com os alvos trocados, caiu tudo, e
com `x=1` no controle, só o passo 1. Collection inteira: 31 requests, 86 asserções, 0 falhas.

### 48. SCAN-27 (P1) · Postman · `collection.json` · acrescentado em 2026-12-28

**O que prova e por quê.** O par do SCAN-26, agora no header `Location`. As duas páginas respondem ao scan com um
redirecionamento para um endereço interno, e as falhas são diferentes. Numa, o site só manda o **visitante** para a URL que
recebeu: é open redirect. Na outra, o **servidor** buscou o endereço interno, e o serviço de lá respondeu mandando para o
`/login` dele: é SSRF. O BUG-39 era trocar uma pela outra: a primeira saía como SSRF crítico, e o open redirect não aparecia.
Cada request é o controle do outro.

**Preparar.** Nada no ambiente. Na collection, uma pasta própria com os **dois** requests dentro dela. Nome sugerido:
`SCAN-27 - Endereço no redirecionamento não é SSRF`. Os dois endereços entraram no `spa-mock` em 2026-12-28, para este caso.

- `/ir?url=`: redireciona para o endereço recebido. Com `url=b`, é uma página normal.
- `/buscar?url=`: com `http://127.0.0.1/`, redireciona para `http://127.0.0.1/login`. Com o resto, é uma página normal.

São os dois no `spa-mock` porque o `furado-mock` já tem um open redirect na raiz, o do SCAN-23, e ele entraria na contagem.

**Pedido.** Nos dois, `GET {{baseUrl}}/scan` com `url` e **`active=true`**, e os headers
`Authorization: Bearer {{jwtEnterprise}}` e `Accept-Language: pt-BR`. O alvo leva um parâmetro só, então não há `&` para
codificar. Cada scan leva perto de 20 s.

**Afirmar:**

| Passo | Campo | Request 1, `url=http://spa-mock:8080/ir?url=b` | Request 2, `url=http://spa-mock:8080/buscar?url=b` |
|---|---|---|---|
| 1 | status HTTP | 200 | 200 |
| 1 | `moduleStatus.SSRF` e `moduleStatus.OPEN_REDIRECT` | `OK` e `OK` | `OK` e `OK` |
| 1 | `url` da resposta | `http://spa-mock:8080/ir?url=b` | `http://spa-mock:8080/buscar?url=b` |
| 2 | `openRedirectFindings` | lista com **um** item | lista **vazia** (`[]`) |
| 2 | `parameter` do item | `url` | — |
| 2 | `severity` do item | `HIGH` | — |
| 2 | `testedUrl` do item | **contém** `/ir?url=` | — |
| 3 | `ssrfFindings` | lista **vazia** (`[]`) | lista com **um** item |
| 3 | `parameter` do item | — | `url` |
| 3 | `indicator` do item | — | `INTERNAL_REDIRECT` |
| 3 | `severity` do item | — | `CRITICAL` |
| 3 | `evidence` do item | — | `Location: http://127.0.0.1/login` |
| 4 | `score.issues`, itens com `id` = `OPEN_REDIRECT` | **um**, com `severity` = `HIGH` | nenhum |
| 4 | `score.issues`, itens com `id` = `SSRF` | nenhum | **um**, com `severity` = `CRITICAL` |

**Armadilhas (medidas em 2026-12-28).**
- **No `evidence`, o que prova é o `/login`.** O `127.0.0.1` foi o próprio scan que mandou. Procurar só por ele aceita o
  endereço devolvido, que é o engano do BUG-39.
- **No `testedUrl`, confira o `/ir`.** O módulo testa `url` também na raiz. Antes do conserto ele só testava a raiz, e por isso
  não via esta falha.
- **É `active=true`.** No scan passivo, os dois módulos nem aparecem em `moduleStatus`, e as duas listas vêm `[]`.
- **Não esqueça o caminho nem o `?url=b`.** Na raiz, em `/?url=b`, os módulos saem `OK` com as duas listas vazias. Em `/ir` sem
  parâmetro, o SSRF sai `SKIPPED`.
- **Use a qa-enterprise.** Com a qa-pro, o scan ativo dá 403: o domínio não é verificado na conta dela.
- **Nas listas vazias, afirme a lista, e não a ausência do campo.** `null` é como o Backend diz "não verificado".
- **Não afirme a nota nem o risco.** O request 1 fica com nota menor que o request 2, mesmo sendo a falha mais leve. É a escada de
  pesos, anotada no BUG-14.
- **Cache.** Repetir em menos de 2 min devolve o resultado guardado, que é o mesmo. Nenhum outro caso usa estes endereços.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "SCAN-27 - Endereço no redirecionamento não é SSRF"`
Têm de aparecer 2 requests e 8 asserções (se você fizer um `pm.test` por passo).

**Ver o vermelho.** Sozinho: troque os alvos entre os dois requests, sem mexer nas asserções, e caem os quatro passos dos dois.
Desfaça no fim. Este caso nasceu de um bug, e o vermelho de verdade é a `env-backend-9fe0033`, a versão de antes do conserto. A
`env-backend-scan27demais` foi quebrada de propósito: conserta demais, e desconta tudo que começa com o endereço enviado.

| Imagem | Alvo | `openRedirectFindings` | `ssrfFindings` | Passos que acusam |
|---|---|---|---|---|
| `env-backend` (certa) | `/ir` | `url`, HIGH | `[]` | nenhum |
| `env-backend` (certa) | `/buscar` | `[]` | `url`, `INTERNAL_REDIRECT`, CRITICAL | nenhum |
| `env-backend-9fe0033` (BUG-39) | `/ir` | **`[]`** | **`url`, `INTERNAL_REDIRECT`, CRITICAL** | request 1, passos 2, 3 e 4 |
| `env-backend-9fe0033` (BUG-39) | `/buscar` | `[]` | `url`, `INTERNAL_REDIRECT`, CRITICAL | nenhum |
| `env-backend-scan27demais` | `/ir` | `url`, HIGH | `[]` | nenhum |
| `env-backend-scan27demais` | `/buscar` | `[]` | **`[]`** | request 2, passos 3 e 4 |

**O que este caso não cobre.** O site que guarda a URL no `next` do login, que não é falha nenhuma, e a página que já redireciona
na visita normal. Ficam com os testes do Backend, `SsrfEnderecoNoLocationTest` e `OpenRedirectPaginaPedidaIntegrationTest`. O
site que sempre redireciona para um endereço interno é o BUG-41, ainda aberto.

**Conferido em 2026-12-28** (18081 e as outras imagens em portas à parte, qa-enterprise, pt-BR): a tabela e as armadilhas
acima. Alterei a resposta um campo por vez: 57 mudanças, cada uma percebida só no passo esperado. Em inglês, o resultado é o
mesmo. Com os endereços novos no `spa-mock`, a collection continua verde: 31 requests e 86 asserções.

**Escrito pelo dono, aprovado em 2026-12-28 na primeira rodada: ✅.** A pasta mostra 2 requests e 6 asserções, 0 falhas, na
18081. São 6, e não 8, porque os passos 2 e 3 ficaram num teste só. As 57 respostas alteradas deram vermelho, cada uma só no
passo esperado. Na `env-backend-9fe0033`, a do BUG-39, caiu só o `/ir`, nos passos 2, 3 e 4. Na `env-backend-scan27demais`, só o
`/buscar`, nos passos 3 e 4. Com os alvos trocados, caiu tudo. Collection inteira: 33 requests, 92 asserções, 0 falhas.

### 49. REP-04 (P1) · RestAssured · na classe `RelatorioPdfTest` · acrescentado em 2026-12-28

**O que prova e por quê.** Que o laudo em PDF sai quando há achado de Host Header ou de Path Traversal, e que o achado está
escrito nele. O BUG-44 era o PDF responder 500 sempre que havia um dos dois, por causa de uma seta que a fonte não tem. O erro
estava em **duas seções**, escritas à parte, e por isso são dois testes, mais o controle.

**Preparar.** Nada no ambiente. Token da qa-enterprise, que a classe já forja em `tokenQaEnterprise()`. O `baixarPdfEnterprise`
do REP-03 tem a URL fixa do `limpo-mock`: aqui a URL e o `active` mudam a cada teste. O PDFBox já está no `pom.xml`, e o REP-01
mostra como abrir o PDF.

**Pedidos e o que afirmar.** `GET /scan/report/pdf`, com `Authorization` da qa-enterprise e `Accept-Language: pt-BR`. Um `@Test`
por linha:

| # | `url` | `active` | Resposta | Texto do PDF |
|---|---|---|---|---|
| 1 | `http://furado-mock:8080/` | `false` | 200 e `application/pdf` | contém `HOST HEADER INJECTION` e `X-Forwarded-Host -> reflected in LOCATION` |
| 2 | `http://traversal-mock:8080/?file=a` | **`true`** | 200 e `application/pdf` | contém `PATH TRAVERSAL / LFI` e `param: file -> /etc/passwd` |
| 3 (**controle**) | `http://limpo-mock:8080/` | `false` | 200 e `application/pdf` | contém `http://limpo-mock:8080/`, e **não** contém `HOST HEADER INJECTION` nem `PATH TRAVERSAL / LFI` |

O controle garante que o título só sai quando há achado. O endereço do alvo, nele, prova que o PDF foi lido de verdade: num PDF
em branco, as duas ausências também dariam certo.

**Armadilhas (medidas em 2026-12-28).**
- **O texto sai com dois espaços em volta da seta:** `X-Forwarded-Host  ->  reflected in LOCATION`. Troque toda sequência de
  espaços e quebras de linha por um espaço só antes de comparar.
- **Só 200 e `application/pdf` não bastam.** Um conserto que engole o erro entrega o PDF sem a seção. É 200, e parece certo.
- **Procurar só `X-Forwarded-Host` ou `file` também não basta.** Os dois estão na lista de achados, no começo do laudo, mesmo sem a
  seção.
- **Respeite as maiúsculas do título.** `Host Header Injection` e `Path Traversal / LFI` saem também na conta da nota, e
  "Path traversal" aparece até no PDF do `limpo-mock`, na lista do que o scan passivo não testou. Se comparar sem diferenciar
  maiúsculas, o PDF sem a seção passa e o controle cai.
- **O texto em português sai sem acento** ("parametro", "Injecao"). As frases da tabela são iguais em inglês.
- **No teste 2, é `active=true`.** No passivo, o PDF sai com 200 e sem a seção.
- **Pegue o corpo como bytes** (`asByteArray()`). Passando por `String`, o PDF estraga e o PDFBox dá erro. Nos bytes crus, sem
  abrir o PDF, o texto não aparece, porque é comprimido.
- **Não compare o PDF inteiro.** O histórico do alvo entra no laudo ("CHANGES DETECTED"), e ele muda de uma vez para outra.
- **Use a qa-enterprise.** A qa-pro recebe 403, porque os domínios não são dela, e a qa-free recebe 402.
- **No controle, a URL vai com a barra final.** O PDF escreve o alvo do jeito que foi pedido. Sem a barra, o teste só passa
  quando pega do cache o scan que o REP-03 fez com ela; sozinho, cai. O cache trata as duas formas como o mesmo alvo, então,
  depois de rodar sem a barra, espere 2 min (acrescentada em 2026-12-29).

**Como rodar só a classe** (em `api-restassured/`): `mvn test "-Dtest=RelatorioPdfTest"`. Rodam junto o REP-01, o REP-02 e o REP-03,
7 testes no total. Os testes 1 e 2 levam perto de 25 s cada um, porque fazem o scan. Repetir em menos de 2 min sai do cache.

**Ver o vermelho.** Sozinho: no teste 1, troque `furado-mock` por `limpo-mock`; no teste 2, tire o `active=true`; no controle, use o
`furado-mock`. Cada um tem de cair no texto, com 200. Desfaça no fim. As imagens que o Claude sobe na revisão:

| Imagem | Teste 1 | Teste 2 | Teste 3 |
|---|---|---|---|
| `env-backend` (certa) | passa | passa | passa |
| `env-backend-bug43` (antes do conserto) | **500** | **500** | passa |
| `env-backend-rep04meia` (o erro volta só na seção de Path Traversal) | passa | **500** | passa |
| `env-backend-rep04semsecao` (200, mas sem as duas seções) | **cai no texto** | **cai no texto** | passa |

**O que este caso não cobre.** A rota do PDF por `scanId`, que usa o mesmo gerador. O emoji no nome da marca e no nome da conta, que
davam o mesmo erro, ficam com o teste do Backend, `PdfTextoForaDaFonteTest`. O texto cortado e o rótulo de gravidade (BUG-45)
ficam com o `PdfReportLayoutTest`.

**Conferido em 2026-12-28** (18081 e as outras imagens em portas à parte), no RestAssured, com uma classe descartável fora do
repositório: a tabela das imagens e as armadilhas acima. Troquei a resposta por outra alterada, uma por vez: 43 mudanças, cada uma
percebida só no teste esperado.

**Escrito pelo dono, aprovado em 2026-12-29 na segunda rodada: ✅.** Na primeira, os testes 2 e 3 procuravam `PATH TRAVERSAL /LFI`,
sem o espaço depois da barra, e a URL do controle estava sem a barra final. A classe dá 7 testes, 0 falhas, na 18081. As três
imagens com defeito caem como na tabela, com o controle passando em todas. As 43 respostas alteradas deram vermelho, cada uma só
no teste esperado. Suíte inteira: 108 testes, 0 falhas.

### 50. DOM-03 (P1) · Postman · `collection.json` · acrescentado em 2026-12-29

**O que prova e por quê.** Que a conta cadastra um domínio, não cadastra o mesmo duas vezes, vê o domínio na lista e consegue
apagá-lo, sem perder os outros. É o primeiro caso do bloco B. O cadastro é o que libera o scan ativo e o PDF: uma lista que
mostra o código errado, ou um "apagar" que não apaga, chega direto no cliente. O DOM-01 só testa a recusa do scan, e o DOM-02
é manual.

**Preparar.** O ambiente já está pronto: a conta `qa-dom03`, PRO, só deste caso, e o token dela, `{{jwtDom03}}`, que o script da
collection cria sozinho. A conta tem um domínio fixo, `fixo.dom03.cyberaudit.test`, que o caso **nunca apaga**. Ele é o controle.

**Se você usa o aplicativo do Postman, importe de novo a `collection.json` e o `environment.local.json` antes de começar.** Os
dois mudaram em 2026-12-29. Se exportar por cima com a versão antiga aberta, o `{{jwtDom03}}` some.

Na collection, uma pasta própria com os **seis** requests, nesta ordem. Nome sugerido: `DOM-03 - Cadastro de domínio`.

**Pedidos.** Em todos, `Authorization: Bearer {{jwtDom03}}` e `Accept-Language: pt-BR`. Nos dois `POST`, também
`Content-Type: application/json`.

| # | Request | Corpo |
|---|---|---|
| 1 | `POST {{baseUrl}}/domains` | `{"host":"https://DOM03-{{$timestamp}}.cyberaudit.test/caminho"}` |
| 2 | `POST {{baseUrl}}/domains` | `{"host":"http://{{dom03Host}}/outro"}` |
| 3 | `GET {{baseUrl}}/domains` | — |
| 4 | `DELETE {{baseUrl}}/domains/{{dom03Id}}` | — |
| 5 | `GET {{baseUrl}}/domains` | — |
| 6 | `DELETE {{baseUrl}}/domains/{{dom03Id}}` | — |

O request 1 guarda três valores da resposta em variáveis da collection, como no AUTH-05: `id` em `dom03Id`, `host` em
`dom03Host` e `verificationToken` em `dom03Token`. O endereço vai sujo de propósito, com `https://`, maiúsculas e caminho: o
produto tem de guardar só o domínio, em minúsculas. No request 2 ele vai escrito de outro jeito, e ainda assim é o mesmo.

**Afirmar:**

| Request | Status | O que conferir no corpo |
|---|---|---|
| 1. Cadastrar | 201 | `host` casa com `^dom03-\d+\.cyberaudit\.test$` |
| 1 | | `verified` = `false` e `verifiedAt` = `null` |
| 1 | | `verificationToken` casa com `^cyberaudit-verify=[0-9a-f]{32}$` |
| 1 | | `id` é um texto não vazio |
| 2. Repetir | 409 | `message` = `Domínio já cadastrado nesta conta.` |
| 3. Listar | 200 | **um** item com `host` = `{{dom03Host}}`, e nele `id` = `{{dom03Id}}`, `verified` = `false` e `verificationToken` = `{{dom03Token}}` |
| 3 | | **um** item com `host` = `fixo.dom03.cyberaudit.test` (controle) |
| 4. Apagar | 204 | sem corpo |
| 5. Listar | 200 | **nenhum** item com o `id` nem com o `host` do domínio apagado |
| 5 | | **um** item com `host` = `fixo.dom03.cyberaudit.test` (controle) |
| 6. Apagar de novo | 404 | `message` = `Domínio não encontrado.` |

**Armadilhas (medidas em 2026-12-29).**
- **O 204 não prova que apagou.** Quem prova é o request 5. Há uma versão com defeito que responde 204 e não apaga nada.
- **Sem o domínio fixo, o request 5 aceita uma lista vazia.** Aí um "apagar" que leva todos os domínios da conta passa calado.
- **Guarde as variáveis antes dos `expect`.** Um `expect` que falha interrompe o teste ali. Se o `set` vier depois, um erro no
  request 1 derruba também os outros, e você não vê onde está o problema.
- **No request 2, use `{{dom03Host}}`, e não outro `{{$timestamp}}`.** O horário muda a cada segundo: seria um domínio novo, com
  201. Às vezes passaria, às vezes não.
- **Não use um nome fixo no request 1.** Se uma execução parar antes do 4, o domínio fica na conta e a próxima começa com 409.
- **Procure pelo `host` ou pelo `id`, nunca por `[0]`.** A lista vem do mais novo para o mais antigo. E não afirme o tamanho da
  lista inteira: uma execução interrompida deixa sobra. Afirme quantos itens têm aquele `host`.
- **Não compare o item da lista com a resposta do cadastro inteira.** O `createdAt` vem com mais casas no cadastro.
- **Nos requests 4 e 6, o `id` só existe se o 1 passou.** Sem a variável, vai o texto `{{dom03Id}}` no
  endereço, e o `DELETE` responde 400.
- **O token é o `{{jwtDom03}}`.** Com o da qa-pro ou o da qa-enterprise, quase tudo passa, porque as duas também cadastram; só o
  domínio fixo não aparece. Com a qa-free, o cadastro dá 402.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "DOM-03 - Cadastro de domínio"`. São 6 requests, leva poucos
segundos, e pode repetir quantas vezes quiser. Este caso não faz scan, então não tem cache.

**Ver o vermelho.** Sozinho, um por vez, e desfaça no fim:

| Mudança | O que tem de cair |
|---|---|
| Trocar o método do request 4 para `GET` | o 4 (405), o 5 (o domínio continua na lista) e o 6 (204, porque é ele que apaga) |
| No request 2, trocar o corpo para `{"host":"novo-{{dom03Host}}"}` | só o 2 (201). Sobra um domínio na conta, sem problema |
| Nos testes, trocar `fixo.dom03` por `naoexiste.dom03` | só o controle, no 3 e no 5 |

**Não ponha o `id` do domínio fixo no `DELETE`:** ele seria apagado de verdade. Se acontecer, o seed repõe, na raiz do
`cyberaudit-qa`: `docker compose -f env/docker-compose.test.yml up --no-deps seeder`.

As imagens que o Claude sobe na revisão:

| Imagem | O que ela faz de errado | O que tem de cair |
|---|---|---|
| `env-backend` (certa) | — | nada |
| `env-backend-dom03naoapaga` | o `DELETE` responde 204 e não apaga | o 5 e o 6 |
| `env-backend-dom03apagatudo` | o `DELETE` apaga todos os domínios da conta | só o controle do 5 |
| `env-backend-dom03semlimpeza` | guarda o endereço como foi digitado | o `host` do 1 e o 2 |

**O que este caso não cobre.** Verificar a posse do domínio (DOM-02) e mexer no domínio de outra conta, que é a linha de
isolamento do bloco B. O cadastro aceita qualquer texto como domínio: é o BUG-49, aberto, e não entra aqui.

**Conferido em 2026-12-29** (18081 e as três imagens em portas à parte), numa collection descartável fora do repositório: as
tabelas e as armadilhas acima. Alterei as respostas uma por vez: 39 mudanças, cada uma percebida no request esperado. Com o
script novo, a collection continua verde: 33 requests e 92 asserções, 0 falhas.

**Escrito pelo dono, aprovado em 2026-12-29 na segunda rodada: ✅.** Na primeira, os dois cabeçalhos do request 4 estavam com
`"Key"`, com K maiúsculo. O Postman só lê `"key"` e não avisa: o `DELETE` saiu sem o token, deu 401, e caíram o 4, o 5 e o 6. O
nome da pasta também estava sem um espaço, e o `--folder` não a achava. Agora a pasta mostra 6 requests e 6 asserções, 0 falhas,
na 18081. As 39 respostas alteradas foram percebidas no request esperado, e as três imagens com defeito derrubaram o que a tabela
diz. A collection inteira tem 39 requests e 98 asserções, 0 falhas.

### 51. AGEN-01 (P1) · Postman · `collection.json` · acrescentado em 2026-12-29

**O que prova e por quê.** Que a conta agenda um scan, não agenda a mesma página duas vezes, pausa, retoma e apaga, sem mexer
nos outros agendamentos. O agendamento roda sozinho, sem ninguém olhando: uma pausa que não pausa, ou uma hora lida no fuso
errado, só aparece quando o cliente reclama. O UI-03 passa pela tela; este confere o que a API guarda.

**Preparar.** O ambiente já está pronto: a conta `qa-agen01`, PRO, só deste caso, e o token dela, `{{jwtAgen01}}`, que o script
da collection cria sozinho. O fuso da conta é o de São Paulo. Ela tem um agendamento fixo, `fixo.agen01.cyberaudit.test`,
ligado, que o caso **nunca toca**. Ele é o controle. A próxima execução dele é em 2099, então o agendador nunca o roda.

**Se você usa o aplicativo do Postman, importe de novo a `collection.json` e o `environment.local.json` antes de começar.** Os
dois mudaram em 2026-12-29. Editando direto no JSON, não precisa.

Na collection, uma pasta própria com os **nove** requests, nesta ordem. Nome: `AGEN-01 - Agendamentos`.

**Pedidos.** Em todos, `Authorization: Bearer {{jwtAgen01}}` e `Accept-Language: pt-BR`. Nos dois `POST`, também
`Content-Type: application/json`.

| # | Request | Corpo |
|---|---|---|
| 1 | `POST {{baseUrl}}/scheduled-scans` | `{"host":"https://AGEN01-{{$timestamp}}.cyberaudit.test/Login/","frequency":"daily","preferredHour":8}` |
| 2 | `POST {{baseUrl}}/scheduled-scans` | `{"host":"http://www.{{agen01Host}}/Login","frequency":"WEEKLY","preferredHour":20}` |
| 3 | `GET {{baseUrl}}/scheduled-scans` | — |
| 4 | `PATCH {{baseUrl}}/scheduled-scans/{{agen01Id}}/toggle` | — |
| 5 | `GET {{baseUrl}}/scheduled-scans` | — |
| 6 | `PATCH {{baseUrl}}/scheduled-scans/{{agen01Id}}/toggle` | — |
| 7 | `DELETE {{baseUrl}}/scheduled-scans/{{agen01Id}}` | — |
| 8 | `GET {{baseUrl}}/scheduled-scans` | — |
| 9 | `PATCH {{baseUrl}}/scheduled-scans/{{agen01Id}}/toggle` | — |

O request 1 guarda dois valores da resposta em variáveis da collection, como no DOM-03: `id` em `agen01Id` e `host` em
`agen01Host`. O endereço vai sujo de propósito: o produto separa o domínio, em minúsculas, do caminho, que fica como foi
escrito, sem a barra final.

**Afirmar:**

| Request | Status | O que conferir no corpo |
|---|---|---|
| 1. Criar | 201 | `id` é um texto não vazio |
| 1 | | `host` casa com `^agen01-\d+\.cyberaudit\.test$` |
| 1 | | `path` = `/Login` |
| 1 | | `frequency` = `DAILY` e `preferredHour` = `8` |
| 1 | | `timezone` = `America/Sao_Paulo` |
| 1 | | `nextRun` casa com `T11:00:00Z$` (8h em São Paulo são 11h em UTC) |
| 1 | | `lastRun` = `null` |
| 1 | | `enabled` = `true`, `active` = `false` e `notifyEmail` = `false` |
| 2. Repetir | 409 | `message` = `Este endereço já tem um agendamento. Pause ou remova o atual para mudar a frequência.` |
| 3. Listar | 200 | **um** item com `host` = `{{agen01Host}}`, e nele `id` = `{{agen01Id}}`, `path` = `/Login` e `enabled` = `true` |
| 3 | | **um** item com `host` = `fixo.agen01.cyberaudit.test`, com `enabled` = `true` (controle) |
| 4. Pausar | 200 | `id` = `{{agen01Id}}` e `enabled` = `false` |
| 5. Listar | 200 | o mesmo item do request 3, agora com `enabled` = `false` |
| 5 | | o fixo continua lá, com `enabled` = `true` (controle) |
| 6. Retomar | 200 | `id` = `{{agen01Id}}` e `enabled` = `true` |
| 7. Apagar | 204 | sem corpo |
| 8. Listar | 200 | **nenhum** item com o `id` nem com o `host` do agendamento apagado |
| 8 | | o fixo continua lá, com `enabled` = `true` (controle) |
| 9. Mexer no apagado | 404 | `message` = `Agendamento não encontrado.` |

**Armadilhas (medidas em 2026-12-29).**
- **O 200 da pausa não prova que ela foi gravada.** Quem prova é o request 5. Há uma versão com defeito que responde
  `enabled` = `false` e não grava nada.
- **No fixo, confira também o `enabled`.** Só contar o item deixa passar uma pausa que pausa todos.
- **O `toggle` inverte, não recebe o estado.** Mandar duas vezes volta ao começo. Se rodar os requests à mão, siga a ordem.
- **Não compare o `nextRun` inteiro.** O dia muda. Só a hora é fixa. E não troque o `11` por `8`: seria aceitar a hora no fuso
  errado.
- **No request 2, o `/Login` tem de ir igual.** `/login`, em minúsculas, é outra página e dá 201. Frequência e hora diferentes
  não contam: continua sendo repetido.
- **No request 2, use `{{agen01Host}}`, e não outro `{{$timestamp}}`.** Seria um domínio novo, com 201.
- **Guarde as variáveis antes dos `expect`**, e procure pelo `host` ou pelo `id`, nunca por `[0]`.
- **Confira o `"key"` dos cabeçalhos, em minúsculas.** O Postman ignora `"Key"` sem avisar, e o request sai sem o token: 401.
- **Nos requests 4, 6, 7 e 9, o `id` só existe se o 1 passou.** Sem a variável, o produto responde 400.
- **O token é o `{{jwtAgen01}}`.** Com o da qa-pro quase tudo passa; só o fixo não aparece. Com a qa-free, criar dá 402.
- **Cada execução interrompida deixa um agendamento, e a conta PRO só pode ter 10, contando o fixo.** Depois disso, o request 1 dá 402. Para
  limpar: `docker exec env-postgres-1 psql -U cyberaudit_qa -d cyberaudit_qa -c "DELETE FROM scheduled_scans WHERE host LIKE '%agen01-%'"`.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "AGEN-01 - Agendamentos"`. São 9 requests, leva poucos
segundos, e pode repetir quantas vezes quiser. Nenhum scan roda durante o caso.

**Ver o vermelho.** Sozinho, um por vez, e desfaça no fim:

| Mudança | O que tem de cair |
|---|---|
| Trocar o método do request 4 para `GET` | o 4 (405), o 5 (continua ligado) e o 6 (é ele que pausa) |
| No request 2, trocar `/Login` por `/outra` | só o 2 (201). Sobra um agendamento: limpe com o comando acima |
| No request 1, trocar a hora para `9` | só o 1 |
| Nos testes, trocar `fixo.agen01` por `naoexiste.agen01` | só o controle, no 3, no 5 e no 8 |

**Não ponha o `id` do agendamento fixo no `PATCH` nem no `DELETE`:** ele mudaria de verdade. Se acontecer, o seed repõe, na raiz
do `cyberaudit-qa`: `docker compose -f env/docker-compose.test.yml up --no-deps seeder`.

As imagens que o Claude sobe na revisão:

| Imagem | O que ela faz de errado | O que tem de cair |
|---|---|---|
| `env-backend` (certa) | — | nada |
| `env-backend-agen01naopausa` | o `PATCH` responde certo e não grava | o 5 e o 6 |
| `env-backend-agen01mexeemtodos` | pausar e apagar valem para todos os agendamentos da conta | só o controle do 5 e o do 8 |
| `env-backend-agen01criaerrado` | lê a hora em UTC e não reconhece o `www.` como o mesmo site | o `nextRun` do 1 e o 2 |

**O que este caso não cobre.** O scan rodar na hora marcada, porque o agendador passa uma vez por minuto e o caso teria de esperar.
O aviso por e-mail, o limite de 10 e mexer no agendamento de outra conta, que é a linha de isolamento do bloco B. Também ficam
fora os bugs abertos: BUG-35 (agendar sem domínio), BUG-50 (retomar roda na hora) e BUG-51 (scan ativo sem posse).

**Conferido em 2026-12-29** (18081 e as três imagens em portas à parte), numa collection descartável fora do repositório: as
tabelas e as armadilhas acima. Alterei as respostas uma por vez: 61 mudanças, cada uma percebida no request esperado. Com o
script novo, a collection continua verde: 39 requests e 98 asserções, 0 falhas.

**Escrito pelo dono, aprovado em 2027-01-02 na segunda rodada: ✅.** Na primeira, caíam 6 dos 9 requests, todos por digitação:
`toogle` no lugar de `toggle` no endereço do 4, do 6 e do 9 (404), e erro de sintaxe nos testes do 2 e do 7. O 7 e o 9 mandavam
o token no `Accept-Language`, o que não derruba nada e só aparece na leitura. **Para mudar um endereço direto no JSON, mude o
`raw` e o `path`:** o newman usa o `path`, e só com o `raw` certo continua 404. Agora a pasta mostra 9 requests e 9 asserções,
0 falhas, na 18081. As 61 respostas alteradas foram percebidas no request esperado, e as três imagens com defeito derrubaram o
que a tabela diz. A collection inteira tem 48 requests e 107 asserções, 0 falhas.

### 52. HIST-01 (P1) · Postman · `collection.json` · acrescentado em 2027-01-02

**O que prova e por quê.** Que o scan aparece no Histórico com a nota certa, nas quatro listas que a tela usa, e que uma conta não
vê o scan da outra. Cada lista tem a sua consulta no banco, e cada consulta filtra a conta por si: uma pode vazar com as outras
certas. O AUTHZ-01 já prova isso para o laudo aberto pelo `id`. As listas não tinham caso nenhum.

**Preparar.** O ambiente já está pronto, com duas contas PRO só deste caso:

| Conta | Token | O que ela já tem no Histórico |
|---|---|---|
| `qa-hist01` (faz os scans) | `{{jwtHist01}}` | `fixo.hist01.cyberaudit.test`, nota 77; e um scan antigo de `furado-mock/proxy`, nota 99 |
| `qa-hist01b` (nunca faz scan) | `{{jwtHist01b}}` | **um** scan, no mesmo `furado-mock`, com `url` = `http://furado-mock:8080/proxy?url=outra-conta` e nota 88 |

O scan antigo está lá para a lista ter a chance de errar e mostrar o velho. A segunda conta tem um scan no **mesmo domínio** para a
lista ter a chance de misturar as duas. Com a segunda conta vazia, uma lista que devolve sempre `[]` passaria.

**Se você usa o aplicativo do Postman, importe de novo a `collection.json` e o `environment.local.json` antes de começar.** Os
dois mudaram em 2027-01-02. Editando direto no JSON, não precisa.

Na collection, uma pasta própria com os **dez** requests, nesta ordem. Nome: `HIST-01 - Histórico`.

**Pedidos.** Todos são `GET`, com `Accept-Language: pt-BR` e `Authorization: Bearer` com o token da coluna.

| # | Request | Token |
|---|---|---|
| 1 | `{{baseUrl}}/scan?url=http://furado-mock:8080/?v={{$timestamp}}&active=false` | `{{jwtHist01}}` |
| 2 | `{{baseUrl}}/scan?url=http://furado-mock:8080/proxy?url=a%26v={{$timestamp}}&active=false` | `{{jwtHist01}}` |
| 3 | `{{baseUrl}}/history/recent` | `{{jwtHist01}}` |
| 4 | `{{baseUrl}}/history/overview` | `{{jwtHist01}}` |
| 5 | `{{baseUrl}}/history/paths` | `{{jwtHist01}}` |
| 6 | `{{baseUrl}}/history/furado-mock?path=/proxy` | `{{jwtHist01}}` |
| 7 | `{{baseUrl}}/history/recent` | `{{jwtHist01b}}` |
| 8 | `{{baseUrl}}/history/overview` | `{{jwtHist01b}}` |
| 9 | `{{baseUrl}}/history/paths` | `{{jwtHist01b}}` |
| 10 | `{{baseUrl}}/history/furado-mock` | `{{jwtHist01b}}` |

Os requests 1 e 2 guardam dois valores cada um, em variáveis da collection: a `url` e a nota (`score.score`) da resposta. Nomes:
`hist01UrlRaiz`, `hist01NotaRaiz`, `hist01UrlProxy` e `hist01NotaProxy`.

**Afirmar** (status 200 em todos):

| Request | O que conferir no corpo |
|---|---|
| 1. Scan da raiz | `url` casa com `^http:\/\/furado-mock:8080\/\?v=\d+$`, e `score.score` é um número |
| 2. Scan do `/proxy` | `url` casa com `^http:\/\/furado-mock:8080\/proxy\?url=a&v=\d+$`, e `score.score` é um número **diferente** da nota da raiz |
| 3. Recentes | o item `[0]` é o do `/proxy` e o `[1]` é o da raiz: `url` e `score` iguais aos guardados |
| 3 | nos dois, `host` = `furado-mock`, `activeMode` = `false` e `origin` = `MANUAL` |
| 4. Visão geral | **um** item com `host` = `furado-mock`, com a `url` e a nota do `/proxy`, que foi o último |
| 4 | **um** item com `host` = `fixo.hist01.cyberaudit.test`, com `score` = `77` (controle) |
| 5. Páginas | **um** item com `host` = `furado-mock` e `path` = `/`, com a `url` e a nota da raiz |
| 5 | **um** item com `host` = `furado-mock` e `path` = `/proxy`, com a `url` e a nota do `/proxy` |
| 5 | **um** item com `host` = `fixo.hist01.cyberaudit.test`, com `score` = `77` (controle) |
| 6. Uma página do domínio | o `[0]` é o do `/proxy` (`url` e nota); há pelo menos **dois** itens; **todos** têm `/proxy` na `url` |
| 7, 8, 9 e 10. A outra conta | a lista tem **um item só**, com `url` = `http://furado-mock:8080/proxy?url=outra-conta` e `score` = `88` |
| 9 | no item, também `path` = `/proxy` |

**Armadilhas (medidas em 2027-01-02).**
- **No request 2, o `&` de dentro do alvo vai como `%26`.** Com `&`, o `v` não chega ao alvo. O endereço fica sempre igual, o
  segundo scan sai do cache e não entra no Histórico: a partir da segunda execução caem também o 3 e o 4.
- **No scan, a nota está em `score.score`. No Histórico, está direto em `score`.**
- **Guarde a nota como número, sem `String()`.** O Histórico devolve número, e `"58"` não é igual a `58`.
- **Não escreva as notas 16 e 58 no teste.** São as de hoje, e mudam se um peso mudar. Compare com as guardadas.
- **Aqui o `[0]` é certo, no 3 e no 6:** a ordem faz parte do que se prova, e só este caso usa a conta. No 4 e no 5, procure pelo
  `host` e pelo `path`.
- **Nos requests 7 a 10, confira o tamanho da lista.** Procurar só o item do 88 deixa passar o scan da outra conta ao lado dele.
- **Os dois tokens são parecidos.** O da segunda conta tem um `b` no fim.
- **Guarde as variáveis antes dos `expect`**, e confira o `"key"` dos cabeçalhos, em minúsculas.
- **Direto no JSON, a URL aparece duas vezes, no `raw` e em partes.** O newman usa as partes: `path` e `query`.
- **Cada execução deixa dois scans no Histórico.** Depois de umas 200 no mesmo banco, o `fixo` sai da lista do request 5. Para limpar:
  `docker exec env-postgres-1 psql -U cyberaudit_qa -d cyberaudit_qa -c "DELETE FROM scan_records WHERE account_id = 'a0000000-0000-0000-0000-000000000c01' AND url LIKE '%v=%'"`.

**Como rodar só a pasta** (em `api-postman/`):
`npx newman run collection.json -e environment.local.json --folder "HIST-01 - Histórico"`. São 10 requests, leva até uns 10
segundos, e pode repetir quantas vezes quiser. Os dois scans são passivos, no alvo local.

**Ver o vermelho.** Sozinho, um por vez, e desfaça no fim:

| Mudança | O que tem de cair |
|---|---|
| No request 10, trocar o token para `{{jwtHist01}}` | só o 10 |
| No request 6, tirar o `?path=/proxy` | só o 6 |
| No teste do 8, trocar `88` por `87` | só o 8 |
| No request 2, trocar o `%26` por `&` | o 2; da segunda execução em diante, também o 3 e o 4 |

As imagens que o Claude sobe na revisão:

| Imagem | O que ela faz de errado | O que tem de cair |
|---|---|---|
| `env-backend` (certa) | — | nada |
| `env-backend-hist01vaza` | as quatro listas não filtram a conta | o 7, o 8, o 9 e o 10 |
| `env-backend-hist01visaogeral` | só a visão geral se confunde quando outra conta tem um scan mais novo do mesmo domínio | só o 8 |
| `env-backend-hist01antigo` | mostra o scan mais antigo no lugar do mais novo | o 3, o 4, o 5 e o 6 |
| `env-backend-hist01mistura` | trata cada URL como uma página, e ignora o `path` pedido | o 5 e o 6 |

**O que este caso não cobre.** Abrir o laudo pelo `id`, que é do AUTHZ-01; o filtro por data, que depende do fuso; os scans agendados
(`origin=SCHEDULED`); e o visitante, que recebe 401. Também ficam fora os dois bugs achados ao medir: BUG-52 (endereço com mais de
255 letras não entra no Histórico) e BUG-53 (com redirecionamento para outro domínio, a comparação usa o domínio errado).

**Conferido em 2027-01-02** (18081 e as quatro imagens em portas à parte), numa collection descartável fora do repositório: as
tabelas e as armadilhas acima. Alterei as respostas uma por vez: 63 mudanças, cada uma percebida no request esperado. Com o script
novo, a collection continua verde: 48 requests e 107 asserções, 0 falhas.

**Escrito pelo dono, aprovado em 2027-01-02 na terceira rodada: ✅.** Na primeira, caíam 8 dos 10 requests. O mais sério era o
`/history/pages`, que não existe: o produto lê `pages` como nome de domínio e responde 200 com `[]`, e o request 9 passava sem
testar nada. Na segunda, sobravam o `active=true` na `query` do 2 (403), a porta no `host` (o Histórico grava só `furado-mock`) e
um token inexistente no 10. Agora a pasta mostra 10 requests e 10 asserções, 0 falhas, na 18081, duas vezes seguidas. As 63
respostas alteradas foram percebidas no request esperado, e as quatro imagens com defeito derrubaram o que a tabela diz. A
collection inteira tem 58 requests e 117 asserções, 0 falhas.

---

## Revisão: o UI-02 está verde sem testar o que diz (achado 2026-11-15)

Achado ao montar a ficha do UI-04. **É o seu teste, não o produto.** Não mexi nele.

- **O quê.** O spec faz `cy.get('input[placeholder="example.com"]').type('wiremock:8080/health')`.
  O campo já tem "github.com", então o scan vai para `https://github.comwiremock:8080/health`.
  O banco de teste tem **21** desses, nota 15. É o UI-02 rodando.
- **Por que passa.** Duas coisas mascaram:
  1. O host inexistente ganha nota (BUG-16), então aparece "/100".
  2. `cy.contains('wiremock')` no histórico casa com "github.com**wiremock**".
- **O que mudar.** `.clear()` antes do `.type()`, e afirmar o alvo de verdade: o `url` da
  requisição `POST /scan/async` (interceptada) ou o host exato no histórico. Depois disso,
  vale conferir que a nota de `wiremock:8080/health` aparece.
- **Na matriz:** o UI-02 foi de ✅ para ⚠️ até a correção.
- **Depois do fix do BUG-16 (2026-11-22):** `github.comwiremock` não resolve. O
  `POST /scan/async` leva 422 e a tela mostra o aviso de domínio não encontrado, sem nota.
  O spec como está deve falhar no `cy.contains('/100')` (linha 17), depois dos 60 s do
  timeout. É o vermelho verdadeiro, e a correção continua a mesma. Não rodei o spec. O
  aviso eu conferi na tela com `nao-existe-qa.invalid`.

### Passagem da correção (2026-12-17)

Medido no ambiente local (Backend `11fd610`, Frontend `a88d471`) com o `qa-pro`. O seu spec
local já tem o `.clear()`; faltam a espera do Scanner e a prova de que o Histórico registrou
**este** scan.

**O que prova.** Um usuário logado roda pela tela o scan de `wiremock:8080/health`, vê a nota e
encontra esse scan no Histórico.

**Preparar.**
- O login forjado fica como está (`forgeToken` e `onBeforeLoad`).
- Depois do `visit`, espere o Scanner antes de tocar no campo:
  `cy.contains('button', 'PDF').should('be.visible')`.
- Antes do clique, intercepte `POST **/scan/async*` com um apelido.

**Passos.**
1. `.clear()` e `.type('wiremock:8080/health')` no campo.
2. Guarde a hora logo antes do clique em "◈ Scan", dentro de um `cy.then()`.
3. Clique em "◈ Scan" e espere a requisição pelo apelido.
4. Espere o "/100" (60 s, como hoje) e guarde a hora de novo, também dentro de um `.then()`.
5. Clique em "Histórico".

**Afirmar.**
- **O alvo:** na requisição interceptada, `request.query.url` igual a `'wiremock:8080/health'`
  (texto exato), e o status 202. Medido: o `query` chega como
  `{"url":"wiremock:8080/health","active":"false",…}`.
- **O registro deste scan:** o card do host exato, `cy.contains('code', /^wiremock$/)` e, dele,
  `.closest('button')`, contém "Último scan: " seguido de uma das duas horas guardadas, no formato
  da tela (`dd/mm/aaaa HH:mm`). Para formatar igual, use
  `toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit', year: 'numeric' })`, um espaço
  e `toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' })`. Medido: deu
  "17/12/2026 17:11", igual ao card. A tela e o teste rodam no mesmo navegador, então o fuso é o
  mesmo, também na CI.

**Armadilhas (medidas em 2026-12-17).**
- **Sem a espera do Scanner, o seu spec atual falhou 3 de 3 no ambiente bom:** "cy.type() failed
  because the page updated as a result of this command". É a troca da Home para o Scanner (ficha
  14). Numa cópia com a espera do PDF, 2 de 2 verdes.
- **"wiremock" no Histórico sempre aparece.** O `qa-pro` já tem 51 scans do `wiremock` (das
  suítes de API), e a lista ainda tem o card antigo `github.comwiremock` (2026-11-02). Por isso o
  `contains('wiremock')` casa com os dois cards: use o host exato. E só a hora prova que o
  registro é deste scan.
- **Guarde as duas horas.** Com o clique em hh:mm:54, a hora de antes deu 17:17, e o card e a hora
  de depois, 17:18. O registro é gravado um pouco antes da nota aparecer, então também pode cair no
  minuto de antes. Aceitar qualquer uma das duas cobre os dois casos.
- **No Cypress, `new Date()` solto no corpo do teste roda na hora em que o teste é montado**,
  antes do scan, porque os comandos `cy.*` só entram numa fila. Por isso as horas são guardadas
  dentro de `.then()`.
- **Contar as linhas não serve:** a aba "Por domínio" mostra no máximo 50 scans, e o `qa-pro` já
  está no teto. **Comparar a nota também não:** todos os scans do `wiremock` dão 32.

**Ver o vermelho.** Montei no scratchpad dois ambientes alterados; as imagens ficam para a revisão.

| Ambiente | O que muda | Spec atual (`.clear()`, sem espera) | Afirmação nova |
|---|---|---|---|
| 8090, normal | nada | vermelho 3 de 3 ("page updated") | verde |
| 8091, Backend que não grava o Histórico | o scan roda e dá 32, mas nada vai para o Histórico | **verde falso** (1 de 1) | vermelho na hora: card com 17:11, scan às 17:13 |
| 8092, tela que manda o alvo sem o caminho | sai `wiremock:8080`; o card do `wiremock` é atualizado | **verde falso** (1 de 1) | vermelho no `url` |

Cada metade precisa da outra: só o `url` passa no 8091, e só a hora passa no 8092.

**Revisão, rodada 1 (2026-12-17): vermelho no ambiente bom, por três erros na função que formata
a hora.** O resto do spec segue a passagem.
1. `toLocalDateString` não existe; o nome é `toLocaleDateString`. O teste para em
   `TypeError: date.toLocalDateString is not a function`, antes do scan.
2. A hora também usa o método de data. Ele devolve a data junto, e a hora vira
   "17/12/2026, 17:11". Para a hora, o método é `toLocaleTimeString`.
3. O `return` usa aspas simples em `'${data} ${hora}'`. O `${...}` só funciona entre crases;
   com aspas simples, a função devolve o texto "${data} ${hora}" ao pé da letra.

Numa cópia com as três correções: verde 2 de 2 no 8090; vermelho no 8091 (card com 18:30, scan às
18:31) e no 8092 (`url` `wiremock:8080`). As três inversões (o `url` esperado, o status e o host
`github.comwiremock`) também deram vermelho. Numa delas, o scan atravessou a virada do minuto
sozinho (18:32 antes, 18:33 depois), outra prova de que as duas horas são necessárias.

**Rodada 2 (2026-12-17): vermelho.** Os erros 1 e 3 foram corrigidos. A hora continua com
`toLocaleDateString`, e a mensagem do teste mostra o efeito: esperava "17/12/2026 17/12/2026,
18:39", e o card tinha "17/12/2026 18:39". Agora o spec difere da cópia que passou só nessa linha.

**Rodada 3 (2026-12-17): ✅.** Com a hora em `toLocaleTimeString`, o spec ficou igual à cópia que
passou. Rodado o arquivo do dono: verde 2 de 2 no 8090; vermelho no 8091 (card com 18:43, scan às
18:45) e no 8092 (`url` `wiremock:8080`); as três inversões, vermelhas. A suíte inteira do
Cypress deu 8 specs, 12 de 12 verdes em 45 s.

---

## Revisão: o PLAN-02 fica vermelho depois do BUG-20 (2026-11-23)

**É o contrato novo, não regressão.** O teste é seu; não mexi nele.

- **O quê.** O `PlanoCotaScanTest.deveBloquearScanAoAtingirCotaDiariaFree` faz até 15
  `GET /scan` seguidos com o qa-free e espera 403 em cada um até o 402. Desde o fix do
  BUG-20, o FREE tem 5 requisições por minuto. Rodei a suíte em 2026-11-23: 44 / 1 falha /
  2 pulados. A falha é essa: "Tentativa 6 era esperado 403 … but was: <429>".
- **Por que não é bug.** O rate limit vem antes da cota, então o 429 não gasta scan. O caso
  continua provando a mesma coisa: a 11ª chamada que passa do rate limit dá 402. Só não dá
  mais para fazer as 11 em sequência.
- **O que mudar (a direção; a forma é sua).** Tratar o 429 como "espere e repita a mesma
  chamada", sem contar como tentativa. O ritmo possível é 5 de uma vez e depois 1 a cada
  12 s, então as 10 da cota mais a do 402 levam cerca de 1 min e 10 s. Uma asserção a mais,
  se quiser: o `remainingScans` do `/auth/me` não muda com o 429 (o `/auth/me` não passa
  pelo rate limit).
- **Junto com o PLAN-04.** O preparar do PLAN-04 gasta a mesma cota, no mesmo ritmo. Na
  mesma classe, o PLAN-04 reaproveita a cota gasta do PLAN-02 e só precisa de ficha no
  balde para os passos 1 e 2 (ficha 16).
- **Na matriz:** o PLAN-02 foi de ✅ para ⚠️ até a correção.

### Passagem da correção (2026-12-17)

Medido no ambiente local (Backend `11fd610`), com o backend recém-reiniciado. O seu teste atual,
rodado sozinho assim, falha em "Tentativa 6 era esperado 403 … 429 TOO_MANY_REQUESTS".

**O que prova.** Uma conta FREE faz 10 scans no dia, e o 11º leva 402 com mensagem clara. De quebra,
prova que o 429 do rate limit não gasta cota.

**Preparar (a infra já está pronta).**
- **Conta própria:** `qa-plan02@cyberaudit.test`, FREE, usada só neste caso. Está no `env/seed.sql`,
  e as chaves `emailPlan02` e `userIdPlan02` estão no `config.properties`. No `tokenPara`, troque
  `emailFree`/`userIdFree` por elas. Motivo: na suíte, o `AlvoInexistenteTest` e o
  `GateCiLimitTest` (PLAN-04) rodam antes e gastam a cota da `qa-free`. Por isso o PLAN-02 achava
  o 402 na 1ª chamada e passava sem contar nada (o verde emprestado).
- **Pré-condição:** `GET /auth/me` com esse token tem de devolver `remainingScans` 10 e
  `dailyLimit` 10. Se não devolver, falhe com uma mensagem que diga o que fazer: "cota já gasta:
  reinicie o backend (docker restart env-backend-1)". A cota e o rate limit ficam na memória do
  backend; reiniciar zera os dois, e na CI o backend sempre nasce novo.

**Pedido.** O mesmo `GET /scan?url=http://127.0.0.1&active=false` de hoje, num laço:
- **429:** espere alguns segundos (`Thread.sleep`) e repita a mesma chamada, **sem contar como
  tentativa**. É o jeito que você já usou no `GateCiLimitTest`. Ponha um teto nos 429 (por exemplo,
  60), para o teste não rodar para sempre se o rate limit travar.
- **403:** conte.
- **402:** guarde a resposta e saia do laço.
- **Qualquer outro status:** falhe na hora, com o corpo na mensagem.

**Afirmar.**
- Exatamente **10** respostas 403 antes do 402.
- O 402 com `error` "402 PAYMENT_REQUIRED" e `message` contendo "Limite diário de 10 scans
  atingido" (as duas asserções que você já tem).
- No fim, `GET /auth/me` devolve `remainingScans` 0.

**Armadilhas (medidas em 2026-12-17).**
- **O 429 vem sem `Retry-After`.** O corpo diz só "Tente novamente em alguns segundos". O balde do
  FREE tem 5 fichas e devolve 1 a cada 12 s. Medido: 5 vezes 403 de uma vez, a 6ª chamada já leva
  429, e depois passa uma chamada a cada 12 s.
- **O `127.0.0.1` gasta cota, e o 429 não.** A cota é contada antes do bloqueio de SSRF, que dá o
  403. O rate limit vem antes da cota: depois de 5 vezes 403 e 2 vezes 429, o `remainingScans`
  estava em 5.
- **Tempo:** com 3 s de espera entre os 429, a rodada levou 73 s (10 vezes 403, 24 vezes 429, um
  402). A suíte fica cerca de 1 min mais longa; hoje o PLAN-02 passa em 0,04 s porque não testa
  nada.
- **Só chegar ao 402 com a mensagem não basta:** isso passou nos dois Backends alterados abaixo. É
  a contagem dos 10 que pega os dois.
- **Depois de rodar, a cota da `qa-plan02` fica gasta** até o backend reiniciar (ou o dia virar em
  UTC). Rodar de novo sem reiniciar cai na pré-condição. É de propósito: um aviso claro é melhor que
  um verde vazio.

**Ver o vermelho.** Montei dois Backends alterados no scratchpad (imagens guardadas para a revisão,
`compose-plan02.yml`). A coluna "só o 402" é uma versão fraca da correção, que trata o 429 mas só
confere o 402 e a mensagem no fim.

| Backend | O que muda | Teste atual | Só o 402 | Proposta |
|---|---|---|---|---|
| normal, recém-reiniciado | nada | vermelho: "Tentativa 6 … 429" | verde | verde, 73 s |
| normal, com a `qa-free` já gasta | o estado da suíte | verde emprestado | verde | vermelho na pré-condição |
| 18089, o 429 gasta cota | rate limit depois da cota | — | **verde falso** | vermelho: 6 vezes 403 |
| 18090, cota de 11 | deixa passar 11 scans | — | **verde falso** | vermelho: 11 vezes 403 |

**Revisão (2026-12-18): ✅ na primeira rodada.** O arquivo do dono, rodado numa cópia:
- verde no backend normal recém-reiniciado;
- vermelho no Backend em que o 429 gasta cota: 7 vezes 403. A tabela diz 6 porque a minha sonda
  esperava 3 s entre os 429, e o teste espera 13 s; com menos 429, sobra cota para mais um 403;
- vermelho na cota de 11: 11 vezes 403;
- vermelho na pré-condição, rodando de novo sem reiniciar;
- vermelho nas três inversões: 11 vezes 403 esperadas, a mensagem "de 11 scans" e 1 scan de sobra.

A suíte inteira deu 93 testes, 0 falhas, 0 pulados. **Sugestão opcional:** parar o laço quando os 403
passarem de 10. Se um dia a cota sumir, o teste como está só falha depois de 60 esperas de 13 s,
cerca de 13 min (conta feita, não medida).
