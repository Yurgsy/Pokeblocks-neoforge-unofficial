package net.yurgsy.yup.interaction;

import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.custom.DecorativeItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.DecorativeRegistry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Registers all concrete doll interaction handlers. */
public final class PlushInteractions {

    public static void init() {
        registerEiscueShear();
    }

    // --- Eiscue shearing ---

    /**
     * Right-clicking an eiscue doll with shears transforms it to its noice variant and
     * drops an eiscue head pile. All variant flags (shiny, gigantic, etc.) are preserved
     * on the transformed doll; shiny/gigantic are mirrored onto the dropped head pile.
     * Wax state carries over automatically since the block entity is modified in-place.
     */
    private static void registerEiscueShear() {
        PlushInteractionRegistry.register("eiscue", (stack, state, level, pos, player, hand, plushEntity) -> {
            if (!stack.is(Items.SHEARS)) return null;
            if (plushEntity.getFlag(ModelFlag.NOICE)) return null; // already noice

            boolean isShiny = plushEntity.getFlag(ModelFlag.SHINY);
            boolean isGigantic = plushEntity.getFlag(ModelFlag.GIGANTIC);

            // Transform: add the NOICE flag — all other flags and wax state are untouched.
            plushEntity.setFlag(ModelFlag.NOICE, true);

            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0f, 1.0f);

            stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);

            // Drop a head pile whose flags match the doll that was sheared.
            Set<ModelFlag> headFlags = EnumSet.noneOf(ModelFlag.class);
            if (isShiny) headFlags.add(ModelFlag.SHINY);
            if (isGigantic) headFlags.add(ModelFlag.GIGANTIC);
            Block.popResource(level, pos, createEiscueHeadPile(headFlags));

            return ItemInteractionResult.SUCCESS;
        });
    }

    private static ItemStack createEiscueHeadPile(Set<ModelFlag> flags) {
        DecorativeRegistry.DecorativeEntry entry = DecorativeRegistry.EISCUE_HEAD_PILE;
        String blockEntityId = YupItemData.blockEntityId(entry.definition().id());
        // headCount "1" is the default, so createStack drops it — the dropped pile stays minimal.
        return DecorativeItem.createStack(entry.item().get(), blockEntityId, flags, Map.of("headCount", "1"));
    }

    private PlushInteractions() {}
}
