# Android emulator

Projeto Android completo (Kotlin + Jetpack Compose + Material 3) para gerenciamento de máquinas virtuais Android.

**Nome do aplicativo:** Android emulator  
**Pacote:** `com.androidemulator.vm`  
**minSdk:** 30 (Android 11)  
**targetSdk / compileSdk:** 35  

## O que está implementado

- Interface Material 3 com cores dinâmicas (Material You), tema claro/escuro/automático
- Tela principal com lista de VMs, estado (ligada / desligada / suspensa), botões de iniciar/desligar
- FAB para adicionar nova VM
- Fluxo de importação / criação manual de VMs
- Painel de detalhes por VM com controles, informações, recovery/bootloader, snapshots e instalação de APKs (UI)
- Configurações gerais + diagnóstico de hardware do dispositivo
- Modelos de dados, repositório, motor de emulação (stub) e serviço de foreground
- Ícone baseado na imagem fornecida (colocada em `res/drawable/ic_launcher_foreground.jpg`)

## Limitação importante – emulação real

Uma emulação **real** de sistemas Android (QEMU + imagens system/boot/vendor, KVM ou TCG, GPU virtual, etc.) exige:

- Binários nativos QEMU compilados para Android (dezenas a centenas de MB)
- Integração NDK / JNI complexa
- Renderização em SurfaceView / ANativeWindow
- Gerenciamento de processos e memória isolados
- Permissões e suporte a KVM (geralmente indisponível em apps de usuário sem root)

Este projeto entrega a **arquitetura completa da UI e do gerenciamento**.  
O backend QEMU real **não está incluído**. Sem um módulo nativo adicional, as VMs **não executam sistemas operacionais Android reais**.

A classe `EmulationEngine` documenta exatamente onde a integração nativa deve entrar e já realiza checagens de memória, arquitetura e presença de imagem.

## Como abrir e compilar

1. Abra a pasta `AndroidEmulator` no Android Studio (Hedgehog ou mais recente recomendado).
2. Deixe o Gradle sincronizar.
3. Conecte um dispositivo Android 11+ ou use um emulador.
4. Build → Build Bundle(s) / APK(s) → Build APK(s).

O ícone atual é um JPEG. Para produção, converta para PNG e gere as densidades mipmap + adaptive icon XML.

## Estrutura

```
app/src/main/java/com/androidemulator/vm/
├── MainActivity.kt
├── data/model/VirtualMachine.kt
├── data/repository/VmRepository.kt
├── emulation/EmulationEngine.kt   ← ponto de integração QEMU
├── emulation/VmService.kt
└── ui/
    ├── theme/
    ├── screens/ (Home, Add, Detail, Settings)
    └── components/
```

## Próximos passos para emulação real

1. Compilar QEMU para Android (aarch64) com as opções necessárias.
2. Empacotar os binários em `src/main/jniLibs` ou assets.
3. Implementar JNI / ProcessBuilder + Surface para display.
4. Parser de imagens Android (system.img, boot.img, build.prop).
5. Gerenciamento de snapshots e rede virtual.

---

Projeto preparado para Android Studio. Pronto para extensão modular.
