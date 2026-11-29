package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.Difficulty;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.UimsdScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTextInput;
import com.watabou.noosa.Camera;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.GameSettings;

import java.util.ArrayList;
import java.util.List;

//The simulator's own start screen (simulator process only).
public class SimHomeScene extends PixelScene {

	@Override
	public void create(){
		super.create();
		final SimRuntime sim = SimRuntime.get();
		int w = Camera.main.width, h = Camera.main.height;
		add(new ColorBlock(w, h, 0xFF1A1A22));

		pane = new ScrollPane(new Component());
		add(pane);
		Component c = pane.content();
		float width = Math.min(w - 8, 220);
		float x = (w - width) / 2f;
		float y = 4;

		RenderedTextBlock title = renderTextBlock(SimRuntime.appTitle(), 10);
		title.hardlight(0xFFFF44);
		title.setPos(x, y);
		c.add(title);
		y = title.bottom() + 3;

		RenderedTextBlock note = renderTextBlock("Developer build only. Its saves, settings and UIMSD are its own and never touch your real game.", 6);
		note.maxWidth((int) width);
		note.setPos(x, y);
		c.add(note);
		y = note.bottom() + 4;

		final SimProfile p = sim.profile();
		RenderedTextBlock prof = renderTextBlock(p.name + ": " + p.summary(), 6);
		prof.maxWidth((int) width);
		prof.setPos(x, y);
		c.add(prof);
		y = prof.bottom() + 3;

		HistorySource hs = SimRuntime.history();
		String status = (hs == null ? "Your history: not available" : hs.status()) + "\n"
				+ (sim.benchResult.isEmpty() ? "" : sim.benchResult + "\n")
				+ "Runs played: " + Math.max(0, sim.run) + ". Bug reports: " + sim.reportCount() + "."
				+ (sim.lastRunSummary.isEmpty() ? "" : "\nLast: " + sim.lastRunSummary)
				+ "\n" + SimRuntime.storageUse() + " " + SimRuntime.runsPerHour()
				+ (sim.playing && !sim.pauseReason.isEmpty() ? "\nWAITING: " + sim.pauseReason + ". Runs start again by themselves when that clears." : "");
		RenderedTextBlock st = renderTextBlock(status, 6);
		st.maxWidth((int) width);
		st.setPos(x, y);
		c.add(st);
		y = st.bottom() + 5;

		List<RedButton> buttons = new ArrayList<>();
		buttons.add(new RedButton(sim.playing ? "Keep playing" : "Start", 8){ @Override protected void onClick(){ sim.paused = false; sim.setPlaying(true); sim.resetStopClock(); sim.startRun(); } });
		if (SimRuntime.headlessApp())
			buttons.add(new RedButton("Play the 10 benchmark seeds", 7){ @Override protected void onClick(){ sim.startBenchmark(); } });
		buttons.add(new RedButton("Run in the background: " + (sim.runInBackground ? "always" : "off"), 7){ @Override protected void onClick(){
			sim.setRunInBackground(!sim.runInBackground); refresh(); } });
		buttons.add(new RedButton("Only while charging: " + (com.watabou.utils.GameSettings.getBoolean("apdsim_only_charging", false) ? "on" : "off"), 7){ @Override protected void onClick(){
			com.watabou.utils.GameSettings.put("apdsim_only_charging", !com.watabou.utils.GameSettings.getBoolean("apdsim_only_charging", false)); refresh(); } });
		buttons.add(new RedButton("Pause the run: " + SimRuntime.BREAK_LABELS[com.watabou.utils.GameSettings.getInt("apdsim_break", 0) % SimRuntime.BREAK_LABELS.length], 7){ @Override protected void onClick(){
			com.watabou.utils.GameSettings.put("apdsim_break", (com.watabou.utils.GameSettings.getInt("apdsim_break", 0) + 1) % SimRuntime.BREAK_LABELS.length); refresh(); } });
		int notifyOn = 0;
		for (String[] k : SimRuntime.NOTIFY_KINDS) if (SimRuntime.notifies(k[0])) notifyOn++;
		buttons.add(new RedButton("Notifications: " + notifyOn + " of " + SimRuntime.NOTIFY_KINDS.length + " on", 7){ @Override protected void onClick(){ notifyChoices(); } });
		buttons.add(new RedButton("Speed: " + sim.speedLabel(), 7){ @Override protected void onClick(){ sim.cycleSpeed(); refresh(); } });
		buttons.add(new RedButton("Class: " + p.classTitle(), 7){ @Override protected void onClick(){
			p.heroClass = p.heroClass + 1 >= HeroClass.values().length ? -1 : p.heroClass + 1; save(p); } });
		buttons.add(new RedButton(p.habits.is("playLikeChris", "On") ? "Play style: " + SimProfile.Aggression.valueOf(BotSettings.CHRIS_PLAY_STYLE).title + " (Play like Chris)" : "Play style: " + p.aggression.title, 7){ @Override protected void onClick(){
			p.aggression = SimProfile.Aggression.values()[(p.aggression.ordinal() + 1) % 4]; save(p); } });
		buttons.add(new RedButton("Intelligence: " + p.intelligence.title + " (target " + p.intelligence.targetWinPercent + "% wins)", 7){ @Override protected void onClick(){
			p.intelligence = SimProfile.Intelligence.values()[(p.intelligence.ordinal() + 1) % SimProfile.Intelligence.values().length]; save(p); } });
		buttons.add(new RedButton("Bot settings: " + p.habits.presetName() + (p.habits.encode().isEmpty() ? "" : " (" + p.habits.encode().split(";").length + " changed)"), 7){ @Override protected void onClick(){
			com.watabou.noosa.Game.scene().add(new WndBotSettings(p){ @Override public void hide(){ super.hide(); refresh(); } }); } });
		//testing an item: named items put into the pack at the start of every run
		final String startWith = com.watabou.utils.GameSettings.getString("apdsim_startitems", "");
		buttons.add(new RedButton("Start with: " + (startWith.isEmpty() ? "nothing extra" : startWith), 7){ @Override protected void onClick(){
			ShatteredPixelDungeon.scene().add(new WndTextInput("Start with", "Items put into the bot's pack at the start of every run, identified. The game's own names without spaces, separated by commas, with a count if you like. Example: PotionOfLevitation, ScrollOfUpgrade x3. Empty for none.",
					startWith, 120, false, "OK", "Cancel"){
				@Override public void onSelect(boolean positive, String text){
					if (!positive) return;
					String bad = SimRuntime.unknownStartItems(text == null ? "" : text);
					if (!bad.isEmpty()){
						ShatteredPixelDungeon.scene().add(new WndOptions("Start with", "Not found: " + bad + ". Nothing was changed. Use the game's names for items, like PotionOfHealing, RingOfWealth, Longsword, PlateArmor.", "OK"));
						return;
					}
					com.watabou.utils.GameSettings.put("apdsim_startitems", text == null ? "" : text.trim());
					refresh();
				}
			});
		} });
		//the dungeon's own rules for bot runs: default, or the two sets the owner plays his real runs on (from his logs)
		buttons.add(new RedButton("Dungeon rules: " + rulesName(p.customRules), 7){ @Override protected void onClick(){
			int at = 0;
			for (int i = 0; i < RULE_SETS.length; i++) if (RULE_SETS[i][1].equals(p.customRules)) at = i;
			p.customRules = RULE_SETS[(at + 1) % RULE_SETS.length][1];
			save(p); } });
		buttons.add(new RedButton("Difficulty: " + p.difficulty, 7){ @Override protected void onClick(){
			p.difficulty = p.difficulty >= Difficulty.MAX ? Difficulty.MIN : p.difficulty + 1; save(p); } });
		buttons.add(new RedButton("Seeds: " + p.seedMode.title + (p.seedMode == SimProfile.SeedMode.RANDOM ? "" : " " + p.seedText), 7){ @Override protected void onClick(){ chooseSeed(p); } });
		buttons.add(new RedButton("Randomize APD Settings: " + (p.randomizeSettings ? "on" : "off"), 7){ @Override protected void onClick(){
			p.randomizeSettings = !p.randomizeSettings; save(p); } });
		buttons.add(new RedButton("Stop: " + p.stop.title + (p.stop == SimProfile.Stop.RUNS || p.stop == SimProfile.Stop.MINUTES || p.stop == SimProfile.Stop.FLOOR ? " (" + p.stopAmount + ")" : ""), 7){ @Override protected void onClick(){ chooseStop(p); } });
		buttons.add(new RedButton("Chauffeur: " + (p.chauffeurFloor > 0 ? "to floor " + p.chauffeurFloor : "off"), 7){ @Override protected void onClick(){
			ShatteredPixelDungeon.scene().add(new WndTextInput("Chauffeur", "The bot plays to this floor, then hands you the controls. 0 turns it off.",
					String.valueOf(p.chauffeurFloor), 2, false, "OK", "Cancel"){
				@Override public void onSelect(boolean positive, String text){
					try { if (positive) p.chauffeurFloor = Math.max(0, Math.min(26, Integer.parseInt(text.trim()))); } catch (NumberFormatException ignored){}
					save(p);
				}
			}); } });
		final int bossAt = p.bossTest ? p.checkpointFloor : 0;
		final String[] bossNames = {"off", "Goo (floor 5)", "Tengu (floor 10)", "DM-300 (floor 15)", "Dwarf King (floor 20)", "Yog-Dzewa (floor 25)"};
		int bossSaved = 0;
		if (bossAt > 0) for (com.badlogic.gdx.files.FileHandle f : Checkpoints.all()) if (f.name().contains("-d" + (bossAt < 10 ? "0" : "") + bossAt + "-")) bossSaved++;
		buttons.add(new RedButton("Boss test: " + (bossAt > 0 && bossAt % 5 == 0 ? bossNames[bossAt / 5] + ", " + bossSaved + " saved" : "off"), 7){ @Override protected void onClick(){
			//cycles off, Goo, Tengu, DM-300, Dwarf King, Yog-Dzewa: every run then starts from a snapshot saved on arriving at
			//that boss floor and ends when the boss floor is cleared or the hero dies. Marked TEST, kept out of the win rates.
			int next = (bossAt / 5 + 1) % 6;
			p.bossTest = next > 0;
			p.checkpointFloor = next * 5;
			save(p);
		} });
		buttons.add(new RedButton("Start from checkpoints: " + (p.checkpointFloor > 1 ? "floor " + p.checkpointFloor + "+" : "off") + " (" + Checkpoints.all().size() + " saved)", 7){ @Override protected void onClick(){
			ShatteredPixelDungeon.scene().add(new WndTextInput("Checkpoints", "Start runs from a saved checkpoint at this floor or deeper (saved automatically whenever a run reaches a new floor). 0 or 1 = start at floor 1.",
					String.valueOf(p.checkpointFloor), 2, false, "OK", "Cancel"){
				@Override public void onSelect(boolean positive, String text){
					try { if (positive) p.checkpointFloor = Math.max(0, Math.min(26, Integer.parseInt(text.trim()))); } catch (NumberFormatException ignored){}
					save(p);
				}
			}); } });
		buttons.add(new RedButton("Determinism check: " + (p.verifyEvery > 0 ? "replay every " + p.verifyEvery + (p.verifyEvery == 1 ? " run" : " runs") : "off"), 7){ @Override protected void onClick(){
			ShatteredPixelDungeon.scene().add(new WndTextInput("Determinism check", "Every Nth run is played again with the same seed and decisions and compared. A difference is reported as a bug. 0 turns it off.",
					String.valueOf(p.verifyEvery), 4, false, "OK", "Cancel"){
				@Override public void onSelect(boolean positive, String text){
					try { if (positive) p.verifyEvery = Math.max(0, Integer.parseInt(text.trim())); } catch (NumberFormatException ignored){}
					save(p);
				}
			}); } });
		buttons.add(new RedButton("Sound: " + (SPDSettings.soundFx() ? "on" : "off"), 7){ @Override protected void onClick(){
			boolean on = !SPDSettings.soundFx(); SPDSettings.soundFx(on); SPDSettings.music(on); GameSettings.put("apdsim_sound", on); refresh(); } });
		buttons.add(new RedButton("Your runs (Try my death)", 7){ @Override protected void onClick(){ com.watabou.noosa.Game.scene().add(new WndRealRunSeeds(p)); } });
		buttons.add(new RedButton("Bug reports (" + sim.reportCount() + ")", 7){ @Override protected void onClick(){ com.watabou.noosa.Game.scene().add(new WndSimReports(sim)); } });
		buttons.add(new RedButton("Run log (tap a run to watch it)", 7){ @Override protected void onClick(){ com.watabou.noosa.Game.scene().add(new WndSimRuns(sim)); } });
		buttons.add(new RedButton("Export log (runs, deaths, bugs)", 7){ @Override protected void onClick(){ sim.platform.share(RunLog.exportZip(), "APD simulator log"); } });
		buttons.add(new RedButton("Benchmark report (how the bots are doing)", 7){ @Override protected void onClick(){ WndBenchmark.open(); } });
		buttons.add(new RedButton("Back up everything (one file)", 7){ @Override protected void onClick(){ sim.platform.share(RunLog.backupZip(), "APD simulator backup"); } });
		buttons.add(new RedButton("Summary", 7){ @Override protected void onClick(){ com.watabou.noosa.Game.scene().add(new WndSimSummary()); } });
		buttons.add(new RedButton("Simulator UIMSD", 7){ @Override protected void onClick(){ UimsdScene.openNow(SimHomeScene.class); } });
		buttons.add(new RedButton("Reset every setting to default", 7){ @Override protected void onClick(){
			add(new WndOptions("Reset every setting", "This puts every simulator setting back to how a fresh install has it: class, play style, intelligence, bot settings, seeds, stop rule and the rest. Runs, bug reports and history are kept.",
					"Reset the settings", "Keep them"){
				@Override protected void onSelect(int index){ if (index == 0){ sim.resetSettings(); refresh(); } }
			});
		} });
		buttons.add(new RedButton("Delete old run logs", 7){ @Override protected void onClick(){
			add(new WndOptions("Delete old run logs", "Deletes the simulator's run logs older than the age you pick. Bug reports, checkpoints, settings and your real game are not touched. The Simulator UIMSD and the Benchmark report will no longer include those runs.",
					"Older than 1 day", "Older than 7 days", "Older than 30 days", "Keep them all"){
				@Override protected void onSelect(int index){
					if (index < 0 || index > 2) return;
					int gone = sim.deleteRunsOlderThan(index == 0 ? 1 : index == 1 ? 7 : 30);
					ShatteredPixelDungeon.scene().add(new WndOptions("Delete old run logs", gone < 0 ? "Not while a run is going." : gone + " run logs deleted.", "OK"){
						@Override protected void onSelect(int i){ refresh(); }
					});
				}
			});
		} });
		buttons.add(new RedButton("Clear simulator history", 7){ @Override protected void onClick(){ confirmClear(sim); } });
		buttons.add(new RedButton("Close simulator", 7){ @Override protected void onClick(){ sim.setPlaying(false); sim.platform.close(); } });
		for (RedButton b : buttons){
			b.setRect(x, y, width, 18);
			c.add(b);
			y += 20;
		}
		c.setSize(w, y + 4);
		pane.setRect(0, 0, w, h);
		//a swipe that starts on a button still scrolls the list (a tap still presses the button)
		pane.allowDragFromButtons();
		//tapping a setting makes this screen again: put the list back where it was, not at the top
		pane.scrollTo(0, Math.max(0, Math.min(keptScroll, c.height() - h)));
		//for the automatic phone test: where two of the buttons are on the screen, so it can tap them
		try {
			for (RedButton b : buttons){
				String t = b.text();
				if (!t.startsWith("Bot settings") && !t.startsWith("Speed")) continue;
				com.watabou.utils.Point at = c.camera().cameraToScreen(b.centerX(), b.centerY());
				System.out.println("APDSIM_UI home " + t.split("[ :]")[0] + " " + at.x + " " + at.y);
			}
		} catch (Throwable ignored){}
		fadeIn();
	}

