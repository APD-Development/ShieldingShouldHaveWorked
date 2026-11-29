package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.apd.recorder.ApdRecorder;
import com.shatteredpixel.shatteredpixeldungeon.apd.recorder.RecorderStatus;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.scenes.AmuletScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.ActionIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.watabou.noosa.Game;
import com.watabou.noosa.Scene;
import com.watabou.utils.FileUtils;
import com.watabou.utils.GameSettings;
import com.watabou.utils.Random;
import com.watabou.utils.Signal;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//The simulator's driver: runs once per frame on the render thread, plays the bot's turns, watches for bugs and files reports.
public final class SimRuntime {

	public static final HeroClass[] CLASSES = HeroClass.values();
	public static final String[] SPEED_LABELS = {"1x", "2x", "4x", "max"};
	//game frames per drawn frame for 1x, 2x, 4x and max (the game's own playback speed stays at normal)
	private static final int[] SPEED_STEPS = {1, 2, 4, 400};
	//the bot's thinking pause in game time, the same at every speed so runs replay exactly
	private static final float BOT_THINK = 0.20f;

	private static SimRuntime instance;

	//the game's log window replaces every listener when it is created, so this is re-added every frame
	private static final Signal.Listener<String> LOG_LISTENER = new Signal.Listener<String>(){
		@Override public boolean onSignal(String text){
			if (instance != null) instance.gameMessage(text);
			return false;
		}
	};

	//Which app this is: "headless" (APD Sim Headless), "visual" (APD Sim Visual). Both are built from this same code;
	//the launcher sets it before the game starts. The mode is fixed by the app.
	public static String app = "visual";
	public static boolean headlessApp(){ return "headless".equals(app); }
	public static String appTitle(){ return headlessApp() ? "APD Sim Headless" : "APD Sim Visual"; }

	//a run handed over from the Headless app (or the Developer build): {class, seed, bot seed, profile text}
	public static volatile String[] handedOver;
	public static void handOver(String heroClass, long seed, long botSeed, String profileText){
		handedOver = new String[]{heroClass, String.valueOf(seed), String.valueOf(botSeed), profileText == null ? "" : profileText};
	}

	//desktop test runs only (set by the desktop launcher)
	public static boolean autostart;
	public static int exitAfterRuns;
	public static int forcedSpeed = -1;
	//Keep playing when the app is off the screen or the screen is off (phone). On by default in the Headless app.
	public boolean runInBackground = headlessApp();
	public void setRunInBackground(boolean on){ runInBackground = on; GameSettings.put("apdsim_background", on); }
	public static String forcedAggression, forcedIntelligence;
	//desktop testing: habit settings as "key=value,key=value" (see BotSettings)
	public static String forcedSettings;
	//desktop testing: one class for every run
	public static String forcedClass;
	//desktop testing: a preset by name, with _ for spaces (see BotSettings.PRESETS)
	public static String forcedPreset;
	public static int forcedCheckpoint;
	//desktop: boss test (see SimProfile.bossTest), and only checkpoints whose name contains this text
	public static boolean forcedBossTest;
	//desktop: play by the older fixed rules, to measure the fight judge against them
	public static boolean forcedNoJudge;
	//The corner trick and doorway ambush are OFF unless asked for. Measured on 60 seeds, Average: 5.60, 5.57, 5.55
	//average deepest floor without them, 5.45, 5.40, 5.32, 5.18 with them. They fix the odd snake death and cost more
	//elsewhere; kept in the code to be reworked, not used.
	public static boolean cornerTrick;
	public static String checkpointNameHas;
	private int startedDepth;
	public static int forcedVerify = -1;
	public static long forcedSeedBase;
	public static boolean forcedHeadless;
	private int finishedRuns;

	public static SimRuntime get(){ return instance; }

