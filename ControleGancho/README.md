# Controle Gancho Hidráulico

Controle Android em retrato para o firmware em `../firmware/garra_esp32/garra_esp32.ino`. O pacote é `br.com.ganchohidraulico.controle`. O APK de debug requer Android 6.0 ou posterior.

## Instalação

Copie [ControleGancho-debug.apk](ControleGancho-debug.apk) para o celular e abra o arquivo. Autorize a instalação por esse aplicativo de arquivos se o Android solicitar. Com depuração USB habilitada, também é possível instalar com `adb install -r ControleGancho-debug.apk`.

## Conectar por Wi-Fi

1. Conecte o telefone à rede Wi-Fi `Garra-gabriela` (senha `garra1234`), criada pelo ESP32.
2. Use o endereço `192.168.4.1` e a porta `80` (padrão preenchido no app).
3. No aplicativo, selecione **Wi-Fi**, informe o IPv4 e a porta. O campo aceita, por exemplo, `192.168.4.1` ou `http://192.168.4.1`. Use a porta 80 se manteve a configuração do firmware.
4. Toque em **Testar conexão**. O aplicativo lê `/status` e solicita uma parada inicial. Após a confirmação, os controles ficam disponíveis. O painel **Motores** consulta periodicamente as quatro velocidades PWM informadas pelo firmware.

## Parear por Bluetooth Classic

1. Ligue o ESP32 e abra as configurações de Bluetooth do telefone. Em **Parear novo dispositivo**, escolha **ESP32-Garra** e conclua o pareamento.
2. No aplicativo, selecione **Bluetooth** e **Selecionar dispositivo pareado**. Conceda acesso a dispositivos próximos quando solicitado.
3. Selecione o nome e confira o endereço do dispositivo. Toque em **Conectar via Bluetooth**. A conexão usa o perfil serial SPP. A resposta `OK stop` habilita o movimento.
4. O painel mostra as últimas velocidades confirmadas pelo dispositivo. O firmware disponibiliza a leitura periódica de status somente pelo Wi-Fi.

## Operação

Escolha a velocidade no slider ou use 25%, 50%, 75% e 100%, equivalentes a 64, 128, 191 e 255. Na tabela, **V** representa o valor selecionado.

| Botão | Motor 1 | Motor 2 | Motor 3 | Motor 4 |
|---|---:|---:|---:|---:|
| SUBIR | +V | +V | — | — |
| DESCER | −V | −V | — | — |
| ABRIR | — | — | +V | −V |
| FECHAR | — | — | −V | +V |
| PARADA DE EMERGÊNCIA | 0 | 0 | 0 | 0 |

O traço indica que o comando atua no outro par. Mantenha um botão pressionado para repetir o movimento a cada aproximadamente 300 ms. Soltar, arrastar o dedo para fora ou acrescentar outro dedo interrompe a repetição e solicita a parada dos quatro motores. Sair da tela encerra a sessão e tenta parar. Ao retornar, conecte novamente.

**A parada pelo aplicativo depende do enlace.** O botão vermelho cancela a repetição assim que é pressionado. O envio de parada aguarda uma operação de comunicação já em andamento. A confirmação indica que o ESP32 informou saída zero. O firmware não mede a imobilidade mecânica. Se o enlace cair, o ESP32 zera as saídas após 1,2 s sem comandos de movimento e também limita cada acionamento contínuo a 6 s. Opere com um único controlador por vez.

## Protocolo

| Ação | Wi-Fi HTTP GET | Bluetooth Classic |
|---|---|---|
| Motor 1 a +150 | `/motor?i=1&s=150` | `1,150` |
| Motor 2 a −150 | `/motor?i=2&s=-150` | `2,-150` |
| Motor 3 a +150 | `/motor?i=3&s=150` | `3,150` |
| Motor 4 a −150 | `/motor?i=4&s=-150` | `4,-150` |
| Parar todos | `/stop` | `stop` |
| Ler quatro velocidades | `/status` | Indisponível no firmware |

Cada comando Bluetooth termina em LF (\n). As requisições HTTP usam o IP e a porta informados. O firmware responde ao movimento com `OK motor N velocidade S` e ao status com quatro linhas no formato `motor1=0`.

## Compilação

O projeto usa Java e componentes nativos do Android. Abra esta pasta no Android Studio como projeto Gradle. O APK entregue foi gerado diretamente com as ferramentas do SDK pelo script PowerShell abaixo. Essa opção funciona offline com JDK 21, Android SDK Platform 36 e Build Tools 36.1.0 instalados.

```powershell
.\build-debug.ps1 -Sdk 'C:\Temp\Android\sdk' -Jdk 'C:\Program Files\Android\Android Studio\jbr'
```

O script compila as classes, gera o DEX, empacota, alinha e assina o APK e verifica a assinatura. A chave de debug local fica em `build/debug.keystore`. A saída é `ControleGancho-debug.apk`.

Os arquivos em `src/main/java/br/com/ganchohidraulico/controle/` separam a tela (`MainActivity`), os transportes (`WifiLink` e `BluetoothLink`), o controlador (`MotorController`), a invalidação dos movimentos (`SafetyManager`) e a leitura de velocidades (`MotorStatus`).
