![The Xerex — 28 GB, 05 dias](cover.png)

# The Xerex · V1.3.0 | The Mystery Update

[![Build](https://github.com/Jhontropinha/TheXerex/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/Jhontropinha/TheXerex/actions/workflows/build.yml)
![Version](https://img.shields.io/badge/version-1.3.0-9d3335)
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

## The Mystery Update · Incidente 028

Uma câmera dentro de um armário. Uma cadeira vazia que você tem certeza de estar ocupando. O que a ferramenta de captura chamada Xerex registrou na noite do Incidente 028?

| Laboratório 028 · Laboratory 028 | Registro pessoal · Case file |
| --- | --- |
| ![Corredor do laboratório no cliente Forge](media/laboratory.png) | ![Interface de investigação em português](media/case.png) |

**Para começar**, explore regiões novas do mundo normal. Procure uma cabana na floresta ou as janelas da casa do observador. Interaja com os atris. Os arquivos 001, 007, 014, 021 e 028 guardam uma parte da história. Examine as estantes, compare os registros de turno e use as mesas de cartografia dos corredores como painéis. A instalação subterrânea e o laboratório raro têm profundidades diferentes. O dispositivo de observação ajuda a encontrá-los.

**Para consultar as 21 descobertas**, pressione **J** no Java. Na Bedrock, agache-se com um **relógio** e interaja com um bloco. O registro guarda lugares, objetos, documentos, testemunhos e enigmas resolvidos por jogador. A investigação é opcional e deixa os cinco dias seguirem seu curso. A história continua em aberto.

| Objeto | Uso |
| --- | --- |
| Fragmento corrompido | Investigue uma estante fora de lugar. |
| Dispositivo de observação | Procure um sinal subterrâneo em chunks já carregados. Repita a leitura enquanto explora. |
| Diário de Craude | Consulte as anotações sobre os seletores. |
| Chave do laboratório | Identifique-se no painel de acesso. |
| Registro 028 | Releia o documento encontrado na sala lacrada. |

Use o item em mãos no Java ou interaja com um bloco segurando o item na Bedrock. A primeira coleta grava uma cópia ou impressão pessoal. Você pode refazer leituras, usar o detector pelo registro, reabrir passagens e tentar os códigos novamente sem consumir os objetos. As portas físicas são compartilhadas. Cada pessoa precisa registrar as próprias pistas. As seis conquistas aparecem em **Progresso** no Java e dentro do registro na Bedrock, onde são internas ao add-on.

Craude e El Gato podem comentar o que você encontrou. Escute os passos nos corredores e confira o que mudou quando as luzes voltarem. Seis sons originais acompanham os locais, a leitura e as travas.

### Os visitantes

| Craude | Craude corrompido · Corrupted Craude |
| --- | --- |
| ![Craude no caminho da floresta](media/craude.png) | ![Craude corrompido durante a noite](media/craude_corrompido.png) |

Capturas do cliente Forge em um mundo de teste. O corpo laranja, os dois braços e as quatro pernas de Craude agora têm profundidade e movimentos independentes. As 12 animações incluem curiosidade, pequenos saltos, respostas a El Gato, medo e desaparecimento. Nos últimos estágios, o mesmo visitante pode retornar com as cores escurecidas, os olhos alterados e reações diferentes. Na Bedrock, o identificador histórico `thexerex:message` alterna entre personagem e placa. Na Java, o evento narrativo `thexerex:craude` também identifica a forma física.

O lugar que você visita toda madrugada pode deixar de ser seguro. As entidades levam em conta seus trajetos, abrigos, locais de mineração, exposição à escuridão, combates, fugas e outros jogadores. A memória mantém até oito pontos de interesse por pessoa na dimensão atual e perde detalhes antigos. Fica nos dados do mundo. Xerex pode observar de um telhado, esperar atrás de obstáculos, parar quando você olha e voltar depois de perder o interesse aparente.

Ao longo dos cinco estágios, períodos de calma alternam com passos que acompanham você, batidas de lados diferentes, silhuetas, sombras, vozes sem origem e manifestações durante tempestades. Há sustos sonoros, aparições periféricas e imagens próprias dos três personagens. Com as opções padrão, o sorteio dos eventos mais raros usa esperas de 75 a 225 minutos ativos, além das condições do encontro. A lua partida, a vigília de Craude e o encontro dos três podem levar horas para acontecer.

**Testes e limites.** Em Linux, o cliente Forge abriu um mundo de teste anterior e percorreu as quatro estruturas com interações automatizadas. O registro foi recuperado após reiniciar. Os GameTests também rodaram em um mundo novo. Nos servidores dedicados Bedrock 1.21.130.3 e 1.26.70.3 foram verificados o carregamento dos packs, as entidades, as estruturas e as portas. Os fluxos de formulários e de dois jogadores foram simulados nos testes de scripts. A importação pelo cliente Bedrock, a renderização, os formulários, o som nos dispositivos e partidas com vários jogadores ainda precisam de validação.

## Java Edition

1. Use **Minecraft Java 1.20.1**, Java 17 e [Forge 47.3.0](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html).
2. Baixe [GeckoLib 4.8.6 para Forge 1.20.1](https://modrinth.com/mod/geckolib/version/l8N3pwg6) e `TheXerex-Java-1.3.0.jar`. Se escolheu o ZIP, extraia o JAR.
3. Coloque os dois JARs na pasta `mods` da instância e inicie o perfil Forge. Ao atualizar, retire o JAR anterior. Os dados de progresso das versões anteriores são preservados. O protocolo de rede mudou, então atualize servidor e clientes juntos.

Pressione **X** no mundo ou abra **Mods → The Xerex → Config**. A tecla pode ser redefinida. Use as setas para mudar de página e **Restaurar página** para voltar aos padrões. Em servidores remotos, o menu mostra apenas os efeitos locais. No servidor dedicado, edite `config/thexerex-common.toml` com o servidor parado.

## Bedrock Edition

1. Use **Bedrock 1.21.130 ou mais recente** com suporte à Script API estável. Baixe `TheXerex-Bedrock-1.3.0.mcaddon` e abra o arquivo com o Minecraft. Aguarde a importação dos dois pacotes.
2. Nas configurações do mundo, ative **The Xerex • Behavior** e confirme **The Xerex • Resources** em Pacotes de Recursos. Inicie o mundo. Os pacotes usam `@minecraft/server` 2.4.0 e `@minecraft/server-ui` 2.0.0, sem exigir experimentos.
3. Para configurar, **agache-se com uma bússola na mão e interaja com um bloco**. Cada jogador ajusta os próprios efeitos. Operadores também configuram o mundo e os eventos. Marque a opção de restauração e envie o formulário para redefinir a página.

Em servidor dedicado compatível, extraia os dois arquivos MCPACK do MCADDON e descompacte cada um em uma subpasta de `behavior_packs` ou `resource_packs`. No mundo, adicione os valores de `header.uuid` e `header.version` de cada manifesto como `pack_id` e `version` nas listas de `world_behavior_packs.json` e `world_resource_packs.json`, respectivamente. Preserve os demais pacotes.

**Plataformas previstas** incluem Windows, Android, iOS e iPadOS. Realms depende do suporte aos pacotes e às APIs do mundo. Xbox, PlayStation e Nintendo Switch dependem do acesso oficial a um mundo, servidor ou Realm compatível que distribua os recursos. A instalação direta em consoles não é garantida. Essas plataformas e o desempenho móvel ainda não foram testados. As duas edições têm mundos, servidores e instalações separados.

## Áudio e acessibilidade

Os 18 trechos isolados usam os marcadores da gravação original e têm uma espera própria de dois a cinco minutos. A reprodução completa tem prioridade. Os trechos só entram quando sorteados, sem reiniciar a espera da conversa.

A conversa de 62,38 segundos começa a surgir no segundo dia. O intervalo padrão é de 10 a 25 minutos ativos por jogador, excluindo sono e reprodução. Perto do fim da espera, o ambiente pode antecipar a cena dentro dos limites escolhidos. A pausa antes de “Xerex é um vírus” pode terminar com uma aparição.

| Recurso | Java | Bedrock |
| --- | --- | --- |
| Voz | Cursor de amostras do OpenAL, categoria Voz, fonte móvel e início compartilhado entre ouvintes elegíveis | Posição inicial da fonte, som por jogador e relógio de ticks do servidor |
| Animação | GeckoLib e intensidade da voz em janelas de 10 ms | Molang e controladores com atualização de expressão a cada 100 ms. Latência e lentidão do servidor podem deslocar movimentos e legendas |
| Encontros | Navegação do Forge e placas locais | Desvio de obstáculos por rotas curtas, placas temporárias visíveis no mundo e efeitos de câmera |
| Persistência | Dados do jogador no mundo Java | Propriedades dinâmicas do jogador e do mundo Bedrock |

Há sons repentinos, distorções e sustos. **Flashes e luz intensa vêm desligados.** Desative também sustos, distorções e iluminação para reduzir estímulos. A dificuldade Pacífico e o modo Criativo impedem ataques. Selecione Português (Brasil) ou English (US) no Minecraft.

- **Pessoal** · Volume geral, sustos, distorções, luzes e controles da gravação. Na Java, estão em `config/thexerex-client.toml`. Use `memeEnabled`, `memeVolume`, `memeSpatial`, `memeEntitySync`, `memeSubtitles` e `memeVisualEffects`.
- **Mundo** · Intensidade, frequência de aparições, dificuldade, progressão, chance de susto e 40 controles de eventos. `memeEnabled` controla o evento no servidor. `memeMinMinutes` e `memeMaxMinutes` aceitam 1 a 240. `memeFrequency` acima de 1 favorece esperas curtas e abaixo de 1 favorece as longas.

### Controles da investigação

O servidor ajusta `structures`, `storyRate` e `storyFear` entre 0 e 2. O padrão é 1. O primeiro muda a chance de estruturas, o segundo regula eventos narrativos e o terceiro ajusta a tensão. Cada jogador controla o volume dos novos sons, efeitos visuais, sustos locais e avisos em `storyVolume`, `storyVisual`, `storyJumps` e `storyNews`.

O Forge gera cada local como um recurso de bioma dentro de um chunk. Na Bedrock, a geração nativa marca pedras candidatas em chunks novos. Ao se aproximar, o script restaura a pedra, verifica o terreno carregado e pode colocar um modelo completo. Alterações de frequência afetam apenas candidatos ainda não processados. Áreas antigas ficam como estão. Terrenos inadequados são descartados. As estruturas usam blocos comuns e podem ser mineradas. Se um painel for removido antes da descoberta, procure outro local do mesmo tipo.

### Controles de terror

| Opção | Efeito |
| --- | --- |
| `adaptiveAI` | Ativa as decisões por hábitos e a memória de locais. |
| `companion` e `corruption` | Controlam a presença física e a corrupção de Craude. As mensagens continuam disponíveis. |
| `tension`, `pursuit`, `rareRate` | Ajustam a seleção dos novos eventos, a frequência das perseguições e a espera entre eventos raros. Use 1 como referência e 0 em `rareRate` para desativar os raros. |
| `clips` e `listenClips` | Permitem as falas isoladas no mundo e a reprodução para o ouvinte, respectivamente. |
| `atmosphere` e `scareChance` | Ajustam os efeitos locais e a chance de susto definida pelo servidor. |

Ao atualizar o add-on, importe a versão nova e verifique se os dois pacotes ativos exibem **1.3.0**. Os UUIDs originais foram preservados.

## English

A five-day psychological horror story inspired by a Brazilian ShareX meme. Talk to El Gato on day one. Unsettling questions and recorded voices follow on day two. Craude leaves warnings as Xerex begins watching on day three. El Gato changes on day four. From day five, expect chases and sudden scares. Darkness, mining, isolation and exploration influence encounters. Progress is saved per player. Offline time does not count. Storage and disconnect warnings are fictional.

### The Mystery Update · Incident 028

A cupboard camera caught the cabin before anyone unpacked the computer. Was Xerex ever just a screen capture tool? Investigate at your own pace. This optional mystery has no final ending and runs independently of the five-day progression.

- Explore newly generated Overworld terrain for a forest cabin or the observer’s house. Read the lecterns. Compare files 001, 007, 014, 021 and 028. Watch for a projecting shelf, signs, map tables and unusual doorways in the underground facility and the rare laboratory.
- Press **J** in Java or **sneak and tap a block with a clock** in Bedrock. The case file tracks 21 discoveries per player, including locations, documents, objects, accounts and puzzles. Six Java advancements have in-pack equivalents in the Bedrock case file, separate from platform achievements.
- Try the corrupted fragment on a shelf, scan loaded chunks with the observation device, read Craude’s diary, present the lab key and revisit Record 028. Use items in hand in Java or interact with a block holding one in Bedrock. Your case retains imprints, a scanner and document copies. Codes can be retried without losing items. Opening a shared door leaves other players’ clues intact.
- Ask Craude and El Gato about what you found. Six new sounds accompany discoveries, locks and abandoned sites. A corridor can become a pursuit route.

World controls `structures`, `storyRate` and `storyFear` range from 0 to 2 with a default of 1. They adjust site frequency, narrative events and tension. Personal controls `storyVolume`, `storyVisual`, `storyJumps` and `storyNews` cover audio, visuals, scares and discovery notices.

Forge uses biome features. Bedrock marks candidate stones during new chunk generation, restores each stone on approach and checks loaded terrain before placing a template. Changing frequency affects only unprocessed candidates. Existing terrain is not retrofitted. Unsuitable sites are skipped. If someone mines a panel before you read it, look for another site of the same type.

**The visitors** · Craude has an articulated orange body, four legs, two arms, a corrupted variant and twelve animations. He reacts to El Gato’s questions and can warn you about Xerex. The screenshots above were taken in the Forge client. Bedrock reuses the original message identifier for both the visitor and the temporary board.

The local behavior model keeps up to eight frequently visited spots in the current dimension. Mining, shelters, darkness, fighting and fleeing can change how Xerex stalks you. Quiet stretches can end with rooftop watchers, moving footsteps, cross-room knocks, storms or peripheral scares. Rare encounters such as the broken moon, the vigil and all three characters appearing together have a default 75–225 active minute timer and additional scene conditions.

**Java installation** · Use Minecraft 1.20.1, Java 17, [Forge 47.3.0](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) and [GeckoLib 4.8.6](https://modrinth.com/mod/geckolib/version/l8N3pwg6). Extract the mod JAR if using the ZIP. Place it and GeckoLib in `mods` on every client and the server. Remove the old mod JAR. The new network protocol requires matching versions. Existing Java progress carries over. Press **X** or open **Mods → The Xerex → Config**. Remote players only see personal options. Dedicated server owners can edit `config/thexerex-common.toml` while stopped.

**Bedrock installation** · Open the MCADDON in Minecraft Bedrock 1.21.130 or later. Wait for both imports, enable The Xerex • Behavior and verify The Xerex • Resources in world settings. No experiments are required. On compatible dedicated servers, unpack each nested MCPACK into its respective pack directory. Add each manifest header UUID and version to the world's corresponding pack list. **Sneak and interact with a block while holding a compass** to open settings. Only operators can change world options. Each page includes a reset option.

**Audio and accessibility** · From day two, a 62.38-second recording can play every 10–25 active minutes, excluding sleep and playback. Both editions use the same 18 speech cues, cave variation and bilingual subtitles. Java follows the OpenAL sample cursor and moving source, with a common start for nearby eligible listeners. Bedrock uses a fixed origin, individual playback and server ticks. Its 100 ms expression updates can drift under lag. Bedrock uses local obstacle avoidance, temporary sign entities and camera effects. Worlds and servers remain separate across editions.

Adjust volume, spatial audio, subtitles, animation sync, jumpscares, lighting and distortions locally. Flashes and intense light are off by default. Peaceful and Creative prevent attacks. World settings include progression, difficulty, individual events and voice timing. Frequency above 1 favors shorter waits within the configured range.

**New settings** · Operators can adjust adaptive memory, Craude’s visits and corruption, psychological tension, pursuit frequency, scare chance, rare events and isolated lines. The 18 excerpts share the original timing markers. They have a separate 2–5 minute cooldown and leave the full recording timer intact. Listeners can turn off clips and adjust atmospheric effects. When upgrading Bedrock, verify both active packs show 1.3.0. Their UUIDs are unchanged.

**Testing and limits** · Linux Forge client and GameTests, plus dedicated Bedrock servers 1.21.130.3 and 1.26.70.3 with all four templates and gates tested. Form and player interactions were simulated separately. Bedrock client import, visuals, audio, forms, multiplayer sessions and mobile performance remain unverified. Targets include Windows, Android, iOS and iPadOS. Realms requires support for the packs and stable APIs. Xbox, PlayStation and Nintendo Switch access depends on officially supported worlds, servers or Realms. Direct console installation is not guaranteed.

## Build

Na raiz do repositório, use JDK 17, Node.js 24, npm e Python 3.10 ou superior. No Windows use `gradlew.bat`.
From the repository root, use JDK 17, Node.js 24, npm and Python 3.10 or newer. Use `gradlew.bat` on Windows.

```sh
python3 tools/structures.py --check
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

Depois de editar os modelos de salas ou o conteúdo dos livros, execute `python3 tools/structures.py` na raiz para atualizar os dois formatos de estrutura.
After editing room layouts or book contents, run `python3 tools/structures.py` from the root to refresh both native template formats.

Os modelos Blockbench, animações, texturas e sons em `java/src/main/resources/assets/thexerex` são compartilhados. A compilação Bedrock usa os marcadores de `VoiceTrack.java` e o envelope da gravação. Edite os arquivos de origem, pois os pacotes em `build/` são regenerados.
The Bedrock build reads shared Blockbench assets, animations, textures, audio, voice envelope and Java speech markers. Edit the sources. The build regenerates staged packs.

[Bedrock 1.21.130](https://learn.microsoft.com/en-us/minecraft/creator/documents/update1.21.130?view=minecraft-bedrock-stable) · [Script API](https://learn.microsoft.com/en-us/minecraft/creator/scriptapi/minecraft/server/minecraft-server?view=minecraft-bedrock-stable) · [Server UI](https://learn.microsoft.com/en-us/minecraft/creator/scriptapi/minecraft/server-ui/minecraft-server-ui?view=minecraft-bedrock-stable)

## Créditos · Credits

Criação de fãs de Jhontropinha, inspirada no meme de El Gato, Craude e Xerex e na progressão de terror de Verity. A nova aparência de Craude é uma homenagem não oficial ao mascote do Claude, da Anthropic. O responsável pelo projeto forneceu a referência visual e confirmou autorização para adaptar e distribuir o modelo original e sua variante corrompida nas duas edições. A modelagem, as animações, as texturas e os efeitos ambientais foram produzidos para o projeto. A gravação do meme foi fornecida pelo responsável pelo projeto, que confirmou autorização para redistribuição pública nas edições Java e Bedrock. Forge, GeckoLib, Gradle e Minecraft Script API. A capa usa DejaVu Sans.

Independent fan project by Jhontropinha, inspired by the Brazilian meme and Verity’s progression. The project owner supplied the recording and confirmed public redistribution rights for both editions. Craude’s appearance is an unofficial tribute to Anthropic’s Claude mascot. The project owner supplied the reference and confirmed permission for the 3D adaptation and distribution of both the normal and corrupted forms. Cover typography uses DejaVu Sans.

Sem associação oficial ou endosso da Anthropic, de El Gato, ShareX, Mojang, Microsoft, Minecraft ou dos desenvolvedores de Verity. No official affiliation or endorsement by any of these parties.
