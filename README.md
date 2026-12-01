# Claude Ultra — Android

Aplicativo Android nativo em Kotlin + Jetpack Compose para conversar com a **API oficial da Anthropic**.

## Recursos incluídos
- Chat em português.
- Seletor de modelos: carrega os modelos disponíveis na conta via `GET /v1/models`.
- Histórico local (últimas 100 mensagens).
- Tema claro/escuro.
- Anexos: imagens, PDF e arquivos de texto/Markdown/CSV.
- Interface adaptável para Android.

## Requisitos
- Android Studio (versão recente)
- JDK 17
- Android SDK 35
- Conta Anthropic Console e uma API key com faturamento/configuração ativa.

## Abrir e gerar o APK
1. Extraia o ZIP.
2. Abra a pasta `ClaudeUltraAndroid` no Android Studio.
3. Aguarde o Gradle Sync. Se o Android Studio pedir para instalar Android SDK 35, aceite.
4. Selecione **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. O APK de debug será gerado em `app/build/outputs/apk/debug/app-debug.apk`.
6. Para um APK de distribuição, use **Build > Generate Signed Bundle / APK > APK**, crie/seleciona uma keystore e guarde-a com segurança.

## Configurar
1. Crie uma chave em https://console.anthropic.com/settings/keys
2. Instale e abra o app.
3. Toque na engrenagem, cole a chave e toque em **Validar chave e carregar modelos**.
4. Selecione um modelo e converse.

## Segurança — leia antes de distribuir
Este projeto pede a chave na tela e mantém-na somente na memória da sessão; ela não é gravada no APK nem persistida no armazenamento local. Ainda assim, uma aplicação cliente que chama a API diretamente expõe a chave durante a execução (por exemplo, a um dispositivo comprometido ou por instrumentação). **Não distribua este APK para outras pessoas com uma chave compartilhada.** Para um app público/comercial, coloque a chave num backend seu, aplique autenticação por usuário, limites de uso, rate limiting e monitoramento. Não coloque a chave em `BuildConfig`, `strings.xml`, Git ou no código-fonte.

## Limites e custos
Não existe uso ilimitado garantido. A API está sujeita à disponibilidade do modelo, limites da conta, rate limits e cobrança por consumo. O app não remove limites nem substitui uma assinatura Claude.

## Limitações desta versão
- Imagens são enviadas como blocos base64.
- PDF é enviado inline como base64.
- TXT/MD/CSV são lidos como texto (até 100.000 caracteres por arquivo).
- Outros formatos são listados, mas ainda não são convertidos para conteúdo analisável.
- O histórico persiste texto das mensagens; anexos não são arquivados após o envio.
- Não inclui streaming de tokens; a resposta aparece quando a API termina.

## API usada
- `GET https://api.anthropic.com/v1/models`
- `POST https://api.anthropic.com/v1/messages`

Consulte a documentação oficial da Anthropic antes de publicar: https://platform.claude.com/docs/
