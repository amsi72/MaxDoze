# MaxDoze

Utilitário Android enxuto (Kotlin + Jetpack Compose) para controlar o **Bypass Charging (Pause USB Power Delivery)** em aparelhos Samsung compatíveis.

## Recursos (v1.2.1)
- **Destaque de Carga e Temperatura + Telemetria em tempo real:** exibe carga (`%`), temperatura (`°C`), potência (`W`), corrente (`mA`), tensão (`V`), fonte, capacidade máxima negociada do carregador/cabo e saúde da bateria.
- **Corte Direto & Carregar até 100% (esta sessão):** pausa a carga imediatamente via USB PD/PPS ou libera a carga até 100% somente na sessão atual (também pela barra de notificações), retornando às regras normais ao desconectar o cabo.
- **Corte por Percentual (20%–95%) e Corte por Temperatura (30 °C–50 °C):** ajuste ponto a ponto em **knob horizontal rotativo com feedback tátil (vibração)** e histerese automática.
- **Agendamento Noturno + Pré-Despertar:** restringe a carga durante a noite e desativa o Bypass minutos antes do **Alarme do sistema** (ou horário fixo) para atingir 100% na hora de acordar.
- **Múltiplos motores de acesso:** **Shizuku**, **Depuração sem fio (ADB TCP local)** e **Root (`su`)**.
- **4 Temas padrão AMSI72**, **atualização interna**, **boot automático** e **bateria sem restrições**.

## Download
- **v1.2.1:** [MaxDoze-v1.2.1.apk](https://github.com/amsi72/MaxDoze/raw/v1.2.1/releases/MaxDoze-v1.2.1.apk)
