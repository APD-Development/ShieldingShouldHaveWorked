package com.shatteredpixel.shatteredpixeldungeon.apd.community;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunLogWriter;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.TelemetryVersion;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.zip.GZIPInputStream;

//Chris, Nov 29: a finished run is submitted to the leaderboards with its log, seed, rules, score, class, depth, outcome and app
//version, all read from its own sealed log, and nothing that names the player or the device.
public class LeaderboardRunTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	//The run the server's tests check against (server/community/test/fixtures/leaderboard-run.apdlog), written by the game's own
	//writer. If the log format ever changes, this test fails until the fixture is written again with APD_WRITE_LB_FIXTURE=1.
	static final String RUN_ID = "lbfixture0001";
	static final long SEED = 5118448767497L;
	static final String RULES = "1,100,125,100,100,100,100,100,100,100,100,100,100,100,100,100,100,100,15";

	static File write( File f, int outcome, String customRules, boolean seal ){
		RunLogWriter w = RunLogWriter.create(f, new TelemetryVersion(1, 16), RUN_ID, "4.0.9-apd-test", 1_795_000_000_000L);
		long clock = 0;
		LifecycleEvents.RunStart s = new LifecycleEvents.RunStart();
		s.runId = RUN_ID; s.segment = 0; s.apdVersionCode = 955; s.apdVersionName = "4.0.9-apd"; s.baseGame = "4.0.8";
		s.seed = SEED; s.seedType = LifecycleEvents.SEED_RANDOM; s.challenges = 3; s.heroClass = "DUELIST"; s.rulesetId = "r1-test";
		s.rulesetText = "test"; s.exoticChance = 0; s.platform = "android"; s.realTimeMillis = 1_795_000_000_000L; s.difficulty = 3;
		s.difficultyBalance = 1; s.customRules = customRules;
		LifecycleEvents.emitRunStart(w, clock, false, s);
		LifecycleEvents.SessionStart ss = new LifecycleEvents.SessionStart();
		ss.apdVersionCode = 955; ss.apdVersionName = "4.0.9-apd"; ss.platform = "android"; ss.realTimeMillis = 1_795_000_000_000L;
		LifecycleEvents.emitSessionStart(w, clock, ss);
		for (int d = 1; d <= 3; d++){
			clock += 100;
			LifecycleEvents.LevelEnter l = new LifecycleEvents.LevelEnter();
			l.depth = d;
			l.entryMode = d == 1 ? "NONE" : "DESCEND";
			LifecycleEvents.emitLevelEnter(w, clock, l);
		}
		clock += 57;
		LifecycleEvents.RunEnd e = new LifecycleEvents.RunEnd();
		e.outcome = outcome; e.cause = "Rat"; e.depth = 3; e.deepest = 3; e.heroLevel = 4; e.score = 1234; e.turns = clock;
		LifecycleEvents.emitRunEnd(w, clock, e);
		w.close(seal, 10_000);
		return f;
	}

	@Test
	public void theServerFixtureIsWhatTheGameWritesToday() throws Exception {
		File fresh = write(new File(tmp.getRoot(), "lb.apdlog"), LifecycleEvents.OUTCOME_DIED, RULES, true);
		File fixture = new File("../../../../server/community/test/fixtures/leaderboard-run.apdlog");
		if (System.getenv("APD_WRITE_LB_FIXTURE") != null){
			fixture.getParentFile().mkdirs();
			Files.copy(fresh.toPath(), fixture.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}
		assertTrue("missing " + fixture.getAbsolutePath(), fixture.isFile());
		assertArrayEquals(Files.readAllBytes(fresh.toPath()), Files.readAllBytes(fixture.toPath()));
	}

	@Test
	public void everythingSubmittedComesFromTheRunsOwnLog() throws Exception {
		File log = write(new File(tmp.getRoot(), "a.apdlog"), LifecycleEvents.OUTCOME_DIED, RULES, true);
		LeaderboardRun.Result r = LeaderboardRun.fromLog(log);
		assertNull(r.refusal, r.refusal);
		LeaderboardRun run = r.run;
		assertEquals(RUN_ID, run.runId);
		assertEquals(Long.toString(SEED), run.seed);
		assertEquals("DUELIST", run.heroClass);
		assertEquals("died", run.outcome);
		assertEquals(3, run.depth);
		assertEquals(1234, run.score);
		assertEquals("4.0.9-apd", run.appVersion);
		assertEquals(3, run.challenges);
		assertEquals(3, run.difficulty);
		assertEquals(1, run.balance);
		assertEquals("r1-test", run.rulesetId);
		assertEquals(18, run.sliders.size());
		assertEquals(125, (int) run.sliders.get("ENEMY_DAMAGE"));
		assertEquals(15, (int) run.sliders.get("UPGRADE_SCROLLS"));
		//the log goes up byte for byte
		ByteArrayOutputStream back = new ByteArrayOutputStream();
		try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(run.gzLog))){
			byte[] b = new byte[8192];
			int n;
			while ((n = in.read(b)) > 0) back.write(b, 0, n);
		}
		assertArrayEquals(Files.readAllBytes(log.toPath()), back.toByteArray());
		assertEquals("difficulty 3, 2 challenges, enemy damage 125%", run.rulesText());
	}

	@Test
	public void theUploadNamesNoPlayerAndNoDevice() throws Exception {
		LeaderboardRun run = LeaderboardRun.fromLog(write(new File(tmp.getRoot(), "b.apdlog"), LifecycleEvents.OUTCOME_WON, RULES, true)).run;
		com.badlogic.gdx.utils.JsonValue v = new com.badlogic.gdx.utils.JsonReader().parse(run.json());
		//exactly these fields and nothing else: no name, email, account or device field anywhere
		assertEquals(java.util.Arrays.asList("runId", "seed", "heroClass", "score", "depth", "outcome", "appVersion", "ruleset", "log"), names(v));
		assertEquals(java.util.Arrays.asList("challenges", "difficulty", "balance", "exotic", "rulesetId", "sliders"), names(v.get("ruleset")));
		java.util.List<String> sliders = new java.util.ArrayList<>();
		for (com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider s : com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.values()) sliders.add(s.name());
		assertEquals(sliders, names(v.get("ruleset").get("sliders")));
		assertEquals("won", v.getString("outcome"));
		assertEquals(Long.toString(SEED), v.getString("seed"));
	}

	private static java.util.List<String> names( com.badlogic.gdx.utils.JsonValue v ){
		java.util.List<String> out = new java.util.ArrayList<>();
		for (com.badlogic.gdx.utils.JsonValue c = v.child; c != null; c = c.next) out.add(c.name);
		return out;
	}

	@Test
	public void unfinishedQuitAndUnrecordedRunsAreNotOffered() throws Exception {
		assertNotNull(LeaderboardRun.fromLog(write(new File(tmp.getRoot(), "c.apdlog"), LifecycleEvents.OUTCOME_DIED, RULES, false)).refusal);
		assertNotNull(LeaderboardRun.fromLog(write(new File(tmp.getRoot(), "d.apdlog"), LifecycleEvents.OUTCOME_ABANDONED, RULES, true)).refusal);
		assertNotNull(LeaderboardRun.fromLog(write(new File(tmp.getRoot(), "e.apdlog"), LifecycleEvents.OUTCOME_DIED, "", true)).refusal);
		assertNotNull(LeaderboardRun.fromLog(new File(tmp.getRoot(), "missing.apdlog")).refusal);
	}
}
