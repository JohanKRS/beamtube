# BeamTube | Fluidez e navegação na TV

Base de comparação `f3cf0c6`, versão 1.0.31 (55). A versão 1.0.32 (56) chega pelo Obtainium. As mudanças estão no cliente Android. As bibliotecas de terceiros e o serviço do controle permanecem como estavam.

## O que verificar primeiro

1. Abra uma lista com pelo menos 60 vídeos. No segundo vídeo da primeira linha, desça 12 vezes e suba seis vezes. Em quatro colunas, o foco deve terminar no vídeo 26. OK deve abrir esse vídeo. Repita segurando a seta e invertendo a direção. Confira se o foco permanece na mesma coluna.
2. Com a primeira linha fora da tela, abra um canal ou uma playlist e volte. Confira a miniatura, o título e a coluna de origem. Se o item saiu da lista, procure uma opção válida. Ao trocar de aba pelo menu, o foco deve ficar no menu.
3. No modo convidado, comece no teclado. Com o foco em “a”, pressione Direita duas vezes e Baixo duas vezes. A tecla “o” deve ficar destacada. Na busca, teste também a palavra `clear`, a limpeza, uma sugestão, uma página sem resultados visíveis e uma nova tentativa depois de interromper a rede.
4. Em Ajustes, alterne entre Direita e Esquerda. Cada toque pula uma seção com opções. Teste também uma sequência de toques um pouco antes de cada mudança de foco. O último destino precisa sobreviver a uma resposta atrasada da linha anterior. Segurar não deve alterar uma preferência. Confira a volta de uma tela secundária e o que acontece ao recolher a lista de destinos para salvar.
5. No player, avance sem confirmar e pressione Voltar. A posição original deve ser preservada. Faça isso com a barra sozinha e com todos os controles. Desça até os próximos vídeos, avance 40 posições e volte. Subir deve recuperar o botão de origem.
6. Teste com conta de teste, sem rede e com a rede de volta. Verifique se há só uma ação por OK, se a tentativa mantém a opção de histórico e se uma faixa com erro pode ceder lugar à próxima. Para alterar inscrições ou listas, use conteúdo de teste.

## Mover na própria playlist da TV

Abra **Assistir mais tarde** ou outra playlist sua. Segure **OK** no vídeo que quer mover e solte. Escolha **Reordenar** no menu. O vídeo já fica selecionado na mesma grade de quatro colunas. A posição de cada vídeo aparece na miniatura. A opção só aparece depois de sincronizar a lista da conta. No celular e no tablet, continue arrastando o vídeo.

| Situação | Setas | OK | Voltar |
| --- | --- | --- | --- |
| Menu do OK longo | Escolhem uma opção | Em **Reordenar**, pega o vídeo que abriu o menu | Fecha o menu e retorna ao vídeo |
| Movendo | Esquerda e Direita mudam de coluna. Cima e Baixo mudam de fileira. | Confirma a posição na conta | Cancela a prévia e retorna à origem |
| Depois de confirmar ou cancelar | Navegam a partir do vídeo movido | Pode pegar outro vídeo | Encerra a edição |

1. Pegue o segundo vídeo. Baixo e Direita devem levar à posição 7. Confira o símbolo de movimento, a posição indicada no cabeçalho e a ordem dos outros vídeos. Voltar deve devolver o vídeo ao lugar original.
2. Repita e confirme. O foco deve continuar no mesmo vídeo. Repita com a seta segurada e com uma última linha incompleta. A seta lateral na borda não pula de linha. Se faltar a coluna ao descer, o destino será o último vídeo da nova linha.
3. Pegue o primeiro vídeo e confirme logo após as setas. A mudança do primeiro item não deve devolver o foco ao topo. Confira também a chegada de outra página durante o movimento.
4. Cada confirmação que altera a ordem envia um movimento. O botão **Pronto** sai da edição. Em caso de recusa, confira o aviso e a ordem após a atualização. Confirme a sincronização em outro aparelho com a mesma conta de teste.

A prévia consulta índices só quando a grade precisa deles. A cada seta, o aplicativo evita copiar a playlist e gravar na conta. Se uma atualização trocar a origem ou o destino, o movimento perde a validade. A mesma proteção vale se o Android cancelar a soltura da tecla.

