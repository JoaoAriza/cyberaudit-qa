# BUG-45 — O PDF corta frases no meio e esconde o rótulo de gravidade

Achado lateral em 2026-12-24, ao olhar as páginas do PDF no fix do BUG-44 (HANDOFF §12, Etapa AB).
**✅ Corrigido em 2026-12-24** (HANDOFF §12, Etapa AC). Formato conforme `../template-bug.md`.

```markdown
## Resumo

O laudo em PDF sai, mas quatro defeitos de desenho atrapalham a leitura. O pior corta o fim de uma linha no meio da
frase e joga o texto fora.

## Severidade

P2. O PDF é recurso pago, e o aviso cortado é justamente o que explica o limite do laudo. Nenhum achado some: o título
da seção e o parâmetro continuam lá.

## Ambiente

- Commit/versão testada: Backend `5b30546`. O fix do BUG-44 não mexeu nestes trechos.
- Ambiente: docker-compose de teste, alvos do WireMock. Nunca produção.
- Ferramenta que encontrou: páginas do PDF em imagem, e `pdftotext` para as frases.

## Passos para reproduzir

1. `GET /scan/report/pdf?url=http://critico-mock:8080/`, qa-enterprise. Leia o aviso do topo e as notas do fim.
2. `GET /scan/report/pdf?url=http://furado-mock:8080/?file=a%26url=b&active=true`, qa-enterprise, com o BUG-44 já
   corrigido. Olhe as seções de SSRF e de Path Traversal e o fim da página 3.
3. Laudo com `managedPlatform` preenchido (loja na VTEX, por exemplo) e algum cabeçalho pendente. Olhe a primeira linha
   de Security Headers.

## Resultado esperado

Frases inteiras, rótulo legível, título junto do conteúdo e nenhum texto por cima de outro.

## Resultado obtido

| Defeito | O que aparece |
|---|---|
| Frase cortada | "does NOT mean absence o..." no lugar de "absence of risk"; "nesses modulos NAO s..." e, na linha de baixo, "ausencia de risco." |
| Rótulo ilegível | Em SSRF, Path Traversal e CRLF, a palavra CRITICAL ou HIGH é branca e fica quase toda fora da caixa colorida. A caixa cobre o nome da linha de baixo |
| Título sozinho | "HOST HEADER INJECTION" é a última coisa da página 3; o achado está na página 4 |
| Texto sobreposto | A nota "Served on the VTEX platform" fica por cima de "SERVER VERSION EXPOSED", a 6 pontos de distância |

Nas outras seções a caixa colorida também está uma linha abaixo do rótulo, mas ele continua legível, porque é colorido.

## Caso de teste relacionado

Nenhum. O REP-01 confere só parte do texto. O teste de layout do Backend não pegava: ele não desenhava essas seções, não
confere caixa colorida nem título sozinho, e não sabe que faltou texto.

## Causa raiz

Em `PdfReportService`:

- **Frase cortada:** `txt()` corta tudo em 110 letras. A quebra de linha mede a largura da página, e em letra pequena
  cabem mais de 110. A linha já quebrada perde o final.
- **Rótulo:** a caixa é desenhada de `cy - 12` a `cy - 1`, e o texto fica em `cy - 2`, na borda de cima dela.
- **Título sozinho:** o título da seção não reserva espaço para o primeiro item.
- **Texto sobreposto:** `platformHeaderNote` desce 6 pontos depois da nota, e a linha precisa de 13.

## Correção

- **Frase cortada:** a linha já quebrada não passa mais pelo corte de 110 letras.
- **Rótulo:** uma função só, `selo()`, desenha a caixa em volta do texto. As 17 cópias desse desenho saíram.
- **Título sozinho:** o título agora sai junto com o primeiro item da seção. Se os dois não cabem, vão para a outra página.
- **Texto sobreposto:** a nota de plataforma desce uma linha inteira.

O corte de 110 letras também segurava texto sem espaço, como URL. Sem ele, a URL sairia da margem. Por isso, palavra maior
que a linha agora continua na linha de baixo, e a caixa do topo cresce com a URL do alvo. Acima de 600 letras seguidas,
termina em "...".

Medido ao vivo, versão antiga e corrigida lado a lado:

| Alvo | Linhas cortadas antes | Depois | Páginas |
|---|---|---|---|
| `critico-mock`, passivo | 3 | 0 | 2, igual |
| `furado-mock`, ativo | 2 | 0 | 4, igual |
| `traversal-mock`, ativo | 2 | 0 | 2, igual |
| Juice Shop, passivo | 6 | 0 | 2, igual |
| `limpo-mock`, passivo | 4 | 0 | 2, igual |

Nenhuma palavra do laudo antigo sumiu. No `furado-mock`, CRITICAL aparece em SSRF e Path Traversal, e "HOST HEADER
INJECTION" foi para a página 4, junto do achado.

## Teste de regressão

- `PdfReportLayoutTest` ganhou 7 testes (agora 11). No código antigo, 6 falham: 5 dos novos e o de texto sobreposto, que
  já existia e passou a desenhar a nota de plataforma.
- Dois dos novos geram 100 laudos, com o conteúdo cada vez mais para baixo, para a página quebrar em todo lugar possível.
- Nove partes do fix desfeitas uma por vez, numa cópia: os testes acusaram as nove.
```
