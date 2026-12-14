# Loot & Datapacks

How other mods, datapacks and command blocks can **create**, **roll** and **match** Pokeblocks dolls without touching Java. Everything on this page is plain JSON (or a `/give`) and works identically on NeoForge and Fabric.

Dolls are **not** separate items. Every doll (plushie) is the single `pokeblocks:pokedoll` item; *which* doll a stack is lives in its `minecraft:block_entity_data` component. That gives you two routes:

1. **Name one fixed doll** with vanilla's `minecraft:set_components` (or a `/give` with components).
2. **Roll a doll** with the `pokeblocks:random_doll` loot function, which picks from the same rarity-weighted pool the mod injects into chests and honour every server-side exclusion.

To *recognise* a doll (advancements, loot conditions, `/clear`, `/execute if items`), use the `pokeblocks:doll` item sub-predicate.

> **Bare items default to the placeholder doll.** A `pokeblocks:pokedoll` with no component at all is read as the default doll (`placeholder`). That keeps old items working, but it is almost always a mistake in a loot table, so the server logs **one warning per session** the first time it reads such a stack, pointing here. Always set the doll explicitly with one of the two routes below.

---

## The canonical component format

The component is `minecraft:block_entity_data`, holding the block-entity NBT the doll would have when placed. The mod writes a **minimal canonical form** and you should too, so your dolls stack with picked-up, crafted and chest-found ones (stacks only merge when their components are byte-identical):

| Key | Value | Notes |
|-----|-------|-------|
| `id` | `"pokeblocks:pokedoll"` | Always present. Vanilla rewrites it from the registered block entity on pick-block, so it must be exactly this value. |
| `pokemon` | the doll's id, e.g. `"applin"` or `"doncheadle"` | Lower-case registry key (the id part of `pokedoll_<id>.geo.json`; ids may contain single underscores, e.g. `washing_machine`). |
| flags | `shiny: 1b`, `gigantic: 1b`, … | **Only flags that are `true` are written.** Never write `shiny: 0b`; a missing flag already means false. |

Doll flags: `shiny`, `gigantic`, `family`, `animated`, `posed`, `netherite`, `zenith`, `noice`, `spiky`, `eared`, `male`, `female`, `phony`, `antique` — each doll supports only some of them (`/pokeblocks dollinfo <pokemon>` lists which; see [Commands](Commands)). A flag combination the doll has no model/texture for renders as the missing-model doll.

### `/give`

```text
/give @s pokeblocks:pokedoll[minecraft:block_entity_data={id:"pokeblocks:pokedoll",pokemon:"applin"}]
/give @s pokeblocks:pokedoll[minecraft:block_entity_data={id:"pokeblocks:pokedoll",pokemon:"applin",shiny:1b}] 4
```

(Ops can also use `/pokeblocks pokegive`, which fills the component in for you.)

