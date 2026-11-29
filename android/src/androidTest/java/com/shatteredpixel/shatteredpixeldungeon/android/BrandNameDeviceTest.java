package com.shatteredpixel.shatteredpixeldungeon.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.util.Log;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.apd.ApdBrand;
import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.WelcomeScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.utils.DeviceCompat;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

//Chris, Nov 29 2026: on Android the game says ADHDPD on the welcome screen, its update/patch/save lines, the update notice,
//the Changes button text, the victory screen, the quit dialog and the Rankings seed prompt, in every language.
@RunWith(AndroidJUnit4.class)
public class BrandNameDeviceTest {

	private static final String TAG = "APDBRAND";

	private static void onRender( final Runnable r ) throws Exception {
		final CountDownLatch done = new CountDownLatch(1);
		final AtomicReference<Throwable> failure = new AtomicReference<>();
		Game.runOnRenderThread(() -> { try { r.run(); } catch (Throwable t){ failure.set(t); } finally { done.countDown(); } });
		assertTrue("the render thread did not answer", done.await(60, TimeUnit.SECONDS));
		if (failure.get() != null) throw new AssertionError("failed on the render thread: " + failure.get(), failure.get());
	}

	private static void waitUntil( String what, Callable<Boolean> c, long millis ) throws Exception {
		long end = System.currentTimeMillis() + millis;
		while (System.currentTimeMillis() < end){ if (c.call()) return; Thread.sleep(150); }
		throw new AssertionError("timed out waiting for " + what);
	}

	private static void texts(Gizmo g, List<String> out) throws Exception {
		if (g instanceof RenderedTextBlock) out.add(((RenderedTextBlock) g).text());
		if (g instanceof Group){
			java.lang.reflect.Field f = Group.class.getDeclaredField("members");
			f.setAccessible(true);
			for (Object child : new ArrayList<>((List<?>) f.get(g))) if (child instanceof Gizmo) texts((Gizmo) child, out);
		}
	}

	private static List<String> sceneTexts() throws Exception {
		final AtomicReference<List<String>> out = new AtomicReference<>();
		onRender(() -> { try { List<String> l = new ArrayList<>(); texts(Game.scene(), l); out.set(l); } catch (Exception e){ throw new RuntimeException(e); } });
		return out.get();
	}

	private static final String[] KEYS = {
			"scenes.welcomescene.update_intro", "scenes.welcomescene.patch_intro", "scenes.welcomescene.save_warning",
			"scenes.welcomescene.what_msg", "ui.updatenotification$wndupdate.desc", "scenes.titlescene$changesbutton.desc",
			"windows.wndvictorycongrats.thank_you", "windows.wndranking$statstab.copy_seed_desc"};

	@Test
	public void androidShowsADHDPDOnTheListedScreens() throws Exception {
		try (ActivityScenario<AndroidLauncher> scenario = ActivityScenario.launch(AndroidLauncher.class)){
			int versionWas = -1;
			Languages langWas = Languages.ENGLISH;
			try {
			long end = System.currentTimeMillis() + 120000;
			while ((Gdx.app == null || Game.scene() == null) && System.currentTimeMillis() < end) Thread.sleep(250);
			waitUntil("the title screen", () -> Game.scene() instanceof TitleScene, 90000);
			Thread.sleep(1500);
			versionWas = SPDSettings.version();
			langWas = Messages.lang();

			assertTrue("running on Android", DeviceCompat.isAndroid());
			assertEquals("ADHDPD", ApdBrand.name());

			//every listed line, English and German, through the real message lookup
			for (Languages lang : new Languages[]{Languages.ENGLISH, Languages.GERMAN}){
				onRender(() -> Messages.setup(lang));
				for (String key : KEYS){
					String text = Messages.get(key);
					assertFalse(lang + " " + key + ": " + text, text.contains("ADHD Pixel Dungeon"));
					if (lang == Languages.ENGLISH) assertTrue(key + ": " + text, text.contains("ADHDPD"));
				}
			}
			onRender(() -> Messages.setup(Languages.ENGLISH));

			//the quit dialog on the title screen
			onRender(() -> { try {
				java.lang.reflect.Method m = com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene.class.getDeclaredMethod("onBackPressed");
				m.setAccessible(true); m.invoke(Game.scene());
			} catch (Exception e){ throw new RuntimeException(e); } });
			Thread.sleep(800);
			List<String> title = sceneTexts();
			assertTrue("quit dialog: " + title, title.contains("Quit ADHDPD?"));
			Log.w(TAG, "quit dialog: Quit ADHDPD?");

			//the welcome screen after an update
			onRender(() -> { SPDSettings.version(Game.versionCode - 1); Game.switchScene(WelcomeScene.class); });
			waitUntil("the welcome screen", () -> Game.scene() instanceof WelcomeScene, 30000);
			Thread.sleep(1500);
			List<String> welcome = sceneTexts();
			assertTrue("welcome heading: " + welcome, welcome.contains("ADHDPD"));
			boolean intro = false;
			for (String t : welcome){
				assertFalse("welcome screen still says the full name: " + t, t.contains("ADHD Pixel Dungeon"));
				if (t.contains("ADHDPD has been")) intro = true;
			}
			assertTrue("welcome update line: " + welcome, intro);
			Log.w(TAG, "welcome screen: " + welcome);
			} finally {
				if (versionWas >= 0) SPDSettings.version(versionWas);
				final Languages back = langWas;
				onRender(() -> { Messages.setup(back); Game.switchScene(TitleScene.class); });
			}
		}
	}
}
