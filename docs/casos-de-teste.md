# Matriz de casos de teste — CyberAudit QA

Consolida os 26 casos originais do escopo (`CyberAudit QA — Escopo do projeto de
testes.pdf`, 2026-09-29) com os 12 casos do módulo de pagamento (já catalogados em
`payment-module-requests.md` durante a validação do checkout transparente) e 1 caso
novo (PAY-13), depois que o cartão virou opcional sem CPF. 39 casos: 22 P0, 14 P1, 3 P2.
Contagem atual (2026-11-23, com os casos acrescentados depois, como o SSRF-07, o
SCAN-05 a SCAN-16, o UI-04, o PLAN-03 e o PLAN-04): 57 casos — 21 P0, 26 P1, 10 P2.

P0 cobre segurança e regras de negócio centrais — **se um P0 falhar, é bug a
registrar (ver `template-bug.md`), não teste a ajustar.**

Os códigos HTTP citados são o esperado pelo padrão de mercado ou o que o código do
CyberAudit faz hoje (nos casos PAY-*, confirmado contra o código-fonte real do
Backend). Confirme o que a API retorna antes de fixar nos testes de qualquer forma.

## Legenda de Status

| Status | Significado |
|---|---|
| 🔲 A fazer | ainda não escrito |
| ✅ Passou | automatizado e verde |
| 🐛 Bug | achou um bug real — linkar a issue |
| ⚠️ Parcial | uma ferramenta feita (ex. Postman), outra(s) ainda não |

## Autenticação e 2FA

| ID | Área | Cenário | Resultado esperado | Ferramenta | Prioridade | Status |
|---|---|---|---|---|---|---|
| AUTH-01 | Autenticação | Login com credenciais válidas | JWT emitido, acesso liberado | Postman, RestAssured | P0 | ✅ Passou — Postman (2026-10-01) e RestAssured (2026-10-03, `AuthLoginTest`; até 2026-12-15 a classe se chamava `AuthTest2` e o `mvn test` da CI a pulava) |
| AUTH-02 | Autenticação | Senha errada e usuário inexistente | 401 com a mesma mensagem nos dois casos, sem revelar se o usuário existe | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-03, `AuthLoginTest`; até 2026-12-15 a classe se chamava `AuthTest2` e o `mvn test` da CI a pulava: o caso só rodava à mão) |
| AUTH-03 | Autenticação | JWT expirado, assinatura adulterada, `alg: none` | 401 em todos | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-05) |
| AUTH-04 | 2FA | Sem código TOTP, código inválido, código reutilizado | Acesso negado nos três | RestAssured, Cypress | P0 | ✅ RestAssured (2026-11-26, `AuthTotpReplayTest`, qa-free) — BUG-04 corrigido no Backend (2026-11-01, `bugs/BUG-04-totp-replay.md`). Login real → pré-auth (`/auth/me` com ele → 403), `000000` → 422 `Código TOTP inválido.`, código gerado do segredo do seed (`dev.samstevens.totp`) → 200 com sessão (`/auth/me` → 200 com o e-mail do qa-free), novo login e o mesmo código → 422 `Código TOTP já utilizado. Aguarde o próximo código no aplicativo.`, sem `code` → 422 `inválido.`. Vermelho conferido no 8099: o replay dá 200 (é o BUG-04). Ficha 6 em `fichas-da-fila.md`. ✅ Cypress (2026-12-17, `auth-04-replay.cy.js`, conta `qa-auth04-ui`, login real): primeiro código → "Histórico" no menu; "Sair", login de novo e o mesmo código → aviso `Código TOTP já utilizado`, o campo do código continua e o "Histórico" não aparece. Vermelho conferido em três ambientes alterados: Backend que aceita o código repetido, tela que esconde o aviso e tela que mostra o aviso e volta para o login. Ficha 29 em `fichas-da-fila.md`. |
| AUTH-05 | API key | Chamada com API key revogada | 401 | Postman, RestAssured | P1 | ✅ RestAssured (2026-11-26, `ApiKeyRevogadaTest`, qa-pro) — BUG-01 corrigido no Backend (2026-10-29, `bugs/BUG-01-apikey-auth-lazyinit.md`). Cria a chave com nome único (201, `plainKey` começa com `ca_`), chave válida → 200 (controle positivo), revoga (204), revogada → 401 `Autenticação necessária.`, revogar de novo → 409 `API key já revogada.`. O `@AfterEach` revoga a chave se o teste parar no meio: 0 chaves ativas no qa-pro depois do vermelho. Vermelho conferido no 8099: o controle dá 401 em vez de 200 (é o BUG-01). Ficha 5 em `fichas-da-fila.md`. ✅ Postman (2026-12-15, pasta `AUTH-05 - API key revogada`, 5 requests e 8 asserções, Bearer só nos passos 1, 3 e 5): verde duas vezes na 18081; no 8099 só o passo 2 falha (401 em vez de 200), e nenhuma chave fica ativa. Sem o passo 2, a pasta passa no 8099: o controle é o que pega o BUG-01. Ficha 23. |
| AUTHZ-01 | Controle de acesso | Usuário A consulta scan do usuário B pelo ID | 403 ou 404, nunca os dados | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-08) |
| API-01 | API | Pedido errado com sessão válida: agendamento inexistente, JSON quebrado, método que não existe e formato errado, qa-pro, pt-BR | 404, 400, 405 (com `Allow`) e 415, cada um com a sua `message`, e nunca 401. Controles: `GET /auth/me` com a mesma sessão → 200; o `DELETE` sem token → 401 | RestAssured | P2 | ✅ RestAssured (2026-12-22, `ErroDoPedidoTest`, qa-pro, pt-BR, 6 testes). Vermelho conferido no Backend `7afef37` (antes do fix): 401 nos quatro erros, e os dois controles verdes. 21 respostas alteradas, 21 vermelhos. Aprovado na segunda rodada: na primeira, o controle sem token ia para `/schedule-scans`, uma rota que não existe. BUG-28 corrigido no Backend (2026-12-21, `bugs/BUG-28-erro-interno-responde-401.md`). Ficha 37 em `fichas-da-fila.md` |

## Planos e limites

| ID | Área | Cenário | Resultado esperado | Ferramenta | Prioridade | Status |
|---|---|---|---|---|---|---|
| PLAN-01 | Planos | Usuário Free solicita relatório PDF | Bloqueado (recurso Pro) | RestAssured, Cypress | P0 | ✅ Passou — RestAssured (2026-10-09) e Cypress (2026-10-26; Free: botão PDF desabilitado + title "Exportar PDF requer plano PRO ou superior"; controle positivo Pro habilitado) |
| PLAN-02 | Planos | Exceder a cota de scans do plano | Bloqueado com mensagem clara | RestAssured | P1 | ✅ RestAssured (`PlanoCotaScanTest`; corrigido pelo dono em 2026-12-18, aprovado na primeira rodada; ver nota): conta própria `qa-plan02`, exatamente 10 vezes 403 antes do 402, 429 repetido sem contar, `remainingScans` 0 no fim. Esteve ⚠️ de 2026-11-23 até aqui, pelo rate limit do BUG-20 |
| PLAN-03 | Planos | Conta FREE (dona da conta, como todo cadastro) tenta criar API key; controle com conta PRO | FREE → 402 "API Keys requerem plano PRO ou Empresa."; PRO → 201 com `plainKey` (e revogar) | RestAssured | P1 | ✅ RestAssured (2026-11-28, `ApiKeyRevogadaTest`, qa-free e qa-pro com token forjado) — BUG-18 corrigido no Backend e no Frontend (2026-11-17, `bugs/BUG-18-free-cria-api-key.md`). qa-free: 402 com a `message` do plano (o limite de 10 chaves também dá 402, com outra mensagem); qa-pro com o mesmo pedido: 201, `plainKey` começando com `ca_`, `active` true, e `DELETE` 204; nomes com UUID; `@AfterEach` revoga. Vermelho conferido no 8099 (201) e esperando a mensagem do limite. Três rodadas de revisão: token do FREE montado como qa-pro, `DELETE` sem barra (401) e `{id}` com `+` (*error* de path param) |
| PLAN-04 | Planos | Gate de CI (`GET /api-keys/ci`) com a cota do dia gasta e pedindo scan ativo numa conta FREE; controle com conta PRO | Cota gasta → 402 "Limite diário de 10 scans atingido.…"; ativo no FREE → 402 "Scan ativo requer plano PRO ou superior."; PRO → 200 (`threshold=0`) e 422 (`threshold=100`) | RestAssured | P1 | ✅ RestAssured (2026-12-08, `GateCiLimitTest`, qa-free e qa-pro com token forjado) — BUG-19 corrigido no Backend (2026-11-17, `bugs/BUG-19-gate-de-ci-sem-cota.md`). Preparar gasta a cota pelo `/scan` até o 402 (429 → espera 12 s), 13 s antes de cada passo; gate → 402 da cota e 402 do plano; qa-pro → 200 e 422. Vermelho conferido no 8099: o passo 1 dá 403 `DOMAIN_BLOCKED` em vez de 402, e o passo 2 sozinho também. Duas rodadas de revisão: na 1ª o preparar gastava a cota pelo próprio gate |
| PLAN-05 | Planos | Marca do relatório (`/account/branding`) só para conta Empresa: qa-pro, conta individual, tenta gravar e ler; controle com a qa-enterprise, pt-BR | qa-pro: 403 "Branding disponível apenas para contas Empresa." nos dois. qa-enterprise: grava, lê o que gravou e limpa com `null` (200) | RestAssured | P2 | ✅ RestAssured (2026-12-22, `MarcaDoRelatorioTest`, qa-pro e qa-enterprise, pt-BR, 3 testes), aprovado na primeira rodada. Vermelho conferido no Backend `145cf81` (antes do fix): 200 nos dois pedidos da qa-pro, e o controle verde. 26 respostas alteradas, 26 vermelhos. A limpeza deixou as duas contas sem marca, também na versão com o bug. BUG-29 corrigido no Backend (2026-12-21, `bugs/BUG-29-recurso-de-empresa-aberto-para-conta-individual.md`). Ficha 38 em `fichas-da-fila.md` |
| RATE-01 | Rate limit | Exceder o limite por minuto do plano: qa-free (FREE, 5/min) no `GET /scan/verify-check`; controle com o qa-pro logo depois | Chamadas 1–5 → 200; 6ª → 429 `429 TOO_MANY_REQUESTS`; qa-pro → 200 (balde por usuário); 13 s depois → 200 e a seguinte 429 | RestAssured | P1 | ✅ RestAssured (2026-12-08, `RateLimitPlanoTest`, qa-free e qa-pro com token forjado) — BUG-20 corrigido no Backend (2026-11-23, `bugs/BUG-20-rate-limit-isenta-todo-cadastro.md`). 60 s de espera no começo da classe (ordem do Surefire não é fixa); 5×200 com `verified` false, 6ª → 429 com `error` e o começo da `message`; qa-pro → 200; 15 s depois → 200 e a seguinte 429. Vermelho conferido no 8099 (200 na 6ª); com 5 s de espera o passo 4 fica vermelho, com 25 s o passo 5. Aprovado na 1ª rodada |

## Anti-SSRF

| ID | Área | Cenário | Resultado esperado | Ferramenta | Prioridade | Status |
|---|---|---|---|---|---|---|
| SSRF-01 | Anti-SSRF | Alvo `127.0.0.1`, `localhost`, `::1` | Rejeitado | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-11) |
| SSRF-02 | Anti-SSRF | Alvo `169.254.169.254`, `10.x`, `192.168.x` | Rejeitado | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-11) |
| SSRF-03 | Anti-SSRF | Formas alternativas: `2130706433`, `0x7f000001`, `127.1` | Rejeitado | RestAssured | P0 | ✅ RestAssured — decimal/curto (2026-10-11); hex reativado em 2026-11-24, depois do BUG-02 (`bugs/BUG-02-ssrf-hex-nao-normalizado.md`); vermelho conferido no 8099 (200) |
| SSRF-04 | Anti-SSRF | Hostname público que resolve para IP privado | Rejeitado | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-12; hostnames via extra_hosts → IP privado, CI-safe) |
| SSRF-05 | Anti-SSRF | Alvo externo que redireciona para IP interno | Redirecionamento não seguido | RestAssured + WireMock | P1 | ✅ Passou — RestAssured (2026-10-12; redirect 302→interno não seguido, bloqueio no hop) |
| SSRF-06 | Anti-SSRF | Allowlist de teste fora do profile `test` | Allowlist inexistente | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-12; backend 8099 sem profile, juice-shop/wiremock → 403) |
| SSRF-07 | Anti-SSRF | Host disfarçado no `/scan/verify-check` (público): com porta (`127.0.0.1:8081`, `localhost:8081`, `169.254.169.254:80`, `[::1]:443`) e com delimitador (`127.0.0.1/`, `127.0.0.1#`, espaço no fim) | Rejeitado (403), igual ao host sem porta | RestAssured | P1 | ✅ RestAssured (2026-11-24, `SsrfVerifyCheckTest`) — BUG-05 corrigido no Backend (2026-10-29, `bugs/BUG-05-ssrf-host-com-porta.md`); as 7 variantes → 403, controle `juice-shop:3000` → 200; vermelho conferido no 8099 (`127.0.0.1:8081` e `127.0.0.1#` → 200) |

## Domínio e motor de scan

