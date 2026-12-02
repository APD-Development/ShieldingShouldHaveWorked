package com.shatteredpixel.shatteredpixeldungeon.apd.community;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.shatteredpixel.shatteredpixeldungeon.apd.ApdFeatures;
import com.shatteredpixel.shatteredpixeldungeon.apd.age.CommunityAgeGate;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.sun.net.httpserver.HttpServer;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

//Chris, Nov 29: "Submit to leaderboard" sends nothing until the player confirms on a screen that shows what will be sent; the
//Leaderboards only exist with the leaderboards switch on.
public class LeaderboardControllerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private HttpServer server;
	private final Map<String, String[]> replies = new HashMap<>();
	private final List<String> requests = new ArrayList<>();
	private final List<CommunityController.Screen> screens = new ArrayList<>();
	private final java.util.ArrayDeque<String> answers = new java.util.ArrayDeque<>();
	private int heroPicks;
	private final CommunityController.Ui ui = new CommunityController.Ui(){
		public void show(CommunityController.Screen s){ screens.add(s); }
		public void ask(String title, String body, String initial, int max, boolean multi, Consumer<String> answer){ answer.accept(answers.poll()); }
		public void busy(String m){}
		public void leave(){}
		public void planned(){}
		public void playReview(ReviewClaim c){}
		public void pickHero(){ heroPicks++; }
	};
	private static final class Store implements CommunityController.Storage {
		String token = "tok", age = "pass";
		public String token(){ return token; }
		public void token(String t){ token = t; }
		public String get(){ return age; }
		public void put(String v){ age = v; }
	}

	@Before public void start() throws Exception {
		CommunityController.CACHE.clear();
		CommunityController.pendingLeaderboard = null;
		CommunityAgeGate.play = null;
		CommunityController.google = null;
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", ex -> {
			String key = ex.getRequestMethod() + " " + ex.getRequestURI().getPath();
			requests.add(key + " " + new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			String[] r = replies.getOrDefault(key, new String[]{"404", "{\"error\":\"no_route\"}"});
			byte[] out = r[1].getBytes(StandardCharsets.UTF_8);
			ex.sendResponseHeaders(Integer.parseInt(r[0]), out.length);
			try (OutputStream o = ex.getResponseBody()) { o.write(out); }
		});
		server.start();
		reply("GET /v1/me", 200, "{\"id\":\"aa01\",\"displayName\":\"Chris\",\"emailVerified\":true,\"ageOk\":true,\"admin\":false}");
		reply("GET /v1/season", 200, "{\"season\":null}");
	}

	@After public void stop(){
		WeeklySeedSetup.prefs = null;
		server.stop(0);
		ApdFeatures.resetForTest();
		CommunityController.pendingLeaderboard = null;
	}

	private CommunityController controller(){
		CommunityApi api = new CommunityApi("http://127.0.0.1:" + server.getAddress().getPort(), 3000);
		return new CommunityController(api, ui, (call, then) -> then.accept(call.get()), new Store(), new int[]{11, 2026});
	}

	private void reply(String route, int status, String json){ replies.put(route, new String[]{String.valueOf(status), json}); }
	private CommunityController.Screen last(){ return screens.get(screens.size() - 1); }
	private void tap(String labelStart){
		for (CommunityController.Row r : last().items()) if (r.label.startsWith(labelStart)){ r.action.run(); return; }
		fail("no row '" + labelStart + "' on " + last().title);
	}
	private static boolean has(CommunityController.Screen s, String text){
		for (CommunityController.Row r : s.rows) if (r.label.contains(text) || (r.detail != null && r.detail.contains(text))) return true;
		return s.message != null && s.message.contains(text);
	}
	private int posts(){ int n = 0; for (String q : requests) if (q.startsWith("POST /v1/runs ")) n++; return n; }

	private LeaderboardRun run(){
		File f = LeaderboardRunTest.write(new File(tmp.getRoot(), "run.apdlog"), LifecycleEvents.OUTCOME_DIED, LeaderboardRunTest.RULES, true);
		return LeaderboardRun.fromLog(f).run;
	}

	@Test public void theLeaderboardsAreThereInTheNormalBuild(){
		ApdFeatures.resetForTest();
		controller().start();
		assertTrue("Chris, Nov 30: on for the launch", has(last(), "Leaderboards"));
		ApdFeatures.parse("leaderboards\n");
		controller().start();
		assertTrue(has(last(), "Leaderboards"));
	}

	@Test public void nothingIsSentUntilThePlayerConfirmsWhatIsShown(){
		ApdFeatures.parse("leaderboards\n");
		CommunityController.pendingLeaderboard = run();
		controller().start();
		CommunityController.Screen s = last();
		assertEquals("Submit to leaderboard", s.title);
		assertTrue(has(s, "Class: Duelist"));
		assertTrue(has(s, "Score: 1234"));
		assertTrue(has(s, "Rules: difficulty 3, 2 challenges, enemy damage 125%"));
		assertTrue(has(s, "the run's log"));
		assertTrue(has(s, "go on the leaderboards. I also use them to see how the game is played so I can improve it"));
		assertEquals(0, posts());
		tap("Don't send");
		assertEquals(0, posts());

		CommunityController.pendingLeaderboard = run();
		reply("POST /v1/runs", 201, "{\"id\":\"r1\",\"status\":\"ranked\",\"reasons\":[],\"rank\":1}");
		controller().start();
		tap("Submit");
		assertEquals(1, posts());
		String sent = null;
		for (String q : requests) if (q.startsWith("POST /v1/runs ")) sent = q;
		assertTrue(sent.contains("\"log\":\"") && sent.contains("\"seed\":\"5118448767497\"") && sent.contains("\"heroClass\":\"DUELIST\""));
		assertEquals("Ranked #1 this week.", last().message);
	}

	@Test public void aHeldRunSaysWhyAndIsNotCalledRanked(){
		ApdFeatures.parse("leaderboards\n");
		CommunityController.pendingLeaderboard = run();
		reply("POST /v1/runs", 201, "{\"id\":\"r1\",\"status\":\"under_review\",\"reasons\":[\"the score does not match the log\"],\"rank\":null}");
		controller().start();
		tap("Submit");
		assertEquals("Your run is under review. It isn't ranked until it's checked.", last().message);
		assertTrue(has(last(), "The score does not match the log."));
	}

	@Test public void theBoardShowsEachRunsRulesNextToItsScore(){
		ApdFeatures.parse("leaderboards\n");
		reply("GET /v1/leaderboard", 200, "{\"period\":{\"name\":\"week\"},\"runs\":[{\"rank\":1,\"displayName\":\"Ana\",\"heroClass\":\"DUELIST\",\"depth\":3,"
				+ "\"outcome\":\"died\",\"score\":1234,\"adjustedScore\":1234,\"ruleset\":{\"challenges\":3,\"difficulty\":3,\"sliders\":{\"ENEMY_DAMAGE\":125,\"UPGRADE_SCROLLS\":15}}}]}");
		controller().start();
		tap("Leaderboards");
		tap("This week");
		assertTrue(has(last(), "#1 Ana, 1234"));
		assertTrue(has(last(), "Duelist, died on floor 3, score 1234. difficulty 3, 2 challenges, enemy damage 125%"));
		boolean asked = false;
		for (String q : requests) if (q.startsWith("GET /v1/leaderboard")) asked = true;
		assertTrue(asked);
	}

	private static final String WIN_RUN = "{\"id\":\"ab12\",\"heroClass\":\"DUELIST\",\"depth\":3,\"outcome\":\"died\",\"score\":1234,\"adjustedScore\":1234,"
			+ "\"ruleset\":{\"challenges\":3,\"difficulty\":3,\"sliders\":{\"ENEMY_DAMAGE\":125}}}";
	// Monday November 23, 2026 00:00 UTC
	private static final long WEEK = 1795392000000L;

	private String body(String start){ for (String q : requests) if (q.startsWith(start)) return q; return null; }

	@Test public void winnersShowTheRunAndPrizeAndOnlyTheWinnerSeesTheirCode(){
		ApdFeatures.parse("leaderboards\n");
		reply("GET /v1/winners", 200, "{\"winners\":[{\"id\":\"w1\",\"board\":\"week\",\"periodStart\":" + WEEK + ",\"prize\":\"$20\",\"claimed\":false,"
				+ "\"displayName\":\"Ana\",\"run\":" + WIN_RUN + "}]}");
		controller().start();
		tap("Leaderboards");
		tap("Winners");
		assertTrue(has(last(), "Week of November 23, 2026: Ana (not claimed yet)"));
		assertTrue(has(last(), "$20. Duelist, died on floor 3, score 1234. difficulty 3, 2 challenges, enemy damage 125%"));
		assertFalse(has(last(), "APD-"));

		reply("GET /v1/winners/mine", 200, "{\"winners\":[{\"id\":\"w1\",\"board\":\"week\",\"periodStart\":" + WEEK + ",\"prize\":\"$20\",\"claimed\":false,"
				+ "\"displayName\":\"Ana\",\"claimCode\":\"APD-1A2B3-C4D5E\",\"run\":" + WIN_RUN + "},"
				+ "{\"id\":\"w0\",\"board\":\"month\",\"periodStart\":1793491200000,\"prize\":\"$50\",\"claimed\":true,\"displayName\":\"Ana\",\"run\":" + WIN_RUN + "}]}");
		tap("Back");
		tap("My prizes");
		assertTrue(has(last(), "Week of November 23, 2026: $20"));
		assertTrue(has(last(), "Claim code: APD-1A2B3-C4D5E"));
		assertTrue(has(last(), "November 2026: $50"));
		assertTrue(has(last(), "Claimed."));
		assertTrue(has(last(), CommunityController.CLAIM_NOTE));
	}

	@Test public void aModeratorNamesLastWeeksWinnerFromTheClosedBoard(){
		ApdFeatures.parse("leaderboards\n");
		reply("GET /v1/me", 200, "{\"id\":\"aa01\",\"displayName\":\"Chris\",\"emailVerified\":true,\"ageOk\":true,\"admin\":true}");
		reply("GET /v1/admin/reports", 200, "{\"reports\":[]}");
		reply("GET /v1/leaderboard", 200, "{\"period\":{\"name\":\"week\",\"startsAt\":" + WEEK + "},\"runs\":[{\"rank\":1,\"displayName\":\"Ana\",\"id\":\"ab12\","
				+ "\"heroClass\":\"DUELIST\",\"depth\":3,\"outcome\":\"died\",\"score\":1234,\"adjustedScore\":1234,\"ruleset\":{\"challenges\":3,\"difficulty\":3,\"sliders\":{}}}]}");
		reply("POST /v1/admin/winners", 201, "{\"id\":\"w1\",\"status\":\"announced\"}");
		controller().start();
		tap("Moderation");
		tap("Leaderboard winners");
		tap("Name last week's winner");
		String asked = null;
		for (String q : requests) if (q.startsWith("GET /v1/leaderboard")) asked = q;
		assertTrue("asks for the closed board", asked != null);
		answers.add("$20");
		tap("#1 Ana");
		String sent = body("POST /v1/admin/winners ");
		assertTrue(sent, sent.contains("\"runId\":\"ab12\"") && sent.contains("\"board\":\"week\"") && sent.contains("\"periodStart\":" + WEEK)
				&& sent.contains("\"prize\":\"$20\""));
		assertTrue(has(last(), "Ana is now the winner"));
	}

	@Test public void aModeratorChecksTheCodeAWinnerPosted(){
		ApdFeatures.parse("leaderboards\n");
		reply("GET /v1/me", 200, "{\"id\":\"aa01\",\"displayName\":\"Chris\",\"emailVerified\":true,\"ageOk\":true,\"admin\":true}");
		reply("GET /v1/admin/reports", 200, "{\"reports\":[]}");
		reply("GET /v1/winners", 200, "{\"winners\":[{\"id\":\"c0ffee\",\"board\":\"bounty\",\"periodStart\":null,\"prize\":\"$100\",\"claimed\":false,"
				+ "\"displayName\":\"Ana\",\"run\":" + WIN_RUN + "}]}");
		reply("POST /v1/admin/winners/c0ffee/claim", 200, "{\"id\":\"c0ffee\",\"match\":false,\"status\":\"announced\"}");
		controller().start();
		tap("Moderation");
		tap("Leaderboard winners");
		tap("Check a claim code");
		tap("Hardest bounty: Ana");
		answers.add("APD-00000-00000");
		tap("Type the code");
		assertTrue(has(last(), "That code doesn't match. Nothing changed."));
		reply("POST /v1/admin/winners/c0ffee/claim", 200, "{\"id\":\"c0ffee\",\"match\":true,\"status\":\"claimed\"}");
		tap("OK");
		tap("Hardest bounty: Ana");
		answers.add(" apd-1a2b3-c4d5e ");
		tap("Type the code");
		assertTrue(body("POST /v1/admin/winners/c0ffee/claim ").contains("APD-00000-00000"));
		String lastClaim = null;
		for (String q : requests) if (q.startsWith("POST /v1/admin/winners/c0ffee/claim ")) lastClaim = q;
		assertTrue(lastClaim, lastClaim.contains("\"code\":\"apd-1a2b3-c4d5e\""));
		assertTrue(has(last(), "The code matches. Ana's prize now shows as claimed."));
	}

	@Test public void theBountyIsAWinOnAllHardestWithAllNineChallenges(){
		com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules h = com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomRulePresets.apply(
				com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomRulePresets.Preset.HARDEST);
		StringBuilder sl = new StringBuilder("{");
		for (com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider x : com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.values()){
			if (sl.length() > 1) sl.append(',');
			sl.append('"').append(x.name()).append("\":").append(h.get(x));
		}
		sl.append('}');
		String hardest = sl.toString();
		com.badlogic.gdx.utils.JsonReader j = new com.badlogic.gdx.utils.JsonReader();
		assertTrue(CommunityController.bountyRun(j.parse("{\"outcome\":\"won\",\"ruleset\":{\"challenges\":511,\"sliders\":" + hardest + "}}")));
		assertFalse("died", CommunityController.bountyRun(j.parse("{\"outcome\":\"died\",\"ruleset\":{\"challenges\":511,\"sliders\":" + hardest + "}}")));
		assertFalse("8 challenges", CommunityController.bountyRun(j.parse("{\"outcome\":\"won\",\"ruleset\":{\"challenges\":255,\"sliders\":" + hardest + "}}")));
		String oneOff = hardest.replace("\"FOOD\":" + h.get(com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.FOOD), "\"FOOD\":100");
		assertFalse("a slider off hardest", CommunityController.bountyRun(j.parse("{\"outcome\":\"won\",\"ruleset\":{\"challenges\":511,\"sliders\":" + oneOff + "}}")));
	}

	@Test public void winLabelsNameTheBoardAndPeriodInUtc(){
		com.badlogic.gdx.utils.JsonReader j = new com.badlogic.gdx.utils.JsonReader();
		assertEquals("Week of November 23, 2026", CommunityController.winLabel(j.parse("{\"board\":\"week\",\"periodStart\":" + WEEK + "}")));
		assertEquals("Weekly seed, week of November 23, 2026", CommunityController.winLabel(j.parse("{\"board\":\"weekly-seed\",\"periodStart\":" + WEEK + "}")));
		assertEquals("November 2026", CommunityController.winLabel(j.parse("{\"board\":\"month\",\"periodStart\":1793491200000}")));
		assertEquals("2026", CommunityController.winLabel(j.parse("{\"board\":\"year\",\"periodStart\":1767225600000}")));
		assertEquals("Hardest bounty", CommunityController.winLabel(j.parse("{\"board\":\"bounty\",\"periodStart\":null}")));
	}

	@Test public void playThisWeeksSeedSetsTheRulesOnlyAfterConfirmingAndCanPutThemBack(){
		ApdFeatures.parse("leaderboards\n");
		WeeklySeedSetupTest.MapPrefs p = new WeeklySeedSetupTest.MapPrefs();
		p.seed = "mine";
		WeeklySeedSetup.prefs = p;
		reply("GET /v1/leaderboard", 200, "{\"period\":{\"name\":\"week\"},\"weeklySeed\":{\"seed\":\"5118448767497\",\"ruleset\":{\"challenges\":3,"
				+ "\"difficulty\":4,\"exotic\":0,\"sliders\":" + WeeklySeedSetupTest.sliders(125) + "}},\"runs\":[]}");
		controller().start();
		tap("Leaderboards");
		tap("This week's seed");
		tap("Play this week's seed");
		assertEquals("Play this week's seed", last().title);
		assertTrue(last().message.contains("seed " + com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed.convertToCode(5118448767497L)));
		assertEquals("mine", p.seed);
		assertEquals(0, heroPicks);
		tap("Cancel");
		assertEquals("mine", p.seed);
		tap("Play this week's seed");
		tap("Set it up");
		assertEquals(1, heroPicks);
		assertEquals(3, p.challenges);
		assertEquals(4, p.difficulty);
		assertTrue(p.seed.contains("-"));

		controller().start();
		tap("Leaderboards");
		tap("This week's seed");
		tap("Put my usual settings back");
		assertEquals("mine", p.seed);
		assertEquals(0, p.challenges);
	}

	@Test public void noPlayButtonWhenThereIsNoWeeklySeed(){
		ApdFeatures.parse("leaderboards\n");
		WeeklySeedSetup.prefs = new WeeklySeedSetupTest.MapPrefs();
		reply("GET /v1/leaderboard", 200, "{\"period\":{\"name\":\"week\"},\"weeklySeed\":null,\"runs\":[]}");
		controller().start();
		tap("Leaderboards");
		tap("This week's seed");
		assertTrue(has(last(), "There's no seed for this week yet."));
		assertFalse(has(last(), "Play this week's seed"));
	}
}
