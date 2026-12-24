# BUG-40 — Redirecionamento dispensa a prova de posse no scan ativo

Achado lateral em 2026-12-24, no fix do BUG-39 (HANDOFF §12, Etapa X).
**✅ Corrigido em 2026-12-24** (HANDOFF §12, Etapa Y). Formato conforme `../template-bug.md`.

```markdown
## Resumo

O scan ativo só pode rodar em domínio com a posse provada. A prova é conferida no domínio pedido, mas os
módulos ativos rodam no endereço de chegada, depois dos redirecionamentos. Quem prova a posse de um domínio
e o faz redirecionar para o site de outra pessoa consegue atacar o site dela pela plataforma.

## Severidade

P1. É a trava que impede o uso da plataforma contra terceiros. Os pedidos saem do nosso servidor, e o laudo
mostra as falhas do site alheio. Exige um plano com scan ativo e um domínio verificado.

## Ambiente

- Commit/versão testada: Backend `9fe0033`. O trecho é anterior aos fixes de dezembro.
- Ambiente: teste JUnit descartável com o motor real, dois servidores locais, só a conferência da posse
  simulada. Nunca produção.
- Ferramenta que encontrou: leitura do código, confirmada com esse teste.

## Passos para reproduzir

1. Servidor 1 em `127.0.0.1`, com a posse provada: responde 302 para o servidor 2.
2. Servidor 2 em `127.0.0.2`, sem posse provada: guarda os pedidos que recebe.
3. Scan ativo do servidor 1.

## Resultado esperado

O servidor 2 não recebe nenhum pedido do scan ativo.

## Resultado obtido

O servidor 2 recebe 202 pedidos, entre eles `/.env`, `?file=../../../etc/passwd`,
`?url=http://169.254.169.254/...` e um `<script>` na query.

## Caso de teste relacionado

Nenhum. O DOM-01 cobre o domínio pedido sem posse, sem redirecionamento.

## Causa raiz

Em `ScanOrchestrator.runScan`, `isOwnershipVerified(host)` recebe o host do endereço pedido. Os módulos
recebem `target`, que é o `finalUrl` da visita. No fix apareceram mais dois furos da mesma causa:
- quatro sondas ativas (XSS, erro de banco, WAF e CORS) seguiam o redirecionamento por conta própria. Bastava a
  página abrir normalmente e só as sondas serem redirecionadas;
- a trava da infraestrutura do Render (`HostingProviderPolicy`) também só olhava o endereço pedido.

## Correção

Aprovada pelo dono em 2026-12-24, com `site.com` e `www.site.com` valendo como o mesmo domínio:
- **Endereço de chegada:** se for de outro host, precisa da própria prova de posse. Sem ela, o scan ativo é recusado
  com `OWNERSHIP_REQUIRED`, e a mensagem diz para onde o endereço redireciona. Subdomínio não conta como o mesmo.
- **Sondas:** as quatro param quando o redirecionamento sai do site (`ScannerHttp.sendFollowingSameSite`). Dentro do
  site, continuam seguindo.
- **Render:** a trava é conferida de novo no endereço de chegada, no passivo e no ativo.
- **API:** o 403 passa a trazer `host`, o domínio que falta provar. A tela já lia esse campo.

O scan passivo continua seguindo redirecionamento, como antes: ele não exige posse.

Efeito para o cliente: quem escaneia um domínio que redireciona para um subdomínio, como `site.com` para
`app.site.com`, precisa publicar o arquivo nos dois.

## Teste de regressão

- Backend, 28 testes. No código antigo, 14 vermelhos; os 14 verdes são os que têm de continuar iguais.
  - `PosseNoEnderecoDeChegadaIntegrationTest` (16): o scan inteiro, com nomes de domínio reais.
  - `SondaAtivaNaoSaiDoSiteTest` (12): as nove sondas ativas que fazem pedido HTTP, uma por uma.
- Suíte do Backend: 1148 → 1176, verde.
- Ao vivo, num ambiente temporário com HTTPS válido e o arquivo de posse publicado, com a qa-enterprise fora da equipe:

  | Pedido → chegada | Antes | Depois |
  |---|---|---|
  | Domínio meu → site alheio | roda: 205 pedidos lá, 19 de ataque | 403, nenhum de ataque |
  | Domínio meu → o `www` dele | roda | roda |
  | Domínio meu → subdomínio com a posse provada | roda | roda |

  Pelo caminho da tela (scan em segundo plano), `OWNERSHIP_REQUIRED` com o host de chegada.
- Suítes do dono com a imagem corrigida: Postman 20 requests e 55 asserções, sem falha; RestAssured 105 / 0 / 0.
```
