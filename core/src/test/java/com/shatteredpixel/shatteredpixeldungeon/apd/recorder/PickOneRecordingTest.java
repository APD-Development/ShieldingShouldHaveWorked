package com.shatteredpixel.shatteredpixeldungeon.apd.recorder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.apd.replay.FloorReplay;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ApdEvent;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.EventTypes;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.GameFacts;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Blazing;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Shortsword;
import com.watabou.utils.Bundle;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

//Chris, Nov 29: every pick-one choice is recorded live: each option offered (class, level, enchant or glyph), the one taken, the ones
//passed, the floor, and every time the player backs out without picking. Hidden truth, marked "live".
public class PickOneRecordingTest {

	@Before
	@After
	public void cleanUp(){
		ApdRecorder.reset();
		FloorReplay.setLiveGameCheck(null);
	}

	private static List<FactEvents.Observation> picks( ReadResult result ){
		List<FactEvents.Observation> out = new ArrayList<>();
		for (ApdEvent event : result.events){
			if (!FactEvents.isFactEvent(event.type)) continue;
			for (FactEvents.Observation o : FactEvents.decode(event, result)) if (o.key.equals(GameFacts.PICK_ONE.key)) out.add(o);
		}
		return out;
	}

	@Test
	public void aGhostRewardRecordsBothOptionsWithTheQuestsEnchantAndWhichWasTaken() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(401L);
		String runId = ApdRecorder.currentRunId();
		Shortsword sword = new Shortsword();
		sword.level(1);
		LeatherArmor armor = new LeatherArmor();
		armor.level(1);
		List<Item> offered = Arrays.asList(sword, armor);
		//looked at the armor and put it back, closed the window, then took the sword
		ApdPlay.onPickOneBackedOut(PickOne.GHOST, offered, armor, new Blazing(), null);
		ApdPlay.onPickOneBackedOut(PickOne.GHOST, offered, null, new Blazing(), null);
		ApdPlay.onPickOne(PickOne.GHOST, offered, sword, new Blazing(), null);
		ApdRecorder.flushForReading();
		List<FactEvents.Observation> got = picks(s.read(runId));
		assertEquals(4, got.size());
		int hero = Dungeon.hero.pos;
		//tags: item, enchant, outcome, recorded, all options, note; values: level, option, options, floor, branch, hero
		assertArrayEquals(new String[]{ "Leather armor", "", PickOne.BACKED_OUT, PickOne.LIVE, "Shortsword +1 Blazing; Leather armor +1", "looked at it and put it back" }, got.get(0).tags);
		assertArrayEquals(new long[]{ 1, 2, 2, Dungeon.depth, Dungeon.branch, hero }, got.get(0).values);
		assertArrayEquals(new String[]{ "", "", PickOne.BACKED_OUT, PickOne.LIVE, "Shortsword +1 Blazing; Leather armor +1", "closed without picking" }, got.get(1).tags);
		assertEquals(0, got.get(1).values[1]);
		assertArrayEquals(new String[]{ "Shortsword", "Blazing", PickOne.TAKEN, PickOne.LIVE, "Shortsword +1 Blazing; Leather armor +1", "" }, got.get(2).tags);
		assertArrayEquals(new long[]{ 1, 1, 2, Dungeon.depth, Dungeon.branch, hero }, got.get(2).values);
		assertArrayEquals(new String[]{ "Leather armor", "", PickOne.PASSED, PickOne.LIVE, "Shortsword +1 Blazing; Leather armor +1", "" }, got.get(3).tags);
		for (FactEvents.Observation o : got) assertEquals(PickOne.GHOST, o.subject);
		//hidden truth: an internal fact
		for (ApdEvent e : s.read(runId).events){
			if (e.type != EventTypes.FACT && e.type != EventTypes.FACT_INTERNAL) continue;
			for (FactEvents.Observation o : FactEvents.decode(e, s.read(runId))) if (o.key.equals(GameFacts.PICK_ONE.key)) assertEquals(EventTypes.FACT_INTERNAL, e.type);
		}
	}

	@Test
	public void leavingTheVaultWithSomethingElsePassesEveryTreasure() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(402L);
		String runId = ApdRecorder.currentRunId();
		List<PickOne.Option> vault = Arrays.asList(new PickOne.Option("items.rings.RingOfEnergy", 3, ""),
				new PickOne.Option("items.wands.WandOfFrost", 2, ""));
		ApdPlay.onPickOne(PickOne.IMP, vault, -1, new PickOne.Option("items.potions.PotionOfHealing", 0, ""));
		ApdPlay.onPickOne(PickOne.IMP, vault, 1, null);
		ApdRecorder.flushForReading();
		List<FactEvents.Observation> got = picks(s.read(runId));
		assertEquals(4, got.size());
		assertEquals(PickOne.PASSED, got.get(0).tags[2]);
		assertEquals(PickOne.PASSED, got.get(1).tags[2]);
		assertEquals("took something else: Potion of healing +0", got.get(0).tags[5]);
		assertEquals(PickOne.PASSED, got.get(2).tags[2]);
		assertEquals(PickOne.TAKEN, got.get(3).tags[2]);
		assertEquals("Wand of frost", got.get(3).tags[0]);
	}

	@Test
	public void nothingIsRecordedWhenNoRunIsBeingRecorded(){
		ApdRecorder.reset();
		ApdPlay.onPickOne(PickOne.WANDMAKER, Collections.<Item>singletonList(new Shortsword()), null, null, null);
		ApdPlay.onPickOneBackedOut(PickOne.WANDMAKER, Collections.<Item>singletonList(new Shortsword()), null, null, null);
	}

	//the deck rebuild is the real game's deck: in a live run, the next 4 trinkets the game draws are the 4 the replay gives, and the replay
	//leaves the live game's deck where it was
	@Test
	public void theRebuiltTrinketDeckIsTheGamesOwnDeck() throws Exception {
		for (long seed : new long[]{ 403L, 7224809278976L, 2894827097918L }){
			ItemTestSupport.startRun(seed);
			List<List<PickOne.Option>> replay = FloorReplay.trinketDraws(Dungeon.seed, Dungeon.challenges, Arrays.asList(null, null));
			for (int step = 0; step < 2; step++){
				for (int i = 0; i < 4; i++){
					Item live = Generator.random(Generator.Category.TRINKET);
					assertEquals("seed " + seed + " draw " + (step * 4 + i), replay.get(step).get(i).cls, ApdPlay.className(live.getClass()));
				}
			}
			ApdRecorder.reset();
		}
	}

	@Test
	public void theImpsVaultOfferIsKeptInTheSave() throws Exception {
		ItemTestSupport.startRun(404L);
		java.lang.reflect.Field spawned = Imp.Quest.class.getDeclaredField("spawned");
		spawned.setAccessible(true);
		spawned.setBoolean(null, true);
		java.lang.reflect.Field old = Imp.Quest.class.getDeclaredField("oldQuest");
		old.setAccessible(true);
		old.setBoolean(null, false);
		Imp.Quest.apdOffered = new ArrayList<>(Arrays.asList(new PickOne.Option("items.weapon.melee.Gauntlet", 2, "Blazing").encode(),
				new PickOne.Option("items.wands.WandOfFrost", 4, "").encode()));
		Bundle b = new Bundle();
		Imp.Quest.storeInBundle(b);
		Imp.Quest.reset();
		assertTrue(Imp.Quest.apdOffered.isEmpty());
		Imp.Quest.restoreFromBundle(b);
		assertEquals(2, Imp.Quest.apdOffered.size());
		assertTrue(PickOne.Option.decode(Imp.Quest.apdOffered.get(0)).sameAs(new PickOne.Option("items.weapon.melee.Gauntlet", 2, "Blazing")));
		//a save from before this was recorded has none, and loads
		Bundle older = new Bundle();
		Imp.Quest.apdOffered = new ArrayList<>();
		Imp.Quest.storeInBundle(older);
		Imp.Quest.restoreFromBundle(older);
		assertTrue(Imp.Quest.apdOffered.isEmpty());
		Imp.Quest.reset();
	}

	@Test
	public void aWeaponsOwnEnchantIsNotReplacedByTheQuestsEnchant(){
		Shortsword sword = new Shortsword();
		sword.enchant(new com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Lucky());
		PickOne.Option o = ApdPlay.pickOption(sword, new Blazing(), null);
		assertEquals("Lucky", o.enchant);
		assertEquals("items.weapon.melee.Shortsword", o.cls);
		assertTrue(((Weapon) sword).enchantment != null);
	}
}