	private static String rules(Object... pairs){
		com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules r = com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.defaults();
		for (int i = 0; i + 1 < pairs.length; i += 2){
			r = r.with((com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider) pairs[i], (Integer) pairs[i + 1]);
		}
		return r.preferenceText();
	}
	private static final com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider
			SPAWN = com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.ENEMY_SPAWN;
	//name, rules. The owner's 118 logged runs: 82 on "usual", 3 on "300% spawns", 23 on "hard", 6 on "hard, 300% spawns".
	static final String[][] RULE_SETS = {
		{"default", ""},
		//(kept at the end of the list on purpose: -Dapd.sim.rules=N counts from the top, and 1 to 3 are in use)
		{"Chris's usual (enemy spawns 200%)", rules(SPAWN, 200)},
		{"enemy spawns 300%", rules(SPAWN, 300)},
		{"Chris's hard (enemy HP 150%, accuracy 500%, spawns 200%, bosses 200%, food and gear 200%, 60 upgrade scrolls)",
			rules(com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.ENEMY_HP, 150,
				com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.ENEMY_ACCURACY, 500, SPAWN, 200,
				com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.BOSS_HP, 200,
				com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.BOSS_DAMAGE, 200,
				com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.FOOD, 200,
				com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.EQUIPMENT, 200,
				com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.UPGRADE_SCROLLS, 60)},
		//the owner, Nov 29: "Don't play on special settings till it's done. You can have it play on 5x scrolls for
		//right now to learn." Everything default except upgrade scrolls at the slider's top, 60 (default 15).
		{"more upgrade scrolls (60 in the dungeon, default 15)", rules(com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.UPGRADE_SCROLLS, 60)},
	};
	private static String rulesName(String text){
		for (String[] set : RULE_SETS) if (set[1].equals(text)) return set[0];
		return "custom";
	}

