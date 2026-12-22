# Info do Dispositivo

Aplicativo Android simples e leve que mostra as principais informações do seu aparelho — **sem pedir nenhuma permissão**.

Feito em Java puro, sem Gradle e sem bibliotecas externas: o APK final tem cerca de 21 KB.

## O que ele mostra

- **Aparelho** — modelo, fabricante, marca, dispositivo, hardware e placa
- **Sistema** — versão do Android + nível de API, One UI (em aparelhos Samsung), patch de segurança, kernel, banda base, bootloader, build, fingerprint e tempo ligado
- **Google Play Services** — versão instalada
- **Tela** — resolução real, densidade (dpi), taxa de atualização (Hz) e tamanho aproximado em polegadas
- **Processador e memória** — arquitetura (ABI), núcleos, RAM total e livre
- **Armazenamento** — total, livre e usado
- **Bateria** — porcentagem, estado, temperatura, voltagem e saúde

Visual escuro em cards, em português, com botões **Copiar tudo** e **Compartilhar** para enviar o relatório completo em texto.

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

O script gera `info-dispositivo-v1.apk` na raiz do projeto (dá para mudar com `OUTPUT=/outro/caminho.apk ./build.sh`), assinado com uma chave de debug gerada localmente (`debug.keystore`, criada na primeira execução e ignorada pelo git).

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

- Abas (Dispositivo, Sistema, Tela, Bateria, Sensores)
- Bateria ao vivo: ciclos, saúde e carregamento
- Sensores do aparelho e câmeras (MP, resolução)
- Rede: Wi-Fi, IP e operadora
- Teste de tela: pixels mortos, toque e Hz real

Contribuições são bem-vindas: abra uma issue ou um pull request.

## Licença

[MIT](LICENSE) — use, modifique e distribua livremente.
