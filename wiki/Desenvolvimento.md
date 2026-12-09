# Desenvolvimento

## Compilar

Você precisa do JDK 21 e do SDK do Android (plataforma 35). Defina `ANDROID_HOME` com o caminho do SDK, ou coloque `sdk.dir=` em `local.properties`.

```sh
git clone https://github.com/Hiero/orizuru
cd orizuru
./gradlew testStandardDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/standard/debug/app-standard-debug.apk
```

Um APK compilado por você tem uma assinatura diferente da das versões publicadas, então salve o seu layout e desinstale antes a versão publicada.

Isso compila duas versões: `standard`, e `counter`, com a [contagem de notificações](Instalação#a-versão-com-a-contagem-de-notificações).

## Como funciona

- **A tela inicial e a gaveta** são uma só activity, `HomeActivity`. Ela mesma trata as mudanças de tamanho, então uma gaveta aberta continua aberta ao dobrar.
- **A barra** é uma janela de "sobrepor a outros apps" que pertence ao `BarService`.
- **`Placement`** decide onde tudo fica. Ele mede em dp a partir de baixo e do lado escolhido, nunca em porcentagem, para que as duas telas pareçam iguais.
- **`Screens`** aprende o tamanho de cada tela quando a vê. Dois formatos indicam um dobrável.
- **`Framing`** encontra a parte importante de uma imagem, e **`Tones`** cria cores legíveis a partir dela.
- **`ReadingsService`** funciona pelo Porter e devolve as leituras de CPU e GPU e pode desligar a tela.
- **Os textos** ficam em `app/src/main/res/values/strings.xml`, com um arquivo para cada tradução. Veja [Traduzir](Traduzir).

O `CLAUDE.md` tem as regras que o código segue e os motivos delas (em inglês).

## Contribuir

Issues e pull requests são bem-vindos, principalmente de quem usa outros dobráveis. Diga em qual celular você testou. As partes sem código do Android têm testes unitários; mantenha-os passando.
