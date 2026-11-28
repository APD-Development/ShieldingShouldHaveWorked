package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import java.util.LinkedHashMap;
import java.util.Map;

//The bot's habit settings, next to play style and intelligence. Every setting has the value "Auto": the bot then does
//what it did before the setting existed (decided by play style and intelligence), so older results stay comparable.
//All of them are hand-written rules; nothing here is learned or trained inside the simulator.
//Each setting is a name and one of a fixed list of values, kept as text so a run's summary can list every one of them
//and the statistics can be split by any of them.
public final class BotSettings {

	public static final String AUTO = "Auto";

	//name, the values it can take (Auto first), and whether the bot acts on it yet
	public static final class Def {
		public final String key, title;
		public final String[] values;
		public final boolean built;
		Def(String key, String title, boolean built, String... values){
			this.key = key; this.title = title; this.built = built;
			this.values = new String[values.length + 1];
			this.values[0] = AUTO;
			System.arraycopy(values, 0, this.values, 1, values.length);
		}
	}

	public static final Def[] ALL = {
		//exploring
		new Def("exploration", "Exploration", true, "Explorer", "Thorough", "Normal", "Hasty", "Diver"),
		new Def("hungryExploring", "Hungry exploring", true, "Finish floor", "Leave when starving", "Leave when hungry"),
		new Def("wallSearch", "Wall search", true, "Never", "Dead ends only", "Every room"),
		new Def("grass", "Tall grass", true, "Only on the way", "Trample all of it"),
		//run choices
		new Def("subclass", "Subclass pick", true, "First", "Second", "Random"),
		new Def("armorAbility", "Armor ability pick", true, "First", "Second", "Third", "Random"),
		new Def("talent1", "Talent priority, tier 1", true, "Offense", "Defense", "Utility", "Random"),
		new Def("talent2", "Talent priority, tier 2", true, "Offense", "Defense", "Utility", "Random"),
		new Def("talent3", "Talent priority, tier 3", true, "Offense", "Defense", "Utility", "Random"),
		new Def("talent4", "Talent priority, tier 4", true, "Offense", "Defense", "Utility", "Random"),
		//food and pace
		new Def("eating", "Eating", true, "At Hungry", "At Starving", "Early"),
		new Def("resting", "Resting", true, "To full", "To half", "Never"),
		new Def("turnBudget", "Turn budget per floor", true, "200", "400", "600", "No limit"),
		//shops and gold
		new Def("shopping", "Shopping", true, "Nothing", "Healing only", "Best item", "Everything it can afford"),
		new Def("selling", "Selling", false, "Never", "Junk only", "Everything unused"),
		new Def("firstBag", "First bag bought", true, "Velvet pouch", "Scroll holder", "Potion bandolier", "Magical holster"),
		new Def("greed", "Greed", true, "Always", "Sometimes", "Never"),
		//resource habits
		new Def("itemUse", "Item use", true, "Hoarder", "Balanced", "Spender"),
		new Def("identifying", "Identifying", true, "Cautious", "Normal", "Gambler"),
		new Def("upgrades", "Upgrades", true, "All into one", "Spread out", "Weapon first", "Armor first"),
		//combat habits
		new Def("retreat", "Retreat threshold", true, "20", "40", "60"),
		new Def("positioning", "Fight positioning", true, "Doorway", "Corridor", "Open"),
		new Def("ranged", "Ranged use", true, "Never", "Throws first", "Dangerous enemies only"),
		new Def("revenge", "Revenge", false, "Chases", "Ignores"),
		//risk habits
		new Def("traps", "Traps and hazards", true, "Avoid all", "Avoid known", "Ignore"),
		new Def("curseRisk", "Curse risk", true, "Never equip unknown", "Equip if it looks better", "Equip anything"),
		//personality and human imitation
		new Def("favorite", "Favorite item type", true, "Weapons", "Armor", "Wands", "Rings", "Artifacts", "Missiles"),
		new Def("superstition", "Superstition", true, "None", "Scrolls", "Potions", "Wands", "Rings", "Artifacts"),
		new Def("mistakes", "Mistake rate", true, "0%", "5%", "10%", "15%", "20%"),
		new Def("quests", "Quests and side content", true, "Ignore", "Easy ones", "All"),
		//a profile learned from the owner's own run logs (see CHRIS below); when On it replaces every other habit setting
		new Def("playLikeChris", "Play like Chris", true, "On"),
	};

	//how the settings screen groups them: a heading, then the settings under it
	public static final String[][] GROUPS = {
		{"Exploring", "exploration", "hungryExploring", "wallSearch", "grass", "turnBudget"},
		{"Run choices", "subclass", "armorAbility", "talent1", "talent2", "talent3", "talent4"},
		{"Food and pace", "eating", "resting"},
		{"Combat", "retreat", "positioning", "ranged", "revenge"},
		{"Items", "itemUse", "identifying", "upgrades", "curseRisk"},
		{"Shops and gold", "shopping", "selling", "firstBag", "greed"},
		{"Risk", "traps", "quests"},
		{"Personality", "favorite", "superstition", "mistakes", "playLikeChris"},
	};

