package com.shatteredpixel.shatteredpixeldungeon.apd.mods;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.mage.WarpBeacon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.warrior.HeroicLeap;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Sword;

import org.junit.Test;

import static org.junit.Assert.*;

// Chris, Nov 19: modders must be able to add heroes, built from pieces that already exist (data only, no code).
public class HeroModTest {

	public static String hero(String over){
		String base = "{\"format\":1,\"id\":\"chris.battle-mage\",\"name\":\"Battle Mage\",\"author\":\"Chris\","
				+ "\"baseClass\":\"WARRIOR\",\"hp\":22,\"str\":11,"
				+ "\"startingItems\":[{\"item\":\"weapon.melee.Sword\",\"level\":1}],"
				+ "\"talents\":{\"tier1\":[\"HEARTY_MEAL\",\"SCHOLARS_INTUITION\",\"SUCKER_PUNCH\",\"NATURES_AID\"],"
				+ "\"tier2\":%T2%,\"tier3\":%T3%},"
				+ "\"armorAbilities\":[\"HeroicLeap\",\"WarpBeacon\"]}";
		base = base.replace("%T2%", names(HeroClass.WARRIOR, 2)).replace("%T3%", names(HeroClass.MAGE, 3));
		return over == null ? base : over.replace("$", base);
	}

	static String names(HeroClass hc, int tier){
		java.util.ArrayList<java.util.LinkedHashMap<Talent, Integer>> t = new java.util.ArrayList<>();
		Talent.initClassTalents(hc, t);
		StringBuilder b = new StringBuilder("[");
		for (Talent x : t.get(tier - 1).keySet()){ if (b.length() > 1) b.append(','); b.append('"').append(x.name()).append('"'); }
		return b.append(']').toString();
	}

	@Test public void aMixedHeroFromExistingPiecesParses() throws Exception {
		HeroMod m = HeroMod.parse(hero(null));
		assertEquals("chris.battle-mage", m.id);
		assertEquals(HeroClass.WARRIOR, m.baseClass);
		assertEquals(22, m.hp); assertEquals(11, m.str);
		assertEquals(Sword.class, m.startingItems.get(0).type);
		assertEquals(1, m.startingItems.get(0).level);
		assertEquals(Talent.SCHOLARS_INTUITION, m.talentTiers.get(0).get(1)); // a Mage talent on a Warrior-based hero
		assertEquals(HeroicLeap.class, m.armorAbilities.get(0));
		assertEquals(WarpBeacon.class, m.armorAbilities.get(1));
	}

	private static void refused(String json, String reason){
		try { HeroMod.parse(json); fail("accepted: " + reason); }
		catch (HeroMod.Invalid e){ assertTrue(e.getMessage(), e.getMessage().contains(reason)); }
	}

	@Test public void badFilesAreRefusedWithAReasonAModderCanFix(){
		refused("not json {", "JSON"); // lenient reader: "not valid JSON" or "must be one JSON object"
		refused("[1,2]", "must be one JSON object");
		refused(hero(null).replace("\"format\":1", "\"format\":2"), "unsupported format");
		refused(hero(null).replace("chris.battle-mage", "Bad ID!"), "id may only use");
		refused(hero(null).replace("\"WARRIOR\"", "\"WIZARD\""), "baseClass must be one of");
		refused(hero(null).replace("\"hp\":22", "\"hp\":0"), "hp must be between");
		refused(hero(null).replace("\"str\":11", "\"str\":1.5"), "str must be a whole number");
		refused(hero(null).replace("weapon.melee.Sword", "weapon.melee.Lightsaber"), "no such item");
		refused(hero(null).replace("weapon.melee.Sword", "weapon.Weapon"), "isn't an item that can be given");
		refused(hero(null).replace("weapon.melee.Sword", "../../Evil"), "bad item name");
		refused(hero(null).replace("\"HEARTY_MEAL\"", "\"MADE_UP\""), "unknown talent");
		refused(hero(null).replace("\"HEARTY_MEAL\"", "\"SCHOLARS_INTUITION\""), "listed twice");
		refused(hero(null).replace("\"SUCKER_PUNCH\",", ""), "needs exactly 4 talents");
		refused(hero(null).replace("\"NATURES_AID\"", "\"" + firstOf(HeroClass.ROGUE, 2) + "\""), "isn't a tier 1 talent");
		refused(hero(null).replace("\"WarpBeacon\"", "\"Laser\""), "unknown armor ability");
		refused(hero(null).replace("\"armorAbilities\":[\"HeroicLeap\",\"WarpBeacon\"]", "\"armorAbilities\":[]"), "at least one ability");
	}