| ID | Área | Cenário | Resultado esperado | Ferramenta | Prioridade | Status |
|---|---|---|---|---|---|---|
| DOM-01 | Domínio | Varredura ativa em domínio não verificado | Recusada | Postman, RestAssured | P0 | ✅ Passou — RestAssured (2026-10-05) e Postman (2026-10-06) |
| DOM-02 | Domínio | Fluxo feliz da posse: cadastrar o domínio, publicar o token em `/.well-known/cyberaudit.txt`, verificar | Domínio verificado; scan ativo e PDF liberados nele | Manual (automatizado depois) | P1 | ✅ Manual (2026-12-17, pelo dono, na conta PRO pessoal dele, host `www.cyberauditapp.com`, conta fora da lista da equipe): os oito passos do roteiro deram o esperado, incluindo os dois bloqueios do scan ativo. Sem prints (ver nota). O automatizado fica para depois: pede CA de teste e HTTPS confiável no WireMock |
| DOM-03 | Domínio | Cadastrar um domínio com o endereço sujo (`https://`, maiúsculas, caminho), repetir escrito de outro jeito, listar, apagar, listar e apagar de novo. Conta própria, `qa-dom03`, PRO | 201 com o domínio limpo e não verificado; 409; um item só, com o mesmo `id` e o mesmo código; 204; o domínio some e o fixo da conta fica; 404 | Postman | P1 | ✅ 2026-12-29, 6 requests e 6 asserções. Ficha 50 em `fichas-da-fila.md` |
| AGEN-01 | Agendamentos | Agendar uma página com o endereço sujo, repetir com `www.`, listar, pausar, listar, retomar, apagar, listar e mexer no apagado. Conta própria, `qa-agen01`, PRO, fuso de São Paulo | 201 com o domínio limpo, o caminho e a próxima execução na hora do fuso da conta; 409; a pausa e a retomada aparecem na lista; 204; o agendamento some e o fixo da conta segue ligado; 404 | Postman | P1 | ✅ 2027-01-02, 9 requests e 9 asserções. Ficha 51 em `fichas-da-fila.md` |
| HIST-01 | Histórico | Escanear duas páginas do mesmo domínio e ler as quatro listas: recentes, visão geral, páginas e uma página do domínio. Outra conta, com um scan no mesmo domínio, lê as mesmas listas. Contas próprias, `qa-hist01` e `qa-hist01b`, PRO | O mais novo primeiro; um item por domínio, com o último scan; um item por página, cada uma com a sua nota; o scan antigo não toma o lugar do novo; a outra conta só vê o scan dela | Postman | P1 | ✅ 2027-01-02, 10 requests e 10 asserções. Ficha 52 em `fichas-da-fila.md` |
| SCAN-01 | Motor | Varredura passiva no alvo controlado | Módulos esperados com status OK | RestAssured | P0 | ✅ RestAssured (2026-11-24, `ScanMotorTest`) — BUG-03 corrigido no Backend (2026-10-29, `bugs/BUG-03-scan-http-porta-nao-padrao.md`); passivo em `http://juice-shop:3000/` → 200 e `httpStatus` 200, `moduleStatus` presente e não vazio, todo módulo `OK` fora `CERT_TRANSPARENCY` e `CVE`, que dependem de serviço externo (BUG-16, ficha 3); vermelho conferido com `juice-shop:3999` (422 `TARGET_UNREACHABLE`) |
| SCAN-02 | Motor | Alvo com atraso forçado no WireMock | Busca da página sem resposta a tempo: `moduleStatus.HTTP_FETCH` ERROR, headers não verificados (`HEADERS_UNVERIFIED`), nota de resultado parcial | RestAssured + WireMock | P1 | ✅ RestAssured (2026-12-16, `LaudoStubsTest`, qa-pro, pt-BR, um scan de ~55 s): no `lento-mock`, 200 com `httpStatus` 0, `HTTP_FETCH` ERROR, `headers.error` com "não respondeu a tempo", `HEADERS_UNVERIFIED` MEDIUM e a nota "Resultado parcial" citando "Busca da página / headers". Vermelho conferido em duas cópias do Backend: módulo marcado como `OK` e erro dos headers descartado. Ficha 28 em `fichas-da-fila.md`. O contrato é `ERROR`, não `TIMEOUT`. Laterais: BUG-23 (corrigido em 2026-12-18, coberto pelo SCAN-17) e BUG-24 (aberto) |
| SCAN-03 | Motor | Varredura ativa: SQLi no Juice Shop, XSS refletido no stub de eco, com controle escapado | SQL injection e XSS detectados; nenhum XSS onde o valor volta escapado | RestAssured + WireMock | P0 | ✅ RestAssured (2026-11-25, `ScanAtivoJuiceShopTest`, três testes, qa-enterprise) — conexão (BUG-03) e SQLi (BUG-06) corrigidos no Backend. SQLi: `/rest/products/search?q=apple` → `url` = a pedida, `dbErrorLeakageSuspected` true, issue `DB_ERROR_LEAKAGE_SUSPECTED` HIGH. XSS: `eco-mock:8080/busca?q=apple` → `reflectedXssSuspected` true, issue `REFLECTED_XSS_SUSPECTED` HIGH. Controle: `eco-escapado-mock` → `xssProbePerformed` true, `reflectedXssSuspected` false e sem a issue. No Juice Shop o `q` não ecoa no servidor, e `false` ali está certo. Vermelho conferido: XSS apontado para o `eco-escapado-mock` (true esperado, false recebido) e controle apontado para o `eco-mock` (a issue aparece). Ficha 4 em `fichas-da-fila.md` |
| SCAN-04 | Motor | Alvo limpo com headers corretos | Nenhum falso positivo nesses módulos | RestAssured + WireMock | P1 | ✅ RestAssured (2026-12-16, `LaudoStubsTest`, qa-pro, pt-BR, stub `limpo-mock`): `httpStatus` 200, os seis headers `OK`, `security.txt` presente, `score.issues` exatamente `["SSL_INVALID"]` (do ambiente) e as listas de cookies, JWT e métodos vazias. Vermelho conferido em duas cópias do Backend que inventam um achado neste alvo. Ficha 26 em `fichas-da-fila.md`. |
| SCAN-05 | Motor | Alvo que só anuncia `X-Powered-By: PHP/8.3.36` (stub `php-banner-mock`): CVE de extensão em que o PHP é só plataforma | `detectedVersions.PHP` = `8.3.36` (controle); `cveFindings` sem o CVE-2013-2220; nenhuma issue `CVE_*` nem nota "CVE potencial" no score | RestAssured + WireMock | P1 | ✅ RestAssured (2026-11-27, `LaudoStubsTest`, qa-pro, pt-BR, NVD de verdade) — BUG-08 corrigido no Backend (2026-11-07, `bugs/BUG-08-cve-de-extensao-como-cve-do-php.md`). Antes da pré-condição, como asserção comum: 200, `url` e PHP `8.3.36`. Pré-condição (`assumeTrue`): `moduleStatus.CVE` OK e `cveFindings.cveId` com o `CVE-2007-3205`; sem ela, o teste sai pulado. Depois: sem o `CVE-2013-2220`, sem issue `CVE*` e sem nota com "CVE". Conferido: verde com scan novo (21 s); detector de versão quebrado (mapeamento temporário sem `X-Powered-By`) → vermelho no controle; `CVE-2013-2220` esperado → vermelho; id que não vem na pré-condição → pulado. Ficha 9 em `fichas-da-fila.md` |
| SCAN-06 | Motor | DKIM por provedor: domínio com SPF da Hostinger e seletores `hostingermail-a` (chave) + `-b`/`-c` revogados (`p=` vazio); domínio só com revogados; domínio com TXT curinga `v=spf1` | 1º: `dnsSecurityResult.dkimHintFound` true e `dkimSelector` `hostingermail-a`; 2º e 3º: `NOT_DETECTED` | RestAssured + DNS falso | P2 | ✅ RestAssured (2026-11-28, `DnsFalsoTest`, `@CsvSource` com três linhas, qa-pro, pt-BR) — BUG-09 corrigido no Backend (2026-11-09, `bugs/BUG-09-dkim-hostinger-e-chave-revogada.md`). `lookupFailed` false e `spfRecord` da Hostinger antes da tabela; `dkimHintFound` como `boolean` no parâmetro e `dkimSelector` exato. Vermelho conferido trocando as expectativas das linhas 1 e 2 (as duas falham no `dkimHintFound`). Na imagem `7b3236d` só as linhas 1 e 3 ficariam vermelhas: a lista não tinha os seletores da Hostinger. Aprovado na 1ª rodada |
| SCAN-07 | Motor | Risco de email spoofing pelo DNS falso: SPF `~all` + DMARC `p=quarantine`; quarantine com `pct=50`; `reject` com `pct=25`; SPF `+all` + `p=reject`; `p=none` | `dnsSecurityResult.emailSpoofingRisk`: LOW, MEDIUM, LOW, HIGH, MEDIUM; nota de spoofing em `score.notes` só nos MEDIUM/HIGH (-6, -12, -6) — os dois LOW sem nota nem issue `DNS_EMAIL_SPOOFING` | RestAssured + DNS falso | P1 | ✅ RestAssured (2026-11-26, `DnsFalsoTest`, `@CsvSource` com cinco linhas, qa-pro, pt-BR) — BUG-10 corrigido no Backend (2026-11-10, `bugs/BUG-10-spoofing-exigia-hardfail-e-ignorava-mais-all.md`). `lookupFailed` false antes do risco; nas linhas LOW, sem a issue `DNS_EMAIL_SPOOFING` e sem nota "DNS Security"; nas outras, a severidade da issue e a nota que começa com "DNS Security" e termina na penalidade (-6, -12, -6). Vermelho conferido invertendo linhas do CSV: `quarantine` como MEDIUM (o de antes do fix) → `Actual: LOW`; `dmarc-none` sem issue → a issue aparece; penalidade -10 no `quarantine-pct50` → falha (sem o `startsWith`, passava pelas notas de HSTS e CSP). Ficha 8 em `fichas-da-fila.md` |
| SCAN-08 | Motor | Alvo sem `Strict-Transport-Security` (stub `sem-hsts-mock`) | `HSTS_MISSING` em `score.issues` com `severity` MEDIUM; nota `HSTS ausente: -10` em `score.notes` | RestAssured + WireMock | P2 | ✅ RestAssured (2026-11-27, `LaudoStubsTest`, qa-pro, pt-BR) — BUG-11 corrigido no Backend (2026-11-11, `bugs/BUG-11-hsts-ausente-rotulado-high.md`). `headers.'Strict-Transport-Security'` = `MISSING`, `HSTS_MISSING` MEDIUM e a nota que começa com "HSTS ausente" e termina em `-10`. Vermelho conferido invertendo: severidade HIGH (o de antes do fix) → `Actual: MEDIUM`; nota terminando em `-5` → falha (a do X-Frame-Options não passa, porque o começo está amarrado); header `OK` → `Actual: MISSING`. Ficha 10 em `fichas-da-fila.md` |
| SCAN-09 | Motor | Alvo com cinco Set-Cookie (stub `cookies-mock`): sessão PHP sem HttpOnly, `XSRF-TOKEN` sem HttpOnly, `secure_pref` sem flag, `visitante` sem flag, `connect.sid` sem Secure | Em `cookieIssues`: `PHPSESSID` e `connect.sid` HIGH; `secure_pref` LOW com `secure:false`; `visitante` LOW; nenhum `XSRF-TOKEN`. Em `score.issues`, `INSECURE_COOKIES` com `severity` HIGH | RestAssured + WireMock | P1 | ✅ RestAssured (2026-11-26, `LaudoStubsTest`, qa-pro, pt-BR) — BUG-12 corrigido no Backend (2026-11-12, `bugs/BUG-12-cookies-atributo-por-substring.md`). `cookieIssues` com exatamente 4 itens, cada um procurado por `name`: `PHPSESSID` HIGH (`problems` com `COOKIE_SEM_HTTPONLY` e `COOKIE_SEM_SAMESITE`), `connect.sid` HIGH (`COOKIE_SEM_SECURE`), `secure_pref` LOW com `secure` false, `visitante` LOW; nenhum `XSRF-TOKEN`. `INSECURE_COOKIES` HIGH e nota "Cookies com flags de segurança ausentes: -10". Vermelho conferido com mapeamento temporário do WireMock que lista o `XSRF-TOKEN` junto dos outros (como antes do fix): o tamanho dá 5 em vez de 4; sem a linha do tamanho, a ausência pega o `XSRF-TOKEN`. Ficha 7 em `fichas-da-fila.md` |
| SCAN-10 | Pontuação | Alvo só com achados LOW de higiene (stub `pesos-mock`): versão no `Server`, sem Referrer-Policy, sem Permissions-Policy, `/admin/` no robots.txt respondendo 403, sem security.txt | Em `score.notes`: versão exposta e robots.txt `-2`; Referrer-Policy, Permissions-Policy e security.txt `-1`. Os cinco achados em `score.issues` com `severity` LOW | RestAssured + WireMock | P2 | ✅ RestAssured (2026-11-27, `LaudoStubsTest`, `@CsvSource` com cinco linhas, qa-pro, pt-BR) — BUG-14 corrigido no Backend (2026-11-13, `bugs/BUG-14-peso-low-igual-a-medium.md`). Cada linha: a issue do achado com `severity` LOW (id no closure por `withArgs`) e a nota amarrada pelo começo e pelo final (`: -2` ou `: -1`). Vermelho conferido: robots.txt e Referrer-Policy com `-5` (o de antes do fix) e id com erro de digitação (`Actual: null`). Três rodadas de revisão: o id do Referrer-Policy estava trocado pelo do Permissions-Policy, e a linha passava com qualquer issue LOW. Ficha 12 em `fichas-da-fila.md` |
| SCAN-11 | Motor | Alvo com `Strict-Transport-Security: max-age=0` (stub `textos-mock`), scan em pt-BR e em en | `headers["Strict-Transport-Security"]` = `WEAK (max-age=0 apaga o HSTS)` em pt-BR e `WEAK (max-age=0 deletes HSTS)` em en | RestAssured + WireMock | P2 | ✅ RestAssured (2026-11-27, `LaudoStubsTest`, `@CsvSource` com pt-BR e en, qa-pro) — BUG-15 corrigido no Backend (2026-11-14, `bugs/BUG-15-textos-do-laudo.md`). `Accept-Language` vem do parâmetro; `headers.'Strict-Transport-Security'` comparado inteiro nos dois idiomas, sem restart entre eles. Vermelho conferido: textos trocados entre as linhas → as duas falham; `Accept-Language` fixo em pt-BR → a linha `en` falha (como o backend antes do fix, ao contrário: lá era inglês nos dois). Ficha 11 em `fichas-da-fila.md` |
| SCAN-12 | Motor | Cache de scan: ativo na home e logo depois na busca do Juice Shop (qa-enterprise); passivo num endereço único por execução com o qa-enterprise e logo depois com o qa-pro; controle: o qa-pro repete o endereço | Busca com a `url` pedida e `dbErrorLeakageSuspected` true; `GET /history/juice-shop` do qa-pro com **1** item da `url` única, e ainda 1 depois do controle (acerto do cache) | RestAssured | P1 | ✅ RestAssured (2026-12-08, `CacheScanTest`, dois testes: Parte A endereço com o qa-enterprise, Parte B conta com o qa-pro) — BUG-17 corrigido no Backend (2026-11-18, `bugs/BUG-17-cache-de-scan-ignora-caminho.md`). Parte A: a busca volta com a `url` pedida e `dbErrorLeakageSuspected` true. Parte B: `U` único por execução, 1 item com `url` = `U` no histórico do qa-pro, e ainda 1 depois do controle. Vermelho conferido no Backend `256670f` (antes do fix): Parte A com a `url` da home, Parte B com 0 itens; com o cache vencido, o controle dá 2. Duas rodadas de revisão: na 1ª o passo 2 não afirmava a `url` |
| SCAN-13 | Motor | Alvo inexistente ou sem resposta: `http://nao-existe-qa.invalid` (qa-free, cota lida antes e depois); `http://wiremock:9` (resolve, nada escuta na porta); controle: alvo que responde 404 | 1º: **422**, `error` `TARGET_NOT_FOUND`, `host` = o domínio, `remainingScans` igual antes e depois; 2º: **422**, `error` `TARGET_UNREACHABLE`, `host` `wiremock`, `message` sem "null"; controle: 200 com `httpStatus` 404 | RestAssured | P1 | ✅ RestAssured (2026-12-08, `AlvoInexistenteTest`, qa-free na Parte A e qa-pro na Parte B e no controle, `Accept-Language: pt-BR`) — BUG-16 corrigido no Backend (2026-11-22, `bugs/BUG-16-host-sem-resposta-ganha-nota.md`). `.invalid` → 422 `TARGET_NOT_FOUND` com `host` e `message` contendo o domínio, e `remainingScans` igual antes e depois; `wiremock:9` → 422 `TARGET_UNREACHABLE`; controle `wiremock:8080/nao-existe-qa` → 200 com `httpStatus` 404. Vermelho conferido no 8099 e no Backend `92303a4` (200 em vez de 422); a cota (9 → 8) e a Parte B também têm vermelho próprio. Aprovado na 1ª rodada |
| SCAN-14 | Motor | Compliance (LGPD Art. 49) diz o mesmo que o card do cookie: `cookies-mock:8080/` (três cookies sem SameSite) e `cookies-mock:8080/so-csrf` (só um `XSRF-TOKEN` sem flags), qa-pro, pt-BR | Raiz: Art. 49 com o item "Cookies sem atributo SameSite" (e o de HttpOnly, controle). `/so-csrf`: Art. 49 com Secure e SameSite, **sem** HttpOnly; o `XSRF-TOKEN` com `problems` `["COOKIE_SEM_SECURE","COOKIE_SEM_SAMESITE"]` | RestAssured + WireMock | P2 | ✅ RestAssured (2026-12-10, `ConformidadeCookiesTest`, qa-pro com `Accept-Language: pt-BR`) — BUG-13 corrigido no Backend e no Frontend (2026-11-23, `bugs/BUG-13-compliance-samesite-nunca-dispara.md`). Art. 49 achado pelo `reference`: na A, SameSite e HttpOnly (controle); na B, Secure e SameSite e sem HttpOnly; `cookieIssues` da B com um item, `XSRF-TOKEN`, e os dois códigos. Vermelho conferido no Backend `260074a` (antes do fix): sem o item de SameSite, na A e na B sozinha. Três rodadas de revisão: `urk`, `Art.49` sem espaço e o travessão (hífen, depois sublinhado) |
| SCAN-15 | Motor | O painel "O que está em jogo" e o card do cookie dão a mesma resposta para "é sessão?": `cookies-mock:8080/nomes` (cinco cookies sem flag: `csrftoken`, `inside_banner`, `user_pref`, `_hjSession_1873402` e `laravel_session`), qa-pro, pt-BR | `impactIndicators` de `COOKIES`: um só, `laravel_session`. Card: `laravel_session` HIGH, `_hjSession_1873402` e os outros três LOW. `INSECURE_COOKIES` com título "1 cookie(s)…" | RestAssured + WireMock | P2 | ✅ RestAssured (2026-12-14, `CookieSessaoTest`, qa-pro com `Accept-Language: pt-BR`) — BUG-21 corrigido no Backend (2026-11-23, `bugs/BUG-21-impacto-chama-token-csrf-de-sessao.md`). Painel filtrado por `source` com `contains("laravel_session")`; cookies achados pelo `name`; título com `startsWith("1 cookie(s)")`. Vermelho conferido no Backend `0ee80e9` (antes do fix), três vermelhos independentes: painel `[csrftoken, inside_banner, user_pref]`, `_hjSession_1873402` HIGH e "2 cookie(s)". Aprovado na primeira rodada |
| SCAN-16 | Motor | Cookie de analytics com "token", "sess" ou "auth" no nome não é sessão: `cookies-mock:8080/analytics` (`AMP_TOKEN`, `s_sess` e `_pin_unauth`, sem flag), qa-pro, pt-BR | Controle: `cookieIssues` com os três, todos LOW. Sem `INSECURE_COOKIES` em `score.issues`; sem `COOKIES` em `impactIndicators` | RestAssured + WireMock | P2 | ✅ RestAssured (2026-12-14, `CookieAnalyticsTest`, qa-pro com `Accept-Language: pt-BR`) — BUG-22 corrigido no Backend (2026-11-23, `bugs/BUG-22-analytics-com-nome-de-sessao.md`). Controle primeiro (os três cookies LOW, achados pelo `name`), depois `score.issues.id` sem `INSECURE_COOKIES` e `impactIndicators.source` sem `COOKIES`. Vermelho conferido no Backend `c4711db` (antes do fix), três vermelhos independentes: `AMP_TOKEN` HIGH, `INSECURE_COOKIES` presente e painel `[COOKIES, COOKIES, COOKIES]`. Sem o stub, o controle falha (`Actual: null`); sem o controle, as ausências passariam. Aprovado na primeira rodada |
| SCAN-17 | Motor | Arquivo do alvo que demora mais que o limite da sonda: `arquivo-lento-mock` (página rápida; `security.txt` em 8 s e `robots.txt` em 12 s), qa-pro, pt-BR | `moduleStatus.SECURITY_TXT` e `.ROBOTS` ERROR, `securityTxtPresent` e `robotsTxtPresent` null, sem `SECURITY_TXT_MISSING`, os dois nomes no aviso de resultado parcial | RestAssured + WireMock | P2 | ✅ RestAssured (2026-12-18, `LaudoStubsTest`, qa-pro, pt-BR, um scan de ~10 s) — BUG-23 corrigido no Backend (2026-12-18, `bugs/BUG-23-sonda-lenta-lida-como-ausente.md`). Controle primeiro (`httpStatus` 200 e `HTTP_FETCH` OK), depois os dois módulos `ERROR`, os dois campos presentes (`hasKey`) e `null`, `score.issues.id` com `SSL_INVALID` e sem `SECURITY_TXT_MISSING`, e os dois nomes na mesma nota "Resultado parcial". Vermelho conferido em quatro Backends: o de antes do fix e três cópias alteradas, cada um num passo diferente. Dez inversões, dez vermelhos. Aprovado na primeira rodada. Ficha 34 em `fichas-da-fila.md` |
| SCAN-18 | Motor | Módulo de segurança sem resposta a tempo: documentação de API exposta em `/v3/api-docs`, lenta no `docs-lento-mock` (8 s) e rápida no `docs-rapido-mock`, qa-pro, pt-BR | Lento: `moduleStatus.API_DOCS` ERROR, `apiDocsExposure` vazia e "Documentação de API" no aviso de resultado parcial. Rápido (controle): `API_DOCS` OK, um achado `/v3/api-docs` e o nome fora do aviso | Postman/Newman + WireMock | P2 | ✅ Postman (2026-12-21, pasta `SCAN-18 - Documentação de API sem resposta`, qa-pro, pt-BR). Os dois textos procurados na mesma nota, e o controle com "API docs expostos" antes da ausência. Vermelho conferido no Backend `643b112` (antes do fix): `API_DOCS` OK e o módulo fora do aviso. 17 respostas alteradas, 17 vermelhos. Aprovado na primeira rodada. BUG-25 corrigido no Backend (2026-12-18, `bugs/BUG-25-outras-sondas-sem-resposta-saem-ok.md`). Ficha 35 em `fichas-da-fila.md` |
| SCAN-19 | Motor | Arquivo sensível exposto: `/.env` no `furado-mock`, scan ativo, qa-enterprise, pt-BR; controle com o `spa-mock`, que responde 200 com a mesma página HTML em qualquer caminho | `sensitiveFiles` com um item, `/.env` CRITICAL, e `SENSITIVE_FILE_EXPOSED` em `score.issues`. Controle: lista vazia com o módulo `OK` | Postman | P1 | ✅ Postman (2026-12-23, pasta `SCAN-19 - Arquivo sensível exposto`, qa-enterprise, pt-BR). Lista com um item só, e o controle afirmado direto em `sensitiveFiles`, com `SSL_INVALID` antes da ausência. Vermelho conferido numa imagem quebrada de propósito (`env-backend-scan19red`, sem `/.env` na lista e sem a defesa contra página HTML): passos 2 e 3 dos dois requests. 28 respostas alteradas, 28 vermelhos. Aprovado na segunda rodada (request 2 fora da pasta e lista sem tamanho afirmado). Alvos no WireMock (`furado.json`, `spa.json`). Ficha 40 em `fichas-da-fila.md` |
| SCAN-20 | Motor | Path traversal em parâmetro da URL: `furado-mock` com `?file=a&url=b`, scan ativo, qa-enterprise, pt-BR; controle com o `spa-mock` e os mesmos parâmetros | `pathTraversal` com um item (`file`, `/etc/passwd`, CRITICAL, evidência com o conteúdo do arquivo) e `PATH_TRAVERSAL` em `score.issues`. Controle: lista vazia com o módulo `OK`. Nos dois, o campo `url` da resposta com os dois parâmetros | Postman | P1 | ✅ Postman (2026-12-23, pasta `SCAN-20 - Path traversal`, qa-enterprise, pt-BR). Lista com um item só, evidência com `root:x:0:0`, e o campo `url` afirmado nos dois requests: sem ele o controle passaria com um parâmetro que o módulo não testa. Vermelho conferido numa imagem quebrada de propósito (`env-backend-scan20red`, acusa página HTML e não reconhece o arquivo): passos 2 e 3 dos dois requests. 30 respostas alteradas, 30 vermelhos. Aprovado na segunda rodada (request 1 sem `listen`, então sem asserção rodando, e lista sem tamanho afirmado). Ficha 41 em `fichas-da-fila.md` |
| SCAN-21 | Motor | SSRF em parâmetro da URL: `furado-mock` com `?file=a&url=b`, scan ativo, qa-enterprise, pt-BR; controle com o `spa-mock` e os mesmos parâmetros | `ssrfFindings` com um item (`url`, `AWS_METADATA`, CRITICAL, evidência com o conteúdo dos metadados) e `SSRF` em `score.issues`. Controle: lista vazia com o módulo `OK`. Nos dois, o campo `url` da resposta com os dois parâmetros | Postman | P1 | ✅ Postman (2026-12-24, pasta `SCAN-21 - SSRF`, qa-enterprise, pt-BR). Lista com um item só, evidência com `security-credentials`, e o campo `url` afirmado nos dois requests: sem ele o controle passaria com um parâmetro que o módulo não testa. Vermelho conferido numa imagem quebrada de propósito (`env-backend-scan21red`, acusa página HTML e não reconhece os metadados): passos 2 e 3 dos dois requests. 28 respostas alteradas, 28 vermelhos. Aprovado na segunda rodada (lista sem tamanho afirmado). Ficha 42 em `fichas-da-fila.md` |
| SCAN-22 | Motor | CORS aberto a qualquer origem: `furado-mock`, que devolve a origem do pedido com credenciais, scan ativo, qa-enterprise, pt-BR; controles com o `spa-mock` (nenhum header de CORS) e o Juice Shop (`*` sem credenciais) | `corsResult` com `reflectsOrigin`, `credentialsAllowed` e `nullOriginAccepted` `true`, e um só achado `CORS_` em `score.issues`: `CORS_REFLECTION_WITH_CREDENTIALS`, CRITICAL. Controles: `tested` `true`, `reflectsOrigin` `false` e nenhum achado `CORS_` | Postman | P1 | ✅ 2026-12-26, pasta "SCAN-22 - CORS" na `collection.json`. Aprovado na terceira rodada (scan passivo e campo errado; depois, dois valores trocados). Ficha 43 em `fichas-da-fila.md` |
| SCAN-23 | Motor | Redirecionamento aberto: `furado-mock`, que em `?redirect=` manda para qualquer endereço, scan ativo, qa-enterprise, pt-BR; controle com o `spa-mock`, que em `?next=` manda para o próprio login e guarda o endereço num parâmetro | `openRedirectFindings` com um item (`redirect`, HIGH, `redirectedTo` começando no endereço de fora) e um `OPEN_REDIRECT` HIGH em `score.issues`. Controle: lista vazia com o módulo `OK` e nenhum `OPEN_REDIRECT` | Postman | P1 | ✅ 2026-12-26, pasta "SCAN-23 - Open redirect" na `collection.json`. Aprovado na primeira rodada. Ficha 44 em `fichas-da-fila.md` |
| SCAN-24 | Motor | Host Header Injection: `furado-mock`, que redireciona para o host do `X-Forwarded-Host`, scan passivo, qa-enterprise, pt-BR; controle com o `spa-mock`, que só repete o host no `canonical` | `hostHeaderFindings` com um item (`X-Forwarded-Host`, `LOCATION`, HIGH) e um `HOST_HEADER` HIGH em `score.issues`. Controle: um item `BODY`, LOW, e nenhum `HOST_HEADER` na nota | Postman | P1 | ✅ 2026-12-28, pasta "SCAN-24 - Host header" na `collection.json`. Aprovado na primeira rodada. Ficha 45 em `fichas-da-fila.md` |
| SCAN-25 | Motor | Documentação de API aberta e métodos HTTP perigosos: `furado-mock`, com `/v3/api-docs` e `PUT`, `DELETE` e `TRACE` aceitos, scan passivo, qa-enterprise, pt-BR; controle com o `spa-mock`, que responde 200 para qualquer caminho e qualquer método | `apiDocsExposure` com um item (`/v3/api-docs`, HIGH), `dangerousHttpMethods` com os três, e na nota um `API_DOCS_OPENAPI_JSON` MEDIUM e três `DANGEROUS_HTTP_METHOD`. Controle: as duas listas vazias, com os módulos `OK`, e nenhum dos dois na nota | Postman | P1 | ✅ 2026-12-28, pasta "SCAN-25 - Documentação de API e métodos HTTP" na `collection.json`. Aprovado na segunda rodada (nome do método aceito em três campos; na nota, só um tipo de documentação contado). Ficha 46 em `fichas-da-fila.md` |
| SCAN-26 | Motor | Endereço repetido na página não é SSRF (BUG-38): `spa-mock` em `/login?url=b`, que repete o endereço recebido no `canonical` e num campo escondido, scan ativo, qa-enterprise, pt-BR; o par é o `furado-mock` em `/proxy?url=b`, que traz a recusa do servidor de metadados do Google | `/login`: `ssrfFindings` vazia com o módulo `OK` e nenhum `SSRF` na nota. `/proxy`: um item (`url`, `GCP_METADATA`, CRITICAL) e um `SSRF` CRITICAL na nota | Postman | P1 | ✅ 2026-12-28, pasta "SCAN-26 - Endereço repetido não é SSRF" na `collection.json`. Aprovado na primeira rodada. Ficha 47 em `fichas-da-fila.md` |
| SCAN-27 | Motor | Endereço interno no redirecionamento (BUG-39): `spa-mock` em `/ir?url=b`, que manda o visitante para a URL recebida, scan ativo, qa-enterprise, pt-BR; o par é o `/buscar?url=b`, em que o serviço interno responde com o `/login` dele | `/ir`: `openRedirectFindings` com um item (`url`, HIGH, testado em `/ir`), `ssrfFindings` vazia, e na nota um `OPEN_REDIRECT` HIGH e nenhum `SSRF`. `/buscar`: o contrário, com um `INTERNAL_REDIRECT` CRITICAL. Os dois módulos `OK` | Postman | P1 | ✅ 2026-12-28, pasta "SCAN-27 - Endereço no redirecionamento não é SSRF" na `collection.json`. Aprovado na primeira rodada. Ficha 48 em `fichas-da-fila.md` |
| SCORE-01 | Pontuação | Scan com achado crítico e o resto limpo | `riskLevel` não fica abaixo de HIGH com achado CRITICAL, mesmo com nota na faixa MEDIUM (piso de risco) | RestAssured | P0 | ✅ RestAssured (2026-12-16, `LaudoStubsTest`, qa-pro, pt-BR): no `critico-mock`, `JWT_CRITICAL` CRITICAL, nota ≥ 45 (hoje 50) e `score.riskLevel` HIGH; no `limpo-mock` (controle, 65), MEDIUM. Vermelho conferido em três cópias do Backend: sem o piso, com o piso para qualquer HIGH e com a nota abaixo de 45. Ficha 27 em `fichas-da-fila.md`. Escopo corrigido em 2026-11-26: o piso mexe no nível, não na nota |
| SCORE-02 | Pontuação | Achado crítico de scan ativo (path traversal) entra na lista e sobe o risco: `traversal-mock` com e sem `?file=a`, `active=true`, qa-enterprise, pt-BR | Com `?file=a`: `PATH_TRAVERSAL` CRITICAL em `score.issues`, nota ≥ 45 e `score.riskLevel` HIGH. Sem (controle): lista sem `PATH_TRAVERSAL` e MEDIUM | Postman/Newman + WireMock | P1 | ✅ Postman (2026-12-21, pasta `SCORE-02 - Achado crítico sobe o risco`, qa-enterprise, pt-BR). O achado é procurado na lista pelo `id`, item por item, e o controle confere o `SSL_INVALID` antes da ausência. Vermelho conferido no Backend `69ab96f` (antes do fix): a falha achada, fora da lista, nota 49 e MEDIUM. 26 respostas alteradas, 26 vermelhos. Aprovado na primeira rodada. BUG-27 corrigido no Backend (2026-12-20, `bugs/BUG-27-achado-critico-fora-da-lista-de-achados.md`). Ficha 36 em `fichas-da-fila.md` |