	//Presets: one tap sets every setting. Each is a name, a line saying what it is, and the settings it changes;
	//everything it does not name goes back to Auto. "Chaos" has no list: every setting gets a random value.
	public static final String[][] PRESETS = {
		{"Everything Auto", "The bot as it was before settings existed.", ""},
		{"Most efficient", "Wastes nothing: explores, searches little, fights from corridors, buys the one best thing, no mistakes.",
			"hungryExploring=Leave when starving;wallSearch=Dead ends only;turnBudget=600;eating=At Hungry;resting=To half;retreat=40;"
			+ "positioning=Corridor;ranged=Dangerous enemies only;itemUse=Balanced;identifying=Normal;upgrades=All into one;"
			+ "curseRisk=Never equip unknown;shopping=Best item;greed=Sometimes;traps=Avoid all;quests=Easy ones;mistakes=0%"},
		{"Average", "A middling player: default habits and the odd slip.", "mistakes=5%;quests=Easy ones"},
		{"Least efficient", "Does everything the slow way: sees and searches it all, hoards, spreads upgrades, fights in the open, slips a lot.",
			"exploration=Explorer;hungryExploring=Finish floor;wallSearch=Every room;turnBudget=No limit;eating=Early;resting=To full;"
			+ "retreat=60;positioning=Open;ranged=Never;itemUse=Hoarder;identifying=Cautious;upgrades=Spread out;curseRisk=Equip anything;"
			+ "shopping=Everything it can afford;greed=Always;traps=Ignore;quests=All;mistakes=20%"},
		{"Speedrunner", "Stairs first: dives, never searches, never rests, skips quests and gold.",
			"exploration=Diver;hungryExploring=Leave when hungry;wallSearch=Never;turnBudget=200;resting=Never;retreat=20;"
			+ "shopping=Healing only;greed=Never;quests=Ignore;itemUse=Spender;ranged=Throws first"},
		{"Completionist", "Leaves nothing behind: every tile, every wall, every quest, every coin.",
			"exploration=Explorer;hungryExploring=Leave when starving;wallSearch=Every room;turnBudget=No limit;quests=All;"
			+ "shopping=Everything it can afford;greed=Always;resting=To full;eating=At Hungry"},
		{"Careful", "Plays not to die: backs off early, rests to full, trusts nothing unidentified.",
			"retreat=60;resting=To full;traps=Avoid all;curseRisk=Never equip unknown;identifying=Cautious;positioning=Doorway;"
			+ "ranged=Throws first;eating=Early;hungryExploring=Leave when hungry;itemUse=Balanced"},
		{"Daredevil", "Plays to win fast or die: never backs off, never rests, tries everything on.",
			"retreat=20;resting=Never;traps=Ignore;curseRisk=Equip anything;identifying=Gambler;positioning=Open;itemUse=Spender;"
			+ "eating=At Starving;mistakes=10%"},
		{"Hoarder", "Keeps everything for later: saves consumables, picks up all gold, buys bags first.",
			"itemUse=Hoarder;identifying=Cautious;greed=Always;firstBag=Potion bandolier;shopping=Best item;upgrades=Spread out"},
		{"Chaos", "Every setting gets a random value. Tap again for a new roll.", "*"},
	};

	//Play like Chris: the owner's own values for every setting, as he sent them on 28 Nov 2026, updated list (the list "Your values
	//for every S4 bot setting"). Measured from his 118 logged runs: class Duelist, subclass First (Champion 14 of 16),
	//armor ability Third (Feint, 2 picks only), talents Utility / Offense / Offense, upgrades Spread out (372 upgrades: weapons 105, armor 102, artifacts 102, rings 63), item use
	//Spender, identifying Normal, retreat 20 (he heals at about 12 percent), resting Never (394 rest turns in 118 runs),
	//eating At Starving, quests All, shopping Everything it can afford, selling Everything unused, superstition None.
	//From him directly: Explorer, Finish floor. Guesses in that list: play style Aggressive, wall search Every room,
	//curse risk, ranged use, turn budget, favorite item type Armor.
	//Fight positioning Corridor: his own words on seeing the bot fight two snakes in the open ("I would've gone to the
	//left and killed 1 snake, then went down through the door to kill the other").
	//Not answered yet, so left on Auto: talent tier 4, first bag (bandolier and holster tied), revenge, traps and
	//hazards, greed, mistake rate. Selling is set but the bot cannot sell yet.
	public static final String CHRIS = "exploration=Explorer;hungryExploring=Finish floor;wallSearch=Every room;turnBudget=No limit;"
			+ "subclass=First;armorAbility=Third;talent1=Utility;talent2=Offense;talent3=Offense;upgrades=Spread out;"
			+ "curseRisk=Equip if it looks better;itemUse=Spender;identifying=Cautious;greed=Always;retreat=20;ranged=Dangerous enemies only;"
			+ "resting=Never;eating=At Starving;quests=All;shopping=Everything it can afford;selling=Everything unused;"
			+ "favorite=Armor;superstition=Scrolls;positioning=Corridor;grass=Trample all of it";
	//with the class left on "Rotate all" he plays the Duelist; his play style is Aggressive
	public static final String CHRIS_CLASS = "DUELIST";
	public static final String CHRIS_PLAY_STYLE = "AGGRESSIVE";