	//one switch per kind of notification: tapping one flips it and shows the list again
	private void notifyChoices(){
		String[] labels = new String[SimRuntime.NOTIFY_KINDS.length + 1];
		for (int i = 0; i < SimRuntime.NOTIFY_KINDS.length; i++){
			labels[i] = SimRuntime.NOTIFY_KINDS[i][1] + ": " + (SimRuntime.notifies(SimRuntime.NOTIFY_KINDS[i][0]) ? "on" : "off");
		}
		labels[labels.length - 1] = "Done";
		add(new WndOptions("Notifications", "Which things the simulator tells you about with a phone notification. Tap one to switch it.", labels){
			@Override protected void onSelect(int index){
				if (index < 0 || index >= SimRuntime.NOTIFY_KINDS.length){ refresh(); return; }
				String kind = SimRuntime.NOTIFY_KINDS[index][0];
				SimRuntime.setNotifies(kind, !SimRuntime.notifies(kind));
				notifyChoices();
			}
		});
	}

	private ScrollPane pane;
	private static float keptScroll;

	@Override
	public void update(){
		super.update();
		if (pane != null && pane.content().camera != null) keptScroll = pane.content().camera.scroll.y;
	}

	private static void refresh(){
		ShatteredPixelDungeon.switchNoFade(SimHomeScene.class);
	}