## Relatório e interface

| ID | Área | Cenário | Resultado esperado | Ferramenta | Prioridade | Status |
|---|---|---|---|---|---|---|
| REP-01 | Relatório | Download do PDF por usuário Pro | `application/pdf` válido, contém os achados do scan (checar com PDFBox) | RestAssured | P1 | ✅ Passou — RestAssured (2026-10-26; qa-enterprise → `GET /scan/report/pdf` → 200 `application/pdf`, magic `%PDF`, PDFBox confirma alvo + achados. Ator é enterprise, não qa-pro: PRO pessoal é verified-only e não tem domínio verificado. PDFBox 2.0.31 no pom) |
| REP-02 | Relatório | Achado conhecido no resultado do scan → mapeado para a norma | Mapeamento LGPD/ISO 27001 presente no `compliance` do `GET /scan` (NÃO no PDF — verificado 2026-10-26, o laudo exportável não traz o mapeamento) | RestAssured | P2 | ✅ Passou — RestAssured (2026-10-26; `GET /scan` → `compliance.lgpdItems`/`isoItems` presentes, achado conhecido mapeado: Art. 46 FAIL + A.8.24 FAIL). Escopo corrigido (estava "no PDF"; o mapeamento é na API) |
| REP-03 | Relatório | Dois downloads do laudo em PDF ao mesmo tempo, cinco vezes, qa-enterprise, `limpo-mock`; controle com um download sozinho | Os dez com 200 e `application/pdf`; o controle também | RestAssured | P1 | ✅ RestAssured (2026-12-22, `RelatorioPdfTest`, qa-enterprise, 2 testes), aprovado na primeira rodada. Vermelho conferido no Backend `bcc4d36` (antes do fix): 500 em 25 de 25 repetições, e o controle verde. No corrigido, 25 de 25 verdes. 24 respostas alteradas, 24 vermelhos. BUG-36 corrigido no Backend (2026-12-21, `bugs/BUG-36-pdfs-simultaneos-falham-ou-se-misturam.md`). Ficha 39 em `fichas-da-fila.md` |
| REP-04 | Relatório | PDF de laudo com achado de Host Header (`furado-mock`, passivo) e com achado de Path Traversal (`traversal-mock/?file=a`, ativo), qa-enterprise; controle com o `limpo-mock` (BUG-44) | 200 e `application/pdf` nos três. O texto traz a seção do achado, com o título e a linha dele; no controle, nenhuma das duas | RestAssured | P1 | ✅ 2026-12-29, em `RelatorioPdfTest`, 3 testes. Ficha 49 em `fichas-da-fila.md` |
| UI-01 | Interface | Login completo com 2FA | Chega ao dashboard | Cypress | P1 | ✅ Cypress (2026-10-21; login + TOTP via cy.task → dashboard). Selenium fora do escopo por decisão do dono (2026-12-17, ver nota). |
| UI-02 | Interface | Iniciar scan, acompanhar e ver no histórico | Resultado e nota exibidos | Cypress | P1 | ✅ Cypress (2026-12-17, corrigido pelo dono em três rodadas; ver nota): espera o Scanner, confere o alvo enviado (`wiremock:8080/health`) e a hora do "Último scan" no card do host exato. Antes era verde falso (revisão 2026-11-15). Selenium fora do escopo (decisão do dono, 2026-12-17) |
| UI-03 | Interface | Criar, editar e remover agendamento recorrente | Alterações persistem após recarregar | Cypress | P2 | ✅ Passou — Cypress (2026-10-23; criar → pausar → persistir no reload → remover; host único idempotente) |
| UI-04 | Interface | Scan passivo de `quarantine-pct50.dns-mock.test` (DMARC `p=quarantine; pct=50` no DNS falso) e abrir o módulo Reconnaissance | Card DMARC mostra `p=quarantine; pct=50` — a política do registro, não o nível | Cypress | P2 | ✅ Cypress (2026-11-28, `ui-04-dmarc.cy.js`, qa-pro com token forjado) — BUG-15 corrigido no Frontend (2026-11-14, `bugs/BUG-15-textos-do-laudo.md`). Espera o Scanner (botão PDF) antes do campo, `.clear()`, `url` da requisição decodificado e comparado inteiro, e o valor do card (`.next()` do título "DMARC") com `have.text`. Vermelho conferido: `pct=100` no card e o campo sem `.clear()`. Três rodadas de revisão: login com chave e e-mail errados, clique em "Scanner", corrida Home → Scanner no `.type()`, `.contains()` por pedaço e `have.text` sobre título e valor juntos |

