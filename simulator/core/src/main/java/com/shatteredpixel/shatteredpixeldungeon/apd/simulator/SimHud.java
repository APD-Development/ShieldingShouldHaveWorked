package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.input.PointerEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.ui.Component;
import com.watabou.noosa.PointerArea;

import java.util.Locale;

//The simulator's controls over the game screen: status, pause, speed, skip, home. Taps elsewhere are swallowed so the bot plays alone.
final class SimHud extends Component {

	private final SimRuntime sim;
	private PointerArea blocker;
	private static boolean saidWhere;
	private ColorBlock bg;
	private RenderedTextBlock info, doing;
	private ColorBlock doingBg;
	private PointerArea doingTap, overlayTap;
	private String lastDoing = "";
	private RedButton pause, speed, skip, home, drive, bag;
	private String lastText = "";

	SimHud(SimRuntime sim){
		this.sim = sim;
		camera = PixelScene.uiCamera;
	}

	@Override
	protected void createChildren(){
		blocker = new PointerArea(0, 0, 10000, 10000){
			//taps reach the game only while the player is driving
			//...and only while the simulator is playing: a status line left over after a run must never swallow the home screen's taps
			@Override public boolean onSignal(PointerEvent event){ return (sim.runActive() || sim.playing) && !sim.driving; }
		};
		blocker.camera = PixelScene.uiCamera;
		add(blocker);
		bg = new ColorBlock(1, 1, 0xCC000000);
		add(bg);
		info = PixelScene.renderTextBlock(6);
		add(info);
		doingBg = new ColorBlock(1, 1, 0xAA000000);
		doingBg.visible = false;
		add(doingBg);
		doing = PixelScene.renderTextBlock(5);
		add(doing);
		//tapping those two lines opens the log of the bot's decisions and the game's messages
		doingTap = new PointerArea(0, 0, 1, 1){
			@Override protected void onPointerDown(PointerEvent event){ if (doingBg.visible) sim.showLog(); }
		};
		doingTap.camera = PixelScene.uiCamera;
		add(doingTap);
		//tapping the status line itself moves through the map overlays (off, seen and walked, searched, planned path)
		overlayTap = new PointerArea(0, 0, 1, 1){
			@Override protected void onPointerDown(PointerEvent event){
				SimOverlay.mode = (SimOverlay.mode + 1) % SimOverlay.MODES.length;
				lastText = "";
			}
		};
		overlayTap.camera = PixelScene.uiCamera;
		add(overlayTap);
		//The game calls a press a "long press" once the button has been held for half a second of GAME time, and a long
		//press is not a click. At high speed hundreds of game frames pass in one drawn frame, so every tap counted as a
		//long press and none of these buttons did anything at max speed. They act on either.
		pause = new HudButton("Pause"){ @Override void tap(){ if (sim.stepping()){ sim.endStepping(); sim.paused = false; } else sim.paused = !sim.paused; refresh(); } };
		//while paused the speed button is the Step button: one turn, then paused again
		speed = new HudButton("1x"){ @Override void tap(){ if (sim.paused) sim.stepOnce(); else if (!sim.stepping()) sim.cycleSpeed(); refresh(); } };
		skip = new HudButton("Skip"){ @Override void tap(){ sim.skipRun(); } };
		home = new HudButton("Home"){ @Override void tap(){ sim.stopToHome(); } };
		drive = new HudButton("Drive"){ @Override void tap(){ sim.takeOver(!sim.driving); refresh(); } };
		bag = new HudButton("Bag"){ @Override void tap(){ sim.showBag(); } };
		add(pause); add(speed); add(skip); add(home); add(drive); add(bag);
	}

	//On the loading screen between floors only the speed button is shown. At max speed a run spends most of its time on
	//that screen, and with no button there the speed could not be turned back down.
	void speedOnly(){
		for (RedButton b : new RedButton[]{pause, skip, home, drive, bag}){ b.visible = false; b.active = false; }
		blocker.active = false;
		info.visible = false;
		bg.visible = false;
		doing.visible = false;
		doingBg.visible = false;
	}

