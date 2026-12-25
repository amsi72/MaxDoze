# Changelog — MaxDoze

## v1.2 (3)
- **Correção de telemetria (`µA → mA`):** conversão precisa da corrente de microamperes para miliamperes e potência real em Watts (elimina oscilações falsas durante Bypass) + leitura aprimorada de carregador Samsung.
- **4 Temas padrão AMSI72 (menu Cores):** Escuro, Claro, AMOLED (preto puro) e Liquid Glass com adaptação automática da barra de status e do knob rotativo.
- **Atualização interna no app:** verificação automática/manual via GitHub Releases com download e instalação direta via `PackageInstaller` na tela Sobre (sem precisar baixar manualmente pelo navegador).

## v1.1 (2)
- **Margens corrigidas:** espaçamento seguro abaixo da barra de status (Android 15 edge-to-edge) em todas as telas.
- **Destaque + Telemetria:** Carga (`%`) e Temperatura (`°C`) em fontes grandes + bloco **Energia & Carregador** (Potência em W, Corrente em mA, Tensão em V, Fonte, Capacidade máxima do carregador/cabo e Saúde).
- **Knob horizontal rotativo:** seletor tátil com vibração ponto a ponto para **Corte por Percentual** e **Corte por Temperatura**.
- **Corte por Temperatura:** proteção térmica configurável (30 °C a 50 °C) com histerese de 1,5 °C.
- **Agendamento Noturno + Alarme do S25:** restringe a carga à noite e libera até 100% minutos antes do próximo alarme do sistema (ou em horário fixo).
- **Múltiplos motores de acesso:** suporte a **Shizuku**, **Depuração sem fio (ADB TCP local)** e **Root (`su`)** com diálogo de configuração.
- **Persistência leve:** pedido de bateria sem restrições logo na abertura, reinício automático no boot (`BootReceiver`) e monitoramento 100% orientado a eventos.
- **Padrão AMSI72:** menu overflow `⋮`, tela **Apoiar o MaxDoze** (Pix e Mercado Pago) e seção **Conheça meus outros apps** na tela **Sobre**.

## v1.0 (1)
- Versão inicial: Corte Direto imediato, Corte por Percentual e Bypass Charging (`pass_through`) via Shizuku.
