# Política de Privacidade — MaxDoze

O **MaxDoze** é um utilitário gratuito e sem anúncios desenvolvido por **AMSI72**.

- **Sem coleta de dados:** o aplicativo não coleta, armazena externamente nem compartilha informações pessoais, identificadores de dispositivo ou telemetria.
- **Permissões utilizadas:**
  - **Shizuku / Depuração sem fio local (`127.0.0.1`) / Root:** usados exclusivamente para ler e alterar a configuração local `pass_through` (Bypass Charging / Pause USB PD) e consultar `dumpsys battery` no próprio aparelho. A permissão de rede (`INTERNET`) é usada apenas para conexão loopback `127.0.0.1` no modo ADB sem fio.
  - **Serviço em primeiro plano, Boot e Bateria sem restrições:** usados apenas para manter as regras automáticas de corte e o agendamento noturno funcionando de forma leve e orientada a eventos.
  - **Vibração:** usada para feedback tátil ponto a ponto nos seletores rotativos.

Contato: amsi72@111072.xyz