## Pagamento (checkout transparente — Pix + cartão)

Confirmado ao vivo em produção em 2026-09-30, com dinheiro real — ver
`Backend/HANDOFF.md` seção 2 para o histórico completo (webhook mal configurado no
painel do MP, CSP em 3 rodadas, `getSubscription` com bug de seleção, CPF virou
opcional no cartão). Os casos abaixo continuam válidos para automatizar contra o
ambiente de teste local (nunca contra produção — Regra 1).

| ID | Área | Cenário | Resultado esperado | Ferramenta | Prioridade | Status |
|---|---|---|---|---|---|---|
| PAY-01 | Pagamento | Checkout cartão com token válido (sandbox, cartão de teste aprovado) | 200, status AUTHORIZED, plano liberado na hora | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-16; MP mockado no WireMock, conta dedicada qa-pay-card) |
| PAY-02 | Pagamento | Checkout cartão com token de cartão de teste recusado | 502, plano continua FREE | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-16; stub rejeita card-recusado, conta qa-free) |
| PAY-03 | Pagamento | Checkout cartão sem cardTokenId | 400 | Postman, RestAssured | P1 | ✅ Passou — Postman (2026-10-06) e RestAssured (2026-12-15, `PagamentoValidacaoTest`, qa-pro): 400, `400 BAD_REQUEST` e `message` com `cardTokenId ausente`. Vermelho conferido num mutante do Backend sem a checagem: 409 em vez de 400. Ficha 24 em `fichas-da-fila.md`. |
| PAY-04 | Pagamento | Checkout Pix com CPF válido | 200, QR code presente, plano continua FREE até confirmação | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-16; mock Pix com id único por chamada, conta qa-pay-pix) |
| PAY-05 | Pagamento | Checkout Pix com CPF de tamanho inválido | 400 | Postman, RestAssured | P1 | ✅ Passou — Postman (2026-10-06, só o CPF curto) e RestAssured (2026-12-16, `PagamentoValidacaoTest`, qa-pro, `123` e `123456789012`): 400, `400 BAD_REQUEST` e `message` com `informe os 11 dígitos`. Vermelho conferido em três cópias do Backend com as checagens de CPF alteradas. Ficha 25 em `fichas-da-fila.md`. |
| PAY-06 | Pagamento | Webhook `payment` approved libera o plano e seta currentPeriodEnd | Plano liberado, período ~30 dias | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-18; checkout Pix → webhook HMAC válido → PRO/AUTHORIZED) |
| PAY-07 | Pagamento | Webhook `payment` rejected não derruba assinatura Pix já ativa | Status/plano inalterados | RestAssured | P1 | ✅ Passou — RestAssured (2026-10-21; webhook rejected no-op, continua AUTHORIZED) |
| PAY-08 | Pagamento | Webhook sem x-signature válido | 401, plano não muda | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-16; 401 "invalid signature", corpo texto puro) |
| PAY-09 | Pagamento | > 5 tentativas de checkout/minuto pelo mesmo usuário | 429 | RestAssured | P1 | ✅ Passou — RestAssured (2026-10-21; laço até 429, conta dedicada qa-pay-09) |
| PAY-10 | Pagamento | Job de expiração: assinatura Pix com currentPeriodEnd vencido | Conta rebaixada para FREE | RestAssured (gatilho de teste `/admin/test/expire-pix`, só no profile qa-docker) | P1 | ✅ Passou — RestAssured (2026-10-21; job expira a Pix e rebaixa a conta para FREE) |
| PAY-11 | Interface | Fluxo completo Pix na tela: QR aparece, copia-e-cola funciona, polling detecta confirmação | Tela mostra "plano ativo" sem reload manual | Cypress | P1 | ✅ Passou — Cypress (2026-10-26; conta dedicada qa-pay-11 + resetFree, webhook simulado via signMpWebhook, sucesso = card Pro vira "Cancelar assinatura"; idempotente no re-run) |
| PAY-12 | Interface | Fluxo completo cartão na tela: Secure Fields do MP carregam, submit gera token, checkout confirma | Tela mostra "plano ativo" | Cypress / Manual | P1 | ⚠️ Coberto por API (PAY-01/02/14) + verificação manual — E2E no Cypress inviável (Secure Fields em iframe cross-origin + tokenização no MP real); decisão 2026-10-26 (ver nota) |
| PAY-13 | Pagamento | Checkout Pix com CPF de 11 dígitos mas dígito verificador inválido | 400 (`CpfUtil` rejeita desde 2026-09-29) | RestAssured | P1 | ✅ Passou — RestAssured (2026-10-16; "dígito verificador não confere") |
| PAY-14 | Pagamento | Checkout cartão sem CPF nenhum (cliente estrangeiro) | 200/token gerado — CPF é opcional desde 2026-09-30, backend nunca recebeu CPF nesse fluxo | RestAssured, Cypress | P1 | ⚠️ Coberto por API + verificação manual — RestAssured ✅ (2026-10-16, conta qa-pay-nocpf). Na tela, Cypress inviável pelo mesmo motivo do PAY-12 (Secure Fields em iframe cross-origin + tokenização no MP real); decisão do dono em 2026-12-17 (ver nota). |
| PAY-15 | Pagamento | `GET /billing/subscription` com um Pix AUTHORIZED mais antigo e um Pix PENDING mais novo na mesma conta | Devolve o AUTHORIZED, não o mais recente por data — regressão do bug corrigido em 2026-09-30 (`currentSubscription()`) | RestAssured | P0 | ✅ Passou — RestAssured (2026-10-20; cenário semeado, GET devolve AUTHORIZED) |

## Notas de status (2026-09-30)

- Cartão: autorização de verdade (não só rejeição) ainda não testada — falta
  credencial `TEST-` de sandbox ou um cartão real. PAY-01 permanece não confirmado
  de ponta a ponta; PAY-02 confirmado (cartão de teste público do MP rejeitado em
  produção, como esperado).
- Pix: PAY-04 e PAY-06 confirmados de ponta a ponta em produção, com pagamento
  real. A configuração do webhook no painel do MP (URL, evento "Pagamentos"
  subscrito, secret correto) precisa ser replicada no ambiente de teste/sandbox
  quando a Fase 1 (Docker) for montada — não é algo que o código resolve sozinho.
- PAY-13, PAY-14 e PAY-15 são casos novos, criados a partir de bugs reais
  encontrados e corrigidos nesta sessão — bons candidatos a "bug real encontrado
  no CyberAudit" para o marco do CV (ver `plano-de-teste.md`).
- **SCAN-01, possível bug real encontrado montando a Fase 1 (2026-09-30).**
  Rodei `GET /scan?url=http://juice-shop:3000&active=true` de verdade contra o
  ambiente Docker (login + 2FA reais, `PLATFORM_STAFF_EMAILS` pra pular a posse
  de domínio). O scan completou (200), mas com `httpStatus:0`,
  `sslInfo.message:"Erro ao verificar certificado: Unsupported or unrecognized
  SSL message"` e `headers.error:"HTTP/1.1 header parser received no bytes"` —
  parece que o scanner tenta HTTPS no host:porta independente do esquema da URL
  de entrada, e quando isso falha contra um alvo HTTP puro numa porta
  não-padrão (como o Juice Shop, 3000), os módulos de headers/TLS erram em
  cascata em vez de cair pro HTTP puro. Também demorou ~2min por causa de
  `CrtShService` tentando consultar `crt.sh`/`certspotter` de verdade pra um
  hostname que não existe na internet (timeout real, não bug — mas vale
  considerar mockar isso via WireMock nesse ambiente). Não investiguei a causa
  raiz nem mexi no código do motor de scan — é exatamente o tipo de achado que
  SCAN-01 deveria registrar como bug, não ajustar o teste pra esperar isso.

## 2026-10-01 — Fase 2 (Postman) iniciada

AUTH-01 escrito e rodando verde via Newman (`newman run collection.json -e
environment.local.json`): 1 request, 3 assertions, 0 falhas. Primeiro caso real
da Fase 2, autoria do usuário.

## 2026-10-03 — Fase 3 (RestAssured) iniciada

Projeto Maven em `api-restassured/` montado (`pom.xml`, `TestConfig` como classe-base
com `@BeforeAll` que fixa o `baseURI`, `config.properties`). `AuthTest` com 3 testes
verdes contra o ambiente Docker: AUTH-01 (login válido → 200 + `requires2fa: true`) e
AUTH-02 (senha errada e usuário inexistente → 401, ambos com `{"error":"Autenticação
necessária."}`). O login válido funciona também como controle do AUTH-02: um path
inexistente devolve o mesmo 401 com o mesmo corpo, então só o 200 no path certo prova
que o 401 é de credencial rejeitada. Autoria do usuário.

## 2026-10-05 — AUTH-03 (RestAssured) verde

`AuthTokenTest` (classe nova, `extends TestConfig`) cobre o AUTH-03 com 6 testes
verdes contra o ambiente Docker, batendo em `GET /history/recent` (rota
`authenticated()`): token válido forjado → 200 (controle positivo), e expirado,
assinatura adulterada, `alg:none`, assinado com outro segredo e sem token → 401 com
`{"error":"Autenticação necessária."}`. Os tokens são forjados em Java com o jjwt
0.12.6 (mesma lib do Backend) usando o `jwt.secret` do ambiente de teste — fluxo que
dispensa o 2FA. O controle positivo é obrigatório: um 401 de path/rota errada é
idêntico, então só o 200 no mesmo path prova que os 401 são recusa real do token.
Autoria do usuário. (Pendente de registro à parte: no SSRF-03, a forma hex
`0x7f000001` não é normalizada pelo guard e passa — candidato a bug, ver conversa.)

## 2026-10-05 — RATE-01 adiado (decisão B registrada)

