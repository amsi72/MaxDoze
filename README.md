# MaxDoze

Utilitário Android enxuto (Kotlin + Jetpack Compose) para controlar o **Bypass Charging (Pause USB Power Delivery)** via **Shizuku** em aparelhos Samsung compatíveis (ex.: Galaxy S25).

## Recursos (v1.0)
- **Corte Direto:** pausa o carregamento da bateria imediatamente no nível atual e alimenta a placa diretamente via USB PD/PPS.
- **Corte por Percentual:** define qualquer limite entre 20% e 95% (com ajuste fino de 1% e atalhos 50%, 60%, 80%) para ativar o bypass automaticamente.
- **Monitor em segundo plano:** serviço leve com notificação fixa e botão rápido para desativar.
- **100% offline e sem telemetria.**

## Requisitos
- Aparelho Samsung com suporte a *Pause USB PD* (`pass_through`).
- Carregador USB Power Delivery (PD/PPS ≥ 25W).
- App **Shizuku** ativo e autorizado.
