![The Xerex — 28 GB, 05 dias](cover.png)

# The Xerex · V1.0.0

**Minecraft Java 1.20.1 · Forge · Terror psicológico · PT-BR / EN**

[Baixar no GitHub Releases](https://github.com/Jhontropinha/TheXerex/releases)

Na primeira manhã, El Gato pode perguntar se você trouxe peixe. Na segunda, ele só quer saber quem instalou o Xerex. Quando Craude consegue falar com você, já existe outra presença na casa.

The Xerex transforma o meme brasileiro do ShareX em uma história de cinco dias. A tensão continua aumentando depois do quinto dia. Há pausas e encontros aleatórios, e o tempo de cada jogador conta separadamente, inclusive em mundos já existentes.

## À espreita

- **El Gato** é um visitante felino. Converse com ele usando o botão de interação. As mudanças no olhar, nas marcas do rosto e no modo como ele segue você antecipam a transformação.
- **Craude** deixa mensagens e placas temporárias. Os avisos de espaço em disco e as desconexões fazem parte da ficção e não afetam o computador ou a conexão.
- **Xerex** observa, procura cobertura e tenta se aproximar quando você desvia o olhar. Durante uma perseguição, tente interromper a linha de visão. Uma porta fechada pode fazer a criatura procurar outra rota.

A direção dos encontros considera a escuridão, o horário, a exploração, a mineração recente, a presença de outros jogadores e as últimas aparições. Dormir adianta a contagem. O tempo desconectado não conta. A progressão fica nos dados do jogador. Aparições são transitórias e as placas são renderizadas apenas para a pessoa que recebeu o aviso.

## Instalação

1. Use **Java 17** e instale o [Minecraft Forge 47.3.0 para 1.20.1](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html).
2. Baixe [GeckoLib 4.8.6 para Forge 1.20.1](https://modrinth.com/mod/geckolib/version/l8N3pwg6) e o JAR do [The Xerex](https://github.com/Jhontropinha/TheXerex/releases). Se escolheu o ZIP, extraia-o primeiro.
3. Coloque os dois arquivos JAR na pasta `mods` da instância. Inicie o perfil Forge. Em multiplayer, instale as mesmas versões no servidor e em todos os clientes.

**Acessibilidade** — Há sons repentinos, distorções, simulações de desconexão e sustos. Flashes e iluminação intensa vêm desligados. Para ajustar antes de entrar no mundo, abra o jogo uma vez, feche-o no menu e edite os arquivos em `config/`.

| Arquivo | Opções |
| --- | --- |
| `thexerex-client.toml` | `volume` de 0 a 1. Use `false` em `jumpscares`, `distortions`, `lightingEffects`, `flashes` e `intenseLighting` para reduzir estímulos. |
| `thexerex-common.toml` | `intensity`, `appearanceFrequency`, `difficulty` e `daySpeed` usam 1 como referência. `scareChance` vai de 0 a 1 e controla o susto no primeiro ataque. A seção `[events]` permite desativar cada evento. Em multiplayer valem os ajustes do servidor. |

No modo Pacífico e para jogadores no Criativo, os visitantes não atacam. Eventos visuais e sonoros ainda podem ocorrer. Escolha Português (Brasil) ou English (US) nas opções de idioma do jogo.

## Compilar e testar

Com um JDK 17, execute na raiz do repositório. No Windows use `gradlew.bat`.

```sh
./gradlew -PgameTests runGameTestServer -x downloadAssets
./gradlew clean build
```

A primeira tarefa usa um mundo de teste em `run/gameTestServer`. A segunda valida os recursos e gera `build/libs/TheXerex-1.0.0.jar` sem as classes de teste. Para abrir o cliente de desenvolvimento, use `./gradlew runClient`. Os modelos GeckoLib editáveis no Blockbench ficam em `src/main/resources/assets/thexerex/geo`, junto das pastas de animações, texturas e áudio.

## English

An unofficial five-day psychological horror story inspired by a Brazilian meme. Talk to El Gato, follow Craude’s warnings and keep track of who is watching you. The storage and disconnect messages are fictional. Progress is per player and saved with the world.

Install Java 17, Minecraft Java 1.20.1, Forge 47.3.0 and GeckoLib 4.8.6 for Forge. Put both the GeckoLib and The Xerex JARs in the instance’s `mods` folder on the server and every client. Before playing, set `jumpscares`, `distortions` and `lightingEffects` to `false` in `config/thexerex-client.toml` to reduce sudden stimuli. Flashes and intense lighting are off by default.

## Créditos

Criação de fãs de Jhontropinha. Conceito inspirado no meme de El Gato, Craude e Xerex e na progressão de terror de Verity. Personagens visuais, modelos, texturas, animações e efeitos sonoros originais do projeto. Animação com GeckoLib, plataforma Minecraft Forge e compilação com Gradle. A capa usa DejaVu Sans.

Projeto independente, sem associação oficial ou endosso de El Gato, ShareX, Mojang, Microsoft, Minecraft ou dos desenvolvedores de Verity.