	void layoutFor(com.watabou.noosa.Scene scene){
		float w = PixelScene.uiCamera.width;
		float h = PixelScene.uiCamera.height;
		blocker.width = w; blocker.height = h;
		setRect(0, 0, w, h);
		float barH = 30;
		float y = h - 26 - barH - 4; //above the game's toolbar
		bg.x = 0; bg.y = y; bg.size(w, barH);
		info.maxWidth((int) w - 4);
		info.setPos(2, y + 1);
		overlayTap.x = 0; overlayTap.y = y; overlayTap.width = w; overlayTap.height = 11;
		overlayTap.active = scene instanceof com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene && !sim.noGraphicsMode();
		//(the Bag button opens a window of the game's, which the no-graphics Headless screen cannot show)
		boolean withBag = scene instanceof com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene && !sim.noGraphicsMode();
		bag.visible = bag.active = withBag;
		int n = withBag ? 6 : 5;
		float bw = (w - 2 - 2 * n) / n;
		float by = y + 12;
		pause.setRect(2, by, bw, 16);
		speed.setRect(4 + bw, by, bw, 16);
		drive.setRect(6 + 2 * bw, by, bw, 16);
		skip.setRect(8 + 3 * bw, by, bw, 16);
		home.setRect(10 + 4 * bw, by, bw, 16);
		if (withBag){ bag.setRect(10 + 4 * bw, by, bw, 16); home.setRect(12 + 5 * bw, by, bw, 16); }
		if (!saidWhere){
			saidWhere = true;
			com.watabou.utils.Point at = PixelScene.uiCamera.cameraToScreen(home.centerX(), home.centerY());
			System.out.println("APDSIM_UI hud Home " + at.x + " " + at.y);
		}
		refresh();
	}

	//The standalone status line (Headless) asks the screen directly whether it was just touched, every frame. The game
	//forgets its touch listeners at every change of screen, and at speed that is several times a second, so a touch
	//that landed between two screens reached no button at all.
	void pollTouch(){
		if (!com.badlogic.gdx.Gdx.input.justTouched()) return;
		com.watabou.utils.PointF p = PixelScene.uiCamera.screenToCamera(com.badlogic.gdx.Gdx.input.getX(), com.badlogic.gdx.Gdx.input.getY());
		for (RedButton b : new RedButton[]{pause, speed, drive, skip, home}){
			if (b.visible && b.active && b.inside(p.x, p.y)){ ((HudButton) b).fire(); return; }
		}
	}

	void refresh(){
		pause.text(sim.paused || sim.stepping() ? "Resume" : "Pause");
		speed.text(sim.paused || sim.stepping() ? "Step" : sim.speedLabel());
		drive.text(sim.driving ? "Bot" : "Drive");
		String t = String.format(Locale.ROOT, (sim.headless ? "HEADLESS  " : "") + "Run %d %s  %s/%s  Floor %d  Turn %.0f  Bugs %d",
				sim.run, sim.heroClass == null ? "" : sim.heroClass.title(), sim.bot != null ? sim.bot.aggression.title + (sim.bot.habits.is("playLikeChris", "On") ? " (Chris)" : "") : sim.profile().aggression.title, sim.profile().intelligence.title,
				Dungeon.depth, (float) com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn(), sim.bugsThisRun)
				+ (sim.noGraphicsMode() ? "" : "  Map: " + SimOverlay.MODES[SimOverlay.mode]);
		if (!t.equals(lastText)){
			lastText = t;
			info.text(t);
		}
		//what the bot is doing right now and why, and how far along this floor is (drawn above the status line)
		String d = "";
		if (sim.bot != null && sim.runActive() && !sim.driving){
			String now = sim.log.lastAction();
			if (now.length() > 150) now = now.substring(0, 150) + "...";
			if (!sim.breakNote.isEmpty() && sim.paused) now = sim.breakNote;
			d = "Floor " + Dungeon.depth + ": " + sim.bot.floorSeenNow + "% seen, " + (int) Math.max(0, Actor.now() - sim.bot.floorStartTurn) + " turns here\n" + now;
		}
		if (!d.equals(lastDoing)){
			lastDoing = d;
			doing.text(d);
			doing.maxWidth((int) PixelScene.uiCamera.width - 4);
			doing.setPos(2, bg.y - doing.height() - 2);
			doingBg.visible = !d.isEmpty();
			doingBg.x = 0; doingBg.y = doing.top() - 1; doingBg.size(PixelScene.uiCamera.width, doing.height() + 3);
			doingTap.x = 0; doingTap.y = doingBg.y; doingTap.width = PixelScene.uiCamera.width; doingTap.height = doing.height() + 3;
			doingTap.active = !d.isEmpty() && !sim.noGraphicsMode();
		}
	}

	abstract static class HudButton extends RedButton {
		HudButton(String label){ super(label, 7); }
		abstract void tap();
		//These act the moment the finger goes down. Waiting for the release lost taps: in Headless the status line is
		//made again at every change of screen, several times a second at speed, and a press on a button that is gone
		//before the finger lifts never became a click (Home did nothing during a fast run).
		private long lastFired;
		//(a touch can arrive both ways, from the game's own touch handling and from the direct check below: once only)
		void fire(){
			long now = System.currentTimeMillis();
			if (now - lastFired < 350) return;
			lastFired = now;
			System.out.println("APDSIM_UI tap " + text());
			tap();
		}
		@Override protected void onPointerDown(){ super.onPointerDown(); fire(); }
		@Override protected void onClick(){}
		@Override protected boolean onLongClick(){ return true; }
	}
}
