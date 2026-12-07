YuyoManager - gerenciador de arquivos (estilo CX Explorer + ferramentas do MT Manager)

COMO GERAR O APK
1. Android Studio (Hedgehog ou mais novo): File > Open > pasta YuyoManager > aguarde o Gradle sincronizar (precisa de internet na primeira vez).
2. Build > Build APK(s)  (ou: gradle assembleRelease, já assinado com a chave debug).
3. No celular, AndroidIDE / CodeAssist também abrem este projeto.

TELA INICIAL
- Armazenamento interno, cartão SD e raiz, com barra de uso
- Categorias: Imagens, Vídeos, Músicas, Documentos, Downloads, APKs, Compactados, Apps
- Atalhos: Recentes, Terminal, Servidor Wi-Fi, Raiz (/), Android/data, Android/obb
- Favoritos (pastas marcadas)

INTEGRAÇÃO COM O SISTEMA
- Aparece como opção ao abrir pastas e na lista de apps que escolhem arquivos (GET_CONTENT / OPEN_DOCUMENT / PICK)
- Aparece como origem "YuyoManager" no seletor de arquivos do Android (DocumentsProvider)

GERENCIADOR (estilo MT Manager)
- Painel duplo, seleção múltipla, copiar/mover/colar/excluir/renomear
- ZIP: compactar, extrair, abrir arquivos de dentro do ZIP/APK
- Editor de texto com buscar/substituir; salva de volta dentro do ZIP/APK
- Visualizador HEX, hash MD5/SHA, propriedades

FERRAMENTAS DE APK
- Info do APK, instalar, assinar (v1+v2+v3, chave embutida), extrair tudo
- AndroidManifest.xml / XML binário decodificado para texto
- Visualizador DEX (lista de classes, métodos, campos)
- SQLite: tabelas, consultas SELECT
- Apps instalados: abrir, info, extrair/compartilhar APK, desinstalar
- Terminal (sh e su) e Servidor HTTP Wi-Fi

NÃO INCLUÍDO (precisa de bibliotecas pesadas): edição de smali/DEX, editor de resources.arsc, FTP/SMB/nuvem.
