# Controle Gancho Hidráulico

Painel web em português para o firmware em `../firmware/garra_esp32/garra_esp32.ino`. Use Node.js 22 ou superior em um computador conectado à rede Wi-Fi do ESP32. O projeto usa apenas módulos nativos.

## Executar

Conecte o computador à rede `Garra-gabriela` (senha `garra1234`). Na pasta ControleGanchoWeb, execute:

```sh
node server.mjs
```

Abra http://localhost:8080 no computador. No celular ou tablet, abra **http://IP_DO_COMPUTADOR:8080**. No Windows, consulte o IPv4 do adaptador Wi-Fi com `ipconfig`. Se necessário, permita acesso TCP à porta 8080 pelo firewall na rede privada. A rede precisa permitir comunicação entre os dispositivos.

1. O ESP32 cria a rede própria `Garra-gabriela`; o endereço do firmware é `192.168.4.1`.
2. No painel, informe `192.168.4.1` como **IP do ESP32** e porta `80`.
3. Selecione **Testar conexão**. O servidor envia /stop, lê /status e assume o controle daquele endereço. Use um operador por vez. Outro teste no mesmo servidor invalida a sessão anterior.
4. Ajuste a velocidade (0 a 255). Na primeira tentativa, leia e confirme o alerta. Pressione o controle novamente e segure para mover. Também é possível manter Espaço ou Enter pressionado em um controle com foco.
5. Soltar, arrastar para fora, cancelar o toque ou perder o foco solicita parada geral. A parada de emergência funciona inclusive antes de testar a conexão, desde que haja um endereço válido.

## Produção e hospedagem

```sh
node build.mjs
node dist/server.mjs
```

O diretório **dist/** contém o servidor e a interface completa em **public/**. Copie a pasta inteira para uma máquina com Node.js na rede do equipamento e execute o servidor. A porta do painel pode ser configurada pela variável de ambiente PORT (padrão 8080).

O navegador fala com a mesma origem que serve a página. O servidor local converte essas chamadas em GET HTTP ao ESP32. Isso resolve CORS sem mudar o firmware. Hospedar apenas os arquivos estáticos não fornece a API. A configuração entregue usa HTTP em LAN de confiança e aceita destinos IPv4 privados (10/8, 172.16/12 e 192.168/16). Qualquer pessoa com acesso ao painel nessa rede pode comandar o equipamento.

## Comandos e segurança

| Movimento | Primeiro motor | Segundo motor |
| --- | --- | --- |
| Subir | 1 positivo | 2 positivo |
| Descer | 1 negativo | 2 negativo |
| Abrir | 3 positivo | 4 negativo |
| Fechar | 3 negativo | 4 positivo |

Durante a pressão, cada ciclo envia dois GETs /motor?i=N&s=V em sequência, aproximadamente a cada 300 ms, sem acumular ciclos em conexões lentas. O painel permite uma direção por vez porque /stop interrompe todos os motores. Uma sequência por sessão descarta pulsos antigos que chegam após a soltura. Se houver um comando em trânsito, o servidor repete /stop após sua conclusão.

O painel lê /status periodicamente e exibe os quatro valores assinados informados pelo firmware. Esses valores representam o comando PWM aplicado, sem medição mecânica. A perda de comunicação interrompe a repetição e solicita /stop. A saída da página usa uma requisição com keepalive. Queda de energia, encerramento do navegador ou perda de Wi-Fi podem impedir a entrega. Nesse caso, o firmware mantém sua proteção de cinco segundos após o último comando válido. O botão na tela depende da rede e não substitui uma parada física de emergência.

## Organização e verificação

- src/index.html, style.css e interface.js compõem a interface.
- src/http.js trata as requisições ao servidor.
- src/motion.js controla os pulsos durante a pressão.
- src/safety.js trata eventos de ponteiro, teclado e ciclo de vida.
- src/status.js interpreta e atualiza as leituras.
- server.mjs encaminha comandos e coordena paradas.
- Execute `node --test tests.mjs` para verificar o protocolo e o controle com respostas simuladas, sem acionar motores físicos.
