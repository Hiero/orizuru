# Traduzir

Todos os textos do app ficam em um só arquivo. Um idioma novo é só mais um arquivo, e nenhum código precisa mudar.

## Adicionar um idioma

1. Copie [`app/src/main/res/values/strings.xml`](https://github.com/Hiero/orizuru/blob/main/app/src/main/res/values/strings.xml) para uma pasta do seu idioma, ao lado da original:

   | Idioma | Pasta |
   |---|---|
   | Alemão | `values-de` |
   | Francês | `values-fr` |
   | Português do Brasil | `values-pt-rBR` (uma região leva um `r` antes) |

2. Traduza o que está entre as tags. As notas no arquivo, em inglês, dizem onde um texto aparece e quando ele precisa ser curto.

   ```xml
   <string name="choose_apps">Choose apps</string>
   <string name="choose_apps">Escolher apps</string>
   ```

3. Abra um pull request. Se você não usa Git, [abra uma issue](https://github.com/Hiero/orizuru/issues) e anexe o arquivo.

Não é preciso traduzir tudo. As linhas que você deixar de fora aparecem em inglês.

## Regras

- Mantenha o `name` e os marcadores como `%1$s` e `%1$d`. Eles podem mudar de lugar na frase.
- Escreva `\'` para um apóstrofo, `\n` para uma nova linha e `&amp;` para &.
- Os `plurals` têm um texto para cada forma de que o idioma precisa: `zero`, `one`, `two`, `few`, `many`, `other`. `other` é sempre necessário.
- Para o que fica nas configurações do Android, use as palavras que o Android usa no seu idioma.

## Conferir

```sh
./gradlew testStandardDebugUnitTest assembleDebug
```

Os testes apontam cada texto com nome errado, marcador faltando ou forma de plural faltando. Eles também rodam em todo pull request, então você pode deixar isso com o GitHub.

Depois disso, o seu idioma aparece sozinho nas configurações do Android, em **Idiomas do app**, onde você pode testá-lo sem mudar o idioma do celular.

## A wiki e o site

São opcionais. As páginas ficam em `wiki/` e `site/`; as em português mostram como fazer.
