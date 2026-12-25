# MaxDoze

Utilitário Android enxuto (Kotlin + Jetpack Compose) para controlar o **Bypass Charging (Pause USB Power Delivery)** em aparelhos Samsung compatíveis (ex.: Galaxy S25).

## Recursos (v1.1)
- **Destaque de Carga e Temperatura + Telemetria em tempo real:** exibe carga (`%`), temperatura (`°C`), potência (`W`), corrente (`mA`), tensão (`V`), fonte, capacidade máxima negociada do carregador/cabo e saúde da bateria.
- **Corte Direto:** pausa o carregamento da bateria imediatamente no nível atual e alimenta a placa via USB PD/PPS.
- **Corte por Percentual (20%–95%) e Corte por Temperatura (30 °C–50 °C):** ajuste ponto a ponto em **knob horizontal rotativo com feedback tátil (vibração)** e histerese automática.
- **Agendamento Noturno + Pré-Despertar:** restringe a carga durante a noite e desativa o Bypass minutos antes do **Alarme do S25** (ou horário fixo) para atingir 100% na hora de acordar.
- **Múltiplos motores de acesso:** **Shizuku**, **Depuração sem fio (ADB TCP local)** e **Root (`su`)**.
- **Boot automático e bateria sem restrições:** monitoramento 100% orientado a eventos (sem loops em segundo plano) com consumo mínimo de RAM e bateria.
- **Menu padrão AMSI72**, tela **Apoiar o projeto** (Pix + Mercado Pago) e **Sobre** com outros apps.

## Download
- **v1.2:** [MaxDoze-v1.2.apk](https://github.com/amsi72/MaxDoze/raw/v1.2/releases/MaxDoze-v1.2.apk)
