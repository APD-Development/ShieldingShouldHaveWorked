package com.shatteredpixel.shatteredpixeldungeon.apd.community;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;

import org.junit.Test;

//"Play this week's seed" sets exactly this week's seed and rules for the next run, and can put the player's own back.
public class WeeklySeedSetupTest {

	static final class MapPrefs implements WeeklySeedSetup.Prefs {
		String seed = "", sliders = "", saved = "";
		int challenges, difficulty = 2, exotic;
		public String seed(){ return seed; } public void seed(String v){ seed = v; }
		public int challenges(){ return challenges; } public void challenges(int v){ challenges = v; }
		public int difficulty(){ return difficulty; } public void difficulty(int v){ difficulty = v; }
		public int exotic(){ return exotic; } public void exotic(int v){ exotic = v; }
		public String sliders(){ return sliders; } public void sliders(String v){ sliders = v; }
		public String saved(){ return saved; } public void saved(String v){ saved = v; }
	}

	static String sliders( int enemyDamage ){
		StringBuilder b = new StringBuilder("{");
		for (CustomDungeonRules.Slider s : CustomDungeonRules.Slider.values()){
			if (b.length() > 1) b.append(',');
			b.append('"').append(s.name()).append("\":").append(s == CustomDungeonRules.Slider.ENEMY_DAMAGE ? enemyDamage : s.defaultValue());
		}
		return b.append('}').toString();
	}

	static JsonValue weekly( String seed, String sliders ){
		return new JsonReader().parse("{\"seed\":\"" + seed + "\",\"ruleset\":{\"challenges\":3,\"difficulty\":4,\"exotic\":10,\"sliders\":" + sliders + "}}");
	}

	@Test public void setsExactlyThisWeeksSeedAndRules(){
		WeeklySeedSetup.Setup s = WeeklySeedSetup.from(weekly("5118448767497", sliders(125)));
		assertEquals(DungeonSeed.convertToCode(5118448767497L), s.seedCode);
		assertEquals(5118448767497L, DungeonSeed.convertFromText(s.seedCode));
		MapPrefs p = new MapPrefs();
		WeeklySeedSetup.apply(p, s);
		assertEquals(s.seedCode, p.seed);
		assertEquals(3, p.challenges);
		assertEquals(4, p.difficulty);
		assertEquals(10, p.exotic);
		CustomDungeonRules r = CustomDungeonRules.fromPreferenceText(p.sliders);
		assertEquals(125, r.get(CustomDungeonRules.Slider.ENEMY_DAMAGE));
		assertEquals(15, r.get(CustomDungeonRules.Slider.UPGRADE_SCROLLS));
		assertTrue(WeeklySeedSetup.matches(p, s));
	}

	@Test public void thePlayersOwnSettingsComeBackAndSettingUpTwiceKeepsTheOriginal(){
		MapPrefs p = new MapPrefs();
		p.seed = "my-seed"; p.challenges = 1; p.difficulty = 2; p.exotic = 0; p.sliders = "";
		WeeklySeedSetup.Setup s = WeeklySeedSetup.from(weekly("42", sliders(150)));
		WeeklySeedSetup.apply(p, s);
		WeeklySeedSetup.apply(p, s);
		assertTrue(WeeklySeedSetup.canRestore(p));
		WeeklySeedSetup.restore(p);
		assertEquals("my-seed", p.seed);
		assertEquals(1, p.challenges);
		assertEquals(2, p.difficulty);
		assertEquals(0, p.exotic);
		assertEquals("", p.sliders);
		assertFalse(WeeklySeedSetup.canRestore(p));
	}

	@Test public void aSeedOrRulesThisVersionCantPlayAreRefused(){
		assertNull(WeeklySeedSetup.from(weekly("5429503678976", sliders(100))));
		assertNull(WeeklySeedSetup.from(weekly("-3", sliders(100))));
		assertNull(WeeklySeedSetup.from(weekly("x", sliders(100))));
		assertNull("missing a slider", WeeklySeedSetup.from(weekly("42", "{\"ENEMY_HP\":100}")));
		assertNull("out of a slider's range", WeeklySeedSetup.from(weekly("42", sliders(100000))));
		assertNull(WeeklySeedSetup.from(null));
	}
}