	//the settings a run actually plays with: the profile when Play like Chris is On, otherwise these
	public BotSettings effective(){
		if (!is("playLikeChris", "On")) return this;
		BotSettings c = decode(CHRIS);
		c.values.put("playLikeChris", "On");
		return c;
	}

	//sets everything from a preset; returns false if there is no preset of that name
	public boolean applyPreset(String name, java.util.Random rng){
		for (String[] ps : PRESETS){
			if (!ps[0].equalsIgnoreCase(name)) continue;
			for (Def d : ALL) values.put(d.key, AUTO);
			if (ps[2].equals("*")){
				//Play like Chris is left alone (it is a profile of its own), and so are settings the bot does not act on yet
				for (Def d : ALL) if (d.built) values.put(d.key, d.values[rng.nextInt(d.values.length)]);
			} else {
				for (String part : ps[2].split(";")){
					int eq = part.indexOf('=');
					if (eq > 0) set(part.substring(0, eq), part.substring(eq + 1));
				}
			}
			return true;
		}
		return false;
	}

	//the preset these values are exactly, or "Custom"
	public String presetName(){
		String mine = encode();
		for (String[] ps : PRESETS){
			if (ps[2].equals("*")) continue;
			BotSettings b = new BotSettings();
			b.applyPreset(ps[0], null);
			if (b.encode().equals(mine)) return ps[0];
		}
		return "Custom";
	}

	private final Map<String, String> values = new LinkedHashMap<>();

	public BotSettings(){
		for (Def d : ALL) values.put(d.key, AUTO);
	}

	public static Def def(String key){
		for (Def d : ALL) if (d.key.equals(key)) return d;
		return null;
	}

	public String get(String key){
		String v = values.get(key);
		return v == null ? AUTO : v;
	}

	public boolean is(String key, String value){ return get(key).equals(value); }
	public boolean auto(String key){ return get(key).equals(AUTO); }

	//sets a value if the setting exists and the value is one of its choices (letter case and spaces do not matter)
	public boolean set(String key, String value){
		Def d = def(key);
		if (d == null || value == null) return false;
		String want = value.replaceAll("[^A-Za-z0-9%]", "").toLowerCase(java.util.Locale.ROOT);
		for (String v : d.values){
			if (v.replaceAll("[^A-Za-z0-9%]", "").toLowerCase(java.util.Locale.ROOT).equals(want)){ values.put(key, v); return true; }
		}
		return false;
	}

	public void cycle(String key){
		Def d = def(key);
		if (d == null) return;
		String now = get(key);
		for (int i = 0; i < d.values.length; i++){
			if (d.values[i].equals(now)){ values.put(key, d.values[(i + 1) % d.values.length]); return; }
		}
		values.put(key, AUTO);
	}

	//"key=value;key=value", only the settings that are not Auto (an empty text is all Auto)
	public String encode(){
		StringBuilder b = new StringBuilder();
		for (Def d : ALL){
			if (auto(d.key)) continue;
			if (b.length() > 0) b.append(';');
			b.append(d.key).append('=').append(get(d.key));
		}
		return b.toString();
	}

	public static BotSettings decode(String text){
		BotSettings s = new BotSettings();
		if (text == null) return s;
		for (String part : text.split("[;,]")){
			int eq = part.indexOf('=');
			if (eq > 0) s.set(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
		}
		return s;
	}

	//every setting with its value, for the run summary (so the statistics can be split by any setting)
	public String describe(){
		StringBuilder b = new StringBuilder("preset=" + (is("playLikeChris", "On") ? "Play like Chris" : presetName()));
		for (Def d : ALL){
			if (b.length() > 0) b.append(", ");
			b.append(d.key).append('=').append(get(d.key));
		}
		return b.toString();
	}

	public int number(String key, int ifAuto){
		String v = get(key).replaceAll("[^0-9]", "");
		return v.isEmpty() ? ifAuto : Integer.parseInt(v);
	}
}
