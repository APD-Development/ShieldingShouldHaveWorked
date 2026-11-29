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

	//what each setting does, in a sentence or two: shown when its name is tapped on the settings page
	public static final java.util.Map<String, String> HELP = new java.util.HashMap<>();
	static {
		HELP.put("exploration", "How much of each floor the bot sees before it takes the stairs. Explorer sees everything it can reach safely, twice over. Diver goes for the stairs as soon as it knows where they are. Thorough, Normal and Hasty have no rule of their own yet and play as Auto. Auto: explores until nothing easy is left, then leaves.");
		HELP.put("hungryExploring", "What the bot does about exploring when it is hungry and has no food. Finish floor: carries on. Leave when starving or Leave when hungry: stops exploring and heads down.");
		HELP.put("wallSearch", "Searching for hidden doors. Never: no searching on purpose. Dead ends only: only at the end of corridors. Every room: beside every wall that has unexplored space behind it. It never searches on floor 1, on a boss floor, or beside a wall with nothing unknown behind it.");
		HELP.put("grass", "Tall grass. Only on the way: walks through grass only when it is on the route. Trample all of it: once the floor is explored, walks onto every tile of tall grass it can reach (dew and seeds drop from it).");
		HELP.put("turnBudget", "A limit on turns spent on one floor. Past it, the bot stops exploring and goes down. No limit: stays as long as its other settings say.");
		HELP.put("subclass", "Which subclass it picks after the second boss: the first or second offered, or a random one. Auto: the simulator's default pick.");
		HELP.put("armorAbility", "Which armor ability it picks after the fourth boss. Play like Chris picks one and never uses it.");
		HELP.put("talent1", "Which talents get the points in tier 1: the ones that add damage (Offense), protection (Defense) or everything else (Utility). Talents are sorted by their names and descriptions.");
		HELP.put("talent2", "The same choice for tier 2 talents.");
		HELP.put("talent3", "The same choice for tier 3 talents.");
		HELP.put("talent4", "The same choice for tier 4 talents.");
		HELP.put("eating", "When it eats. At Hungry: as soon as the game says hungry. At Starving: waits until starving, which wastes no food. Early: before hungry.");
		HELP.put("resting", "Resting to heal with no enemy near. To full or To half health, or Never. Resting costs turns, and turns cost food.");
		HELP.put("shopping", "What it buys in shops, from nothing to everything it can afford.");
		HELP.put("selling", "Selling to shopkeepers. Recorded only: the bot does not sell yet.");
		HELP.put("firstBag", "Which bag it buys first when a shop offers one.");
		HELP.put("greed", "Gold. Always: goes out of its way for every pile. Never: only takes what is on its route.");
		HELP.put("itemUse", "How freely it uses consumables. Hoarder keeps them for emergencies, Spender uses them as soon as they help.");
		HELP.put("identifying", "How it learns what unknown potions and scrolls are. Cautious tests them only when safe, Gambler tests them at once.");
		HELP.put("upgrades", "Where upgrade scrolls go. All into one: the item that is already ahead. Spread out: the item that is behind. Weapon first or Armor first. Play like Chris uses the proportions of his own runs instead.");
		HELP.put("retreat", "The health percentage at which it backs away from a fight it is losing.");
		HELP.put("positioning", "Where it likes to fight a group. Doorway and Corridor step into a narrow spot within three steps so fewer enemies reach it. Open fights where it stands.");
		HELP.put("ranged", "Thrown weapons and wands. Never, first thing in every fight, or only against dangerous enemies.");
		HELP.put("revenge", "Chasing an enemy that hurt it and ran. Recorded only: the bot does not act on this yet.");
		HELP.put("traps", "Visible traps. Avoid all, avoid the ones it knows are bad, or walk over them.");
		HELP.put("curseRisk", "Wearing gear it has not identified, which may be cursed.");
		HELP.put("favorite", "An item type it prefers: it is picked up first and gets upgrades first when Upgrades is on Auto.");
		HELP.put("superstition", "An item type it refuses to use until identified. Scrolls means it never reads an unknown scroll.");
		HELP.put("mistakes", "How often it makes a deliberate small mistake, the way a person does: a wasted turn, a worse target.");
		HELP.put("quests", "The Ghost, the Wandmaker, the Blacksmith and the Imp: ignored, only the easy ones, or all of them.");
		HELP.put("playLikeChris", "A profile built from the owner's own run logs and his answers. When it is on, it replaces every setting on this page, plays Aggressive and plays the Duelist. It also has rules no other bot has: the crystal rooms, the sacrificial altar, the room across the chasm, the jump below a weak floor, and where his upgrade scrolls go.");
	}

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
		{"My saved settings", "The values you stored with the row below. Tap to put them back.", "@load"},
		{"Save these as My saved settings", "Stores every value on this page as it is now, on this device.", "@save"},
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
			+ "favorite=Armor;superstition=None;positioning=Corridor;grass=Trample all of it";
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
			//the owner's own preset: one slot, kept in the simulator's settings on this device
			if (ps[2].equals("@save")){
				com.watabou.utils.GameSettings.put("apdsim_mypreset", encode());
				return true;
			}
			if (ps[2].equals("@load")){
				BotSettings saved = decode(com.watabou.utils.GameSettings.getString("apdsim_mypreset", ""));
				for (Def d : ALL) values.put(d.key, saved.get(d.key));
				return true;
			}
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
			if (ps[2].equals("*") || ps[2].startsWith("@")) continue;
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
