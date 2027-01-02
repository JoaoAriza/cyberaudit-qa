# BUG-52 — Scan de endereço longo não entra no Histórico

Achado lateral em 2027-01-02, ao medir o HIST-01 (ficha 52).
**✅ Corrigido em 2027-01-02** (HANDOFF §12, Etapa AE). Formato conforme `../template-bug.md`.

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

- **Coluna maior:** `url` passou de 255 para 8192 letras. É o teto do próprio servidor, que recusa pedido com mais de 8 KB com 400.
- **Por que não `TEXT`:** foi a primeira tentativa. Em banco novo funcionou. Na cópia do banco que já existia, a coluna continuou
  com 255: o Hibernate trata os dois tipos como iguais e não muda a tabela. Em produção, o conserto não teria efeito.
- **Banco que já existe:** com o tamanho escrito, a própria subida do servidor aumenta a coluna. Nenhum comando à mão.
- **Tela:** com o endereço longo entrando no Histórico, três abas estouravam para o lado (Por domínio, Caminhos e Análise de
  Score). Agora o endereço fica em uma linha, com reticências, e aparece inteiro ao passar o mouse.

Os scans perdidos antes do conserto não voltam: eles nunca foram gravados.

## Teste de regressão

- Backend: `ScanHistoryEnderecoLongoTest`, 4 testes (255, 256, 2000 e 8000 letras). Cada um grava o scan e confere as quatro listas
  do Histórico e o laudo salvo. O banco do teste já nasce com a tabela antiga. No código antigo, 3 vermelhos; com `TEXT`, os mesmos
  3. Suíte 1228 → 1232.
- Ao vivo, no Postgres, com uma cópia do banco de teste (2.843 scans) e com um banco vazio:

  | Endereço | Antes | Depois |
  |---|---|---|
  | 255 letras | entra | entra |
  | 256, 700 e 4000 letras no parâmetro | não entra | entra nas quatro listas, e o laudo abre |
  | 600 letras no caminho | não entra | entra nas quatro listas, e o laudo abre |

  Os 2.843 scans ficaram iguais, e a segunda subida do servidor não mudou nada.
- PDF do scan e relatório executivo saem com endereço de 3.600 letras.
- Tela conferida em 1280 e em 375 px. Não tem teste automático: é só estilo.
- Suítes do dono com a versão corrigida: Postman 58 requests e 117 asserções, RestAssured 108 e Cypress 12, sem falha.
```