Contrato verificado: o rate limit "por usuário/IP" é o `RateLimitService` em
`ScanController.checkRateLimit`. **OWNER é isento** (`allow()` retorna true direto) e
os 3 usuários do seed são OWNER, então nenhum deles dispara o limite. Como guest são
5 req/min por IP (429 `{"error":"429 TOO_MANY_REQUESTS","message":"Muitas requisições.
Limite de 5 requests/min para visitantes."}`), mas esse limite **colide com o diário
de guest** (`GuestRateLimitService` = 5 scans/dia por IP, persistido no Postgres):
os 5 requests que esvaziam o balde de 1 min também esgotam os 5/dia, então o 7º
request pós-janela vira `DAILY_LIMIT_REACHED`, nunca 200 — a parte "volta a 200" fica
inobservável como guest.

**Decisão (dono, 2026-10-05): opção B.** Semear um usuário NÃO-OWNER (ex.
`FREE_EMPLOYEE` na conta enterprise, que tem scan diário ilimitado → sem colisão),
RPM 60; o 61º request → 429 e, com o refill ~1 token/seg, o próximo ~1-2s depois →
200 (testa os dois lados). Exige alteração no `seed.sql` (infra) + ~61 requests no
teste. **Retomar depois** — foco atual é Postman, RestAssured e iniciar o Cypress.

**Superado em 2026-11-23 (BUG-20).** A isenção do OWNER era bug: todo cadastro é OWNER.
Com o fix, o limite segue o plano (FREE 5/min), e o qa-free mostra o 429 no
`verify-check`, que não tem cota diária. A decisão B (semear membro de equipe) não é mais
necessária.

## 2026-10-05 — AUTH-05 vira bug (API key quebrada)

Ao verificar o contrato do AUTH-05 (chave revogada → 401), descobri que a API key
NÃO autentica de jeito nenhum: toda chamada com `X-Api-Key`, inclusive chave válida
recém-criada no próprio `/api-keys/ci`, dá 401 por `LazyInitializationException` em
`ApiKeyAuthFilter:54` (`user.getAuthorities()` sobre o proxy lazy de `createdBy`, fora
da sessão). Registrado em `bugs/BUG-01-apikey-auth-lazyinit.md` (Backend `8d32e2a`).
Impacto no caso: AUTH-05 não pode virar verde enquanto o bug existe — a chave válida
também dá 401, então não há controle positivo e "revogada → 401" passaria pelo motivo
errado. Caso marcado 🐛; automação (RestAssured/Postman) só depois do fix no Backend.

## 2026-10-06 — DOM-01 no Postman verde

DOM-01 fechado nas duas ferramentas. Postman: 3 requests / 8 asserts verdes via
Newman — AUTH-01 (200) + DOM-01 scan ativo em domínio não verificado (403,
`error=ACCOUNT_DOMAIN_NOT_VERIFIED`, `host=juice-shop:3000`) + controle sem token
(401, `error="401 UNAUTHORIZED"`). O token de sessão do qa-pro vem de um pre-request
nível collection que forja JWT HS256 com CryptoJS e o `jwtSecret` do ambiente
(dispensa 2FA) — infra do Claude; os `pm.test` são autoria do dono. RestAssured já
estava verde (ActiveScanDomainTest, 2026-10-05).

## 2026-10-08 — AUTHZ-01 (RestAssured) verde

`ScanHistoryAuthzTest` (extends TestConfig), 4 testes verdes contra o ambiente Docker.
`@BeforeAll` forja o token do enterprise (B), cria um scan passivo (`GET
/scan?url=http://wiremock:8080/health&active=false` → 200, ~persiste um ScanRecord) e
lê o `id` em `/history/recent`. Testes: controle (B lê o próprio id → 200 com corpo),
AUTHZ-01 cross-account (A=qa-pro lê o id do B → 404 corpo vazio), id inexistente (404
vazio) e sem token (401). Cross-account e id-inexistente são indistinguíveis (404
vazio, "não confirma existência") — por isso o controle 200 do dono é obrigatório pra
provar que o 404 do A é dado escondido, não id inválido. Forja via jjwt com o
`jwt.secret` do ambiente (dispensa 2FA). Autoria do dono.

## 2026-10-11 — SSRF-03: bug na forma hex (BUG-02)

Verificação do SSRF-03: decimal (`2130706433`) e curta (`127.1`) → 403 DOMAIN_BLOCKED;
hex (`0x7f000001`) → **200** (não bloqueado, `httpStatus:0`). O guard usa
`InetAddress.getAllByName`, que converte decimal/curta pra 127.0.0.1 mas não parseia o
hex → vira hostname que não resolve → o scan segue. Não é exploração (não alcança o
loopback), mas é gap de normalização. Registrado em `bugs/BUG-02-ssrf-hex-nao-normalizado.md`
(Backend `8d32e2a`). O teste do SSRF-03 cobre decimal/curto (403) e documenta a forma
hex como known-issue (ver abaixo) até o fix.

## 2026-10-12 — Bloco anti-SSRF (01–06) fechado

SSRF-01/02/04 (loopback, privados, hostname→IP privado) e SSRF-06 (allowlist inerte
na 8099) → 403 DOMAIN_BLOCKED. SSRF-03: decimal/curto → 403; forma hex `0x7f000001`
não normalizada (BUG-02), coberta por teste `@Disabled`. SSRF-05: redirect 302 para
`169.254.169.254` NÃO é seguido — scan volta 200, `finalUrl` fica na URL de entrada e
o módulo `headers` marca `error` com "Scan bloqueado... endereço interno/privado". Pra
isolar o cache de scan (por host, 2 min) do AUTHZ-01, o SSRF-05 usa o alias de rede
`redirect-mock` (mesmo WireMock, host distinto de "wiremock"); rodados juntos, zero
colisão. Classes: `SsrfGuardTest` (01-04, 06) e `SsrfRedirectTest` (05). Autoria do dono.

## 2026-10-15 — SCAN-01 reproduzido (BUG-03), SCAN-03 bloqueado

Verificação do SCAN-03: scan ATIVO de `http://juice-shop:3000/rest/products/search?q=apple`
(qa-enterprise, staff) → 200 em ~121s, mas `httpStatus:0`, `error:"...HTTP/1.1 header
parser received no bytes"`, `openPorts:[]`. Gating correto (`inputSurfaceDetected:true`,
`xssProbePerformed:true`), porém `reflectedXssSuspected:false` e `dbErrorLeakageSuspected:false`
— o scanner não conecta no alvo HTTP puro em porta não-padrão, então os probes não têm
resposta pra analisar. Isso reproduz o SCAN-01 (antes "suspeito") e o registra como
BUG-03 (`bugs/BUG-03-scan-http-porta-nao-padrao.md`, Backend 8d32e2a). SCAN-03 fica 🐛
bloqueado: teste `@Disabled` guardando a expectativa correta (XSS+SQLi detectados) até o
fix do motor. Mesmo bug afeta alvos HTTP locais (juice-shop:3000, wiremock:8080) — atenção
em SCAN-02/04 e SCORE-01.

## 2026-10-16 — PAY-01 verde (mock do Mercado Pago)

Primeiro caso de pagamento com o MP mockado. Patch no Backend tornou a URL base do MP
configurável (`mp.base-url`, default produção); no ambiente de teste `MP_BASE_URL` aponta
pro WireMock, `MP_ACCESS_TOKEN` é dummy (só pra `isConfigured()`), e stubs em
`env/wiremock/mappings/mp-*.json` simulam preapproval (aprovado/recusado) e payment Pix.
PAY-01: `POST /billing/checkout/card {cardTokenId:"card-ok"}` → 200, plano PRO, status
AUTHORIZED. Checkout MUTA estado (upgrade persiste), então cada teste de upgrade usa uma
conta FREE dedicada (`qa-pay-*` no seed); re-rodar no mesmo ambiente exige reset
(`down -v` ou UPDATE do plano) — em CI o ambiente é novo a cada run. `card-recusado` é o
token que o stub rejeita (PAY-02). Autoria do dono.

## 2026-10-21 — Módulo de pagamento (PAY-*) fechado no RestAssured

PAY-01/02/04/06/07/08/09/10/13/14/15 verdes no RestAssured + PAY-03/05 no Postman.
Os únicos PAY restantes são PAY-11/PAY-12, que são de UI (Cypress). Infra-chave do
módulo: Mercado Pago mockado no WireMock (patch `mp.base-url` configurável no Backend),
contas FREE dedicadas por caso que muta estado + `TestConfig.resetarContaParaFree`
(idempotência via `@BeforeEach`), cenários complexos semeados (PAY-15 AUTHORIZED+PENDING,
PAY-07 AUTHORIZED, PAY-10 Pix vencida via `prepararPixVencida`), e um gatilho de teste
`/admin/test/expire-pix` gated por `@Profile("qa-docker")` no Backend para o job de
expiração (PAY-10). Nenhum teste bate no MP real nem em produção (Regra 1).

## 2026-10-26 — PAY-11 (Pix na tela) verde no Cypress

`e2e-cypress/cypress/e2e/ui-11-pix.cy.js` fecha o fluxo Pix na UI: badge FREE → Planos →
Assinar Pro → aba Pix → CPF → Gerar Pix → QR + copia-e-cola (stub do `navigator.clipboard`)
→ webhook simulado → polling detecta e a tela mostra o plano ativo sem reload. Autoria do
dono; o Claude só revisou/rodou. Infra nova (Claude): conta FREE dedicada `qa-pay-11`
(seed + chaves no `cypress.config.js`) e dois `cy.task` — `resetFree` (devolve a conta a
FREE via psql do container, no `beforeEach` → idempotente no re-run) e `signMpWebhook`
(assina o webhook HMAC-SHA256 com o `mpWebhookSecret` e devolve headers+body prontos). O
`cy.request` do webhook vai pro `Cypress.env('apiUrl')` (18081 desde 2026-12-08), não pro `baseUrl` (8090).
Armadilha registrada: no sucesso o `onSuccess` fecha só o CheckoutModal, o PlansModal
continua aberto cobrindo o header — por isso a prova de sucesso é o card Pro virar
"Cancelar assinatura" (visível no modal aberto), não o badge PRO do header (coberto).
Restam só PAY-12 (cartão na tela, Secure Fields em iframe cross-origin — provável inviável
no Cypress) e o Selenium das telas (fase opcional).

## 2026-10-26 — PAY-12 (cartão na tela): E2E inviável no Cypress, coberto por API + manual

Decisão (dono, 2026-10-26): **opção A** — não automatizar o fluxo de cartão no Cypress.
Verificado no código e ao vivo: os três campos de cartão (número, validade, CVV) são
**iframes servidos de `https://secure-fields.mercadopago.com/`** (origem ≠ `localhost:8090`),
e o Cypress não digita em iframe cross-origin. Além disso o `createCardToken` do SDK vai pro
**MP real** (o build do 8090 tem chave de **produção** `APP_USR-…` em `Frontend/.env`), e o
WireMock só intercepta as chamadas do **backend** ao MP, não as do navegador — ou seja, a
tokenização sairia do ambiente e bateria em produção (fere a Regra 1). Logo, o E2E "de
verdade" é inviável. (Alternativa avaliada e descartada: mockar `window.MercadoPago` — dá
verde no Cypress porque `loadMercadoPagoSdk` faz `if (window.MercadoPago) return`, mas dubla
justamente os Secure Fields e a tokenização, então provaria só a cola de UI, que o PAY-01 de
API já cobre; não compensa o acoplamento ao SDK + o risco de falsa cobertura.)

**Cobertura efetiva:** a lógica de checkout de cartão está nos testes de API — PAY-01
(token válido → AUTHORIZED/PRO), PAY-02 (token recusado → 502/FREE), PAY-14 (sem CPF →
AUTHORIZED) — todos com o MP mockado no WireMock. A casca de UI do cartão fica como
**verificação manual roteirizada**.

**Roteiro manual (repetível):** pré-requisito — trocar a `VITE_MP_PUBLIC_KEY` do build do
frontend por uma chave **de sandbox** (`TEST-…`) antes do teste; com a chave de produção
atual os cartões de teste do MP são rejeitados (gap de config a resolver quando for rodar o
manual). Com a chave sandbox: 1) subir o ambiente, logar numa conta FREE; 2) badge do plano
→ Planos → Assinar "Pessoal Pro" → aba **Cartão**; 3) conferir que os três Secure Fields
montam (iframes de `secure-fields.mercadopago.com`) e o "Pagar" habilita; 4) preencher Nome,
e um **cartão de teste aprovado do MP** nos iframes; 5) **Pagar** → esperar o estado de
sucesso (plano ativo — igual ao PAY-11, o card Pro vira "Cancelar assinatura"). Registrar
print. Nunca com cartão/produção reais (Regra 1).

Com isso o módulo de pagamento está **fechado**: PAY-01..15 cobertos (API + Pix na UI),
PAY-12 documentado como manual. Próximos de UI: **PLAN-01 na tela** (P0, Free não exporta
PDF) e o **Selenium** das telas (fase opcional).

## 2026-10-26 — PLAN-01 na tela verde; AUTH-04 achou bug (TOTP replay), automação adiada

- **PLAN-01 na tela ✅** (`e2e-cypress/cypress/e2e/plan-01-pdf.cy.js`): Free vê o botão "PDF"
  desabilitado + title "Exportar PDF requer plano PRO ou superior"; controle positivo no Pro
  (habilitado, outro title). Fecha o P0 nas duas ferramentas (RestAssured já estava).
- **AUTH-04 → BUG-04 (replay de TOTP), P0.** Verificando o contrato do fluxo 2FA real
  (`/auth/login` → pré-auth token → `/auth/2fa/verify`), confirmei ao vivo que **o mesmo
  código TOTP válido pode ser reusado** (2º `verify` com o mesmo código → 200 + nova sessão):
  o `verifyLoginCode` não consome o código (só o Email OTP marca `used`). Os outros dois
  sub-casos negam certo (sem código / inválido → 422 `message:"Código TOTP inválido."`).
  Registrado em `docs/bugs/BUG-04-totp-replay.md`; automação **adiada** (a pedido do dono).
  Quando for escrever: sub-casos sem-código/inválido + controle válido verdes, reuso
  `@Disabled` até o fix; precisa de lib de TOTP no `pom.xml` (ex. `dev.samstevens.totp`) e
  uma conta 2FA dedicada no seed (throttle de 5 falhas/15 min por usuário).

## 2026-10-26 — REP-01 verde; REP-02 reescopado (mapeamento está na API, não no PDF)

- **REP-01 ✅** (`RelatorioPdfTest`, RestAssured): qa-enterprise → `GET /scan/report/pdf` →
  200 `application/pdf`, magic `%PDF`, PDFBox (2.0.31, novo no pom) confirma alvo + achados.
  Ator é enterprise de propósito: qa-pro é PRO pessoal `reportOnVerifiedOnly` sem domínio
  verificado → `checkReportDelivery` bloqueia (402/403).
- **REP-02 reescopado.** A matriz dizia "mapeamento LGPD/ISO no PDF", mas a extração completa
  do PDF do REP-01 não tem LGPD/ISO nenhum. O mapeamento (`ComplianceMappingService` →
  `ComplianceReport`) vem no **JSON do `GET /scan`**, campo `compliance`
  (`lgpdItems` "Art. 46".."50", `isoItems` "A.8.x"/"A.5.x", cada um com PASS/FAIL +
  `overallScore`/`riskLevel`). REP-02 vira teste de **API** (RestAssured sobre o JSON), sem
  PDFBox. Confirmado ao vivo (qa-enterprise, wiremock:8080/health): Art. 46 FAIL, A.8.24
  (criptografia) FAIL — coerente com o alvo HTTP sem HTTPS/cert inválido.
