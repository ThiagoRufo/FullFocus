# FullFocus — Minimalist Focus Launcher para Android

**FullFocus** é um Launcher minimalista para Android (Kotlin + Jetpack Compose) projetado para transformar seu celular em uma ferramenta de foco profundo — eliminando ícones coloridos, bloqueando distrações em tempo real (incluindo bloqueio cirúrgico de Reels/Shorts), aplicando orçamentos diários, perfis de foco por contexto, modo escala de cinza automático e mixagem avançada de ondas sonoras para concentração.

## Funcionalidades

- **Launcher Minimalista com 3 Temas**:
  - **AMOLED Preto Puro**, **E-Ink / Papel Claro** e **Escuro Suave** — zero ícones coloridos.
  - Tela inicial com relógio tipográfico, status do perfil de foco ativo, **Top 3 Intenções do Dia** e favoritos em texto.
- **Perfis de Foco Distintos (`Trabalho`, `Estudos`, `Sono` + perfis personalizados)**:
  - **Lista de Bloqueio (`BLOCKLIST`)**: ex. *Trabalho* bloqueia redes sociais e jogos mantendo Slack/WhatsApp/Docs liberados.
  - **Lista Branca (`ALLOWLIST`)**: ex. *Estudos* bloqueia tudo exceto PDF/Notion/Anki (+ ligações e alarme); *Sono* libera apenas Ligações e Alarme.
  - Vinculáveis tanto a sessões manuais/Pomodoro quanto a **Agendamentos Automáticos**.
- **Bloqueio Cirúrgico de Reels / Shorts / Explorar (`ShortFormContentDetector`)**:
  - Inspeciona a árvore de acessibilidade para interceptar apenas **Instagram Reels**, **Instagram Explorar**, **YouTube Shorts**, **Facebook Reels** e **TikTok Feed** — mantendo **DMs do Instagram**, **vídeos longos do YouTube** e **busca** liberados.
- **Orçamento Diário por Aplicativo**:
  - Defina um teto diário (10m, 15m, 20m, 30m, 45m, 60m) para qualquer app; ao atingir o limite via `UsageStatsManager`, o app é bloqueado automaticamente até a meia-noite.
- **Pausa Consciente + Modo Estrito**:
  - Tela de respiração guiada (5s–15s) exibindo suas prioridades do dia antes de liberar sessões temporárias (3m/5m/10m/15m).
  - Modo Estrito com proteção opcional das Configurações do Android e desafio consciente de digitação para saída de emergência.
- **Mixagem Avançada de Ondas de Foco + Sino Zen Pomodoro (`SoundSynthesisEngine` + `FocusAudioService`)**:
  - Combine livremente 5 camadas em tempo real por **30m, 1h, 2h, 4h, 8h ou Contínuo (∞)**: **Onda Cerebral** (`Beta 16 Hz`, `Alfa 10 Hz`, `Gama 40 Hz`, `Teta 6 Hz` ou `Isocrônico 18 Hz sem fones`), **Chuva Minimalista**, **Ruído Marrom**, **Ruído Rosa** e **Pad Harmônico**, salvando seus próprios presets favoritos.
  - **Sino Zen Minimalista** sintetizado tocado suavemente ao encerrar blocos de Foco/Pomodoro.
- **Modo Escala de Cinza Automático (Monochrome)**:
  - Alterna o celular inteiro para preto e branco automaticamente ao abrir apps distrativos, durante o Modo Foco ou sempre (via `WRITE_SECURE_SETTINGS` com 1 comando ADB/Shizuku, além de atalho direto para o Bem-Estar Digital).
- **Filtro de Notificações & Relatório Minimalista**:
  - Retém notificações de apps distrativos em um resumo silencioso e exibe tempo de tela, orçamentos diários, bloqueios, impulsos vencidos e sequência de dias (*streak*).

## Download Direto no Android (APK)

- **Download direto pelo navegador**: [FullFocus-v1.0.0-debug.apk](https://github.com/ThiagoRufo/FullFocus/raw/main/releases/FullFocus-v1.0.0-debug.apk)
- **Pelo Termux**:
```bash
termux-setup-storage
curl -L -o ~/storage/downloads/FullFocus-v1.0.0-debug.apk https://github.com/ThiagoRufo/FullFocus/raw/main/releases/FullFocus-v1.0.0-debug.apk
```
Depois abra o arquivo `FullFocus-v1.0.0-debug.apk` na pasta **Downloads** do celular para instalar.

## Como Compilar do Código-Fonte

```bash
./gradlew testDebugUnitTest assembleDebug
```

- APK gerado em: `app/build/outputs/apk/debug/app-debug.apk`
- Para ativar o **Modo Escala de Cinza Automático** (opcional, uma única vez via ADB ou Shizuku):
```bash
adb shell pm grant com.fullfocus.app android.permission.WRITE_SECURE_SETTINGS
```
