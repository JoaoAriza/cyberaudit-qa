# BUG-52 — Scan de endereço longo não entra no Histórico

Achado lateral em 2027-01-02, ao medir o HIST-01 (ficha 52).
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Quando o endereço tem mais de 255 letras, o scan roda e mostra a nota, mas não é gravado no Histórico. Ninguém avisa o cliente.

## Severidade

P2. O cliente perde o resultado sem saber. Endereço assim é comum em link de campanha, com vários parâmetros depois do `?`.

## Ambiente

- Commit/versão testada: Backend `45b1732`
- Ambiente: docker-compose de teste, backend 18081, conta PRO, alvo `furado-mock`. Nunca produção.
- Ferramenta que encontrou: medição do HIST-01, com pedido direto na API.

## Passos para reproduzir

1. Com uma conta PRO, fazer `GET /scan` de um endereço com 255 letras. Ele aparece em `GET /history/recent`.
2. Repetir com um endereço de 256 letras.
3. Ler `GET /history/recent` de novo.

## Resultado esperado

O scan aparece no Histórico. Se o endereço não puder ser aceito, o produto recusa o scan antes de rodar.

## Resultado obtido

| Endereço | Scan | No Histórico |
|---|---|---|
| 255 letras | 200, nota 16 | sim |
| 256 letras | 200, nota 16 | não |
| 400 letras | 200, nota 16 | não |

No log do servidor: `Falha ao persistir scan: … value too long for type character varying(255)`.

## Caso de teste relacionado

Nenhum. O HIST-01 usa endereços curtos.

## Causa raiz

A coluna `url` de `scan_records` aceita 255 letras, o padrão do JPA. O `ScanHistoryService.save` captura qualquer erro, escreve no
log e segue.

## Correção

Pendente. Caminho provável: aumentar a coluna para `TEXT`. Em produção, conferir se o banco muda sozinho ou se pede o comando à mão.

## Teste de regressão

Pendente.
```
