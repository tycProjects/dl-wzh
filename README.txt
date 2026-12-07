YuyoManager - gerenciador de arquivos (estilo CX Explorer + funções do MT Manager)

COMO GERAR O APK
1. Android Studio (Hedgehog ou mais novo): File > Open > pasta YuyoManager > aguarde o Gradle sincronizar.
2. Build > Build Bundle(s)/APK(s) > Build APK(s).
   APK em app/build/outputs/apk/. Ou: gradle assembleRelease (assinado com a chave debug).
3. No celular: AndroidIDE / CodeAssist também abrem este projeto.

FUNÇÕES
- Painel simples ou duplo (botão no topo), como o MT Manager
- Atalhos (Download, DCIM, Raiz /, Android/data), breadcrumb, busca, ordenação, ocultos
- Seleção múltipla: copiar, mover, colar, excluir, renomear, selecionar tudo
- Compactar ZIP, extrair, ver conteúdo de ZIP/JAR
- Info do APK (pacote, versão, permissões) e instalar
- Editor de texto, visualizador HEX, hash MD5/SHA-1/SHA-256, propriedades
