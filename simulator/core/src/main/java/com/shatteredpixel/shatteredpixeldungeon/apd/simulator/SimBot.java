package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.NPC;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Ankh;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ClassArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.PotionOfCorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfExperience;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLiquidFlame;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfParalyticGas;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.watabou.utils.PathFinder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

//The bot's decisions. Every action goes through the same calls a player's tap or menu choice makes:
//hero.handle(cell) for moving/attacking/opening/talking, item.execute(hero, action) for item menus, hero.rest/search,
//hero.upgradeTalent for the talent screen. It never edits game state directly.
final class SimBot {

	final Random rng;
	private final Map<String, Integer> attempts = new HashMap<>();
	private final Set<Integer> doneFrontier = new HashSet<>();
	private final Set<Integer> searchedSpots = new HashSet<>();
	private final Map<Integer, Float> npcTalkedAt = new HashMap<>();
	private int levelKey = Integer.MIN_VALUE;
	private int restsThisFloor, searchesThisFloor;
	private long restTurnsThisFloor, restStartTurn = -1;
	private int idleThisFloor, desperation;
	//a piranha was seen on this floor: its water stays off limits even when it is out of sight
	private boolean piranhaFloor;
	//the most health a single fight on this floor was judged to cost (Smart and better rest up to it)
	private float floorFightCost;
	private int lastSeenHP = -1;
	private float noRestUntil = -1;
	private boolean[] piranhaWater;
	//goals are kept until reached or no longer valid, so the bot does not flip between two equally near targets
	private int searchGoal = -1, exploreGoal = -1;
	float floorStartTurn;
	int focusCell = -1;
	String lastProblem = "";

	final SimProfile.Aggression aggression;
	final SimProfile.Intelligence intelligence;
	//what the settings mean for play (all hand-written rules)
	final float healAt, backOffAt, tryUnknownChance;
	//rest only below this share of health, and at most this many turns per floor
	final float restBelow;
	final int restBudget;
	final boolean fullExplore, dive, optionalFights, avoidKnownTraps, wearUnidentified;
	//the habit settings; "Auto" leaves the value play style and intelligence gave above
	final BotSettings habits;
	//never relax the trap rule, even when the careful rules are being loosened (Traps: Avoid all)
	private final boolean neverRelaxTraps;
	//rest by single waits and stop at this share of health (Resting: To half); 0 = rest the game's way, until healed
	private final float restStopAt;
	//chance that a decision is a sloppy move instead (Mistake rate)
	private final float mistakeChance;

	SimBot(long seed, SimProfile.Aggression aggression, SimProfile.Intelligence intelligence){
		this(seed, aggression, intelligence, new BotSettings());
	}

	SimBot(long seed, SimProfile.Aggression aggression, SimProfile.Intelligence intelligence, BotSettings habits){
		rng = new Random(seed);
		FightJudge.reset();
		FightJudge.enabled = !SimRuntime.forcedNoJudge;
		this.aggression = aggression;
		this.intelligence = intelligence;
		this.habits = habits == null ? new BotSettings() : habits;
		float healAt, backOffAt, tryUnknownChance, restBelow;
		int restBudget;
		boolean fullExplore, dive, optionalFights, wearUnidentified;
		switch (aggression){
			case CAUTIOUS:   healAt = 0.50f; backOffAt = 0.40f; tryUnknownChance = 0.15f; fullExplore = true;  dive = false; optionalFights = false; wearUnidentified = false; break;
			case AGGRESSIVE: healAt = 0.25f; backOffAt = 0f;    tryUnknownChance = 0.85f; fullExplore = false; dive = false; optionalFights = true;  wearUnidentified = true;  break;
			case RECKLESS:   healAt = 0.12f; backOffAt = 0f;    tryUnknownChance = 1.00f; fullExplore = false; dive = true;  optionalFights = true;  wearUnidentified = true;  break;
			default:         healAt = 0.35f; backOffAt = 0.20f; tryUnknownChance = 0.50f; fullExplore = true;  dive = false; optionalFights = true;  wearUnidentified = false; break;
		}
		boolean avoidKnownTraps = intelligence != SimProfile.Intelligence.CLUELESS;
		switch (aggression){
			case CAUTIOUS:   restBelow = 0.70f; restBudget = 250; break;
			case AGGRESSIVE: restBelow = 0.30f; restBudget = 80;  break;
			case RECKLESS:   restBelow = 0f;    restBudget = 0;   break;
			default:         restBelow = 0.50f; restBudget = 150; break;
		}
		//---- habit settings: anything not Auto replaces the value above
		BotSettings hb = this.habits;
		float restStopAt = 0f;
		if (hb.is("resting", "To full")){ restBelow = 0.95f; restBudget = Math.max(restBudget, 900); }
		else if (hb.is("resting", "To half")){ restBelow = 0.50f; restBudget = Math.max(restBudget, 400); restStopAt = 0.50f; }
		else if (hb.is("resting", "Never")){ restBelow = 0f; restBudget = 0; }
		if (!hb.auto("retreat")) backOffAt = hb.number("retreat", 20) / 100f;
		if (hb.is("identifying", "Cautious")) tryUnknownChance = 0.15f;
		else if (hb.is("identifying", "Normal")) tryUnknownChance = 0.50f;
		else if (hb.is("identifying", "Gambler")) tryUnknownChance = 1.00f;
		if (hb.is("curseRisk", "Never equip unknown")) wearUnidentified = false;
		else if (hb.is("curseRisk", "Equip if it looks better") || hb.is("curseRisk", "Equip anything")) wearUnidentified = true;
		boolean neverRelax = false;
		if (hb.is("traps", "Avoid all")){ avoidKnownTraps = true; neverRelax = true; }
		else if (hb.is("traps", "Avoid known")) avoidKnownTraps = true;
		else if (hb.is("traps", "Ignore")) avoidKnownTraps = false;
		this.healAt = healAt; this.backOffAt = backOffAt; this.tryUnknownChance = tryUnknownChance;
		this.restBelow = restBelow; this.restBudget = restBudget; this.restStopAt = restStopAt;
		this.fullExplore = fullExplore; this.dive = dive; this.optionalFights = optionalFights;
		this.avoidKnownTraps = avoidKnownTraps; this.wearUnidentified = wearUnidentified; this.neverRelaxTraps = neverRelax;
		this.mistakeChance = hb.number("mistakes", 0) / 100f;
	}

	//---- what the run summary records about exploring and the run (see SimRuntime) --------------------------------
	//percent of each floor's walkable ground seen when the hero left it (floor number, percent), in the order visited
	final List<int[]> seenPerFloor = new ArrayList<>();
	//why the bot stopped exploring each floor it left ("explored", "hungry", "turn budget", "diver", ...)
	final List<String> leftBecause = new ArrayList<>();
	int itemsLeftBehind, searchesOnPurpose, enemiesSeen, damageDealt;
	//tall grass: tiles of it the hero walked onto, and tiles of it seen and still standing when each floor was left
	int grassWalked, grassLeft;
	private int floorGrassNow;
	private final Set<Integer> seenEnemyIds = new HashSet<>();
	private final Map<Integer, Integer> enemyHp = new HashMap<>();
	int floorSeenNow = -1;
	private int floorLeftNow, floorDepthNow = -1, statTick;
	private String whyLeaving = "";

	//a last fresh look before the run's final floor is recorded (the hero may be dead: nothing here needs it alive)
	void trackFloorNow(){
		//not once the hero is dead: what the hero carried is then lying on the floor and would be counted as left behind
		try { if (level() != null && hero() != null && hero().isAlive()) trackFloor(true); } catch (Throwable ignored){}
	}

	//called every decision: keeps the current floor's numbers fresh, so they are right whichever way the floor is left
	private void trackFloor(boolean force){
		for (Mob m : level().mobs){
			if (m == null || m.alignment != Char.Alignment.ENEMY || m.pos < 0 || m.pos >= level().length()) continue;
			if (level().heroFOV[m.pos] && m.isAlive() && seenEnemyIds.add(m.id())) enemiesSeen++;
			Integer before = enemyHp.get(m.id());
			if (before != null && m.HP < before) damageDealt += before - m.HP;
			enemyHp.put(m.id(), m.HP);
		}
		if (!force && ++statTick % 15 != 0) return;
		floorSeenNow = exploredPercent();
		floorDepthNow = Dungeon.depth;
		int left = 0;
		List<String> names = new ArrayList<>();
		for (com.shatteredpixel.shatteredpixeldungeon.items.Heap heap : level().heaps.valueList()){
			if (heap != null && heap.seen && heap.type == com.shatteredpixel.shatteredpixeldungeon.items.Heap.Type.HEAP){
				left += heap.items.size();
				if (names.size() < 12) names.add(nameOf(heap.peek()) + " (" + whyNotTaken(heap) + ")");
			}
		}
		floorLeftNow = left;
		floorLeftNames = names;
		int grass = 0;
		for (int c = 0; c < level().length(); c++){
			if ((level().map[c] == Terrain.HIGH_GRASS || level().map[c] == Terrain.FURROWED_GRASS) && (level().visited[c] || level().mapped[c])) grass++;
		}
		floorGrassNow = grass;
	}

	//the floor just left (or the last floor of the run) goes into the record, always with the real reason
	void closeFloor(){ closeFloor(null); }

	//endOfRun: how the run ended, when this is its last floor (death, stopped, skipped, stuck)
	void closeFloor(String endOfRun){
		if (floorDepthNow < 0) return;
		seenPerFloor.add(new int[]{floorDepthNow, floorSeenNow});
		String why = endOfRun != null ? "run ended here: " + endOfRun
				: !whyLeaving.isEmpty() ? whyLeaving
				: tookStairs ? "took the stairs"
				: "fell or was moved off the floor (a chasm, a trap or a teleport), not by its own choice";
		leftBecause.add(why.replace(',', ';'));
		itemsLeftBehind += floorLeftNow;
		for (String n : floorLeftNames) if (leftNames.size() < 40) leftNames.add("F" + floorDepthNow + " " + n);
		grassLeft += floorGrassNow;
		floorDepthNow = -1;
		whyLeaving = "";
		tookStairs = false;
		enemyHp.clear();
	}

	private boolean tookStairs;
	private float fledAt = -1;
	//what was seen and left on the floor, by name and why the bot did not take it
	final List<String> leftNames = new ArrayList<>();
	private List<String> floorLeftNames = new ArrayList<>();

	//why an item the hero has seen is still lying there
	private String whyNotTaken(com.shatteredpixel.shatteredpixeldungeon.items.Heap heap){
		Item top = heap.peek();
		if (top instanceof com.shatteredpixel.shatteredpixeldungeon.items.journal.Guidebook
				|| top instanceof com.shatteredpixel.shatteredpixeldungeon.items.journal.GuidePage) return "guidebook page, never taken by the simulator";
		if (piranhaWater != null && nearDeepWater(heap.pos)) return "beside piranha water";
		if (attempts.getOrDefault("heap" + heap.pos + ":" + heap.size(), 0) >= 3) return "tried three times and could not pick it up";
		SimNav n = nav(false);
		if (!n.reachable(heap.pos)) return "no safe way to reach it";
		return "not fetched yet when the floor was left";
	}

