# Junner's Boss and Mob Scaling

A NeoForge mod for **Minecraft 1.21.1** that scales hostile mobs and bosses using the nearest player's **Apotheosis World Tier**. It adds configurable health, damage, and armor scaling, with separate multipliers for common mobs, mini-bosses, bosses, and world bosses. It does not change Apotheosis item reforging or armor toughness.

## Requirements

- Minecraft 1.21.1, NeoForge 21.1+, and Apotheosis 8.x.
- Java 21 to build from source.
- Ice and Fire CE and Eternal Starlight are optional. Their entity rules activate only when those entities are present.

## How scaling works

- On spawn or when an entity joins a level, the mod reads the nearest player's Apotheosis World Tier. If no player is available at that point, the entity is not scaled.
- Common hostile mobs use the `multipliers` curve. Bosses use separate `mini_boss_multipliers`, `boss_multipliers`, and `world_boss_multipliers` curves.
- Manual entity lists take priority: `world_boss_entities`, then `mini_boss_entities`, then `boss_entities`. Otherwise, an entity with a `ServerBossEvent` boss bar is treated as a boss. Other hostile mobs are common mobs.
- Maximum health and armor use persistent attribute modifiers. Damage dealt by scaled mobs is multiplied in the incoming damage event, including melee, projectile, and magic damage. The mod preserves the mob's health percentage when its maximum health changes.
- Extra per-mod multipliers can be applied to vanilla mobs, other mods by default, or named mod IDs. Boss armor is capped separately from common mob armor.
- Nearby player counts affect boss health and damage through configurable exponents. The default exponents are Mini-Boss 0.10/0.00, Boss 0.20/0.00, and World Boss 0.30/0.05 (health/damage). Armor is unaffected by player count. Dynamic recalculation runs about every two seconds when enabled.
- Applied scaling is stored on the entity and reapplied when the entity joins a level. Apotheosis Invaders and Elites, as well as entities in `excluded_entities`, are excluded.

### Optional entity rules

**Ice and Fire CE:** Wild dragons at stages 3, 4, and 5 are mini-bosses, bosses, and world bosses respectively. Hydra and ancient Sea Serpents are bosses. Gorgons, Cyclopes, ordinary Sea Serpents, giant Death Worms, and Dread Liches are mini-bosses. Other combat mobs are common mobs; tamed creatures, young dragons, and noncombat creatures are excluded. These rules use `iceandfire:*` entity IDs and do not require Ice and Fire CE as a dependency.

**Eternal Starlight:** The Gatekeeper, Starlight Golem, and Lunar Monstrosity are bosses; Permafrost is a mini-boss. These rules use `eternal_starlight:*` entity IDs. Manual lists still take priority.

## In-game screen

Install the mod on the client to open its screen with **Ctrl+S** (remappable) or the client command **`/junners_boss_and_mob_scaling`**. The screen shows the current tier, multipliers, settings, entity lists, and nearby scaled mobs. Operators with permission level 2 can edit the settings; other players can view them.

The mod can run on a server without being installed on the connecting client. Scaling happens on the server, and screen packets use an optional network channel. Clients without the mod simply cannot use the screen.

## Configuration

The config is generated at `<server dir>/config/junners_boss_and_mob_scaling.toml`. If the old `config/apothboss_scaling-server.toml` exists and the new file does not, its values are copied on first startup. The mod ID, resource namespace, and client command are `junners_boss_and_mob_scaling`. Existing attribute modifiers from the former `apothboss_scaling` namespace are removed when affected mobs are scaled again.

| Section | Purpose |
| --- | --- |
| `general` | Enable scaling, select attributes and mob types, turn on debug logging, and set exclusion or manual boss lists. |
| `multipliers` | Common mob health, damage, and armor per tier: `haven`, `frontier`, `ascent`, `summit`, `pinnacle`. |
| `mini_boss_multipliers`, `boss_multipliers`, `world_boss_multipliers` | Independent health, damage, and armor curves for each boss category. |
| `player_scaling` | Nearby-player radius, dynamic updates, and category-specific health/damage exponents. |
| `mod_scaling` | Extra multipliers for `minecraft`, `default`, and `overrides` entries such as `"iceandfire:1.7"`. |
| `limits` | Separate armor caps for common mobs and bosses. |

The preset buttons update the common mob and boss curves. Mini-boss and world boss curves can be edited or reset independently in the Tiers tab. Existing custom config values are preserved unless you change them in the screen or TOML.

## Build

```bash
./gradlew build
```

The JAR is written to `build/libs/junners_boss_and_mob_scaling-<version>.jar`. The Gradle build downloads the required development dependencies. For local development, use `./gradlew runClient` or `./gradlew runServer`. Run tests with `./gradlew test`.