- **Observação de produto (não é bug):** o PDF exportável — o arquivo que vai pra auditoria —
  **não inclui** o mapeamento de compliance que a UI/API mostram. Candidato a melhoria futura.

## 2026-10-29 — BUG-01 corrigido; AUTH-05 desbloqueado

Fix no Backend: a query de candidatas da API key passou a trazer o dono e a conta dele
(`JOIN FETCH`), então o `ApiKeyAuthFilter` não toca mais em proxy lazy fora da sessão.
Regressão no próprio Backend (`ApiKeyAuthIntegrationTest`, vermelho antes / verde depois)
e confirmação ao vivo no ambiente Docker: chave válida → 200, revogada → 401. AUTH-05 sai
de 🐛 e vai pra 🔲 — o caso agora tem controle positivo possível. Automação é do dono.

## 2026-10-29 — BUG-02 corrigido; SSRF-07 novo (BUG-05)

- **BUG-02 corrigido no Backend.** O guard passou a recusar IPv4 fora da forma canônica
  `a.b.c.d` (hex, octal, inteiro, curta) antes de resolver. Na revisão apareceu uma
  divergência pior que o hex: o JDK lê `0177.0.0.1` como 177.0.0.1 (público, passava),
  navegador/curl leem 127.0.0.1. Ao vivo: as cinco formas → 403. SSRF-03 fica 🔲 só até o
  dono tirar o `@Disabled` do hex; o resto do bloco SSRF continua verde (rodado sem
  alteração: 15 verdes, 1 pulado).
- **SSRF-07 novo (P1), BUG-05.** `GET /scan/verify-check` (público) com host **com porta**
  (`127.0.0.1:8081`, `localhost:8081`, `169.254.169.254:80`) → 200 e o backend faz a
  requisição de saída; sem a porta → 403. SSRF cego (só `verified:true/false` volta),
  `bugs/BUG-05-ssrf-host-com-porta.md`. Próxima etapa de fix.

## 2026-10-29 — BUG-05 corrigido; SSRF-07 desbloqueado

Fix no Backend em duas camadas: o `validateHost` separa a porta e recusa delimitadores de
URL (`@ / ? #`, espaço), e o `verify-check` passa a validar a URL que realmente requisita.
Durante o fix apareceram mais variantes da mesma causa além da porta (espaço no fim, `/`,
`#`, `?`, `[::1]:443`, `x@<hostname interno>`) — todas cobertas; detalhe na tabela do
`bugs/BUG-05-ssrf-host-com-porta.md`. Ao vivo: 9 variantes → 403; `example.com:443` e
`juice-shop:3000` → 200. SSRF-07 sai de 🐛 e vai pra 🔲 (automação do dono).

## 2026-10-29 — BUG-03 corrigido; SCAN-01 desbloqueado; BUG-06 novo

A hipótese de TLS estava errada: o `HttpClient` do JDK sai em HTTP/2, e num alvo `http://` isso
vira um pedido de upgrade h2c que o Juice Shop (Node/socket.io) derruba sem responder. Fix no
Backend: os 22 clientes que falam com o alvo passam a usar HTTP/1.1 (`ScannerHttp.newClientBuilder()`).
Ao vivo: passivo e ativo no Juice Shop → `httpStatus` 200, nenhum módulo em `ERROR`; WireMock idem.
SCAN-01 sai de 🐛 e vai pra 🔲. SCAN-03 continua bloqueado por outros dois motivos:

- **BUG-06 novo (P1).** O probe de erro de SQL não reconhece `SQLITE_ERROR` (SQLite do Node):
  o Juice Shop vaza o erro e o scan diz que não. `bugs/BUG-06-probe-sql-nao-reconhece-sqlite.md`.
- **Expectativa de XSS do SCAN-03 a rever.** `/rest/products/search` não ecoa o `q` na resposta;
  o XSS de busca do Juice Shop é DOM (no navegador). Um probe do lado do servidor dar `false`
  ali está certo — o caso precisa de outro alvo para a parte de XSS.

## 2026-11-01 — BUG-06 corrigido; SQLi do SCAN-03 detectado

O probe de erro de SQL passou a reconhecer o SQLite como cada driver o imprime (`sqlite_error`,
`sqliteerror`, `sqliteexception`, `sqlite3::`; antes só o do Python). Ao vivo: ativo no Juice Shop
→ `dbErrorLeakageSuspected:true`. SCAN-03 sai de 🐛 e vai pra 🔲: o que falta é do caso, não do
produto — um alvo que ecoe o parâmetro para a parte de XSS.

## 2026-11-01 — BUG-04 corrigido; AUTH-04 desbloqueado; rodada de bugs fechada

O código TOTP passou a valer uma vez: o Backend grava a janela de 30 s do último código aceito
e só aceita uma mais nova, numa UPDATE condicional (dois pedidos simultâneos com o mesmo código
não passam os dois — antes, 6 de 6 passavam). Vale para o login e para a ativação do TOTP.
Ao vivo: mesmo código com o mesmo pré-auth → 200 e depois 422 "já utilizado"; o código da
janela seguinte passa. AUTH-04 sai de 🐛 e vai pra 🔲. Com isso os seis bugs registrados
(BUG-01 a BUG-06) estão corrigidos; o que sobra é a automação dos casos destravados (dono).

## 2026-11-02 — BUG-07 corrigido (probe de SQL com `Accept` inválido)

A observação lateral do BUG-06 (`Accept: ...,/;q=0.8`, era `*/*`) virou bug ao ser testada
contra um alvo em Spring: o Spring recusa a requisição inteira antes do controller, então o
probe de SQL nunca via erro num alvo Spring. Fix de um caractere no Backend, com regressão lá
(`bugs/BUG-07-probe-sql-accept-invalido.md`). Nenhum caso da matriz muda de status: o alvo de
SQLi do SCAN-03 é Node, que tolera o cabeçalho. Rodada de bugs fechada com BUG-01 a BUG-07.

## 2026-11-07 — BUG-08 corrigido (CVE de extensão como CVE do PHP); SCAN-05 novo

Rodada nova, a partir do feedback de um cliente sobre o laudo (etapas A–G no HANDOFF §11).
Etapa A: a correlação de CVE consultava o NVD por `cpeName` sem `isVulnerable`, e o NVD
devolvia CVEs em que o PHP é só plataforma — um PHP 8.3.36 levou o CVE-2013-2220 (extensão
PECL radius, CVSS 7.5) e -6 no score. Fix no Backend em duas camadas (parâmetro na consulta
e conferência do lado vulnerável no parse), com regressão lá
(`bugs/BUG-08-cve-de-extensao-como-cve-do-php.md`). Caso novo SCAN-05 (P1, 🔲) com stub
próprio no WireMock (`php-banner-mock`, alias novo no compose).

## 2026-11-09 — BUG-09 corrigido (DKIM da Hostinger e chave revogada); SCAN-06 novo

Etapa B do feedback de cliente (HANDOFF §11). A sonda de DKIM não conhecia a Hostinger
(laudo dizia "não detectado" num domínio com DKIM em `hostingermail-a`) e contava qualquer TXT
no seletor como DKIM — inclusive `v=DKIM1;p=`, chave revogada, que é como a Hostinger deixa
o `-b` e o `-c`. Fix no Backend com regressão lá (`bugs/BUG-09-dkim-hostinger-e-chave-revogada.md`).
Sem efeito no score (DKIM não entra no risco). Caso novo SCAN-06 (P2, 🔲), que depende de um
DNS falso no ambiente — montado na etapa C, que precisa dele para as variações de DMARC/SPF.

## 2026-11-10 — BUG-10 corrigido (régua do risco de spoofing); SCAN-07 novo; DNS falso

Etapa C do feedback de cliente (HANDOFF §11). O risco de spoofing só saía LOW com SPF `-all`
e DMARC `p=reject`: `~all` + `p=quarantine` perdia -6, o `pct=` era ignorado e o `+all` (que
anula o DMARC) saía MEDIUM. Fix no Backend com regressão lá
(`bugs/BUG-10-spoofing-exigia-hardfail-e-ignorava-mais-all.md`). Infra nova: CoreDNS no
compose com a zona `dns-mock.test` (`env/coredns/`), que desbloqueia o SCAN-06. Caso novo
SCAN-07 (P1, 🔲).

## 2026-11-11 — BUG-11 corrigido (HSTS ausente rotulado HIGH); SCAN-08 novo

Etapa D do feedback de cliente (HANDOFF §11). `HSTS_MISSING` saía HIGH e o rótulo acionava o
piso de risco do score: site sem outro achado, nota 90, saía "risco médio". Agora MEDIUM,
com os mesmos -10; as recomendações de HSTS ausente e fraco passam a dar a mesma meta (1 ano)
e o mesmo piso (30 dias). Fix no Backend com regressão lá
(`bugs/BUG-11-hsts-ausente-rotulado-high.md`). Caso novo SCAN-08 (P2, 🔲) com stub próprio no
WireMock (`sem-hsts-mock`, alias novo no compose).

## 2026-11-12 — BUG-12 corrigido (cookies); SCAN-09 novo; BUG-13 aberto

Etapa E do feedback de cliente (HANDOFF §11). A análise de cookies lia flag por substring
(`secure_pref` saía com Secure), tratava `XSRF-TOKEN`/`csrftoken` como sessão (todo Laravel
padrão perdia -10 por falta de HttpOnly), não via `connect.sid`, cobrava -5 de cookie que não é
de sessão e rotulava o agregado sempre MEDIUM. Fix no Backend com regressão lá
(`bugs/BUG-12-cookies-atributo-por-substring.md`). Caso novo SCAN-09 (P1, 🔲) com stub próprio
no WireMock (`cookies-mock`). Achado lateral registrado e não corrigido: BUG-13 (item de
SameSite do compliance nunca dispara).

## 2026-11-13 — BUG-14 corrigido (peso do LOW); SCAN-10 novo

Etapa F do feedback de cliente (HANDOFF §11). Achado LOW custava de 3 a 5 pontos, o mesmo que
um MEDIUM. Agora nenhum LOW passa de 2: -2 para o que entrega informação (versão exposta,
robots.txt, TRACE, UI de docs de API), -1 para boa prática ausente (security.txt,
Permissions-Policy, Referrer-Policy, WAF). Fix no Backend com regressão lá
(`bugs/BUG-14-peso-low-igual-a-medium.md`). Caso novo SCAN-10 (P2, 🔲) com stub próprio no
WireMock (`pesos-mock`).

## 2026-11-14 — BUG-15 corrigido (textos do laudo); SCAN-11 e UI-04 novos

Etapa G do feedback de cliente (HANDOFF §11), a última. Cinco textos errados sem mudar a
nota: "null" no bônus de WAF, porta 80 LOW quando só redireciona, módulos no idioma do
servidor (pool sem `IdiomaThreads`), HSTS `max-age=0` em inglês fixo e o card DMARC com o
nível no lugar da política ("p=medium"). Fix no Backend e no Frontend com regressão lá
(`bugs/BUG-15-textos-do-laudo.md`). Casos novos SCAN-11 (P2, 🔲, stub `textos-mock`) e
UI-04 (P2, 🔲, alvo do DNS falso).

## 2026-11-15 — Fichas da fila; BUG-16, BUG-17 e BUG-18 abertos; UI-02 verde falso

Fichas dos 14 casos da fila do dono em `fichas-da-fila.md`, com cada contrato reconferido ao
vivo depois das etapas A–G. Infra nova para o XSS do SCAN-03: stub `eco.json` (`eco-mock` cru
e `eco-escapado-mock` como controle negativo). Três achados laterais registrados e não
corrigidos:
- BUG-16: host que não responde ganha nota, e módulo que não verificou sai "OK".
- BUG-17: o cache de scan ignora caminho, query e conta.
- BUG-18: conta FREE cria API key.

Na revisão, o UI-02 (Cypress) saiu de ✅ para ⚠️: o scan dele vai para um host torto, e o
teste passa mesmo assim.

## 2026-11-17 — BUG-18 corrigido (FREE criava API key); PLAN-03 novo; BUG-19 aberto

Primeira etapa da rodada dos achados laterais (HANDOFF §12). Criar API key passa a ser de
plano pago (PRO, ENTERPRISE e equipe da plataforma). A checagem antiga saía cedo para o
papel OWNER, e todo cadastro é OWNER; a tela tinha a mesma regra. Chave que já existe
continua valendo e aparece para ser revogada (decisão do dono). Fix no Backend e no
Frontend, com regressão lá (`bugs/BUG-18-free-cria-api-key.md`). Caso novo PLAN-03 (P1, 🔲).

Achado lateral registrado e não corrigido: BUG-19. O gate de CI (`/api-keys/ci`) roda o
scan sem cota diária, sem rate limit e sem a trava de plano do scan ativo.

Infra: o seed do PAY-15 passa a renovar as assinaturas a cada carga. A AUTHORIZED tinha
vencido no banco local, 28 dias depois da primeira carga.

## 2026-11-17 — BUG-19 corrigido (gate de CI sem cota); PLAN-04 novo; BUG-20 aberto

Segunda etapa da rodada dos achados laterais (HANDOFF §12, Etapa I). O gate de CI passa
pelas mesmas travas do `/scan` antes de escanear: rate limit, cota diária e, no ativo, a
trava de plano e de domínio verificado na conta. As travas saíram do `ScanController` para
o `ScanLimitsService`, que os dois usam. Regressão no Backend
(`bugs/BUG-19-gate-de-ci-sem-cota.md`). Caso novo PLAN-04 (P1, 🔲).

Achado lateral registrado e não corrigido: BUG-20. O rate limit por minuto isenta o papel
OWNER, e todo cadastro é OWNER, então nenhuma conta registrada tem limite por minuto. A
isenção já constava da nota do RATE-01 (2026-10-05) como contrato. A correção pede decisão
do dono (quanto por minuto em cada plano).

## 2026-11-19 — BUG-17 corrigido (cache de scan por host); SCAN-12 novo

Terceira etapa da rodada dos achados laterais (HANDOFF §12, Etapa J). A chave do cache de
scan passa a ser conta + endereço completo + modo + idioma. Decisões do dono: caminho e
query em todo modo, e a conta na chave; membros da mesma conta dividem a entrada, e
visitantes dividem uma entre si. Regressão no Backend
(`bugs/BUG-17-cache-de-scan-ignora-caminho.md`). Caso novo SCAN-12 (P1, 🔲).

A armadilha de cache do SCAN-03 (ficha 4) deixou de valer.

## 2026-11-22 — BUG-16 corrigido (alvo sem resposta ganhava nota); SCAN-13 novo

Quarta etapa da rodada dos achados laterais (HANDOFF §12, Etapa K). Decisões do dono:
- o domínio que não resolve leva 422 `TARGET_NOT_FOUND` antes de gastar cota;
- o host que resolve, mas onde nada aceita conexão nem em http nem em https, leva 422
  `TARGET_UNREACHABLE` (a cota já foi gasta);
- o NVD e os logs de CT que não respondem marcam o módulo `ERROR`, que entra no aviso de
  resultado parcial, em vez de "OK".