	@Test public void wrongKindsAndHugeNumbersAreRefusedNotCrashedOrWrapped(){
		// 4294967318 wraps to 22 through asInt; must be refused, not accepted as hp 22
		refused(hero(null).replace("\"hp\":22", "\"hp\":4294967318"), "hp must be between");
		// an object where an ability name belongs used to throw IllegalStateException past the installer and save restore
		refused(hero(null).replace("\"WarpBeacon\"", "{\"x\":1}"), "wrong kind");
		refused(hero(null).replace("\"HEARTY_MEAL\"", "[1]"), "");
	}

	static String firstOf(HeroClass hc, int tier){
		java.util.ArrayList<java.util.LinkedHashMap<Talent, Integer>> t = new java.util.ArrayList<>();
		Talent.initClassTalents(hc, t);
		return t.get(tier - 1).keySet().iterator().next().name();
	}

	@Test public void levelsOnlyOnUpgradableItems() throws Exception {
		String food = hero(null).replace("{\"item\":\"weapon.melee.Sword\",\"level\":1}", "{\"item\":\"food.Food\",\"level\":3}");
		try { HeroMod.parse(food); fail("a +3 Ration must be refused"); }
		catch (HeroMod.Invalid e){ assertTrue(e.getMessage(), e.getMessage().contains("can't be upgraded")); }
		String food0 = hero(null).replace("{\"item\":\"weapon.melee.Sword\",\"level\":1}", "{\"item\":\"food.Food\",\"level\":0,\"quantity\":2}");
		assertEquals(2, HeroMod.parse(food0).startingItems.get(0).quantity);
		assertEquals(1, HeroMod.parse(hero(null)).startingItems.get(0).level); // upgradable weapon keeps its level
	}

	@Test public void pickupOnlyItemsAreRefused() throws Exception {
		for (String p : new String[]{"Dewdrop", "TengusMask", "LostBackpack", "keys.IronKey", "journal.GuidePage", "quest.CorpseDust"})
			refused(hero(null).replace("weapon.melee.Sword\",\"level\":1", p + "\""), "only works when picked up");
	}

	@Test public void topLevelItemsLikeGoldCanBeGiven_butNotTheAmulet() throws Exception {
		HeroMod m = HeroMod.parse(hero(null).replace("{\"item\":\"weapon.melee.Sword\",\"level\":1}",
				"{\"item\":\"Gold\",\"quantity\":50},{\"item\":\"EnergyCrystal\",\"quantity\":5},{\"item\":\"Ankh\"}"));
		assertEquals(com.shatteredpixel.shatteredpixeldungeon.items.Gold.class, m.startingItems.get(0).type);
		assertEquals(50, m.startingItems.get(0).quantity);
		assertEquals(com.shatteredpixel.shatteredpixeldungeon.items.EnergyCrystal.class, m.startingItems.get(1).type);
		assertEquals(com.shatteredpixel.shatteredpixeldungeon.items.Ankh.class, m.startingItems.get(2).type);
		refused(hero(null).replace("weapon.melee.Sword\",\"level\":1", "Amulet\""), "Amulet can't be a starting item");
		refused(hero(null).replace("weapon.melee.Sword", "weapon..Sword"), "bad item name");
		refused(hero(null).replace("weapon.melee.Sword", "gold"), "bad item name");
	}

	@Test public void generalItemTypesAreRefused() throws Exception {
		for (String g : HeroMod.GENERIC_BASES)
			refused(hero(null).replace("weapon.melee.Sword\",\"level\":1", g + "\""), "is a general item type");
		assertEquals(com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing.class, HeroMod.parse(
				hero(null).replace("weapon.melee.Sword\",\"level\":1", "potions.PotionOfHealing\"")).startingItems.get(0).type);
	}

	@Test public void controlCharactersAreRefusedInOneLineFields() throws Exception {
		refused(hero(null).replace("Battle Mage", "Battle\\nMage"), "name can't contain line breaks");
		refused(hero(null).replace("\"Chris\",", "\"Ch\\tris\","), "author can't contain");
		refused(hero(null).replace("\"author\"", "\"description\":\"a\\u0007b\",\"author\""), "description can't contain control");
		HeroMod m = HeroMod.parse(hero(null).replace("\"author\"", "\"description\":\"line one\\nline two\",\"author\""));
		assertEquals("line one\nline two", m.description);
	}
}
