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

package com.shatteredpixel.shatteredpixeldungeon.apd.stats;

import java.util.ArrayList;
import java.util.List;

//The rows of a pick-one choice (GameFacts.PICK_ONE), shared by the live recording and the rebuild of old runs so both write the same thing.
//Pure: no game state.
public final class PickOne {

	private PickOne(){}

	//who offers the choice (the row's subject)
	public static final String GHOST = "Sad ghost", WANDMAKER = "Wandmaker", BLACKSMITH = "Blacksmith", IMP = "Imp", CATALYST = "Trinket catalyst";

	public static final String TAKEN = "taken", PASSED = "passed", BACKED_OUT = "backed out", NEVER_PICKED = "never picked";

	public static final String LIVE = "live", FROM_ITEMS = "rebuilt from recorded items", FROM_SEED = "rebuilt from the seed",
			NOT_REBUILT = "could not be rebuilt";

	//one option as it really was
	public static final class Option {
		public String cls = "";      //the item's true class, as ITEM_GENERATED writes it ("items.wands.WandOfFrost")
		public int level;
		public String enchant = "";  //the enchant or glyph class name, "" for none
		public String uid = "";      //the item's id when known (matching only, never written)

		public Option(){}

		public Option( String cls, int level, String enchant ){
			this.cls = cls == null ? "" : cls;
			this.level = level;
			this.enchant = enchant == null ? "" : enchant;
		}

		public String describe(){
			String n = RunUpgrade.readable(cls);
			StringBuilder b = new StringBuilder(n);
			b.append(level >= 0 ? " +" : " ").append(level);
			if (!enchant.isEmpty()) b.append(' ').append(enchant);
			return b.toString();
		}

		public boolean sameAs( Option o ){
			return o != null && cls.equals(o.cls) && level == o.level && enchant.equals(o.enchant);
		}

		//compact form kept in a save (Imp vault treasures): class|level|enchant
		public String encode(){
			return cls + "|" + level + "|" + enchant;
		}

		public static Option decode( String s ){
			if (s == null) return null;
			String[] p = s.split("\\|", -1);
			if (p.length < 3) return null;
			try {
				return new Option(p[0], Integer.parseInt(p[1]), p[2]);
			} catch (NumberFormatException e){
				return null;
			}
		}
	}

	//the name a row shows for an item class ("items.wands.WandOfFrost" -> "Wand of frost")
	public static String itemName( String cls ){
		return RunUpgrade.readable(cls);
	}

	public static String offered( List<Option> options ){
		StringBuilder b = new StringBuilder();
		for (Option o : options){
			if (b.length() > 0) b.append("; ");
			b.append(o.describe());
		}
		return b.toString();
	}

	//The rows of a choice that was made: the taken option (taken < 0: none was taken, every option is "never picked") and the passed ones.
	public static List<FactEvents.Observation> made( String giver, List<Option> options, int taken, String recorded, String note,
	                                                 long clock, int depth, int branch, int hero ){
		List<FactEvents.Observation> out = new ArrayList<>();
		String all = offered(options);
		for (int i = 0; i < options.size(); i++){
			Option o = options.get(i);
			String outcome = taken < 0 ? NEVER_PICKED : i == taken ? TAKEN : PASSED;
			out.add(row(giver, o, i + 1, options.size(), outcome, recorded, all, note, clock, depth, branch, hero));
		}
		return out;
	}

	//The player backed out: viewed is the option looked at and put back (-1: the whole window was closed).
	public static FactEvents.Observation backedOut( String giver, List<Option> options, int viewed, String recorded, long clock, int depth, int branch, int hero ){
		Option o = viewed >= 0 && viewed < options.size() ? options.get(viewed) : null;
		return row(giver, o, o == null ? 0 : viewed + 1, options.size(), BACKED_OUT, recorded, offered(options),
				o == null ? "closed without picking" : "looked at it and put it back", clock, depth, branch, hero);
	}

	//A choice that was made but whose options could not be rebuilt: only what the player received, never guessed options.
	public static FactEvents.Observation notRebuilt( String giver, Option received, String why, long clock, int depth, int branch, int hero ){
		return row(giver, received, 0, -1, TAKEN, NOT_REBUILT, "", why, clock, depth, branch, hero);
	}

	private static FactEvents.Observation row( String giver, Option o, int option, int count, String outcome, String recorded, String all, String note,
	                                           long clock, int depth, int branch, int hero ){
		long[] v = { o == null ? -1 : o.level, option, count, depth, branch, hero };
		String[] t = { o == null ? "" : RunUpgrade.readable(o.cls), o == null ? "" : o.enchant, outcome, recorded, all, note == null ? "" : note };
		return new FactEvents.Observation(GameFacts.PICK_ONE.key, giver, "", clock, v, t);
	}
}