Com duas cópias de um vídeo, mova a segunda para antes da primeira. Depois pegue outro vídeo e coloque-o antes da segunda cópia. Ao confirmar, o aplicativo verifica o trecho da lista até as posições necessárias para identificar as entradas repetidas. Se a ordem não conferir ou faltar uma identificação, a TV avisa e pede a lista atualizada. Confira em uma conta de teste, inclusive na passagem entre páginas.

### Playlists longas e carregamento das capas

Em uma lista de teste com 150 vídeos, leve o segundo à posição 7 e confirme. Pegue-o de novo e avance com a seta para baixo. Passe pelas posições 55 e 103, aguarde a próxima página e siga até a última linha. Ao descer de uma coluna sem correspondente na linha final, o destino é o vídeo 150. Pressione Voltar. A grade deve mostrar novamente a posição 7 com o contorno no mesmo vídeo. Confirme um movimento e navegue para outra fileira. Quando chegarem mais itens, o foco deve permanecer no cartão atual.

A posição da grade acompanha a prévia e o cancelamento na mesma medição. O botão OK consulta os vídeos atuais sem recriar a ação de cada cartão a cada página. No ensaio controlado de 21 etapas após entrar no modo de edição, a função que monta cada cartão passou de 232 para 168 execuções em larguras de 800 e 960 dp, e de 240 para 168 em 1.280 dp. As contagens comparam a tela da playlist em `e4631e1` e a revisão seguinte. Não medem tempo de tela ou quadros por segundo.

As imagens visíveis continuam usando o Coil. Enquanto um vídeo está selecionado para mover, suspendemos os pedidos antecipados porque as posições da prévia são temporárias. A fila de quatro pedidos roda em segundo plano e verifica se o grupo continua ativo antes de começar outro download. Esse controle vale também para as listas no celular e para o preparo das abas.

Na TV 14 emulada, uma versão intermediária da grade registrou duas esperas de mais de cinco segundos por eventos de tecla sob carga alta. Uma amostra de pilha mostrou o desenho da tela e a outra mostrou a fila de miniaturas liberando uma vaga na thread principal. Com carga menor, o mesmo APK e o piloto com a fila em segundo plano completaram 151 comandos cada. Em outra rodada no Android TV 14, a grade passou pelas posições 55 e 103 com 24 toques individuais. Com 12 descidas injetadas de uma só vez ao carregar a próxima página e a CPU do emulador sob carga alta, houve uma espera de mais de cinco segundos. Na 1.0.32, a partir do menu do OK longo, o teste de 12 descidas no mesmo quadro chegou à posição 55 e o Android registrou 5.010 ms de espera por uma tecla, com a CPU em 100%. O processo foi encerrado. Em um novo processo, 24 descidas individuais chegaram à posição 103. Cancelar voltou ao vídeo 2 e o OK curto abriu esse vídeo sem mudar a lista. Esses ensaios não isolam a causa dos travamentos. Repetir no aparelho físico com rede e listas reais antes de concluir que as pausas desapareceram.

### Contorno depois de sair de Reordenar

Na revisão `655bb45`, o Android mantinha o foco e OK abria o vídeo certo, mas a borda sumia ao encerrar a edição. A preparação de vídeo voltava a ficar ativa e a tela criava outro objeto para desenhar o foco. O Android podia manter o cartão selecionado sem repetir o aviso de foco.

Agora o desenho acompanha o cartão enquanto ele continuar na tela. A troca do vídeo a preparar, inclusive a pausa na edição, ocorre à parte. Dois testes em `TvPlaylistGridTest` desenham a tela e procuram a cor do contorno nas duas laterais. Para reproduzir, mova o vídeo 2 até a posição 7, confirme e saia com Voltar. O vídeo 2 deve continuar destacado na posição 7. Em outra lista, pegue o segundo vídeo, desça 22 fileiras e aperte Voltar duas vezes. O destaque deve continuar na posição 2 e a lista deve permanecer intacta.

### Remover um vídeo sem pular de fileira

