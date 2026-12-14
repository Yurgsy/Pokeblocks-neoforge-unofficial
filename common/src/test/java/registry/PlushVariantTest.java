package registry;

import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import dev.mrshawn.pokeblocks.pokemon.PlushVariant;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The shared id + flags value and its NBT format (the documented {@code block_entity_data} shape). */
class PlushVariantTest {

	@Test
	void writesIdAndOnlyTrueFlags() {
		CompoundTag tag = new CompoundTag();
		PlushVariant.of("applin", ModelFlag.SHINY, ModelFlag.GIGANTIC).writeTo(tag);

		assertEquals("applin", tag.getString("pokemon"));
		assertTrue(tag.getBoolean("shiny"));
		assertTrue(tag.getBoolean("gigantic"));
		assertFalse(tag.contains("posed"), "false flags are not written");
	}

	@Test
	void roundTripsThroughNbt() {
		PlushVariant original = PlushVariant.of("snorunt", ModelFlag.ANIMATED, ModelFlag.FAMILY, ModelFlag.SHINY);
		CompoundTag tag = new CompoundTag();
		original.writeTo(tag);
		assertEquals(original, PlushVariant.readFrom(tag));
	}

	@Test
	void readingAFullTagClearsFlagsItDoesNotSet() {
		// A client update must not leave a removed flag set: absent and false both read as cleared.
		CompoundTag tag = new CompoundTag();
		tag.putString("pokemon", "applin");
		tag.putBoolean("shiny", false);
		PlushVariant read = PlushVariant.readFrom(tag);
		assertEquals(Set.of(), read.flags());
	}

	@Test
	void oldSavesThatListFalseFlagsReadTheSame() {
		CompoundTag tag = new CompoundTag();
		tag.putString("pokemon", "eiscue");
		for (ModelFlag flag : ModelFlag.values()) tag.putBoolean(flag.getTagName(), flag == ModelFlag.NOICE);
		assertEquals(PlushVariant.of("eiscue", ModelFlag.NOICE), PlushVariant.readFrom(tag));
	}

	@Test
	void blankOrMissingIdIsTheDefaultDoll() {
		assertEquals(ModSettings.DEFAULT_POKEMON, new PlushVariant("", Set.of()).id());
		assertEquals(ModSettings.DEFAULT_POKEMON, PlushVariant.readFrom(new CompoundTag()).id());
	}

	@Test
	void idCaseIsKeptSoExistingStacksKeepStacking() {
		assertEquals("Applin", new PlushVariant("Applin", Set.of()).id());
	}

	@Test
	void isImmutableAndWithReturnsCopies() {
		Set<ModelFlag> input = EnumSet.of(ModelFlag.SHINY);
		PlushVariant variant = new PlushVariant("applin", input);
		input.add(ModelFlag.POSED);
		assertEquals(Set.of(ModelFlag.SHINY), variant.flags(), "later changes to the input don't leak in");
		assertThrows(UnsupportedOperationException.class, () -> variant.flags().add(ModelFlag.POSED));

		PlushVariant posed = variant.with(ModelFlag.POSED, true);
		assertEquals(EnumSet.of(ModelFlag.SHINY, ModelFlag.POSED), posed.flags());
		assertEquals(Set.of(ModelFlag.SHINY), variant.flags());
		assertSame(variant, variant.with(ModelFlag.SHINY, true), "no-op changes return the same value");
		assertEquals(Set.of(), variant.with(ModelFlag.SHINY, false).flags());
	}

	@Test
	void compendiumKeyIsLowerCaseWithSortedFlags() {
		assertEquals("combee female shiny", PlushVariant.of("Combee", ModelFlag.SHINY, ModelFlag.FEMALE).compendiumKey());
		assertEquals("pikachu", PlushVariant.of("pikachu").compendiumKey());
	}
}
