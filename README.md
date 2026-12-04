# PrismLite — shader overlay para Roblox

App Android que NÃO modifica o Roblox: captura a imagem do jogo (MediaProjection),
aplica shaders em OpenGL ES 3 e mostra o resultado por cima, deixando os toques passarem.

## Como compilar
1. Abra a pasta no Android Studio (Koala ou mais novo) e aguarde o sync do Gradle.
2. Run ▸ em um celular Android 14+ (ideal) → instala o app.
3. Abra o PrismLite → Ativar shaders → permita sobrepor apps → escolha
   "Compartilhar um app" → Roblox.

## Efeitos (app/.../ShaderSource.kt)
Nitidez, luz ambiente nas sombras, AO falso (contraste local), glow/reflexo em partes claras,
exposição, contraste, saturação, vibrance, temperatura, tintas de sombra/luz e vinheta.
Só usa cor: o overlay não tem depth buffer, então AO/reflexos reais não existem.

## Presets (app/src/main/assets/presets.json)
Original, Realista, Cinematico, Vibrante, Noturno, Dourado, Leve (performance).
Basta editar/duplicar um bloco do JSON para criar outro preset.

## Créditos
As técnicas seguem as ideias clássicas de SweetFX, qUINT, CShade e coleções ReShade;
o código GLSL aqui foi escrito do zero (não copiado). Se portar um .fx de alguma
coleção, respeite a licença dela.

## Comportamento (v2)
- Um único overlay: o app recusa iniciar de novo se já estiver ativo.
- O overlay só aparece enquanto o Roblox está em primeiro plano (precisa do "Acesso de uso" para o PrismLite).
- Exige Android 14+ e a opção "Compartilhar um app" > Roblox (tela inteira faz o overlay capturar a si mesmo).

## Pontos a testar no aparelho
- Captura de um app só (Android 14+) evita o overlay se capturar a si mesmo.
- Overlay com alpha 0.8 para os toques passarem (Android 12+): mistura 20% da imagem original.
- Ajuste CAPTURE_SCALE em ShaderService.kt para mais FPS (menor) ou nitidez (maior).
