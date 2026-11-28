package com.shatteredpixel.shatteredpixeldungeon.apd.query;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.shatteredpixel.shatteredpixeldungeon.apd.stats.Fact;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ItemEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.TelemetryVersion;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

//Telemetry 1.17 re-reader (APD-telemetry-spec items 60, 65, 66): what older logs could not say directly is rebuilt, marked
//"derived from old log", and nothing they did not capture is filled in.
public class Telemetry117ReaderTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final String RS = "r1-aaaaaaaaaaaa";
	private static final TelemetryVersion OLD = new TelemetryVersion(1, 16);

	private SyntheticLog log( String id, TelemetryVersion v ){
		return new SyntheticLog(tmp.getRoot(), id, v, 100).start("run-" + id, 0, "WARRIOR", RS, 0, 30, false);
	}

	private Catalog catalog(){
		return new DatasetStore(tmp.getRoot()).load();
	}

	@Test
	public void aReloadOnTheSameFloorIsOneVisitDerivedForOldLogs(){
		//enter at clock 2, ten turns, the reload writes the entry again at 13, five more, leave at 19
		log("a", OLD).enter(3).tick(10).enterAs(3, "CONTINUE").tick(5).leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 3, 2, 10).close(true);
		Dataset f = catalog().dataset(EventDatasets.FLOORS);
		assertEquals("one visit, not two", 1, f.rows.size());
		Row row = f.rows.get(0);
		int c = f.def.indexOf("floor.turns");
		assertEquals(17, row.num(c));
		assertEquals(Fact.PROV_DERIVED, row.prov(c));
	}

	@Test
	public void aReloadInANewLogIsRecordedNotDerived(){
		log("b", TelemetryVersion.CURRENT).enter(3).tick(10).enterAs(3, "CONTINUE").tick(5).leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 3, 2, 10).close(true);
		Dataset f = catalog().dataset(EventDatasets.FLOORS);
		assertEquals(1, f.rows.size());
		assertEquals(Fact.PROV_RECORDED, f.rows.get(0).prov(f.def.indexOf("floor.turns")));
	}

	@Test
	public void aContinueOnAnotherFloorStillStartsANewVisit(){
		log("c", OLD).enter(3).tick(10).enterAs(4, "CONTINUE").tick(5).leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 4, 2, 10).close(true);
		assertEquals(2, catalog().dataset(EventDatasets.FLOORS).rows.size());
	}

	@Test
	public void healingTicksJoinIntoOneEffectTotal(){
		log("d", OLD).enter(1).heal(3, true, "potion.healing").heal(4, true, "potion.healing").heal(2, true, "potion.healing")
				.tick(20).heal(5, true, "potion.healing").heal(1, true, "regen")
				.leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 1, 1, 10).close(true);
		Dataset h = catalog().dataset(EventDatasets.HEALS);
		int c = h.def.indexOf("heal.effectTotal");
		assertEquals(9, h.rows.get(0).num(c));
		assertEquals(Fact.PROV_DERIVED, h.rows.get(0).prov(c));
		assertFalse("only the first tick carries the total", h.rows.get(1).isKnown(c));
		assertEquals("a later, separate effect has its own total", 5, h.rows.get(3).num(c));
		assertFalse("other healing is never part of it", h.rows.get(4).isKnown(c));
	}

	@Test
	public void aStackPickupIsRebuiltFromTheMergeAndMarkedDerived(){
		log("e", OLD).enter(1)
				.registered("u1", "items.weapon.missiles.darts.Dart", 0, false, ItemEvents.ORIGIN_GENERATED).acquired("u1", "dart", 1, true, 0)
				.registered("u2", "items.weapon.missiles.darts.Dart", 0, false, ItemEvents.ORIGIN_GENERATED).seen("u2", "dart", 1)
				.lineage(ItemEvents.LIN_MERGE, "u2", "u1")
				.leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 1, 1, 10).close(true);
		Dataset items = catalog().dataset(Datasets.ITEMS);
		Row piece = null;
		for (Row r : items.rows) if (r.id.endsWith("/u2")) piece = r;
		int c = items.def.indexOf("item.acquired");
		assertEquals(1, piece.num(c));
		assertEquals(Fact.PROV_DERIVED, piece.prov(c));
	}

	@Test
	public void runsShowWhyTheyEndedAndRealAndPlayedTime(){
		com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactKind fg = com.shatteredpixel.shatteredpixeldungeon.apd.stats.GameFacts.TIME_FOREGROUND;
		com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactKind end = com.shatteredpixel.shatteredpixeldungeon.apd.stats.GameFacts.RUN_END;
		log("f", TelemetryVersion.CURRENT).enter(1)
				.factTags(fg, "", new String[]{ "save" }, 60_000, 1_000, 1, 0, 0)
				.factTags(fg, "", new String[]{ "save" }, 120_000, 1_000, 1, 0, 0)
				//a new session counts from zero again
				.factTags(fg, "", new String[]{ "save" }, 30_000, 0, 1, 0, 0)
				.factTags(end, "", new String[]{ "died" }, 1_700_000_000_000L + 3_600_000, 1, 0, 0)
				.leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 1, 1, 10).close(true);
		Dataset runs = catalog().dataset(Datasets.RUNS);
		Row row = runs.rows.get(0);
		assertEquals("died", row.text(runs.def.indexOf("run.endReason")));
		assertEquals(6000, row.num(runs.def.indexOf("run.realMinutes")));     //60 minutes, in hundredths
		assertEquals(250, row.num(runs.def.indexOf("run.playedMinutes")));    //150 seconds
	}

	@Test
	public void anOldRunGetsADerivedEndReasonButNoRealTime(){
		log("g", OLD).enter(1).leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 1, 1, 10).close(true);
		Dataset runs = catalog().dataset(Datasets.RUNS);
		//the upgrade rebuilds why it ended from the old log, marked derived; the real time was never recorded and stays blank
		assertEquals("died", runs.rows.get(0).text(runs.def.indexOf("run.endReason")));
		assertEquals(Fact.PROV_DERIVED, runs.rows.get(0).prov(runs.def.indexOf("run.endReason")));
		assertFalse(runs.rows.get(0).isKnown(runs.def.indexOf("run.realMinutes")));
	}
}
