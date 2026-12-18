# Loot & Datapacks

How other mods, datapacks and command blocks can **create**, **roll** and **match** YUP plushes without touching Java. Everything on this page is plain JSON (or a `/give`) and works identically on NeoForge and Fabric.

Plushes are **not** separate items. Every plush is the single `yup:plush` item; *which* plush a stack is lives in its `minecraft:block_entity_data` component. That gives you two routes:

1. **Name one fixed plush** with vanilla's `minecraft:set_components` (or a `/give` with components).
2. **Roll a plush** with the `yup:random_plush` loot function, which picks from the same rarity-weighted pool the mod injects into chests and honours every server-side exclusion.

To *recognise* a plush (advancements, loot conditions, `/clear`, `/execute if items`), use the `yup:plush` item sub-predicate.

> **Bare items default to the placeholder plush.** A `yup:plush` with no component at all is read as the default plush (`placeholder`). That keeps old items working, but it is almost always a mistake in a loot table, so the server logs **one warning per session** the first time it reads such a stack, pointing here. Always set the plush explicitly with one of the two routes below.

---

## The canonical component format

The component is `minecraft:block_entity_data`, holding the block-entity NBT the plush would have when placed. The mod writes a **minimal canonical form** and you should too, so your plushes stack with picked-up, crafted and chest-found ones (stacks only merge when their components are byte-identical):

| Key | Value | Notes |
|-----|-------|-------|
| `id` | `"yup:plush"` | Always present. Vanilla rewrites it from the registered block entity on pick-block, so it must be exactly this value. |
| `plush` | the plush id, e.g. `"applin"` or `"doncheadle"` | Lower-case registry key (the id part of `plush_<id>.geo.json`; ids may contain single underscores, e.g. `washing_machine`). |
| flags | `shiny: 1b`, `gigantic: 1b`, … | **Only flags that are `true` are written.** Never write `shiny: 0b`; a missing flag already means false. |

Plush flags: `shiny`, `gigantic`, `family`, `animated`, `posed`, `netherite`, `zenith`, `noice`, `spiky`, `eared`, `male`, `female`, `phony`, `antique`. Each plush supports only some of them (`/yup dollinfo <plush>` lists which; see [Commands](Commands)). A flag combination the plush has no model/texture for renders as the missing-model plush.

### `/give`

```text
/give @s yup:plush[block_entity_data={id:"yup:plush",plush:"applin"}]
/give @s yup:plush[block_entity_data={id:"yup:plush",plush:"applin",shiny:1b}] 4
```

(Ops can also use `/yup give <player> <plush> [flags...]`, which fills the component in for you.)

### A fixed plush in a loot table (`minecraft:set_components`)

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "yup:plush",
          "functions": [
            {
              "function": "minecraft:set_components",
              "components": {
                "minecraft:block_entity_data": {
                  "id": "yup:plush",
                  "plush": "luvdisc",
                  "shiny": true
                }
              }
            }
          ]
        }
      ]
    }
  ]
}
```

JSON booleans become NBT bytes (`1b`), which is the canonical form. This is exactly what the mod's own chest injection writes, so the drop stacks with every other Shiny Luvdisc Plush.

---

## `yup:random_plush`: roll a plush

A loot **item function** for `yup:plush` entries. It replaces the stack's component with a freshly rolled plush (canonical form). Stacks of any other item pass through untouched, so it is safe inside a mixed `minecraft:alternatives` entry.

All parameters are optional:

| Parameter | Type | Meaning |
|-----------|------|---------|
| *(none)* | | A rarity-weighted random plush from the **default pool** (`[loot] excluded_flags` / `excluded_plushes`, `none`-tier plushes and plushes routed to a `loot_groups.json` group are all left out). |
| `decoratives` | boolean | Also roll the decorative blocks of the same pool (shiny or gigantic baskets, heads, fishbowls, …), weighted by their rarity. A decorative pick replaces the stack. With this set, the roll is exactly what the mod puts in chests. Default `false`. |
| `rarity` | string | Restrict to one resolved tier: `common`, `uncommon`, `rare`, `epic`, `legendary`, `shiny`, `gigantic`. Applied after the other filters. |
| `group` | string | Roll from that `loot_groups.json` group's pool instead of the default pool. A tiered group's pools are named `group:tier` (e.g. `archaeology:common`). |
| `plush` | list of strings | Roll only among these plush ids (every eligible variant of each, still rarity-weighted). Replaces `group`: listed plushes are reached wherever they are routed. Unknown ids are ignored. |
| `shiny_chance` | number 0–1 | After the pick, an independent chance to upgrade it to its shiny counterpart, but only if that plush actually ships a shiny texture for that flag set and the shiny variant is itself allowed in loot. Default `0`. |
| `conditions` | list | Standard loot conditions, as on every vanilla function. |

Every combination respects the server's exclusions (`[loot] excluded_flags` and `excluded_plushes`). The roll reads the current config each time, so `/yup` reload commands reach it at once. A parameter set that leaves nothing to roll (unknown group, excluded-only list) drops nothing and logs one warning for that function.

### Example: a structure chest table

`data/<yourpack>/loot_table/chests/shrine.json`

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": { "type": "minecraft:uniform", "min": 1, "max": 2 },
      "entries": [
        {
          "type": "minecraft:item",
          "name": "yup:plush",
          "weight": 8,
          "functions": [
            { "function": "yup:random_plush" }
          ]
        },
        {
          "type": "minecraft:item",
          "name": "yup:plush",
          "weight": 2,
          "functions": [
            { "function": "yup:random_plush", "rarity": "rare", "shiny_chance": 0.1 }
          ]
        },
        {
          "type": "minecraft:item",
          "name": "yup:plush",
          "weight": 1,
          "functions": [
            { "function": "yup:random_plush", "plush": ["kyogre", "calyrex"] },
            { "function": "minecraft:set_count", "count": 1 }
          ]
        },
        {
          "type": "minecraft:item",
          "name": "minecraft:emerald",
          "weight": 5
        }
      ]
    }
  ]
}
```

