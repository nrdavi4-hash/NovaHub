# NovaHub — base para runtime Windows sem Termux

Esta etapa adiciona gerenciamento de arquivos no armazenamento privado do NovaHub. Ela **não é um emulador Windows completo** e não instala nem distribui binários de terceiros.

## O que foi adicionado

- NativeRuntimeManager cria filesDir/runtime e filesDir/games.
- Importação pelo Android Storage Access Framework/ContentResolver, sem depender de Termux ou permissões amplas de armazenamento.
- Sanitização do nome, prevenção de sobrescrita, validação inicial do cabeçalho MZ/PE e cálculo SHA-256.
- Verificação dos caminhos esperados para Wine, Box64, FEX e backend gráfico Android.
- Estado explícito de prontidão: canLaunchWindowsGames só fica verdadeiro quando os componentes necessários estão presentes.

## Estrutura esperada no armazenamento privado

Os arquivos devem ser instalados em context.filesDir, não executados diretamente de assets:

    files/runtime/
      wine/bin/wine
      box64/box64
      fex/FEXInterpreter
      graphics/libnovahub_wine_surface.so
    files/games/
      exemplo.exe

Os caminhos são contratos de integração, não binários incluídos neste repositório.

## O que ainda falta para abrir jogos

1. Wine/Proton compilado para Android/Bionic, com bibliotecas dependentes e licenças.
2. Box64 e/ou FEX compilados e testados para Android/Bionic e para as ABIs suportadas.
3. Backend do Wine que use uma superfície Android (Surface/ANativeWindow), além de áudio, entrada e Vulkan.
4. Instalador de runtimes com versões fixadas, hashes SHA-256, validação de ABI, extração segura, espaço livre e rollback.
5. Supervisor de processos integrado à sessão do jogo, com logs, sinais e código de saída.
6. Testes em dispositivos reais e pipeline Android.

Não copie binários Linux genéricos para essas pastas esperando que funcionem no Android. Binários glibc de desktop não são automaticamente compatíveis com Bionic. Até o backend gráfico existir, o NovaHub deve informar que a execução não está disponível em vez de fingir que o jogo foi iniciado.

## Como integrar

Instancie NativeRuntimeManager(context) no fluxo de importação. Use importExecutable(uri) para copiar o EXE para o armazenamento privado. Antes de habilitar o botão de iniciar, consulte inspect() e mostre os itens de missing quando canLaunchWindowsGames for falso.
