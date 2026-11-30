/*
 * ADHD Pixel Dungeon
 * Copyright (C) 2026 Chris Charlton
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon.apd.community;

import com.badlogic.gdx.utils.JsonValue;
import com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;

//"Play this week's seed": sets the next run's seed, challenges, difficulty, exotic chance and sliders to exactly this week's, so
//the run counts on the same-seed board. The player still picks the class. What they had before is kept, once, so "Put my usual
//settings back" can restore it; setting up the weekly seed again doesn't overwrite it with the weekly settings.
public final class WeeklySeedSetup {

	private WeeklySeedSetup(){}

	//the next-run settings this touches (SPDSettings in the game, a map in tests)
	public interface Prefs {
		String seed(); void seed( String v );
		int challenges(); void challenges( int v );
		int difficulty(); void difficulty( int v );
		int exotic(); void exotic( int v );
		String sliders(); void sliders( String v ); //CustomDungeonRules preference text
		String saved(); void saved( String v );     //what the player had before, "" when nothing is kept
	}

	public static volatile Prefs prefs = null;

	public static final class Setup {
		public final String seedCode, slidersText;
		public final int challenges, difficulty, exotic;
		Setup( String seedCode, int challenges, int difficulty, int exotic, String slidersText ){
			this.seedCode = seedCode; this.challenges = challenges; this.difficulty = difficulty; this.exotic = exotic; this.slidersText = slidersText;
		}
	}

	//this week's settings from GET /v1/weekly-seed's weeklySeed, or null when they can't be played on this version
	public static Setup from( JsonValue weekly ){
		if (weekly == null || weekly.isNull()) return null;
		long seed;
		try { seed = Long.parseLong(weekly.getString("seed", "")); }
		catch (NumberFormatException e){ return null; }
		if (seed < 0 || seed >= DungeonSeed.TOTAL_SEEDS) return null;
		JsonValue r = weekly.get("ruleset");
		if (r == null) return null;
		JsonValue sl = r.get("sliders");
		CustomDungeonRules.Slider[] all = CustomDungeonRules.Slider.values();
		int[] values = new int[all.length];
		for (CustomDungeonRules.Slider s : all){
			if (sl == null || !sl.has(s.name())) return null;
			values[s.ordinal()] = sl.getInt(s.name());
		}
		CustomDungeonRules rules;
		try { rules = new CustomDungeonRules(values); }
		catch (RuntimeException outOfRange){ return null; }
		return new Setup(DungeonSeed.convertToCode(seed), r.getInt("challenges", 0), r.getInt("difficulty", 0), r.getInt("exotic", 0), rules.preferenceText());
	}

	public static void apply( Prefs p, Setup s ){
		if (p.saved().isEmpty() && !matches(p, s)){
			p.saved(String.join("\n", p.seed(), Integer.toString(p.challenges()), Integer.toString(p.difficulty()), Integer.toString(p.exotic()), p.sliders()));
		}
		p.seed(s.seedCode);
		p.challenges(s.challenges);
		p.difficulty(s.difficulty);
		p.exotic(s.exotic);
		p.sliders(s.slidersText);
	}

	public static boolean matches( Prefs p, Setup s ){
		return s.seedCode.equals(p.seed()) && s.challenges == p.challenges() && s.difficulty == p.difficulty() && s.exotic == p.exotic()
				&& s.slidersText.equals(p.sliders());
	}

	public static boolean canRestore( Prefs p ){
		return !p.saved().isEmpty();
	}

	public static void restore( Prefs p ){
		String[] v = p.saved().split("\n", -1);
		if (v.length != 5) { p.saved(""); return; }
		try {
			p.seed(v[0]);
			p.challenges(Integer.parseInt(v[1]));
			p.difficulty(Integer.parseInt(v[2]));
			p.exotic(Integer.parseInt(v[3]));
			p.sliders(v[4]);
		} catch (NumberFormatException ignored){
		}
		p.saved("");
	}
}
