![The Xerex — 28 GB, 05 dias](cover.png)

# The Xerex · V1.1.0 | Cross-Platform Update

[![Build](https://github.com/Jhontropinha/TheXerex/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/Jhontropinha/TheXerex/actions/workflows/build.yml)
![Version](https://img.shields.io/badge/version-1.1.0-9d3335)
![Java](https://img.shields.io/badge/Java-17-c78343)
![Forge](https://img.shields.io/badge/Forge-47.3.0-43536c)
![Bedrock](https://img.shields.io/badge/Bedrock-1.21.130%2B-467448)

**[Baixar · Download](https://github.com/Jhontropinha/TheXerex/releases)** · [English](#english) · [Compilar · Build](#build)

Na primeira manhã, El Gato pergunta se você trouxe peixe. Na segunda, ele quer saber quem instalou o Xerex. Quando Craude finalmente consegue falar com você, já existe outra presença na casa.

Um terror psicológico inspirado no meme brasileiro do ShareX. Cada jogador tem sua própria contagem de dias. Escuridão, exploração, mineração, isolamento e encontros recentes influenciam as aparições. O tempo desconectado fica fora da contagem. Os avisos de espaço em disco e de conexão são parte da ficção.

| Dia | O que muda |
| --- | --- |
| 1 | El Gato se aproxima. Use a interação para conversar. |
| 2 | Perguntas insistentes, passos, batidas e uma gravação sem origem aparente. |
| 3 | Craude deixa mensagens e placas temporárias. Xerex aparece quando você desvia o olhar. |
| 4 | El Gato se transforma. Interferências e encontros hostis se tornam possíveis. |
| 5 em diante | Perseguições, sustos e aparições mais intensas. Tente interromper a linha de visão. |

**Pré-lançamento.** O cliente Forge e os GameTests foram executados no Linux. Os servidores dedicados Bedrock 1.21.130.3 e 1.26.70.3 carregaram o comportamento e reconheceram as três entidades. A cena foi exercitada no servidor com ouvinte simulado. A importação pelo cliente Bedrock, a renderização, os formulários, o som nos dispositivos e partidas com vários jogadores ainda precisam de validação.

## Java Edition

1. Use **Minecraft Java 1.20.1**, Java 17 e [Forge 47.3.0](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html).
2. Baixe [GeckoLib 4.8.6 para Forge 1.20.1](https://modrinth.com/mod/geckolib/version/l8N3pwg6) e `TheXerex-Java-1.1.0.jar`. Se escolheu o ZIP, extraia o JAR.
3. Coloque os dois JARs na pasta `mods` da instância e inicie o perfil Forge. Ao atualizar, retire o JAR anterior. O progresso da V1.0.1 é preservado. O protocolo de rede mudou, então atualize servidor e clientes juntos.

Pressione **X** no mundo ou abra **Mods → The Xerex → Config**. A tecla pode ser redefinida. Use as setas para mudar de página e **Restaurar página** para voltar aos padrões. Em servidores remotos, o menu mostra apenas os efeitos locais. No servidor dedicado, edite `config/thexerex-common.toml` com o servidor parado.

## Bedrock Edition

1. Use **Bedrock 1.21.130 ou mais recente** com suporte à Script API estável. Baixe `TheXerex-Bedrock-1.1.0.mcaddon` e abra o arquivo com o Minecraft. Aguarde a importação dos dois pacotes.
2. Nas configurações do mundo, ative **The Xerex • Behavior** e confirme **The Xerex • Resources** em Pacotes de Recursos. Inicie o mundo. Os pacotes usam `@minecraft/server` 2.4.0 e `@minecraft/server-ui` 2.0.0, sem exigir experimentos.
3. Para configurar, **agache-se com uma bússola na mão e interaja com um bloco**. Cada jogador ajusta os próprios efeitos. Operadores também configuram o mundo e os eventos. Marque a opção de restauração e envie o formulário para redefinir a página.

Em servidor dedicado compatível, extraia os dois arquivos MCPACK do MCADDON e descompacte cada um em uma subpasta de `behavior_packs` ou `resource_packs`. No mundo, adicione os valores de `header.uuid` e `header.version` de cada manifesto como `pack_id` e `version` nas listas de `world_behavior_packs.json` e `world_resource_packs.json`, respectivamente. Preserve os demais pacotes.

**Plataformas previstas** incluem Windows, Android, iOS e iPadOS. Realms depende do suporte aos pacotes e às APIs do mundo. Xbox, PlayStation e Nintendo Switch dependem do acesso oficial a um mundo, servidor ou Realm compatível que distribua os recursos. A instalação direta em consoles não é garantida. Essas plataformas e o desempenho móvel ainda não foram testados. As duas edições têm mundos, servidores e instalações separados.

## Áudio e acessibilidade

A conversa de 62,38 segundos começa a surgir no segundo dia. O intervalo padrão é de 10 a 25 minutos ativos por jogador, excluindo sono e reprodução. Perto do fim da espera, o ambiente pode antecipar a cena dentro dos limites escolhidos. A pausa antes de “Xerex é um vírus” pode terminar com uma aparição.

| Recurso | Java | Bedrock |
| --- | --- | --- |
| Voz | Cursor de amostras do OpenAL, categoria Voz, fonte móvel e início compartilhado entre ouvintes elegíveis | Posição inicial da fonte, som por jogador e relógio de ticks do servidor |
| Animação | GeckoLib e intensidade da voz em janelas de 10 ms | Molang e controladores com atualização de expressão a cada 100 ms. Latência e lentidão do servidor podem deslocar movimentos e legendas |
| Encontros | Navegação do Forge e placas locais | Desvio de obstáculos por rotas curtas, placas temporárias visíveis no mundo e efeitos de câmera |
| Persistência | Dados do jogador no mundo Java | Propriedades dinâmicas do jogador e do mundo Bedrock |

Há sons repentinos, distorções e sustos. **Flashes e luz intensa vêm desligados.** Desative também sustos, distorções e iluminação para reduzir estímulos. A dificuldade Pacífico e o modo Criativo impedem ataques. Selecione Português (Brasil) ou English (US) no Minecraft.

- **Pessoal** · Volume geral, sustos, distorções, luzes e controles da gravação. Na Java, estão em `config/thexerex-client.toml`. Use `memeEnabled`, `memeVolume`, `memeSpatial`, `memeEntitySync`, `memeSubtitles` e `memeVisualEffects`.
- **Mundo** · Intensidade, frequência de aparições, dificuldade, progressão, chance de susto e 21 eventos individuais. `memeEnabled` controla o evento no servidor. `memeMinMinutes` e `memeMaxMinutes` aceitam 1 a 240. `memeFrequency` acima de 1 favorece esperas curtas e abaixo de 1 favorece as longas.

## English

A five-day psychological horror story inspired by a Brazilian ShareX meme. Talk to El Gato on day one. Unsettling questions and recorded voices follow on day two. Craude leaves warnings as Xerex begins watching on day three. El Gato changes on day four. From day five, expect chases and sudden scares. Darkness, mining, isolation and exploration influence encounters. Progress is saved per player. Offline time does not count. Storage and disconnect warnings are fictional.

**Java installation** · Use Minecraft 1.20.1, Java 17, [Forge 47.3.0](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) and [GeckoLib 4.8.6](https://modrinth.com/mod/geckolib/version/l8N3pwg6). Extract the mod JAR if using the ZIP. Place it and GeckoLib in `mods` on every client and the server. Remove the old mod JAR. The new network protocol requires matching versions. Existing Java progress carries over. Press **X** or open **Mods → The Xerex → Config**. Remote players only see personal options. Dedicated server owners can edit `config/thexerex-common.toml` while stopped.

**Bedrock installation** · Open the MCADDON in Minecraft Bedrock 1.21.130 or later. Wait for both imports, enable The Xerex • Behavior and verify The Xerex • Resources in world settings. No experiments are required. On compatible dedicated servers, unpack each nested MCPACK into its respective pack directory. Add each manifest header UUID and version to the world's corresponding pack list. **Sneak and interact with a block while holding a compass** to open settings. Only operators can change world options. Each page includes a reset option.

**Audio and accessibility** · From day two, a 62.38-second recording can play every 10–25 active minutes, excluding sleep and playback. Both editions use the same 18 speech cues, cave variation and bilingual subtitles. Java follows the OpenAL sample cursor and moving source, with a common start for nearby eligible listeners. Bedrock uses a fixed origin, individual playback and server ticks. Its 100 ms expression updates can drift under lag. Bedrock uses local obstacle avoidance, temporary sign entities and camera effects. Worlds and servers remain separate across editions.

Adjust volume, spatial audio, subtitles, animation sync, jumpscares, lighting and distortions locally. Flashes and intense light are off by default. Peaceful and Creative prevent attacks. World settings include progression, difficulty, individual events and voice timing. Frequency above 1 favors shorter waits within the configured range.

**Pre-release testing** · Linux Forge client and GameTests, plus dedicated Bedrock servers 1.21.130.3 and 1.26.70.3 with a simulated listener. Bedrock client import, visuals, audio, forms, multiplayer sessions and mobile performance remain unverified. Targets include Windows, Android, iOS and iPadOS. Realms requires support for the packs and stable APIs. Xbox, PlayStation and Nintendo Switch access depends on officially supported worlds, servers or Realms. Direct console installation is not guaranteed.

## Build

Na raiz do repositório, use JDK 17, Node.js 24, npm e Python 3.10 ou superior. No Windows use `gradlew.bat`.
From the repository root, use JDK 17, Node.js 24, npm and Python 3.10 or newer. Use `gradlew.bat` on Windows.

```sh
cd java
./gradlew -PgameTests runGameTestServer -x downloadAssets
./gradlew clean build packageMod
cd ../bedrock
npm ci --ignore-scripts
npm run build
```

| Saída · Output | Diretório · Directory |
| --- | --- |
| JAR / ZIP | `java/build/libs/` · `java/build/distributions/` |
| MCADDON / MCPACK | `bedrock/build/` |

Os modelos Blockbench, animações, texturas e sons em `java/src/main/resources/assets/thexerex` são compartilhados. A compilação Bedrock usa os marcadores de `VoiceTrack.java` e o envelope da gravação. Edite os arquivos de origem, pois os pacotes em `build/` são regenerados.
The Bedrock build reads shared Blockbench assets, animations, textures, audio, voice envelope and Java speech markers. Edit the sources. The build regenerates staged packs.

[Bedrock 1.21.130](https://learn.microsoft.com/en-us/minecraft/creator/documents/update1.21.130?view=minecraft-bedrock-stable) · [Script API](https://learn.microsoft.com/en-us/minecraft/creator/scriptapi/minecraft/server/minecraft-server?view=minecraft-bedrock-stable) · [Server UI](https://learn.microsoft.com/en-us/minecraft/creator/scriptapi/minecraft/server-ui/minecraft-server-ui?view=minecraft-bedrock-stable)

## Créditos · Credits

Criação de fãs de Jhontropinha, inspirada no meme de El Gato, Craude e Xerex e na progressão de terror de Verity. Modelos, ilustrações dos personagens, animações, texturas e efeitos sonoros originais do projeto. A gravação do meme foi fornecida pelo responsável pelo projeto, que confirmou autorização para redistribuição pública nas edições Java e Bedrock. Forge, GeckoLib, Gradle e Minecraft Script API. A capa usa DejaVu Sans.

Independent fan project by Jhontropinha, inspired by the Brazilian meme and Verity’s progression. The project owner supplied the recording and confirmed public redistribution rights for both editions. Cover typography uses DejaVu Sans.

Sem associação oficial ou endosso de El Gato, ShareX, Mojang, Microsoft, Minecraft ou dos desenvolvedores de Verity. No official affiliation or endorsement by any of these parties.