Regressão no Backend e no Frontend (`bugs/BUG-16-host-sem-resposta-ganha-nota.md`). Caso
novo SCAN-13 (P1, 🔲).

Muda o SCAN-01: `CERT_TRANSPARENCY` e `CVE` podem sair `ERROR` quando o crt.sh ou o NVD não
respondem, e a ficha passa a excluir os dois. O SCAN-05 ganha `moduleStatus.CVE` como
pré-condição. O UI-02 deixa de passar com o host torto: verde falso → vermelho verdadeiro,
correção do spec com o dono.

Infra: o seed do PAY-07 passa a renovar a assinatura a cada carga, como o do PAY-15. A
AUTHORIZED tinha vencido no banco local, e o PAY-07 caiu com `EXPIRED`.

## 2026-11-23 — BUG-20 corrigido (rate limit isentava todo cadastro); RATE-01 retomado

Quinta etapa da rodada dos achados laterais (HANDOFF §12, Etapa L). Decisões do dono:
- requisições por minuto pelo plano efetivo da conta: FREE 5, PRO 60, ENTERPRISE 120
  (visitante segue com 5 por IP);
- membro de equipe segue o plano da conta, não o papel;
- a equipe da plataforma fica isenta.

Regressão no Backend (`bugs/BUG-20-rate-limit-isenta-todo-cadastro.md`). O RATE-01 sai do
⏸️ e vira 🔲, com o qa-free e sem seed novo. A contagem não muda (54): o RATE-01 já estava
na matriz.

Muda o PLAN-02: o `PlanoCotaScanTest` do dono fica vermelho no 429 da 6ª chamada seguida.
É o contrato novo; o ritmo do teste é com o dono. Mudam também as fichas do PLAN-04 (ritmo
do preparar), do SSRF-07 (motivo do qa-pro) e do SCAN-13 (balde do qa-free).

## 2026-11-23 — BUG-13 corrigido (compliance e card de cookie); SCAN-14 novo; BUG-21 aberto

Sexta etapa da rodada dos achados laterais (HANDOFF §12, Etapa M). Decisões do
dono:
- o compliance segue o card do cookie: conta todo cookie em que o card lista o problema;
- a cobrança de HttpOnly do token CSRF no compliance, achada na mesma leitura, entra junto
  (mesma raiz);
- os avisos do card na tela, que tinham o mesmo defeito, entram junto: o Backend manda os
  códigos em `problems`, e a tela desenha a partir deles.

Regressão no Backend e no Frontend (`bugs/BUG-13-compliance-samesite-nunca-dispara.md`).
Caso novo SCAN-14 (P2, 🔲), com o stub novo `env/wiremock/mappings/cookies-csrf.json`
(`cookies-mock:8080/so-csrf`). O SCAN-09 não muda: `problems` é campo novo e só acrescenta.

Achado lateral registrado e não corrigido: BUG-21 (P3). O painel "O que está em jogo" chama
o `XSRF-TOKEN` de cookie de sessão, porque o rótulo de impacto tem a sua própria lista de
nomes.

## 2026-11-23 — BUG-21 corrigido ("é cookie de sessão?" com duas respostas); SCAN-15 novo; BUG-22 aberto

Sétima etapa da rodada dos achados laterais (HANDOFF §12, Etapa N). Decisões do dono:
- uma regra só para "é cookie de sessão?", a do card, no card e no painel "O que está em
  jogo". O token CSRF, o `inside_banner` e o `user_pref` saem do painel, e o Hotjar deixa
  de ser HIGH no card;
- o painel continua vendo só cookie com problema (fica como está).

Regressão no Backend (`bugs/BUG-21-impacto-chama-token-csrf-de-sessao.md`). Caso novo
SCAN-15 (P2, 🔲), com o stub novo `env/wiremock/mappings/cookies-nomes.json`
(`cookies-mock:8080/nomes`). O SCAN-09 e o SCAN-14 não mudam: o painel não é afirmado
neles, e o card dos cookies deles é o mesmo.

Achado lateral registrado e não corrigido: BUG-22 (P2). `AMP_TOKEN` (Google Analytics) e
`s_sess` (Adobe Analytics) saem HIGH no card e como sessão no painel, pelos fragmentos
"token" e "sess".

## 2026-11-23 — BUG-22 corrigido (analytics com nome de sessão); SCAN-16 novo

Oitava etapa da rodada dos achados laterais (HANDOFF §12, Etapa O). Decisão do dono: uma
lista de nomes conhecidos de analytics, junto com o Hotjar. `AMP_TOKEN` (Google
Analytics), `s_sess` (Adobe Analytics) e `_pin_unauth` (tag do Pinterest, achado na
leitura) deixam de ser sessão, no card e no painel. O `intercom-session-*` (chat)
continua sessão.

Regressão no Backend (`bugs/BUG-22-analytics-com-nome-de-sessao.md`). Caso novo SCAN-16
(P2, 🔲), com o stub novo `env/wiremock/mappings/cookies-analytics.json`
(`cookies-mock:8080/analytics`). O SCAN-09, o SCAN-14 e o SCAN-15 não mudam. Nenhum achado
lateral novo.

## 2026-11-26 — bloco 2 da fila (fichas 23 a 33); BUG-23 aberto

Decisão do dono: o que a matriz pedia e as fichas não cobriam vai para o fim da fila,
antes do Playwright (`fichas-da-fila.md`, "Bloco 2"):
- partes em outra ferramenta: AUTH-05 no Postman (23), PAY-03 e PAY-05 no RestAssured
  (24, 25), AUTH-04 no Cypress (29), PAY-14 no Cypress (30, decisão), UI-01 e UI-02 no
  Selenium (31, 32, a Fase 5 começa por decisões);
- casos liberados pelo BUG-03 em 2026-10-29 que nunca tiveram ficha: SCAN-04 (26),
  SCORE-01 (27) e SCAN-02 (28), com stubs novos `limpo-mock`, `critico-mock` e
  `lento-mock`. O escopo do SCORE-01 e o do SCAN-02 foram corrigidos (ver as linhas);
- caso novo DOM-02 (33), pedido em 2026-10-28 e só agora registrado.

Infra nova: os três aliases do WireMock na allowlist do `backend`, a conta
`qa-auth04-ui` no seed e a chave `emailAuth04Ui` no `cypress.config.js`.

Achado lateral registrado e não corrigido: BUG-23 (P2,
`bugs/BUG-23-sonda-lenta-lida-como-ausente.md`). O `security.txt` e o `robots.txt` que
demoram mais que o timeout da sonda saem como "não encontrado", e o módulo fica `OK`.

Outro achado lateral, de 2026-12-16, ao reconferir o SCAN-02: BUG-24 (P3, aberto,
`bugs/BUG-24-erro-da-busca-so-em-portugues.md`). O motivo da falha da busca (`headers.error`)
sai em português no laudo em inglês.

## 2026-12-17 — PAY-14 na tela: coberto por API + manual

Decisão do dono (2026-12-17), igual à do PAY-12 (2026-10-26): o PAY-14 não ganha teste de tela.
O número e o CVV ficam nos Secure Fields do Mercado Pago, em iframe de outro domínio, e o token
sai do SDK do MP de verdade. A alternativa de testar só o aviso de CPF incompleto
(`checkout.cpfInvalido`) foi descartada: prova a validação do formulário, não o "sem CPF paga".

**Cobertura efetiva:** o RestAssured (✅, conta `qa-pay-nocpf`) prova que o checkout de cartão
sem CPF é aceito. Lido no `App.tsx` (`CardCheckoutPanel`): o CPF nunca vai ao Backend. O
`POST /billing/checkout/card` leva só `plan` e `cardTokenId`. O CPF só entra na tokenização
do MP, e em branco ela sai sem `identification`.

**Roteiro manual:** o do PAY-12 (nota de 2026-10-26), com a mesma exigência da chave sandbox
(`TEST-…`) no build. No passo 4, deixe o campo "CPF (opcional)" em branco. Antes de pagar, abra
as DevTools na aba Network: o pedido de token ao Mercado Pago (`card_tokens`) não leva
`identification`. O fim é o mesmo: plano ativo. Registrar print. Nunca com cartão real nem com
chave de produção (Regra 1).

## 2026-12-17 — Selenium (Fase 5) fora do escopo

Decisão do dono (2026-12-17): a Fase 5 não será feita. O Selenium repetiria nos mesmos casos o
que o Cypress já cobre, e o Playwright (Fase 7) também vai portar o UI-01 e o UI-02. Três
ferramentas de tela nos mesmos fluxos seria muito para manter.

Efeito na matriz: o UI-01 fica ✅ só com o Cypress. O UI-02 continua ⚠️, agora só pela correção
pendente do spec do Cypress. As fichas 31 e 32 ficam fechadas sem caso. A fila do bloco 2 termina
no DOM-02 (ficha 33).

## 2026-12-17 — DOM-02: manual primeiro, roteiro pronto

Decisão do dono (2026-12-17): o DOM-02 começa manual, na conta PRO pessoal do dono e no domínio
dele. É o uso que o produto oferece a qualquer cliente, na conta e no domínio do próprio dono, sem
automação (HANDOFF §9). O automatizado fica para depois: a verificação só busca o arquivo por HTTPS
com certificado válido, e o ambiente local não tem isso.

Contrato lido no Backend `11fd610` (`DomainService`, `DomainProtectionService`,
`PlanLimitService`, `ScanOrchestrator`). A tela de Domínios foi conferida no ambiente local
com um domínio de mentira (cadastro, os três passos e o aviso de falha); o domínio foi removido
em seguida. A produção pode estar em outra versão: se um texto divergir, anote.

**Regras que valem para o roteiro:**
- O sistema guarda só o host: tira `https://`, caminho e maiúsculas.
- O arquivo é buscado só em `https://<host>/.well-known/cyberaudit.txt`, com certificado válido,
  em até 5 s. **Redirecionamento não é seguido**: se o endereço redireciona (por exemplo, do domínio
  para o `www`), a verificação falha.
- O conteúdo tem de ser exatamente o token (`cyberaudit-verify=` mais 32 caracteres). Espaço e
  quebra de linha nas pontas são aceitos; qualquer outro texto, não.
- **Todo scan ativo relê o arquivo**, além do "Verificado" da conta. Apagar o arquivo bloqueia o
  scan ativo de novo.
- O `www` é outro host, com outro token. A conta aceita o subdomínio pelo domínio principal, mas o
  scan ativo do `www` pede o arquivo no próprio `www`.
- **Conta da equipe não serve.** O e-mail que estiver em `PLATFORM_STAFF_EMAILS` (variável do
  Backend) dispensa a prova de posse no scan ativo: os passos 3 e 8 não bloqueariam. Confira a
  variável antes e use uma conta que não esteja nela.
- **No `cyberauditapp.com`:** o site sai do Cloudflare Pages, a partir do `public/` do repositório
  do Frontend, que já tem `public/.well-known/security.txt`. O arquivo vai ao lado dele, com o token
  copiado da tela de produção (o token depende do segredo do servidor, então o do ambiente local é
  outro).

**Roteiro** (registrar print e data em cada passo marcado com 📸):
1. Entrar na conta PRO → "Domínios" → digitar o domínio → "+ Adicionar". Esperado: o domínio com
   ✗ e "Pendente", e os três passos: o endereço do arquivo, o conteúdo (com o botão "Copiar") e
   "Clique em "Verificar" acima após publicar o arquivo". 📸
2. Antes de publicar, clicar em "Verificar". Esperado: o aviso "Verificação falhou. Certifique-se
   de que o arquivo /.well-known/cyberaudit.txt está acessível com o token correto e tente
   novamente." O domínio continua "Pendente". 📸
3. No Scanner, marcar "ACTIVE" e escanear o domínio. Esperado: em vez do resultado, o card
   "VERIFICAÇÃO DE PROPRIEDADE", com o botão "Cadastrar e verificar".
4. Publicar o arquivo com o conteúdo copiado. Abrir o endereço numa janela anônima: tem de
   aparecer só o token, sem redirecionar. Alguns geradores de site ignoram pastas que começam com
   ponto; se aparecer 404, é isso. Em site de página única (como o Cloudflare Pages), o arquivo que
   falta não dá 404: aparece a página inicial do site.
5. Em "Domínios", clicar em "Verificar". Esperado: ✓, "Verificado" e "em <data>"; o botão
   "Verificar" e os três passos somem. 📸
6. No Scanner, marcar "ACTIVE" e escanear o domínio de novo. Esperado: o scan roda e termina com
   nota, sem o card de verificação. O scan ativo manda testes de ataque (XSS, erro de banco, open
   redirect e outros) ao site: rode uma vez só, e só no seu domínio. 📸
7. No resultado, clicar em "PDF". Esperado: o laudo baixa. No PRO pessoal, o PDF só sai para
   domínio verificado. 📸
8. Renomear o arquivo (ou trocar um caractere do conteúdo) e repetir o passo 6. Esperado: volta o
   card de verificação, mesmo com "Verificado" em "Domínios". Desfazer a mudança e confirmar que o
   scan ativo volta a rodar. 📸

Se algum passo divergir do esperado, registrar com o `template-bug.md`. Depois de rodado, o DOM-02
vai para ✅ (manual), com a data e os prints.

**Rodado pelo dono em 2026-12-17: ✅.** Relato do dono:
- arquivo publicado em `Frontend/public/.well-known/`, servido pelo Cloudflare Pages e visível no
  navegador;
- host cadastrado: `www.cyberauditapp.com`, porque o domínio sem `www` redireciona e a verificação
  não segue redirecionamento;
- o e-mail da conta está fora do `PLATFORM_STAFF_EMAILS`, então os bloqueios valem;
- os oito passos deram o esperado: cadastro e falha antes do arquivo (1 e 2), recusa do scan ativo
  antes de verificar (3), "Verificado" (5), scan ativo rodando (6), PDF baixado (7) e nova recusa
  com o arquivo renomeado (8).

**Sem prints:** o roteiro pedia, e eles não foram guardados. Para o portfólio, os passos 5 a 7 podem
ser repetidos a qualquer momento para tirar os prints, sem mudar o resultado.

## 2026-12-17 — UI-02 corrigido: ✅ no Cypress

O spec do UI-02 era verde falso desde a revisão de 2026-11-15: o scan ia para
`github.comwiremock:8080/health`, e o `contains('wiremock')` do Histórico casava com qualquer
card. Corrigido pelo dono em 2026-12-17, em três rodadas de revisão (detalhes no fim de
`fichas-da-fila.md`). Agora o teste:
- espera o Scanner (botão PDF) antes de tocar no campo, limpa o campo e digita o alvo;
- confere, na requisição interceptada, o alvo enviado (`wiremock:8080/health`) e o status 202;
- espera a nota e confere, no Histórico, que o card do host exato `wiremock` mostra "Último scan"
  com a hora deste scan (a de antes do clique ou a de depois da nota).

**Vermelho medido:** num Backend que não grava o Histórico (o card ficou com a hora anterior) e numa
tela que manda o alvo sem o caminho (`wiremock:8080`). Três inversões também deram vermelho. A
suíte inteira do Cypress ficou 12 de 12 verde, a primeira rodada toda verde.

## 2026-12-18 — PLAN-02 corrigido: ✅ no RestAssured

