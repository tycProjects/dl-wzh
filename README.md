# iPee Quality — AndroidIDE (v1.1)

Projeto Android nativo em Java, sem banco de dados e sem backend próprio.

## Abrir no AndroidIDE
1. Extraia o ZIP.
2. Abra a pasta `iPee_Quality_AndroidIDE` no AndroidIDE.
3. Aguarde a sincronização do Gradle.
4. Compile e execute o módulo `app`.

Requisitos: AndroidIDE com JDK 17, Android Gradle Plugin 8.6.1, compileSdk 35 e acesso à internet para baixar dependências Gradle.

## Recursos implementados
- Interface monocromática e navegação Início/Fotos/Vídeos.
- Seleção de fotografias e ajustes básicos de brilho/nitidez.
- Exportação de imagem JPEG pelo seletor de documentos do Android.
- Processamento real de vídeo com Jetpack Media3 Transformer.
- Exportação MP4 H.264 + áudio AAC.
- Redimensionamento para 1080p ou 720p, ou manutenção da resolução.
- Limite máximo de 30/60/120 FPS na exportação.
- Exportação para Google Drive através do seletor de documentos Android, quando o Drive estiver instalado/conectado.
- Sem banco de dados local ou remoto.

## Limitações técnicas
- O limite de FPS não cria quadros novos. Se o vídeo original for 30 FPS, selecionar 120 FPS não o transforma em 120 quadros únicos por segundo. A API aplica um limite máximo e pode descartar quadros.
- Motion Blur está sinalizado como em desenvolvimento e não é aplicado nesta versão.
- A melhoria de fotos usa processamento local simples; não é super-resolução por IA.
- O app não acessa credenciais Google. O Android abre o seletor de destino; o usuário escolhe Drive e confirma o salvamento.
- A disponibilidade de 1080p/120 FPS depende dos codecs e da capacidade do aparelho. Arquivos grandes podem falhar por falta de memória ou espaço.

## Privacidade
O app não mantém banco de dados. A mídia selecionada é lida através do seletor Android. O vídeo processado fica temporariamente no cache e é removido após a cópia para o destino escolhido.

Copyright © Lipee iPee Quality 2026.
