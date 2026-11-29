package com.shatteredpixel.shatteredpixeldungeon.apd;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.ui.BossHealthBar;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/** Found by the APD Simulator: the boss bar's render-thread callbacks ran after a scene change had destroyed the bar. */
public class BossHealthBarRaceTest {

	private Application realApp;
	private final List<Runnable> queued = new ArrayList<>();

	@Before public void setup(){
		HeadlessTestSupport.start();
		realApp = Gdx.app;
		//hold render-thread work so the test decides when it runs, like a GL frame that comes after a scene change
		Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(), new Class[]{Application.class},
				(proxy, method, args) -> {
					if (method.getName().equals("postRunnable")) { queued.add((Runnable) args[0]); return null; }
					return method.invoke(realApp, args);
				});
	}

	@After public void restore(){
		Gdx.app = realApp;
		BossHealthBar.assignBoss(null);
		queued.clear();
	}

	@Test public void assigningABossThenLeavingTheSceneDoesNotCrash(){
		BossHealthBar bar = new BossHealthBar();
		BossHealthBar.assignBoss(new Rat());
		assertEquals("the assignment waits for the render thread", 1, queued.size());
		bar.destroy(); //the scene is gone before the GL frame runs
		for (Runnable r : new ArrayList<>(queued)) r.run();
	}

	@Test public void refreshingTheSpriteThenLeavingTheSceneDoesNotCrash(){
		int sizeWas = com.shatteredpixel.shatteredpixeldungeon.SPDSettings.interfaceSize();
		int wWas = com.watabou.noosa.Game.width, hWas = com.watabou.noosa.Game.height;
		float dWas = com.watabou.noosa.Game.density;
		//the sprite refresh only runs on the large bar, which needs a big enough screen
		com.shatteredpixel.shatteredpixeldungeon.SPDSettings.interfaceSize(2);
		com.watabou.noosa.Game.width = 3000; com.watabou.noosa.Game.height = 2000; com.watabou.noosa.Game.density = 1;
		try {
			Rat rat = new Rat();
			BossHealthBar bar = new BossHealthBar();
			BossHealthBar.assignBoss(rat);
			queued.clear();
			BossHealthBar.assignBoss(rat, true);
			assertEquals("the sprite refresh waits for the render thread", 1, queued.size());
			bar.destroy();
			for (Runnable r : new ArrayList<>(queued)) r.run();
		} finally {
			com.watabou.noosa.Game.width = wWas; com.watabou.noosa.Game.height = hWas; com.watabou.noosa.Game.density = dWas;
			com.shatteredpixel.shatteredpixeldungeon.SPDSettings.interfaceSize(sizeWas);
		}
	}
}