O PLAN-02 ficou vermelho com o fix do BUG-20 (o FREE passou a ter 5 requisições por minuto). Na
suíte ele saía verde só porque outras classes gastavam antes a cota da `qa-free`. Corrigido pelo
dono em 2026-12-18. Agora o teste usa uma conta só dele (`qa-plan02`), confere a cota cheia no
`/auth/me`, conta os 403, repete a chamada no 429 sem contar e exige exatamente 10 antes do 402.

**Vermelho medido:** num Backend em que o 429 gasta cota (7 vezes 403), num com cota de 11 (11 vezes
403) e com a cota já gasta (para na pré-condição, com a instrução de reiniciar). Três inversões
também deram vermelho. Suíte do RestAssured: 93 testes, 0 falhas, 0 pulados.

## 2026-12-18 — BUG-23 corrigido (sonda sem resposta não é "ausente"); SCAN-17 novo; BUG-25 e BUG-26 abertos

O `security.txt` e o `robots.txt` que não respondem a tempo não saem mais como "ausente". O módulo
sai `ERROR`, entra no aviso de resultado parcial, e o laudo não afirma nem desconta nada sobre o
arquivo. É a mesma regra do BUG-16. O conserto pegou também um terceiro caminho: um endereço do
`Disallow` que demorava contava como "não existe".

Regressão no Backend (`bugs/BUG-23-sonda-lenta-lida-como-ausente.md`). Caso novo SCAN-17, com o
stub novo `arquivo-lento-mock`. Estava previsto como parte do SCAN-02; virou caso próprio porque o
SCAN-02 já está fechado e cobre outra falha, a da página principal.

Achados laterais registrados e não corrigidos:
- BUG-25 (P2, `bugs/BUG-25-outras-sondas-sem-resposta-saem-ok.md`): o mesmo defeito em outros
  módulos. Reproduzido na documentação de API e nos métodos HTTP.
- BUG-26 (P3, `bugs/BUG-26-voltar-ao-login-mantem-o-token-do-2fa.md`): depois de "Voltar ao login"
  na etapa do 2FA, a tela recusa o login de outra conta até a página ser recarregada.

## 2026-12-18 — módulos do scan sem teste de QA; BUG-27, BUG-28 e BUG-29 abertos

Dos 25 módulos que o scan reporta em `moduleStatus`, 8 têm caso nesta matriz. Um alvo temporário do
WireMock, com uma falha plantada por módulo, mostrou que 12 dos outros 17 já dá para testar no ambiente
local. Os casos novos, a ordem e os contratos medidos estão em `handoff-proxima-fase.md`. Eles entram
nas tabelas acima quando forem passados ao dono.

Achados laterais registrados e não corrigidos:
- BUG-27 (P2, `bugs/BUG-27-achado-critico-fora-da-lista-de-achados.md`): path traversal e SSRF saem
  CRITICAL, mas o risco do laudo fica em MEDIUM.
- BUG-28 (P2, `bugs/BUG-28-erro-interno-responde-401.md`): erro que o Backend não trata responde 401
  "Autenticação necessária", mesmo com a sessão válida.
- BUG-29 (P3, `bugs/BUG-29-recurso-de-empresa-aberto-para-conta-individual.md`): a marca do relatório,
  anunciada só para Empresa, aceita conta individual.

## 2026-12-18 — BUG-25 corrigido (módulo sem resposta não é "nada encontrado"); BUG-30 aberto

Quinze módulos do scan diziam `OK` e "nada encontrado" quando o alvo não respondia. Agora, se o módulo
não achou nada e algum pedido ficou sem resposta, ele sai `ERROR` e entra no aviso de resultado parcial.
Se achou algo, o achado vale. Regra decidida pelo dono; regressão no Backend
(`bugs/BUG-25-outras-sondas-sem-resposta-saem-ok.md`).

Alvos novos para o SCAN-18, que entra na tabela quando for passado ao dono: `docs-lento-mock` e
`docs-rapido-mock`, a mesma documentação de API exposta, com e sem atraso.

Achado lateral registrado e não corrigido:
- BUG-30 (P3, `bugs/BUG-30-cargas-de-path-traversal-nunca-enviadas.md`): duas das dez cargas de path
  traversal, as de Windows com barra invertida, nunca chegam ao alvo.

## 2026-12-19 — BUG-26 corrigido (token provisório do 2FA não é sessão)

Quem saía da etapa do código 2FA não conseguia entrar com outra conta nem fazer scan de visitante. Abrir o
site em outra aba durante a etapa derrubava o login. O token provisório deixou de ser guardado como sessão
(`bugs/BUG-26-voltar-ao-login-mantem-o-token-do-2fa.md`). Regressão no Vitest. O caso de QA é o UI-05, no
Playwright, e entra na tabela quando for passado ao dono.

## 2026-12-20 — BUG-27 corrigido (achado crítico sobe o risco); BUG-31 e BUG-32 abertos

Path traversal, SSRF, host header, source map e CRLF descontavam na nota, mas não entravam na lista de achados.
Um crítico saía com risco MEDIUM. Os cinco entram agora, por decisão do dono, e a nota não mudou
(`bugs/BUG-27-achado-critico-fora-da-lista-de-achados.md`). Regressão no Backend. O caso de QA é o SCORE-02,
no Postman, com o alvo novo `traversal-mock`, e entra na tabela quando for passado ao dono.

Achados laterais registrados e não corrigidos:
- BUG-31 (P2, `bugs/BUG-31-subdomain-takeover-nao-pesa-na-nota.md`): pede decisão do dono.
- BUG-32 (P3, `bugs/BUG-32-alerta-de-piora-repete-a-cada-scan.md`).

## 2026-12-21 — BUG-28 corrigido (erro sai com o status verdadeiro); BUG-33 a BUG-35 abertos

Erro que o Backend não tratava saía 401 "Autenticação necessária", mesmo com a sessão válida, e a tela
deslogava. Valia para JSON quebrado, id inexistente, papel sem acesso e banco parado. Agora sai o status certo,
com `error` e `message` (`bugs/BUG-28-erro-interno-responde-401.md`). Regressão no Backend. O caso de QA é o
API-01, em RestAssured, e entra na tabela quando for passado ao dono.

Achados laterais registrados e não corrigidos:
- BUG-33 (P2, `bugs/BUG-33-auditoria-com-uma-data-so-da-erro.md`).
- BUG-34 (P3, `bugs/BUG-34-recarregar-com-servidor-fora-apaga-a-sessao.md`).
- BUG-35 (P3, `bugs/BUG-35-agendamento-sem-dominio-e-aceito.md`).

## 2026-12-21 — BUG-29 corrigido (marca e subdomínios só para Empresa); BUG-36 e BUG-37 abertos

A marca do relatório e a busca de subdomínios eram anunciadas só para conta Empresa, mas a API aceitava qualquer
conta individual. Agora dão 403, por decisão do dono (`bugs/BUG-29-recurso-de-empresa-aberto-para-conta-individual.md`).
Regressão no Backend. O caso de QA é o PLAN-05, em RestAssured, e entra na tabela quando for passado ao dono.

Achados laterais registrados e não corrigidos:
- **BUG-36 (P1, `bugs/BUG-36-pdfs-simultaneos-falham-ou-se-misturam.md`):** dois PDFs ao mesmo tempo falham ou misturam
  dados de clientes.
- BUG-37 (P3, `bugs/BUG-37-nome-da-marca-entre-101-e-120-letras-da-erro.md`).

## 2026-12-21 — BUG-36 corrigido (dois PDFs ao mesmo tempo)

Dois downloads do laudo no mesmo instante davam erro 500 ou, mais raro, um PDF com dado de outro cliente. Agora sai um
por vez (`bugs/BUG-36-pdfs-simultaneos-falham-ou-se-misturam.md`). Regressão no Backend. O caso de QA sugerido é o
REP-03, em RestAssured, e entra na tabela quando for passado ao dono.

## 2026-12-23 — BUG-38 corrigido (página que repete o endereço virava SSRF crítico); BUG-39 aberto

Achado ao medir o SCAN-21: um site que só repetia a URL na página, como no `canonical`, saía no laudo com SSRF
CRITICAL. Agora o scan desconta o endereço que ele mesmo enviou (`bugs/BUG-38-pagina-que-repete-o-endereco-vira-ssrf.md`).
Regressão no Backend. O caso de QA é o SCAN-26, em Postman, ✅ 2026-12-28.

Achado lateral: BUG-39 (P2), corrigido no dia seguinte.

## 2026-12-24 — BUG-39 corrigido (endereço devolvido no redirecionamento virava SSRF crítico); BUG-40 e BUG-41 abertos

O mesmo engano do BUG-38, no header `Location`. Agora só conta um endereço interno que o scan não mandou, e o módulo de
open redirect testa também a página pedida (`bugs/BUG-39-endereco-devolvido-no-location-vira-ssrf.md`). Regressão no
Backend. O caso de QA é o SCAN-27, em Postman, ✅ 2026-12-28.

Achados laterais registrados e não corrigidos:
- BUG-40 (P1), corrigido no mesmo dia (seção abaixo).
- BUG-41 (P2, `bugs/BUG-41-site-que-sempre-redireciona-para-interno-vira-ssrf.md`).

## 2026-12-24 — BUG-40 corrigido (redirecionamento dispensava a prova de posse); BUG-42 aberto

A posse era conferida só no domínio pedido, e o scan ativo rodava no de chegada. Agora o de chegada também precisa da
prova, com `site.com` e `www.site.com` valendo como o mesmo (`bugs/BUG-40-redirecionamento-dispensa-a-prova-de-posse.md`).
Regressão no Backend. Sem caso de QA por enquanto: falta no ambiente um alvo com HTTPS válido.

Achado lateral registrado e não corrigido:
- BUG-42 (P1), corrigido no mesmo dia (seção abaixo).

## 2026-12-24 — BUG-42 corrigido (arquivo de posse valia para qualquer conta)

O código do arquivo de posse dependia só do domínio, então o arquivo de um cliente servia para qualquer conta. Agora
depende também da conta (`bugs/BUG-42-arquivo-de-posse-vale-para-qualquer-conta.md`). O arquivo antigo só vale em domínio
que a conta já tinha verificado. Regressão no Backend. Sem caso de QA por enquanto, pelo mesmo motivo do BUG-40.

## 2026-12-24 — BUG-43 corrigido (CORS com `*` sem credenciais tinha três vereditos no laudo); BUG-44 aberto

Achado ao medir o SCAN-22, no Juice Shop: a nota não acusa, a conformidade reprova, e o texto diz "origem específica: *"
(P3, `bugs/BUG-43-cors-aberto-sem-credenciais-tem-tres-vereditos.md`). Agora o laudo inteiro e a tela seguem a regra da
nota, em que `*` sem credenciais não é achado. Regressão no Backend e no Vitest. O SCAN-22 já cobre a parte da nota.

Achado lateral, corrigido em seguida:
- BUG-44 (P1, `bugs/BUG-44-pdf-da-erro-com-host-header-ou-path-traversal.md`).

## 2026-12-24 — BUG-44 corrigido (PDF dava 500 com achado de Host Header ou Path Traversal); BUG-45 aberto

O título das duas seções tem uma seta que a fonte do PDF não conhece, e o laudo inteiro caía
(`bugs/BUG-44-pdf-da-erro-com-host-header-ou-path-traversal.md`). O mesmo valia para emoji no nome da marca e no nome da
conta. Agora o texto é limpo na hora de desenhar. Regressão no Backend. O caso de QA é o REP-04, em RestAssured,
✅ 2026-12-29.

Achado lateral, corrigido em seguida:
- BUG-45 (P2, `bugs/BUG-45-pdf-corta-frase-e-esconde-a-gravidade.md`).

## 2026-12-24 — BUG-45 corrigido (PDF cortava frase e escondia o rótulo de gravidade)

Quatro erros de desenho: frase cortada em 110 letras, rótulo fora da caixa colorida, título de seção sozinho no fim da
página e nota de plataforma por cima de outra linha (`bugs/BUG-45-pdf-corta-frase-e-esconde-a-gravidade.md`). Regressão no
Backend, medida nas páginas geradas. Sem caso de QA próprio.

## 2026-12-28 — BUG-46 corrigido (host repetido só na página saía como falha grave)

Achado em 2026-12-26 ao medir o SCAN-24, no `spa-mock`: a nota tratava como informativo, mas o PDF, o laudo em texto e a tela
mostravam HIGH, e a conformidade reprovava (P2, `bugs/BUG-46-host-repetido-na-pagina-sai-como-falha-grave.md`). Agora o laudo
inteiro e a tela usam a gravidade do achado. Regressão no Backend e no Vitest. O SCAN-24 cobre a nota e a lista.

## 2026-12-28 — BUG-47 e BUG-48 abertos

Achados ao medir o SCAN-25, os dois P3:
- BUG-47 (`bugs/BUG-47-comparacao-de-scans-ignora-a-gravidade-do-item.md`): na comparação com o scan anterior, método, arquivo
  e porta novos saem sempre como HIGH.
- BUG-48 (`bugs/BUG-48-textos-sem-acento-no-laudo-em-portugues.md`): algumas mensagens do laudo em português estão sem acento.

## 2026-12-29 — BUG-49 aberto

Achado ao medir o DOM-03 (P3, `bugs/BUG-49-cadastro-de-dominio-aceita-qualquer-texto.md`): o cadastro de domínio aceita qualquer texto.
`Https://…` vira um domínio chamado `https:`, e três entradas dão 500. A verificação de posse não é enganada.

## 2026-12-29 — BUG-50 e BUG-51 abertos

Achados ao medir o AGEN-01:
- BUG-50 (P3, `bugs/BUG-50-retomar-agendamento-vencido-roda-na-hora.md`): retomar um agendamento que venceu na pausa roda o scan
  em até um minuto, fora do horário escolhido.
- BUG-51 (P2, `bugs/BUG-51-agendamento-ativo-sem-posse-nunca-entrega.md`): agendar scan ativo em domínio sem posse é aceito, nunca
  entrega laudo e não avisa. O scan ativo não chega a rodar.

## 2027-01-02 — BUG-52 e BUG-53 abertos

Achados ao medir o HIST-01:
- BUG-52 (P2, `bugs/BUG-52-endereco-longo-nao-entra-no-historico.md`): scan de endereço com mais de 255 letras dá nota, mas não
  entra no Histórico, e ninguém avisa.
- BUG-53 (P3, `bugs/BUG-53-redirecionamento-compara-com-o-dominio-errado.md`): quando o site redireciona para outro domínio, as
  mudanças são calculadas contra o domínio pedido, e o scan é gravado no domínio final.

## 2027-01-02 — BUG-52 corrigido (endereço longo não entrava no Histórico)

Scan de endereço com mais de 255 letras dava nota e sumia. Agora entra no Histórico até o limite do servidor, 8 KB, e a tela mostra o
endereço em uma linha. Regressão no Backend, com a tabela antiga. Sem caso de QA próprio.

## 2027-01-02 — BUG-54 e BUG-55 abertos

Achados no conserto do BUG-52:
- BUG-54 (P2): a ficha sobe depois do conserto.
- BUG-55 (P3, `bugs/BUG-55-cabecalho-no-celular-reduz-a-pagina.md`): no celular, com a sessão aberta, o cabeçalho passa da largura da tela e a
  página inteira aparece reduzida.
