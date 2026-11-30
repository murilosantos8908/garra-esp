# Garra hidráulica controlada pelo celular

Braço robótico com garra movido por **8 seringas com água** e **4 motores DC**, controlado
pelo **celular** através da rede Wi‑Fi criada por um **ESP32**. Sem internet, sem app de loja,
sem biblioteca extra e sem emendar fios.

<p align="center">
  <img src="docs/img/braco-vista-lateral.png" alt="Vista lateral do braço com as seringas" width="640"><br>
  <img src="docs/img/app-celular.png" alt="App de controle no celular" width="240">
</p>

```
Celular → Wi-Fi → ESP32 → Ponte H → Motor DC → Manivela → Seringa mestre → água → Seringa escrava → Junta
```

## Diagrama completo

<p align="center"><img src="docs/img/garra-completa.png" alt="Garra completa: ESP32 DevKit V1 no centro, uma ponte H L298N de cada lado com dois motores cada, fonte de 7 V nas trilhas da protoboard e o +5V da Ponte H 1 alimentando o VIN do ESP32"></p>

| Ligação | De → Para |
|---|---|
| Sinais Ponte H 1 | D32 → IN1 · D33 → IN2 · D25 → IN3 · D26 → IN4 |
| Sinais Ponte H 2 | D23 → IN1 · D22 → IN2 · D19 → IN3 · D18 → IN4 |
| Fonte 7 V | + → trilha + · − → trilha − |
| Pontes H | +12V → trilha + · GND → trilha − |
| ESP32 | GND → trilha − · VIN ← +5V da Ponte H 1 · 3V3 sem nada |
| Jumpers | ENA, ENB e "5V" no lugar nas duas pontes |

Detalhes e checklist no [capítulo 4](tutorial/04-ligacao-eletrica.md).

## Só tem 1 ponte H e 2 motores?

Comece pelo **[teste rápido](tutorial/00-teste-rapido.md)**: valida o código com metade das peças,
sem mudar nada no programa.

<p align="center"><img src="docs/img/teste-1-ponte-h.png" alt="Teste com 1 ponte H L298N e 2 motores" width="640"></p>

## Tutorial passo a passo

| # | Capítulo | O que você faz |
|---|---|---|
| 1 | [Materiais](tutorial/01-materiais.md) | Lista de compras completa |
| 2 | [Preparar a Arduino IDE](tutorial/02-arduino-ide.md) | Instalar a IDE, a placa ESP32 e o driver USB |
| 3 | [Gravar o firmware](tutorial/03-gravar-firmware.md) | Abrir, configurar e gravar o código no ESP32 |
| 4 | [Ligação elétrica](tutorial/04-ligacao-eletrica.md) | ESP32 + 2 pontes H L298N + 4 motores + fonte |
| 5 | [Hidráulica](tutorial/05-hidraulica.md) | Montar os pares de seringas sem bolhas |
| 6 | [Montagem mecânica](tutorial/06-montagem-mecanica.md) | Manivelas, estação de controle, braço, base e pinça |
| 7 | [App do celular](tutorial/07-app-celular.md) | Conectar, controlar e pôr o ícone na tela inicial |
| 8 | [Testes e calibração](tutorial/08-testes.md) | Testar uma etapa por vez |
| 9 | [Problemas comuns](tutorial/09-problemas.md) | Erros da IDE, do celular e da montagem |
| 10 | [Como funciona](tutorial/10-como-funciona.md) | Explicação para relatório e apresentação |

## Resumo rápido

| Motor | Ponte H | Pinos do ESP32 | Botões no app |
|---|---|---|---|
| Base | 1 (IN1/IN2) | 32 · 33 | Esquerda / Direita |
| Ombro | 1 (IN3/IN4) | 25 · 26 | Desce / Sobe |
| Cotovelo | 2 (IN1/IN2) | 23 · 22 | Recolhe / Estica |
| Garra | 2 (IN3/IN4) | 19 · 18 | Abre / Fecha |

- **Rede:** `Garra-gabriela`, senha `garra1234`, endereço **http://192.168.4.1**
- **Fonte:** 7 V, 2 A ou mais (o L298N perde ~2 V). O ESP32 recebe 5 V do borne +5V da Ponte H 1 no VIN, sem USB
- **Diagrama completo:** [`docs/img/garra-completa.png`](docs/img/garra-completa.png)
- **Código:** um arquivo só, [`firmware/garra_esp32/garra_esp32.ino`](firmware/garra_esp32/garra_esp32.ino)

## Estrutura do repositório

```
├── README.md
├── tutorial/                     ← teste rápido + 10 capítulos
├── firmware/garra_esp32/
│   └── garra_esp32.ino           ← ESP32, API Wi-Fi/Bluetooth e painel embutido
├── ControleGancho/               ← aplicativo Android e APK
├── ControleGanchoWeb/            ← painel web e servidor local Node.js
├── docs/                         ← diagramas e imagens
└── platformio.ini                ← configuração opcional do PlatformIO
```

## Controles adicionais

O firmware também atende ao aplicativo Android em `ControleGancho/` e ao painel de navegador em `ControleGanchoWeb/`:

- Wi-Fi: o ESP32 cria a rede `Garra-gabriela` (senha `garra1234`) e responde em `http://192.168.4.1`.
- Android: conecte-se à rede do ESP32 e use o endereço `192.168.4.1`, porta `80`; Bluetooth Classic também está disponível como `ESP32-Garra`.
- Painel web: execute `node server.mjs` dentro de `ControleGanchoWeb` em um computador conectado à rede do ESP32 e abra a URL indicada. Informe `192.168.4.1` e porta `80`.
- Protocolo HTTP: `/motor?i=1&s=150`, `/stop` e `/status`. Bluetooth aceita `1,150` e `stop`.
- Os motores 1 a 4 seguem a ordem Base, Ombro, Cotovelo e Garra. O app/painel agrupa 1+2 para subir/descer e 3+4 para abrir/fechar.

O site e o app mostram os valores PWM enviados ao firmware; não há sensores de posição. O firmware para após 1,2 s sem comandos de movimento e limita cada acionamento contínuo a 6 s; solte o controle e pressione novamente para continuar.

## Licença

Livre para copiar, modificar e usar em projetos escolares.
