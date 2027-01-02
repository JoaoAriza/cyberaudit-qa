# BUG-55 — No celular, o cabeçalho deixa a página toda reduzida

Achado lateral em 2027-01-02, no conserto do BUG-52.
**🔲 Aberto.** Formato conforme `../template-bug.md`.

```markdown
## Resumo

Com a sessão aberta, o cabeçalho tem botões demais para a tela do celular e não quebra a linha. A página fica com 1180 px de largura, e o
navegador reduz tudo para caber.

## Severidade

P3. Nada deixa de funcionar, mas o texto fica pequeno, e é preciso ampliar e arrastar a tela para usar.

## Ambiente

- Commit/versão testada: Frontend `cca8242`, com o estilo do BUG-52. O cabeçalho não mudou.
- Ambiente: tela local em modo celular (375 x 812), conta PRO. Nunca produção.
- Ferramenta que encontrou: conferência do BUG-52 no celular.

## Passos para reproduzir

1. Entrar com uma conta e abrir qualquer tela em 375 px de largura.
2. Medir a largura da página (`document.documentElement.scrollWidth`).

## Resultado esperado

A página com 375 px, sem rolagem para o lado.

## Resultado obtido

| Sessão | Largura da página |
|---|---|
| Aberta | 1180 px |
| Visitante | 545 px |

O conteúdo abaixo do cabeçalho cabe em 375 px. Só o cabeçalho passa.

## Caso de teste relacionado

Nenhum. Cabe no Playwright, que mede a tela em modo celular.

## Causa raiz

O cabeçalho põe a navegação, o idioma, o tema, o plano e o botão Sair em uma linha só, sem versão para tela estreita.

## Correção

Pendente.

## Teste de regressão

Pendente.
```
