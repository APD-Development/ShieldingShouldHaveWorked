package com.shatteredpixel.shatteredpixeldungeon.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.util.Log;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.ActionIndicator;
import com.watabou.noosa.Game;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

//Update check for a release change (first used for the Play rename to "ADHDPD"): the OLD build creates a save,
//the new build is installed over it with adb install -r, and the NEW build must continue that exact save.
//Both steps only run when .github/workflows/apd-upgrade-save-check.yml asks for them, so the normal device suite skips them.
@RunWith(AndroidJUnit4.class)
public class UpgradeSaveDeviceTest {

	private static final String TAG = "APDUPG";
	private static final int SLOT = 5;
	private static final String MARKER = "apd-upgrade-check.txt";

	private static String step(){
		String s = InstrumentationRegistry.getArguments().getString("apdUpgradeStep");
		return s == null ? "" : s;
	}

	private static File marker(){
		return new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getFilesDir(), MARKER);
	}

	private static void onRender( final Runnable r ) throws Exception {
		final CountDownLatch done = new CountDownLatch(1);
		final AtomicReference<Throwable> failure = new AtomicReference<>();
		Game.runOnRenderThread(() -> {
			try { r.run(); } catch (Throwable t){ failure.set(t); } finally { done.countDown(); }
		});
		assertTrue("the render thread did not answer", done.await(60, TimeUnit.SECONDS));
		if (failure.get() != null) throw new AssertionError("failed on the render thread: " + failure.get(), failure.get());
	}

	private static void waitUntil( String what, Callable<Boolean> c, long millis ) throws Exception {
		long end = System.currentTimeMillis() + millis;
		while (System.currentTimeMillis() < end){
			if (c.call()) return;
			Thread.sleep(150);
		}
		throw new AssertionError("timed out waiting for " + what);
	}

	private static void waitForTitle() throws Exception {
		long end = System.currentTimeMillis() + 120000;
		while ((Gdx.app == null || Gdx.files == null || Game.scene() == null) && System.currentTimeMillis() < end) Thread.sleep(250);
		assertNotNull("the game did not start", Game.scene());
		waitUntil("the title screen", () -> Game.scene() instanceof TitleScene, 60000);
		Thread.sleep(2000);
	}

	@Test
	public void oldBuildCreatesASave() throws Exception {
		Assume.assumeTrue("only run by the upgrade check", "create".equals(step()));
		try (ActivityScenario<AndroidLauncher> scenario = ActivityScenario.launch(AndroidLauncher.class)){
			waitForTitle();
			SPDSettings.intro(false);
			SPDSettings.musicVol(3);
			onRender(() -> {
				GamesInProgress.curSlot = SLOT;
				GamesInProgress.selectedClass = HeroClass.HUNTRESS;
				Dungeon.hero = null;
				Dungeon.daily = Dungeon.dailyReplay = false;
				Dungeon.initSeed();
				ActionIndicator.clearAction();
				InterlevelScene.mode = InterlevelScene.Mode.DESCEND;
				Game.switchScene(InterlevelScene.class);
			});
			waitUntil("the first floor", () -> Game.scene() instanceof GameScene && Dungeon.hero != null && Dungeon.hero.ready, 150000);
			final AtomicReference<String> facts = new AtomicReference<>();
			onRender(() -> {
				Dungeon.hero.HP = Math.max(1, Dungeon.hero.HT - 3);
				Dungeon.gold = 1234;
				try { Dungeon.saveAll(); } catch (java.io.IOException e){ throw new RuntimeException(e); }
				facts.set(Dungeon.seed + "\n" + Dungeon.depth + "\n" + Dungeon.hero.HP + "\n" + Dungeon.hero.HT + "\n"
						+ Dungeon.hero.heroClass.name() + "\n" + Dungeon.gold + "\n" + Dungeon.hero.pos + "\n");
				Game.switchScene(TitleScene.class);
			});
			waitUntil("back on the title screen", () -> Game.scene() instanceof TitleScene, 30000);
			assertNotNull("the old build wrote a save in slot " + SLOT, GamesInProgress.check(SLOT));
			try (FileOutputStream out = new FileOutputStream(marker())){
				out.write(facts.get().getBytes(StandardCharsets.UTF_8));
			}
			Log.w(TAG, "old build saved slot " + SLOT + ": " + facts.get().replace('\n', ' '));
		}
	}

	@Test
	public void newBuildContinuesTheOldSave() throws Exception {
		Assume.assumeTrue("only run by the upgrade check", "load".equals(step()));
		assertTrue("the old build's marker survived the update", marker().exists());
		String[] want = new String(Files.readAllBytes(marker().toPath()), StandardCharsets.UTF_8).split("\n");
		try (ActivityScenario<AndroidLauncher> scenario = ActivityScenario.launch(AndroidLauncher.class)){
			waitForTitle();
			assertEquals("settings survived the update", 3, SPDSettings.musicVol());
			assertNotNull("the save in slot " + SLOT + " is still listed after the update", GamesInProgress.check(SLOT));
			onRender(() -> {
				GamesInProgress.curSlot = SLOT;
				Dungeon.hero = null;
				InterlevelScene.mode = InterlevelScene.Mode.CONTINUE;
				Game.switchScene(InterlevelScene.class);
			});
			waitUntil("the old save to continue", () -> Game.scene() instanceof GameScene && Dungeon.hero != null && Dungeon.hero.ready, 150000);
			assertEquals("same seed", Long.parseLong(want[0]), Dungeon.seed);
			assertEquals("same floor", Integer.parseInt(want[1]), Dungeon.depth);
			assertEquals("same HP", Integer.parseInt(want[2]), Dungeon.hero.HP);
			assertEquals("same max HP", Integer.parseInt(want[3]), Dungeon.hero.HT);
			assertEquals("same class", want[4], Dungeon.hero.heroClass.name());
			assertEquals("same gold", Integer.parseInt(want[5]), Dungeon.gold);
			assertEquals("same position", Integer.parseInt(want[6]), Dungeon.hero.pos);
			Log.w(TAG, "new build continued the old save: floor " + Dungeon.depth + ", HP " + Dungeon.hero.HP + ", gold " + Dungeon.gold);
			onRender(() -> Game.switchScene(TitleScene.class));
		}
	}
}