Em uma playlist de teste, segure OK no vídeo 14 e escolha **Tirar desta playlist**. O vídeo 15 deve ficar no mesmo lugar, com a borda de foco. Repita na última coluna. O primeiro vídeo da próxima fileira deve preencher a vaga. O teste `TvRemoveFocusTest` confere a posição na tela da própria playlist e o destino da seta seguinte.

## Relacionados e o histórico de pesquisa

O menu de um vídeo já podia iniciar uma busca por assunto antes da escolha de “Vídeos relacionados”. O player da TV também buscava pelo título ao criar a fileira de sugestões. Usar a sessão de pesquisa normal permitia que essas consultas aparecessem no histórico da conta.

A revisão usa um cliente separado para essas buscas automáticas. Ele envia ao YouTube o texto, o idioma, a região e os filtros necessários. Os pedidos saem sem autorização da conta, sem cookies e sem o identificador do visitante da sessão. A continuação da pesquisa usa o mesmo cliente. Uma recusa não provoca outra tentativa com o login. Os resultados podem ser diferentes dos personalizados. A página do vídeo e as recomendações normais continuam podendo usar a conta.

Para conferir, use uma conta de teste com o histórico de pesquisa ativo. Anote as consultas recentes no YouTube. Abra um menu e feche. Em outro vídeo, entre em Relacionados, altere a duração e avance até a próxima página. Depois abra a fileira do player. Confira o histórico em outro aparelho após a sincronização. Não deve aparecer uma consulta pelo título ou pelo assunto. Compare com uma busca digitada de propósito. A revisão preserva o histórico anterior, as pesquisas manuais e as preferências de reprodução.

Os testes locais verificam cabeçalhos, corpo, filtros, paginação e falhas com respostas simuladas. Eles não verificam a atividade gravada nos servidores do YouTube. O serviço recebe o texto e pode identificar a conexão de rede.

## Onde mudar a interface a seguir

A coluna do meio descreve comportamentos disponíveis para verificar, incluindo os preservados. A última coluna contém propostas. P1 trata de um caminho frequente ou de uma ação com risco de engano. P2 depende de uma comparação com usuários. P3 é uma preferência opcional.

