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
	private final CommunityController.Ui ui = new CommunityController.Ui(){
		public void show(CommunityController.Screen s){ screens.add(s); }
		public void ask(String title, String body, String initial, int max, boolean multi, Consumer<String> answer){ answer.accept(null); }
		public void busy(String m){}
		public void leave(){}
		public void planned(){}
		public void playReview(ReviewClaim c){}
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

	@Test public void theLeaderboardsAreOnlyThereWithTheSwitchOn(){
		ApdFeatures.resetForTest();
		controller().start();
		assertFalse(has(last(), "Leaderboards"));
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
		assertTrue(has(s, "used for leaderboards and to analyze how the game is played so we can improve it"));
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
}
