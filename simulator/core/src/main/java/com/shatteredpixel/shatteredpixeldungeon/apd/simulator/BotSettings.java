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
		//a profile learned from the owner's own run logs; not usable until the owner has approved the profile
		new Def("playLikeChris", "Play like Chris", false, "On"),
	};

	//how the settings screen groups them: a heading, then the settings under it
	public static final String[][] GROUPS = {
		{"Exploring", "exploration", "hungryExploring", "wallSearch", "turnBudget"},
		{"Run choices", "subclass", "armorAbility", "talent1", "talent2", "talent3", "talent4"},
		{"Food and pace", "eating", "resting"},
		{"Combat", "retreat", "positioning", "ranged", "revenge"},
		{"Items", "itemUse", "identifying", "upgrades", "curseRisk"},
		{"Shops and gold", "shopping", "selling", "firstBag", "greed"},
		{"Risk", "traps", "quests"},
		{"Personality", "favorite", "superstition", "mistakes", "playLikeChris"},
	};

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
		StringBuilder b = new StringBuilder();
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
