# NovaHub — Emulador PC (.EXE) & Otimizador Gamer para Android

Aplicativo Android nativo desenvolvido em **Kotlin + Jetpack Compose + Material 3**, inspirado no GameHub (`gamehub.xiaoji.com`), com suporte modular para gerenciamento de containers Windows (Wine/Proton), tradução x86/x86_64 (Box64/FEX-Emu), wrappers gráficos (DXVK/VKD3D-Proton), drivers Vulkan (Mesa Turnip), otimização real de hardware, controles virtuais editáveis e HUD flutuante em tempo real.

## Recursos Implementados

- **Analisador real de arquivos `.exe` (PE32 / PE32+)** (`PeExecutableAnalyzer.kt`)
  - Lê cabeçalho DOS (`MZ`), assinatura `PE\0\0`, arquitetura COFF (`x86`, `x86_64`, `ARM64`), subsistema (GUI/Console) e escaneia DLLs importadas (`d3d12.dll`, `d3d11.dll`, `d3d9.dll`, `vulkan-1.dll`, `opengl32.dll`, `steam_api*.dll`, `unityplayer.dll`, `vcruntime140.dll`, etc.).
  - Recomenda automaticamente Wine/Proton, Box64/FEX, DXVK/VKD3D e preset Dynarec.
- **Containers Windows & Engine Modular** (`ContainerManager.kt`, `RuntimeComponentManager.kt`, `ArchiveExtractor.kt`)
  - Cria prefixos Wine reais (`drive_c/`, `dosdevices/`, `user.reg`, `container.json`).
  - Extrai pacotes `.wcp`, `.tar.gz`, `.tar` e `.zip` (com proteção contra Zip-Slip) para Wine/Proton, Box64, FEX-Emu, DXVK, VKD3D-Proton, Mesa Turnip e RootFS Linux.
  - Gera scripts `launch_<id>.sh` completos com variáveis `BOX64_DYNAREC_*`, `FEX_*`, `WINEESYNC`, `DXVK_ASYNC`, `TU_DEBUG`, `VKD3D_CONFIG`, `WINE_FULLSCREEN_FSR`.
  - Suporta integração com `Termux:X11` quando instalado no aparelho.
- **Otimizador Real de Hardware** (`DeviceOptimizer.kt`, `PerformanceMonitor.kt`)
  - Detecta SoC, arquitetura ABI, núcleos/clock máx., GPU (Adreno/Mali/Xclipse), nível Vulkan, RAM, armazenamento, bateria e temperatura.
  - Limpeza de cache + liberação de memória, perfis globais e por jogo (`FPS`, `Equilibrado`, `Qualidade`, `Frio`).
  - Telemetria ao vivo (`Choreographer` FPS, CPU, RAM e temperatura).
- **Biblioteca, Auto-Scan, Steam Sync & Retro Hub** (`GameScanner.kt`, `SteamSyncHelper.kt`)
  - Escaneamento automático de pastas e Storage Access Framework (`.exe`, `appmanifest_*.acf`, ROMs `.iso`, `.chd`, `.gba`, `.sfc`, `.n64`, `.nds`, `.rvz`).
  - Sincronização de metadados e capas oficiais Steam por AppID via API pública (`store.steampowered.com/api/appdetails`).
- **Controle Virtual Editável + Diagnóstico de Gamepad** (`ControllerManager.kt`, `VirtualControlsOverlay.kt`)
  - Arraste botões e analógicos para salvar layouts personalizados com opacidade ajustável.
  - Detecta controles Bluetooth/USB reais (Xbox, DualSense, GameSir) com teste de vibração (`Rumble`).
- **HUD Flutuante em Sessão Landscape** (`GameSessionActivity.kt`, `FloatingHudOverlay.kt`)
  - Mostra FPS, CPU, RAM, temperatura, toggle de controles, opacidade e limite de FPS.

## Estrutura

```text
NovaHub/
├── app/src/main/java/com/novahub/emulator/
│   ├── MainActivity.kt
│   ├── GameSessionActivity.kt
│   ├── model/Models.kt
│   ├── data/GameLibraryRepository.kt
│   ├── core/
│   └── ui/
└── README.md
```

## Compilação

```bash
gradle assembleDebug
```

> **Nota sobre execução de `.exe`:** Assim como o GameHub/Winlator, o APK contém toda a interface, analisador PE, otimizador, controles, HUD e gerenciador de containers. Os binários compilados de terceiros (Wine/Proton, Box64/FEX, DXVK, Turnip e RootFS Linux, que somam centenas de MB) devem ser importados na aba **Engine** como pacotes `.wcp`, `.tar.gz` ou `.zip`.
