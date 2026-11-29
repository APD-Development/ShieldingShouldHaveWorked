package com.shatteredpixel.shatteredpixeldungeon.apd.query;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.shatteredpixel.shatteredpixeldungeon.apd.HeadlessTestSupport;
import com.shatteredpixel.shatteredpixeldungeon.apd.replay.FloorReplay;
import com.shatteredpixel.shatteredpixeldungeon.apd.replay.PickOneRebuild;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ApdEvent;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.GameFacts;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ItemEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunLogReader;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.TelemetryVersion;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

//Chris, Nov 29: every pick-one choice of a run recorded before 1.17 is rebuilt into its upgrade file. Recorded quest offers are paired
//with the item actually received; the trinket deck is rebuilt from the seed; a pick that is not among the rebuilt options is "could not
//be rebuilt", never a guess; rebuilt rows say how they were rebuilt.
public class PickOneRebuildTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final TelemetryVersion OLD = new TelemetryVersion(1, 16);
	private static final String RS = "r1-aaaaaaaaaaaa";
	private static final String GHOST = "actors.mobs.npcs.Ghost", IMP = "actors.mobs.npcs.Imp";
	private static final String CATALYST = "items.trinkets.TrinketCatalyst";

	@Before
	public void setUp(){
		HeadlessTestSupport.start();
		FloorReplay.setLiveGameCheck(null);
		PickOneRebuild.resetTally();
	}

	@After
	public void tearDown(){
		RunUpgrade.setExtras(null);
		RunUpgrade.deferred.clear();
		FloorReplay.setLiveGameCheck(null);
	}

	private SyntheticLog log( String id ) throws Exception {
		return new SyntheticLog(tmp.getRoot(), id, OLD, 100);
	}

	private List<FactEvents.Observation> rebuild( SyntheticLog l ) throws Exception {
		l.close(true);
		ReadResult r = RunLogReader.read(l.file);
		List<FactEvents.Observation> out = PickOneRebuild.INSTANCE.extra(r);
		assertNotNull(out);
		return out;
	}

	private static List<FactEvents.Observation> of( List<FactEvents.Observation> rows, String giver ){
		List<FactEvents.Observation> out = new ArrayList<>();
		for (FactEvents.Observation o : rows) if (o.subject.equals(giver)) out.add(o);
		return out;
	}

	//tags: item, enchant, outcome, recorded, offered, note; values: level, option, options, floor, branch, hero
	private static void row( FactEvents.Observation o, String item, int level, String enchant, String outcome, String recorded ){
		assertEquals(GameFacts.PICK_ONE.key, o.key);
		assertEquals(item, o.tags[0]);
		assertEquals(level, o.values[0]);
		assertEquals(enchant, o.tags[1]);
		assertEquals(outcome, o.tags[2]);
		assertEquals(recorded, o.tags[3]);
	}

	@Test
	public void aRecordedGhostOfferIsPairedWithTheItemReceived() throws Exception {
		SyntheticLog l = log("g").start("run-g", 0, "WARRIOR", RS, 0, 0, false).enter(2)
				.questReward("w1", "items.weapon.melee.Shortsword", 0, "", GHOST)
				.questReward("a1", "items.armor.LeatherArmor", 0, "", GHOST).tick(50)
				//the ghost's enchant goes onto the weapon when it is taken
				.registeredAs("w1", "items.weapon.melee.Shortsword", 0, "Blazing", ItemEvents.ORIGIN_OBSERVED)
				.acquired("w1", "shortsword", 1, true, 0).questStep("Sad ghost", "done");
		List<FactEvents.Observation> g = of(rebuild(l), PickOne.GHOST);
		assertEquals(2, g.size());
		row(g.get(0), "Shortsword", 0, "Blazing", PickOne.TAKEN, PickOne.FROM_ITEMS);
		row(g.get(1), "Leather armor", 0, g.get(1).tags[1], PickOne.PASSED, PickOne.FROM_ITEMS);
		assertEquals(1, g.get(0).values[1]);
		assertEquals(2, g.get(0).values[2]);
		assertEquals(2, g.get(0).values[3]);
		assertTrue(g.get(0).tags[4].startsWith("Shortsword +0 Blazing; Leather armor +0"));
		assertEquals(1, PickOneRebuild.TALLY.get(PickOne.GHOST).fromItems);
	}

	@Test
	public void aGhostRewardTakenInALogWithoutASeedCouldNotBeRebuilt() throws Exception {
		SyntheticLog l = log("noseed");
		l.seed = 0;
		l.start("run-n", 0, "WARRIOR", RS, 0, 0, false).enter(3).tick(20).questStep("Sad ghost", "done");
		List<FactEvents.Observation> g = of(rebuild(l), PickOne.GHOST);
		assertEquals(1, g.size());
		assertEquals(PickOne.NOT_REBUILT, g.get(0).tags[3]);
		assertEquals("", g.get(0).tags[4]);   //no guessed options
		assertEquals(-1, g.get(0).values[2]);
		assertEquals(1, PickOneRebuild.TALLY.get(PickOne.GHOST).notRebuilt);
	}

	private SyntheticLog vault( SyntheticLog l ){
		return l.start("run-i", 0, "WARRIOR", RS, 0, 0, false).enter(17)
				.questReward("i1", "items.rings.RingOfEnergy", 3, "", IMP)
				.questReward("i2", "items.wands.WandOfFrost", 2, "", IMP)
				.enterBranch(17, 1).tick(10);
	}

	@Test
	public void theImpTreasureStillHeldAfterLeavingTheVaultIsTheOneTaken() throws Exception {
		SyntheticLog l = vault(log("imp1")).acquired("i1", "ring", 5, true, 3).tick(30).enterBranch(17, 0).tick(5).equip("i1", "ring", 5);
		List<FactEvents.Observation> i = of(rebuild(l), PickOne.IMP);
		assertEquals(2, i.size());
		row(i.get(0), "Ring of energy", 3, "", PickOne.TAKEN, PickOne.FROM_ITEMS);
		row(i.get(1), "Wand of frost", 2, "", PickOne.PASSED, PickOne.FROM_ITEMS);
		assertEquals(1, i.get(0).values[4]);  //picked up inside the vault (branch 1)
	}

	@Test
	public void anImpTreasureNeverSeenAfterTheVaultIsNotGuessedAsKept() throws Exception {
		SyntheticLog l = vault(log("imp2")).acquired("i1", "ring", 5, true, 3).leftNow("i1", ItemEvents.LEFT_UNKNOWN).tick(30).enterBranch(17, 0);
		List<FactEvents.Observation> i = of(rebuild(l), PickOne.IMP);
		assertEquals(1, i.size());
		row(i.get(0), "Ring of energy", 3, "", PickOne.TAKEN, PickOne.NOT_REBUILT);
		assertEquals("", i.get(0).tags[4]);
	}

	@Test
	public void aVaultEnteredAndNothingTakenIsOfferedButNeverPicked() throws Exception {
		SyntheticLog l = vault(log("imp3")).tick(30).enterBranch(17, 0);
		List<FactEvents.Observation> i = of(rebuild(l), PickOne.IMP);
		assertEquals(2, i.size());
		for (FactEvents.Observation o : i) assertEquals(PickOne.NEVER_PICKED, o.tags[2]);
	}

	private static final long SEED = 4242;

	private SyntheticLog catalyst( SyntheticLog l, String uid, String trinketUid, String trinket ){
		return l.registeredAs(uid, CATALYST, 0, "", ItemEvents.ORIGIN_GENERATED).tick(5)
				.leftNow(uid, ItemEvents.LEFT_UNKNOWN).registeredAs(trinketUid, trinket, 0, "", ItemEvents.ORIGIN_OBSERVED).tick(5);
	}

	@Test
	public void aCatalystsOptionsAreTheNextFourDrawsOfTheSeedsTrinketDeck() throws Exception {
		List<List<PickOne.Option>> deck = FloorReplay.trinketDraws(SEED, 0, Arrays.asList((String) null, null));
		assertEquals(4, deck.get(0).size());
		String picked = deck.get(0).get(2).cls;
		//the second catalyst's pick is not among its rebuilt draws: it must not be guessed
		String notDrawn = null;
		for (String c : new String[]{ "items.trinkets.RatSkull", "items.trinkets.ParchmentScrap", "items.trinkets.PetrifiedSeed",
				"items.trinkets.ExoticCrystals", "items.trinkets.MossyClump", "items.trinkets.DimensionalSundial" }){
			boolean in = false;
			for (PickOne.Option o : deck.get(1)) if (o.cls.equals(c)) in = true;
			if (!in){ notDrawn = c; break; }
		}
		SyntheticLog l = log("cat").start("run-c", 0, "WARRIOR", RS, 0, 0, false).enter(3);
		catalyst(l, "c1", "t1", picked);
		l.enter(6);
		catalyst(l, "c2", "t2", notDrawn);
		List<FactEvents.Observation> c = of(rebuild(l), PickOne.CATALYST);
		assertEquals(5, c.size());
		for (int k = 0; k < 4; k++){
			FactEvents.Observation o = c.get(k);
			assertEquals(PickOne.itemName(deck.get(0).get(k).cls), o.tags[0]);
			assertEquals(k == 2 ? PickOne.TAKEN : PickOne.PASSED, o.tags[2]);
			assertEquals(PickOne.FROM_SEED, o.tags[3]);
			assertEquals(k + 1, o.values[1]);
			assertEquals(4, o.values[2]);
		}
		assertEquals(PickOne.NOT_REBUILT, c.get(4).tags[3]);
		assertEquals(PickOne.itemName(notDrawn), c.get(4).tags[0]);
		PickOneRebuild.Tally t = PickOneRebuild.TALLY.get(PickOne.CATALYST);
		assertEquals(2, t.choices);
		assertEquals(1, t.fromSeed);
		assertEquals(1, t.notRebuilt);
	}

	@Test
	public void aTransmutationIntoATrinketDrawsFromTheSameDeck() throws Exception {
		List<List<PickOne.Option>> first = FloorReplay.trinketDraws(SEED, 0, Collections.singletonList((String) null));
		String a = first.get(0).get(0).cls;
		List<List<PickOne.Option>> deck = FloorReplay.trinketDraws(SEED, 0, Arrays.asList(null, a, null));
		String into = deck.get(1).get(0).cls;
		assertTrue(!into.equals(a));
		String picked = deck.get(2).get(1).cls;
		SyntheticLog l = log("tr").start("run-t", 0, "WARRIOR", RS, 0, 0, false).enter(3);
		catalyst(l, "c1", "t1", a);
		l.leftNow("t1", ItemEvents.LEFT_TRANSFORMED).registeredAs("t2", into, 0, "", ItemEvents.ORIGIN_TRANSFORMED).tick(5);
		catalyst(l, "c2", "t3", picked);
		List<FactEvents.Observation> c = of(rebuild(l), PickOne.CATALYST);
		assertEquals(8, c.size());
		for (int k = 0; k < 4; k++){
			assertEquals(PickOne.itemName(deck.get(2).get(k).cls), c.get(4 + k).tags[0]);
		}
		assertEquals(PickOne.TAKEN, c.get(5).tags[2]);
		assertEquals(2, PickOneRebuild.TALLY.get(PickOne.CATALYST).fromSeed);
	}

	@Test
	public void aBusyGameLeavesTheLogForALaterUpgrade() throws Exception {
		String drawn = FloorReplay.trinketDraws(SEED, 0, Collections.singletonList((String) null)).get(0).get(0).cls;
		FloorReplay.setLiveGameCheck(() -> "a game is open behind this screen");
		SyntheticLog l = log("busy").start("run-b", 0, "WARRIOR", RS, 0, 0, false).enter(3);
		catalyst(l, "c1", "t1", drawn);
		l.leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 3, 1, 10).close(true);
		PickOneRebuild.install();
		File root = tmp.getRoot();
		assertEquals(0, RunUpgrade.upgradeAll(root));
		assertTrue(RunUpgrade.deferred.contains("busy"));
		assertTrue(!RunUpgrade.fileFor(root, "busy").isFile());
		//once the game is closed it is written, with its choice in it, and the writer names what was added
		FloorReplay.setLiveGameCheck(null);
		assertEquals(1, RunUpgrade.upgradeAll(root));
		assertTrue(!RunUpgrade.deferred.contains("busy"));
		ReadResult up = RunLogReader.read(RunUpgrade.fileFor(root, "busy"));
		assertTrue(up.header.writerBuild, up.header.writerBuild.endsWith(" picks=1"));
		int picks = 0;
		for (ApdEvent e : up.events){
			if (!FactEvents.isFactEvent(e.type)) continue;
			for (FactEvents.Observation o : FactEvents.decode(e, up)) if (o.key.equals(GameFacts.PICK_ONE.key)) picks++;
		}
		assertEquals(4, picks);
		assertEquals("already up to date", 0, RunUpgrade.upgradeAll(root));
	}

	@Test
	public void anUpgradeWrittenBeforeThePicksExistedIsWrittenAgain() throws Exception {
		SyntheticLog l = log("again").start("run-a", 0, "WARRIOR", RS, 0, 0, false).enter(2);
		l.leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 2, 1, 10).close(true);
		File root = tmp.getRoot();
		RunUpgrade.setExtras(null);
		assertEquals(1, RunUpgrade.upgradeAll(root));
		PickOneRebuild.install();
		assertEquals(1, RunUpgrade.upgradeAll(root));
		assertEquals(0, RunUpgrade.upgradeAll(root));
	}

	@Test
	public void noChoiceIsInventedForARunThatNeverReachedOne() throws Exception {
		SyntheticLog l = log("none").start("run-0", 0, "WARRIOR", RS, 0, 0, false).enter(1).tick(30).enter(2).tick(30);
		assertEquals(0, rebuild(l).size());
		for (PickOneRebuild.Tally t : PickOneRebuild.TALLY.values()) assertEquals(0, t.choices);
	}
}
