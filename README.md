# Info do Dispositivo

Aplicativo Android simples e leve que mostra as principais informações do seu aparelho — **sem pedir nenhuma permissão**.

Feito em Java puro, sem Gradle e sem bibliotecas externas: o APK final tem cerca de 25 KB.

## O que ele mostra

Interface em **abas**: Dispositivo, Sistema, Tela, Bateria e Sensores.

- **Dispositivo** — modelo, fabricante, marca, dispositivo, hardware e placa; processador (ABI, núcleos), RAM, armazenamento e **câmeras** (quantidade, frontal/traseira, megapixels, resolução e flash)
- **Sistema** — versão do Android + nível de API, One UI (em aparelhos Samsung), patch de segurança, kernel, Google Play Services, banda base, bootloader, build, fingerprint, tempo ligado e **rede** (operadora e IPs locais; SSID/sinal aparecem como “requer permissão”, sem pedir nada)
- **Tela** — resolução real, densidade (dpi), taxa de atualização (Hz), modos suportados, tamanho aproximado e **teste de tela** com cores em tela cheia para procurar pixel morto e manchas
- **Bateria ao vivo** — porcentagem, estado, carregando ou não, **ciclos** (Android 14+, quando o aparelho informa), saúde, temperatura, voltagem, tecnologia, corrente e energia restante, atualizando em tempo real
- **Sensores** — lista completa dos sensores do aparelho, com tipo, fabricante e consumo

Visual escuro em cards, em português, com botões **Copiar tudo** e **Compartilhar** para enviar o relatório completo em texto.

## Novidades da v2.0

- Abas Dispositivo, Sistema, Tela, Bateria e Sensores
- Bateria ao vivo, com ciclos, corrente e energia restante
- Câmeras com megapixels e resolução
- Rede: operadora e IPs locais, sem permissão
- Teste de tela com cores em tela cheia
- Continua com **zero permissões**

## Zero permissões

O app não declara nenhuma permissão no `AndroidManifest.xml`. Todas as informações exibidas são públicas do sistema Android — qualquer app pode lê-las. Dados pessoais ou sensíveis (contatos, localização, câmera, IMEI, número de série) **não** são acessados.

## Como instalar

1. Baixe o APK na aba **Releases** deste repositório (ou compile você mesmo, abaixo).
2. Abra o arquivo no celular e permita “instalar apps desconhecidos” para o app que abrir o arquivo (Arquivos/Chrome), quando o Android pedir.
3. Toque em **Instalar**. Como é um APK assinado com chave de debug (sideload), o Play Protect pode pedir confirmação — é só confirmar.

Requer Android 8.0 (API 26) ou superior.

## Como compilar

O build é manual, sem Gradle: `javac` + `d8` + `aapt2` + `zipalign` + `apksigner`.

Pré-requisitos:

- JDK 17
- Android SDK com **platform android-34** e **build-tools 34**

```bash
git clone https://github.com/elt7/info-do-dispositivo.git
cd info-do-dispositivo

# aponte para o seu JDK e SDK (ou deixe os padrões)
export JAVA_HOME=/caminho/para/o/jdk-17
export ANDROID_HOME=/caminho/para/o/android-sdk

./build.sh
```

O script gera `info-dispositivo-v2.apk` na raiz do projeto (dá para mudar com `OUTPUT=/outro/caminho.apk ./build.sh`), assinado com uma chave de debug gerada localmente (`debug.keystore`, criada na primeira execução e ignorada pelo git).

> Se existir uma pasta `tools/` local com `tools/jdk` e `tools/sdk`, o script usa ela automaticamente quando `JAVA_HOME`/`ANDROID_HOME` não estão definidos.

## Estrutura do projeto

```
.
├── app/
│   ├── AndroidManifest.xml
│   ├── res/                       # ícone do app
│   └── src/com/diego/infodispositivo/
│       └── MainActivity.java      # todo o app, um único arquivo
├── build.sh                       # build manual, sem Gradle
├── LICENSE
└── README.md
```

## Ideias para próximas versões

- Teste de toque (multitoque) e Hz medido em tempo real
- Gráfico de bateria ao longo do tempo
- Exportar relatório em PDF

Contribuições são bem-vindas: abra uma issue ou um pull request.

## Licença

[MIT](LICENSE) — use, modifique e distribua livremente.