	String seenSummary(){
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < seenPerFloor.size(); i++){
			if (b.length() > 0) b.append(' ');
			b.append('F').append(seenPerFloor.get(i)[0]).append(':').append(seenPerFloor.get(i)[1]).append('%');
		}
		return b.toString();
	}

	String exploration(){
		String e = habits.get("exploration");
		if (!e.equals(BotSettings.AUTO)) return e;
		return "Auto";
	}

	boolean smart(){ return intelligence.ordinal() >= SimProfile.Intelligence.SMART.ordinal(); }
	boolean clueless(){ return intelligence == SimProfile.Intelligence.CLUELESS; }

	//cells the game refused to let the hero step onto this floor (the move took no time and the hero stayed put)
	private final Set<Integer> refused = new HashSet<>();
	private int lastStepFrom = -1, lastStepTo = -1;
	private float lastStepTime = -1;

	private SimNav nav(boolean throughMobs){
		//the sentry's room is a side room with a prize, never the way on: only Reckless and Clueless bots go in
		SimNav.avoidSentries = !clueless() && aggression != SimProfile.Aggression.RECKLESS;
		SimNav.avoidWater = desperation < 1;
		SimNav.keepOutOfPiranhaWater = desperation < 3;
		SimNav.piranhaWater = piranhaWater;
		SimNav n = new SimNav(level(), hero().pos, throughMobs, avoidKnownTraps && (desperation < 2 || neverRelaxTraps), refused);
		n.careful = avoidKnownTraps;
		return n;
	}

	private Hero hero(){ return Dungeon.hero; }
	private Level level(){ return Dungeon.level; }

	//what the hero carried when first reaching floor 5 (the first boss), for the run summary
	String gearAtFirstBoss = "";

	//weapon, armor, strength and what is still unused in the pack, in one line
	static String gearSummary(){
		Hero h = Dungeon.hero;
		if (h == null) return "";
		StringBuilder b = new StringBuilder();
		Item w = h.belongings.weapon(), a = h.belongings.armor();
		b.append("weapon ").append(w == null ? "none" : nameOf(w) + (w instanceof MeleeWeapon ? " T" + ((MeleeWeapon) w).tier : "") + " +" + w.level());
		b.append(", armor ").append(a == null ? "none" : nameOf(a) + " T" + ((Armor) a).tier + " +" + a.level());
		b.append(", STR ").append(h.STR()).append(", level ").append(h.lvl);
		int weapons = 0, armors = 0, upgrades = 0, unknownPotions = 0, unknownScrolls = 0, healing = 0;
		for (Item i : h.belongings){
			if (i.isEquipped(h)) continue;
			if (i instanceof MeleeWeapon) weapons++;
			else if (i instanceof Armor) armors++;
			else if (i instanceof ScrollOfUpgrade && ((Scroll) i).isKnown()) upgrades += i.quantity();
			else if (i instanceof PotionOfHealing && ((Potion) i).isKnown()) healing += i.quantity();
			else if (i instanceof Potion && !((Potion) i).isKnown()) unknownPotions += i.quantity();
			else if (i instanceof Scroll && !((Scroll) i).isKnown()) unknownScrolls += i.quantity();
		}
		b.append(", in pack: ").append(weapons).append(" weapons, ").append(armors).append(" armors, ").append(upgrades).append(" upgrade scrolls, ")
				.append(healing).append(" healing, ").append(unknownPotions).append(" unknown potions, ").append(unknownScrolls).append(" unknown scrolls");
		return b.toString();
	}

	private void newFloorCheck(){
		int key = Dungeon.depth * 100 + Dungeon.branch;
		if (key != levelKey){
			closeFloor();
			if (Dungeon.depth == 5 && gearAtFirstBoss.isEmpty()) gearAtFirstBoss = gearSummary();
			levelKey = key;
			attempts.clear();
			doneFrontier.clear();
			searchedSpots.clear();
			npcTalkedAt.clear();
			refused.clear();
			bannedGoals.clear();
			restsThisFloor = 0;
			restTurnsThisFloor = 0;
			idleThisFloor = 0;
			desperation = 0;
			piranhaFloor = false;
			piranhaWater = null;
			doorwaySpot = -1;
			floorFightCost = 0;
			restStartTurn = -1;
			searchesThisFloor = 0;
			secretSearches = 0;
			altarWaited = 0;
			chrisRestTurns = 0;
			shortBans.clear();
			checkedWalls.clear();
			secretSpots.clear();
			explorerSecondPass = false;
			searchGoal = exploreGoal = -1;
			floorStartTurn = Actor.now();
		}
	}

	private boolean tried(String what, int limit){
		int n = attempts.getOrDefault(what, 0);
		if (n >= limit) return true;
		attempts.put(what, n + 1);
		return false;
	}

	static String cell(int c){
		if (Dungeon.level == null) return String.valueOf(c);
		return "(" + (c % Dungeon.level.width()) + "," + (c / Dungeon.level.width()) + ")";
	}

	static String nameOf(Object o){
		try {
			if (o instanceof Item) return ((Item) o).name();
			if (o instanceof Char) return ((Char) o).name();
		} catch (Throwable ignored){}
		return o == null ? "nothing" : o.getClass().getSimpleName();
	}

	//---- what the hero can see -------------------------------------------------------------------------------

	List<Mob> hostiles(){
		List<Mob> out = new ArrayList<>();
		for (Mob m : level().mobs.toArray(new Mob[0])){
			if (m == null || !m.isAlive() || m.alignment != Char.Alignment.ENEMY) continue;
			if (m instanceof NPC) continue;
			if (m.pos < 0 || m.pos >= level().length() || !level().heroFOV[m.pos]) continue;
			if (m.invisible > 0) continue;
			//passive enemies (statues) are an optional fight: only bold simulators start it
			//(walking past one does not wake it, so being next to it is no reason to start)
			//(Play like Chris kills every monster on a floor, statues included, until about floor 21)
			boolean everyFight = habits.is("playLikeChris", "On") && Dungeon.depth < 21;
			//...when the gear allows: a statue is only woken if the fight should cost under 35 percent of the health left
			//(at 60 percent statues still killed 20 runs in 240)
			if (m.state == m.PASSIVE && everyFight && (x("statue") || FightJudge.enabled && FightJudge.judge(m).cost >= hero().HP * 0.35f)) continue;
			if (m.state == m.PASSIVE && !everyFight
					&& !(optionalFights && aggression.ordinal() >= SimProfile.Aggression.AGGRESSIVE.ordinal())) continue;
			if (m instanceof Mimic && m.alignment != Char.Alignment.ENEMY) continue;
			//a red sentry cannot be killed and only fires at whoever stands on its room's floor: nothing to fight,
			//the bot just keeps off that floor (a Clueless bot walks in)
			if (m instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SentryRoom.Sentry && !clueless()) continue;
			//the Great Crab blocks every hit from whoever it is chasing and walks slowly: a fight the hero can't win head on,
			//so anyone but a Clueless bot keeps moving instead of trading blows with it
			if (m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GreatCrab && !clueless() && !everyFight) continue;
			//a piranha in water can't be reached; only fight it when it is right next to the hero
			if (m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Piranha && !clueless() && !Dungeon.level.adjacent(m.pos, hero().pos)) continue;
			out.add(m);
		}
		out.sort(Comparator.comparingInt((Mob m) -> level().distance(hero().pos, m.pos)).thenComparingInt(m -> m.pos));
		return out;
	}

	private <T extends Item> T find(Class<T> c){
		for (Item i : hero().belongings){
			if (c.isInstance(i)) return c.cast(i);
		}
		return null;
	}

	private List<Item> items(){
		List<Item> out = new ArrayList<>();
		for (Item i : hero().belongings) if (!(i instanceof Bag)) out.add(i);
		return out;
	}

	private boolean has(Item i, String action){
		try { return i.actions(hero()).contains(action); } catch (Throwable t){ return false; }
	}

	private Item lastUsed;

	private String use(Item i, String action){
		lastUsed = i;
		i.execute(hero(), action);
		return action.toLowerCase() + " " + nameOf(i);
	}

	private String tap(int cell, String what){
		hero().handle(cell);
		hero().next();
		return what + " " + cell(cell);
	}

	//pacing between two tiles: see stepToward
	private final Map<String, Float> shortBans = new HashMap<>();
	private int prevStepFrom = -1, flips;
	private String prevKind = "";
	private float prevStepTime = -99;
	//goals the bot was caught going round in circles for on this floor
	private final Set<String> bannedGoals = new HashSet<>();
	private String lastGoal = "";

	private String stepToward(SimNav nav, int target, String why){
		String goal = why.replaceAll("[0-9]", "") + "@" + target;
		if (bannedGoals.contains(goal)) return null;
		int step = nav.firstStep(target);
		if (step < 0) return null;
		headingFor = target;
		//Two rules pulling opposite ways (to a door and out of its gas, to a dewdrop and to a slime) made the hero pace
		//between two tiles, 40 steps at a time before the old check caught it. Now: a step straight back to the tile
		//just left, for a different reason than the last step, is a flip. On the third flip in a row one of the two
		//reasons is set aside for 25 turns: the ordinary one if the other is getting out of danger, else the newer one.
		String kind = why.replaceAll("[0-9]", "");
		Float setAside = shortBans.get(kind);
		if (setAside != null && Actor.now() < setAside) return null;
		if (step == prevStepFrom && !kind.equals(prevKind) && Actor.now() - prevStepTime <= 4){
			if (++flips >= 3){
				flips = 0;
				boolean escaping = kind.startsWith("out of") || kind.startsWith("away from") || kind.startsWith("into water") || kind.startsWith("escape") || kind.startsWith("to bare floor");
				if (escaping) shortBans.put(prevKind, Actor.now() + 25);
				else { shortBans.put(kind, Actor.now() + 25); return null; }
			}
		} else if (step != prevStepFrom) flips = 0;
		prevStepFrom = hero().pos;
		prevKind = kind;
		prevStepTime = Actor.now();
		//never step from a safe tile to one a piranha can bite (not Clueless; lifted only as the very last resort)
		if (!clueless() && desperation < 3 && piranhaWater != null && nearDeepWater(step) && !nearDeepWater(hero().pos)){
			bannedGoals.add(goal);
			return null;
		}
		lastGoal = goal;
		if (level().map[step] == Terrain.HIGH_GRASS || level().map[step] == Terrain.FURROWED_GRASS) grassWalked++;
		//only runs of consecutive moves count towards walking in circles (fighting or resting in place is fine)
		lastWasMove = true;
		recent.addLast(hero().pos);
		while (recent.size() > 40) recent.removeFirst();
		lastStepFrom = hero().pos;
		lastStepTo = step;
		lastStepTime = Actor.now();
		return tap(step, "move (" + why + ") to");
	}

	//---- the decision ----------------------------------------------------------------------------------------

	//Called when it is the hero's turn and nothing is waiting for an answer. Returns what was done, or null.
	//recent positions, to notice walking back and forth between a couple of cells
	private final java.util.ArrayDeque<Integer> recent = new java.util.ArrayDeque<>();
	String oscillation = null;
	private boolean lastWasMove;

	//---- searching the ground after a hidden trap ------------------------------------------------------------------
	private final Set<Integer> trapsSeenBefore = new HashSet<>();   //traps that were in plain sight before the hero got there
	private final Set<Integer> groundSearched = new HashSet<>();
	private int trapAlertSteps, trapSearchesThisFloor, trapFloor = -1;

	//called every decision, before anything else: notes traps in view, and notices one going off that was not
	private void watchTraps(){
		if (trapFloor != Dungeon.depth){
			trapFloor = Dungeon.depth;
			trapsSeenBefore.clear(); groundSearched.clear(); trapSearchesThisFloor = 0;
			//the game says so when a floor has many more traps than usual
			trapAlertSteps = level().feeling == Level.Feeling.TRAPS ? 40 : 0;
		}
		com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap here = level().traps.get(hero().pos);
		if (here != null && !here.active && !trapsSeenBefore.contains(hero().pos)){
			trapsSeenBefore.add(hero().pos);
			trapAlertSteps = Math.max(trapAlertSteps, 14);
		}
		for (int c = 0; c < level().length(); c++){
			if (!level().heroFOV[c]) continue;
			com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap t = level().traps.get(c);
			if (t != null && t.visible) trapsSeenBefore.add(c);
		}
	}

	private String searchGroundForTraps(){
		if (clueless() || x("notrapsearch") || trapAlertSteps <= 0 || trapSearchesThisFloor >= 12) return null;
		Hero h = hero();
		Hunger hg = h.buff(Hunger.class);
		if (hg != null && hg.isStarving()) return null;   //each search costs food
		trapAlertSteps--;
		//one search covers the tiles next to the hero: search again only after moving two tiles from the last one
		for (int c : groundSearched) if (level().distance(c, h.pos) <= 1) return null;
		groundSearched.add(h.pos);
		trapSearchesThisFloor++;
		searchesOnPurpose++;
		searchCounts.put(h.pos, searchCounts.getOrDefault(h.pos, 0) + 1);
		h.search(true);
		return "search the ground for more traps (" + (level().feeling == Level.Feeling.TRAPS ? "this floor is full of them" : "a hidden one just went off") + ")";
	}

	//for the map overlays: tiles walked on and spots searched on this floor, and where the bot is heading
	final Set<Integer> walkedCells = new HashSet<>();
	final Map<Integer, Integer> searchCounts = new HashMap<>();
	private int headingFor = -1, countedFloor = -1;
	List<Integer> plannedPath(){
		List<Integer> path = new ArrayList<>();
		try {
			if (headingFor < 0 || hero() == null) return path;
			SimNav n = nav(false);
			if (!n.reachable(headingFor)) return path;
			int c = headingFor, guard = 0;
			while (c != n.origin && guard++ < 2000){ path.add(0, c); c = n.from[c]; }
		} catch (Throwable ignored){}
		return path;
	}

	String act(){
		newFloorCheck();
		watchTraps();
		if (countedFloor != Dungeon.depth){ countedFloor = Dungeon.depth; walkedCells.clear(); searchCounts.clear(); }
		walkedCells.add(hero().pos);
		headingFor = -1;
		if (!lastWasMove) recent.clear();
		lastWasMove = false;
		if (recent.size() >= 40 && new HashSet<>(recent).size() <= 3){
			oscillation = "walking back and forth between " + new HashSet<>(recent).size() + " cells at " + cell(hero().pos);
			//give up whatever it was heading for on this floor and pick something else
			if (exploreGoal >= 0) doneFrontier.add(exploreGoal);
			if (searchGoal >= 0) searchedSpots.add(searchGoal);
			for (int c : new HashSet<>(recent)) for (int d : PathFinder.NEIGHBOURS9) attempts.put("door" + (c + d), 99);
			exploreGoal = searchGoal = -1;
			if (!lastGoal.isEmpty()) bannedGoals.add(lastGoal);
			recent.clear();
		}
		if (lastStepTo >= 0 && hero().pos == lastStepFrom && Actor.now() == lastStepTime) refused.add(lastStepTo);
		lastStepTo = -1;
		lastProblem = "";
		Hero h = hero();

		String free = freeActions();
		if (free != null) return free;
		markBossDanger();
		trackFloor(false);
		//Mistake rate: now and then a sloppy move instead of the considered one (a wasted turn or a step the wrong way)
		if (mistakeChance > 0 && rng.nextFloat() < mistakeChance){
			List<Integer> steps = new ArrayList<>();
			for (int d : PathFinder.NEIGHBOURS8){
				int n = h.pos + d;
				if (n >= 0 && n < level().length() && level().passable[n] && Actor.findChar(n) == null) steps.add(n);
			}
			if (steps.isEmpty() || rng.nextInt(3) == 0){
				h.rest(false);
				return "sloppy: waits a turn (mistake rate)";
			}
			return tap(steps.get(rng.nextInt(steps.size())), "sloppy: steps the wrong way (mistake rate) to");
		}

		List<Mob> foes = hostiles();
		Hunger hunger = h.buff(Hunger.class);
		if (!clueless()){
			for (Mob m : level().mobs){
				if (!(m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Piranha) || !m.isAlive() || !level().heroFOV[m.pos]) continue;
				if (piranhaWater != null && piranhaWater[m.pos]) continue;
				//remember this piranha's whole pool: the water connected to where it is
				if (piranhaWater == null) piranhaWater = new boolean[level().length()];
				piranhaFloor = true;
				java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
				q.add(m.pos);
				piranhaWater[m.pos] = true;
				while (!q.isEmpty()){
					int c = q.poll();
					for (int d : PathFinder.NEIGHBOURS8){
						int n = c + d;
						if (n < 0 || n >= level().length() || piranhaWater[n] || Math.abs(n % level().width() - c % level().width()) > 1) continue;
						if (level().map[n] == Terrain.WATER){ piranhaWater[n] = true; q.add(n); }
					}
				}
			}
		}

		//A pool room or an aquarium is recognisable at a glance and always has piranhas in it: its water is off limits
		//from the moment any of it is seen, without waiting to spot a fish (not Clueless)
		if (!clueless() && level() instanceof com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel){
			for (com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room room : ((com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel) level()).rooms()){
				if (!(room instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.PoolRoom)
						&& !(room instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.AquariumRoom)) continue;
				boolean seenIt = false;
				for (int y = room.top; y <= room.bottom && !seenIt; y++) for (int x = room.left; x <= room.right; x++){
					int c = x + y * level().width();
					if (level().map[c] == Terrain.WATER && (level().visited[c] || level().mapped[c])){ seenIt = true; break; }
				}
				if (!seenIt) continue;
				if (piranhaWater == null) piranhaWater = new boolean[level().length()];
				piranhaFloor = true;
				for (int y = room.top; y <= room.bottom; y++) for (int x = room.left; x <= room.right; x++){
					int c = x + y * level().width();
					if (level().map[c] == Terrain.WATER) piranhaWater[c] = true;
				}
			}
		}

		//On fire (not Clueless). Water puts it out at once. With no water in reach the fire burns out by itself in a few
		//turns, unless the hero keeps walking through grass, which catches and sets them alight again: so stand on
		//bare floor and wait it out.
		if (!clueless() && h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Burning.class) != null && !level().water[h.pos]){
			//already burning: flames in the way of water are no reason to stay out of it
			SimNav.crossFire = true;
			SimNav toSafe = nav(true);
			SimNav.crossFire = false;
			int water = -1, bare = -1;
			for (int c = 0; c < level().length(); c++){
				if (!toSafe.reachable(c) || toSafe.dist[c] > 8 || (c != h.pos && Actor.findChar(c) != null)) continue;
				if (level().water[c] && (piranhaWater == null || !piranhaWater[c]) && (water < 0 || toSafe.dist[c] < toSafe.dist[water])) water = c;
				if (!level().flamable[c] && !SimNav.danger(level(), c) && (bare < 0 || toSafe.dist[c] < toSafe.dist[bare])) bare = c;
			}
			if (water >= 0){
				String step = stepToward(toSafe, water, "into water to put the fire out");
				if (step != null) return step;
			}
			if (foes.isEmpty() && bare >= 0){
				if (bare == h.pos){
					h.rest(false);
					return "stand on bare floor until the fire burns out";
				}
				String step = stepToward(toSafe, bare, "to bare floor so the fire burns out");
				if (step != null) return step;
			}
		}

		//caustic ooze (Goo, fetid rat, slimes) burns every turn until washed off: walk to water, fight or no fight (not Clueless)
		if (!clueless() && foes.isEmpty() && h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Ooze.class) != null && !level().water[h.pos]){
			SimNav toWater = nav(false);
			int best = -1;
			for (int c = 0; c < level().length(); c++){
				if (level().water[c] && toWater.reachable(c) && toWater.dist[c] <= 10 && (piranhaWater == null || !piranhaWater[c])
						&& (best < 0 || toWater.dist[c] < toWater.dist[best])) best = c;
			}
			if (best >= 0){
				String step = stepToward(toWater, best, "into water to wash the ooze off");
				if (step != null) return step;
			}
		}

		//standing in fire or poison gas: get out first (a Clueless bot doesn't notice)
		if (!clueless() && SimNav.danger(level(), h.pos)){
			SimNav out = nav(true);
			int best = -1;
			for (int c = 0; c < level().length(); c++){
				if (out.reachable(c) && !SimNav.danger(level(), c) && (best < 0 || out.dist[c] < out.dist[best])) best = c;
			}
			if (best >= 0){
				String step = stepToward(out, best, "out of the gas or fire");
				if (step != null) return step;
			}
		}

		//doorway ambush under way and the enemy is out of sight behind the wall: finish the walk, then wait for it
		if (doorwaySpot >= 0 && foes.isEmpty()){
			if (Actor.now() > doorwayUntil) doorwaySpot = -1;
			else if (h.pos == doorwaySpot){
				h.rest(false);
				return "wait beside the door for what was following";
			} else {
				String step = stepToward(nav(false), doorwaySpot, "through a door to ambush what is following");
				if (step != null) return step;
				doorwaySpot = -1;
			}
		}
		if (!foes.isEmpty()){
			String fight = fight(foes);
			if (fight != null) return fight;
		}

		//Eating: Auto and "At Hungry" eat once hungry (a Clueless bot only when starving), "At Starving" waits for that,
		//"Early" eats at half way to hungry
		boolean eatNow = hunger != null && (hunger.isStarving()
				|| (habits.is("eating", "At Starving") ? (chris() && foodCount() >= 3 && hunger.isHungry() && foes.isEmpty())
				: habits.is("eating", "Early") ? hunger.hungerPoints() >= Hunger.HUNGRY / 2 && foes.isEmpty()
				: habits.is("eating", "At Hungry") ? hunger.isHungry() && foes.isEmpty()
				: !clueless() && hunger.isHungry() && foes.isEmpty()));
		if (eatNow){
			Food food = bestFood();
			if (food != null) return use(food, Food.AC_EAT);
		}

		if (foes.isEmpty()){
			//in the air over a chasm on a potion of levitation: nothing comes before getting across and back (two
			//crossings stopped on the far side to read a scroll and to eat while the potion ran down)
			if (levDrunk && hero().buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Levitation.class) != null && hostiles().isEmpty()){
				String air = levitateForLoot(nav(false));
				if (air != null) return air;
			}
			String manage = manageItems();
			if (manage != null) return manage;
		}

		SimNav nav = nav(false);

		if (h.belongings.getItem(com.shatteredpixel.shatteredpixeldungeon.items.Amulet.class) != null){
			String up = ascend(nav);
			if (up != null) return up;
		}

		//resting heals slowly and costs food: only below a health line, never while hungry, and within a turn budget per floor
		if (restStartTurn >= 0){
			restTurnsThisFloor += com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn() - restStartTurn;
			restStartTurn = -1;
		}
		//dew in the waterskin heals for free: drink before resting (not Clueless)
		//(Play like Chris keeps the dew for emergencies: under a quarter health)
		if (foes.isEmpty() && h.HP < h.HT * (chris() ? 0.25f : 0.6f)){
			String dew = drinkDew();
			if (dew != null) return dew;
		}
		//food in the pack buys more resting time (resting only costs hunger)
		int foodHeld = 0;
		for (Item i : items()) if (i instanceof Food) foodHeld += i.quantity();
		//Smart and better know resting only costs food, so they allow themselves more of it (never while hungry)
		int restBudget = this.restBudget == 0 ? 0 : this.restBudget + 200 * foodHeld + (smart() ? 250 : 0);
		//Smart and better also rest when the hardest fight met on this floor would cost more than they have left
		boolean tooHurtForThisFloor = smart() && restBudget > 0 && h.HP < Math.min(h.HT * 0.9f, floorFightCost * 1.5f);
		//resting while something is hurting the hero (an enemy the bot leaves alone, ooze, poison) only loses health:
		//after a drop in health no resting for a while, and never with the Great Crab close by
		if (lastSeenHP >= 0 && h.HP < lastSeenHP) noRestUntil = Actor.now() + 15;
		lastSeenHP = h.HP;
		//a sealed boss floor gives no health back for resting, and resting "until healed" there never ends
		boolean restUnsafe = Actor.now() < noRestUntil || level().locked
				|| h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.LockedFloor.class) != null;
		for (Mob m : level().mobs){
			if (m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GreatCrab && m.isAlive() && level().heroFOV[m.pos]
					&& level().distance(m.pos, h.pos) <= 6) restUnsafe = true;
		}
		//a boss is next (this floor is a boss floor not yet sealed, or the floor above one): go in close to full health.
		//Not Clueless, not Reckless; still never while hungry.
		boolean bossNext = !clueless() && aggression != SimProfile.Aggression.RECKLESS
				&& (Dungeon.depth % 5 == 0 || (Dungeon.depth + 1) % 5 == 0) && Dungeon.depth < 26;
		if (bossNext && h.HP < h.HT * 0.9f){
			restBudget = Math.max(restBudget, 900);
			tooHurtForThisFloor = true;
		}
		//Play like Chris does not rest to explore, but low on health with no healing potion and nothing around he
		//rests somewhere safe: below 30 percent, back up to half, 300 turns a floor at most, not while starving
		if (chris() && foes.isEmpty() && !restUnsafe && h.HP < h.HT * (chrisResting ? (x("rest") ? 0.8f : 0.5f) : (x("rest") ? 0.5f : 0.3f)) && (x("rest") || find(PotionOfHealing.class) == null)
				&& chrisRestTurns < 300 && (hunger == null || !hunger.isStarving())){
			chrisResting = true;
			chrisRestTurns++;
			h.rest(false);
			return "rest somewhere safe, low on health with no healing potion (" + h.HP + " of " + h.HT + ")";
		}
		chrisResting = false;
		if (foes.isEmpty() && !restUnsafe && (h.HP < h.HT * restBelow || tooHurtForThisFloor) && restTurnsThisFloor < restBudget
				//hungry is no reason to face a boss hurt: health still comes back until the hero is starving
				&& (hunger == null || !hunger.isHungry() || (bossNext && h.HP < h.HT * 0.9f && !hunger.isStarving()))){
			restStartTurn = com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn();
			if (restStopAt > 0){
				//Resting: To half. One turn at a time, so the bot stops as soon as it is back at half health.
				h.rest(false);
				return "rest a turn, up to half health (" + restTurnsThisFloor + " of " + restBudget + " rest turns used on this floor)";
			}
			h.rest(true);
			return "rest until healed (" + restTurnsThisFloor + " of " + restBudget + " rest turns used on this floor)";
		}

		//Play like Chris: a crystal mimic is always fought (he wins about 99 times in 100) before the key is spent
		String mimic = crystalMimic(nav);
		if (mimic != null) return mimic;

		//A hidden trap just went off under the hero, or this floor is one the game calls full of traps: a player then
		//searches the ground as he goes, because where one trap was hidden there are usually more (owner: "It isn't
		//searching the ground for traps when it should know there are traps around").
		String ground = searchGroundForTraps();
		if (ground != null) return ground;

		String loot = loot(nav);
		if (loot != null) return loot;

		//Quests and side content: Ignore never talks to quest givers, Easy ones only the sad ghost and the wandmaker,
		//All every one of them. Auto: as before (every play style but Cautious talks).
		if (habits.auto("quests") ? optionalFights : !habits.is("quests", "Ignore")){
			String npc = talk(nav);
			if (npc != null) return npc;
		}

		String unlock = unlock(nav);
		if (unlock != null) return unlock;

		boolean exitKnown = exitReachable(nav);
		//hungry with nothing to eat: food is deeper, so stop wandering and take the stairs (a Clueless bot only when starving)
		boolean starvingNoFood = hunger != null && bestFood() == null && (hunger.isStarving() || (!clueless() && hunger.isHungry()));
		//Hungry exploring: when hunger makes the bot leave a floor (Auto = the rule above)
		if (habits.is("hungryExploring", "Finish floor") && !x("hungry")) starvingNoFood = false;
		else if (x("hungry")) starvingNoFood = hunger != null && bestFood() == null && hunger.isStarving();
		else if (habits.is("hungryExploring", "Leave when starving")) starvingNoFood = hunger != null && bestFood() == null && hunger.isStarving();
		else if (habits.is("hungryExploring", "Leave when hungry")) starvingNoFood = hunger != null && bestFood() == null && hunger.isHungry();
		//Exploration. Explorer: eyes on every tile it can reach before the stairs. Diver: stairs as soon as they are known.
		//Thorough, Normal and Hasty are not built yet (waiting for the owner's choice of rule) and play as Auto.
		//Auto: explores until nothing it can reach is unseen, searches only when stuck.
		String tier = habits.get("exploration");
		//Play style has no say in exploring any more (owner's decision): only the Exploration tier, Hungry exploring
		//and the turn budget do. Reckless no longer dives and Aggressive no longer gives a floor 300 turns.
		boolean tierDive = tier.equals("Diver")
				//Play like Chris: boss floors and the Halls do not get a full explore
				|| (chris() && (Dungeon.depth % 5 == 0 || Dungeon.depth >= 21));
		//Turn budget per floor: stop exploring after this many turns on the floor
		int budget = habits.auto("turnBudget") || habits.is("turnBudget", "No limit") ? -1 : habits.number("turnBudget", -1);
		float onFloor = Actor.now() - floorStartTurn;
		String skipWhy = !exitKnown ? "" : tierDive ? "diver" : starvingNoFood ? "hungry with no food" : budget > 0 && onFloor > budget ? "turn budget"
				: "";
		boolean skipExplore = !skipWhy.isEmpty();
		if (!skipExplore){
			//Tall grass, room by room (owner: "It went back to the grass after completing the entire floor"): with the
			//room the hero is standing in clear of enemies, its tall grass is trampled before he moves on. The sweep
			//at the end of the floor stays, for grass in rooms he only passed through with enemies about.
			if (foes.isEmpty()){
				String grassHere = trampleGrass(nav, true);
				if (grassHere != null) return grassHere;
			}
			//Play like Chris: with the room clear, search it before moving on (only walls that could hide a door)
			if (chris() && foes.isEmpty()){
				searchNearOnly = true;
				String here = searchForSecrets(nav);
				searchNearOnly = false;
				if (here != null) return here;
			}
			String explore = explore(nav);
			if (explore != null) return explore;
			//Explorer: before calling the floor done, one more pass over the corners it gave up on. (Wading through water
			//to reach more was tried and dropped: unseen piranhas killed a third of the runs.)
			if (tier.equals("Explorer") && !explorerSecondPass){
				explorerSecondPass = true;
				doneFrontier.clear();
				for (String k : new ArrayList<>(attempts.keySet())) if (k.startsWith("front")) attempts.remove(k);
				exploreGoal = -1;
				nav = nav(false);
				explore = explore(nav);
				if (explore != null) return explore;
			}
			//Play like Chris: with the floor explored and the altar still burning, stand on it and let them come
			String altar = waitAtAltar(nav);
			if (altar != null) return altar;
			//nothing left to explore: trample the grass if that is this bot's habit, then look for hidden doors
			String grass = trampleGrass(nav);
			if (grass != null) return grass;
			String hidden = searchForSecrets(nav);
			if (hidden != null) return hidden;
		}
		//the reason goes into the turn log and the run summary every time, so a floor left short of the tier's target
		//can always be traced to its cause
		if (whyLeaving.isEmpty() || skipExplore) whyLeaving = skipExplore ? skipWhy : exitKnown ? "nothing it can reach is left unseen" : "";

		//Play like Chris: two rooms of loot he never leaves behind. The prize across a chasm or a floor of traps, with a
		//potion of levitation; and the loot below a weak floor, by jumping in once this floor is done.
		if (chris()){
			if (pitLootPending() && hero().buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Bleeding.class) != null){
				hero().rest(false);
				return "wait for the bleeding from the fall to stop before opening the skeleton";
			}
			if (pitLootPending() && hero().HP < hero().HT * 0.8f && !pitTooHungryToRest() && hostiles().isEmpty()){
				hero().rest(true);
				return "rest in the closed room below the weak floor before opening the skeleton";
			}
			String well = useWells(nav);
			if (well != null) return well;
			String across = levitateForLoot(nav);
			if (across != null) return across;
			String pit = jumpForPitLoot(nav);
			if (pit != null) return pit;
		}

		String down = descend(nav);
		if (down != null) return down;

		String search = search(nav);
		if (search != null) return search;

		//A sealed floor (a boss fight) with no enemy in view: the boss is out of sight, usually behind tall grass (the
		//bot's own wand of regrowth filled Tengu's cell and neither side could see the other, forever). Go and look.
		if (level().locked){
			String hunt = huntWhenSealed(nav);
			if (hunt != null) return hunt;
		}

		//nothing left to do with the careful rules: relax them step by step before giving up
		if (++idleThisFloor % 5 == 0 && desperation < 3){
			desperation++;
			doneFrontier.clear();
			bannedGoals.clear();
			refused.clear();
			attempts.clear();
			exploreGoal = searchGoal = -1;
			if (desperation >= 3) searchesThisFloor = 0;
			h.rest(false);
			return "wait, then try again less carefully (step " + desperation + " of 3: "
					+ (desperation == 1 ? "forget dead ends, allow water and guarded floors" : desperation == 2 ? "walk over known traps" : "search everywhere again") + ")";
		}
		lastProblem = noWayForward(nav);
		if (TurnLog.echo && !tried("mapdump", 1)) System.out.println("APDSIM_MAP\n" + asciiMap(nav));
		h.rest(false);
		return "wait (nothing left to do: " + lastProblem + ")";
	}

	//what the bot knows of the floor, for the trace: @ hero, > exit, < entrance, + door, L locked, ~ water, # wall,
	//. reachable floor, x known floor it will not or cannot walk on, M monster in view, ? never seen
	private String asciiMap(SimNav nav){
		StringBuilder b = new StringBuilder();
		Level l = level();
		for (int c = 0; c < l.length(); c++){
			char ch;
			int t = l.map[c];
			boolean known = l.visited[c] || l.mapped[c] || l.heroFOV[c];
			if (c == hero().pos) ch = '@';
			else if (!known) ch = '?';
			else if (l.heroFOV[c] && Actor.findChar(c) != null) ch = 'M';
			else if (t == Terrain.EXIT || t == Terrain.UNLOCKED_EXIT || t == Terrain.LOCKED_EXIT) ch = '>';
			else if (t == Terrain.ENTRANCE || t == Terrain.ENTRANCE_SP) ch = '<';
			else if (t == Terrain.LOCKED_DOOR || t == Terrain.CRYSTAL_DOOR || t == Terrain.HERO_LKD_DR) ch = 'L';
			else if (t == Terrain.DOOR || t == Terrain.OPEN_DOOR) ch = nav.reachable(c) ? '+' : 'x';
			else if (l.solid[c]) ch = '#';
			else if (nav.reachable(c)) ch = l.water[c] ? '~' : '.';
			else ch = 'x';
			b.append(ch);
			if (c % l.width() == l.width() - 1) b.append('\n');
		}
		return b.toString();
	}

	//talents and subclass choices cost no turn
	private String freeActions(){
		Hero h = hero();
		for (int tier = 1; tier <= Math.min(4, h.talents.size()); tier++){
			if (h.talentPointsAvailable(tier) <= 0) continue;
			List<Talent> open = new ArrayList<>();
			for (Map.Entry<Talent, Integer> e : h.talents.get(tier - 1).entrySet()){
				if (e.getValue() < e.getKey().maxPoints()) open.add(e.getKey());
			}
			if (open.isEmpty()) continue;
			Talent t = open.get(rng.nextInt(open.size()));
			//Talent priority for this tier: a talent of the wanted kind when one is open, otherwise any
			String want = habits.get("talent" + tier);
			if (!want.equals(BotSettings.AUTO) && !want.equals("Random")){
				List<Talent> wanted = new ArrayList<>();
				for (Talent o : open) if (talentKind(o).equals(want)) wanted.add(o);
				if (!wanted.isEmpty()) t = wanted.get(rng.nextInt(wanted.size()));
			}
			h.upgradeTalent(t);
			return "learn talent " + t.title() + " (tier " + tier + ")";
		}
		TengusMask mask = find(TengusMask.class);
		if (mask != null && !tried("mask", 3)) return use(mask, firstAction(mask));
		KingsCrown crown = find(KingsCrown.class);
		if (crown != null && !tried("crown", 3)) return use(crown, firstAction(crown));
		return null;
	}

	//Offense, Defense or Utility, from the talent's name. This sorting is the simulator's own (the game has no such
	//label): names that speak of protection or healing are Defense, names that speak of hitting are Offense, the rest
	//(identifying, food, searching, charges) Utility. The guide lists the words used.
	static String talentKind(Talent t){
		String n = t.name();
		for (String k : new String[]{"ARMOR", "SHIELD", "BARRIER", "HOLD_FAST", "IRON_", "ENDUR", "RESIST", "RATSISTANCE", "EVASI", "RETREAT", "PROTECT",
				"WARD", "RESTOR", "REJUVENAT", "HEARTY", "LAY_ON_HANDS", "CLEANSE", "DIVINE_INTERVENTION", "WILLPOWER", "SURVIV", "BLESS", "AEGIS", "GUARD"})
			if (n.contains(k) && !n.contains("INTUITION")) return "Defense";
		for (String k : new String[]{"STRIKE", "LETHAL", "ASSAULT", "POWER", "CLEAVE", "SLAM", "RAGE", "BLADE", "LANCE", "RAY", "BLAST", "SHOT", "PUNCH",
				"FOLLOWUP", "POINT_BLANK", "MOMENTUM", "COMBO", "HASTE", "FURY", "DEADLY", "PRECISE", "ELEMENTAL", "EMPOWER", "WAVE", "FAN_OF", "TELEFRAG",
				"REAPER", "WILD", "AGGRESSIVE", "SMITE", "RETRIBUTION", "SOUL_EATER", "EXCESS_CHARGE", "ARCANE_VISION", "SORCERY", "BERSERK", "ENRAGED", "CRUSH", "GLOVES"})
			if (n.contains(k)) return "Offense";
		return "Utility";
	}

	private String firstAction(Item i){
		for (String a : i.actions(hero())){
			if (!a.equals(Item.AC_DROP) && !a.equals(Item.AC_THROW)) return a;
		}
		return i.defaultAction();
	}

	//---- combat ----------------------------------------------------------------------------------------------

	private String fight(List<Mob> foes){
		Hero h = hero();
		Mob near = foes.get(0);
		focusCell = near.pos;
		holdGround = false;

		//piranhas can't leave the water: step away from it instead of trading bites at the edge (not Clueless)
		if (!clueless() && near instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Piranha){
			SimNav nav = nav(false);
			int best = -1;
			for (int c = 0; c < level().length(); c++){
				if (!nav.reachable(c) || nav.dist[c] > 3) continue;
				boolean wet = false;
				for (int d : PathFinder.NEIGHBOURS9){
					int n = c + d;
					if (n >= 0 && n < level().length() && (piranhaWater != null ? piranhaWater[n] : level().map[n] == Terrain.WATER)){ wet = true; break; }
				}
				if (!wet && (best < 0 || nav.dist[c] < nav.dist[best])) best = c;
			}
			if (best >= 0 && best != h.pos){
				String step = stepToward(nav, best, "away from the piranha's water");
				if (step != null) return step;
			}
		}

		//the fight judge (not Clueless): what the monsters next to the hero can do this turn at worst, what they do on
		//average, and what finishing this fight should cost
		float worstNow = 0, fightCost = 0;
		if (!clueless() && FightJudge.enabled){
			for (Mob m : foes){
				float worst = FightJudge.judge(m).worstHit;
				//a pumped-up Goo hits for three times as much and reaches two cells
				boolean pumped = false;
				if (m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo){
					Object pu = SimUi.field(m, "pumpedUp");
					pumped = pu instanceof Integer && (Integer) pu > 0;
				}
				if (pumped) worst *= 3f;
				if (level().distance(m.pos, h.pos) <= (pumped ? 2 : 1)) worstNow += worst;
			}
			fightCost = FightJudge.costOfAll(foes);
			if (smart()) floorFightCost = Math.max(floorFightCost, Math.min(fightCost, h.HT));
		}
		//when to heal. Clueless: below a fixed share of health. Average: that, or when the next hits could kill.
		//Smart and better: only when the next hits could kill, or when the rest of the fight costs more than is left,
		//so potions are not spent on fights that are already won.
		boolean couldDieNow = !clueless() && h.HP <= worstNow;
		boolean losing = !clueless() && h.HP < h.HT * 0.6f && fightCost >= h.HP;
		boolean healNow = !FightJudge.enabled ? h.HP < h.HT * healAt : smart() ? (couldDieNow || losing) : (h.HP < h.HT * healAt || couldDieNow);
		//Play like Chris: a healing potion only when the next hits could kill
		if (chris() && FightJudge.enabled && !x("heal")) healNow = couldDieNow;
		if (healNow){
			String dew = drinkDew();
			if (dew != null) return dew;
			PotionOfHealing heal = find(PotionOfHealing.class);
			if (heal != null && heal.isKnown()) return use(heal, Potion.AC_DRINK);
			CloakOfShadows cloak = find(CloakOfShadows.class);
			if (cloak != null && cloak.isEquipped(h) && has(cloak, CloakOfShadows.AC_STEALTH) && !tried("cloak@" + (int) Actor.now(), 1))
				return use(cloak, CloakOfShadows.AC_STEALTH);
			//gambling on an unknown potion at low health kills as often as it saves: only Clueless or Reckless bots do it
			if (clueless() || aggression == SimProfile.Aggression.RECKLESS){
				for (Item i : items()){
					if (i instanceof Potion && !((Potion) i).isKnown() && !tried("gamble" + i.getClass().getName(), 1)) return use(i, Potion.AC_DRINK);
				}
			}
		}

		if (!clueless()){
			String tengu = tenguRules(foes);
			if (tengu != null) return tengu;
		}
		//Goo (floor 5 boss), not Clueless: step out of reach while it pumps up its big hit, and pick where to stand
		if (!clueless()){
			String goo = gooRules(foes);
			if (goo != null) return goo;
			//ooze in a fight: water one or two steps away, on a free cell, is worth the walk
			if (h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Ooze.class) != null && !level().water[h.pos] && !tried("oozewash", 20)){
				SimNav toWater = nav(false);
				int best = -1;
				for (int c = 0; c < level().length(); c++){
					if (level().water[c] && toWater.reachable(c) && toWater.dist[c] <= 2 && Actor.findChar(c) == null
							&& (piranhaWater == null || !piranhaWater[c]) && (best < 0 || toWater.dist[c] < toWater.dist[best])) best = c;
				}
				if (best >= 0){
					String step = stepToward(toWater, best, "into water to wash the ooze off");
					if (step != null) return step;
				}
			}
		}

		//the fight plan (Smart and better): read the arena, read the enemies, look for a corridor to take them one at a
		//time, compare the cost with the health left, then fight here, reposition, use an item or flee (see FightPlan)
		//Play like Chris: fight on the sacrificial altar when one is burning nearby, so the kills count
		String onAltar = fightAtAltar(foes);
		if (onAltar != null) return onAltar;

		//Fight positioning: Open never repositions; Corridor and Doorway use the plan at any intelligence above Clueless;
		//Doorway also waits beside doors for a surprise hit. Auto: the plan for Smart and better, as before.
		boolean usePlan = habits.is("positioning", "Open") ? false : habits.auto("positioning") ? smart() : !clueless();
		planNote = foes.size() >= 2 ? " [no plan made this turn]" : "";
		if (usePlan && FightJudge.enabled && !tried("plan@" + (int) Actor.now(), 2)){
			FightPlan.preferCorridor = habits.is("positioning", "Corridor") || habits.is("positioning", "Doorway");
			FightPlan plan = FightPlan.make(level(), h, foes, nav(false), nav(true), items(), level().locked,
					aggression != SimProfile.Aggression.RECKLESS);
			planNote = foes.size() >= 2 ? " [plan: " + plan.kind + (plan.why.isEmpty() ? "" : ", " + plan.why) + "]" : "";
			if (plan.hold && !tried("planhold", 40)) holdGround = true;
			if (plan.kind == FightPlan.Kind.REPOSITION && !tried("planmove", 30)){
				String step = stepToward(nav(false), plan.cell, "to a corridor so they come one at a time; " + plan.why);
				if (step != null) return step;
			}
			if (plan.kind == FightPlan.Kind.ITEM && !tried("planitem" + plan.item.getClass().getName(), 2)){
				focusCell = plan.aimAt;
				return use(plan.item, plan.action) + " (" + plan.why + ")";
			}
			if (plan.kind == FightPlan.Kind.FLEE && com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn() - lastEscapeTurn >= 50){
				if (plan.cell == h.pos){
					lastEscapeTurn = com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn();
					whyLeaving = "fled by the stairs: " + plan.why;
					fledAt = com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn();
					return tap(plan.cell, "flee by the stairs (" + plan.why + ") at");
				}
				String step = stepToward(nav(true), plan.cell, "flee to the stairs; " + plan.why);
				if (step != null) return step;
			}
		}

		//armor ability when crowded or against a boss
		ClassArmor armor = h.belongings.armor() instanceof ClassArmor ? (ClassArmor) h.belongings.armor() : null;
		//(Play like Chris never uses the armor ability)
		if (armor != null && !chris() && h.armorAbility != null && (foes.size() >= 2 || Char.hasProp(near, Char.Property.BOSS))
				&& armor.charge >= h.armorAbility.chargeUse(h) && !tried("ability@" + (int) Actor.now(), 1)){
			return use(armor, "ABILITY");
		}

		//Clueless: uses whatever it is holding at random now and then
		if (clueless() && rng.nextInt(10) == 0){
			List<Item> all = items();
			if (!all.isEmpty()){
				Item i = all.get(rng.nextInt(all.size()));
				List<String> acts = new ArrayList<>(i.actions(h));
				acts.remove(Item.AC_DROP);
				if (!acts.isEmpty() && !tried("random@" + (int) Actor.now(), 1)) return use(i, acts.get(rng.nextInt(acts.size())));
			}
		}

		//an attack the game refused (no time passed, target unharmed): leave that target alone for a while
		if (lastAttack != null && lastAttack.isAlive() && Actor.now() == lastAttackTime){
			refusedAttack.put(lastAttack.id(), Actor.now() + 20);
			refusedAttackNote = attackDiagnosis(lastAttack);
		}
		lastAttack = null;
		Mob reach = null;
		for (Mob m : foes){
			if (!h.canAttack(m)) continue;
			//a charmed hero can't attack whoever charmed them (game rule)
			if (h.isCharmedBy(m)) continue;
			Float until = refusedAttack.get(m.id());
			if (until != null && Actor.now() < until) continue;
			//Clueless hits the closest; Average the weakest in reach; Smart and better the one whose death saves the
			//most health for the fewest swings (the fight judge's numbers)
			if (reach == null) reach = m;
			else if (smart() && FightJudge.enabled){
				FightJudge.Verdict a = FightJudge.judge(m), b = FightJudge.judge(reach);
				if (!a.cannotWin() && (b.cannotWin() || a.perTurn / a.turnsToKill > b.perTurn / b.turnsToKill)) reach = m;
			} else if (!clueless() && m.HP < reach.HP) reach = m;
		}

		//A lunging weapon (the Duelist's rapier and its kind) only works on an enemy exactly two tiles away, with a free
		//tile to land on next to it. Used on an enemy already next to the hero the game refuses it ("That target isn't
		//in range"), which is how the bot used to waste every rapier ability.
		if (abilityWeapon != null && Actor.now() == abilityAt && abilityAdjacent) lungeWeapons.add(abilityWeapon);
		abilityWeapon = null;
		if (reach == null && !clueless() && !h.rooted && h.belongings.weapon() instanceof MeleeWeapon
				&& lungeWeapons.contains(h.belongings.weapon().getClass()) && has(h.belongings.weapon(), MeleeWeapon.AC_ABILITY)
				&& h.buff(MeleeWeapon.Charger.class) != null && h.buff(MeleeWeapon.Charger.class).charges >= 1
				&& !tried("wepab@" + (int) Actor.now(), 1)){
			for (Mob m : foes){
				if (level().distance(h.pos, m.pos) != 2 || !level().heroFOV[m.pos] || h.isCharmedBy(m)) continue;
				boolean landing = false;
				for (int d : PathFinder.NEIGHBOURS8){
					int c = h.pos + d;
					if (level().distance(c, m.pos) <= 1 && Actor.findChar(c) == null && level().passable[c]) landing = true;
				}
				if (!landing) continue;
				focusCell = m.pos;
				abilityWeapon = h.belongings.weapon().getClass(); abilityAt = Actor.now(); abilityAdjacent = false;
				return use(h.belongings.weapon(), MeleeWeapon.AC_ABILITY);
			}
		}

		//Play like Chris: "Ranged enemies: usually break line of sight." With a shooter in view and nothing next to the
		//hero, step to the nearest tile it cannot see and let it come round the corner into melee.
		if (chris() && !x("los") && reach == null){
			String hide = breakLineOfSight(foes);
			if (hide != null) return hide;
		}

		//Smart and better: a fight that should cost more health than is left is not started if stairs are close
		if (smart() && reach == null && fightCost >= h.HP && aggression != SimProfile.Aggression.RECKLESS){
			String away = retreat(foes);
			if (away != null) return away;
		}

		//backing off: low health, nothing to heal with, and the settings say retreat
		boolean someoneClose = false;
		for (Mob m : foes) if (level().distance(m.pos, h.pos) <= 3) someoneClose = true;
		if (backOffAt > 0 && h.HP < h.HT * backOffAt && !clueless() && someoneClose){
			String away = retreat(foes);
			if (away != null) return away;
		}

		//Smart and Expert: against a group, step into a spot where fewer of them can reach
		//(the fight plan does this properly when the judge is on; this older rule is kept for judge-off runs, and only a
		//few times per floor: with enemies in view that never come it used to trade places with looting forever)
		if (smart() && foes.size() >= 2 && reach == null && !FightJudge.enabled && !tried("choke", 8)){
			String choke = chokePoint(foes);
			if (choke != null) return choke;
		}

		//Duelist weapon ability, Cleric spells: now and then, the way a player uses them
		if (reach != null && !clueless() && rng.nextInt(smart() ? 2 : 5) == 0){
			if (h.belongings.weapon() instanceof MeleeWeapon && has(h.belongings.weapon(), MeleeWeapon.AC_ABILITY)
					&& !lungeWeapons.contains(h.belongings.weapon().getClass())
					&& !tried("wepab@" + (int) Actor.now(), 1)){
				abilityWeapon = h.belongings.weapon().getClass(); abilityAt = Actor.now(); abilityAdjacent = true;
				focusCell = reach.pos;
				return use(h.belongings.weapon(), MeleeWeapon.AC_ABILITY);
			}
			HolyTome tome = find(HolyTome.class);
			if (tome != null && tome.isEquipped(h) && has(tome, HolyTome.AC_CAST) && !tried("tome@" + (int) Actor.now(), 1)){
				focusCell = reach.pos;
				return use(tome, HolyTome.AC_CAST);
			}
		}

		//magic cannot miss: against something next to the hero that dodges most swings, a staff or wand charge is worth
		//far more than a swing (not Clueless)
		if (reach != null && !clueless() && FightJudge.enabled){
			FightJudge.Verdict rv = FightJudge.judge(reach);
			if (!rv.surprise && rv.heroHits < 0.5f){
				MagesStaff staff = find(MagesStaff.class);
				if (staff != null && staffCharges(staff) > 0 && has(staff, MagesStaff.AC_ZAP)){
					focusCell = reach.pos;
					return use(staff, MagesStaff.AC_ZAP);
				}
				for (Item i : items()){
					if (habits.is("superstition", "Wands")) break;
					if (i instanceof com.shatteredpixel.shatteredpixeldungeon.items.wands.DamageWand && ((Wand) i).curCharges > 0 && has(i, Wand.AC_ZAP)){
						focusCell = reach.pos;
						return use(i, Wand.AC_ZAP);
					}
				}
			}
		}
		//on the way to a doorway ambush: keep going, then wait beside the door until it steps into the doorway unaware
		if (doorwaySpot >= 0){
			Mob target = foes.size() == 1 && foes.get(0).id() == doorwayFor ? foes.get(0) : null;
			if (target == null || Actor.now() > doorwayUntil || foes.size() != 1) doorwaySpot = -1;
			else if (h.pos != doorwaySpot){
				String step = stepToward(nav(false), doorwaySpot, "through a door to ambush " + nameOf(target) + " from beside it");
				if (step != null) return step;
				doorwaySpot = -1;
			} else if (!level().adjacent(h.pos, target.pos)){
				h.rest(false);
				return "wait beside the door for " + nameOf(target);
			} else doorwaySpot = -1;
		}
		//one hard-to-hit enemy next to the hero: step out of its sight so it walks into a surprise hit
		if (reach != null && !clueless() && FightJudge.enabled && foes.size() == 1 && (SimRuntime.cornerTrick || habits.is("positioning", "Doorway"))){
			String corner = cornerTrick(reach);
			if (corner != null) return corner;
		}
		if (reach != null){
			focusCell = reach.pos;
			lastAttack = reach;
			lastAttackTime = Actor.now();
			return tap(reach.pos, "attack " + nameOf(reach) + " (" + reach.HP + "/" + reach.HT + " health" + (clueless() || !FightJudge.enabled ? "" : "; " + FightJudge.describe(reach)) + ")" + planNote + " at");
		}

		//ranged options for an enemy that can't be hit yet
		boolean dangerous = smart() && fightCost >= h.HP / 3f;
		//Ranged use: Never, Throws first (every time something is coming), Dangerous enemies only (a fight that costs a
		//third of the health left, or a boss). Auto: the old mix. Favorite item type Missiles or Wands: always use them.
		boolean costly = !clueless() && FightJudge.enabled && fightCost >= h.HP / 3f;
		String rangedUse = habits.auto("ranged") && habits.is("favorite", "Missiles") ? "Throws first" : habits.get("ranged");
		boolean wandsAlways = habits.is("favorite", "Wands"), noWands = habits.is("superstition", "Wands");
		boolean clear = !clueless() && new Ballistica(h.pos, near.pos, Ballistica.PROJECTILE).collisionPos == near.pos;
		if (clear){
			SpiritBow bow = find(SpiritBow.class);
			if (bow != null && has(bow, SpiritBow.AC_SHOOT)) return use(bow, SpiritBow.AC_SHOOT);
			MagesStaff staff = find(MagesStaff.class);
			//the last staff charge is kept for something that is hard to hit or dangerous (the judge's numbers)
			boolean keepLast = FightJudge.enabled && staff != null && staffCharges(staff) == 1 && !dangerous
					&& FightJudge.judge(near).heroHits >= 0.5f && !Char.hasProp(near, Char.Property.BOSS);
			if (staff != null && staffCharges(staff) > 0 && has(staff, MagesStaff.AC_ZAP) && !keepLast) return use(staff, MagesStaff.AC_ZAP);
			for (Item i : items()){
				//wands and thrown weapons: now and then in an easy fight, every time in one that costs a third of the health left
				if (noWands) break;
				if (i instanceof Wand && ((Wand) i).curCharges > 0 && has(i, Wand.AC_ZAP) && (wandsAlways || dangerous || Char.hasProp(near, Char.Property.BOSS) || rng.nextInt(2) == 0)) return use(i, Wand.AC_ZAP);
			}
			for (Item i : items()){
				if (i instanceof Potion && ((Potion) i).isKnown() && harmful((Potion) i) && level().distance(h.pos, near.pos) >= 2) return use(i, Item.AC_THROW);
			}
			for (Item i : items()){
				if (!(i instanceof MissileWeapon) || i.isEquipped(h)) continue;
				boolean throwIt = rangedUse.equals("Never") ? false : rangedUse.equals("Throws first") ? true
						: rangedUse.equals("Dangerous enemies only") ? costly || Char.hasProp(near, Char.Property.BOSS)
						: dangerous || Char.hasProp(near, Char.Property.BOSS) || rng.nextInt(2) == 0;
				if (throwIt) return use(i, Item.AC_THROW);
			}
		}

		//just stepped around a corner: wait there for it to come
		if (Actor.now() < cornerWaitUntil && !level().adjacent(h.pos, near.pos)) holdGround = true;
		if (holdGround){
			h.rest(false);
			return "hold this spot and let " + nameOf(near) + " come";
		}
		SimNav nav = nav(false);
		int goal = nav.approach(level(), near.pos);
		if (goal >= 0 && goal != h.pos){
			String step = stepToward(nav, goal, "to fight " + nameOf(near));
			if (step != null) return step;
		}
		//can't reach it: let it come, unless that is hopeless
		if (!tried("waitfor" + near.id(), 6)){
			h.rest(false);
			return "wait for " + nameOf(near) + " at " + cell(near.pos);
		}
		return null;
	}

	private boolean holdGround;
	//with two or more enemies in view: what the fight plan said this turn, shown with the attack in the turn log
	private String planNote = "";
	private float cornerWaitUntil = -1;

	//The corner trick, the way players kill snakes. An enemy that comes round a corner or through a door has not seen
	//the hero yet, and the game lets a swing at an unaware enemy always land. So against one enemy the hero can
	//barely hit, step to a cell next door that it cannot see, let it follow, hit it, and repeat.
	private String cornerTrick(Mob m){
		Hero h = hero();
		FightJudge.Verdict v = FightJudge.judge(m);
		if (v.surprise || v.heroHits >= 0.4f || tried("corner" + m.id(), 14)) return null;
		float speed;
		try { speed = m.speed(); } catch (Throwable t){ speed = 1f; }
		//something faster gets a free hit on the way; something at range does not need to follow
		if (speed > h.speed() || FightPlan.ranged(m)) return null;
		boolean[] sees = new boolean[level().length()];
		try { level().updateFieldOfView(m, sees); } catch (Throwable t){ return null; }
		SimNav nav = nav(false);
		int best = -1;
		for (int d : PathFinder.NEIGHBOURS8){
			int c = h.pos + d;
			if (c < 0 || c >= level().length() || !nav.reachable(c) || nav.dist[c] != 1) continue;
			if (sees[c] || Actor.findChar(c) != null || level().adjacent(c, m.pos)) continue;
			if (best < 0 || level().distance(c, m.pos) < level().distance(best, m.pos)) best = c;
		}
		if (best >= 0){
			cornerWaitUntil = Actor.now() + 3;
			return tap(best, "step out of " + nameOf(m) + "'s sight so it walks into a surprise hit, to");
		}
		//no blind cell right here: use a doorway. Go through the nearest door and stand beside it on the far side,
		//off the line of the passage; whatever follows has to step into the doorway without having seen the hero.
		if (tried("doorway" + m.id(), 2)) return null;
		int w = level().width();
		int spot = -1;
		for (int door = 0; door < level().length(); door++){
			int t = level().map[door];
			if ((t != Terrain.DOOR && t != Terrain.OPEN_DOOR) || !nav.reachable(door) || nav.dist[door] > 6 || door == m.pos) continue;
			for (int d : new int[]{-w - 1, -w + 1, w - 1, w + 1}){
				int c = door + d;
				if (c < 0 || c >= level().length() || Math.abs(c % w - door % w) != 1) continue;
				//beside the door on the far side: two steps past it by the path (through, then sideways)
				if (!nav.reachable(c) || nav.dist[c] != nav.dist[door] + 2 || Actor.findChar(c) != null) continue;
				if (spot < 0 || nav.dist[c] < nav.dist[spot]) spot = c;
			}
		}
		if (spot < 0) return null;
		doorwaySpot = spot;
		doorwayFor = m.id();
		doorwayUntil = Actor.now() + nav.dist[spot] + 6;
		return stepToward(nav, spot, "through a door to ambush " + nameOf(m) + " from beside it");
	}

	private int doorwaySpot = -1, doorwayFor = -1;
	private float doorwayUntil = -1;

	//Tengu's bomb (everything within 2 cells when it goes off), his flames and his shock field: cells to get out of
	//and stay out of. Read from what is on screen: the bomb's place, the burning and crackling cells.
	private void markBossDanger(){
		SimNav.extraDanger = null;
		SimNav.extraAvoid = null;
		if (clueless() || level() == null) return;
		//Tengu's first phase: each time he jumps the game lays dart traps in his cell and shows them for a moment
		//before they fade from view. A player remembers where they were; so does the bot (not Clueless).
		if (level() instanceof com.shatteredpixel.shatteredpixeldungeon.levels.PrisonBossLevel
				&& ((com.shatteredpixel.shatteredpixeldungeon.levels.PrisonBossLevel) level()).state()
				== com.shatteredpixel.shatteredpixeldungeon.levels.PrisonBossLevel.State.FIGHT_START){
			boolean[] avoid = new boolean[level().length()];
			for (com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap t : level().traps.valueList()){
				if (t.active && t.pos >= 0 && t.pos < avoid.length) avoid[t.pos] = true;
			}
			SimNav.extraAvoid = avoid;
		}
		boolean[] mark = null;
		for (Mob m : level().mobs){
			if (!(m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu)) continue;
			for (com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff b : m.buffs()){
				if (b instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu.BombAbility){
					int at = ((com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu.BombAbility) b).bombPos;
					if (at < 0 || at >= level().length()) continue;
					//the bomb counts 3, 2, 1 on screen: its blast area is safe to cross until the count is nearly out
					Object timer = SimUi.field(b, "timer");
					if (timer instanceof Integer && (Integer) timer > 1) continue;
					if (mark == null) mark = new boolean[level().length()];
					for (int c = 0; c < level().length(); c++) if (level().distance(c, at) <= 2) mark[c] = true;
				}
				//the shock field flips every turn between the straight and the diagonal cells around the shocker,
				//so every cell next to it is unsafe to stop on
				if (b instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu.ShockerAbility){
					int at = ((com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu.ShockerAbility) b).shockerPos;
					if (at < 0 || at >= level().length()) continue;
					if (mark == null) mark = new boolean[level().length()];
					for (int c = 0; c < level().length(); c++) if (level().distance(c, at) <= 1) mark[c] = true;
				}
			}
		}
		for (Class<? extends com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob> k : java.util.Arrays.asList(
				com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu.FireAbility.FireBlob.class,
				com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu.ShockerAbility.ShockerBlob.class)){
			com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob b = level().blobs.get(k);
			if (b == null || b.volume <= 0 || b.cur == null) continue;
			if (mark == null) mark = new boolean[level().length()];
			for (int c = 0; c < level().length(); c++) if (b.cur[c] > 0) mark[c] = true;
		}
		SimNav.extraDanger = mark;
	}

	//Tengu aims twice as well at range as up close (the game gives him accuracy 20 at range, 10 next to the hero),
	//so the hero closes in instead of trading shots from across the room
	private String tenguRules(List<Mob> foes){
		Mob tengu = null;
		for (Mob m : foes) if (m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu) tengu = m;
		if (tengu == null || level().adjacent(tengu.pos, hero().pos) || tried("tenguchase", 600)) return null;
		SimNav nav = nav(false);
		int goal = nav.approach(level(), tengu.pos);
		if (goal < 0 || goal == hero().pos) return null;
		//more than two steps away with a shot that cannot miss or a bow in hand: shooting now beats walking under fire
		if (nav.dist[goal] > 2 && new Ballistica(hero().pos, tengu.pos, Ballistica.PROJECTILE).collisionPos == tengu.pos){
			MagesStaff staff = find(MagesStaff.class);
			if (staff != null && staffCharges(staff) > 0) return null;
			SpiritBow bow = find(SpiritBow.class);
			if (bow != null && has(bow, SpiritBow.AC_SHOOT)) return null;
			for (Item i : items()) if (i instanceof Wand && ((Wand) i).curCharges > 0) return null;
		}
		return stepToward(nav, goal, "to get next to Tengu (his aim is half as good up close)");
	}

	private String gooRules(List<Mob> foes){
		Hero h = hero();
		com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo goo = null;
		for (Mob m : foes) if (m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo) goo = (com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo) m;
		if (goo == null) return null;
		Object p = SimUi.field(goo, "pumpedUp");
		int pumped = p instanceof Integer ? (Integer) p : 0;
		SimNav nav = nav(false);
		//Pumping up takes Goo two turns, then it hits for triple at up to 2 cells. If the hero is more than 2 cells away
		//when it would swing, the pump is wasted. So: right after it starts (two moves left) or one turn in (one move
		//left), step away only if that many moves really end more than 2 cells from it. Otherwise running just gives up
		//swings and still takes the hit, so the hero stays and keeps hitting (healing first if the big hit could kill).
		if (pumped > 0 && level().distance(h.pos, goo.pos) <= 2){
			int movesLeft = pumped >= 2 ? 1 : 2;
			int best = -1;
			for (int c = 0; c < level().length(); c++){
				if (!nav.reachable(c) || nav.dist[c] < 1 || nav.dist[c] > movesLeft || level().distance(c, goo.pos) <= 2) continue;
				//water first (ooze), then the shorter walk
				int rank = (level().water[c] ? 0 : 10) + nav.dist[c];
				if (best < 0 || rank < (level().water[best] ? 0 : 10) + nav.dist[best]) best = c;
			}
			if (best >= 0){
				String step = stepToward(nav, best, "out of reach while Goo pumps up");
				if (step != null) return step;
			}
			//no way out in time: do not wander off to a better spot now, fight
			return null;
		}
		//Where to stand. Ooze is what kills here: it burns every turn for 20 turns, straight through armor, and one hit
		//in three puts it back. Water under the hero ends it at once, so the hero fights from water and stays there.
		//Goo healing in water (1 a turn) matters less, so dry floor around the hero's puddle is only a bonus.
		boolean oozed = h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Ooze.class) != null;
		if (oozed && !level().water[h.pos] && !tried("goowash", 80)){
			int best = -1;
			for (int c = 0; c < level().length(); c++){
				if (!level().water[c] || !nav.reachable(c) || nav.dist[c] > 6 || Actor.findChar(c) != null) continue;
				if (best < 0 || nav.dist[c] < nav.dist[best]) best = c;
			}
			if (best >= 0){
				String step = stepToward(nav, best, "into water to wash the ooze off");
				if (step != null) return step;
			}
		}
		int here = gooSpot(h.pos, goo.pos);
		if (!level().water[h.pos] && !tried("goospot", 60)){
			int best = -1, bestScore = here;
			for (int c = 0; c < level().length(); c++){
				if (!nav.reachable(c) || nav.dist[c] > 8 || c == goo.pos || Actor.findChar(c) != null) continue;
				int score = gooSpot(c, goo.pos) + nav.dist[c];
				if (score < bestScore - 3){ bestScore = score; best = c; }
			}
			if (best >= 0){
				String step = stepToward(nav, best, "to fight Goo standing in water");
				if (step != null) return step;
			}
		}
		//standing in water: let Goo come instead of walking out to meet it
		holdGround = level().water[h.pos] && !level().adjacent(h.pos, goo.pos) && !tried("goohold", 60);
		return null;
	}

	//lower is better: 30 points if the cell is dry (ooze stays on the hero), 3 for each water cell next to it (Goo
	//would stand there and heal)
	private int gooSpot(int c, int gooPos){
		int score = level().water[c] ? 0 : 30;
		for (int d : PathFinder.NEIGHBOURS8){
			int n = c + d;
			if (n < 0 || n >= level().length() || !level().passable[n]) continue;
			if (level().water[n]) score += 3;
		}
		return score;
	}

	private int openNeighbours(int c){
		int n = 0;
		for (int d : PathFinder.NEIGHBOURS8){
			int x = c + d;
			if (x >= 0 && x < level().length() && level().passable[x]) n++;
		}
		return n;
	}

	//running away from something next to you only gives it free hits; the bot escapes only by stairs that are close
	private long lastEscapeTurn = -1000;

	private String retreat(List<Mob> foes){
		//one stair escape at a time: taking stairs costs no turns, so escaping again at once would loop between two floors
		if (com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn() - lastEscapeTurn < 50) return null;
		//a sealed boss floor has no stairs to escape by
		if (level().locked) return null;
		SimNav nav = nav(false);
		int best = -1;
		for (LevelTransition t : level().transitions){
			//only the way back up: running down the stairs from a fight lands a hurt hero on a harder floor
			if (t.type != LevelTransition.Type.REGULAR_ENTRANCE || Dungeon.depth <= 1) continue;
			int c = t.cell();
			if (c == hero().pos && !level().locked){
				lastEscapeTurn = com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn();
				return tap(c, "escape (low health) by the stairs at");
			}
			if (nav.reachable(c) && nav.dist[c] <= 6 && (best < 0 || nav.dist[c] < nav.dist[best])) best = c;
		}
		//never a retreat that needs outrunning something faster than the hero
		if (best >= 0 && FightJudge.enabled && !FightPlan.canFleeTo(level(), hero(), foes, nav(true), nav.dist[best])) return null;
		if (best >= 0){
			whyLeaving = "fled upstairs from a fight it was losing (" + hero().HP + " of " + hero().HT + " health)";
			fledAt = com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn();
			return stepToward(nav, best, "escape to the stairs");
		}
		//no stairs close by: running across open floor only gives the enemy free hits, so stand and fight
		return null;
	}

	private String chokePoint(List<Mob> foes){
		int here = openNeighbours(hero().pos);
		if (here <= 2) return null;
		SimNav nav = nav(false);
		int best = -1, bestOpen = here;
		for (int d : PathFinder.NEIGHBOURS8){
			int c = hero().pos + d;
			if (!nav.reachable(c) || nav.dist[c] != 1) continue;
			int open = openNeighbours(c);
			if (open < bestOpen){ bestOpen = open; best = c; }
		}
		if (best < 0 || bestOpen > 2) return null;
		return tap(best, "step into a corridor to fight one at a time at");
	}

	private static int staffCharges(MagesStaff staff){
		Object w = SimUi.field(staff, "wand");
		return w instanceof Wand ? ((Wand) w).curCharges : 0;
	}

	private Mob lastAttack;
	private float lastAttackTime;
	//weapons whose ability the game refused on an enemy next to the hero: they need the enemy two tiles away
	private final java.util.Set<Class<?>> lungeWeapons = new java.util.HashSet<>(java.util.Arrays.asList(
			com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Rapier.class));
	private Class<?> abilityWeapon;
	private float abilityAt;
	private boolean abilityAdjacent;
	private final Map<Integer, Float> refusedAttack = new HashMap<>();
	String refusedAttackNote;

	//everything that decides whether an attack can happen, for reports
	String attackDiagnosis(Mob m){
		Hero h = hero();
		StringBuilder b = new StringBuilder();
		b.append("target ").append(m.getClass().getSimpleName()).append(" at ").append(cell(m.pos)).append(" alive=").append(m.isAlive())
				.append(" alignment=").append(m.alignment).append(" state=").append(m.state == null ? "null" : m.state.getClass().getSimpleName())
				.append(" invisible=").append(m.invisible).append(" HP ").append(m.HP).append('/').append(m.HT).append('\n');
		b.append("hero at ").append(cell(h.pos)).append(" canAttack=").append(h.canAttack(m)).append(" charmedBy=").append(h.isCharmedBy(m))
				.append(" heroSeesIt=").append(h.fieldOfView != null && h.fieldOfView[m.pos]).append(" adjacent=").append(level().adjacent(h.pos, m.pos))
				.append(" rooted=").append(h.rooted).append(" paralysed=").append(h.paralysed).append('\n');
		b.append("hero effects: ");
		for (com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff x : h.buffs()) b.append(x.getClass().getSimpleName()).append(' ');
		b.append("\ntarget effects: ");
		for (com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff x : m.buffs()) b.append(x.getClass().getSimpleName()).append(' ');
		b.append("\nterrain: hero ").append(level().map[h.pos]).append(", target ").append(level().map[m.pos]);
		b.append("\nweapon: ").append(h.belongings.attackingWeapon() == null ? "none" : h.belongings.attackingWeapon().getClass().getSimpleName());
		return b.toString();
	}

	private String drinkDew(){
		if (clueless()) return null;
		com.shatteredpixel.shatteredpixeldungeon.items.Waterskin skin = find(com.shatteredpixel.shatteredpixeldungeon.items.Waterskin.class);
		if (skin == null) return null;
		Object v = SimUi.field(skin, "volume");
		int dew = v instanceof Integer ? (Integer) v : 0;
		//each drop heals about 5% of max health; worth a turn from 3 drops up
		if (dew < 3 || !has(skin, "DRINK") || tried("dew@" + (int) Actor.now(), 1)) return null;
		return use(skin, "DRINK");
	}

	private static boolean harmful(Potion p){
		return p instanceof PotionOfLiquidFlame || p instanceof PotionOfToxicGas || p instanceof PotionOfParalyticGas
				|| p instanceof PotionOfFrost || p instanceof PotionOfCorrosiveGas;
	}

	//---- items -----------------------------------------------------------------------------------------------

	private int foodCount(){
		int n = 0;
		for (Item i : items()) if (i instanceof Food) n += i.quantity();
		return n;
	}

	private Food bestFood(){
		Food best = null;
		for (Item i : items()){
			if (!(i instanceof Food)) continue;
			//raw blandfruit can't be eaten (the game says so); it needs cooking first
			if (i instanceof com.shatteredpixel.shatteredpixeldungeon.items.food.Blandfruit
					&& ((com.shatteredpixel.shatteredpixeldungeon.items.food.Blandfruit) i).potionAttrib == null) continue;
			if (best == null || ((Food) i).energy > best.energy) best = (Food) i;
		}
		//Play like Chris: mystery meat only when it is the only food and the hero is starving
		if (chris()){
			Food other = null;
			for (Item i : items()){
				if (!(i instanceof Food) || i instanceof com.shatteredpixel.shatteredpixeldungeon.items.food.MysteryMeat) continue;
				if (i instanceof com.shatteredpixel.shatteredpixeldungeon.items.food.Blandfruit
						&& ((com.shatteredpixel.shatteredpixeldungeon.items.food.Blandfruit) i).potionAttrib == null) continue;
				if (other == null || ((Food) i).energy > other.energy) other = (Food) i;
			}
			if (other != null) return other;
			Hunger hg = hero().buff(Hunger.class);
			if (best instanceof com.shatteredpixel.shatteredpixeldungeon.items.food.MysteryMeat && (hg == null || !hg.isStarving())) return null;
		}
		return best;
	}

	//Average judges by tier like a new player; Smart and Expert compare the real numbers
	private int weaponValue(MeleeWeapon w){
		if (!smart()) return w.tier * 10;
		try { return w.min() + w.max(); } catch (Throwable t){ return w.tier * 10; }
	}

	private int armorValue(Armor a){
		if (!smart()) return a.tier * 10;
		try { return a.DRMax(); } catch (Throwable t){ return a.tier * 10; }
	}

	private String manageItems(){
		Hero h = hero();
		//equipment
		if (!(h.heroClass == HeroClass.MAGE && h.belongings.weapon() instanceof MagesStaff)){
			MeleeWeapon better = null;
			MeleeWeapon cur = h.belongings.weapon() instanceof MeleeWeapon ? (MeleeWeapon) h.belongings.weapon() : null;
			for (Item i : items()){
				if (!(i instanceof MeleeWeapon) || i.isEquipped(h) || (i.cursedKnown && i.cursed)) continue;
				//found weapons and armor are tried on unidentified, the way players do (a Cautious bot waits until it knows)
				if (!i.isIdentified() && aggression == SimProfile.Aggression.CAUTIOUS && !clueless()) continue;
				MeleeWeapon m = (MeleeWeapon) i;
				if (!clueless() && m.STRReq() > h.STR()) continue;
				if (weaponValue(m) > (cur == null ? 0 : weaponValue(cur)) && (better == null || weaponValue(m) > weaponValue(better))) better = m;
			}
			if (better != null && !tried("equip" + better.getClass().getName(), 2)) return use(better, EquipableItem.AC_EQUIP);
		}
		Armor cur = h.belongings.armor();
		for (Item i : items()){
			if (!(i instanceof Armor) || i.isEquipped(h) || (i.cursedKnown && i.cursed)) continue;
			//found weapons and armor are tried on unidentified, the way players do (a Cautious bot waits until it knows)
				if (!i.isIdentified() && aggression == SimProfile.Aggression.CAUTIOUS && !clueless()) continue;
			if (!clueless() && ((Armor) i).STRReq() > h.STR()) continue;
			if (armorValue((Armor) i) > (cur == null ? 0 : armorValue(cur)) && !tried("equip" + i.getClass().getName(), 2)) return use(i, EquipableItem.AC_EQUIP);
		}
		for (Item i : items()){
			if ((i instanceof Ring && habits.is("superstition", "Rings")) || (i instanceof Artifact && habits.is("superstition", "Artifacts"))) continue;
			if ((i instanceof Ring || i instanceof Artifact) && !i.isEquipped(h) && !(i.cursedKnown && i.cursed)
					&& (i.isIdentified() || wearUnidentified || clueless())
					&& (h.belongings.ring() == null || h.belongings.misc() == null || (i instanceof Artifact && h.belongings.artifact() == null))
					&& !tried("equip" + i.getClass().getName(), 2)) return use(i, EquipableItem.AC_EQUIP);
		}
		//Play like Chris, in his words: "I only read it when I know for certain it can't be any other scroll... By the
		//end of the floor I know for a fact the one with 3 scrolls is upgrade." Three or more of one unknown scroll,
		//and no other unknown scroll in threes: that stack is upgrade, and he reads it as such, when he is wearing
		//something he would upgrade. (A pair is only a suspicion: never read, see suspectedUpgrade.)
		if (chris()){
			Item sure = certainUpgradeStack();
			if (sure != null && has(sure, Scroll.AC_READ) && !tried("sureupgrade@" + (int) Actor.now(), 1)){
				boolean target = false;
				for (Item c : h.belongings) if (chrisUpgradeWeight(c) > 0) target = true;
				if (target) return use(sure, Scroll.AC_READ) + " (three or more of one unknown scroll: it can only be upgrade)";
			}
		}
		//Play like Chris: "save dew to bless the ankh". The game offers Bless on an ankh once the waterskin is full.
		if (chris()){
			for (Item i : items()){
				if (i instanceof Ankh && has(i, Ankh.AC_BLESS) && !tried("bless", 3)) return use(i, Ankh.AC_BLESS);
			}
		}
		//known good consumables
		for (Item i : items()){
			if (i instanceof PotionOfStrength && ((Potion) i).isKnown()) return use(i, Potion.AC_DRINK);
			if (i instanceof PotionOfExperience && ((Potion) i).isKnown()) return use(i, Potion.AC_DRINK);
			if (i instanceof ScrollOfUpgrade && ((Scroll) i).isKnown()){
				//not Clueless: scrolls put into starting cloth are lost when real armor turns up, so they keep them
				//for the first three floors while still in tier 1 armor (a Mage's go into the staff either way)
				boolean hold = !clueless() && Dungeon.depth < 4 && !(h.belongings.weapon() instanceof MagesStaff)
						&& (h.belongings.armor() == null || h.belongings.armor().tier <= 1);
				//Play like Chris keeps the scroll until there is something he would put it into (see chrisUpgradeTarget),
				//and then uses it at once, on any floor
				if (chris()){
					hold = true;
					for (Item c : h.belongings) if (chrisUpgradeWeight(c) > 0) hold = false;
				}
				if (!hold) return use(i, Scroll.AC_READ);
			}
		}
		//identify by use, like a player: read unknown scrolls, drink unknown potions at full health
		for (Item i : items()){
			//not while shut in the room below a weak floor: an unknown scroll read there was teleportation, and the loot
			//and the key stayed behind
			if (pitLootPending()) break;
			//(PC experiment -Dapd.sim.x=readscrolls: the profile test-reads unknown scrolls, all but the suspected upgrade)
			if (habits.is("superstition", "Scrolls") && !(chris() && x("readscrolls"))) break;
			//Play like Chris never reads a scroll he suspects is the upgrade scroll until it is identified. The upgrade
			//scroll is the commonest scroll, so the suspect is the unknown scroll he holds most copies of (two or more).
			if (chris() && i == suspectedUpgrade()) continue;
			if (i instanceof Scroll && !((Scroll) i).isKnown() && has(i, Scroll.AC_READ) && !tried("read" + i.getClass().getName(), 2)
					&& rng.nextFloat() < tryUnknownChance) return use(i, Scroll.AC_READ);
		}
		if (h.HP >= h.HT * (aggression == SimProfile.Aggression.RECKLESS ? 0.3f : 0.9f)){
			//Smart and Expert test unknown potions standing in water (fire goes out at once), when safe water is close
			boolean unknownPotion = false;
			for (Item i : items()) if (i instanceof Potion && !((Potion) i).isKnown() && attempts.getOrDefault("drink" + i.getClass().getName(), 0) < 2) unknownPotion = true;
			if (unknownPotion && smart() && !level().water[h.pos] && !tried("towater", 40)){
				SimNav wn = nav(false);
				int best = -1;
				for (int c = 0; c < level().length(); c++){
					if (level().water[c] && wn.reachable(c) && wn.dist[c] <= 10 && (best < 0 || wn.dist[c] < wn.dist[best])) best = c;
				}
				if (best >= 0){
					String step = stepToward(wn, best, "to water before testing a potion");
					if (step != null) return step;
				}
			}
			for (Item i : items()){
				if (habits.is("superstition", "Potions")) break;
				if (i instanceof Potion && !((Potion) i).isKnown() && has(i, Potion.AC_DRINK) && !tried("drink" + i.getClass().getName(), 2)
						&& rng.nextFloat() < tryUnknownChance) return use(i, Potion.AC_DRINK);
			}
		}
		//known scrolls that do something useful out of combat (identify, remove curse, mapping, ...): read surplus ones
		for (Item i : items()){
			//Item use: a Hoarder keeps them all, a Spender reads even the last one; Balanced and Auto read only spares
			if (habits.is("itemUse", "Hoarder")) break;
			//Play like Chris: magic mapping only after floor 5
			if (chris() && i instanceof com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfMagicMapping && Dungeon.depth <= 5) continue;
			if (i instanceof Scroll && ((Scroll) i).isKnown() && !(i instanceof ScrollOfUpgrade) && i.quantity() > (habits.is("itemUse", "Spender") ? 0 : 1) && has(i, Scroll.AC_READ)
					&& !tried("surplus" + i.getClass().getName() + i.quantity(), 1)) return use(i, Scroll.AC_READ);
		}
		return null;
	}

	//---- the floor -------------------------------------------------------------------------------------------

	private boolean wantHeap(Heap heap){
		if (heap == null || heap.isEmpty() || heap.hidden) return false;
		//the early guidebook pages are placed with deliberately unseeded randomness (so meta progression never changes level
		//generation); going for them would make the same seed play differently each time, so the bot leaves them
		Item top = heap.peek();
		if (top instanceof com.shatteredpixel.shatteredpixeldungeon.items.journal.Guidebook
				|| top instanceof com.shatteredpixel.shatteredpixeldungeon.items.journal.GuidePage) return false;
		switch (heap.type){
			case TOMB:
				//Play like Chris opens every chest, tomb and skeleton, but a tomb or skeleton can let a wraith out, so he
				//does it at 90 percent health or better (and comes back to it otherwise: it stays on the list)
				if (chris()) return !x("tomb") && hero().HP >= hero().HT * 0.9f;
				//opening a tomb wakes wraiths: an optional fight, for bold bots in good health only (Clueless opens everything)
				return clueless() || (optionalFights && aggression.ordinal() >= SimProfile.Aggression.AGGRESSIVE.ordinal()
						&& hero().HP >= hero().HT * 0.8f);
			case SKELETON:
			case REMAINS:
				//may hold a cursed item that summons a wraith: not for Cautious bots, and not when hurt
				//a wraith dodges about nine melee swings in ten, so a weak hero loses that fight: Normal bots wait until
				//they have some health to spend (level 5 and up, nearly full health); bold bots just need to be healthy
				if (clueless()) return true;
				//(the skeleton in the closed room below a weak floor holds the key out of it: there is no waiting for
				//full health there, only for the bleeding from the fall to stop)
				//(a cursed item in it lets a wraith out, and one run died to that at 8 health of 25: the closed room is
				//safe to rest in, so he rests to four fifths health first unless he is hungry)
				if (chris() && pitLootPending()) return hero().buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Bleeding.class) == null
						&& (hero().HP >= hero().HT * 0.8f || pitTooHungryToRest());
				if (chris()) return hero().HP >= hero().HT * 0.9f;
				if (aggression == SimProfile.Aggression.CAUTIOUS) return false;
				if (aggression == SimProfile.Aggression.NORMAL) return hero().lvl >= 5 && hero().HP >= hero().HT * 0.9f;
				return hero().HP >= hero().HT * 0.6f;
			case FOR_SALE:
				return wantToBuy(heap);
			case LOCKED_CHEST:
				return Notes.keyCount(new GoldenKey(Dungeon.depth)) > 0;
			case CRYSTAL_CHEST:
				return Notes.keyCount(new CrystalKey(Dungeon.depth)) > 0;
			default:
				return true;
		}
	}

	//What an item in the shop is worth to this hero right now (0 = leave it). Gold is short on floor 6, so what is
	//bought first matters: armor the hero can wear that beats what is worn, then a better weapon, then healing,
	//an ankh, food when the pack is low on it. Anything else only with gold to spare.
	private int shopScore(Item i){
		if (i == null) return 0;
		int price = Shopkeeper.sellPrice(i);
		if (price > Dungeon.gold) return 0;
		Hero h = hero();
		//Shopping: Nothing, Healing only, Best item (one purchase a shop, the top of the list below), Everything it can
		//afford. Auto: the list below, best first, as before.
		String shopping = habits.get("shopping");
		if (shopping.equals("Nothing")) return 0;
		if (shopping.equals("Healing only")) return i instanceof PotionOfHealing ? 70 : 0;
		if (shopping.equals("Best item") && boughtOnFloor == Dungeon.depth) return 0;
		if (clueless()) return 1 + rng.nextInt(5);
		//First bag bought: that bag goes to the top of the list until it is owned
		String bag = habits.get("firstBag");
		if (!bag.equals(BotSettings.AUTO) && i instanceof Bag && nameOf(i).equalsIgnoreCase(bag)) return 200;
		//Favorite item type: anything of that type the gold reaches is wanted
		String fav = habits.get("favorite");
		if ((fav.equals("Wands") && i instanceof Wand) || (fav.equals("Rings") && i instanceof Ring) || (fav.equals("Artifacts") && i instanceof Artifact)
				|| (fav.equals("Missiles") && i instanceof MissileWeapon)) return 150;
		if (shopping.equals("Everything it can afford")){
			int base = shopScoreBase(i);
			return base > 0 ? base : 5;
		}
		return shopScoreBase(i);
	}

	private int boughtOnFloor = -1;

	private int shopScoreBase(Item i){
		int price = Shopkeeper.sellPrice(i);
		Hero h = hero();
		if (i instanceof Armor){
			Armor worn = h.belongings.armor();
			if (((Armor) i).STRReq() <= h.STR() && (worn == null || ((Armor) i).tier > worn.tier)) return 100 + ((Armor) i).tier;
			return 0;
		}
		if (i instanceof MeleeWeapon && !(h.belongings.weapon() instanceof MagesStaff)){
			MeleeWeapon held = h.belongings.weapon() instanceof MeleeWeapon ? (MeleeWeapon) h.belongings.weapon() : null;
			if (((MeleeWeapon) i).STRReq() <= h.STR() && (held == null || ((MeleeWeapon) i).tier > held.tier)) return 80 + ((MeleeWeapon) i).tier;
			return 0;
		}
		if (i instanceof PotionOfHealing) return 70;
		if (i instanceof Ankh) return 60;
		if (i instanceof Food){
			int held = 0;
			for (Item f : items()) if (f instanceof Food) held += f.quantity();
			return held < 2 ? 50 : 0;
		}
		return Dungeon.gold > price * 3 ? 10 : 0;
	}

	private boolean wantToBuy(Heap heap){
		int mine = shopScore(heap.peek());
		if (mine <= 0) return false;
		//only the best thing on offer that the gold reaches; the next best is looked at again after buying it
		for (Heap other : level().heaps.valueList()){
			if (other == heap || other.type != Heap.Type.FOR_SALE || other.isEmpty()) continue;
			if (!(level().visited[other.pos] || level().mapped[other.pos] || level().heroFOV[other.pos])) continue;
			if (attempts.getOrDefault("heap" + other.pos + ":" + other.size(), 0) >= 3) continue;
			if (shopScore(other.peek()) > mine) return false;
		}
		return true;
	}

	private String loot(SimNav nav){
		Heap best = null;
		int bestDist = Integer.MAX_VALUE;
		for (Heap heap : level().heaps.valueList()){
			if (!wantHeap(heap)) continue;
			if (heap.type == Heap.Type.CRYSTAL_CHEST && liveCrystalMimic() != null) continue;
			if (heap.type == Heap.Type.CRYSTAL_CHEST && chris() && betterCrystalChest(heap)) continue;
			if (!(level().visited[heap.pos] || level().mapped[heap.pos] || level().heroFOV[heap.pos])) continue;
			if (attempts.getOrDefault("heap" + heap.pos + ":" + heap.size(), 0) >= 3) continue;
			//loot in or beside a piranha's water is bait: left alone until the careful rules are relaxed
			//(it used to be allowed once the bot ran out of other things to do, and bots died walking back and forth to it)
			if (piranhaFloor && !clueless() && nearDeepWater(heap.pos)) continue;
			int target = heap.type == Heap.Type.HEAP || heap.type == Heap.Type.FOR_SALE ? heap.pos : nav.approach(level(), heap.pos);
			if (target < 0 || !nav.reachable(target)) continue;
			int d = nav.dist[target];
			//Greed: Never leaves gold that is not underfoot or next to the hero, Sometimes only fetches it within 6 steps
			if (heap.type == Heap.Type.HEAP && heap.peek() instanceof com.shatteredpixel.shatteredpixeldungeon.items.Gold
					&& ((habits.is("greed", "Never") && d > 1) || (habits.is("greed", "Sometimes") && d > 6))) continue;
			if (d < bestDist){ bestDist = d; best = heap; }
		}
		if (best == null) return null;
		tried("heap" + best.pos + ":" + best.size(), 3);
		if (best.pos == hero().pos || level().adjacent(best.pos, hero().pos)){
			if (best.type == Heap.Type.FOR_SALE) boughtOnFloor = Dungeon.depth;
			return tap(best.pos, (best.type == Heap.Type.FOR_SALE ? "buy " : best.type == Heap.Type.HEAP ? "pick up " : "open ") + nameOf(best.peek()) + " at");
		}
		attempts.put("heap" + best.pos + ":" + best.size(), attempts.get("heap" + best.pos + ":" + best.size()) - 1);
		int goal = best.type == Heap.Type.HEAP || best.type == Heap.Type.FOR_SALE ? best.pos : nav.approach(level(), best.pos);
		return stepToward(nav, goal, "to " + nameOf(best.peek()));
	}

	private String talk(SimNav nav){
		for (Mob m : level().mobs.toArray(new Mob[0])){
			if (!(m instanceof NPC) || m instanceof Shopkeeper || !m.isAlive() || !level().heroFOV[m.pos]) continue;
			if (!m.heroShouldInteract()) continue;
			if (habits.is("quests", "Easy ones") && !(m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost)
					&& !(m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker)) continue;
			Float last = npcTalkedAt.get(m.id());
			if (last != null && Actor.now() - last < 400) continue;
			if (level().adjacent(m.pos, hero().pos)){
				npcTalkedAt.put(m.id(), Actor.now());
				return tap(m.pos, "talk to " + nameOf(m) + " at");
			}
			int goal = nav.approach(level(), m.pos);
			if (goal >= 0 && goal != hero().pos){
				String s = stepToward(nav, goal, "to talk to " + nameOf(m));
				if (s != null) return s;
			}
		}
		return null;
	}

	private String unlock(SimNav nav){
		boolean iron = Notes.keyCount(new IronKey(Dungeon.depth)) > 0;
		boolean crystal = Notes.keyCount(new CrystalKey(Dungeon.depth)) > 0;
		//the boss drops a worn key that opens the locked way down
		boolean worn = Notes.keyCount(new com.shatteredpixel.shatteredpixeldungeon.items.keys.WornKey(Dungeon.depth)) > 0;
		if (!iron && !crystal && !worn) return null;
		Set<Integer> chrisCrystal = crystal && habits.is("playLikeChris", "On") ? chrisCrystalDoors() : null;
		int best = -1, bestDist = Integer.MAX_VALUE;
		for (int i = 0; i < level().length(); i++){
			int t = level().map[i];
			if (!(level().visited[i] || level().mapped[i])) continue;
			if (!((t == Terrain.LOCKED_DOOR && iron) || (t == Terrain.CRYSTAL_DOOR && crystal) || (t == Terrain.LOCKED_EXIT && worn))) continue;
			if (t == Terrain.CRYSTAL_DOOR && chrisCrystal != null && !chrisCrystal.contains(i) && inCrystalPathRoom(i)) continue;
			int a = nav.approach(level(), i);
			if (a < 0 || attempts.getOrDefault("door" + i, 0) >= 4) continue;
			if (nav.dist[a] < bestDist){ bestDist = nav.dist[a]; best = i; }
		}
		if (best < 0) return null;
		if (level().adjacent(best, hero().pos)){
			tried("door" + best, 4);
			return tap(best, "unlock door at");
		}
		return stepToward(nav, nav.approach(level(), best), "to a locked door");
	}

	private boolean unknown(int c){
		return !level().visited[c] && !level().mapped[c];
	}

	private boolean isFrontier(int c){
		int w = level().width();
		for (int d : PathFinder.NEIGHBOURS8){
			int n = c + d;
			if (n < 0 || n >= level().length() || Math.abs(n % w - c % w) > 1) continue;
			if (unknown(n)) return true;
		}
		return false;
	}

	private String explore(SimNav nav){
		if (exploreGoal >= 0 && exploreGoal != hero().pos && nav.reachable(exploreGoal) && !doneFrontier.contains(exploreGoal) && isFrontier(exploreGoal)
				&& attempts.getOrDefault("front" + exploreGoal, 0) <= 40){
			tried("front" + exploreGoal, 1000);
			String step = stepToward(nav, exploreGoal, "exploring");
			if (step != null) return step;
		}
		if (exploreGoal == hero().pos) doneFrontier.add(exploreGoal);
		exploreGoal = -1;
		int best = -1, bestDist = Integer.MAX_VALUE;
		int w = level().width();
		for (int c = 0; c < level().length(); c++){
			if (!nav.reachable(c) || doneFrontier.contains(c)) continue;
			boolean frontier = false;
			for (int d : PathFinder.NEIGHBOURS8){
				int n = c + d;
				if (n < 0 || n >= level().length() || Math.abs(n % w - c % w) > 1) continue;
				if (unknown(n)){ frontier = true; break; }
			}
			if (!frontier) continue;
			if (nav.dist[c] < bestDist){ bestDist = nav.dist[c]; best = c; }
		}
		if (best < 0) return null;
		if (best == hero().pos){
			doneFrontier.add(best);
			return explore(nav);
		}
		if (attempts.getOrDefault("front" + best, 0) > 40){
			doneFrontier.add(best);
			return explore(nav);
		}
		tried("front" + best, 1000);
		exploreGoal = best;
		return stepToward(nav, best, "exploring");
	}

	private boolean nearDeepWater(int c){
		if (piranhaWater == null) return false;
		for (int d : PathFinder.NEIGHBOURS9){
			int n = c + d;
			if (n >= 0 && n < level().length() && piranhaWater[n]) return true;
		}
		return false;
	}

	private boolean exitReachable(SimNav nav){
		LevelTransition exit = level().getTransition(LevelTransition.Type.REGULAR_EXIT);
		return exit != null && (level().visited[exit.cell()] || level().mapped[exit.cell()]) && nav.reachable(exit.cell()) && !level().locked;
	}

	private String descend(SimNav nav){
		LevelTransition exit = level().getTransition(LevelTransition.Type.REGULAR_EXIT);
		if (exit == null) return null;
		int cell = exit.cell();
		if (!(level().visited[cell] || level().mapped[cell])) return null;
		if (level().locked) return null;
		if (hero().pos == cell || level().adjacent(hero().pos, cell)){
			//a boss waits on every fifth floor: go down healthy (not Clueless, not Reckless), as long as food allows
			Hunger hg = hero().buff(Hunger.class);
			if ((Dungeon.depth + 1) % 5 == 0 && !clueless() && aggression != SimProfile.Aggression.RECKLESS
					&& hero().HP < hero().HT * 0.9f && (hg == null || !hg.isHungry()) && Actor.now() >= noRestUntil && !tried("bossrest", 6)){
				hero().rest(true);
				return "rest before the boss floor";
			}
			//Just fled up these stairs from a fight it was losing: walking straight back down at the same health is how it
			//died on the owner's seed. Wait at the top until back to half health (whatever the Resting setting says; this
			//is not resting to explore, it is not walking back into the thing that nearly killed it), 400 turns at most,
			//and not while starving.
			if (fledAt >= 0 && com.shatteredpixel.shatteredpixeldungeon.Statistics.apdTurn() - fledAt < 400 && hero().HP < hero().HT * 0.5f && (hg == null || !hg.isStarving()) && hostiles().isEmpty()){
				hero().rest(false);
				return "wait at the top of the stairs to recover after fleeing (" + hero().HP + " of " + hero().HT + " health)";
			}
			if (tried("descend", 30)) return null;
			trackFloor(true);
			if (whyLeaving.isEmpty()) whyLeaving = "took the stairs before the floor was explored (nothing else it wanted here)";
			tookStairs = true;
			return tap(cell, "go down the stairs (" + floorSeenNow + "% of this floor seen, leaving because: " + whyLeaving + ") at");
		}
		if (!nav.reachable(cell)) return null;
		return stepToward(nav, cell, "to the stairs down");
	}

	//how much of the floor's walkable ground the hero has seen (for the log: is the bot leaving floors half looked at?)
	private int exploredPercent(){
		int seen = 0, all = 0;
		for (int c = 0; c < level().length(); c++){
			if (!level().passable[c] && !level().avoid[c]) continue;
			all++;
			if (level().visited[c] || level().mapped[c]) seen++;
		}
		return all == 0 ? 100 : seen * 100 / all;
	}

	private String ascend(SimNav nav){
		LevelTransition entrance = level().getTransition(LevelTransition.Type.REGULAR_ENTRANCE);
		if (entrance == null) return null;
		int cell = entrance.cell();
		if (hero().pos == cell || level().adjacent(hero().pos, cell)){
			if (tried("ascend", 30)) return null;
			whyLeaving = "going up with the Amulet";
			return tap(cell, "go up the stairs (carrying the Amulet) at");
		}
		if (!nav.reachable(cell)) return null;
		return stepToward(nav, cell, "to the stairs up");
	}

	//How hard the bot looks for hidden doors once a floor is explored. Wall search decides when it is set; on Auto the
	//Exploration tier does: Explorer searches, everyone else only when stuck (the old rule).
	private String searchMode(){
		//floor 1 never has a hidden door (the game gives it no chance of one and no secret rooms), as any player knows
		if (Dungeon.depth <= 1 && !clueless()) return "never";
		//nor does a boss floor
		if (Dungeon.bossLevel() && !clueless()) return "never";
		//just landed in the closed room below a weak floor: its loot and key first
		if (pitLootPending()) return "never";
		if (habits.is("wallSearch", "Never")) return "never";
		if (habits.is("wallSearch", "Dead ends only")) return "deadends";
		if (habits.is("wallSearch", "Every room")) return "everyroom";
		return habits.is("exploration", "Explorer") ? "suspicious" : "never";
	}

	//walls already covered by a search on purpose (a search reveals what is next to the hero, two tiles for a Rogue)
	private final Set<Integer> checkedWalls = new HashSet<>();
	//only spots in the room the hero is standing in (within 4 steps)
	private boolean searchNearOnly;
	private final Set<Integer> secretSpots = new HashSet<>();
	private boolean explorerSecondPass;
	private int secretSearches;

	//Could a hidden door be in this wall? Only if there is room for something behind it that the hero has never seen:
	//the tile behind the wall and a 3 by 3 block of ground beyond it are all unseen, and none of it is the map's edge.
	//A wall with a known room, corridor or more wall behind it cannot hide a door, in a room or in a hallway.
	//Play like Chris: searches on purpose on a floor he finished and did not magic-map, from his logs, by region:
	//Sewers 2-4: 27.4 a floor (102 floors); Prison 6-9: 18.4 (65); Caves 11-14: 14.4 (37); City 16-19: 18.8 (10 floors,
	//a small sample); Halls 21-24: only 2 floors, so the all-floors figure of 15 is used there. Floor 1 and boss
	//floors: none.
	private int chrisSearchCap(){
		int d = Dungeon.depth;
		if (d <= 1 || Dungeon.bossLevel()) return 0;
		if (d <= 4) return 27;
		if (d <= 9) return 18;
		if (d <= 14) return 14;
		if (d <= 19) return 19;
		return 15;
	}

	private boolean anyDoorPossible(int floorCell){
		int w = level().width();
		for (int d : PathFinder.NEIGHBOURS4){
			int n = floorCell + d;
			if (n < 0 || n >= level().length() || Math.abs(n % w - floorCell % w) > 1) continue;
			if (doorPossible(floorCell, d)) return true;
		}
		return false;
	}

	private boolean doorPossible(int floorCell, int d){
		int w = level().width(), len = level().length();
		int wall = floorCell + d;
		if (wall < 0 || wall >= len || !level().solid[wall] || checkedWalls.contains(wall)) return false;
		int t = level().map[wall];
		if (t != Terrain.WALL && t != Terrain.WALL_DECO && t != Terrain.SECRET_DOOR) return false;
		int centre = floorCell + d * 3;
		if (centre < 0 || centre >= len) return false;
		int cx = centre % w, cy = centre / w;
		if (cx < 2 || cy < 2 || cx >= w - 2 || cy >= level().height() - 2) return false;
		if (Math.abs(cx - floorCell % w) > 3) return false;
		for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++){
			if (!unknown(centre + dx + dy * w)) return false;
		}
		return true;
	}

	//One search at the next spot worth it, or null when this floor has had its share. Every mode only ever searches
	//beside a wall that could hide a door (see doorPossible), never on floor 1, never in a pool room.
	//Dead ends only: such a wall at the end of a corridor (a tile walled in on three sides). Explorer and Every room:
	//every such wall, in rooms and hallways alike.
	private String searchForSecrets(SimNav nav){
		String mode = searchMode();
		if (mode.equals("never")) return null;
		int cap = mode.equals("deadends") ? 12 : mode.equals("suspicious") ? 25 : 40;
		//Play like Chris: his logs have 11.2 searches on purpose per floor (6364 on 570 floors). Every search also
		//costs extra hunger in the game, and at up to 40 a floor the profile starved where he never does.
		if (chris() && !x("search40")) cap = Math.min(cap, chrisSearchCap());
		if (secretSearches >= cap) return null;
		int w = level().width(), len = level().length();
		int reach = hero().heroClass == HeroClass.ROGUE ? 2 : 1;
		int best = -1, bestDist = Integer.MAX_VALUE;
		for (int c = 0; c < len; c++){
			if (!nav.reachable(c) || secretSpots.contains(c)) continue;
			if (inPiranhaRoom(c)) continue;
			int walls = 0;
			boolean possible = false;
			for (int d : PathFinder.NEIGHBOURS4){
				int n = c + d;
				if (n < 0 || n >= len || Math.abs(n % w - c % w) > 1) continue;
				if (!level().solid[n]) continue;
				walls++;
				if (!possible) possible = doorPossible(c, d);
			}
			if (!possible || (mode.equals("deadends") && walls < 3)) continue;
			if (searchNearOnly && nav.dist[c] > 4) continue;
			if (nav.dist[c] < bestDist){ bestDist = nav.dist[c]; best = c; }
		}
		if (best < 0) return null;
		if (best == hero().pos){
			secretSpots.add(best);
			for (int dy = -reach; dy <= reach; dy++) for (int dx = -reach; dx <= reach; dx++){
				int n = best + dx + dy * w;
				if (n >= 0 && n < len && level().solid[n]) checkedWalls.add(n);
			}
			secretSearches++;
			searchesOnPurpose++;
			searchCounts.put(best, searchCounts.getOrDefault(best, 0) + 1);
			hero().search(true);
			return "search for a hidden door at " + cell(best) + " (unseen ground behind this wall; " + secretSearches + " of up to " + cap + " on this floor)";
		}
		String step = stepToward(nav, best, "to a wall that could hide a door");
		if (step == null) secretSpots.add(best);
		return step == null ? searchForSecrets(nav) : step;
	}

	//Tramples grass (the Tall grass setting, and Play like Chris): once nothing is left to explore, walk onto every
	//tile of tall grass the hero has seen and can reach. Grass hides what is behind it and drops dew and seeds.
	int idleWaits(){ return idleThisFloor; }

	private static boolean shooter(Mob m){
		return m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollTrickster
				|| m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Shaman
				|| m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Warlock
				|| m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM100
				|| m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Eye
				|| m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Scorpio
				|| m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Elemental;
	}

	private boolean seenFrom(int from, int cell){
		return new Ballistica(from, cell, Ballistica.PROJECTILE).collisionPos == cell;
	}

	private String breakLineOfSight(List<Mob> foes){
		Hero h = hero();
		List<Mob> shooters = new ArrayList<>();
		for (Mob m : foes){
			if (m.state == m.HUNTING && shooter(m) && level().distance(h.pos, m.pos) > 1 && level().distance(h.pos, m.pos) <= 8) shooters.add(m);
		}
		if (shooters.isEmpty()) return null;
		//"usually": one decision per shooter, four times in five
		Mob first = shooters.get(0);
		Boolean hideFrom = hidingFrom.get(first.id());
		if (hideFrom == null){ hideFrom = rng.nextInt(5) != 0; hidingFrom.put(first.id(), hideFrom); }
		if (!hideFrom) return null;
		boolean seen = false;
		for (Mob m : shooters) if (seenFrom(m.pos, h.pos)) seen = true;
		if (!seen){
			//out of its sight already: wait for it to come round, but not forever
			if (tried("hidewait" + first.id(), 12)) return null;
			h.rest(false);
			return "wait out of sight of " + first.name();
		}
		if (tried("hide" + first.id(), 10)) return null;
		SimNav nav = nav(false);
		int best = -1;
		for (int c = 0; c < level().length(); c++){
			if (!nav.reachable(c) || nav.dist[c] > 4 || c == h.pos || Actor.findChar(c) != null) continue;
			boolean hidden = true;
			for (Mob m : shooters) if (seenFrom(m.pos, c) || level().distance(m.pos, c) <= 1) hidden = false;
			if (!hidden) continue;
			if (best < 0 || nav.dist[c] < nav.dist[best]) best = c;
		}
		if (best < 0) return null;
		return stepToward(nav, best, "to break line of sight with " + first.name());
	}

	private final java.util.Map<Integer, Boolean> hidingFrom = new java.util.HashMap<>();

	private String huntWhenSealed(SimNav nav){
		int best = -1, bestDist = Integer.MAX_VALUE;
		for (int pass = 0; pass < 2 && best < 0; pass++){
			for (int c = 0; c < level().length(); c++){
				boolean grass = level().map[c] == Terrain.HIGH_GRASS || level().map[c] == Terrain.FURROWED_GRASS;
				if (pass == 0 ? !grass : level().heroFOV[c]) continue;
				if (!nav.reachable(c) || c == hero().pos || attempts.getOrDefault("hunt" + c, 0) >= 2) continue;
				if (nav.dist[c] < bestDist){ bestDist = nav.dist[c]; best = c; }
			}
		}
		if (best < 0) return null;
		if (nav.dist[best] <= 1) tried("hunt" + best, 2);
		String step = stepToward(nav, best, "to look for the boss");
		if (step == null) attempts.put("hunt" + best, 2);
		return step;
	}

	private String trampleGrass(SimNav nav){ return trampleGrass(nav, false); }

	//roomOnly: only the grass in the room the hero is standing in
	private String trampleGrass(SimNav nav, boolean roomOnly){
		if (!habits.is("grass", "Trample all of it")) return null;
		com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room here = null;
		if (roomOnly){
			if (!(level() instanceof com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel)) return null;
			here = ((com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel) level()).room(hero().pos);
			if (here == null) return null;
		}
		int best = -1, bestDist = Integer.MAX_VALUE;
		for (int c = 0; c < level().length(); c++){
			if (level().map[c] != Terrain.HIGH_GRASS && level().map[c] != Terrain.FURROWED_GRASS) continue;
			if (here != null && !here.inside(level().cellToPoint(c))) continue;
			if (!nav.reachable(c) || c == hero().pos || attempts.getOrDefault("grass" + c, 0) >= 2) continue;
			if (piranhaWater != null && nearDeepWater(c)) continue;
			if (nav.dist[c] < bestDist){ bestDist = nav.dist[c]; best = c; }
		}
		if (best < 0) return null;
		if (nav.dist[best] <= 1) tried("grass" + best, 2);
		String step = stepToward(nav, best, roomOnly ? "to trample this room's tall grass" : "to trample tall grass");
		if (step == null) attempts.put("grass" + best, 2);
		return step == null ? trampleGrass(nav, roomOnly) : step;
	}

	//---- Play like Chris: the crystal mimic and the sacrificial altar ---------------------------------------------

	private boolean chris(){ return habits.is("playLikeChris", "On"); }

	//---- Play like Chris: the room across the chasm (potion of levitation) -------------------------------------------
	//The room: a chest or pedestal on the far side of a floor that is all chasm, or all traps, with a potion of
	//levitation left somewhere on the same floor to cross it with. The bot knows the room by what a player sees: a
	//prize it can see, that it cannot walk to, but could reach if chasms and traps did not count.

	private int levPrize = -1, levEdge = -1;
	private boolean levDrunk;

	private SimNav flyingNav(){
		SimNav.flying = true;
		try { return new SimNav(level(), hero().pos, false, false); }
		finally { SimNav.flying = false; }
	}

	private String levitateForLoot(SimNav nav){
		Hero h = hero();
		boolean floating = h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Levitation.class) != null;
		//in the air: to the prize, open it, take it, and straight back to the edge
		if (levDrunk && levPrize >= 0){
			Heap prize = level().heaps.get(levPrize);
			if (floating){
				if (prize != null && !tried("levtake" + levPrize, 14)) return tap(levPrize, "cross on the potion of levitation to the prize at");
				if (h.pos != levEdge && !tried("levback" + levPrize, 14)) return tap(levEdge, "come back across before the potion of levitation ends, to");
			}
			levDrunk = false; levPrize = -1; levEdge = -1;
			return null;
		}
		Item potion = null;
		for (Item i : items()){
			if (i instanceof com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation && ((Potion) i).isKnown()) potion = i;
		}
		if (floating) return null;
		SimNav fly = null;
		for (Heap heap : level().heaps.valueList()){
			if (heap.type != Heap.Type.CHEST && heap.type != Heap.Type.HEAP) continue;
			if (!(level().visited[heap.pos] || level().mapped[heap.pos])) continue;
			if (attempts.getOrDefault("lev" + heap.pos, 0) >= 1) continue;
			if (nav.approach(level(), heap.pos) >= 0) continue;          //can be walked to: an ordinary pickup
			if (fly == null) fly = flyingNav();
			int near = fly.approach(level(), heap.pos);
			if (near < 0) continue;
			//the way there: back from the prize to the last tile that can be walked to without the potion
			int edge = near, crossing = 0;
			boolean onlyChasmAndTraps = true;
			while (edge != h.pos && !nav.reachable(edge)){
				if (!(level().pit[edge] || level().map[edge] == Terrain.CHASM || level().traps.get(edge) != null || edge == near)) onlyChasmAndTraps = false;
				edge = fly.from[edge];
				crossing++;
				if (crossing > 12) break;
			}
			//20 turns of levitation: across, open, take, and back, with a few to spare
			if (!onlyChasmAndTraps || crossing < 1 || crossing > 7 || !nav.reachable(edge)) continue;
			if (potion == null){
				//seen the prize, no potion of levitation he knows: for the record (once per prize), then nothing
				if (TurnLog.echo && !tried("levseen" + heap.pos, 1)){
					int unknownPotions = 0;
					boolean holdsIt = false;
					for (Item i : items()){
						if (i instanceof Potion && !((Potion) i).isKnown()) unknownPotions += i.quantity();
						if (i instanceof com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation) holdsIt = true;
					}
					System.out.println("APDSIM_LEV floor " + Dungeon.depth + ": prize at " + cell(heap.pos) + " across " + crossing + " tiles of chasm or traps, no KNOWN potion of levitation; unknown potions held "
							+ unknownPotions + "; one of them is the levitation potion: " + holdsIt);
				}
				//The potion of levitation for this room is always somewhere on this floor, and until it has been drunk
				//once it is one of the unknown potions. In 240 logged runs the bot stood looking at such a prize 136
				//times and crossed afterwards 0 times, 54 of them with the potion in its pack unidentified. So: with
				//unknown potions in the pack, he goes to the edge and drinks them there one at a time, in fair health
				//and with nothing hunting him; the one that lifts him takes him across. (Not while -Dapd.sim.x=nolevtest.)
				Item unknown = null;
				for (Item i : items()){
					if (i instanceof Potion && !((Potion) i).isKnown() && has(i, Potion.AC_DRINK)) unknown = i;
				}
				if (unknown == null || x("nolevtest") || h.HP < h.HT * 0.5f || !hostiles().isEmpty() || tried("levtest" + heap.pos, 8)) continue;
				if (h.pos != edge){
					attempts.put("levtest" + heap.pos, attempts.get("levtest" + heap.pos) - 1);   //walking there is not a try
					String step = stepToward(nav, edge, "to the edge of the room across from a prize, to try unknown potions there");
					if (step != null) return step;
					continue;
				}
				levPrize = heap.pos; levEdge = edge; levDrunk = true;
				return use(unknown, Potion.AC_DRINK) + " (at the edge, hoping for levitation)";
			}
			if (h.pos != edge){
				String step = stepToward(nav, edge, "to the edge of the room across from a prize");
				if (step != null) return step;
				continue;
			}
			tried("lev" + heap.pos, 1);
			levPrize = heap.pos; levEdge = edge; levDrunk = true;
			return use(potion, Potion.AC_DRINK);
		}
		return null;
	}

	//---- Play like Chris: wells --------------------------------------------------------------------------------------
	//"Well of health: put on cursed unknown gear first, then use it. Well of awareness: 50% use on self, 50% identify an
	//item." A well works once. Health: he steps in when hurt (under seven tenths) or wearing something cursed; the
	//profile already wears unknown gear when it looks better, so that gear is on by then. Awareness: half the wells he
	//steps into (worn gear identified, the floor mapped), half he throws his best unidentified item into.
	private String useWells(SimNav nav){
		Hero h = hero();
		com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob health = level().blobs.get(com.shatteredpixel.shatteredpixeldungeon.actors.blobs.WaterOfHealth.class);
		com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob aware = level().blobs.get(com.shatteredpixel.shatteredpixeldungeon.actors.blobs.WaterOfAwareness.class);
		for (int c = 0; c < level().length(); c++){
			if (level().map[c] != Terrain.WELL || !(level().visited[c] || level().mapped[c])) continue;
			if (attempts.getOrDefault("well" + c, 0) >= 6) continue;
			boolean isHealth = health != null && health.cur != null && health.cur[c] > 0;
			boolean isAware = aware != null && aware.cur != null && aware.cur[c] > 0;
			if (!isHealth && !isAware) continue;
			int stand = nav.approach(level(), c);
			if (stand < 0) continue;
			if (isHealth){
				boolean cursedOn = false;
				for (Item i : h.belongings) if (i.isEquipped(h) && i.cursedKnown && i.cursed) cursedOn = true;
				if (h.HP >= h.HT * 0.7f && !cursedOn) continue;
				//(only tries at the well itself count: walking there used to use them all up before he arrived)
				if (level().adjacent(h.pos, c) || h.pos == c){ tried("well" + c, 6); return tap(c, "step into the well of health at"); }
				String step = stepToward(nav, stand, "to the well of health");
				if (step != null) return step;
				continue;
			}
			//awareness: decided once per well, by the bot's own dice
			if (!attempts.containsKey("wellside" + c)) attempts.put("wellside" + c, rng.nextBoolean() ? 1 : 2);
			Item unknown = null;
			if (attempts.get("wellside" + c) == 2){
				int best = -1;
				for (Item i : items()){
					if (i.isIdentified() || i.isEquipped(h) || !has(i, Item.AC_THROW)) continue;
					int worth = i instanceof Ring ? 5 : i instanceof com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand ? 4 : i instanceof Armor ? 3 : i instanceof MeleeWeapon ? 2 : i instanceof Potion || i instanceof Scroll ? 1 : 0;
					if (worth > best){ best = worth; unknown = i; }
				}
			}
			if (unknown != null){
				if (level().distance(h.pos, c) <= 3 && level().heroFOV[c]){
					tried("well" + c, 6);
					forcedCell = c;
					return use(unknown, Item.AC_THROW) + " into the well of awareness";
				}
				String step = stepToward(nav, stand, "to the well of awareness, to throw an unidentified item in");
				if (step != null) return step;
				continue;
			}
			if (level().adjacent(h.pos, c) || h.pos == c){ tried("well" + c, 6); return tap(c, "step into the well of awareness at"); }
			String step = stepToward(nav, stand, "to the well of awareness");
			if (step != null) return step;
		}
		return null;
	}

	//---- Play like Chris: the loot below a weak floor ---------------------------------------------------------------
	//The room: all chasm, with one cracked tile of weak floor that a player can see. Whoever jumps in lands in a closed
	//room on the next floor with a skeleton's loot and the crystal key that opens its door. The fall costs half the
	//health the hero has and leaves him bleeding and crippled, so: only with this floor finished, nothing in view, not
	//starving, and at nine tenths of full health or better (resting first, which is his own rule for this room).
	private String jumpForPitLoot(SimNav nav){
		Hero h = hero();
		if (level().locked || !(level() instanceof com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel)) return null;
		if (tried("pitgiveup", 400)) return null;
		com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel rl = (com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel) level();
		int w = level().width();
		boolean seenWeakFloor = false;
		for (com.shatteredpixel.shatteredpixeldungeon.tiles.CustomTilemap t : level().customTiles){
			if (!(t instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.WeakFloorRoom.HiddenWell)) continue;
			int c = t.tileX + t.tileY * w;
			if (c >= 0 && c < level().length() && (level().visited[c] || level().mapped[c])) seenWeakFloor = true;
		}
		if (!seenWeakFloor) return null;
		Hunger hunger = h.buff(Hunger.class);
		if (hunger != null && hunger.isStarving() && bestFood() == null) return null;
		//the nearest tile to stand on beside that room's chasm
		int stand = -1, into = -1;
		for (int c = 0; c < level().length(); c++){
			if (!nav.reachable(c)) continue;
			for (int d : PathFinder.NEIGHBOURS8){
				int n = c + d;
				if (n < 0 || n >= level().length() || Math.abs(n % w - c % w) > 1) continue;
				if (level().map[n] != Terrain.CHASM || !(level().visited[n] || level().mapped[n])) continue;
				if (!(rl.room(n) instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.WeakFloorRoom)) continue;
				if (stand < 0 || nav.dist[c] < nav.dist[stand]){ stand = c; into = n; }
			}
		}
		if (stand < 0) return null;
		if (h.HP < h.HT * 0.9f){
			if (hunger != null && hunger.isStarving()) return null;
			h.rest(true);
			return "rest before jumping down to the loot below the weak floor";
		}
		if (h.pos != stand){
			String step = stepToward(nav, stand, "to the weak floor, to jump down to the loot below");
			if (step != null) return step;
			return null;
		}
		pitLandingDepth = Dungeon.depth + 1;
		return tap(into, "jump into the chasm, down to the loot below the weak floor, at");
	}

	//the floor the hero jumped down to, until he holds the crystal key that was in the room's skeleton
	private int pitLandingDepth = -1;
	private boolean pitTooHungryToRest(){
		Hunger hg = hero().buff(Hunger.class);
		return hg != null && hg.isHungry();
	}

	private boolean pitLootPending(){
		if (pitLandingDepth != Dungeon.depth) return false;
		for (Item i : items()){
			if (i instanceof com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey) return false;
		}
		for (Heap heap : level().heaps.valueList()){
			if (heap.type == Heap.Type.SKELETON && (level().visited[heap.pos] || level().heroFOV[heap.pos])) return true;
		}
		return false;
	}

	//How many of his 142 traced scrolls went into this kind of thing (0 = he never upgrades it).
	//Armor and weapons: the BEST one he owns, worn or still in the pack. Every upgrade lowers the strength a piece
	//needs, which is how heavier gear gets worn at all; upgrading only what was already on left the bot in leather
	//with a tier 2 weapon for the whole run (owner: "so the bot will never get past tier 2 gear"). Rings: worn ones.
	private int chrisUpgradeWeight(Item c){
		if (c.cursedKnown && c.cursed) return 0;
		if (c instanceof Armor){
			if (((Armor) c).tier < 2 || c != bestOwned(true)) return 0;
			return 45;
		}
		if (c instanceof MeleeWeapon){
			int tier = ((MeleeWeapon) c).tier;
			if (tier <= 1 || c != bestOwned(false)) return 0;
			if (tier == 2) return Dungeon.depth <= 4 ? 10 : 0;
			return 51;
		}
		if (c instanceof Ring){
			if (!c.isEquipped(hero())) return 0;
			String name = c.getClass().getSimpleName();
			return name.equals("RingOfWealth") ? 19 : name.equals("RingOfForce") ? 12 : name.equals("RingOfMight") ? 4 : 1;
		}
		return 0;
	}

	//the highest tier armor (or melee weapon) he owns that is not known to be cursed; of two the same tier, the one
	//with more upgrades already in it, then the one he has on
	private Item bestOwned(boolean armor){
		Item best = null;
		int bestScore = -1;
		for (Item i : hero().belongings){
			if (i.cursedKnown && i.cursed) continue;
			int tier;
			if (armor && i instanceof Armor) tier = ((Armor) i).tier;
			else if (!armor && i instanceof MeleeWeapon) tier = ((MeleeWeapon) i).tier;
			else continue;
			int score = tier * 100 + (i.levelKnown ? i.level() : 0) * 2 + (i.isEquipped(hero()) ? 1 : 0);
			if (score > bestScore){ bestScore = score; best = i; }
		}
		return best;
	}

	//the unknown scroll he holds three or more of, when it is the only one in threes
	private Item certainUpgradeStack(){
		Item found = null;
		for (Item i : items()){
			if (!(i instanceof Scroll) || ((Scroll) i).isKnown() || i.quantity() < 3) continue;
			if (found != null) return null;
			found = i;
		}
		return found;
	}

	private Item suspectedUpgrade(){
		Item best = null;
		for (Item i : items()){
			if (i instanceof Scroll && !((Scroll) i).isKnown() && i.quantity() >= 2 && (best == null || i.quantity() > best.quantity())) best = i;
		}
		return best;
	}
	//experiments on PC only (-Dapd.sim.x=name,name): switch single Play like Chris rules to measure what each costs
	private static final String X = String.valueOf(System.getProperty("apd.sim.x", ""));
	private static boolean x(String name){ return ("," + X + ",").contains("," + name + ","); }
	private boolean chrisResting;
	private int chrisRestTurns;

	//Two crystal chests and one key: a ring until two rings are worn, after that the artifact first.
	//true when another crystal chest in view holds something he would rather have than this one.
	private boolean betterCrystalChest(Heap mine){
		for (Heap other : level().heaps.valueList()){
			if (other == mine || other.type != Heap.Type.CRYSTAL_CHEST || other.isEmpty()) continue;
			if (!(level().visited[other.pos] || level().mapped[other.pos] || level().heroFOV[other.pos])) continue;
			if (crystalChoice(other.peek()) > crystalChoice(mine.peek())) return true;
		}
		return false;
	}

	private int crystalChoice(Item i){
		int rings = 0;
		for (Item e : hero().belongings) if (e instanceof Ring && e.isEquipped(hero())) rings++;
		if (i instanceof Ring) return rings < 2 ? 3 : 1;
		if (i instanceof Artifact) return rings < 2 ? 2 : 3;
		return 0;
	}

	//a crystal mimic the hero has seen (it sits on a pedestal looking like a crystal chest until touched)
	private Mob liveCrystalMimic(){
		if (!chris()) return null;
		for (Mob m : level().mobs){
			if (m instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalMimic && m.isAlive()
					&& (level().visited[m.pos] || level().heroFOV[m.pos])) return m;
		}
		return null;
	}

	//walk up to a crystal mimic that is still pretending and touch it, which starts the fight; once it is an enemy the
	//ordinary fight rules take over
	private String crystalMimic(SimNav nav){
		Mob m = liveCrystalMimic();
		if (m == null || m.alignment == Char.Alignment.ENEMY || tried("mimic" + m.id(), 12)) return null;
		if (level().adjacent(m.pos, hero().pos)) return tap(m.pos, "wake the crystal mimic to fight it at");
		int goal = nav.approach(level(), m.pos);
		return goal >= 0 ? stepToward(nav, goal, "to the crystal mimic, to fight it") : null;
	}

	//the tile of a sacrificial fire that is still burning and that the hero has seen, or -1
	private int altarCell(){
		if (!chris()) return -1;
		com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob fire =
				level().blobs.get(com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire.class);
		if (fire == null || fire.volume <= 0 || fire.cur == null) return -1;
		for (int c = 0; c < level().length(); c++) if (fire.cur[c] > 0 && (level().visited[c] || level().mapped[c])) return c;
		return -1;
	}

	//A kill only counts for the altar if the enemy dies on it or next to it. Standing on the altar itself puts every
	//enemy that comes to fight within reach of it. So with enemies in view, the altar within 8 steps and health to
	//spare, walk onto it and fight from there; ranged enemies will not come, so not for them.
	private String fightAtAltar(List<Mob> foes){
		int altar = altarCell();
		if (altar < 0 || foes.isEmpty()) return null;
		Hero h = hero();
		if (h.pos == altar) return null;                       //already there: the ordinary rules fight from here
		if (h.HP < h.HT * 0.5f) return null;
		for (Mob m : foes) if (FightPlan.ranged(m) || level().adjacent(m.pos, h.pos) && level().distance(m.pos, altar) <= 1) return null;
		SimNav nav = nav(false);
		if (!nav.reachable(altar) || nav.dist[altar] > 8 || tried("altarwalk", 60)) return null;
		return stepToward(nav, altar, "onto the sacrificial altar so the kill counts");
	}

	private int altarWaited;

	//floor explored, altar still burning: stand on it for a while. Wandering enemies find the hero, and the altar
	//itself calls more when the floor is empty. Not while hungry, 150 turns at most a floor.
	private String waitAtAltar(SimNav nav){
		int altar = altarCell();
		if (altar < 0 || altarWaited >= 150) return null;
		Hunger hg = hero().buff(Hunger.class);
		if (hg != null && hg.isHungry()) return null;
		if (hero().pos != altar){
			if (!nav.reachable(altar)) return null;
			return stepToward(nav, altar, "to the sacrificial altar to wait for enemies");
		}
		altarWaited++;
		hero().rest(false);
		return "wait on the sacrificial altar for something to sacrifice (" + altarWaited + " of 150 turns)";
	}

	private com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room crystalPathRoom(){
		if (!(level() instanceof com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel)) return null;
		for (com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room room : ((com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel) level()).rooms()){
			if (room instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.CrystalPathRoom) return room;
		}
		return null;
	}

	private boolean inCrystalPathRoom(int c){
		com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room room = crystalPathRoom();
		int x = c % level().width(), y = c / level().width();
		return room != null && x >= room.left && x <= room.right && y >= room.top && y <= room.bottom;
	}

	//The room with six closets behind crystal doors and three crystal keys on the floor. Down one side: a potion in
	//the near closet, a potion in the far one, and a prize potion in a closet that can only be entered through the far
	//one. Down the other side the same with scrolls.
	//The owner, nine times in ten: "the second scroll and the 3rd scroll as well as the 2nd potion". In walking order
	//that is the far scroll, the prize scroll behind it, and the far potion. The near potion and near scroll stay shut.
	//The three doors are decided ONCE, the first time the room's four visible closets can all be seen, and kept for the
	//floor. They used to be worked out again at every look, from what was still lying there: once the far scroll had
	//been taken, the near scroll was "the furthest scroll left", so its door was opened too and the potion never was
	//(the owner: "It just did the closest 3 doors").
	//He says the choice depends on what the first scroll is; that exception is not built (he has not said what it is).
	//how far along the corridor a closet is: the steps to the corridor tile just outside its door
	private int closetSteps(int closetCell, int[] from, int[] steps){
		for (int c = closetCell; c >= 0; c = from[c]){
			if (steps[c] != Integer.MAX_VALUE) return steps[c];
		}
		return Integer.MAX_VALUE;
	}

	private Set<Integer> crystalPlan;
	private int crystalPlanDepth = -1;

	private Set<Integer> chrisCrystalDoors(){
		com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room room = crystalPathRoom();
		if (room == null) return null;
		if (crystalPlanDepth == Dungeon.depth && crystalPlan != null) return crystalPlan;
		int w = level().width();
		//the room's way in: the ordinary door in its outer wall
		int entry = -1;
		for (int y = room.top; y <= room.bottom; y++) for (int x = room.left; x <= room.right; x++){
			if (x != room.left && x != room.right && y != room.top && y != room.bottom) continue;
			int t = level().map[x + y * w];
			if (t == Terrain.DOOR || t == Terrain.OPEN_DOOR) entry = x + y * w;
		}
		if (entry < 0) return new HashSet<>();
		//how many crystal doors stand between the way in and each tile of the room, and which ones
		int len = level().length();
		int[] doorsTo = new int[len], from = new int[len];
		java.util.Arrays.fill(doorsTo, Integer.MAX_VALUE);
		java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
		doorsTo[entry] = 0; from[entry] = -1;
		queue.add(entry);
		while (!queue.isEmpty()){
			int c = queue.poll();
			//(eight ways: the hero steps diagonally, and in the smallest rooms the prize closet's door is on a corner)
			for (int d : PathFinder.NEIGHBOURS8){
				int n = c + d;
				if (n < 0 || n >= len || Math.abs(n % w - c % w) > 1) continue;
				int nx = n % w, ny = n / w;
				if (nx <= room.left || nx >= room.right || ny <= room.top || ny >= room.bottom) continue;
				int t = level().map[n];
				if (t == Terrain.WALL || t == Terrain.WALL_DECO) continue;
				int cost = doorsTo[c] + (t == Terrain.CRYSTAL_DOOR ? 1 : 0);
				if (cost < doorsTo[n]){
					doorsTo[n] = cost; from[n] = c;
					if (t == Terrain.CRYSTAL_DOOR) queue.addLast(n); else queue.addFirst(n);
				}
			}
		}
		//steps from the way in along the corridor (no door crossed), for telling the near closets from the far ones:
		//a closet is as far as the corridor tile its door opens onto
		int[] steps = new int[len];
		java.util.Arrays.fill(steps, Integer.MAX_VALUE);
		steps[entry] = 0;
		queue.clear();
		queue.add(entry);
		while (!queue.isEmpty()){
			int c = queue.poll();
			for (int d : PathFinder.NEIGHBOURS8){
				int n = c + d;
				if (n < 0 || n >= len || Math.abs(n % w - c % w) > 1) continue;
				if (doorsTo[n] != 0 || steps[n] != Integer.MAX_VALUE) continue;
				steps[n] = steps[c] + 1;
				queue.add(n);
			}
		}
		//the four closets a player can see into: one door away. Near and far by steps from the way in.
		Heap scrollNear = null, scrollFar = null, potionNear = null, potionFar = null;
		for (Heap heap : level().heaps.valueList()){
			if (heap == null || heap.isEmpty() || !inCrystalPathRoom(heap.pos) || doorsTo[heap.pos] != 1) continue;
			if (!(level().visited[heap.pos] || level().mapped[heap.pos])) continue;
			Item it = heap.peek();
			if (it instanceof Scroll){
				if (scrollNear == null) scrollNear = heap;
				else if (closetSteps(heap.pos, from, steps) < closetSteps(scrollNear.pos, from, steps)){ scrollFar = scrollNear; scrollNear = heap; }
				else scrollFar = heap;
			} else if (it instanceof Potion){
				if (potionNear == null) potionNear = heap;
				else if (closetSteps(heap.pos, from, steps) < closetSteps(potionNear.pos, from, steps)){ potionFar = potionNear; potionNear = heap; }
				else potionFar = heap;
			}
		}
		//not all four seen yet: no decision, and no crystal door is opened in this room until there is one
		if (scrollNear == null || scrollFar == null || potionNear == null || potionFar == null) return new HashSet<>();
		Set<Integer> doors = new HashSet<>();
		//the far scroll's door and the far potion's door
		int scrollDoor = -1;
		for (Heap heap : new Heap[]{scrollFar, potionFar}){
			for (int c = heap.pos; c >= 0; c = from[c]){
				if (level().map[c] == Terrain.CRYSTAL_DOOR){ doors.add(c); if (heap == scrollFar) scrollDoor = c; }
			}
		}
		//the prize closet behind the far scroll: the tile two doors in whose way goes through the far scroll's door
		for (int c = 0; c < len; c++){
			if (doorsTo[c] != 2 || level().map[c] == Terrain.CRYSTAL_DOOR) continue;
			boolean throughScroll = false;
			int prizeDoor = -1;
			for (int k = c; k >= 0; k = from[k]){
				if (level().map[k] == Terrain.CRYSTAL_DOOR){ if (prizeDoor < 0) prizeDoor = k; if (k == scrollDoor) throughScroll = true; }
			}
			if (throughScroll && prizeDoor >= 0) doors.add(prizeDoor);
		}
		crystalPlan = doors;
		crystalPlanDepth = Dungeon.depth;
		if (TurnLog.echo) System.out.println("APDSIM_CRYSTAL floor " + Dungeon.depth + ": far scroll " + nameOf(scrollFar.peek()) + " at " + cell(scrollFar.pos)
				+ ", near scroll " + nameOf(scrollNear.peek()) + " at " + cell(scrollNear.pos) + ", far potion " + nameOf(potionFar.peek()) + " at " + cell(potionFar.pos)
				+ ", near potion " + nameOf(potionNear.peek()) + " at " + cell(potionNear.pos) + "; doors to open " + doors.size() + ": " + doors.stream().map(SimBot::cell).collect(java.util.stream.Collectors.joining(" ")));
		return doors;
	}

	private boolean inPiranhaRoom(int c){
		if (!(level() instanceof com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel)) return false;
		int x = c % level().width(), y = c / level().width();
		for (com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room room : ((com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel) level()).rooms()){
			if (!(room instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.PoolRoom)
					&& !(room instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.AquariumRoom)) continue;
			if (x >= room.left - 1 && x <= room.right + 1 && y >= room.top - 1 && y <= room.bottom + 1) return true;
		}
		return false;
	}

	//search next to walls that might hide something, nearest first; a few per floor
	private String search(SimNav nav){
		if (searchesThisFloor >= 25) return null;
		//floor 1 has no hidden doors: searching there finds nothing (a Clueless bot does not know)
		if (Dungeon.depth <= 1 && !clueless()) return null;
		//...and neither does a boss floor
		if (Dungeon.bossLevel() && !clueless()) return null;
		//The owner's rule, for every search the bot makes: only beside a wall with unexplored space behind it that could
		//hold a room or corridor (see doorPossible). This older search, used when the bot cannot find a way on, went to
		//every dead end and alcove whether or not anything could be behind its walls. Only when every careful rule has
		//already been given up (the way on must be hidden somewhere) does it search anywhere.
		boolean anywhere = clueless() || desperation >= 3;
		if (searchGoal >= 0 && !anywhere && !anyDoorPossible(searchGoal)) searchGoal = -1;
		if (searchGoal >= 0 && nav.reachable(searchGoal) && !searchedSpots.contains(searchGoal)){
			if (searchGoal == hero().pos) return searchHere();
			String step = stepToward(nav, searchGoal, "to search");
			if (step != null) return step;
		}
		searchGoal = -1;
		int best = -1, bestDist = Integer.MAX_VALUE;
		int w = level().width();
		for (int c = 0; c < level().length(); c++){
			if (!nav.reachable(c) || searchedSpots.contains(c)) continue;
			if (!anywhere && !anyDoorPossible(c)) continue;
			int walls = 0;
			for (int d : PathFinder.NEIGHBOURS4){
				int n = c + d;
				if (n < 0 || n >= level().length() || Math.abs(n % w - c % w) > 1) continue;
				if (level().solid[n]) walls++;
			}
			if (walls < 3) continue; //dead ends first
			if (nav.dist[c] < bestDist){ bestDist = nav.dist[c]; best = c; }
		}
		if (best < 0){
			for (int c = 0; c < level().length(); c++){
				if (!nav.reachable(c) || searchedSpots.contains(c)) continue;
				if (!anywhere && !anyDoorPossible(c)) continue;
				if (nav.dist[c] < bestDist && (!anywhere || nav.dist[c] % 4 == 0)){ bestDist = nav.dist[c]; best = c; }
			}
		}
		if (best < 0) return null;
		searchGoal = best;
		if (best == hero().pos) return searchHere();
		return stepToward(nav, best, "to search");
	}

	private String searchHere(){
		int c = hero().pos;
		for (int d : PathFinder.NEIGHBOURS9){
			searchedSpots.add(c + d);
			if (c + d >= 0 && c + d < level().length() && level().solid[c + d]) checkedWalls.add(c + d);
		}
		searchGoal = -1;
		searchesThisFloor++;
		searchesOnPurpose++;
		searchCounts.put(c, searchCounts.getOrDefault(c, 0) + 1);
		hero().search(true);
		return "search at " + cell(c);
	}

	//why the bot can't continue, for stuck reports
	String noWayForward(SimNav nav){
		StringBuilder b = new StringBuilder();
		LevelTransition exit = level().getTransition(LevelTransition.Type.REGULAR_EXIT);
		if (exit == null) b.append("this floor has no way down; ");
		else {
			int cell = exit.cell();
			boolean known = level().visited[cell] || level().mapped[cell];
			b.append("stairs down at ").append(cell(cell)).append(known ? " (seen)" : " (never seen)")
					.append(nav.reachable(cell) ? " reachable" : " NOT reachable").append("; ");
		}
		if (level().locked) b.append("floor is sealed (locked); ");
		int iron = Notes.keyCount(new IronKey(Dungeon.depth)), golden = Notes.keyCount(new GoldenKey(Dungeon.depth)), crystal = Notes.keyCount(new CrystalKey(Dungeon.depth));
		if (iron + golden + crystal > 0) b.append("keys held: iron ").append(iron).append(", golden ").append(golden).append(", crystal ").append(crystal).append("; ");
		int locked = 0, lockedReachable = 0;
		for (int i = 0; i < level().length(); i++){
			if ((level().map[i] == Terrain.LOCKED_DOOR || level().map[i] == Terrain.CRYSTAL_DOOR) && (level().visited[i] || level().mapped[i])){
				locked++;
				if (nav.approach(level(), i) >= 0) lockedReachable++;
			}
		}
		if (locked > 0) b.append(locked).append(" locked door(s) seen, ").append(lockedReachable).append(" reachable; ");
		b.append(searchesThisFloor).append(" searches done on this floor");
		return b.toString();
	}

	//---- answering the game's questions ----------------------------------------------------------------------

	Item pickItem(WndBag.ItemSelector selector){
		List<Item> ok = new ArrayList<>();
		for (Item i : hero().belongings){
			try { if (selector.itemSelectable(i)) ok.add(i); } catch (Throwable ignored){}
		}
		if (ok.isEmpty()) return null;
		//Scroll of Upgrade (not Clueless): the Mage's staff for a Mage; otherwise the worn armor, shared with a good weapon.
		if (!clueless() && selector.getClass().getName().contains("InventoryScroll") && lastUsed instanceof ScrollOfUpgrade){
			Item staff = hero().belongings.weapon() instanceof MagesStaff ? hero().belongings.weapon() : null;
			Item target = staff != null ? staff : hero().belongings.armor();
			//a weapon worth keeping (tier 2 or better) shares the scrolls: whichever of the two is behind gets the next one
			Item wep = hero().belongings.weapon();
			if (staff == null && wep instanceof MeleeWeapon && ((MeleeWeapon) wep).tier >= 2 && !(wep.cursedKnown && wep.cursed)
					&& (target == null || wep.level() < target.level()) && ok.contains(wep)) target = wep;
			//Upgrades: All into one (whichever is ahead keeps getting them), Spread out (whichever is behind), Weapon
			//first, Armor first. Favorite item type Weapons or Armor decides when Upgrades is Auto. A Mage's staff is its weapon.
			Item armorNow = hero().belongings.armor();
			Item weaponNow = wep != null && !(wep.cursedKnown && wep.cursed) ? wep : null;
			String up = habits.auto("upgrades") ? (habits.is("favorite", "Weapons") ? "Weapon first" : habits.is("favorite", "Armor") ? "Armor first" : BotSettings.AUTO) : habits.get("upgrades");
			//Smart and better, Upgrades on Auto: heavier armor in the pack that one more scroll makes light enough to
			//wear gets the scroll (every upgrade also lowers the strength an armor needs). Bots were reaching the
			//Prison in cloth and leather with mail in the pack: armor tier averaged 1.6 on floor 8.
			if (smart() && !chris() && habits.auto("upgrades") && up.equals(BotSettings.AUTO) && staff == null && !x("noheavy")){
				Armor wornArmor = hero().belongings.armor();
				Armor heavy = null;
				for (Item i : ok){
					if (!(i instanceof Armor) || i.isEquipped(hero()) || (i.cursedKnown && i.cursed)) continue;
					Armor a = (Armor) i;
					if (wornArmor != null && a.tier <= wornArmor.tier) continue;
					int shown = a.levelKnown ? a.level() : 0;
					if (a.STRReq(shown + 1) > hero().STR()) continue;
					if (heavy == null || a.tier > heavy.tier) heavy = a;
				}
				if (heavy != null) return heavy;
			}
			Item chosen = null;
			if (up.equals("Weapon first")) chosen = weaponNow != null ? weaponNow : armorNow;
			else if (up.equals("Armor first")) chosen = armorNow != null ? armorNow : weaponNow;
			else if (up.equals("All into one")) chosen = weaponNow == null ? armorNow : armorNow == null ? weaponNow : weaponNow.level() > armorNow.level() ? weaponNow : armorNow;
			else if (up.equals("Spread out")){
				chosen = weaponNow == null ? armorNow : armorNow == null ? weaponNow : weaponNow.level() < armorNow.level() ? weaponNow : armorNow;
				//Play like Chris spreads them over worn rings too: whichever of weapon, armor and rings is furthest behind
				if (chris()) for (Item r : hero().belongings){
					if (r instanceof Ring && r.isEquipped(hero()) && !(r.cursedKnown && r.cursed) && ok.contains(r)
							&& (chosen == null || r.level() < chosen.level())) chosen = r;
				}
			}
			//Play like Chris: where his own 142 traced scrolls went (43 runs). None into a tier 1 item. Armor 45 (always
			//the armor worn at the time, tier 2 and up), weapons 61 (tier 2: 10, only on floors 1 to 4; tier 3: 18;
			//tier 4: 31; tier 5: 2), rings 36 (Wealth 19, Force 12, Might 4, Energy 1). A scroll is dealt out in those
			//proportions among the things he is wearing that he would upgrade (with none, it is not read at all, see
			//manageItems).
			if (chris()){
				List<Item> targets = new ArrayList<>();
				List<Integer> weights = new ArrayList<>();
				int totalWeight = 0;
				for (Item c : hero().belongings){
					int wgt = chrisUpgradeWeight(c);
					if (wgt <= 0 || !ok.contains(c)) continue;
					targets.add(c); weights.add(wgt); totalWeight += wgt;
				}
				if (totalWeight > 0){
					int roll = rng.nextInt(totalWeight);
					for (int k = 0; k < targets.size(); k++){
						roll -= weights.get(k);
						if (roll < 0) return targets.get(k);
					}
				}
				//Nothing he would upgrade is being worn, but the scroll is already read (an unknown scroll that turned
				//out to be upgrade, which is how cloth armor got +1 on his phone): it goes into the best thing in the
				//pack that he would upgrade once he wears it, not into the cloth or the tier 1 weapon he has on.
				Item packed = null;
				int packedTier = 0;
				for (Item c : hero().belongings){
					if (!ok.contains(c) || (c.cursedKnown && c.cursed)) continue;
					int tier = c instanceof Armor ? ((Armor) c).tier : c instanceof MeleeWeapon ? ((MeleeWeapon) c).tier - 1 : c instanceof Ring ? 3 : 0;
					if (c instanceof Armor && ((Armor) c).tier < 2) continue;
					if (c instanceof MeleeWeapon && ((MeleeWeapon) c).tier < 2) continue;
					if (tier > packedTier){ packedTier = tier; packed = c; }
				}
				if (packed != null) return packed;
			}
			if (chosen != null && ok.contains(chosen)) return chosen;
			if (target != null && ok.contains(target)) return target;
		}
		Item best = null;
		int bestScore = Integer.MIN_VALUE;
		Item suspect = chris() ? suspectedUpgrade() : null;
		for (Item i : ok){
			int s = rng.nextInt(3);
			//Play like Chris: a scroll of identify goes on the suspected upgrade scroll first
			if (i == suspect && lastUsed instanceof com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfIdentify) s += 20;
			if (i.isEquipped(hero())) s += 6;
			if (!i.isIdentified()) s += 3;
			if (i.cursedKnown && i.cursed) s += 4;
			if (i instanceof Bag) s -= 10;
			if (s > bestScore){ bestScore = s; best = i; }
		}
		return best;
	}

	//a tile the bot has decided to throw at (a well), used once
	private int forcedCell = -1;

	int pickCell(){
		if (forcedCell >= 0){ int c = forcedCell; forcedCell = -1; return c; }
		List<Mob> foes = hostiles();
		if (focusCell >= 0 && Actor.findChar(focusCell) instanceof Mob && ((Mob) Actor.findChar(focusCell)).alignment == Char.Alignment.ENEMY) return focusCell;
		if (!foes.isEmpty()) return foes.get(0).pos;
		return -1;
	}

	//picks a button: a "yes" kind of answer most of the time, sometimes another one so other paths get played too
	int pickButton(List<String> labels){
		List<Integer> positive = new ArrayList<>(), safe = new ArrayList<>();
		for (int i = 0; i < labels.size(); i++){
			String l = labels.get(i).toLowerCase(java.util.Locale.ROOT);
			if (l.matches(".*\\b(quit|main menu|give up|delete|restart|abandon|exit game|forget|reset|erase|leave|cancel|no)\\b.*")) continue;
			safe.add(i);
			if (l.matches(".*\\b(yes|ok|okay|accept|continue|buy|take|read|drink|equip|confirm|i'll|i will|agree|sure|choose|select|wear|use|transfer|keep|claim|reward|go)\\b.*")) positive.add(i);
		}
		if (!positive.isEmpty() && rng.nextInt(6) != 0) return positive.get(rng.nextInt(positive.size()));
		if (!safe.isEmpty()) return safe.get(rng.nextInt(safe.size()));
		return labels.isEmpty() ? -1 : 0;
	}
}
