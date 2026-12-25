# FusionEnchanting

**Version 1.0.0 · Paper 1.21 · Java 21 · Apache-2.0**

Combine two enchanted books in a vanilla anvil to unlock **50 fusion abilities across 16 equipment types**. Pull a monster toward you with a trident, replant crops with a hoe, or turn a long-range bow shot into a harder hit. Both source enchantments keep working alongside the new ability.

[Quick start](#quick-start) · [All 50 fusions](#all-50-fusions) · [Commands](#commands) · [Installation](#installation) · [Configuration](#configuration) · [Build](#build)

> **Compatibility warning:** Use FusionEnchanting as your server’s only enchantment plugin. Running it alongside AdvancedEnchantments, ExcellentEnchants or other enchantment plugins is unsupported. They may change the same anvil results, enchanting table rolls, item lore or ability effects.

## Quick start

1. **Create a fusion book.** Combine a Sharpness III book and a Fire Aspect I book in an anvil. Check the preview for **Infernal Edge II**. This recipe adds 3 XP levels to the normal merge cost.
2. **Apply it.** Place a compatible sword on the left and the fusion book on the right. Pay the normal anvil cost. The tooltip shows the fusion name and tier in place of the two source enchantments.
3. **Try it in Survival or Adventure.** A charged hit extends the burn by 5.25 seconds. After the 3.4-second cooldown, hit the target again while it’s burning for **+3.5 damage**.

Run `/fusion guide` to browse recipes in-game. Try `/fusion guide sharpness` to search by ingredient or `/fusion info infernal_edge` to check the effects and costs on your server.

### How tiers work

The levels on the two source enchantments determine the fusion tier. Upgrade either source in an anvil to work toward the next tier.

| Source books | Result | Extra burn | Cooldown |
|---|---|---:|---:|
| Sharpness I + Fire Aspect I | Infernal Edge I | 3 s | 4 s |
| Sharpness III + Fire Aspect I | Infernal Edge II | 5.25 s | 3.4 s |
| Sharpness V + Fire Aspect II | Infernal Edge III | 7.5 s | 2.8 s |

Both sources at the listed recipe levels give **tier III**. Most recipes have three tiers. **Blast Arrow** jumps from I to III, and **Trailblazer** is always III because both sources max out at I.

By default, tiers II and III shorten cooldowns by 15% and 30%. Standard power scaling is 1.75× and 2.5×, though some abilities use their own values. Cooldowns follow the player and recipe, so swapping items won’t reset them.

## All 50 fusions

Each item can hold **one fusion**. Shared recipes appear once in the table. For example, an axe has five choices: two axe recipes and three shared tool recipes.

| Equipment | Fusions |
|---|---|
| Sword | Infernal Edge, Blade Storm, Brutal Force, Executioner, Holy Flame, Soul Reaper, Scorched Venom, Flame Burst |
| Axe | Battle Rhythm, Gravekeeper |
| Bow | Hellfire, Impact, Blast Arrow, Deadeye |
| Crossbow | Volley, Railshot, Cover Fire, Flare Bolt |
| Trident | Stormcaller, Tempest, Wave Rider, Harpoon |
| Mace | Meteor †, Shockwave †, Comet, Implosion |
| Shared tools: pickaxe, axe, hoe, shovel | Excavator, Workhorse, Preservation |
| Pickaxe | Prospector, Miner’s Luck, Prosperity † |
| Hoe | Harvest † |
| Shovel | Trailblazer † |
| Fishing rod | Master Angler, Rapid Reel, Campfire Catch, Angler’s Insight † |
| Shared armor: helmet, chestplate, leggings, boots | Retribution, Molten Guard, Reactive Armor, Deflection, Fortified, Bloodforged † |
| Helmet | Aquanaut, Deep Breath |
| Boots | Amphibious, Glacial Step †, Soulbound Steps † |
| Shield or elytra | Endurance † |

**† Treasure recipes** use Mending, Frost Walker, Soul Speed or Wind Burst. All 50 recipes can be made in an anvil. By default, only the 40 unmarked recipes appear in chest loot, as bonus books when fishing or in librarian trades.

### Getting and keeping fusions

- **Anvil:** Each book must contribute one source and the merge must match exactly one enabled recipe. Two fused items cannot be combined. The vanilla *Too Expensive!* limit still applies.
- **Enchanting table:** Matching rolls can fuse books or gear directly. For ordinary enchanting, use `/fusion toggle` before rolling. This also switches off automatic book fusion in anvils until you toggle it back on. Existing fusions still work.
- **Repairs and smithing:** Anvil repairs, netherite upgrades and armor trims preserve the fusion. A grindstone removes it.
- **Extraction:** Hold fused gear and run `/fusion extract` with **1 plain book and 3 XP levels**. The fusion, both source enchantments and the prior-work penalty transfer to the book. You keep the gear and its other enchantments.

## Commands

Alias: `/efusion`. Recipe IDs use lowercase words separated by underscores, without apostrophes. Examples: `battle_rhythm`, `miners_luck` and `anglers_insight`.

| Command | Purpose |
|---|---|
| `/fusion help` | Show help and clickable guide links. |
| `/fusion guide [id/enchant]` | Browse the interactive menu by category, recipe or ingredient. Aliases: `/fusion gui` and `/fusion wiki`. |
| `/fusion book [id/enchant]` | Open the written-book guide. |
| `/fusion recipes [page]` | Browse the catalog in chat. Click a recipe for details. |
| `/fusion info <id>` | Check ingredients, available tiers, costs and limits. |
| `/fusion inspect` | Inspect the item in your main hand and refresh its tooltip. |
| `/fusion extract` | Move a fusion from equipment onto a book. |
| `/fusion notify` | Toggle activation and cooldown messages in the action bar. |
| `/fusion toggle` | Toggle automatic fusion at the anvil and enchanting table for yourself. |
| `/fusion stats` | View your statistics and progress toward six milestones. |
| `/fusion give <player> <id> [level]` | Give an online player a fusion book. Use an available tier from 1 to 3. Defaults to 3. |
| `/fusion reload` | Reload settings and invalidate active anvil previews. |

## Installation

1. Remove any older FusionEnchanting JAR and place `fusionenchanting-1.0.0.jar` in your Paper server’s `plugins/` folder.
2. Start the server with Java 21. The plugin generates `plugins/FusionEnchanting/config.yml`.
3. Join the server and run `/fusion guide` to browse enabled recipes.

### Permissions

| Permission | Default | Access |
|---|---|---|
| `enchantmentfusion.use` | Everyone | Create, apply, extract and use fusions. |
| `enchantmentfusion.recipes` | Everyone | Browse recipes, inspect items and view statistics. |
| `enchantmentfusion.admin` | Operators | Give fusion books. |
| `enchantmentfusion.reload` | Operators | Reload configuration. |

## Configuration

Fusion abilities in PvP are **off by default** (`allow-pvp-abilities: false`). Use `disabled-worlds` to exclude worlds. Under `fusions.<id>`, adjust `enabled`, `extra-levels`, `cooldown-seconds`, `chance` or `power` for a specific recipe. Edit the generated file, then run `/fusion reload`. See the [default configuration](src/main/resources/config.yml) for all 50 recipes.

**Want vanilla equipment rolls but keep fusion books?** Set `discovery.table-equipment-fusion` to `false`. Players can still make fusion books in anvils and apply them to gear.

### Discovery settings

These keys belong under `discovery` in `config.yml`. Chances range from 0 to 1.

| Key | Default | Purpose |
|---|---|---|
| `treasure-recipes` | `false` | Include † recipes in chests, fishing and librarian trades. |
| `table-equipment-fusion` | `true` | Allow the enchanting table to fuse equipment directly. |
| `table-book-chance` | `0.2` | Chance to add a non-treasure partner to an eligible single-enchantment book roll at level 20 or higher. |
| `loot-chance` / `rare-loot-chance` | `0.05` / `0.12` | Chance of a bonus book in ordinary or high-tier loot chests. |
| `fishing-chance` | `0.2` | Chance of a bonus book when reeling in a regular enchanted book. |
| `librarian` | `true` | Enable fusion trades. An Expert librarian without a fusion trade can gain one on interaction. |
| `librarian-novice-chance` / `librarian-chance` | `0.35` / `0.5` | Chance to replace an eligible new book trade at Novice or Apprentice / Journeyman or above. |

## Build

With JDK 21 and Maven installed, run `mvn clean package`. The output is `target/fusionenchanting-1.0.0.jar`.

Developed by **LEAP**. Licensed under the [Apache License 2.0](LICENSE).
