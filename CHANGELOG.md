# Changelog — MaxDoze

## v1.2.1 (4)
- **Correção crítica de crash:** corrigido o erro de formatação (`100%%`) em `schedule_summary` que fechava o app ao ativar o Agendamento Noturno.
- **Carregar até 100% (esta sessão):** botão rápido na barra suspensa (notificação) e no app para suspender o MaxDoze somente na recarga atual; ao desconectar o cabo, volta automaticamente às configurações anteriores.
- **Hardening de segurança e Android 14/15:** allowlist estrita de comandos no `BypassShellService`, validação HTTPS no `UpdateChecker`, `ServiceCompat.startForeground` com `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` e `ContextCompat.registerReceiver(RECEIVER_EXPORTED)`.
- **Limpeza geral:** removidas referências a modelos específicos de aparelho e métodos redundantes no `ShizukuBypassController`.

## v1.2 (3)
- **Correção de telemetria (`µA → mA`):** conversão precisa da corrente de microamperes para miliamperes e potência real em Watts + leitura aprimorada de carregador.
- **4 Temas padrão AMSI72 (menu Cores):** Escuro, Claro, AMOLED (preto puro) e Liquid Glass.
- **Atualização interna no app:** verificação automática/manual via GitHub Releases com download e instalação direta via `PackageInstaller`.

## v1.1 (2)
- Knob horizontal com vibração, telemetria completa, Corte por Temperatura, Agendamento Noturno com Alarme do sistema, ADB/Root, boot automático, bateria sem restrições, menu padrão, outros apps e tela Apoiar.

## v1.0 (1)
- Versão inicial: Corte Direto, Corte por Percentual e Bypass Charging (`pass_through`) via Shizuku.
