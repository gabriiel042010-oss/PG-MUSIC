# PG MUSIC

Player de música em português, com interface escura e roxa, inspirado em players como o AIMP.

## Versão web

Acesse: https://gabriiel042010-oss.github.io/PG-MUSIC/

A versão web permite importar arquivos de áudio manualmente pelo navegador, pesquisar músicas, controlar a reprodução e usar o equalizador de 10 bandas. O acesso à biblioteca depende dos arquivos escolhidos pelo usuário no navegador.

## Aplicativo Android

O projeto nativo fica na pasta `android/` e usa Kotlin, Jetpack Compose e Media3/ExoPlayer.

### Recursos implementados

- Leitura da biblioteca de áudio do Android com permissão do sistema.
- Escolha manual de uma pasta e leitura recursiva das subpastas.
- Navegação por pastas, busca e seleção múltipla de músicas.
- Reprodução contínua: ao tocar uma faixa dentro da pasta escolhida, a fila percorre as demais músicas e subpastas em ordem, avançando automaticamente até o fim da árvore selecionada.
- Organização por músicas, artistas, álbuns e gêneros.
- Ordenação por título, artista, álbum, gênero e duração.
- Playlists salvas no aparelho, com renomear, excluir, adicionar/remover faixas e tocar a lista.
- Fila de reprodução com reordenação, remoção, aleatório e repetição.
- Persistência da fila, faixa atual, posição, velocidade e modos de reprodução.
- Reprodução por serviço Android, sessão de mídia e controles de mídia do sistema.
- Equalizador de 10 bandas, perfis prontos e controles rápidos de graves, médios e agudos.
- Controle master do volume de mídia do Android na tela inicial.
- Velocidade de reprodução de 0,75x a 2x.
- Temporizador de desligamento.
- Análise de sinal PCM com pico, RMS, clipping e medidores LED estéreo em tempo real (tela temporariamente fora da navegação).
- Equalizador visual com animações neon e transições entre telas.
- Configurações de aparência com temas AMOLED, Escuro e Claro, além de cores de destaque Roxo, Azul, Verde e Rosa.
- Fila de reprodução com lista em altura total da área disponível.

### Requisitos

- Android 6.0 (API 23) ou superior.
- Acesso à biblioteca de áudio ou autorização para a pasta escolhida.
- O equalizador depende dos efeitos de áudio disponíveis no aparelho.

### Revisão técnica v0.6.8

- Corrigida a conversão de frequência do equalizador: as frequências retornadas pelo Android são convertidas de mili-hertz para hertz antes de mapear os 10 controles do app para as bandas reais do dispositivo.
- A sequência iniciada em uma pasta é montada em segundo plano, ignora documentos indisponíveis e limita a varredura para evitar percursos excessivos em árvores muito grandes.

- A navegação por pastas deixou de consultar os metadados completos de todos os arquivos ao abrir um diretório; usa o nome do arquivo para manter a listagem leve e evitar encerramentos em pastas grandes.

- A seleção de uma faixa valida o índice antes de iniciar a reprodução, evitando que um índice inválido selecione acidentalmente a última música.
- A fila e a reprodução em sequência eliminam URIs repetidos na mesma solicitação.
- A seleção múltipla da biblioteca é reconciliada quando a biblioteca muda e o comando selecionar todas considera apenas os resultados visíveis.
- Playlists removem URIs repetidos ao montar a sequência e cada linha reproduz seu índice exato.
- Os medidores L/R calculam picos PCM independentes por canal quando a saída é estéreo; em áudio mono, os dois indicadores refletem o mesmo canal.

### Limitações e validação

- A análise de áudio mede o sinal PCM disponível no pipeline; não consegue confirmar distorção física do alto-falante ou amplificador.
- Alguns formatos em passthrough/offload podem não passar pelo analisador PCM.
- O funcionamento do equalizador depende do fabricante e do hardware.
- A reprodução em segundo plano, notificação e tela bloqueada precisam ser validadas em aparelhos reais; o comportamento também pode variar conforme a versão do Android e as restrições do fabricante.
- O APK final ainda depende da compilação e da rodada de testes Android planejadas para a etapa de entrega.

## Download do APK Android

O APK mais recente é publicado automaticamente pelo GitHub Actions com o nome `PG-MUSIC-Android-v0.6.8`. Abra a execução mais recente do workflow **Build PG MUSIC APK** e baixe o artefato na seção Artifacts.
