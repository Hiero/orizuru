# Como usar

## Tela inicial

| Faça isto | Para |
|---|---|
| Deslizar para cima | abrir a gaveta |
| Deslizar para baixo | abrir as notificações |
| Deslizar para a esquerda ou a direita | abrir um app, se você [escolheu um](#deslizar-para-o-lado-opcional) |
| Tocar duas vezes em um lugar vazio | bloquear o celular, se você [ativou isso](#dois-toques-para-bloquear-opcional) |
| Segurar um lugar vazio | mudar o papel de parede, a barra, a gaveta ou as configurações |
| Deslizar a partir da alça, na borda | abrir a barra |

### Favoritos (opcional)

Até cinco apps podem ficar à espera na tela inicial. Abra **Apps na tela inicial** nas configurações e escolha quando mostrá-los:

- **Nunca:** a tela inicial continua vazia. É assim que o Orizuru começa.
- **Ao desbloquear:** eles aparecem quando você vê a tela inicial pela primeira vez depois de desbloquear, e somem após uns cinco segundos.
- **Sempre:** eles ficam lá.

Segure um deles para movê-lo, removê-lo ou abrir as informações do app. Eles ficam onde a gaveta abre, no mesmo lugar nas duas telas.

### Deslizar para o lado (opcional)

Escolha um app em **Deslizar para o lado abre um app** nas configurações. Deslizar para a esquerda ou a direita na tela inicial vazia passa a abrir esse app. Para desativar, desmarque o app.

### Dois toques para bloquear (opcional)

Ative **Dois toques bloqueiam o celular** nas configurações. Isso precisa do [Porter](Configurar-o-Porter), porque o Android não deixa apps comuns fazerem isso sem pedir o seu PIN depois. Assim, a sua digital continua funcionando.

Para acordar o celular com dois toques, procure essa opção nas configurações do próprio Android. Apps não conseguem fazer isso.

## Gaveta

- Ela mostra só os apps que você escolheu. **Pesquisar todos os apps** encontra qualquer app do celular.
- **Segure um app e mova-o** para mudar o lugar dele.
- **Segure um app sem mover** para ver as opções, como remover da gaveta, adicionar à barra ou desinstalar.
- Puxe a gaveta para baixo para fechá-la.

Escolha os apps nas configurações, em **Escolher apps**. O botão no alto, à direita, alterna entre lista e blocos.

### Categorias

As categorias agrupam os apps da gaveta, como pastas. Elas ficam em uma fileira acima da pesquisa, que só aparece depois que você cria uma.

- **Criar:** segure um app, depois toque em **Mover para uma categoria** e **Nova categoria**. Ou abra **Categorias** nas configurações. Na mesma página, marque os apps que ficam nela; um app de outra categoria passa para esta.
- **Mover um app:** arraste-o até uma categoria, segure-o e escolha **Mover para uma categoria**, ou marque-o na página da categoria (segure a categoria e depois **Alterar**).
- **Trocar:** toque em uma categoria, ou deslize os apps para o lado.
- **Alterar:** segure uma categoria para mudar o nome, mostrar um ícone no lugar do nome ou movê-la. A primeira também pode ser alterada, mas continua sendo a primeira.
- **Excluir:** segure a categoria, escolha **Alterar** e depois **Excluir a categoria**. Os apps dela continuam na gaveta.

A primeira, **Principal**, mostra os apps sem categoria. Se você preferir ver todos os apps nela e usar as outras como filtros, ative **Mostrar todos os apps nela** em **Categorias**. Ela passa a se chamar **Todos**, a menos que você tenha dado outro nome.

Um app pode estar em uma categoria. A pesquisa sempre encontra todos os apps.

## Barra

Deslize a partir da alça, uma linha fina na borda da tela. Funciona sobre outros apps. Toque fora da barra para fechá-la.

Segure algo na barra, ou abra **Organizar a barra** nas configurações, para mudar:

- **Itens:** apps, relógio, bateria, RAM, velocidade da rede, armazenamento livre, notificações, lanterna, volume, gaveta de apps e separadores. Arraste-os para a ordem que quiser.
- **Alça:** borda esquerda ou direita, altura, comprimento e visibilidade
- **Apps antes de rolar:** com mais apps do que isso, só os apps rolam. O resto fica no lugar.
- **Cor:** a do seu papel de parede, ou uma que você escolher
- **Cores dos números:** a bateria, a CPU, a GPU e as temperaturas mudam de cor nos limites que você definir

### Notificações

O sino abre as notificações. Para ver quantas são, você precisa da [versão com a contagem de notificações](Instalação#a-versão-com-a-contagem-de-notificações). Nela, abra **Contar as notificações** nas configurações e permita o Orizuru na página do Android. As permanentes, como um download em andamento, não são contadas.

## Papel de parede

1. Abra **Escolher um papel de parede** nas configurações. Diga se é para a tela inicial, a de bloqueio ou ambas, e escolha uma imagem.
2. O Orizuru procura a parte importante e a enquadra nas suas telas. Se ele errar, arraste a prévia ou use dois dedos para ampliar.
3. Toque em **Definir papel de parede**. Logo acima, você ainda pode mudar onde a imagem será usada.

Em um dobrável você vê as duas telas e, abaixo delas, a imagem inteira, onde pode tocar no que mais importa. Se faltar uma, o seu celular não a informa aos apps enquanto ela está desligada. Dobre ou desdobre o celular uma vez, e o Orizuru aprende o tamanho dela. Os dobráveis da Samsung guardam uma imagem para cada tela, então você pode ajustar cada uma. Nos outros, a tela externa mostra o meio da mesma imagem, e as duas se movem juntas.

As cores do Orizuru acompanham o papel de parede. O resto do celular mantém as cores dele.

## CPU e GPU (opcional)

O Android não deixa apps comuns lerem esses valores. O Orizuru pode obtê-los pelo [Porter](https://github.com/d4rken-org/porter), um app separado:

1. Instale o Porter e inicie-o. [Configurar o Porter](Configurar-o-Porter) mostra cada passo.
2. Nas configurações do Orizuru, em **Com o Porter (opcional)**, permita o Orizuru no Porter.
3. Adicione **CPU**, **GPU** ou **Temperatura da CPU** à barra.

Depois que o celular reinicia, pode ser preciso iniciar o Porter de novo. Até lá, esses itens mostram "–". A leitura da GPU precisa de um chip Qualcomm Snapdragon. Todo o resto funciona sem o Porter.