| Tela | Percurso ou comportamento a conferir | Proposta para outra rodada |
| --- | --- | --- |
| Entrada e código | O acesso sem conta fica disponível durante a espera. Se houver falha, OK tenta de novo e Baixo alcança a opção de convidado. Ao adicionar uma conta, Voltar cancela. | P1. Explicar ao lado do botão que o convidado só tem busca e não guarda histórico. Indicar validade do código apenas quando conhecida. |
| Foto, troca e adição de conta | Abra a foto pelos dois menus e confira se o usuário ativo está identificado. | P2. Destacar a conta atual com um símbolo e o nome. Confirmar a troca no retorno se houver nomes parecidos. |
| Primeiro acesso e tópicos | OK alterna a marca. O contorno indica foco mesmo sobre uma opção selecionada. Confira as duas etapas, Pular e Voltar. | P2. Mostrar quantos assuntos foram marcados. Ao editar palavras, preservar o rascunho se o teclado fechar. |
| Abas superiores e menu lateral | Voltar do conteúdo leva ao menu. Fora da aba inicial, o próximo Voltar retorna ao início. OK na aba selecionada atualiza. | P1. Exibir o nome completo da aba focada em fontes grandes. Dar uma dica discreta de como atualizar na primeira visita. |
| Inscrições e Recomendados | Testar 4 colunas, inversão rápida e retorno. Uma atualização não deve deslocar o vídeo em leitura. | P1. Revelar títulos longos só após uma pausa, sem movimentar a grade. Medir se isso reduz aberturas erradas. |
| Explorar | Testar a fileira de canais, o nome focado e a grade depois de mudar data, duração e ordem. | P1. Oferecer “Limpar filtros” quando houver filtros ativos, em especial na lista vazia. |
| Buscar | Uma nova entrada cancela a consulta anterior. Após uma falha, Direita na borda do teclado vai a “Tentar de novo”. Cima leva aos filtros e Baixo retorna ao botão. Esquerda recupera a tecla. | P1. Indicar discretamente na borda direita do teclado que a seta leva aos resultados, sem apagar a pesquisa. |
| Música | A busca compartilha o fluxo de consulta. A grade tem três colunas. Conferir clipes, histórico e o próximo da sequência. | P2. Distinguir o que está tocando do item apenas focado e dizer se a sequência vem da rádio ou de uma lista. |
| Playlists e Assistir mais tarde | Segure OK e escolha Reordenar. As quatro setas movem o vídeo na grade. OK confirma e Voltar cancela a prévia. | P1. Avaliar um aviso curto de sincronização ao alterar a ordem em uma conexão lenta. |
| Histórico | Testar remoção, o prazo de Desfazer e o retorno ao vizinho após a exclusão. | P1. Manter a ação de desfazer acessível pelo controle e testar um prazo maior para quem usa leitor de tela. |
| Canal | Vídeos, playlists e canais mantêm contextos próprios. Andar entre guias não deve abrir a grade. | P2. Deixar o estado de inscrição visível quando o nome é longo. Separar a ação de bloqueio das ações frequentes. |
| Canais e playlists inscritos | Conferir iniciais quando a foto falha, a grade de seis canais por linha e a volta de uma playlist inscrita. | P2. Testar saltos por letra em contas com muitas inscrições, sem criar uma parada extra em listas curtas. |
| OK longo e relacionados | Segure por 300 ms. Soltar permite escolher a ação. Confira filtros e histórico após abrir os relacionados. | P1. Dar uma única dica contextual do OK longo e indicar a playlist de destino antes de salvar. |
| Filtros e menus | Voltar fecha um menu de valores. O foco do filtro não deve percorrer outro item quando a rede responde. | P1. Conservar o valor ativo ao reabrir e tornar a opção padrão fácil de identificar sem depender da cor. |
| Espera, lista vazia e falhas | Os espaços de carregamento são estáticos. Se uma página da busca falhar, há nova tentativa sem descartar a continuação. Confira o botão com e sem teclado ativo. | P1. Distinguir “sem vídeos”, “filtros sem correspondência” e “mostrando conteúdo salvo”. Oferecer a ação apropriada em cada um. |
| Ajustes e preferências | Use os lados para avançar por seções. Cima e Baixo ainda percorrem cada linha. Sem opções de desbloqueio, a navegação deve pular esse grupo. | P2. Manter o nome do grupo e a dica das setas visíveis durante listas longas. Testar contador de seção antes de criar um índice. |
| Links, controle e acessibilidade | Verificar descrição das ações, volta dos ajustes do sistema, mapeamento após reiniciar e autoinício na TCL. Não ativar duas instalações no serviço de acessibilidade ao mesmo tempo. | P1. Indicar se a tecla foi reconhecida na sessão e qual etapa está pendente. Não prometer suporte se a TV consumir a tecla. |
| Player e prévia | OK confirma o ponto. Voltar cancela. Qualidade, legenda e dormir precisam devolver o foco. Numa live, testar voltar à transmissão atual. | P1. Reforçar o contraste do tempo selecionado, diferenciar distância do ao vivo e explicitar “desliga a TV” versus “para de tocar”. |
| Próximos e fim | As teclas de volume e mídia não iniciam a preparação das sugestões. Testar ida e volta pela fileira, rádio, fila, fim do vídeo e falha de rede. | P2. Explicitar qual vídeo começa sozinho e qual tecla cancela a contagem. Separar o foco atual da seleção automática. |
| Celular e tablet | Conferir busca, rotação, recorte de tela, modo paisagem, gesto de fechar, miniplayer e retomada. | P2. Preservar a posição ao mudar a largura. Avaliar botões mais afastados no modo paisagem e uma densidade opcional em tablets grandes. |

## Próximas medições antes de mexer no desenho

