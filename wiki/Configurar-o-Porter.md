# Configurar o Porter

[English](Setting-up-Porter)

Só é necessário para **CPU**, **GPU** e **Temperatura da CPU** na barra, e para **Dois toques bloqueiam o celular**. Todo o resto do Orizuru funciona sem ele.

O Android não deixa apps comuns fazerem essas coisas. O [Porter](https://porter.darken.eu) é um app separado e gratuito que pode dar esse acesso ao Orizuru. Não precisa de PC nem de root, só de Wi-Fi e de uns cinco minutos na primeira vez.

## 1. Instale o Porter

1. Abra a [página de versões do Porter](https://github.com/d4rken-org/porter/releases) no celular.
2. Em **Assets**, baixe o arquivo que começa com `porter-v` e termina com `.apk`. O Orizuru não precisa do que se chama `porter-compat`.
3. Abra o arquivo e permita a instalação se o Android pedir.

## 2. Ative a depuração por Wi-Fi

1. Abra as configurações do Android e depois **Sobre o telefone**. Na Samsung, abra também **Informações do software**.
2. Toque sete vezes em **Número da versão** (na Samsung, **Número de compilação**), até o Android dizer que você é um desenvolvedor. Ele pode pedir o seu PIN.
3. Volte às configurações e abra **Opções do desenvolvedor**. Elas costumam ficar bem no final ou em **Sistema**.
4. Ative **Depuração USB** e **Depuração por Wi-Fi** (em alguns celulares, **Depuração sem fio**). Permita a sua rede Wi-Fi se o Android pedir.

## 3. Pareie e inicie o Porter

1. Abra o Porter. Na parte de início por depuração por Wi-Fi, toque em **Pareamento** e permita as notificações.
2. Vá às **Opções do desenvolvedor**, toque no nome **Depuração por Wi-Fi** (não no botão de ativar) e depois em **Parear dispositivo com código de pareamento**. O Android mostra um código. Deixe essa janela aberta.
3. Puxe as notificações para baixo, abra a do Porter e digite o código nela.
4. Volte ao Porter e toque em **Iniciar**. Ele passa a dizer que está em execução.

## 4. Permita o Orizuru

1. Nas configurações do Orizuru, em **Com o Porter (opcional)**, toque em **Permitir o Orizuru no Porter** e confirme.
2. Abra **Organizar a barra** e adicione **CPU**, **GPU** ou **Temperatura da CPU**.
3. Se quiser, ative **Dois toques bloqueiam o celular**.

## Depois de reiniciar o celular

O Porter para quando o celular reinicia, as leituras mostram "–", e os dois toques não bloqueiam. Abra o Porter e toque em **Iniciar** de novo, com o Wi-Fi ligado. Não é preciso parear outra vez. As configurações do Porter também têm uma opção para ele iniciar sozinho, que não funciona em todos os celulares.

## Se algo não funcionar

- **O código não é aceito:** ele muda a cada vez. Feche a janela do Android, abra uma nova e digite o código novo enquanto ela estiver aberta.
- **O Porter não pergunta mais sobre o Orizuru:** abra **Aplicativos** no Porter e ative o Orizuru ali.
- **Só a GPU mostra "–":** essa leitura precisa de um chip Qualcomm Snapdragon.
- **Outras dúvidas sobre o Porter:** veja [o guia dele](https://porter.darken.eu/setup) e [a página de ajuda](https://porter.darken.eu/troubleshooting).

## Bom saber

O acesso de depuração é poderoso. No Porter, permita apenas apps em que você confia, e nunca passe um código de pareamento a ninguém. O Orizuru só o usa para [um conjunto fixo de leituras e para desligar a tela](Privacidade-e-permissões). Alguns apps, como alguns de banco, não gostam das opções do desenvolvedor ativadas. Se um deles reclamar, desative-as de novo. As leituras param, e o resto do Orizuru continua funcionando.
