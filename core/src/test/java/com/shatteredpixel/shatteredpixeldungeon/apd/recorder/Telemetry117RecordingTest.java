package com.shatteredpixel.shatteredpixeldungeon.apd.recorder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ApdEvent;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

//Telemetry 1.17 (APD-telemetry-spec): new observations carry floor, branch and hero cell, record known causes, write unknown as unknown.
public class Telemetry117RecordingTest {

	@Before
	@After
	public void cleanUp(){
		ApdRecorder.reset();
	}

	private static List<FactEvents.Observation> facts( ReadResult result, String key ){
		List<FactEvents.Observation> out = new ArrayList<>();
		for (ApdEvent event : result.events){
			if (!FactEvents.isFactEvent(event.type)) continue;
			for (FactEvents.Observation o : FactEvents.decode(event, result)) if (o.key.equals(key)) out.add(o);
		}
		return out;
	}

	@Test
	public void aSearchIsRecordedWithWhereItWasAndWhatItCovered() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(301L);
		String runId = ApdRecorder.currentRunId();
		int w = Dungeon.level.width(), hero = Dungeon.hero.pos;
		ApdPlay.onSearchBegin(true);
		ApdPlay.onSearchEnd();
		ApdPlay.onSearchDetail(true, hero, 2, 8, 1, 0);
		//the search after a step that found nothing is not written
		ApdPlay.onSearchDetail(false, hero, 0, 8, 0, 0);
		ApdPlay.noteSearchMode("wall");
		ApdPlay.onSearchDetail(true, hero, 2, 8, 0, 0);
		ApdRecorder.flushForReading();
		List<FactEvents.Observation> got = facts(s.read(runId), "explore.searchDetail");
		assertEquals(2, got.size());
		assertArrayEquals(new long[]{ hero, w, 2, 8, 1, Dungeon.depth, Dungeon.branch, hero }, got.get(0).values);
		assertArrayEquals(new String[]{ "search", "secret door" }, got.get(0).tags);
		assertArrayEquals(new String[]{ "wall", "nothing" }, got.get(1).tags);
	}

	@Test
	public void aChoiceKeepsEveryOptionOffered() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(302L);
		String runId = ApdRecorder.currentRunId();
		ApdPlay.onChoice("Wandmaker reward", "Wand of Frost", Arrays.asList("Wand of Frost", "Wand of Lightning"));
		ApdRecorder.flushForReading();
		List<FactEvents.Observation> got = facts(s.read(runId), "choice.made");
		assertEquals(1, got.size());
		assertEquals("Wandmaker reward", got.get(0).subject);
		assertArrayEquals(new String[]{ "Wand of Frost", "Wand of Frost;Wand of Lightning" }, got.get(0).tags);
	}

	@Test
	public void theBuildAndDeviceAreRecordedUnknownWhenNotKnown() throws Exception {
		ApdPlay.buildCommit = "";
		ApdPlay.deviceModel = "";
		RecorderTestSupport.Session s = ItemTestSupport.startRun(303L);
		String runId = ApdRecorder.currentRunId();
		ApdRecorder.flushForReading();
		List<FactEvents.Observation> got = facts(s.read(runId), "run.info");
		assertEquals(1, got.size());
		assertEquals("unknown", got.get(0).tags[2]);
		assertEquals("unknown", got.get(0).tags[3]);
	}

	@Test
	public void settingsAreWrittenOnArrivalAndOnlyAgainWhenTheyChange() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(304L);
		String runId = ApdRecorder.currentRunId();
		ApdPlay.onHeroTurn();
		com.shatteredpixel.shatteredpixeldungeon.Statistics.duration += 1;
		ApdPlay.onHeroTurn();
		boolean was = com.shatteredpixel.shatteredpixeldungeon.SPDSettings.autoEatWhenHungry();
		com.shatteredpixel.shatteredpixeldungeon.SPDSettings.autoEatWhenHungry(!was);
		com.shatteredpixel.shatteredpixeldungeon.Statistics.duration += 1;
		ApdPlay.onHeroTurn();
		com.shatteredpixel.shatteredpixeldungeon.SPDSettings.autoEatWhenHungry(was);
		ApdRecorder.flushForReading();
		List<FactEvents.Observation> got = facts(s.read(runId), "settings.active");
		assertEquals(2, got.size());
		assertEquals("", got.get(0).tags[1]);
		assertEquals("autoEatWhenHungry", got.get(1).tags[1]);
	}

	@Test
	public void erasingAnOpenRunSaysWhy() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(305L);
		String runId = ApdRecorder.currentRunId();
		ApdRecorder.onSlotDeleted(s.slot);
		List<FactEvents.Observation> got = facts(s.read(runId), "run.endReason");
		assertEquals(1, got.size());
		assertEquals("erased by the player", got.get(0).tags[0]);
	}

	@Test
	public void floorTraceSurvivesASaveAndUnknownStaysUnknown(){
		TraceTracker.FloorState f = new TraceTracker.FloorState();
		f.walked.set(5);
		f.walked.set(700);
		f.roomsEntered.add(3);
		f.mobsSeen.add(42);
		f.turnsBefore = 123;
		f.starvingTurns = 7;
		f.partial = true;
		TraceTracker.FloorState back = TraceTracker.FloorState.decode(f.encode());
		assertTrue(back.walked.get(5) && back.walked.get(700));
		assertEquals(2, back.walked.cardinality());
		assertTrue(back.roomsEntered.contains(3));
		assertTrue(back.mobsSeen.contains(42));
		assertEquals(123, back.turnsBefore);
		assertEquals(7, back.starvingTurns);
		assertTrue(back.partial);
		//a floor saved before 1.17 has no trace: nothing is invented for it
		TraceTracker.FloorState none = TraceTracker.FloorState.decode(null);
		assertEquals(0, none.walked.cardinality());
		assertEquals(0, none.turnsBefore);
		assertFalse(none.partial);
		//a damaged trace loses only what it held
		assertEquals(0, TraceTracker.FloorState.decode("v1|!!!|x").walked.cardinality());
	}

	@Test
	public void theFloorTraceIsSavedWithTheLevel() throws Exception {
		ItemTestSupport.startRun(306L);
		ApdPlay.onHeroTurn();
		Dungeon.saveAll();
		assertTrue(Dungeon.level.apdTrace != null && Dungeon.level.apdTrace.startsWith("v1|"));
		com.watabou.utils.Bundle b = new com.watabou.utils.Bundle();
		Dungeon.level.storeInBundle(b);
		assertEquals(Dungeon.level.apdTrace, b.getString("apd_trace"));
	}

	@Test
	public void questStepsFromOfferToAbandonedAtTheEnd() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(310L);
		String runId = ApdRecorder.currentRunId();
		ApdPlay.onQuest("Wandmaker", "given");
		ApdPlay.onPickedUp(new com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust(), Dungeon.hero.pos);
		ApdRecorder.onSlotDeleted(s.slot);
		ReadResult r = s.read(runId);
		List<FactEvents.Observation> got = facts(r, "quest.step");
		assertEquals(3, got.size());
		assertEquals("offered and accepted", got.get(0).tags[0]);
		assertEquals("progress: got a quest item", got.get(1).tags[0]);
		assertEquals("abandoned: the run ended", got.get(2).tags[0]);
		assertEquals("erased by the player", facts(r, "run.endReason").get(0).tags[0]);
	}

	@Test
	public void aThrowIsFollowedToItsHitAndItsPickup() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(311L);
		String runId = ApdRecorder.currentRunId();
		com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart dart = new com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart();
		int cell = ItemTestSupport.freeCell();
		com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat rat = new com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat();
		ApdPlay.onThrow(dart, cell);
		ApdPlay.noteAttackRolled(Dungeon.hero, rat, false);
		ApdPlay.onPickedUp(new com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart(), cell);
		List<FactEvents.Observation> got = facts(s.read(runId), "item.throwOutcome");
		assertEquals(2, got.size());
		assertEquals("missed", got.get(0).tags[0]);
		assertEquals("picked back up", got.get(1).tags[0]);
	}

	@Test
	public void aStatusEffectOnTheHeroKeepsItsCauseAndDamage() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(312L);
		String runId = ApdRecorder.currentRunId();
		com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat rat = new com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat();
		com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Poison poison = new com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Poison();
		ApdPlay.noteAttackRolled(rat, Dungeon.hero, true);
		ApdPlay.onBuffAttached(poison, Dungeon.hero);
		ApdPlay.onDamage(Dungeon.hero, poison, 3, false);
		ApdPlay.onDamage(Dungeon.hero, poison, 2, false);
		ApdPlay.onBuffDetached(poison, Dungeon.hero);
		List<FactEvents.Observation> got = facts(s.read(runId), "status.hero");
		assertEquals(2, got.size());
		assertEquals("enemy attack", got.get(0).tags[1]);
		assertEquals(5, got.get(1).values[1]);
		assertEquals(got.get(0).actor, got.get(1).actor);
	}

	@Test
	public void aNewGameInTheSameSlotEndsTheOldRunOnlyWhenItSaves() throws Exception {
		RecorderTestSupport.Session s = new RecorderTestSupport.Session();
		RecorderTestSupport.newRun(s, 313L);
		String first = ApdRecorder.currentRunId();
		RecorderTestSupport.enterLevel(1);
		Dungeon.saveAll();
		RecorderTestSupport.newRun(s, 314L);
		//not saved yet: the old run is still resumable
		assertEquals(0, facts(RunLogReaderPeek.read(s.log(first)), "run.endReason").size());
		RecorderTestSupport.enterLevel(1);
		Dungeon.saveAll();
		List<FactEvents.Observation> got = facts(s.read(first), "run.endReason");
		assertEquals(1, got.size());
		assertEquals("replaced by a new game", got.get(0).tags[0]);
	}

	@Test
	public void aRunWhoseSaveIsGoneIsEndedAndSaysSo() throws Exception {
		RecorderTestSupport.Session s = new RecorderTestSupport.Session();
		RecorderTestSupport.newRun(s, 315L);
		String first = ApdRecorder.currentRunId();
		RecorderTestSupport.enterLevel(1);
		Dungeon.saveAll();
		s.restartApp();
		RecorderTestSupport.saveFile(s.slot).delete();
		com.shatteredpixel.shatteredpixeldungeon.GamesInProgress.delete(s.slot);
		RecorderTestSupport.newRun(s, 316L);
		List<FactEvents.Observation> got = facts(s.read(first), "run.endReason");
		assertEquals(1, got.size());
		assertEquals("the save went missing", got.get(0).tags[0]);
	}

	@Test
	public void leavingAFloorWritesItsHunger() throws Exception {
		RecorderTestSupport.Session s = ItemTestSupport.startRun(317L);
		String runId = ApdRecorder.currentRunId();
		ApdPlay.onHeroTurn();
		RecorderTestSupport.enterLevel(2);
		List<FactEvents.Observation> got = facts(s.read(runId), "explore.floorHunger");
		assertEquals(1, got.size());
		assertEquals(1, got.get(0).values[3]);   //floor 1
	}

	static final class RunLogReaderPeek {
		static ReadResult read( java.io.File f ) throws Exception {
			ApdRecorder.flushForReading();
			return com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunLogReader.read(f);
		}
	}
}
