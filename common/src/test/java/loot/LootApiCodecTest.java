package loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.mrshawn.pokeblocks.item.DollRarity;
import dev.mrshawn.pokeblocks.item.loot.DollItemPredicate;
import dev.mrshawn.pokeblocks.item.loot.RandomDollFunction;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JSON round-trips of the loot API's codecs: the loot function and the item sub-predicate, with
 * every parameter set, with none set (defaults), and with the errors a pack author is most likely to hit.
 * The function codecs are exercised directly (not through the {@code LootItemFunctions} dispatch), since
 * the mod's types cannot be registered into the frozen test registries.
 */
class LootApiCodecTest {

	@BeforeAll
	static void setUp() throws Exception {
		LootTestSupport.setUp();
	}

	private static <T> T parse(Codec<T> codec, String json) {
		return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow(msg -> new AssertionError("parse failed: " + msg));
	}

	private static <T> T roundTrip(Codec<T> codec, T value) {
		JsonElement json = codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow(msg -> new AssertionError("encode failed: " + msg));
		return codec.parse(JsonOps.INSTANCE, json).getOrThrow(msg -> new AssertionError("re-parse failed: " + msg + " in " + json));
	}

	@Test
	void randomDollRoundTripsAllParameters() {
		RandomDollFunction parsed = parse(RandomDollFunction.CODEC.codec(), """
				{ "function": "pokeblocks:random_doll", "rarity": "Rare", "group": "archaeology:common",
				  "pokemon": ["applin", "luvdisc"], "shiny_chance": 0.25 }
				""");
		assertEquals(Optional.of(DollRarity.RARE), parsed.rarity());
		assertEquals(Optional.of("archaeology:common"), parsed.group());
		assertEquals(List.of("applin", "luvdisc"), parsed.pokemon());
		assertEquals(0.25f, parsed.shinyChance(), 0.0f);

		RandomDollFunction again = roundTrip(RandomDollFunction.CODEC.codec(), parsed);
		assertEquals(parsed.rarity(), again.rarity());
		assertEquals(parsed.group(), again.group());
		assertEquals(parsed.pokemon(), again.pokemon());
		assertEquals(parsed.shinyChance(), again.shinyChance(), 0.0f);
	}

	@Test
	void randomDollDefaultsWhenBare() {
		RandomDollFunction parsed = parse(RandomDollFunction.CODEC.codec(), "{ \"function\": \"pokeblocks:random_doll\" }");
		assertTrue(parsed.rarity().isEmpty());
		assertTrue(parsed.group().isEmpty());
		assertTrue(parsed.pokemon().isEmpty());
		assertEquals(0f, parsed.shinyChance(), 0.0f);

		JsonElement encoded = RandomDollFunction.CODEC.codec().encodeStart(JsonOps.INSTANCE, parsed).getOrThrow();
		assertFalse(encoded.getAsJsonObject().has("rarity"), "unset optionals must not be written: " + encoded);
		assertFalse(encoded.getAsJsonObject().has("group"), "unset optionals must not be written: " + encoded);
	}

	@Test
	void randomDollRejectsBadValues() {
		DataResult<RandomDollFunction> badRarity = RandomDollFunction.CODEC.codec().parse(JsonOps.INSTANCE,
				JsonParser.parseString("{ \"rarity\": \"mythic\" }"));
		assertTrue(badRarity.error().isPresent(), "unknown rarity must fail");
		assertTrue(badRarity.error().get().message().contains("mythic"), badRarity.error().get().message());

		DataResult<RandomDollFunction> badChance = RandomDollFunction.CODEC.codec().parse(JsonOps.INSTANCE,
				JsonParser.parseString("{ \"shiny_chance\": 1.5 }"));
		assertTrue(badChance.error().isPresent(), "shiny_chance outside 0..1 must fail");
	}

	@Test
	void dollPredicateRoundTrips() {
		DollItemPredicate parsed = parse(DollItemPredicate.CODEC, """
				{ "pokemon": ["applin"], "flags": ["shiny", "gigantic"], "forbidden_flags": ["posed"] }
				""");
		assertEquals(Optional.of(List.of("applin")), parsed.pokemon());
		assertEquals(EnumSet.of(ModelFlag.SHINY, ModelFlag.GIGANTIC), parsed.flags());
		assertEquals(EnumSet.of(ModelFlag.POSED), parsed.forbiddenFlags());

		assertEquals(parsed, roundTrip(DollItemPredicate.CODEC, parsed));

		DollItemPredicate bare = parse(DollItemPredicate.CODEC, "{}");
		assertEquals(new DollItemPredicate(Optional.empty(), Set.of(), Set.of()), bare);
		assertEquals(bare, roundTrip(DollItemPredicate.CODEC, bare));
	}

	@Test
	void dollPredicateRejectsUnknownFlag() {
		DataResult<DollItemPredicate> result = DollItemPredicate.CODEC.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{ \"flags\": [\"sparkly\"] }"));
		assertTrue(result.error().isPresent());
		assertTrue(result.error().get().message().contains("sparkly"), result.error().get().message());
	}
}
