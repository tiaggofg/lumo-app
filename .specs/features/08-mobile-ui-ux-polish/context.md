# Mobile UI/UX Polish Context

**Gathered:** 2026-11-28
**Spec:** `.specs/features/08-mobile-ui-ux-polish/spec.md`
**Status:** Ready for spec approval

---

## Feature Boundary

Refinamentos exclusivamente de Frontend (UI/UX mobile e geral) no Lumo, sem alterações de backend ou contratos HTTP:

1. **Dashboard**: remover `"Dashboard"` do título (exibir apenas mês e ano), desempilhar seletor/botões no mobile, remover parênteses dos indicadores de KPI e adicionar sinalização + tooltip de valor previsto.
2. **Orçamento Mensal**: desempilhar botões de cabeçalho e filtros no mobile, eliminar abertura forçada do teclado virtual ao abrir `z-select` pesquisável, remover parênteses dos indicadores de KPI com sinalização + tooltip de valor previsto, e mover botão de voltar para o lado direito no mobile.
3. **Modais (`z-dialog` / `z-confirm-dialog`) no Mobile**: adaptar apresentação para bottom-sheet/largura total confortável no mobile com botões de rodapé lado a lado.
4. **Tema do Sistema (`system` | `light` | `dark`)**: reconhecer `prefers-color-scheme`, reagir em tempo real e oferecer seletor popover com opções `Sistema`, `Claro` e `Escuro`.
5. **Rodapé do Produto**: incluir rodapé discreto e profissional (`© 2026 Lumo · Made by Tiago Godoy`) nas telas autenticadas e na tela de Login.

---

## Implementation Decisions

### Escopo dos Modais no Mobile

- **Decisão do usuário**: *"Incluir melhorias nos modais no mobile (espaçamento, largura total/bottom-sheet e botões de rodapé lado a lado) além das demais melhorias mobile."*
- No mobile (`< 640px`), `z-dialog` adota apresentação tipo bottom-sheet (alinhado à base, largura total, cantos superiores arredondados, alça visual sutil e padding inferior seguro) e rodapés de modais dispõem ações lado a lado em 2 colunas sem quebra vertical. No desktop (`>= 640px`), mantém o modal centralizado atual.

### Desempilhamento dos Controles de Cabeçalho (Dashboard e Orçamento Mensal)

- **Decisão do usuário**: *"Seletor de mês em linha própria no Dashboard e botões de ação lado a lado (2 colunas) com rótulos concisos no mobile e completos no desktop."*
- **Dashboard (`< 640px`)**: linha 1 com seletor de mês em largura total; linha 2 com os 2 botões de ação lado a lado (`grid-cols-2`), exibindo rótulos curtos no mobile (`Lançamentos` e `Orçamentos`) e completos em `>= sm` (`Ver lançamentos do mês` e `Gerenciar Orçamentos`).
- **Orçamento Mensal (`< 640px`)**: botões de ação do cabeçalho lado a lado (`grid-cols-2`) com rótulos curtos no mobile (`Gráficos` e `Novo`) e completos em `>= sm` (`Ver Gráficos no Dashboard` e `Novo Lançamento`).

### Indicador de Valor Previsto e Nomes nos KPIs

- **Decisão do usuário**: *"Rótulo discreto 'Previsto' + ícone (i) com tooltip interativo (hover no desktop e toque/clique no mobile) explicando que pode sofrer alterações."*
- Remover parênteses nos KPIs de Dashboard e Orçamento Mensal: `Realizado (Recebido)` → `Recebido` e `Realizado (Pago)` → `Pago`.
- `ZTooltipDirective` passa a suportar ativação por clique/toque (além de hover/focus) e clamping responsivo dentro da viewport para funcionar perfeitamente em telas touch mobile.

### Seletor de Tema (`Sistema`, `Claro`, `Escuro`)

- **Decisão do usuário**: *"Popover/menu compacto ao clicar no botão de tema (opções Sistema, Claro e Escuro com checkmark — funciona igual na sidebar recolhida, expandida, mobile e login)."*
- **Reforço do usuário**: *"precisa persistir no browser a escolha de tema do usuário."*
- A escolha exata (`'system'`, `'light'` ou `'dark'`) é persistida em `localStorage` (`lumo-theme`), restaurada automaticamente ao recarregar/reabrir o navegador, aplicada antes do bootstrap no `index.html` (sem flash) e sincronizada entre abas via evento `storage`.
- Modo padrão inicial (quando `lumo-theme` não existe em `localStorage`): `'system'`.
- Escuta ativa de `window.matchMedia('(prefers-color-scheme: dark)')` enquanto no modo `'system'`.

### Rodapé do Produto

- **Decisão do usuário**: *"Rodapé discreto nas telas autenticadas e na tela de Login: '© 2026 Lumo · Made by Tiago Godoy'."*

### Agent's Discretion

- Organização compacta em 2 colunas dos filtros de Orçamento Mensal no mobile (`filter-search` em largura total na linha 1; selects e botão de limpar em pares de 2 colunas abaixo).
- Textos exatos dos tooltips de valor previsto em português claro e conciso.
- Script inline mínimo em `frontend/src/index.html` para evitar flash de tema incorreto (FOUC) quando o sistema operacional estiver em modo escuro.

### Declined / Undiscussed Gray Areas → Assumptions

- Nenhuma área recusada; todas as decisões de produto foram confirmadas acima e registradas em `spec.md`.

---

## Specific References

- Sem capturas vinculantes; a implementação segue o design system ZardUI + Tailwind CSS v4 + Royal Indigo/Sky já estabelecido em `AD-009` e `AD-010`.

---

## Deferred Ideas

- None - discussion stayed within feature scope.
