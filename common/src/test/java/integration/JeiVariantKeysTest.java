package integration;

import net.yurgsy.yup.integration.jei.JeiVariantKeys;
import net.yurgsy.yup.plush.ModelFlag;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The JEI subtype keys decide which stacks JEI treats as the same entry. They must be canonical
 * (flag order and id case must not matter) and must separate every valid variant. Plain java —
 * no Minecraft bootstrap.
 */
class JeiVariantKeysTest {

	@Test
	void plushKeyIsIndependentOfFlagOrderAndCase() {
		Set<ModelFlag> shinyThenGigantic = new LinkedHashSet<>();
		shinyThenGigantic.add(ModelFlag.SHINY);
		shinyThenGigantic.add(ModelFlag.GIGANTIC);
		Set<ModelFlag> giganticThenShiny = new LinkedHashSet<>();
		giganticThenShiny.add(ModelFlag.GIGANTIC);
		giganticThenShiny.add(ModelFlag.SHINY);

		assertEquals(JeiVariantKeys.plush("applin", shinyThenGigantic), JeiVariantKeys.plush("Applin", giganticThenShiny));
		assertEquals("applin|gigantic|shiny", JeiVariantKeys.plush("applin", shinyThenGigantic));
	}

	@Test
	void plushVariantsAreDistinctEntries() {
		String base = JeiVariantKeys.plush("applin", EnumSet.noneOf(ModelFlag.class));
		String shiny = JeiVariantKeys.plush("applin", EnumSet.of(ModelFlag.SHINY));
		String gigantic = JeiVariantKeys.plush("applin", EnumSet.of(ModelFlag.GIGANTIC));
		String otherSpecies = JeiVariantKeys.plush("luvdisc", EnumSet.noneOf(ModelFlag.class));

		assertEquals("applin", base);
		assertNotEquals(base, shiny);
		assertNotEquals(base, gigantic);
		assertNotEquals(shiny, gigantic);
		assertNotEquals(base, otherSpecies);
	}

	@Test
	void decorationKeysUseFlagsOnly() {
		// The registered item already identifies the decoration; only the flag variant is keyed.
		assertEquals("", JeiVariantKeys.decorative(EnumSet.noneOf(ModelFlag.class)));
		assertEquals("gigantic|shiny", JeiVariantKeys.decorative(EnumSet.of(ModelFlag.GIGANTIC, ModelFlag.SHINY)));
		assertEquals("cool_lamp", JeiVariantKeys.customDecoration("Cool_Lamp"));
	}
}
