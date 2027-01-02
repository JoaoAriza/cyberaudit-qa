# BUG-53 — Com redirecionamento para outro domínio, as mudanças comparam com o scan errado

Achado lateral em 2027-01-02, ao medir o HIST-01 (ficha 52).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando o site redireciona para outro domínio, o scan é gravado no domínio final, mas as mudanças são calculadas contra o último scan
do domínio pedido. O laudo mostra mudança que não houve.

## Severidade

P3. A nota está certa. O erro fica na parte de mudanças, e só em site que redireciona para outro domínio, como `site.com.br` para
`site.com`.

## Ambiente

- Commit/versão testada: Backend `45b1732`
- Ambiente: docker-compose de teste, backend 18081, conta PRO, alvos `furado-mock` e `spa-mock`. Nunca produção.
- Ferramenta que encontrou: medição do HIST-01, com pedido direto na API.

## Passos para reproduzir

1. Com uma conta PRO, escanear `http://furado-mock:8080/`. Nota 16.
2. Escanear `http://furado-mock:8080/?redirect=http://spa-mock:8080/`, que redireciona para o `spa-mock`. Nota 65.
3. Repetir o passo 2, com um parâmetro a mais para não cair no cache.

## Resultado esperado

No passo 3, nenhuma mudança: é o mesmo site, com a mesma nota do passo 2.

## Resultado obtido

O passo 3 repete `Score subiu de 16 para 65`, igual ao passo 2. No Histórico, os dois scans ficam no `spa-mock`.

Controle: dois scans seguidos do `spa-mock`, sem redirecionamento, não mostram mudança.

## Caso de teste relacionado

Nenhum. O HIST-01 não usa redirecionamento.

## Causa raiz

O `ScanOrchestrator` busca o scan anterior pelo domínio pedido. O `ScanHistoryService.save` grava pelo domínio do endereço final.
Pela leitura do código, se o domínio pedido nunca teve scan próprio, a comparação não acha nada e nunca mostra mudança.

## Correção

Pendente. Caminho provável: buscar o anterior pelo mesmo domínio que vai ser gravado.

## Teste de regressão

Pendente.
```
