package dev.mrshawn.pokeblocks.resourcepack.resources;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.registry.DecorativeRegistry;

import java.util.LinkedHashMap;
import java.util.Map;

public class GeneratedResourcePack {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Inventory (GUI) view of one decoration item: tilted {@code pitch} degrees toward the viewer and
     * shifted by ({@code x}, {@code y}) slot pixels from the default view.
     */
    private record GuiView(int pitch, int x, int y) {}

    /**
     * Decorations with their own inventory view, for models that read as a flat slab from the default
     * side-on view. The Luvdisc cushion is a heart lying flat, so side-on it showed as a pink bar
     * (Trello card #58); tilted, it is raised 2 px so it stays inside the slot and moved 1 px left to
     * centre it. Check the result with {@code tools/item_centering_check.py}, which screenshots and
     * measures every decoration item in a slot.
     */
    private static final Map<String, GuiView> GUI_VIEWS = Map.of("luvdisc_cushion", new GuiView(30, -1, 2));

    /**
     * Returns a map of resource path -> JSON string for all generated resources.
     */
    public static Map<String, String> generateAll() {
        Map<String, String> resources = new LinkedHashMap<>();

        String blockModel    = GSON.toJson(blockModelJson());
        String dollItemModel = GSON.toJson(dollItemModelJson());
        String itemModel     = GSON.toJson(itemModelJson());

        // Pokedoll – uses the doll-specific display transforms (scale 0.5; gigantic handled by renderer)
        addBlock(resources, "pokedoll", blockModel, dollItemModel);

        // Generic custom-decoration block (single block; specific decoration resolved by NBT id)
        addBlock(resources, ModSettings.CUSTOM_DECORATION_ID, blockModel, itemModel);

        // All decorative blocks
        for (DecorativeRegistry.DecorativeEntry entry : DecorativeRegistry.ALL_ENTRIES) {
            String id = entry.definition().id();
            GuiView view = GUI_VIEWS.get(id);
            addBlock(resources, id, blockModel, view == null ? itemModel : GSON.toJson(itemModelJson(view)));
        }

        return resources;
    }

    private static void addBlock(Map<String, String> resources, String id, String blockModel, String itemModel) {
        // Blockstate
        Map<String, Object> blockstate = new LinkedHashMap<>();
        Map<String, Object> variants = new LinkedHashMap<>();
        Map<String, Object> variant = new LinkedHashMap<>();
        variant.put("model", "pokeblocks:block/" + id);
        variants.put("", variant);
        blockstate.put("variants", variants);
        resources.put("assets/pokeblocks/blockstates/" + id + ".json", GSON.toJson(blockstate));

        // Block model
        resources.put("assets/pokeblocks/models/block/" + id + ".json", blockModel);

        // Item model
        resources.put("assets/pokeblocks/models/item/" + id + ".json", itemModel);
    }

    private static Map<String, Object> blockModelJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("parent", "minecraft:builtin/entity");
        return json;
    }

    /**
     * Display transforms for pokedoll items.
     * All hand/ground contexts use scale 0.5; GUI also uses 0.5 with a -8 vertical offset.
     * Gigantic dolls receive additional renderer-based scaling on top of these values.
     * <p>
     * Deliberately no {@code head} entry: worn dolls are seated per-model by
     * {@code PokedollItemRenderer} via {@code HeadFit}, whose math assumes the identity display
     * transform — adding one here would displace every worn doll.
     */
    private static Map<String, Object> dollItemModelJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("parent", "builtin/entity");

        Map<String, Object> display = new LinkedHashMap<>();

        Map<String, Object> hand = new LinkedHashMap<>();
        hand.put("rotation", new int[]{0, 135, 0});
        hand.put("scale", new double[]{0.5, 0.5, 0.5});

        Map<String, Object> ground = new LinkedHashMap<>();
        ground.put("scale", new double[]{0.5, 0.5, 0.5});

        Map<String, Object> gui = new LinkedHashMap<>();
        gui.put("rotation", new int[]{0, 135, 0});
        gui.put("scale", new double[]{0.5, 0.5, 0.5});
        gui.put("translation", new int[]{0, -8, 0});

        display.put("thirdperson_righthand", hand);
        display.put("thirdperson_lefthand", hand);
        display.put("firstperson_righthand", hand);
        display.put("firstperson_lefthand", hand);
        display.put("ground", ground);
        display.put("gui", gui);

        json.put("display", display);
        return json;
    }

    /**
     * Default display transforms for non-doll items (figurines, decorative blocks).
     */
    private static Map<String, Object> itemModelJson() {
        return itemModelJson(new GuiView(0, 0, 0));
    }

    /** {@link #itemModelJson()} with its own GUI view ({@link GuiView}). */
    private static Map<String, Object> itemModelJson(GuiView view) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("parent", "builtin/entity");

        Map<String, Object> display = new LinkedHashMap<>();

        Map<String, Object> thirdPerson = new LinkedHashMap<>();
        thirdPerson.put("rotation", new int[]{0, 135, 0});
        thirdPerson.put("scale", new double[]{0.5, 0.5, 0.5});

        Map<String, Object> firstPerson = new LinkedHashMap<>();
        firstPerson.put("rotation", new int[]{0, 135, 0});
        firstPerson.put("scale", new double[]{0.5, 0.5, 0.5});

        Map<String, Object> ground = new LinkedHashMap<>();
        ground.put("scale", new double[]{0.5, 0.5, 0.5});

        Map<String, Object> gui = new LinkedHashMap<>();
        gui.put("rotation", new int[]{view.pitch(), 135, 0});
        gui.put("scale", new double[]{0.75, 0.75, 0.75});
        gui.put("translation", new int[]{view.x(), -8 + view.y(), 0});

        display.put("thirdperson_righthand", thirdPerson);
        display.put("thirdperson_lefthand", thirdPerson);
        display.put("firstperson_righthand", firstPerson);
        display.put("firstperson_lefthand", firstPerson);
        display.put("ground", ground);
        display.put("gui", gui);

        json.put("display", display);
        return json;
    }
}