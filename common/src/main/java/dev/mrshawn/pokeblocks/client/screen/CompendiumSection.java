package dev.mrshawn.pokeblocks.client.screen;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * An extra section of a compendium book. The book's index page shows each unlocked section as a
 * bookmark tab down its right edge; clicking the tab opens the section's own screen.
 * <p>
 * Sections used to come from add-ons (archived in {@code archive/addons/}), so no book has any right
 * now and the tabs never show. Kept so the tab UI still compiles until the compendium is reworked.
 */
public interface CompendiumSection {

	/** The section's name, shown when the tab is hovered. */
	Component title();

	/** The item drawn on the tab. */
	ItemStack icon();

	/** Whether the player has unlocked the section; locked sections show no tab at all. Re-checked while the book is open. */
	boolean isUnlocked(Player player);

	/** The section's screen. Closing it should return to {@code parent}, the book's index page. */
	Screen open(Screen parent);
}