	private static void save(SimProfile p){
		p.save();
		refresh();
	}

	private void chooseSeed(final SimProfile p){
		add(new WndOptions("Seeds", "Which seeds should this simulator play? Random seeds are best for balancing.",
				SimProfile.SeedMode.RANDOM.title, SimProfile.SeedMode.TYPED.title, SimProfile.SeedMode.REAL_RUN.title){
			@Override protected void onSelect(int index){
				if (index == 0){ p.seedMode = SimProfile.SeedMode.RANDOM; save(p); }
				else if (index == 1){
					ShatteredPixelDungeon.scene().add(new WndTextInput("Seed", "Type a seed (letters or a number).", p.seedText, 30, false, "Use", "Cancel"){
						@Override public void onSelect(boolean positive, String text){
							if (positive && !text.trim().isEmpty()){ p.seedMode = SimProfile.SeedMode.TYPED; p.seedText = text.trim(); save(p); }
						}
					});
				} else {
					ShatteredPixelDungeon.scene().add(new WndRealRunSeeds(p));
				}
			}
		});
	}

	private void chooseStop(final SimProfile p){
		add(new WndOptions("Stop when", "When should this simulator stop?", SimProfile.Stop.FOREVER.title, SimProfile.Stop.RUNS.title,
				SimProfile.Stop.MINUTES.title, SimProfile.Stop.FIRST_BUG.title, SimProfile.Stop.FIRST_WIN.title, SimProfile.Stop.FLOOR.title){
			@Override protected void onSelect(final int index){
				p.stop = SimProfile.Stop.values()[index];
				if (p.stop == SimProfile.Stop.RUNS || p.stop == SimProfile.Stop.MINUTES || p.stop == SimProfile.Stop.FLOOR){
					ShatteredPixelDungeon.scene().add(new WndTextInput(p.stop.title, "How many?", String.valueOf(p.stopAmount), 6, false, "OK", "Cancel"){
						@Override public void onSelect(boolean positive, String text){
							try { if (positive) p.stopAmount = Math.max(1, Integer.parseInt(text.trim())); } catch (NumberFormatException ignored){}
							save(p);
						}
					});
				} else save(p);
			}
		});
	}

	private void confirmClear(final SimRuntime sim){
		add(new WndOptions("Clear simulator history", "This deletes every run in the SIMULATOR's UIMSD and its bug reports. Your real UIMSD, saves and runs are in a different folder and are not touched.",
				"Delete simulator history", "Keep it"){
			@Override protected void onSelect(int index){
				if (index == 0){ sim.clearHistory(); refresh(); }
			}
		});
	}

	@Override
	protected void onBackPressed(){
		SimRuntime.get().setPlaying(false);
		SimRuntime.get().platform.close();
	}
}