| Observação | O que comparar | Critério para decidir |
| --- | --- | --- |
| O usuário precisa ler o título à distância | Mesmo episódio entre quatro títulos parecidos, a 720p e com a fonte maior. Revelar o texto completo depois de uma pausa curta. | Manter somente se diminuir as escolhas erradas sem deslocar cards ou aumentar os quadros atrasados. |
| As miniaturas podem chegar após o foco | Percurso para baixo e de volta com rede estável, rede lenta e cache aquecido. Contar espaços vazios e verificar PSS. | Antes de aumentar o número de pedidos, verificar se algum deles concorre com o início da reprodução. |
| A fileira do player retém vizinhos | Abrir, percorrer, fechar e repetir em dez vídeos. Comparar PSS no início, no fim e após alguns minutos. | Procurar crescimento persistente, demora no primeiro quadro e falha de imagem ao inverter a direção. |
| Uma TV de 32 bits tem menos espaço para o processo | Repetir o mesmo percurso na Hisense e comparar cada versão com a própria base na mesma TV. Conferir a retomada após dez minutos. | Registrar reinícios, travamentos e perda de posição separadamente da contagem de quadros. |
| A latência percebida inclui o controle físico | Filmar o botão e a tela no mesmo enquadramento. Medir do toque até o primeiro destaque em dez tentativas. | Usar a mediana e o pior caso. Uma tecla engolida ou um OK no alvo errado é falha funcional, mesmo com tempo médio baixo. |

## Medidas locais reproduzíveis

- **Explorar.** Dez sorteios cumulativos, dez canais de 32 candidatos por sorteio e três consultas por etapa. As leituras das listas de candidatos passaram de 72.600 para 4.400, cerca de 94% a menos. O resultado final teve os mesmos 400 vídeos na mesma ordem.
- **Inscrições.** Dez páginas de 40 entradas, 20 extras e seis canais bloqueados. Os dois caminhos terminaram com os mesmos 282 vídeos e ordem. O teste também compara todas as etapas intermediárias.
- **Ajustes.** Da primeira opção até “Abas em cima”, a configuração de teste precisou de 19 toques em Baixo ou nove em Direita. Grupos condicionais podem mudar essa contagem.
- **Próximos.** Com 120 vídeos, sem fotos e com largura de 960 dp, a prévia montou seis cards em vez de 11. Após 40 passos havia 12 em vez de 17. Na última posição havia nove em vez de sete. A janela reserva vizinhos para o retorno.

Essas medições cobrem as rotinas locais e as árvores de interface. O número de leituras não representa requisições de rede. A redução de cards não equivale a uma medida de memória. A velocidade do controle, a reprodução e o tempo até o primeiro quadro precisam ser comparados na mesma TV.

## Setas durante o movimento da grade

Com o item à vista, uma seta isolada usa o caminho normal do Compose. Se faltar a fileira seguinte, a grade abre espaço para o próximo item da mesma coluna. Se outras setas chegarem no mesmo quadro e a linha de destino estiver fora da área montada, a grade soma os passos e leva o foco ao destino. Isso evita medir o texto de várias fileiras intermediárias que não chegariam à tela. A grade respeita a saída para o teclado, as abas e o botão de carregar mais.

Para conferir a inversão sem pausa, comece no vídeo 2 de uma lista com 64 vídeos. Desça 12 linhas, pressione Direita, suba seis e aperte OK ainda em movimento. O destino deve ser o vídeo 27. Repita encerrando com OK longo, solte e confirme que o menu pertence a esse vídeo. Em uma grade de 50 vídeos com quatro colunas, Direita no último vídeo deve manter o 50 selecionado. Esquerda deve chegar ao 49.

Em 16 sequências com diferentes intervalos no Robolectric, a base confirmou o alvo em uma e a revisão nas 16. O teste fixa o ponto de partida, confirma com OK logo após a última seta e repete com a grade parada. A seleção de casos rápidos serve para reproduzir falhas, sem estimar uma taxa de erro de uso diário.

Em outra medição, o mesmo código da revisão foi exercitado com o agrupamento desligado e ligado. Com pausa só na inversão, os deslocamentos pedidos pela grade caíram de 15 para dois em três tamanhos de tela. Sem pausa, caíram de 14 para um. Com uma pausa a cada toque, os dois modos deixaram a rolagem a cargo do Compose. Todos os casos terminaram no vídeo 26. As contagens não medem quadros por segundo.

Em um emulador Android TV 11 de 1,5 GB, uma versão intermediária já preservava a coluna, mas mediu muitas fileiras durante uma única tecla de laboratório que enviou 12 comandos. O sistema marcou a janela como sem resposta. Com teclas separadas o mesmo código completou o percurso. A amostra da thread principal mostrou medição de texto na preparação de uma fileira. Esse ensaio motivou o agrupamento por quadro.

### A grade otimizada nas TVs virtuais

