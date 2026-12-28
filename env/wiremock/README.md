# WireMock — alvo controlado

Sobe junto no `docker-compose.test.yml`, porta `127.0.0.1:8082`. `mappings/` e
`__files/` são montados como volume — editar aqui reflete no container sem
rebuild (mas precisa reiniciar o serviço `wiremock`, ou usar a admin API de
reload).

## O que já existe

- `mappings/health.json` — stub mínimo só pra confirmar que o serviço sobe e
  responde (`GET /health` → 200). Não é um caso de teste, é sanity check do
  ambiente.
- `mappings/furado.json` — o `furado-mock`, com uma falha por módulo do scan
  (SCAN-19 a SCAN-26). A nota de cada stub diz de que caso ele é.
- `mappings/spa.json` — o `spa-mock`, controle dos sete: 200 com a mesma página
  em qualquer caminho. Exceções: `/?next=` redireciona para o `/entrar` do
  próprio site (SCAN-23), e o `X-Forwarded-Host` volta no `canonical` da página (SCAN-24).
  Na raiz, aceita qualquer método além do `GET`, com 200 e JSON (SCAN-25).
  Em `/login?url=`, repete o endereço recebido (SCAN-26).
  Em `/ir?url=` (open redirect) e `/buscar?url=` (SSRF), tem falha de propósito (SCAN-27).
- Os outros são um alvo por caso. O comentário do serviço `wiremock`, no
  `docker-compose.test.yml`, lista todos.

## O que falta (Fase 3, RestAssured) — não escrevo isso, é código de teste

Mapeamentos pros cenários da matriz (`docs/casos-de-teste.md`) que citam WireMock:

- **SCAN-02** — alvo com atraso forçado (`fixedDelayMilliseconds` alto), pro
  motor marcar como timeout.
- **SCAN-04** — alvo limpo com headers de segurança corretos (CSP, HSTS,
  X-Frame-Options...), pra confirmar zero falso positivo.
- **SSRF-05** — resposta 3xx com `Location` apontando pra um IP interno, pra
  confirmar que o redirecionamento não é seguido.

Referência rápida do formato de mapping:
<https://wiremock.org/docs/stubbing/>
