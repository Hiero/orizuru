# Privacidade e permissões

**O Orizuru não tem permissão de internet.** Ele não consegue enviar nada a lugar nenhum. Não há anúncios, contas nem estatísticas.

## O que é pedido a você

| Permissão | Por quê | É necessária? |
|---|---|---|
| Sobrepor a outros apps | Mostra a alça e a barra sobre outros apps | Só para a barra |
| Acesso ao uso | Sugere os apps que você mais usou nos últimos 30 dias, durante a configuração | Opcional. Você pode retirá-la depois. |
| Acesso às notificações | Mostra o número de notificações na barra | Opcional, e só na [versão com a contagem de notificações](Instalação#a-versão-com-a-contagem-de-notificações) |
| Porter | Lê o uso da CPU e da GPU e a temperatura da CPU, e desliga a tela se você quiser bloquear o celular com dois toques | Opcional |

## O que o Android concede sem perguntar

- Funcionar em segundo plano, para a barra continuar disponível, e iniciar com o celular
- Definir o papel de parede
- Abrir as notificações com um deslize
- Pedir ao Android para desinstalar um app. O Android sempre pergunta a você antes.

O Orizuru não usa um serviço de acessibilidade, então não consegue ler o que está na sua tela.

## Mais detalhes

- O acesso às notificações do Android permitiria a um app ler e responder às suas notificações. A versão normal do Orizuru não pode pedi-lo. A outra só as conta, enquanto a barra está aberta. Ele não olha o texto delas, não as guarda e não as altera.
- As leituras da barra só são feitas enquanto ela está aberta.
- A parte que funciona pelo Porter devolve um conjunto fixo de leituras e pode desligar a tela. Ela não aceita outros comandos.
- Você escolhe os papéis de parede na página de fotos do próprio Android, então o Orizuru só vê a imagem que você escolher.
- Um arquivo de layout salvo contém os nomes dos apps da sua gaveta e da sua barra. Lembre-se disso antes de compartilhar um.
