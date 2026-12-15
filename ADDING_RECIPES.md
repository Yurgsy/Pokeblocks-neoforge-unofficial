# Adding Crafting Recipes for Plushes & Decorations

YUP ships a small **custom crafting recipe type** (`yup:crafting_shaped`) that lets
you craft plushes and decorations in a normal crafting table. Recipes are plain JSON
datapack files, so adding one needs **no Java code** and works identically on NeoForge and
Fabric.

## Why a custom recipe type is needed

Plushes are **not** separate registered items. Every plush is the single
`yup:plush` item, with its id (`applin`, `luvdisc`, …) and variant flags (`shiny`, …)
stored in data components. A vanilla recipe ingredient can only match by item id, so it can't tell an
*Applin Plush* apart from a *Shiny Applin Plush*, and it can't produce a plush/decoration with the right
components. The `yup:crafting_shaped` type adds:

- a `plush` ingredient that matches a plush id + an exact flag set, and
- `decorative` / `plush` results that build the correct component item.

Ordinary items and tags still work too, so you can freely mix them with plushes.

## Where recipes live

```
common/src/main/resources/data/yup/recipe/<recipe_name>.json
```

The `common` module's resources are bundled into both loader jars, so one file covers every
platform. Drop in a new `.json` file (the file name is the recipe id) and you're done.

## Recipe format

```json
{
  "type": "yup:crafting_shaped",
  "category": "misc",
  "pattern": [
    "PPP",
    "AAA",
    "PPP"
  ],
  "key": {
    "P": { "tag": "minecraft:planks" },
    "A": { "plush": "applin" }
  },
  "result": { "decorative": "applin_basket" }
}
```

- **`pattern`**: up to 3 rows of up to 3 characters. A space (`" "`) is an empty slot. Like vanilla
  shaped recipes, the shape can sit anywhere in the grid and may be mirrored.
- **`category`**: optional crafting-book category (`misc`, `building`, `equipment`, `redstone`).
  Defaults to `misc`.

### Ingredients (`key`)

Each symbol maps to one of these forms:

| Form                                         | Matches                                  |
|----------------------------------------------|------------------------------------------|
| `{ "item": "minecraft:pink_wool" }`          | a specific item                          |
| `{ "tag": "minecraft:planks" }`              | any item in a tag (e.g. any plank type)  |
| `{ "plush": "applin" }`                      | an Applin Plush with **no** flags        |
| `{ "plush": "applin", "flags": ["shiny"] }`  | a Shiny Applin Plush                     |

> Plush matching is exact on flags, so a plain `{"plush":"applin"}` will **not** accept a shiny (or
> gigantic) Applin, and vice-versa. The value is the plush id, e.g. `applin`, `luvdisc`.

### Results (`result`)

Exactly one output kind, plus optional `flags` and `count` (default `1`):

| Form                                                       | Produces                                   |
|------------------------------------------------------------|--------------------------------------------|
| `{ "item": "minecraft:stick", "count": 2 }`                | a vanilla item                             |
| `{ "decorative": "applin_basket" }`                        | a decoration                               |
| `{ "decorative": "applin_basket", "flags": ["shiny"] }`    | a shiny decoration                         |
| `{ "plush": "applin", "flags": ["shiny"] }`                | a plush                                    |

Valid `flags` are the plush model flags: `animated`, `antique`, `eared`, `family`, `female`,
`gigantic`, `male`, `netherite`, `noice`, `phony`, `posed`, `shiny`, `spiky`, `zenith` (whichever the
target supports).

## Current recipes

| Result                       | File                                              | Shape |
|------------------------------|---------------------------------------------------|-------|
| Applin Basket                | `data/yup/recipe/applin_basket.json`              | Planks / Applin Plushes / Planks |
| Shiny Applin Basket          | `data/yup/recipe/shiny_applin_basket.json`        | Planks / Shiny Applin Plushes / Planks |
| Luvdisc Cushion              | `data/yup/recipe/luvdisc_cushion.json`            | Pink wool diamond around a Luvdisc Plush |
| Gigantic plush               | `data/yup/recipe/gigantic_plush.json`             | Four identical plushes in a plus around any wool (type `yup:gigantic_plush`) |
| Throwable plush              | `data/yup/recipe/throwable_plush.json`            | Any plush + a snowball, shapeless (type `yup:throwable_plush`) |

## Adding a new recipe: checklist

1. Create `common/src/main/resources/data/yup/recipe/<name>.json`.
2. Set `"type": "yup:crafting_shaped"`.
3. Fill in `pattern`, `key`, and a single `result`.
4. Launch either loader and confirm it appears in the crafting table / recipe book. The same file
   works on NeoForge and Fabric.

## Code map (for maintainers)

- `recipe/YupShapedRecipe.java`: the recipe + JSON/network serializer.
- `recipe/YupIngredient.java`: vanilla-or-plush ingredient matcher.
- `recipe/YupRecipeResult.java`: item / decorative / plush output.
- `recipe/GiganticPlushRecipe.java`, `recipe/ThrowablePlushRecipe.java`: the two fixed recipes above.
- `recipe/YupRecipeSerializers.java`: registers the serializers (called from
  `Yup.doRegistrations()`); per-loader registration goes through `YupPlatform`.