	//the REAL game's history, read only (seeds of real runs, Try my death, play like the owner); set by the launcher
	private static HistorySource history;
	public static void history(HistorySource h){ history = h; }
	public static HistorySource history(){ return history; }
	public static void realHistoryRoot(final java.io.File root){
		history = new HistorySource(){
			@Override public String status(){
				java.io.File[] f = new java.io.File(root, "runs").listFiles();
				return f == null ? "APD's save folder not found (" + root + ")" : "APD's save folder (read only): " + root;
			}
			@Override public java.util.List<java.io.File> runLogs(int max){
				java.util.List<java.io.File> out = new java.util.ArrayList<>();
				java.io.File[] f = new java.io.File(root, "runs").listFiles();
				if (f == null) return out;
				java.util.Arrays.sort(f, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
				for (java.io.File x : f) if (x.isFile() && x.getName().endsWith(".apdlog") && out.size() < max) out.add(x);
				return out;
			}
		};
	}

	//"Send this run to the simulator" from the Developer build (phone)
	public static volatile String[] requested;
	public static void requestedRun(String seed, String heroClass, int difficulty, int challenges, String customRules, boolean tryDeath){
		requested = new String[]{seed, heroClass, String.valueOf(difficulty), String.valueOf(challenges), customRules == null ? "" : customRules, String.valueOf(tryDeath)};
	}

	final SimPlatform platform;
	final ReportStore reports = new ReportStore();
	final TurnLog log = new TurnLog();
	private final List<Object[]> pendingExceptions = new ArrayList<>();

	//settings that outlive the app (the simulator's own settings file, never the game's)
	public boolean playing;
	public boolean paused;
	//Mode 1 headless (no drawing, as fast as possible) or Mode 2 visual (watchable). Same engine and bot either way.
	public boolean headless;
	//Benchmark (Headless app): 10 fixed seeds, always the same, so results compare between builds and bot settings
	public String benchResult = "";
	private int benchLeft, benchDeepSum, benchRuns;
	private long benchStart;
	public void startBenchmark(){
		benchLeft = 10; benchDeepSum = 0; benchRuns = 0; benchStart = System.currentTimeMillis();
		forcedSeedBase = 777;
		paused = false;
		setPlaying(true);
		resetStopClock();
		startRun();
	}
	//the player has the controls (take over / Chauffeur); the bot watches and does nothing
	public boolean driving;
	private boolean chauffeurDone;
	boolean firstWinHit;
	public int speed;

	private SimProfile profile;
	public SimProfile profile(){
		if (profile == null) profile = SimProfile.load(GameSettings.getInt("apdsim_profile_current", 0));
		return profile;
	}
	public void reloadProfile(){ profile = null; }
	SimProfile profileOfRun(){ return runProfile != null ? runProfile : profile(); }
	private SimProfile runProfile;  //the profile the current run was started with (a replay may use a report's copy)
	public String runSettings = "";
	private long stopClockStart;
	private int runsSinceStart;
	public String pauseReason = "";
	private float replayTargetTurn = -1;

	public void resetStopClock(){ stopClockStart = System.currentTimeMillis(); runsSinceStart = 0; firstBugHit = firstWinHit = floorStopHit = false; }

	//the current run
	public int run;
	public HeroClass heroClass;
	public long seed, botSeed;
	public boolean replaying;
	SimBot bot;
	private boolean runActive;
	private long runStartMillis;
	private String recorderLogId;
	private int recorderErrors;
	private long recorderDropped;
	public int bugsThisRun, newBugsTotal;
	public String lastRunSummary = "";
	public String status = "";

	//watchers
	private float thinkTimer;
	private float deadTimer;
	private Window lastWindow;
	private int sameWindowActions;
	private long lastFrameNanos;
	private int framesSinceSceneChange;
	private Scene lastScene;
	private long waitingSince;
	private boolean slowTurnReported;
	private float lastProgressTurn;
	private long progressKey = Long.MIN_VALUE;
	private float lastActionTurn = -1;
	private int zeroTimeActions;
	private int depthEntries;
	private int maxDepth;
	private SimHud hud;
	private SimHud loadHud;
	private com.watabou.noosa.Scene loadHudScene;
	private GameScene hudScene;
	private long interlevelSince;
	private final java.util.Set<String> textSeen = new java.util.HashSet<>();
	private int itemCheckCounter;
	private int pendingFrames;
	private int busySamples, idleSamples;
	private boolean runTagsRecorded;
	private int checkpointedDepth;
	private final SaveLoadCheck saveLoad = new SaveLoadCheck();
	private long nextSaveLoadTurn = 300;
	public static int saveLoadEvery = 300; //turns between save/load stress checks (0 = off)
	public String startedFrom = "";

	private SimRuntime(SimPlatform platform){
		this.platform = platform;
	}

	//Called by the simulator's launcher before the game starts. Never called in the real game.
	public static synchronized void install(SimPlatform platform){
		if (instance != null) return;
		instance = new SimRuntime(platform);
		NetworkGuard.install(instance);
		StableTurnOrder.install();
		GLog.update.add(LOG_LISTENER);
		final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
			try { instance.crash(thread, error); } catch (Throwable ignored){}
			if (previous != null) previous.uncaughtException(thread, error);
		});
	}

	void loadSettings(){
		playing = GameSettings.getBoolean("apdsim_playing", false);
		speed = GameSettings.getInt("apdsim_speed", 0, 0, SPEED_LABELS.length - 1);
		headless = headlessApp() || forcedHeadless;
		benchResult = GameSettings.getString("apdsim_bench", "");
		runInBackground = GameSettings.getBoolean("apdsim_background", headlessApp());
		run = GameSettings.getInt("apdsim_run", 0);
		rotation = run; //the class rotation carries on where the run counter is (a restarted copy keeps its order)
		newBugsTotal = GameSettings.getInt("apdsim_bugs", 0);
		lastRunSummary = GameSettings.getString("apdsim_last", "");
		if (autostart){
			playing = true;
			if (forcedSpeed >= 0) speed = forcedSpeed;
			if (forcedAggression != null) profile().aggression = SimProfile.Aggression.valueOf(forcedAggression);
			if (forcedClass != null) profile().heroClass = HeroClass.valueOf(forcedClass).ordinal();
			if (forcedPreset != null) profile().habits.applyPreset(forcedPreset.replace('_', ' '), new java.util.Random(forcedSeedBase));
			if (forcedSettings != null && forcedPreset == null) profile().habits = BotSettings.decode(forcedSettings);
			if (forcedIntelligence != null) profile().intelligence = SimProfile.Intelligence.valueOf(forcedIntelligence);
			if (forcedCheckpoint > 0) profile().checkpointFloor = forcedCheckpoint;
			if (forcedBossTest) profile().bossTest = true;
			if (forcedVerify >= 0) profile().verifyEvery = forcedVerify;
			resetStopClock();
		}
	}

	private boolean settingsLoaded;

	public void setPlaying(boolean p){ playing = p; GameSettings.put("apdsim_playing", p); }
	public void setSpeed(int s){ speed = s; GameSettings.put("apdsim_speed", s); System.out.println("APDSIM_SPEED " + SPEED_LABELS[s]); }
	public void cycleSpeed(){ setSpeed((speed + 1) % SPEED_LABELS.length); }
	public String speedLabel(){ return SPEED_LABELS[speed]; }
	public int reportCount(){ return reports.count(); }
	public ReportStore store(){ return reports; }

	//---- the frame -------------------------------------------------------------------------------------------

	public void frame(){
		try {
			frameInner();
		} catch (Throwable t){
			botProblem("simulator frame", t);
		}
	}

	//When the app is off the screen with background running off, no frames come and the clock keeps going. The checks
	//that time things by the clock ("loading took over 90 seconds", "the game stopped responding") must not count
	//that gap: on the owner's phone a run was reported stuck on the loading screen just because the app had been away.
	private long lastFrameAt;
	private String lastHomeWindow = "";

	private void frameInner(){
		long nowMs = System.currentTimeMillis();
		//(with the screen off the phone also lets frames through only now and then, a second or two apart: every frame
		//counts for one second at most, so "45 seconds without a turn" means 45 seconds of the game actually running)
		if (lastFrameAt != 0 && nowMs - lastFrameAt > 1000){
			long away = nowMs - lastFrameAt - 1000;
			if (interlevelSince != 0) interlevelSince += away;
			if (waitingSince != 0) waitingSince += away;
		}
		lastFrameAt = nowMs;
		try { keepStatusHud(); } catch (Throwable t){ botProblem("status line", t); }
		bagClosedCheck();
		//for the automatic phone test: say when a window opens or closes on the home screen
		try {
			com.watabou.noosa.Scene sc = Game.scene();
			if (sc instanceof SimHomeScene){
				String top = "none";
				java.lang.reflect.Field mf = com.watabou.noosa.Group.class.getDeclaredField("members");
				mf.setAccessible(true);
				for (Object g : new ArrayList<>((java.util.List<?>) mf.get(sc))){
					if (g instanceof com.shatteredpixel.shatteredpixeldungeon.ui.Window) top = g.getClass().getName().replaceAll(".*\\.", "");
				}
				if (!top.equals(lastHomeWindow)){ lastHomeWindow = top; System.out.println("APDSIM_UI homewindow " + top); }
			} else lastHomeWindow = "";
		} catch (Throwable ignored){}
		if (stopRequested){
			stopRequested = false;
			//the notification's Stop ends the run and goes to the home screen, the same as the Home button
			stopToHome();
		}
		if (!settingsLoaded){
			settingsLoaded = true;
			loadSettings();
			//a fresh simulator: no tutorial, quiet by default
			SPDSettings.intro(false);
			if (!GameSettings.contains("apdsim_sound")){
				GameSettings.put("apdsim_sound", false);
				SPDSettings.music(false);
				SPDSettings.soundFx(false);
			}
		}
		long now = System.nanoTime();
		float realDelta = lastFrameNanos == 0 ? 0 : (now - lastFrameNanos) / 1e9f;
		lastFrameNanos = now;

		flushExceptions();
		GLog.update.add(LOG_LISTENER);

		Scene scene = Game.scene();
		String[] hand = handedOver;
		if (hand != null && scene != null && !Game.switchingScene() && !(scene instanceof InterlevelScene)){
			handedOver = null;
			try { replayVisual(hand[0], Long.parseLong(hand[1]), Long.parseLong(hand[2]), hand[3]); return; }
			catch (RuntimeException bad){ botProblem("opening a handed-over run", bad); }
		}
		if (scene != lastScene){ lastScene = scene; framesSinceSceneChange = 0; }
		else framesSinceSceneChange++;
		if (scene == null || Game.switchingScene()) return;

		if (scene instanceof TitleScene || (!(scene instanceof GameScene) && !(scene instanceof InterlevelScene)
				&& !(scene instanceof AmuletScene) && !(scene instanceof SimHomeScene) && isMenuScene(scene))){
			if (runActive && scene.getClass().getSimpleName().equals("RankingsScene")) endRun(lastOutcome == null ? "won" : lastOutcome);
			runActive = false;
			ShatteredPixelDungeon.switchNoFade(SimHomeScene.class);
			return;
		}
		autoPause();
		if (scene instanceof SimHomeScene){
			if (playing && !paused && pauseReason.isEmpty() && !stopReached()) startRun();
			return;
		}
		if (scene instanceof InterlevelScene){
			//an error window on the loading screen (the game could not load or build the floor): report what it says, close it
			Window loadError = SimUi.topWindow();
			if (loadError != null && !paused && framesSinceSceneChange > 10){
				String said = String.join(" | ", SimUi.texts(loadError));
				report(BugReport.Kind.SAVELOAD, "loaderror:" + said.replaceAll("[0-9]+", "#"),
						"The loading screen showed an error instead of the floor: " + said, saveLoad.pending ? "This was the reload of the save/load stress check." : "");
				saveLoad.pending = false;
				endRun("stopped (the game could not load the floor)");
				loadError.onBackPressed();
				return;
			}
			//a region's story is shown with a Continue button: read it (text checks), then continue like a player
			if (!paused && framesSinceSceneChange > 10){
				for (SimUi.Choice c : SimUi.buttons(scene)){
					//(never the simulator's own speed button, which is on this screen too)
					if (c.button instanceof SimHud.HudButton) continue;
					if (c.label != null && !c.label.trim().isEmpty() && (!(c.button instanceof StyledButton) || ((StyledButton) c.button).alpha() > 0.99f)){
						for (String t : SimUi.texts(scene)) checkText(t, "story screen");
						log.turn("story screen: press \"" + c.label + "\"");
						click(c.button);
						break;
					}
				}
			}
			//the speed button stays on the loading screen (see SimHud.speedOnly)
			if (runActive && !headlessApp() && !noGraphicsMode()){
				if (loadHudScene != scene){
					loadHudScene = scene;
					loadHud = new SimHud(this);
					scene.addToFront(loadHud);
					loadHud.layoutFor(scene);
					loadHud.speedOnly();
				} else if (loadHud != null) scene.bringToFront(loadHud);
			}
			if (interlevelSince == 0) interlevelSince = System.currentTimeMillis();
			else if (System.currentTimeMillis() - interlevelSince > 90_000 && runActive){
				report(BugReport.Kind.STUCK, "interlevel", "Loading the next floor never finished (over 90 seconds on the loading screen).", threadDump());
				interlevelSince = System.currentTimeMillis();
			}
			return;
		}
		interlevelSince = 0;
		if (scene instanceof AmuletScene){
			if (paused) return;
			for (SimUi.Choice c : SimUi.buttons(scene)){
				if (c.button instanceof StyledButton && !tried("amulet")){
					log.turn("found the Amulet: choose to leave the dungeon (win)");
					lastOutcome = "won";
					click(c.button);
					return;
				}
			}
			return;
		}
		if (scene instanceof GameScene) inGame((GameScene) scene, realDelta);
	}

	private String lastOutcome;
	private int amuletClicks;
	private boolean tried(String what){ return amuletClicks++ > 5; }

	private static boolean isMenuScene(Scene s){
		String n = s.getClass().getSimpleName();
		return n.equals("RankingsScene") || n.equals("HeroSelectScene") || n.equals("StartScene") || n.equals("WelcomeScene")
				|| n.equals("SurfaceScene");
	}

	private void inGame(GameScene scene, float realDelta){
		if (noGraphicsMode()){
			//the status line and buttons are the standalone ones (see keepStatusHud); no second set on the game screen
			hud = null;
			hudScene = scene;
		} else if (hudScene != scene){
			hudScene = scene;
			hud = new SimHud(this);
			scene.addToFront(hud);
			hud.layoutFor(scene);
			//the map overlays are drawn in the dungeon itself, above the fog and under the game's own buttons
			if (scene instanceof GameScene && !noGraphicsMode()){
				try { GameScene.effectOverFog(new SimOverlay(this)); } catch (Throwable t){ botProblem("map overlay", t); }
			}
		} else if (hud != null){
			scene.bringToFront(hud);
		}
		if (hud != null) hud.refresh();

		//testing an item: the "Start with" setting puts the named items into the pack at the start of every run
		if (runActive && !startItemsGiven && Dungeon.hero != null && scene instanceof GameScene){
			startItemsGiven = true;
			String want = GameSettings.getString("apdsim_startitems", "");
			if (!want.isEmpty() && startedFrom.isEmpty()) giveStartItems(want);
		}
		if (runActive && !runTagsRecorded && com.shatteredpixel.shatteredpixeldungeon.apd.recorder.ApdFacts.isActive()){
			runTagsRecorded = true;
			SimFacts.recordRun(runProfile, replaying, runSettings + (startedFrom.isEmpty() ? "" : ",checkpoint=" + startedFrom), botSeed);
			recorderLogId = ApdRecorder.status().logId;
		}
		Hero h = Dungeon.hero;
		if (h == null || !runActive){
			if (h != null && !runActive && playing){
				//a run left over from before (e.g. after a crash): leave it and start fresh
				startRun();
			}
			return;
		}

		//frame timing (the bot's own work is included; level loading is excluded)
		//(a gap of more than five seconds is the phone holding the app back, not a slow frame, and so is anything
		//while the app plays off the screen: the owner's phone reported frames of 28 and 156 seconds from a pocket)
		if (framesSinceSceneChange > 3 && realDelta > 0.5f && realDelta < 5f && !paused
				&& !"apdsim-background".equals(Thread.currentThread().getName())){
			report(BugReport.Kind.SLOW, "slowframe-d" + (Dungeon.depth / 5),
					String.format(Locale.ROOT, "A frame took %.0f ms (more than 500 ms) on floor %d.", realDelta * 1000, Dungeon.depth), "");
		}

		if (!h.isAlive()){
			Window w = SimUi.topWindow();
			if (w != null && !paused){ answerWindow(w); return; }
			if (deathTurn < 0) deathTurn = Statistics.apdTurn();
			deadTimer += SimGame.FIXED_DT;
			if (deadTimer > 1.5f){
				deadTimer = 0;
				endRun("died: " + deathCause());
				nextRun();
			}
			return;
		}
		deadTimer = 0;
		//Chauffeur: the bot plays to the chosen floor, then the player takes over
		if (runProfile != null && runProfile.chauffeurFloor > 0 && !chauffeurDone && Dungeon.depth >= runProfile.chauffeurFloor){
			chauffeurDone = true;
			driving = true;
			log.turn(where() + " Chauffeur: reached floor " + Dungeon.depth + ", the controls are yours");
			platform.notifyBug(7, "APD Simulator: Chauffeur", "Reached floor " + Dungeon.depth + ". The controls are yours.");
		}
		if (closedItself){
			closedItself = false;
			endRun("ended: the game closed itself (a cursed wand's fake crash does that)");
			nextRun();
			return;
		}
		//boss test: the fight is over once the hero has gone deeper than the floor the checkpoint was saved on
		if (runProfile != null && runProfile.bossTest && !startedFrom.isEmpty() && Dungeon.depth > startedDepth){
			endRun("TEST boss floor " + startedDepth + " cleared");
			nextRun();
			return;
		}
		if (runProfile != null && runProfile.stop == SimProfile.Stop.FLOOR && Dungeon.depth >= runProfile.stopAmount && !floorStopHit){
			floorStopHit = true;
			endRun("reached floor " + Dungeon.depth + " (stop condition)");
			nextRun();
			return;
		}
		//breakpoints (the "Pause when" setting): the run pauses itself the moment the thing happens, once each time
		if (!paused && !driving && !stepping){
			int when = GameSettings.getInt("apdsim_break", 0);
			boolean now = false;
			String what = "";
			if (when == 1){ now = h.HP < h.HT * 0.25f; what = "health under 25%"; }
			else if (when == 2){ now = Dungeon.bossLevel(); what = "a boss floor"; }
			else if (when == 3){ com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger hg = h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger.class); now = hg != null && hg.isStarving(); what = "starving"; }
			else if (when == 4){ now = bugsThisRun > breakBugs; what = "a bug was found"; }
			if (when == 4) breakBugs = bugsThisRun;
			if (now && !breakHeld){ paused = true; breakNote = "PAUSED BY YOUR SETTING: " + what + ". Resume to carry on."; }
			breakHeld = now && when != 4;
			if (!now) breakNote = "";
		}
		//one turn at a time (the Step button while paused): play on until the game clock has moved and the hero is
		//ready again, then pause
		if (stepping && !paused){
			stepFrames++;
			if ((h.ready && Actor.now() > stepFrom) || stepFrames > 900){ stepping = false; paused = true; }
		}
		if (paused || driving) { waitingSince = 0; return; }

		if (!pauseReason.isEmpty()) return;
		PlaybackSpeed.apply(1);

		thinkTimer -= SimGame.FIXED_DT;
		Window w = SimUi.topWindow();
		if (w != null){
			scanWindowText(w);
			if (thinkTimer > 0) return;
			thinkTimer = BOT_THINK;
			answerWindow(w);
			return;
		}
		lastWindow = null;

		WndBag.ItemSelector pane = SimUi.paneSelector();
		if (pane != null){
			if (thinkTimer > 0) return;
			thinkTimer = BOT_THINK;
			Item pick = bot.pickItem(pane);
			SimUi.clearPaneSelector();
			log.turn(where() + " choose item: " + SimBot.nameOf(pick));
			pane.onSelect(pick);
			return;
		}

		//an action was given and the game has not taken it yet
		if (h.ready && h.curAction != null){
			pendingFrames++;
			if (pendingFrames < 120) return;
			report(BugReport.Kind.STUCK, "untaken:" + h.curAction.getClass().getSimpleName(),
					"The hero was given an action (" + h.curAction.getClass().getSimpleName() + ") that the game never carried out.", "");
			h.curAction = null;
		}
		pendingFrames = 0;

		if (!h.ready){
			//a hero resting until healed is not ready for many turns in a row, and at 1x that is well over 45 seconds
			//of real time: the owner's phone reported "the game stopped responding" one action after "rest until healed"
			if (h.resting) waitingSince = 0;
			if (waitingSince == 0){ waitingSince = System.currentTimeMillis(); busySamples = idleSamples = 0; }
			long waited = System.currentTimeMillis() - waitingSince;
			if (actorBusy()) busySamples++; else idleSamples++;
			//slow only if the game was computing (not animating or waiting) in at least 80% of the frames sampled
			if (waited > 4000 && !slowTurnReported && busySamples >= 20 && busySamples * 5 >= (busySamples + idleSamples) * 4){
				slowTurnReported = true;
				report(BugReport.Kind.SLOW, "slowturn:" + topFrames(actorThread(), 4),
						"One turn took more than 4 seconds to finish (the game was busy working, not animating).", threadDump());
			}
			if (waited > 45_000){
				waitingSince = System.currentTimeMillis();
				report(BugReport.Kind.STUCK, "frozen:" + topFrames(actorThread(), 4),
						"The game stopped responding: the hero's turn never came back for 45 seconds and no window was open.", threadDump());
				endRun("stuck (game stopped responding)");
				nextRun();
			}
			return;
		}
		waitingSince = 0;
		slowTurnReported = false;

		if (SimUi.choosingCell()){
			if (thinkTimer > 0) return;
			thinkTimer = BOT_THINK;
			int target = bot.pickCell();
			if (target < 0){
				log.turn(where() + " no target for this, cancel");
				GameScene.cancelCellSelector();
			} else {
				log.turn(where() + " target " + SimBot.cell(target));
				GameScene.handleCell(target);
			}
			return;
		}

		if (thinkTimer > 0) return;
		thinkTimer = BOT_THINK;

		if (Dungeon.depth > checkpointedDepth && Dungeon.depth > 1 && !replaying){
			checkpointedDepth = Dungeon.depth;
			Checkpoints.save(heroClass.name(), Dungeon.depth);
		}
		if (saveLoad.pending){ saveLoad.compare(this); }
		else if (saveLoadEvery > 0 && !replaying && Statistics.apdTurn() >= nextSaveLoadTurn){
			nextSaveLoadTurn = Statistics.apdTurn() + saveLoadEvery;
			log.turn(where() + " save and reload (save/load stress check)");
			saveLoadsThisRun++;
			saveLoad.start(this);
			return;
		}
		Invariants.check(this);
		checkItemsText();
		if (!checkProgress()) return;

		String did;
		try {
			did = bot.act();
			lastTurnSeen = Statistics.apdTurn();
		} catch (Throwable t){
			botProblem("bot decision", t);
			try { h.rest(false); } catch (Throwable ignored){}
			did = "wait (after a simulator problem)";
		}
		if (did != null){
			//determinism check: a running fingerprint of every action (with the hero's state), kept every 50 actions
			runDigest = runDigest * 1099511628211L + (where() + did).hashCode();
			if (++digestCount % 50 == 0) digests.add(runDigest);
		}
		if (did != null && TurnLog.echo){
			//full-trace mode: a fingerprint of every monster (place, health) so the first hidden difference between two replays shows
			long fp = 17;
			for (Mob m : Dungeon.level.mobs) fp = fp * 31 + m.pos * 1009L + m.HP * 7L + m.getClass().getSimpleName().hashCode();
			did = did + " #" + Long.toHexString(fp & 0xFFFFFF) + "/" + Dungeon.level.mobs.size() + " f" + lockFrames + "/" + freeFrames + " r" + (runRandom == null ? -1 : runRandom.draws)
					+ (runRandom == null ? "" : " [" + String.join(" | ", runRandom.lastCallers) + "]");
			if (runRandom != null) runRandom.lastCallers.clear();
		}
		if (did != null) log.turn(where() + " " + did);
		if (bot.refusedAttackNote != null){
			report(BugReport.Kind.STUCK, "refusedattack:" + bot.refusedAttackNote.replaceAll("[0-9(),]", "").replaceAll("\\s+", " ").substring(0, Math.min(120, bot.refusedAttackNote.length())),
					"An attack the game said was possible (canAttack) did not happen and took no time.", bot.refusedAttackNote);
			bot.refusedAttackNote = null;
		}
				if (bot.oscillation != null){
			report(BugReport.Kind.BOT_STUCK, "oscillate", "The bot was " + bot.oscillation + " and changed its plan.", "");
			bot.oscillation = null;
		}

		float t = Actor.now();
		if (t == lastActionTurn) zeroTimeActions++; else zeroTimeActions = 0;
		lastActionTurn = t;
		if (zeroTimeActions > 300){
			zeroTimeActions = 0;
			//the same action refused again and again is the game's problem; different actions going round in a loop is the bot's
			java.util.Set<String> kinds = new java.util.HashSet<>();
			for (String line : log.turns()) kinds.add(line.replaceAll("^\\d+\\. T\\d+ D\\d+ \\(\\d+,\\d+\\) HP \\d+/\\d+ L\\d+: ", "").replaceAll("[0-9(),]", ""));
			if (kinds.size() > 1){
				report(BugReport.Kind.BOT_STUCK, "botloop:" + (did == null ? "" : did.replaceAll("[0-9(),]", "")),
						"The bot went round in a loop of actions that take no game time (" + kinds.size() + " different actions).", String.join("\n", kinds));
			} else {
				report(BugReport.Kind.STUCK, "notime:" + (did == null ? "" : did.replaceAll("[0-9(),]", "")),
						"300 actions in a row took no game time (the game keeps refusing or undoing the same action). Last action: " + did, "");
			}
			endRun("stuck (actions take no time)");
			nextRun();
		}
	}

	private boolean checkProgress(){
		Hero h = Dungeon.hero;
		int seen = 0;
		for (boolean v : Dungeon.level.visited) if (v) seen++;
		long key = ((long) Dungeon.depth << 40) ^ ((long) seen << 20) ^ ((long) h.lvl << 12) ^ h.exp ^ ((long) Statistics.enemiesSlain << 30)
				^ ((long) Dungeon.gold << 8) ^ h.belongings.backpack.items.size();
		if (Dungeon.depth > maxDepth){ maxDepth = Dungeon.depth; depthEntries++; }
		if (key != progressKey){
			progressKey = key;
			lastProgressTurn = Actor.now();
			return true;
		}
		//(the second test is the bot's own count of turns spent waiting with nothing to do on this floor: one run sat
		//in Tengu's cell for over 170,000 turns without the first test ever firing)
		if (Actor.now() - lastProgressTurn > 1500 || bot.idleWaits() > 1500){
			SimNav nav = new SimNav(Dungeon.level, h.pos, false);
			String why = bot.noWayForward(nav);
			FloorTruth.Result truth = FloorTruth.check(Dungeon.level, Dungeon.depth, h.pos);
			if (truth.problems.isEmpty()){
				//the real map has a way on: the bot was dumb, not the game
				report(BugReport.Kind.BOT_STUCK, "botstuck-d" + Dungeon.depth + ":" + why.replaceAll("[0-9]", "#"),
						"The bot made no progress for 1500 turns on floor " + Dungeon.depth + ", but the real map has a way on.", "Bot's view of the floor: " + why);
			} else {
				report(BugReport.Kind.STUCK, "noprogress-d" + Dungeon.depth + ":" + String.join("|", truth.problems).replaceAll("[0-9]+", "#"),
						"Stuck on floor " + Dungeon.depth + ": " + truth.problems.get(0) + ".",
						"Checked against the real map (hidden doors and keys included):\n- " + String.join("\n- ", truth.problems) + "\n\nBot's view of the floor: " + why);
			}
			endRun("stuck (no progress)");
			nextRun();
			return false;
		}
		return true;
	}

	//---- windows ---------------------------------------------------------------------------------------------

	private void scanWindowText(Window w){
		if (w == lastWindow) return;
		for (String t : SimUi.texts(w)) checkText(t, "window " + w.getClass().getName().replaceAll(".*\\.", ""));
	}

	private void answerWindow(Window w){
		String name = w.getClass().getName().replaceAll(".*\\.", "");
		if (w == lastWindow) sameWindowActions++; else sameWindowActions = 0;
		lastWindow = w;
		if (sameWindowActions > 40){
			report(BugReport.Kind.STUCK, "window:" + name, "A window (" + name + ") would not close after 40 tries.", String.join(" | ", SimUi.texts(w)));
			w.hide();
			return;
		}
		if (w instanceof WndBag && ((WndBag) w).getSelector() != null){
			WndBag.ItemSelector sel = ((WndBag) w).getSelector();
			Item pick = bot.pickItem(sel);
			log.turn(where() + " [" + name + "] choose item: " + SimBot.nameOf(pick));
			w.hide();
			sel.onSelect(pick);
			return;
		}
		//The Cleric's spell window: its buttons are pictures, so they were pressed blind, including the "what does this
		//do" switch and spells that cannot be cast right now. Press only a spell that can be cast; none: close it.
		if (w instanceof com.shatteredpixel.shatteredpixeldungeon.windows.WndClericSpells){
			List<Button> castable = new ArrayList<>();
			for (SimUi.Choice c : SimUi.buttons(w)){
				if (!(c.button instanceof com.shatteredpixel.shatteredpixeldungeon.windows.WndClericSpells.SpellButton)) continue;
				Object spell = SimUi.field(c.button, "spell"), tome = SimUi.field(c.button, "tome"), info = SimUi.field(c.button, "info");
				if (Boolean.TRUE.equals(info)) continue;
				if (spell instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.ClericSpell
						&& tome instanceof com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome
						&& ((com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome) tome).canCast(Dungeon.hero,
								(com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.ClericSpell) spell)) castable.add(c.button);
			}
			if (castable.isEmpty()){
				log.turn(where() + " [" + name + "] close (no spell can be cast)");
				w.hide();
				return;
			}
			Button pick = castable.get(bot.rng.nextInt(castable.size()));
			log.turn(where() + " [" + name + "] cast " + SimBot.nameOf(SimUi.field(pick, "spell")));
			click(pick);
			return;
		}
		//Subclass pick and Armor ability pick: First, Second, (Third,) Random. Auto leaves it to the old rule below.
		if (name.equals("WndChooseSubclass") || name.equals("WndChooseAbility")){
			String want = bot.habits.get(name.equals("WndChooseSubclass") ? "subclass" : "armorAbility");
			if (!want.equals(BotSettings.AUTO)){
				List<SimUi.Choice> picks = new ArrayList<>();
				for (SimUi.Choice c : SimUi.buttons(w)){
					String l = c.label.trim().toLowerCase(Locale.ROOT);
					if (c.button instanceof com.shatteredpixel.shatteredpixeldungeon.ui.RedButton && !l.isEmpty() && !l.equals("cancel")) picks.add(c);
				}
				if (!picks.isEmpty()){
					int i = want.equals("First") ? 0 : want.equals("Second") ? 1 : want.equals("Third") ? 2 : bot.rng.nextInt(picks.size());
					i = Math.min(i, picks.size() - 1);
					log.turn(where() + " [" + name + "] choose option " + (i + 1) + " (" + want + "): " + picks.get(i).label.replace('\n', ' '));
					click(picks.get(i).button);
					return;
				}
			}
		}
		List<SimUi.Choice> buttons = SimUi.buttons(w);
		//an explanation window whose only button folds its calculations in and out: nothing to choose, close it
		boolean onlyToggle = !buttons.isEmpty();
		for (SimUi.Choice c : buttons){
			String l = c.label.trim();
			if (!l.isEmpty() && !l.equals("Show calculations") && !l.equals("Hide calculations")) onlyToggle = false;
		}
		if (onlyToggle){
			boolean any = false;
			for (SimUi.Choice c : buttons) if (!c.label.trim().isEmpty()) any = true;
			if (any){
				log.turn(where() + " [" + name + "] close");
				w.onBackPressed();
				return;
			}
		}
		List<SimUi.Choice> labelled = new ArrayList<>();
		for (SimUi.Choice c : buttons) if (!c.label.trim().isEmpty()) labelled.add(c);
		List<SimUi.Choice> from = labelled.isEmpty() ? buttons : labelled;
		if (from.isEmpty() || sameWindowActions > 25){
			log.turn(where() + " [" + name + "] close");
			w.onBackPressed();
			return;
		}
		List<String> labels = new ArrayList<>();
		for (SimUi.Choice c : from) labels.add(c.label);
		int pick = bot.pickButton(labels);
		if (pick < 0){
			w.onBackPressed();
			return;
		}
		log.turn(where() + " [" + name + "] press \"" + from.get(pick).label.replace('\n', ' ') + "\"");
		click(from.get(pick).button);
	}

	private void click(Button b){
		try {
			SimUi.click(b);
		} catch (java.lang.reflect.InvocationTargetException e){
			caught(e.getCause() == null ? e : e.getCause());
		} catch (Throwable t){
			botProblem("pressing a button", t);
		}
	}

	//---- runs ------------------------------------------------------------------------------------------------

	public void startRun(){
		//desktop testing: replay one exact run (class:seed:botSeed) given on the command line
		if (forcedReplay != null){
			String[] r = forcedReplay.split(":");
			forcedReplay = null;
			HeroClass cls = HeroClass.valueOf(r[0]);
			long rs = r[1].matches("-?\\d+") ? Long.parseLong(r[1]) : DungeonSeed.convertFromText(r[1]), rb = Long.parseLong(r[2]);
			startRun(cls.ordinal(), rs, rb);
			return;
		}
		startRun(-1, 0, 0);
	}
	public static String forcedReplay;

	//Same seed, class, bot seed and simulator settings as a report; plays fast until about 50 turns before the bug, then at 1x.
	public void startReplay(HeroClass cls, long seed, long botSeed, String profileText, int bugTurn){
		replaying = true;
		SimProfile copy = profileText == null || profileText.isEmpty() ? profile() : SimProfile.decode(profile().index, profileText);
		copy.randomizeSettings = false;
		replayProfile = copy;
		replayTargetTurn = Math.max(0, bugTurn - 50);
		setPlaying(false);
		paused = false;
		startRun(cls.ordinal(), seed, botSeed);
	}
	private SimProfile replayProfile;

	//Simulator history only: its UIMSD folder, bug reports and run list. The real game's folders are elsewhere and are never touched.
	public void clearHistory(){
		try {
			ApdRecorder.reset();
			FileUtils.getFileHandle("apd").deleteDirectory();
			FileUtils.getFileHandle("simruns.txt").delete();
			FileUtils.getFileHandle("simlast.txt").delete();
			reports.deleteAll();
			SeedPicker.forget();
			newBugsTotal = 0;
			GameSettings.put("apdsim_bugs", 0);
			GameSettings.put("apdsim_last", "");
			lastRunSummary = "";
			ApdRecorder.configureDefault(SPDSettings.apdRecording());
		} catch (Throwable t){
			botProblem("clearing the simulator history", t);
		}
	}

	private void startRun(int classIndex, long fixedSeed, long fixedBotSeed){
		if (runActive) endRun("skipped");
		run++;
		GameSettings.put("apdsim_run", run);
		if (classIndex < 0) replaying = false;
		if (classIndex < 0){ replayProfile = null; replayTargetTurn = -1; }
		runProfile = replayProfile != null ? replayProfile : profile();
		java.util.Random master = new java.util.Random(System.nanoTime() ^ ((long) run << 32));
		heroClass = classIndex >= 0 ? CLASSES[classIndex]
				: runProfile.heroClass >= 0 ? CLASSES[runProfile.heroClass]
				: runProfile.habits.is("playLikeChris", "On") ? chrisClass() : CLASSES[(rotation++) % CLASSES.length];
		if (fixedSeed != 0) seed = fixedSeed;
		else if (runProfile.seedMode != SimProfile.SeedMode.RANDOM && !runProfile.seedText.isEmpty()) seed = DungeonSeed.convertFromText(runProfile.seedText);
		else seed = SeedPicker.freshRandomSeed(master);
		botSeed = fixedBotSeed != 0 ? fixedBotSeed : master.nextLong();
		//benchmark mode (desktop): a fixed list of seeds, so bot changes are compared on the same dungeons
		if (forcedSeedBase > 0 && fixedSeed == 0){
			seed = Math.floorMod(forcedSeedBase * 1_000_003L + run * 7919L, DungeonSeed.TOTAL_SEEDS);
			botSeed = forcedSeedBase * 31L + run;
		}
		runSettings = runProfile.applyForRun(new java.util.Random(botSeed));
		runTagsRecorded = false;
		startItemsGiven = false;
		boolean chris = runProfile.habits.is("playLikeChris", "On");
		bot = new SimBot(botSeed, chris ? SimProfile.Aggression.valueOf(BotSettings.CHRIS_PLAY_STYLE) : runProfile.aggression,
				runProfile.intelligence, runProfile.habits.effective());
		runsSinceStart++;
		log.clear();
		textSeen.clear();
		bugsThisRun = 0;
		botProblemsThisRun = 0;
		crashesThisRun = 0;
		saveLoadsThisRun = 0;
		depthEntries = 0;
		maxDepth = 0;
		progressKey = Long.MIN_VALUE;
		zeroTimeActions = 0;
		amuletClicks = 0;
		lastOutcome = null;
		chauffeurDone = false;
		driving = false;
		runStartMillis = System.currentTimeMillis();

		SPDSettings.intro(false);
		RunContext.apply();
		SPDSettings.customSeed("");
		GamesInProgress.curSlot = 1;
		if (GamesInProgress.gameExists(1)) Dungeon.deleteGame(1, true);
		GamesInProgress.selectedClass = heroClass;
		GamesInProgress.randomizedClass = false;
		Dungeon.hero = null;
		Dungeon.daily = Dungeon.dailyReplay = false;
		Dungeon.initSeed();
		Dungeon.seed = seed;
		Dungeon.customSeedText = "";
		ActionIndicator.clearAction();
		InterlevelScene.mode = InterlevelScene.Mode.DESCEND;
		checkpointedDepth = 0;
		startedFrom = "";
		nextSaveLoadTurn = saveLoadEvery;
		saveLoad.pending = false;
		//start deep: continue a saved checkpoint instead of a new game (tagged, kept apart in the stats)
		if (fixedSeed == 0 && runProfile.checkpointFloor > 1){
			String cpClass = runProfile.heroClass >= 0 ? heroClass.name() : null;
			com.badlogic.gdx.files.FileHandle cp = runProfile.bossTest
					? Checkpoints.inTurn(run, cpClass, runProfile.checkpointFloor, checkpointNameHas)
					: Checkpoints.pick(master, cpClass, runProfile.checkpointFloor, false, checkpointNameHas);
			if (cp == null && runProfile.bossTest) System.out.println("APDSIM_NOTE no checkpoint saved on floor " + runProfile.checkpointFloor + " yet: this run starts at floor 1 and is a normal run");
			if (cp != null && Checkpoints.restore(cp)){
				startedFrom = cp.name();
				GamesInProgress.curSlot = 1;
				GamesInProgress.Info info = GamesInProgress.check(1);
				heroClass = info.heroClass;
				seed = info.seed;
				checkpointedDepth = info.depth;
				startedDepth = info.depth;
				InterlevelScene.mode = InterlevelScene.Mode.CONTINUE;
			}
		}
		runActive = true;
		SeedPicker.remember(seed);
		RecorderStatus rs = ApdRecorder.status();
		recorderErrors = rs.errorCount;
		recorderDropped = rs.eventsDropped;
		recorderLogId = null;
		status = "Run " + run + ": " + heroClass.title();
		//the render thread's random numbers (thrown items landing, item effects, visuals) come from this run's own seed too
		//everything this run does on this thread (turns, item effects, visuals) draws from its own seeded stream; level
		//generation on the loading thread keeps using the shared stack with its own per-floor seeds
		Random.isolateThread();
		runRandom = CountingRandom.pushOnIsolated(seed * 0x9E3779B97F4A7C15L ^ botSeed);
		CountingRandom.recordCallers = TurnLog.echo;
		sharedSeedCounter = 0;
		//nothing may carry over from the previous run into this one's timing
		thinkTimer = 0;
		deadTimer = 0;
		pendingFrames = 0;
		sameWindowActions = 0;
		lastWindow = null;
		waitingSince = 0;
		itemCheckCounter = 0;
		lastActionTurn = -1;
		lastTurnSeen = 0;
		deathTurn = -1;
		runDigest = 0;
		digestCount = 0;
		digests = new ArrayList<>();
		lockFrames = freeFrames = 0;
		seedSharedRandom();
		seededShared = true;
		lockstepTimeouts = 0;
		Game.switchScene(InterlevelScene.class);
	}

	//Replays a run from the log in VISUAL mode (watchable), with the same class, seed, bot seed and simulator settings
	public void replayVisual(String heroClassName, long seed, long botSeed, String profileText){
		HeroClass cls;
		try { cls = HeroClass.valueOf(heroClassName.toUpperCase(Locale.ROOT)); } catch (RuntimeException e){ return; }
		boolean wasHeadless = headless;
		headless = false;      //this session only; the saved mode is not changed
		startReplay(cls, seed, botSeed, profileText, -1);
		replayTargetTurn = -1; //watch from the start at the chosen speed
		resumeHeadlessAfterReplay = wasHeadless;
	}
	private boolean resumeHeadlessAfterReplay;

	//Try my death: one run on the seed and class of one of the owner's real runs, with this simulator's settings
	public void tryRun(String heroClassName, String seedCode){
		HeroClass cls;
		try { cls = HeroClass.valueOf(heroClassName.toUpperCase(Locale.ROOT)); } catch (RuntimeException e){ cls = CLASSES[0]; }
		replaying = true;
		replayProfile = null;
		replayTargetTurn = -1;
		setPlaying(false);
		paused = false;
		startRun(cls.ordinal(), DungeonSeed.convertFromText(seedCode), 0);
	}

	public void skipRun(){
		if (!runActive) return;
		endRun("skipped");
		nextRun();
	}

	private void nextRun(){
		if (resumeHeadlessAfterReplay && replaying){ resumeHeadlessAfterReplay = false; headless = true; }
		//determinism check: play the run that just ended again, with the same seed and decisions, and compare
		if (pendingVerify != null && !verifying && playing && pauseReason.isEmpty()){
			verifying = true;
			startRun((Integer) pendingVerify[0], (Long) pendingVerify[1], (Long) pendingVerify[2]);
			return;
		}
		if (playing && !replaying && !stopReached() && pauseReason.isEmpty()) startRun();
		else {
			if (stopReached()){
				setPlaying(false);
				try { if (notifies("batch")) platform.notifyBug(9003, "APD Simulator: batch finished", "The runs you asked for are done. " + lastRunSummary); }
				catch (Throwable t){ botProblem("notifying", t); }
			}
			replaying = false;
			ShatteredPixelDungeon.switchNoFade(SimHomeScene.class);
		}
	}

	boolean firstBugHit, floorStopHit;

	//The Bag button: the game's own inventory window on the bot's pack, to look at only. Every bag has its tab, as in
	//the game. Tapping an item shows its description and nothing else: no action can be taken from here. The run is
	//paused while it is open and carries on when it is closed.
	public void showBag(){
		Hero h = Dungeon.hero;
		if (h == null || !(Game.scene() instanceof GameScene) || SimUi.topWindow() != null) return;
		final boolean wasPaused = paused;
		paused = true;
		WndBag.ItemSelector lookOnly = new WndBag.ItemSelector(){
			@Override public String textPrompt(){ return "The bot's pack (look only)"; }
			@Override public boolean itemSelectable(Item item){ return true; }
			@Override public boolean hideAfterSelecting(){ return false; }
			@Override public void onSelect(Item item){
				if (item != null) Game.scene().addToFront(new com.shatteredpixel.shatteredpixeldungeon.windows.WndInfoItem(item));
			}
		};
		viewingBag = true;
		Game.scene().addToFront(new WndBag(h.belongings.backpack, lookOnly));
		bagWasPaused = wasPaused;
	}
	//(the inventory window makes a new window for every bag tab, so "closed" is: no window left at all)
	private boolean viewingBag, bagWasPaused;
	private void bagClosedCheck(){
		if (viewingBag && SimUi.topWindow() == null){ viewingBag = false; paused = bagWasPaused; }
	}

	//The log window (tap the two lines that say what the bot is doing): its latest decisions with their reasons, and
	//what the game said. The run is paused while it is open.
	public void showLog(){
		if (!(Game.scene() instanceof GameScene) || SimUi.topWindow() != null) return;
		StringBuilder t = new StringBuilder("WHAT THE BOT DID (latest last)\n");
		for (String l : log.turns()) t.append(l).append("\n");
		t.append("\nWHAT THE GAME SAID (latest last)\n");
		for (String l : log.messages()) t.append(l).append("\n");
		final boolean wasPaused = paused;
		paused = true;
		final String text = t.toString();
		java.util.LinkedHashMap<String, Runnable> actions = new java.util.LinkedHashMap<>();
		actions.put("Copy", () -> com.badlogic.gdx.Gdx.app.getClipboard().setContents(text));
		//the game's own hero window: stats, talents, subclass, buffs and hunger
		actions.put("Hero", () -> Game.scene().addToFront(new com.shatteredpixel.shatteredpixeldungeon.windows.WndHero()));
		Game.scene().add(new WndSimText("The bot's decisions and the game's messages", text, actions, 0.55f){
			@Override public void hide(){ super.hide(); paused = wasPaused; }
		});
	}

	//everything the simulator keeps on this device, in megabytes: run logs, checkpoints, reports, its own lists
	public static String storageUse(){
		try {
			long[] sum = new long[1];
			int[] logs = new int[1];
			for (String name : new String[]{"apd", "simcheckpoints", "simreports", "simshare", RunLog.FILE, "simruns.txt", "simlast.txt"}){
				addSize(FileUtils.getFileHandle(name), sum, logs);
			}
			return String.format(Locale.ROOT, "Simulator data on this device: %.1f MB (%d run logs).", sum[0] / 1048576.0, logs[0]);
		} catch (Throwable t){
			return "Simulator data on this device: not known.";
		}
	}
	private static void addSize(com.badlogic.gdx.files.FileHandle f, long[] sum, int[] logs){
		if (f == null || !f.exists()) return;
		if (f.isDirectory()){ for (com.badlogic.gdx.files.FileHandle c : f.list()) addSize(c, sum, logs); return; }
		sum[0] += f.length();
		if (f.name().endsWith(".apdlog")) logs[0]++;
	}

	//every simulator setting back to how a fresh install has it (runs, reports and history are kept)
	public void resetSettings(){
		for (int i = 0; i < 8; i++) GameSettings.put("apdsim_profile_" + i, "");
		GameSettings.put("apdsim_profile_current", 0);
		GameSettings.put("apdsim_only_charging", false);
		setRunInBackground(true);
		setSpeed(0);
		setPlaying(false);
		reloadProfile();
	}

	private boolean breakHeld;
	private int breakBugs;
	public String breakNote = "";
	public static final String[] BREAK_LABELS = {"never", "health under 25%", "on a boss floor", "when starving", "when a bug is found"};
	//one switch per kind of notification; only bugs are on to begin with
	public static final String[][] NOTIFY_KINDS = {{"bugs", "A new bug"}, {"wins", "A bot wins"}, {"records", "A new deepest floor"}, {"batch", "The batch is finished"}, {"daily", "Yesterday's summary"}};
	public static boolean notifies(String kind){ return GameSettings.getBoolean("apdsim_n_" + kind, kind.equals("bugs")); }
	public static void setNotifies(String kind, boolean on){ GameSettings.put("apdsim_n_" + kind, on); }

	//Deletes the run logs older than so many days (bug reports, checkpoints and settings are kept). Returns how many.
	public int deleteRunsOlderThan(int days){
		if (runActive) return -1;
		int gone = 0;
		try {
			long before = System.currentTimeMillis() - days * 86_400_000L;
			ApdRecorder.reset();
			com.badlogic.gdx.files.FileHandle runs = FileUtils.getFileHandle("apd/runs");
			if (runs.exists()) for (com.badlogic.gdx.files.FileHandle f : runs.list()){
				if (f.name().endsWith(".apdlog") && f.lastModified() < before && f.delete()) gone++;
			}
			//what the history keeps worked out from the logs is made again from the logs that are left
			FileUtils.getFileHandle("apd/index.apdi").delete();
			FileUtils.getFileHandle("apd/derived").deleteDirectory();
			ApdRecorder.configureDefault(SPDSettings.apdRecording());
		} catch (Throwable t){
			botProblem("deleting old runs", t);
		}
		return gone;
	}

	//runs per hour on this device, from how long the latest runs took
	public static String runsPerHour(){
		try {
			com.badlogic.gdx.files.FileHandle f = FileUtils.getFileHandle(RunLog.FILE);
			if (!f.exists()) return "Speed on this device: not known yet.";
			String[] lines = f.readString("UTF-8").split("\n");
			int col = java.util.Arrays.asList(lines[0].trim().split(",")).indexOf("real_ms");
			long sum = 0; int n = 0;
			for (int i = lines.length - 1; i >= 1 && n < 30; i--){
				String[] c = lines[i].split(",");
				if (col < 0 || c.length <= col) continue;
				try { long ms = Long.parseLong(c[col].trim()); if (ms > 0){ sum += ms; n++; } } catch (NumberFormatException skip){ /* a quoted field shifted the columns */ }
			}
			if (n == 0) return "Speed on this device: not known yet.";
			return String.format(Locale.ROOT, "Speed on this device: about %.0f runs an hour (latest %d runs).", 3_600_000.0 * n / sum, n);
		} catch (Throwable t){
			return "Speed on this device: not known.";
		}
	}

	private boolean startItemsGiven;
	private static final String[] ITEM_PACKAGES = {"potions", "potions.exotic", "potions.elixirs", "potions.brews", "scrolls", "scrolls.exotic", "wands", "rings",
			"artifacts", "weapon.melee", "weapon.missiles", "weapon.missiles.darts", "armor", "food", "bombs", "stones", "spells", "trinkets", "keys", "quest", "bags", ""};
	//"PotionOfLevitation, ScrollOfUpgrade x3": the game's own names for its items, without spaces. Returns what it could not find.
	public static String unknownStartItems(String want){
		StringBuilder bad = new StringBuilder();
		for (String part : want.split(",")){
			String name = part.trim().replaceAll("\\s*x\\s*\\d+$", "").replace(" ", "");
			if (!name.isEmpty() && itemClass(name) == null) bad.append(bad.length() > 0 ? ", " : "").append(name);
		}
		return bad.toString();
	}
	private static Class<?> itemClass(String name){
		for (String pkg : ITEM_PACKAGES){
			try {
				Class<?> c = Class.forName("com.shatteredpixel.shatteredpixeldungeon.items." + (pkg.isEmpty() ? "" : pkg + ".") + name);
				if (Item.class.isAssignableFrom(c)) return c;
			} catch (Throwable notHere){ /* next package */ }
		}
		return null;
	}
	private void giveStartItems(String want){
		for (String part : want.split(",")){
			try {
				String p = part.trim();
				int count = 1;
				java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*?)\\s*x\\s*(\\d+)$").matcher(p);
				if (m.matches()){ p = m.group(1); count = Math.min(20, Integer.parseInt(m.group(2))); }
				Class<?> c = itemClass(p.replace(" ", ""));
				if (c == null) continue;
				for (int i = 0; i < count; i++){
					Item it = (Item) com.watabou.utils.Reflection.newInstance(c);
					if (it != null){ it.identify(); it.collect(); }
				}
			} catch (Throwable t){ botProblem("giving a starting item", t); }
		}
		log.turn(where() + " given at the start (Start with setting): " + want);
	}

	private boolean stepping;
	private float stepFrom;
	private int stepFrames;
	public void stepOnce(){
		if (!paused || !runActive) return;
		stepping = true; stepFrom = Actor.now(); stepFrames = 0;
		paused = false;
	}
	public boolean stepping(){ return stepping; }
	public void endStepping(){ stepping = false; }

	public void takeOver(boolean player){
		driving = player;
		if (!player) thinkTimer = 0;
	}

	private boolean stopReached(){
		SimProfile p = profile();
		switch (p.stop){
			case RUNS: return runsSinceStart >= p.stopAmount;
			case MINUTES: return stopClockStart > 0 && System.currentTimeMillis() - stopClockStart >= p.stopAmount * 60_000L;
			case FIRST_BUG: return firstBugHit;
			case FIRST_WIN: return firstWinHit;
			case FLOOR: return floorStopHit;
			default: return false;
		}
	}

	private long lastPowerCheck;

	//pauses (and resumes) by itself on low battery, heat, or when "only while charging" is on and the phone is unplugged
	private void autoPause(){
		long now = System.currentTimeMillis();
		if (now - lastPowerCheck < 5000) return;
		lastPowerCheck = now;
		String reason = "";
		int battery = platform.batteryPercent();
		boolean charging = platform.charging();
		if (battery >= 0 && battery < 20 && !charging) reason = "battery under 20%";
		else if (platform.hot()) reason = "the phone is hot";
		else if (GameSettings.getBoolean("apdsim_only_charging", false) && !charging) reason = "only runs while charging";
		if (System.getProperty("apd.sim.fakehot") != null) reason = "the phone is hot";
		boolean changed = !reason.equals(pauseReason);
		pauseReason = reason;
		//the home screen says what it is waiting for: show it again when that changes (unless a page is open on it)
		if (changed && playing && Game.scene() instanceof SimHomeScene && SimUi.topWindow() == null) ShatteredPixelDungeon.switchNoFade(SimHomeScene.class);
	}

	public void stopToHome(){
		setPlaying(false);
		if (runActive) endRun("stopped");
		ShatteredPixelDungeon.switchNoFade(SimHomeScene.class);
	}

	private String deathCause(){
		try {
			com.shatteredpixel.shatteredpixeldungeon.Rankings r = com.shatteredpixel.shatteredpixeldungeon.Rankings.INSTANCE;
			if (r.records != null && r.lastRecord >= 0 && r.lastRecord < r.records.size()){
				String d = r.records.get(r.lastRecord).desc();
				checkText(d, "death screen text");
				return d;
			}
		} catch (Throwable ignored){}
		return "killed on floor " + Dungeon.depth;
	}

	private float lastTurnSeen;
	private long deathTurn = -1;

	void endRun(String outcome){
		if (!runActive) return;
		if (outcome.startsWith("won")) firstWinHit = true;
		runActive = false;
		//the daily summary: the first run that ends on a new day reports the day before
		try {
			String today = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new java.util.Date());
			String lastDay = GameSettings.getString("apdsim_day", "");
			if (!today.equals(lastDay)){
				GameSettings.put("apdsim_day", today);
				String sum = lastDay.isEmpty() ? "" : RunLog.daySummary(lastDay);
				if (!sum.isEmpty() && notifies("daily")) platform.notifyBug(9004, "APD Simulator: daily summary", sum);
			}
		} catch (Throwable t){ botProblem("daily summary", t); }
		//notifications beyond bugs (the Notifications setting): a win, a new deepest floor
		try {
			if (!replaying && startedFrom.isEmpty()){
				if (outcome.startsWith("won") && notifies("wins")) platform.notifyBug(9001, "APD Simulator: a bot won", "Run " + run + " won the game.");
				int deepest = GameSettings.getInt("apdsim_deepest", 0);
				if (maxDepth > deepest){
					GameSettings.put("apdsim_deepest", maxDepth);
					if (deepest > 0 && notifies("records")) platform.notifyBug(9002, "APD Simulator: new deepest floor", "Run " + run + " reached floor " + maxDepth + " (the record was " + deepest + ").");
				}
			}
		} catch (Throwable t){ botProblem("notifying", t); }
		if (bot != null){ bot.trackFloorNow(); bot.closeFloor(outcome); }
		int depth = Dungeon.depth;
		Hero h = Dungeon.hero;
		long minutes = (System.currentTimeMillis() - runStartMillis) / 60000;
		//runs that began from a checkpoint are tests: marked, and left out of the normal win rates
		String shown = !startedFrom.isEmpty() && !outcome.startsWith("TEST") ? "TEST " + outcome : outcome;
		lastRunSummary = String.format(Locale.ROOT, "Run %d %s: %s on floor %d, level %d, turn %.0f, %d bug report(s), %d min",
				run, heroClass == null ? "?" : heroClass.title(), shown, depth, h == null ? 0 : h.lvl, (float) (deathTurn >= 0 ? deathTurn : Math.max(Statistics.apdTurn(), lastTurnSeen)), bugsThisRun, minutes);
		GameSettings.put("apdsim_last", lastRunSummary);
		if (autostart) System.out.println("APDSIM_PERF run " + run + ": " + lockFrames + " game frames in " + SimGame.renders + " screen refreshes, "
				+ (SimGame.stepNanos / 1_000_000) + " ms in game frames of " + (System.currentTimeMillis() - runStartMillis) + " ms");
		SimGame.renders = 0; SimGame.stepNanos = 0;
		System.out.println("APDSIM_RUN " + lastRunSummary + (verifying ? " [determinism replay]" : "") + " digest " + Long.toHexString(runDigest));
		if (autostart){
			for (String t : log.turns()) System.out.println("APDSIM_TURN " + t);
			for (String m : log.messages()) System.out.println("APDSIM_MSG " + m);
		}
		finishedRuns++;
		if (autostart && exitAfterRuns > 0 && finishedRuns >= exitAfterRuns){
			Game.runOnRenderThread(() -> platform.close());
		}
		try {
			FileUtils.getFileHandle("simruns.txt").writeString(lastRunSummary + " | seed " + DungeonSeed.convertToCode(seed)
					+ " | bot seed " + botSeed + " | build " + Game.version + " | crashes " + crashesThisRun + " | deepest " + maxDepth + " | save/load checks " + saveLoadsThisRun
					+ (startedFrom.isEmpty() ? "" : " | checkpoint " + startedFrom)
					+ (bot == null || bot.gearAtFirstBoss.isEmpty() ? "" : " | gear at floor 5: " + bot.gearAtFirstBoss)
					+ " | gear at end: " + SimBot.gearSummary() + runFacts() + "\n", true, "UTF-8");
			//the last 30 things the bot did in every run, so an exported log can answer "what happened just before it ended"
			List<String> all = log.turns();
			StringBuilder last = new StringBuilder("Run " + run + " (" + (heroClass == null ? "?" : heroClass.title()) + ", seed " + DungeonSeed.convertToCode(seed) + "): " + outcome + "\n");
			for (String t : all.subList(Math.max(0, all.size() - 30), all.size())) last.append("  ").append(t.replaceAll(" #[0-9a-f]+/\\d+ f\\d+/\\d+ r\\d+.*$", "")).append('\n');
			FileUtils.getFileHandle("simlast.txt").writeString(last.append('\n').toString(), true, "UTF-8");
			if (benchLeft > 0){
				benchDeepSum += maxDepth; benchRuns++;
				if (--benchLeft == 0){
					long ms = Math.max(1, System.currentTimeMillis() - benchStart);
					benchResult = String.format(Locale.ROOT, "Benchmark: %d runs, average deepest floor %.2f, %.0f runs per hour, %s/%s, build %s",
							benchRuns, benchDeepSum / (float) benchRuns, benchRuns * 3600000f / ms, profileOfRun().aggression.title, profileOfRun().intelligence.title, Game.version);
					GameSettings.put("apdsim_bench", benchResult);
					forcedSeedBase = 0;
					setPlaying(false);
				}
			}
			RunLog.append(this, outcome, depth, h == null ? 0 : h.lvl, deathTurn >= 0 ? deathTurn : Statistics.apdTurn(), maxDepth,
					Long.toHexString(runDigest), System.currentTimeMillis() - runStartMillis);
			Digest.runEnded(this, maxDepth);
		} catch (Throwable ignored){}
		checkRecorder(depth, outcome.startsWith("died") || outcome.startsWith("won"));
		boolean natural = outcome.startsWith("died") || outcome.startsWith("won");
		if (verifying){
			verifying = false;
			Object[] v = pendingVerify;
			pendingVerify = null;
			if (v != null && natural){
				@SuppressWarnings("unchecked")
				java.util.List<Long> first = (java.util.List<Long>) v[3];
				int same = 0;
				while (same < first.size() && same < digests.size() && first.get(same).equals(digests.get(same))) same++;
				verifiedRuns++;
				if (same < first.size() || same < digests.size() || !String.valueOf(v[4]).equals(outcome)){
					verifyMismatches++;
					report(BugReport.Kind.NONDETERMINISM, "replaymismatch",
							"Replaying a run with the same seed and the same decisions gave a different result.",
							"First play: " + v[4] + " (" + first.size() * 50 + "+ actions)\nReplay: " + outcome + " (" + digests.size() * 50 + "+ actions)\n"
									+ "The two were identical for the first " + same * 50 + " actions, then differed within the next 50.");
				}
			}
		} else if (natural && !replaying && startedFrom.isEmpty() && runProfile != null && runProfile.verifyEvery > 0
				&& runsSinceStart % runProfile.verifyEvery == 0){
			pendingVerify = new Object[]{heroClass.ordinal(), seed, botSeed, digests, outcome};
		}
		//a run the bot stopped is left as an unfinished save; remove it so the next run starts clean
		try { if (!outcome.startsWith("died") && !outcome.startsWith("won") && GamesInProgress.gameExists(1)) Dungeon.deleteGame(1, true); } catch (Throwable ignored){}
	}

	//the recorder must agree with what the game did
	private void checkRecorder(int depth, boolean finished){
		try {
			RecorderStatus rs = ApdRecorder.status();
			if (!rs.enabled) return;
			if (rs.errorCount > recorderErrors)
				report(BugReport.Kind.RECORDER, "recerr:" + rs.lastError.replaceAll("[0-9]", "#"), "The run recorder reported an error during this run.", rs.lastError);
			if (rs.eventsDropped > recorderDropped)
				report(BugReport.Kind.RECORDER, "recdrop", "The run recorder dropped " + (rs.eventsDropped - recorderDropped) + " event(s) during this run.", "");
			if (rs.writerProblem != null && !rs.writerProblem.isEmpty())
				report(BugReport.Kind.RECORDER, "recwriter:" + rs.writerProblem.replaceAll("[0-9]", "#"), "The run recorder's log writer failed.", rs.writerProblem);
			if (finished) RecorderCheck.later(this, recorderLogId != null ? recorderLogId : rs.logId, heroClass, maxDepth, depth, Dungeon.hero == null ? 0 : Dungeon.hero.lvl);
		} catch (Throwable t){
			botProblem("checking the recorder", t);
		}
	}

	//---- watching --------------------------------------------------------------------------------------------

	String where(){
		Hero h = Dungeon.hero;
		if (h == null || Dungeon.level == null) return "";
		return String.format(Locale.ROOT, "T%d D%d %s HP %d/%d L%d:", Statistics.apdTurn(), Dungeon.depth, SimBot.cell(h.pos), h.HP, h.HT, h.lvl);
	}

	private void gameMessage(String text){
		if (text == null) return;
		log.message(text);
		checkText(text, "game log");
	}

	void checkText(String text, String where){
		String p = TextCheck.problem(text);
		if (p == null && !SPDSettings.apdAdultHumor()) p = TextCheck.swear(text);
		if (p == null) return;
		String sig = "text:" + p.replaceAll("\\(.*", "") + ":" + text.replaceAll("[0-9]+", "#");
		if (!textSeen.add(sig)) return;
		report(BugReport.Kind.TEXT, sig, p + " in the " + where + ".", "Full text: \"" + text + "\"");
	}

	private void checkItemsText(){
		if (++itemCheckCounter % 25 != 0) return;
		Hero h = Dungeon.hero;
		for (Item i : h.belongings){
			try { checkText(i.name(), "name of an item in the backpack (" + i.getClass().getSimpleName() + ")"); } catch (Throwable t){ caught(t); }
			if (itemCheckCounter % 100 == 0){
				try { checkText(i.info(), "description of " + i.getClass().getSimpleName()); } catch (Throwable t){ caught(t); }
			}
		}
		for (Mob m : Dungeon.level.mobs.toArray(new Mob[0])){
			if (m.pos >= 0 && m.pos < Dungeon.level.length() && Dungeon.level.heroFOV[m.pos]){
				try { checkText(m.name(), "name of " + m.getClass().getSimpleName()); } catch (Throwable t){ caught(t); }
				if (itemCheckCounter % 100 == 0){
					try { checkText(m.info(), "description of " + m.getClass().getSimpleName()); } catch (Throwable t){ caught(t); }
				}
			}
		}
	}

	//any thread: Game.reportException was called (SimGame forwards it)
	void caught(Throwable t){
		synchronized (pendingExceptions){
			if (pendingExceptions.size() < 20) pendingExceptions.add(new Object[]{t, Thread.currentThread().getName(), log.turns(), log.messages()});
		}
	}

	@SuppressWarnings("unchecked")
	private void flushExceptions(){
		List<Object[]> list;
		synchronized (pendingExceptions){
			if (pendingExceptions.isEmpty()) return;
			list = new ArrayList<>(pendingExceptions);
			pendingExceptions.clear();
		}
		for (Object[] e : list){
			Throwable t = (Throwable) e[0];
			BugReport r = base(BugReport.Kind.EXCEPTION, "exc:" + signature(t), t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage()),
					"Thread: " + e[1] + "\n" + stack(t));
			r.lastTurns = (List<String>) e[2];
			r.lastMessages = (List<String>) e[3];
			file(r);
		}
	}

	//the app is about to crash: write the report now, synchronously
	private void crash(Thread thread, Throwable t){
		BugReport r = base(BugReport.Kind.CRASH, "crash:" + signature(t), "The game crashed: " + t.getClass().getSimpleName()
				+ (t.getMessage() == null ? "" : ": " + t.getMessage()), "Thread: " + thread.getName() + "\n" + stack(t));
		file(r);
		GameSettings.put("apdsim_last", "Run " + run + " crashed: " + r.summary);
	}

	private int botProblemsThisRun;
	int crashesThisRun, saveLoadsThisRun;

	void botProblem(String during, Throwable t){
		//the simulator's own code keeps failing: give up on this run instead of spinning
		if (++botProblemsThisRun == 200 && runActive){
			report(BugReport.Kind.BOT, "bot-giveup", "The simulator gave up on a run after 200 of its own errors.", stack(t));
			endRun("abandoned (simulator errors)");
			nextRun();
			return;
		}
		report(BugReport.Kind.BOT, "bot:" + signature(t), "The simulator itself failed while " + during + ": " + t, stack(t));
	}

	void report(BugReport.Kind kind, String signature, String summary, String details){
		file(base(kind, signature, summary, details));
	}

	private BugReport base(BugReport.Kind kind, String signature, String summary, String details){
		BugReport r = new BugReport();
		r.kind = kind;
		r.signature = kind.name() + "|" + signature;
		r.summary = summary;
		r.details = details == null ? "" : details;
		r.seed = seed;
		r.seedCode = DungeonSeed.convertToCode(seed);
		r.botSeed = botSeed;
		r.heroClass = heroClass == null ? "" : heroClass.name();
		SimProfile rp = runProfile != null ? runProfile : profile();
		r.aggression = playStyleInUse();
		r.intelligence = rp.intelligence.title;
		r.difficulty = rp.difficulty;
		r.challenges = rp.challenges;
		r.customRules = rp.customRules;
		r.apdSettings = runSettings;
		r.profileText = rp.encode();
		r.depth = Dungeon.depth;
		r.branch = Dungeon.branch;
		r.turn = Statistics.apdTurn();
		r.heroLevel = Dungeon.hero == null ? 0 : Dungeon.hero.lvl;
		r.run = run;
		r.version = Game.version + " (" + Game.versionCode + ")";
		r.time = System.currentTimeMillis();
		r.lastTurns = log.turns();
		r.lastMessages = log.messages();
		return r;
	}

	private void file(BugReport r){
		try {
			boolean fresh = reports.add(r);
			bugsThisRun++;
			if (r.kind == BugReport.Kind.CRASH || r.kind == BugReport.Kind.EXCEPTION || r.kind == BugReport.Kind.SAVELOAD) crashesThisRun++;
			if (fresh && r.kind.notifies()) Digest.newBug();
			if (r.kind.notifies() && r.kind != BugReport.Kind.SLOW) firstBugHit = true;
			if (fresh){
				newBugsTotal++;
				GameSettings.put("apdsim_bugs", newBugsTotal);
				if (r.kind.notifies()){
					if (notifies("bugs")) platform.notifyBug(r.signature.hashCode(), "APD Simulator: " + r.kind.title,
							r.summary + " (" + r.heroClass + ", floor " + r.depth + ")");
				}
			}
		} catch (Throwable ignored){
		}
	}

	static String signature(Throwable t){
		StringBuilder b = new StringBuilder(t.getClass().getName());
		int n = 0;
		for (StackTraceElement e : t.getStackTrace()){
			if (e.getClassName().startsWith("com.shatteredpixel") || e.getClassName().startsWith("com.watabou")){
				b.append('|').append(e.getClassName().replaceAll(".*\\.", "")).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
				if (++n >= 3) break;
			}
		}
		return b.toString();
	}

	static String stack(Throwable t){
		StringWriter sw = new StringWriter();
		t.printStackTrace(new PrintWriter(sw));
		String s = sw.toString();
		return s.length() > 6000 ? s.substring(0, 6000) + "\n..." : s;
	}

	//---- the actor thread ------------------------------------------------------------------------------------

	private volatile Thread actorThread;

	//Called on the actor thread by SeedActor, before any other actor of a newly shown floor acts.
	void actorThreadStarting(){
		actorThread = Thread.currentThread();
		//Turns get their own random numbers, seeded from the run, so the same seed and bot seed play out the same way
		//(the render thread's animations draw random numbers too and would otherwise shift them).
		Random.isolateThread();
		Random.pushGenerator(seed * 31 + Dungeon.depth * 1_000_003L + Dungeon.branch * 7919L + (depthEntries++) * 104_729L + botSeed);
	}

	private Thread actorThread(){ return actorThread; }

	private boolean actorBusy(){
		Thread t = actorThread;
		return t != null && t.isAlive() && t.getState() == Thread.State.RUNNABLE;
	}

	private static String topFrames(Thread t, int n){
		if (t == null) return "none";
		StringBuilder b = new StringBuilder();
		int k = 0;
		for (StackTraceElement e : t.getStackTrace()){
			if (!e.getClassName().startsWith("com.shatteredpixel")) continue;
			b.append(e.getClassName().replaceAll(".*\\.", "")).append('.').append(e.getMethodName()).append('|');
			if (++k >= n) break;
		}
		return b.toString();
	}

	private String threadDump(){
		Thread t = actorThread;
		if (t == null) return "No actor thread.";
		StringBuilder b = new StringBuilder("Actor thread state: " + t.getState() + "\n");
		for (StackTraceElement e : t.getStackTrace()) b.append("  at ").append(e).append('\n');
		return b.toString();
	}

	//SimGame: a scene was just created. A new floor's turns get their own seeded random numbers before anything acts.
	void sceneSwitched(){
		if (Game.scene() instanceof GameScene && runActive){
			StableTurnOrder.forLevel(Dungeon.level);
			TurnStepper.takeOver();
			seedSharedRandom();
			if (TurnLog.echo && Dungeon.level != null){
				long h = 7;
				for (int t : Dungeon.level.map) h = h * 31 + t;
				long heaps = 0;
				for (com.shatteredpixel.shatteredpixeldungeon.items.Heap hp : Dungeon.level.heaps.valueList()) heaps += hp.pos * 131L + hp.peek().getClass().getName().hashCode();
				long mobs = 0;
				for (Mob m : Dungeon.level.mobs) mobs += m.pos * 7919L + m.getClass().getName().hashCode();
				StringBuilder docs = new StringBuilder();
				for (com.shatteredpixel.shatteredpixeldungeon.journal.Document d : com.shatteredpixel.shatteredpixeldungeon.journal.Document.values()){
					int found = 0, read = 0, total = 0;
					for (String pg : d.pageNames()){ total++; if (d.isPageFound(pg)) found++; if (d.isPageRead(pg)) read++; }
					docs.append(d.name().charAt(0)).append(found).append('/').append(read).append('/').append(total).append(' ');
				}
				StringBuilder drops = new StringBuilder();
				for (Dungeon.LimitedDrops ld : Dungeon.LimitedDrops.values()) drops.append(ld.count).append(',');
				log.turn("floor " + Dungeon.depth + " fingerprint map=" + Long.toHexString(h) + " piles=" + Long.toHexString(heaps) + " monsters=" + Long.toHexString(mobs)
						+ " journal=" + docs + " drops=" + drops + " feeling=" + Dungeon.level.feeling);
			}
			if (TurnStepper.failed) com.shatteredpixel.shatteredpixeldungeon.actors.Actor.add(new SeedActor(this));
		}
	}

	//---- lockstep (determinism) ------------------------------------------------------------------------------

	private boolean seededShared;
	public int lockstepTimeouts;

	int stepsPerFrame(){
		if (paused || driving) return 1;
		if (headless && !replaying) return 1_000_000;
		//bug replay: fast until about 50 turns before the bug, then 1x so the lead-up can be watched
		if (replaying && replayTargetTurn >= 0) return Statistics.apdTurn() < replayTargetTurn ? SPEED_STEPS[3] : 1;
		return SPEED_STEPS[speed];
	}

	//true while a simulated run is in the dungeon
	boolean lockstep(){
		return runActive && !driving && Game.scene() instanceof GameScene;
	}

	//The floor-loading thread uses the game's shared random numbers, whose base is unseeded (respawn timers, where things land
	//on arrival). Before each loading screen can start, that shared stream is re-seeded from the run, on a helper thread
	//(this thread has its own isolated stream), so loading a floor is repeatable too.
	private int sharedSeedCounter;
	private int rotation;      //class rotation counts only normal runs (determinism replays do not shift it)
	//determinism check
	private long runDigest;
	private int digestCount;
	private java.util.List<Long> digests = new ArrayList<>();
	private boolean verifying;
	private Object[] pendingVerify;     //{class index, seed, bot seed, digests, outcome}
	public int verifiedRuns, verifyMismatches;
	CountingRandom runRandom;
	long lockFrames, freeFrames;
	private void seedSharedRandom(){
		final long s = seed * 6364136223846793005L + botSeed + (sharedSeedCounter++) * 1442695040888963407L;
		Thread t = new Thread(() -> { Random.resetGenerators(); Random.pushGenerator(s); }, "apdsim-seed");
		t.start();
		try { t.join(2000); } catch (InterruptedException ignored){}
	}

	//runs this frame's turns (on this thread) or, if that is unavailable, waits for the game's own turn thread
	void runTurns(){
		if (TurnStepper.active()){
			try { TurnStepper.step(this); }
			catch (java.lang.reflect.InvocationTargetException e){ caught(e.getCause() == null ? e : e.getCause()); }
			catch (Throwable t){ botProblem("running turns", t); }
			return;
		}
		waitForTurnThread();
	}

	//after the scene woke the turn thread, wait until it has finished (waiting for the hero or an animation)
	void waitForTurnThread(){
		Thread t = actorThread;
		if (t == null || !t.isAlive()) return;
		long until = System.nanoTime() + 250_000_000L;
		while (true){
			Thread.State st = t.getState();
			if (st == Thread.State.WAITING || st == Thread.State.TIMED_WAITING || st == Thread.State.TERMINATED) return;
			if (System.nanoTime() > until){ lockstepTimeouts++; return; }
			Thread.yield();
		}
	}

	//Play like Chris with the class left on "Rotate all": his class
	private HeroClass chrisClass(){
		return HeroClass.valueOf(BotSettings.CHRIS_CLASS);
	}

	//the play style the bot is really using (Play like Chris replaces the saved one); every log and screen shows this one
	public String playStyleInUse(){
		return bot != null ? bot.aggression.title : profileOfRun().habits.is("playLikeChris", "On")
				? SimProfile.Aggression.valueOf(BotSettings.CHRIS_PLAY_STYLE).title : profileOfRun().aggression.title;
	}

	//what the run summary says about exploring, and every bot setting the run used
	String runFacts(){
		if (bot == null) return "";
		SimProfile p = profileOfRun();
		return " | exploration " + bot.exploration() + " | seen " + bot.seenSummary()
				+ " | left floors because: " + String.join(", ", bot.leftBecause)
				+ " | items seen and left " + bot.itemsLeftBehind + (bot.leftNames.isEmpty() ? "" : " [" + String.join("; ", bot.leftNames) + "]") + " | gold collected " + com.shatteredpixel.shatteredpixeldungeon.Statistics.goldCollected
				+ " | enemies seen " + bot.enemiesSeen + " | damage dealt " + bot.damageDealt + " | searches on purpose " + bot.searchesOnPurpose
				+ " | tall grass walked " + bot.grassWalked + ", seen and left standing " + bot.grassLeft
				+ " | settings: play style=" + bot.aggression.title + ", intelligence=" + p.intelligence.title + ", " + bot.habits.describe();
	}

	//Headless on a phone draws no game graphics: only a status line and the buttons, on every screen of a run (the
	//dungeon, the loading screen between floors, the death screen). They belong to no screen of the game, so they are
	//made again whenever the game changes screen, and updated and drawn from here.
	boolean noGraphicsMode(){
		return headless && (com.watabou.utils.DeviceCompat.isAndroid() || SimGame.noGraphics);
	}

	private SimHud statusHud;
	private com.watabou.noosa.Scene statusHudScene;

	private void keepStatusHud(){
		com.watabou.noosa.Scene scene = Game.scene();
		if (!noGraphicsMode() || !runActive || scene == null || scene instanceof SimHomeScene){
			//(dropped first, destroyed second: if destroying ever fails, the next frame must not try it again forever)
			SimHud old = statusHud;
			statusHud = null; statusHudScene = null;
			if (old != null) old.destroy();
			return;
		}
		if (statusHudScene != scene){
			if (statusHud != null) statusHud.destroy();
			statusHud = new SimHud(this);
			statusHud.layoutFor(scene);
			statusHudScene = scene;
		}
		statusHud.update();
		statusHud.refresh();
		//(last: a touch on Home ends the run and drops this status line)
		SimHud hud = statusHud;
		hud.pollTouch();
	}

	void drawStatusOnly(){
		try {
			if (statusHud != null) statusHud.draw();
		} catch (Throwable ignored){}
	}

	//asked for from outside the game (the notification's Stop button): stop playing at the next frame
	public volatile boolean stopRequested;

	//public for the HUD
	public boolean runActive(){ return runActive; }

	private boolean closedItself;
	//called when the game asked to quit during a run (see SimGame.finish)
	public void gameClosedItself(){ closedItself = true; }
}