Comparei a base e a revisão compiladas com R8 em emuladores x86 de 32 bits. Um usava Android TV 11 e 1,5 GB de memória. O outro usava Android TV 14 e 2 GB. A mesma grade recebeu 64 vídeos locais numerados em quatro colunas. Os comandos de cada grupo chegaram antes do próximo quadro, com uma pausa entre os dois grupos. O OK registrou o item escolhido sem abrir a transmissão.

| Android TV | Versão | Partida | Após 12 descidas | Após seis subidas |
| --- | --- | --- | --- | --- |
| 11 | Base | 2 | 14 | 8 |
| 11 | Revisão | 2 | 50 | 26 |
| 14 | Base | 2 | 14 | 8 |
| 14 | Revisão | 2 | 50 | 26 |

A tabela mostra os percursos completos. Em cada emulador, a revisão confirmou os mesmos três destinos em três rodadas consecutivas. A partir do 26, mais seis subidas devolveram o destaque ao 2. As capturas correspondentes de cada rodada foram idênticas dentro de cada sistema.

Na primeira tentativa com a base no Android TV 14, o Android sinalizou espera por uma tecla. A janela foi encerrada antes do segundo OK. Reabri a mesma instalação. A carga da emulação impede atribuir a causa ou projetar os tempos para uma TV física.

Depois da comparação, em dois testes adicionais no Android TV 14, o OK enviado pelo ADB abriu o menu de toque longo. O laboratório de grade estava sem ações e mostrou um menu vazio. O aplicativo completo fornece a ação de relacionados pelo `AppRoot`. Voltar recuperou o foco nas duas ocasiões. Verifique o tempo de soltar o OK na TV real com as miniaturas chegando. O toque curto deve abrir só o vídeo e a soltura de um toque longo deve deixar a primeira ação em foco.

### Identificar a duração do OK quando a interface demora

Na revisão `c1b71d4`, 26 de 30 OK comuns enviados pelo ADB logo após as setas abriram os vídeos esperados. Os outros quatro abriram o menu. Na simulação de 16 combinações de duração da tecla, repetição, cancelamento e atraso de entrega, sete ações divergiram do gesto simulado.

A TV continua mostrando as opções depois de 300 ms com o OK apertado. Ao soltar, o app consulta as marcas de tempo da mesma pressão. Se a tecla já tinha sido solta antes dos 300 ms, a prévia fecha e o vídeo abre. Se o toque foi longo, só um novo comando pode escolher uma opção. Sem um par de marcas confiável, o app usa o temporizador. O menu fica na própria janela da grade. O cartão de origem deve continuar contornado até fechar o menu.

No primeiro piloto com essa mudança, a sessão inicial no Android TV 14 perdeu a janela antes do primeiro OK. O sistema registrou uma espera sem resposta no laboratório e em serviços do próprio emulador. Na outra abertura da mesma instalação, as 240 setas e os 30 OK intercalados chegaram aos destinos previstos. Três capturas de menu ficaram sem o contorno do vídeo. Por isso o realce da miniatura agora considera também o menu aberto. A carga do emulador variou entre ensaios. Não use essa comparação para estimar desempenho em uma TV física.

### Preparar vídeos na TV sem prejudicar a navegação

Num ensaio posterior à tabela, usei a mesma grade no Android TV 14 com um menu de teste. Nos primeiros 30 toques, os sete OK comuns do ADB abriram o item certo e os três longos abriram o menu. Nos demais, o laboratório agendou a soltura com várias durações. Perto de 300 ms, a ordem em que o sistema entregou a soltura e executou o temporizador variou sob carga. Mantive os 300 ms. Ao repetir na TV, verifique se cada pressão executa uma única ação.

Depois desses 30 toques e de mais cinco ciclos completos de navegação, o Android registrou uma espera de 5.022 ms por uma tecla e encerrou a atividade de teste. Havia pressão alta de CPU no emulador. A pilha da tela passava pela biblioteca do WebView e uma solicitação automática do primeiro cartão demorou mais de 12 minutos para falhar. O Android indicava cabo conectado e internet sem validação na consulta posterior. Os registros mostram trabalho que dá para evitar, mas não permitem isolar a causa da espera.

