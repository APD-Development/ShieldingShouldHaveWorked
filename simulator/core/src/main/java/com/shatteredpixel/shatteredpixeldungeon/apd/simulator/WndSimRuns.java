package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ui.Component;

//The run log, newest first. Tapping a run replays that exact seed in VISUAL mode (same class, seed, bot seed and settings).
final class WndSimRuns extends Window {

	WndSimRuns(final SimRuntime sim){
		super();
		int width = PixelScene.landscape() ? 240 : 150;
		int height = (int) (PixelScene.uiCamera.height * 0.8f);
		ScrollPane pane = new ScrollPane(new Component());
		add(pane);
		Component c = pane.content();
		float y = 0;
		for (final String[] r : RunLog.rows(150)){
			String label = "Run " + r[0] + " " + r[3].toLowerCase() + " (" + r[2] + "): " + r[11] + "\nfloor " + r[13] + ", level " + r[14] + ", turn " + r[15]
					+ ", seed " + r[4] + (r[16].equals("0") ? "" : ", " + r[16] + " reports") + "  [tap: summary]";
			RedButton b = new RedButton(label, 6){
				@Override protected void onClick(){
					//the run's summary page: everything the simulator wrote down about it, and a button to watch it again
					String[] names = RunLog.HEADER.split(",");
					String[] words = {"Run", "Played", "App", "Class", "Seed", "Seed number", "Bot seed", "Play style", "Intelligence", "Difficulty", "Challenges", "How it ended",
							"Floor it ended on", "Deepest floor", "Hero level", "Turns", "Bug reports", "Crashes", "Real time (ms)", "Digest", "Build", "Started from checkpoint",
							"Replay", "Profile", "Exploration setting", "Share of each floor seen", "Why each floor was left", "Items seen and left", "Gold collected",
							"Enemies seen", "Damage dealt", "Searches on purpose", "Bot settings"};
					StringBuilder t = new StringBuilder();
					for (int i = 0; i < names.length && i < r.length; i++){
						if (i == 19 || i == 23) continue;   //the digest and the packed profile are for the machine
						String v = r[i] == null || r[i].trim().isEmpty() ? "not recorded" : r[i].trim();
						t.append(i < words.length ? words[i] : names[i]).append(": ").append(v).append(i >= 24 ? "\n\n" : "\n");
					}
					java.util.LinkedHashMap<String, Runnable> actions = new java.util.LinkedHashMap<>();
					final Runnable watch = () -> {
					hide();
					try {
						String prof = r.length > 23 ? r[23].replace('|', '\t') : "";
						//the Headless app hands the run to the Visual app; if that is not installed it is replayed here
						if (!SimRuntime.headlessApp() || !sim.platform.openInVisual(r[3], Long.parseLong(r[5]), Long.parseLong(r[6]), prof))
							sim.replayVisual(r[3], Long.parseLong(r[5]), Long.parseLong(r[6]), prof);
					} catch (RuntimeException bad){
						sim.botProblem("replaying a logged run", bad);
					}
					};
					actions.put("Watch it", watch);
					final String text = t.toString();
					actions.put("Copy", () -> com.badlogic.gdx.Gdx.app.getClipboard().setContents(text));
					com.watabou.noosa.Game.scene().addToFront(new WndSimText("Run " + r[0], text, actions));
				}
			};
			b.multiline = true;
			b.setRect(0, y, width, 30);
			c.add(b);
			y += 32;
		}
		if (y == 0){
			RedButton none = new RedButton("No runs logged yet", 7);
			none.enable(false);
			none.setRect(0, 0, width, 18);
			c.add(none);
			y = 20;
		}
		c.setSize(width, y);
		//the window is placed first: the list inside it takes its place on screen from the window
		resize(width, height);
		pane.setRect(0, 0, width, height);
		//a swipe that starts on a button still scrolls the list (a tap still presses the button)
		pane.allowDragFromButtons();
	}
}
