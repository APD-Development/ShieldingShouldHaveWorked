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
		return write(f, outcome, customRules, seal, null);
	}

	static final String PHONE = "Nubia NX809J";

	//device != null adds the "Build and device" fact the newer recorder writes once per session
	static File write( File f, int outcome, String customRules, boolean seal, String device ){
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
		if (device != null){
			com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents.emit(w, com.shatteredpixel.shatteredpixeldungeon.apd.stats.EventTypes.FACT, clock,
					new com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents.Observation("run.info", "", "", clock, new long[]{1, 0, -1},
							new String[]{"4.0.9-apd", "955", "abc1234", device}));
		}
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
	public void theServerDeviceFixtureIsWhatTheGameWritesToday() throws Exception {
		File fresh = write(new File(tmp.getRoot(), "lbd.apdlog"), LifecycleEvents.OUTCOME_DIED, RULES, true, PHONE);
		File fixture = new File("../../../../server/community/test/fixtures/leaderboard-run-device.apdlog");
		File sentFixture = new File("../../../../server/community/test/fixtures/leaderboard-run-device-sent.apdlog");
		byte[] sent = gunzip(LeaderboardRun.fromLog(fresh).run.gzLog);
		if (System.getenv("APD_WRITE_LB_FIXTURE") != null){
			Files.copy(fresh.toPath(), fixture.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			Files.write(sentFixture.toPath(), sent);
		}
		assertTrue("missing " + fixture.getAbsolutePath(), fixture.isFile());
		assertArrayEquals(Files.readAllBytes(fresh.toPath()), Files.readAllBytes(fixture.toPath()));
		assertArrayEquals(sent, Files.readAllBytes(sentFixture.toPath()));
	}

	@Test
	public void thePhoneModelNeverGoesUp() throws Exception {
		File log = write(new File(tmp.getRoot(), "d.apdlog"), LifecycleEvents.OUTCOME_DIED, RULES, true, PHONE);
		byte[] original = Files.readAllBytes(log.toPath());
		assertTrue("the fixture really has the phone model", contains(original, PHONE.getBytes("UTF-8")));
		LeaderboardRun.Result r = LeaderboardRun.fromLog(log);
		assertNull(r.refusal, r.refusal);
		byte[] sent = gunzip(r.run.gzLog);
		assertFalse("the phone model is not in what is sent", contains(sent, PHONE.getBytes("UTF-8")));
		assertFalse("nor in the request body", r.run.json().contains(PHONE));
		assertArrayEquals("the log on the phone is untouched", original, Files.readAllBytes(log.toPath()));
		assertEquals(sent.length, r.run.logBytes);

		//the sent copy is still a complete, readable log with every event, and only the device tag differs
		File copy = new File(tmp.getRoot(), "sent.apdlog");
		Files.write(copy.toPath(), sent);
		com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult a = com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunLogReader.read(log);
		com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult b = com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunLogReader.read(copy);
		assertEquals(com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadStatus.SEALED, b.status);
		assertTrue(b.sealed);
		assertEquals(a.events.size(), b.events.size());
		int facts = 0;
		for (int i = 0; i < a.events.size(); i++){
			assertEquals(a.events.get(i).type, b.events.get(i).type);
			assertEquals(a.events.get(i).clock, b.events.get(i).clock);
			if (a.events.get(i).type != com.shatteredpixel.shatteredpixeldungeon.apd.stats.EventTypes.FACT) continue;
			facts++;
			com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents.Observation before =
					com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents.decode(a.events.get(i), a).get(0);
			com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents.Observation after =
					com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents.decode(b.events.get(i), b).get(0);
			assertEquals(PHONE, before.tags[3]);
			assertEquals("", after.tags[3]);
			assertEquals(java.util.Arrays.asList(before.tags).subList(0, 3), java.util.Arrays.asList(after.tags).subList(0, 3));
			assertArrayEquals(before.values, after.values);
		}
		assertEquals(1, facts);
	}

	@Test
	public void aLogWithoutThePhoneModelGoesUpUnchanged() throws Exception {
		File log = write(new File(tmp.getRoot(), "e.apdlog"), LifecycleEvents.OUTCOME_DIED, RULES, true);
		byte[] raw = Files.readAllBytes(log.toPath());
		assertArrayEquals(raw, SubmittedLog.forLeaderboard(raw));
		byte[] junk = {1, 2, 3};
		assertArrayEquals(junk, SubmittedLog.forLeaderboard(junk));
	}

	private static boolean contains( byte[] hay, byte[] needle ){
		outer:
		for (int i = 0; i + needle.length <= hay.length; i++){
			for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
			return true;
		}
		return false;
	}

	private static byte[] gunzip( byte[] gz ) throws java.io.IOException {
		ByteArrayOutputStream back = new ByteArrayOutputStream();
		try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(gz))){
			byte[] b = new byte[8192];
			int n;
			while ((n = in.read(b)) > 0) back.write(b, 0, n);
		}
		return back.toByteArray();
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
