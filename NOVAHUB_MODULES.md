# NovaHub — módulos complementares

Esta atualização organiza seis áreas do aplicativo e adiciona fachadas reutilizáveis sobre os serviços já existentes.

## 1. Biblioteca de jogos — GameLibraryModule
Lista, pesquisa, favorita, atualiza e remove entradas persistidas. A importação de executáveis e o scanner SAF continuam nos fluxos existentes.

## 2. Gerenciador de componentes — ComponentManagementModule
Consulta o catálogo, filtra categorias, lista pacotes instalados, ativa e remove componentes. A presença de Wine e tradutor é uma verificação preliminar, não prova compatibilidade ou execução no Android.

## 3. Perfis por jogo — GameProfilesModule
Atualiza configurações individuais com validação de resolução, limite de FPS, nitidez, argumentos e variáveis de ambiente. A aplicação efetiva depende do runtime.

## 4. Controles — TouchControlsModule
Centraliza layout virtual, opacidade e descoberta de gamepads USB/Bluetooth. O envio de eventos ao processo Wine depende da camada de runtime.

## 5. Monitor de desempenho — PerformanceDashboardModule
Expõe o fluxo de telemetria e a amostragem do monitor existente. O FPS via Choreographer mede a cadência da interface Android, não necessariamente o FPS interno do jogo.

## 6. Gerenciador avançado — AdvancedManagerModule
Cria relatórios de diagnóstico e backups ZIP limitados a metadados e preferências. Não inclui jogos nem pacotes de Wine/Box64/FEX. A restauração aceita apenas arquivos explicitamente permitidos e limita o conteúdo a 32 MiB.

## Localização
Código Kotlin: app/src/main/java/com/novahub/emulator/modules/

## Limites técnicos
- Os módulos complementam serviços locais existentes; não instalam runtimes de terceiros por conta própria.
- Esta atualização não garante execução de jogos Windows sem Termux:X11.
- Wine/Proton, Box64, FEX, DXVK, VKD3D e drivers precisam de builds compatíveis com Android/Bionic, ABI e GPU.
- Métricas de FPS do sistema não devem ser apresentadas como FPS real do jogo sem instrumentação do processo gráfico.
- Execute compilação Gradle/Android e testes em aparelho antes de distribuir um APK.