A conditional roll works the same way as any vanilla function. For instance, a shiny-only bonus that drops 5% of the time:

```json
{
  "function": "yup:random_plush",
  "rarity": "shiny",
  "conditions": [ { "condition": "minecraft:random_chance", "chance": 0.05 } ]
}
```

---

## `yup:plush`: match a plush

An **item sub-predicate**: it goes under `"predicates"` inside any vanilla item predicate (advancement criteria, `minecraft:match_tool`, `/clear`, `/execute if items`, …). It matches `yup:plush` stacks by their component, so a renamed plush still matches and a bare plush reads as the default plush.

| Field | Type | Meaning |
|-------|------|---------|
| `plush` | list of strings | Optional. The plush must be one of these ids. |
| `flags` | list of strings | Optional. Every listed flag must be set on the stack. |
| `forbidden_flags` | list of strings | Optional. None of the listed flags may be set. |

With no `plush` list, any plush matches and only the flag checks apply. Ids are case-insensitive.

### Example: an advancement for collecting a Shiny Applin Plush

`data/<yourpack>/advancement/shiny_applin.json`

```json
{
  "parent": "minecraft:adventure/root",
  "display": {
    "icon": { "id": "yup:plush" },
    "title": "An Apple a Day",
    "description": "Find a Shiny Applin Plush",
    "frame": "goal"
  },
  "criteria": {
    "got_it": {
      "trigger": "minecraft:inventory_changed",
      "conditions": {
        "items": [
          {
            "items": "yup:plush",
            "predicates": {
              "yup:plush": {
                "plush": ["applin"],
                "flags": ["shiny"],
                "forbidden_flags": ["gigantic"]
              }
            }
          }
        ]
      }
    }
  }
}
```

### Example: a loot condition on the tool in hand

Drop something extra when a block is mined while holding any Gigantic plush:

```json
{
  "condition": "minecraft:match_tool",
  "predicate": {
    "items": "yup:plush",
    "predicates": {
      "yup:plush": { "flags": ["gigantic"] }
    }
  }
}
```

The `"items"` line is optional (the sub-predicate already rejects anything that is not a plush) but keeps the intent obvious.

---

## Injecting into other mods' tables without a datapack

If you only want the mod's normal plush pool to appear in **more loot tables** (another mod's chests, archaeology, fishing…), you do not need a loot table of your own:

- **`config.toml` → `[loot] loot_tables`** adds tables to the default injection (globs with `*` are allowed, e.g. `somemod:chests/*`). `drop_chance` is the per-table chance that a plush drops at all.
- **`loot_groups.json`** routes chosen plushes (listed under a group's `"plushes"`) into their own pool that is injected **only** into the tables listed for that group, with an optional per-group `drop_chance`, and removes them from the default pool. Tiered groups let rarer plushes appear only in richer tables.

Both are server-side admin config in `config/yup/`; see [Configuration](Configuration) for the file formats. Each injected pool is a `yup:plush` entry with `yup:random_plush` (`group` set for a loot group, `decoratives: true`), so what drops follows `/yup` reload commands at once. Which tables get a pool and the drop chances are set when the loot tables load: `loot_groups.json` changes to those apply after `/reload`, `config.toml` changes after a restart. Group names defined there are what `random_plush`'s `group` parameter accepts, so the two routes compose: a datapack can roll "one plush from the archaeology pool" into its own chest.

---

## Where to look in code

All paths are under `common/src/main/java/net/yurgsy/yup/`.

- `item/loot/RandomPlushFunction.java`: the loot function.
- `item/loot/PlushItemPredicate.java`: the item sub-predicate.
- `item/loot/YupLootRegistry.java`: registers `yup:random_plush` and `yup:plush`.
- `item/loot/LootInjector.java`: the pools added to chest tables.
- `item/loot/PlushLootCandidates.java`: the eligible-plush list the function rolls from (this is where exclusions apply), cached until a reload.
- `item/loot/DecorativeLootCandidates.java`: the same for decorative blocks.
- `item/loot/PlushLootRolls.java`: the selection and shiny-upgrade rules.
- `item/YupItemData.java`: the canonical component writer/reader and the bare-plush warning.
- Tests: `common/src/test/java/loot/`.