A tabela e esse incidente antecedem a mudança em `TvPlaybackNetwork`. Agora a TV consulta a rede padrão depois da pausa para preparar o motor ou depois de dois segundos no mesmo cartão sem vídeo preparado. A consulta roda fora da thread da tela. Só há preparo automático com as capacidades `INTERNET` e `VALIDATED`. Pular um preparo permite tentar no próximo foco sem impor a pausa de cinco minutos de uma falha. O OK não consulta essa condição. Celular e tablet mantêm o comportamento anterior.

Para conferir, conecte o cabo sem saída para a internet e navegue por uma lista já carregada. Pare pelo menos dois segundos em cada cartão. O registro `BeamTube` deve indicar uma vez que o preparo aguarda a internet. Restabeleça a rede e pare em outro vídeo. Confira também uma rede que permite tocar vídeos mas impede o Android de validar a conexão. Nessa rede, o primeiro vídeo pode levar mais tempo para começar, e o OK deve continuar funcionando.

### Inverter a direção em Canais

Quando a lista ainda estava subindo e o usuário já tinha voltado a descer, o canal em foco podia ficar fora da área visível por um quadro. Nesse instante, a busca do vizinho pela posição na tela podia escolher outra coluna. A grade agora consulta o índice do cartão que continua em foco.

Em seis colunas, parta do canal 40. Suba seis vezes, vá à direita e desça quatro vezes antes de a rolagem terminar. O canal 29 deve estar em foco. Com mais uma seta lateral e OK logo em seguida, confira o 28 à esquerda e o 30 à direita. Refazendo o percurso e descendo mais oito fileiras a partir do 29, confirme o canal 77. Uma versão intermediária escolhia o 67.

O ensaio de continuidade acompanhou 24 escolhas seguidas em cada uma de seis grades e três larguras de TV no Robolectric. Foram 7.512 setas e 432 confirmações. O OK chegou no mesmo quadro que a última seta. Nas 432 vezes houve uma única escolha e o foco permaneceu no item escolhido. As listas de Busca, resultados de Música e histórico de Música têm três colunas. Vídeos e Playlists têm quatro. Canais tem seis.

## O que o Android TV 9 mostrou

Em uma primeira implementação do atalho dos Ajustes, nove toques em Direita podiam terminar em Links. Três dos pedidos tinham repetido um destino porque o foco atrasado ainda alterava a seleção. Com a correção, foram quatro sequências de nove toques cada. Os 36 destinos pedidos coincidiram com o esperado, inclusive com mudanças de direção. A primeira sequência chegou a Layout. A volta recuperou Usuários. Outra ida e uma inversão terminaram em Layout e Playlists, respectivamente.

Confira a troca de seção com o OK em seguida. Se o OK chegou antes da mudança de foco, a preferência anterior deve ficar intacta. Soltar já na outra seção também não deve acioná-la. Quando a nova opção estiver destacada, um novo OK deve funcionar normalmente.

Em um emulador x86, a mesma atividade de depuração apresentou as grades do app com 64 vídeos locais numerados. Cada sequência de setas foi entregue antes do quadro seguinte, com uma pausa entre a descida e a subida. Partindo do segundo vídeo e usando quatro colunas, a base chegou ao 14 após 12 descidas e confirmou o 8 depois de seis subidas. A revisão chegou ao 50 e confirmou o 26. O teste registrou a escolha do OK sem abrir uma transmissão.

Uma cópia separada usou a tela do player, o Media3 e um sinal H.264 local. O primeiro pedido simulou uma falha. O OK iniciou a reprodução. Pausar pela tecla de mídia não montou os cards de sugestões. Já com a reprodução pausada, o ponto de 29,945 s foi preservado ao cancelar a prévia. Confirmar a prévia seguinte avançou para 39,945 s. O caminho pela fileira passou do item 1 ao 41, voltou ao botão de reprodução e reabriu no 41. A sessão não avalia a rede nem o decodificador de uma TV física.

## Como medir na TV

Use o mesmo aparelho, resolução, conexão, versão do Android, conta de teste, conteúdo e layout. Compare duas compilações otimizadas. Aguarde as imagens, faça uma rodada de aquecimento e alterne a versão inicial entre os cenários. Registre também os erros de foco. Uma animação curta perde valor se o OK abrir o item errado.

