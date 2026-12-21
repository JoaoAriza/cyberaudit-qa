# BUG-32 — O alerta de piora se repete a cada scan quando há um crítico já conhecido

Achado lateral em 2026-12-20, no fix do BUG-27 (HANDOFF §12, Etapa S).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

O alerta de piora deveria avisar quando surge um achado CRITICAL novo. Ele avisa sempre que existe um
CRITICAL, sem comparar com o scan anterior. O dono da conta recebe "Novo(s) issue(s) CRITICAL" a cada scan,
sem nada ter mudado.

## Severidade

P3. Não há perda de dado, mas o alerta repetido e falso ensina a ignorar o alerta.
Já acontecia com JWT, CORS e arquivo sensível. Com o BUG-27 corrigido, vale também para path traversal e SSRF.

## Ambiente

- Commit/versão testada: Backend `69ab96f`
- Ferramenta que encontrou: leitura do código, confirmada com um teste JUnit descartável.

## Passos para reproduzir

1. `DegradationNotificationService.checkAndNotify` com dois registros iguais do host (mesma nota, mesmo
   risco) e um resultado com um achado CRITICAL.
2. Chamar três vezes e contar os envios.
3. Controle: o mesmo, com um achado HIGH no lugar do CRITICAL.

## Resultado esperado

Nenhum alerta: nada piorou entre um scan e outro.

## Resultado obtido

| Três scans iguais | Alertas |
|---|---|
| Com um CRITICAL já conhecido | 3 |
| Sem CRITICAL (controle) | 0 |

## Caso de teste relacionado

Nenhum.

## Causa raiz

`hasNewCritical` recebe só o resultado atual. O nome e a mensagem dizem "novo", mas nada é comparado.

## Correção

Pendente. Caminho provável: comparar os ids CRITICAL do scan atual com os do anterior, que já é buscado.

## Teste de regressão

Pendente.
```
