# Junner's Boss and Mob Scaling

Mod complementar para **Minecraft 1.21.1 (NeoForge)** que integra o sistema de **World Tier do
Apotheosis** aos bosses e monstros de outros mods.

O Apotheosis já escala monstros por tier, mas **apenas defensivamente** (armadura, armor toughness,
redução de dano). Ele **não escala `max_health` nem `attack_damage`**, o que faz bosses de mods
externos ficarem fracos no tier final (Pinnacle). Este mod preenche essa lacuna com
**multiplicadores independentes por atributo e por tier**.

## Requisitos

- JDK 21 (o Gradle baixa automaticamente via `foojay-resolver`, mas ter um JDK 21 instalado ajuda).
- Apotheosis **8.x** (dependência obrigatória, resolvida via Modrinth Maven).

## Como compilar

```bash
./gradlew build
```

O jar gerado fica em `build/libs/junners_boss_and_mob_scaling-<versão>.jar`.

> Na primeira execução o Gradle baixa o NeoForge, o Minecraft e o Apotheosis (pode demorar).
> Use `./gradlew --refresh-dependencies` se faltar alguma dependência.

Executar o cliente/servidor de desenvolvimento:

```bash
./gradlew runClient
./gradlew runServer
```

Rodar os testes:

```bash
./gradlew test
```

## Como funciona

1. **Detecção do tier** (`tier.TierResolver`): lê o World Tier do jogador mais próximo via API
   pública do Apotheosis (`WorldTier.getTier`), no momento do spawn/join da entidade.
2. **Scaling de atributos** (`scaling.AttributeScaler`): aplica `AttributeModifier` idempotente
   (`addOrReplacePermanentModifier`) sobre `Attributes.MAX_HEALTH` e `Attributes.ARMOR`.
3. **Scaling de Attack Damage** (`scaling.DamageScaler`): multiplica o dano no
   `LivingIncomingDamageEvent`, cobrindo melee, projéteis e magia de forma uniforme.
4. **Persistência** (`attachment.ScalingAttachments`): guarda o tier aplicado e o multiplicador de
   dano em anexos (attachments) serializados e **reaplica de forma idempotente** no join da
   entidade — o scaling sobrevive a save/load, chunk load, teletransporte e troca de dimensão.
5. **Scaling por jogadores** (`ScalingEngine.playerMultiplier`): vida e dano usam expoentes
   independentes por categoria (`jogadoresPróximos ^ expoente`), com reavaliação dinâmica (~2s).
   A armadura não recebe multiplicador de jogadores.
6. **Categorias de boss** (`scaling.EntityClassifier`): entidades com `ServerBossEvent` entram em
   **Boss** por padrão. As listas `mini_boss_entities`, `boss_entities` e `world_boss_entities`
   definem categorias manualmente, com prioridade World Boss > Mini-Boss > Boss.
   Entidades fora das listas e sem boss bar seguem as regras de monstros comuns.
7. **Ice and Fire CE** (opcional): dragões selvagens Stage 3/4/5 são Mini-Boss/Boss/World Boss;
   Hydra e Sea Serpent antigo são Boss; Gorgon, Cyclops, Sea Serpent comum, Death Worm gigante
   e Dread Lich são Mini-Boss. Outros mobs de combate usam Common. Criaturas domesticadas,
   dragões jovens e criaturas não combatentes ficam excluídos. Invaders e Elites do Apotheosis
   também ficam excluídos. A integração usa os IDs `iceandfire:*`, sem dependência do mod.
8. **Eternal Starlight** (opcional): The Gatekeeper, Starlight Golem e Lunar Monstrosity são
   Boss; Permafrost é Mini-Boss. A classificação usa os IDs `eternal_starlight:*`, sem
   dependência do mod. As listas manuais continuam tendo prioridade.

O mod é **server-side** no scaling (atributos sincronizam automaticamente), e **cliente+servidor** para a
interface (abaixo).

## Interface (tela)

- Abra com **Ctrl+S** (configurável) ou o comando **`/apothboss_scaling`**.
- **Client opcional**: o mod funciona num servidor mesmo que o cliente **não** o tenha instalado (o scaling é
  server-side). Sem o mod no cliente, apenas a tela fica indisponível — os packets da tela são registrados como
  *optional*, então clientes sem o mod não são desconectados.
- Mostra o **tier atual**, os **multiplicadores por tier**, os **toggles**, as **listas**
  e as **entidades escaladas próximas**.
- **Edição in-game** (multiplicadores, toggles, listas) — **apenas para operadores** (permissão nível 2,
  mesmo critério do comando `set_world_tier` do Apotheosis). Para não-OP a tela fica em modo somente leitura.

## Configuração

O arquivo é gerado em `<server dir>/config/junners_boss_and_mob_scaling.toml`.
Se `config/apothboss_scaling-server.toml` existir, seus valores são copiados para o novo nome na primeira execução.
O ID interno do mod e o comando `/apothboss_scaling` permanecem iguais para preservar a compatibilidade com saves existentes.
Destaques:

- `general.enabled`, `scale_common_mobs`, `scale_bosses` — toggles gerais.
- `general.max_health`, `general.attack_damage`, `general.armor` — ativa/desativa cada atributo.
- `general.excluded_entities`, `general.mini_boss_entities`, `general.boss_entities`,
  `general.world_boss_entities` — listas por entity id (`modid:entidade`).
- `multipliers.<tier>.max_health` / `.attack_damage` / `.armor` — multiplicadores por tier
  (`haven`, `frontier`, `ascent`, `summit`, `pinnacle`).
- `mini_boss_multipliers.<tier>`, `boss_multipliers.<tier>` e
  `world_boss_multipliers.<tier>` — curvas de vida, dano e armadura de cada categoria.
  Armor Toughness permanece sem multiplicador adicional (1.0×).
- `player_scaling.enabled`, `radius`, `dynamic` e os expoentes de vida/dano por categoria
  (Mini-Boss 0.10/0.00, Boss 0.20/0.00, World Boss 0.30/0.05).
  Ao carregar um mundo, os seis expoentes antigos são atualizados apenas quando ainda correspondem
  exatamente aos padrões anteriores; valores personalizados são preservados.
- `mod_scaling.minecraft` / `.default` / `.overrides` — fator extra por mod, aplicado sobre o
  multiplicador do tier (`final = tier × mod`). `minecraft` = mobs vanilla (padrão 1.0), `default` =
  outros mods (padrão 1.0), e `overrides` = lista `"modid:multiplicador"` por mod específico.

Os botões de preset existentes alteram Common e Boss; Mini-Boss e World Boss têm curvas
independentes, editáveis e restauráveis na aba Tiers. Configurações de mundos já existentes
preservam valores personalizados até serem redefinidas na interface ou no TOML.

## Status

| Fase | Estado |
|---|---|
| Fase 0 — Investigação | ✅ concluída (`docs/fase-0-relatorio-tecnico.md`) |
| Fase 1 — Arquitetura | ✅ concluída (`docs/fase-1-arquitetura.md`) |
| Fase 2 — MVP | ✅ implementado (este código) |
| Fase 3 — Compatibilidade | pendente |
| Fase 4 — Balanceamento/presets | pendente |