### A fixed doll in a loot table (`minecraft:set_components`)

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "pokeblocks:pokedoll",
          "functions": [
            {
              "function": "minecraft:set_components",
              "components": {
                "minecraft:block_entity_data": {
                  "id": "pokeblocks:pokedoll",
                  "pokemon": "luvdisc",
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

JSON booleans become NBT bytes (`1b`), which is the canonical form. This is exactly what the mod's own chest injection writes, so the drop stacks with every other Shiny Luvdisc.

---

## `pokeblocks:random_doll` — roll a doll

A loot **item function** for `pokeblocks:pokedoll` entries. It replaces the stack's component with a freshly rolled doll (canonical form). Stacks of any other item pass through untouched, so it is safe inside a mixed `minecraft:alternatives` entry.

All parameters are optional:

| Parameter | Type | Meaning |
|-----------|------|---------|
| *(none)* | | A rarity-weighted random doll from the **default pool** — the same distribution the mod injects into chests (`[loot] excluded_flags` / `excluded_dolls`, `none`-tier dolls and dolls routed to a `loot_groups.json` group are all left out). |
| `rarity` | string | Restrict to one resolved tier: `common`, `uncommon`, `rare`, `epic`, `legendary`, `shiny`, `gigantic`. Applied after the other filters. |
| `group` | string | Roll from that `loot_groups.json` group's pool instead of the default pool. A tiered group's pools are named `group:tier` (e.g. `archaeology:common`). |
| `pokemon` | list of strings | Roll only among these dolls (every eligible variant of each, still rarity-weighted). Replaces `group`: listed dolls are reached wherever they are routed. Unknown names are ignored. |
| `shiny_chance` | number 0–1 | After the pick, an independent chance to upgrade it to its shiny counterpart — only if that doll actually ships a shiny texture for that flag set and the shiny variant is itself allowed in loot. Default `0`. |
| `conditions` | list | Standard loot conditions, as on every vanilla function. |

Every combination respects the server's exclusions (`[loot] excluded_flags` and `excluded_dolls`). A parameter set that leaves nothing to roll (unknown group, excluded-only list) leaves the stack unchanged and logs one warning for that function.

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
          "name": "pokeblocks:pokedoll",
          "weight": 8,
          "functions": [
            { "function": "pokeblocks:random_doll" }
          ]
        },
        {
          "type": "minecraft:item",
          "name": "pokeblocks:pokedoll",
          "weight": 2,
          "functions": [
            { "function": "pokeblocks:random_doll", "rarity": "rare", "shiny_chance": 0.1 }
          ]
        },
        {
          "type": "minecraft:item",
          "name": "pokeblocks:pokedoll",
          "weight": 1,
          "functions": [
            { "function": "pokeblocks:random_doll", "pokemon": ["kyogre", "calyrex"] },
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

A conditional roll works the same way as any vanilla function — for instance a shiny-only bonus when the chest is opened on a full moon:

```json
{
  "function": "pokeblocks:random_doll",
  "rarity": "shiny",
  "conditions": [ { "condition": "minecraft:random_chance", "chance": 0.05 } ]
}
```

---

## `pokeblocks:doll` — match a doll

An **item sub-predicate**: it goes under `"predicates"` inside any vanilla item predicate (advancement criteria, `minecraft:match_tool`, `/clear`, `/execute if items`, …). It matches `pokeblocks:pokedoll` stacks by their component, so a renamed doll still matches and a bare doll reads as the default doll.

| Field | Type | Meaning |
|-------|------|---------|
| `pokemon` | list of strings | Optional. The doll must be one of these. |
| `flags` | list of strings | Optional. Every listed flag must be set on the stack. |
| `forbidden_flags` | list of strings | Optional. None of the listed flags may be set. |

With no `pokemon` list, any doll matches and only the flag checks apply. Names are case-insensitive.

### Example: an advancement for collecting a Shiny Applin

`data/<yourpack>/advancement/shiny_applin.json`

```json
{
  "parent": "minecraft:adventure/root",
  "display": {
    "icon": { "id": "pokeblocks:pokedoll" },
    "title": "An Apple a Day",
    "description": "Find a Shiny Applin doll",
    "frame": "goal"
  },
  "criteria": {
    "got_it": {
      "trigger": "minecraft:inventory_changed",
      "conditions": {
        "items": [
          {
            "items": "pokeblocks:pokedoll",
            "predicates": {
              "pokeblocks:doll": {
                "pokemon": ["applin"],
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

Drop something extra when a block is mined while holding any Gigantic doll:

```json
{
  "condition": "minecraft:match_tool",
  "predicate": {
    "items": "pokeblocks:pokedoll",
    "predicates": {
      "pokeblocks:doll": { "flags": ["gigantic"] }
    }
  }
}
```

The `"items"` line is optional (the sub-predicate already rejects anything that is not a doll) but keeps the intent obvious.

---

## Injecting into other mods' tables without a datapack

If you only want the mod's normal doll pool to appear in **more loot tables** (another mod's chests, archaeology, fishing…), you do not need a loot table of your own:

- **`config.toml` → `[loot] loot_tables`** adds tables to the default injection (globs with `*` are allowed, e.g. `somemod:chests/*`). `drop_chance` is the per-table chance that a doll drops at all.
- **`loot_groups.json`** routes chosen dolls into their own pool that is injected **only** into the tables listed for that group, with an optional per-group `drop_chance` — and removes them from the default pool. Tiered groups let rarer dolls appear only in richer tables.

Both are server-side admin config, hot-reloadable with `/pokeblocks config sync`; see [Configuration](Configuration) for the file formats. Group names defined there are what `random_doll`'s `group` parameter accepts, so the two routes compose: a datapack can roll "one doll from the archaeology pool" into its own chest.

---

## Where to look in code

- `item/loot/RandomDollFunction.java` — the loot function.
- `item/loot/DollItemPredicate.java` — the item sub-predicate.
- `item/loot/DollLootCandidates.java` — the single eligible-doll list shared by chest injection and the functions (this is where exclusions apply).
- `item/loot/DollLootRolls.java` — the selection and shiny-upgrade rules.
- `item/PokeblocksItemData.java` — the canonical component writer/reader and the bare-doll warning.
- Tests: `common/src/test/java/loot/`.
