package loot;

import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.loot.PlushItemPredicate;
import net.yurgsy.yup.plush.ModelFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Match / no-match semantics of the {@code pokeblocks:doll} item sub-predicate. */
class PlushItemPredicateTest {

	private static final Set<ModelFlag> NONE = EnumSet.noneOf(ModelFlag.class);

	@BeforeAll
	static void setUp() throws Exception {
		LootTestSupport.setUp();
	}

	private static PlushItemPredicate predicate(List<String> plush, Set<ModelFlag> flags, Set<ModelFlag> forbidden) {
		return new PlushItemPredicate(Optional.ofNullable(plush), flags, forbidden);
	}

	@Test
	void plushListMatchesCaseInsensitively() {
		PlushItemPredicate applin = predicate(List.of("Applin", "luvdisc"), Set.of(), Set.of());
		assertTrue(applin.matchesPlush("applin", NONE));
		assertTrue(applin.matchesPlush("luvdisc", EnumSet.of(ModelFlag.SHINY)));
		assertFalse(applin.matchesPlush("substitute", NONE));
	}

	@Test
	void requiredAndForbiddenFlags() {
		PlushItemPredicate shinyNotGigantic = predicate(null, EnumSet.of(ModelFlag.SHINY), EnumSet.of(ModelFlag.GIGANTIC));
		assertTrue(shinyNotGigantic.matchesPlush("applin", EnumSet.of(ModelFlag.SHINY)));
		assertTrue(shinyNotGigantic.matchesPlush("applin", EnumSet.of(ModelFlag.SHINY, ModelFlag.POSED)), "extra flags are allowed");
		assertFalse(shinyNotGigantic.matchesPlush("applin", NONE), "required flag missing");
		assertFalse(shinyNotGigantic.matchesPlush("applin", EnumSet.of(ModelFlag.SHINY, ModelFlag.GIGANTIC)), "forbidden flag present");

		PlushItemPredicate anyPlush = predicate(null, Set.of(), Set.of());
		assertTrue(anyPlush.matchesPlush("anything", NONE));
	}

	@Test
	void nonPlushStacksNeverMatch() {
		PlushItemPredicate anyPlush = predicate(null, Set.of(), Set.of());
		assertFalse(anyPlush.matches(new ItemStack(Items.STICK)));

		// Even a stack carrying a doll-shaped component: the item itself has to be a pokedoll.
		ItemStack disguised = new ItemStack(Items.STICK);
		YupItemData.apply(disguised, YupItemData.plushTag("applin", EnumSet.of(ModelFlag.SHINY)));
		assertFalse(anyPlush.matches(disguised));
		assertFalse(anyPlush.matches(ItemStack.EMPTY));
	}
}
