# Solução de problemas

**O Play Protect recomenda verificar o app.**
O Google ainda não conhece esta versão. Isso é normal para um app novo de fora da Play Store. Toque na opção de verificar o app, e a instalação pode continuar depois da verificação.

**O Play Protect diz que o app foi bloqueado para proteger o dispositivo.**
Isso pode acontecer com o Orizuru 0.3.0 ou mais antigo, e com a [versão com a contagem de notificações](Instalação#a-versão-com-a-contagem-de-notificações). Use a versão normal, a partir da 0.3.1. Se ela também for bloqueada, [abra uma issue](https://github.com/Hiero/orizuru/issues).

**A barra não abre sobre algumas telas.**
O Android esconde barras assim na tela de bloqueio, nas configurações dele, em pedidos de permissão e em apps que pedem isso, como alguns apps de banco. É uma proteção, e o Orizuru não tenta contorná-la.

**O Android mostra "Configuração restrita", ou não dá para ativar uma permissão.**
O Android pode bloquear algumas permissões para apps que não foram instalados por uma loja. Abra a página do Android sobre o Orizuru (**Informações do app**), toque nos três pontos no alto, escolha **Permitir configurações restritas** e tente de novo.

**O sino não mostra nenhum número.**
Só a versão com a contagem de notificações mostra um. Nela, ou não há notificações para contar, ou o Orizuru não tem acesso às notificações. Veja [Como usar](Como-usar#notificações).

**A barra some depois de um tempo.**
Alguns celulares fecham apps em segundo plano para economizar bateria. Nas configurações do Android para o Orizuru, mude o uso da bateria para **Sem restrições**.

**O deslize volta em vez de abrir a barra.**
Comece em cima da alça. Acima e abaixo dela, a borda continua sendo do gesto Voltar do Android. Você pode deixar a alça mais comprida, movê-la ou torná-la mais visível em **Organizar a barra**.

**Outro painel lateral abre.**
O painel Edge da Samsung usa o mesmo lugar. Desative-o, ou coloque a alça do Orizuru do outro lado.

**A barra se desativou sozinha.**
Se ela parar várias vezes em dois minutos, fica desativada. Ative-a de novo nas configurações. Se continuar acontecendo, relate o problema.

**CPU, GPU ou temperatura mostram "–".**
O Porter não está em execução, o Orizuru não tem permissão nele, ou o seu celular não oferece essa leitura. Veja [Como usar](Como-usar#cpu-e-gpu-opcional).

**As cores não combinam com o papel de parede.**
Alguns celulares não informam aos apps as cores de um papel de parede definido em outro lugar. Defina-o pelo próprio Orizuru.

## Limites conhecidos

- Sem widgets, pontos de notificação ou perfil de trabalho. No lugar de pastas, há [categorias](Como-usar#categorias).
- Disponível em inglês e português do Brasil. [Você pode adicionar outro idioma](Traduzir).

## Relatar um problema

[Abra uma issue](https://github.com/Hiero/orizuru/issues) com o modelo do celular, a versão do Android e o que você fez. Se for um dobrável, diga em qual tela foi.