Com Python 3 e a TV já autorizada no ADB, rode na raiz do projeto. Troque o pacote da versão de teste se tiver outro identificador. O script lê apenas contadores e não envia teclas nem limpa estatísticas.

```sh
python3 tools/medir_tv.py listas --comparar app.beamtube.teste --rodadas 3 --saida listas.json
```

O comando compara a versão instalada (`app.beamtube`) com a de teste e alterna qual delas começa cada rodada. Abra a versão indicada no computador e use o controle por 15 segundos a cada vez. Para medir uma única instalação, use `--pacote` no lugar de `--comparar`. Repita com `abas`, `teclado`, `ajustes` e `player`. Se houver mais de uma TV, use `--serial`.

Compare a mediana do percentual de quadros atrasados, a faixa aproximada de tempo do quadro no percentil 95 quando houver histograma válido e a memória PSS do processo. A variação é a mediana do teste menos a da base. Uma queda de 8% para 5%, por exemplo, aparece como −3 pontos percentuais. A ferramenta descarta intervalos com reinício de contadores ou menos de 30 quadros e permite repetir a rodada. O JSON não contém o identificador da TV. Os tempos da interface não medem a latência do controle nem os quadros perdidos pelo decodificador.

## Testes do projeto

A suíte da versão 1.0.32 tem 772 testes em 116 classes. Entre eles, `TvPlaylistGridTest` e `TvPlaylistOrderTest` verificam os movimentos no controle, `TvPlaylistThumbnailsTest` verifica a pausa e a retomada da fila de miniaturas, `PlaylistEntryMoveTest` verifica as cópias de um vídeo e `RelatedSearchPrivacyTest` verifica as consultas automáticas com respostas locais. `TvGridKeyTimeTest` e `TvInlineMenuTest` verificam as teclas e o foco do menu. `TvPlaybackNetworkTest` verifica mudanças nas capacidades da rede, inclusive no Android 6 simulado. `EarlyRequestsTest` cobre o foco em movimento, a volta da conexão, o reaproveitamento de um vídeo preparado e um OK que chega durante a consulta.

A montagem otimizada usa a verificação de distribuição do Android. Rode também o Lint completo de depuração para acompanhar os diagnósticos de desenvolvimento. Há uma chamada preexistente a uma API marcada para testes em `EngineWarm.java`. Conferir com a biblioteca qual é a interface pública suportada e validar a primeira reprodução a frio nas duas TVs. Os submódulos continuam intactos.

Os avisos sobre retenção de contexto em `AppIcons`, `FirstRun` e `SettingsRepository` referem-se a campos que recebem `applicationContext`. Não há evidência de que guardem uma atividade nesses pontos. Se a memória crescer a cada ida ao player, verificar as referências retidas com o profiler. Para mudanças de largura, conferir os pontos que usam a configuração de tela em `TvUi` e `MobileUi`, comparando com a área útil depois de aplicar margens e recortes.

```sh
./gradlew :app:assembleAppDebug :app:testAppDebugUnitTest
python3 -B -m unittest discover -s tools -v
./gradlew :app:lintAppDebug
```

As regressões de navegação estão em `TvGridNavigationTest`, `TvSettingsNavigationTest`, `TvSearchKeyboardTest`, `TvBackTest`, `OkHoldTest` e `PlayerRemoteTest`. Nos testes do player com mídia simulada, `PlayerFixture.kt` fornece uma espera cancelável a cada tela e fecha as telas no fim. Os testes do controle deixam a fila do motor livre. Em `PlayerLoadingTest`, duas telas simultâneas têm pedidos independentes. Fechar uma delas só cancela o seu pedido.

Em Buscar e Música, `SearchSessionTest` controla a ordem das respostas e os limites de espera. A partir de dois caracteres, a busca automática começa depois de 700 ms sem digitação. Uma sugestão espera 250 ms de pausa e tem até 5 s para responder. A primeira página e cada continuação têm até 15 s por pedido de rede. A tecla de confirmação pode antecipar a busca. Se a conexão ainda estiver fechando, o usuário já pode digitar de novo. Verifique também uma falha na continuação, a repetição da página e uma resposta atrasada após limpar a busca.
