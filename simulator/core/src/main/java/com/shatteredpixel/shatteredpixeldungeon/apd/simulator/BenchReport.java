package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ApdEvent;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.CombatEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.EventTypes;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunFacts;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunFactsBuilder;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunLogReader;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

//The Benchmark report: how the bots are doing, averaged over their runs and written as sentences, next to the owner's
//real runs wherever both have the number. Everything comes from the run logs the game's recorder writes (the same
//format for a bot's run and a real one), plus the simulator's own line per run for what only it knows (how much of
//each floor was seen, what was left behind, the bot's settings). A number no log holds reads "not recorded".
final class BenchReport {
	private BenchReport(){}

	//---- one run -------------------------------------------------------------------------------------------------

	static final class Run {
		String file = "", cls = "", style = "", intel = "", build = "", outcome = "", cause = "", habits = "", exploration = "";
		long start, seed, botSeed;
		boolean won, bot;
		//-1 = the log does not hold it
		double deepest = -1, turns = -1, level = -1, strength = -1, gold = -1, score = -1;
		double floors = -1, searches = -1, secretsFound = -1, traps = -1, meals = -1, hungryTurns = -1, starvingTurns = -1;
		double healPotions = -1, healHpSum = 0, healHpCount = 0, rests = -1, upgrades = -1, talents = -1, itemsTaken = -1, goldPickups = -1;
		double heroAttacks = -1, heroHits = -1, attacksOnHero = -1, hitsOnHero = -1, damageDealt = -1, damageTaken = -1, kills = -1;
		double quests = -1, npcs = -1, shopBuys = -1, alchemy = -1, thrown = -1, wandZaps = -1, scrollsRead = -1, potionsDrunk = -1;
		//from the simulator's own line (bots only)
		double seenPct = -1, itemsLeft = -1, enemiesSeen = -1;
	}

	private static final Map<String, Run> cache = new HashMap<>();

	static Run read(File f, boolean bot){
		String key = f.getAbsolutePath() + ":" + f.length();
		Run cached = cache.get(key);
		if (cached != null) return cached;
		Run run = new Run();
		run.file = f.getName();
		run.bot = bot;
		try {
			ReadResult r = RunLogReader.read(f);
			RunFacts rf = RunFactsBuilder.fromLog(r, f.getName());
			run.cls = rf.textOr("run.heroClass", "");
			run.build = rf.textOr("run.apdVersion", "");
			run.start = rf.numOr("run.startMillis", 0);
			run.seed = rf.numOr("run.seed", 0);
			long outcome = rf.numOr("result.outcome", -1);
			run.outcome = outcome == LifecycleEvents.OUTCOME_WON ? "won" : outcome == LifecycleEvents.OUTCOME_DIED ? "died" : outcome == LifecycleEvents.OUTCOME_ABANDONED ? "abandoned" : "";
			run.cause = plainCause(rf.textOr("result.cause", ""));
			run.won = outcome == LifecycleEvents.OUTCOME_WON;
			run.deepest = rf.numOr("result.deepest", rf.numOr("journey.deepestEntered", -1));
			run.turns = rf.numOr("result.turns", -1);
			run.level = rf.numOr("result.heroLevel", rf.numOr("final.heroLevel", -1));
			run.strength = rf.numOr("final.strength", -1);
			run.gold = rf.numOr("final.gold", -1);
			run.score = rf.numOr("result.score", -1);
			run.floors = rf.numOr("journey.levelsEntered", -1);
			run.heroAttacks = rf.numOr("combat.heroAttacks", -1);
			run.heroHits = rf.numOr("combat.heroHits", -1);
			run.attacksOnHero = rf.numOr("combat.attacksOnHero", -1);
			run.hitsOnHero = rf.numOr("combat.hitsOnHero", -1);
			run.damageDealt = rf.numOr("combat.damageDealt", -1);
			run.damageTaken = rf.numOr("combat.damageTaken", -1);
			run.kills = rf.numOr("combat.heroKills", -1);
			run.itemsTaken = rf.numOr("items.acquired", -1);

			boolean facts = false, hungerSeen = false;
			int searches = 0, found = 0, traps = 0, meals = 0, heals = 0, rests = 0, upgrades = 0, talents = 0, goldPickups = 0;
			int quests = 0, npcs = 0, buys = 0, alchemy = 0, thrown = 0, zaps = 0, scrolls = 0, potions = 0;
			long hungry = 0, starving = 0, lastHungerClock = 0, lastClock = 0;
			int hungerState = 1, hp = -1, hpMax = -1;
			Set<String> floorsSeen = new HashSet<>();
			for (ApdEvent e : r.events){
				try {
					lastClock = Math.max(lastClock, e.clock);
					if (FactEvents.isFactEvent(e.type)){
						facts = true;
						for (FactEvents.Observation ob : FactEvents.decode(e, r)){
							String tag = ob.tags.length > 0 ? ob.tags[0] : "";
							switch (ob.key){
								case "explore.search": if (ob.values.length > 1 && ob.values[0] == 1){ searches++; found += ob.values[1]; } break;
								case "trap.trigger": if (ob.values.length > 0 && ob.values[0] == 1) traps++; break;
								case "explore.rest": rests++; break;
								case "talent.upgrade": talents++; break;
								case "npc.quest": quests++; break;
								case "npc.interact": npcs++; break;
								case "economy.gold": if (tag.equals("pickup")) goldPickups++; else if (tag.contains("buy") || tag.contains("shop")) buys++; break;
								case "sim.run":
									if (ob.tags.length > 1){ run.style = ob.tags[0]; run.intel = ob.tags[1]; }
									if (ob.values.length > 1) run.botSeed = (ob.values[0] << 32) | (ob.values[1] & 0xFFFFFFFFL);
									break;
								case "item.use": {
									String name = ob.subject.toLowerCase(Locale.ROOT);
									String act = tag.toUpperCase(Locale.ROOT);
									if (act.equals("EAT")) meals++;
									else if (act.equals("READ")){ scrolls++; if (name.contains("upgrade")) upgrades++; }
									else if (act.equals("DRINK")){
										potions++;
										if (name.contains("healing")){ heals++; if (hp >= 0 && hpMax > 0){ run.healHpSum += 100.0 * hp / hpMax; run.healHpCount++; } }
									}
									else if (act.equals("THROW")) thrown++;
									else if (act.equals("ZAP")) zaps++;
									else if (act.contains("COOK") || act.contains("BREW") || act.contains("ALCHEM")) alchemy++;
									break;
								}
								default: break;
							}
						}
						continue;
					}
					if (e.type == EventTypes.DAMAGE){
						CombatEvents.Damage d = CombatEvents.decodeDamage(e, r);
						if (d.heroHp >= 0){ hp = d.heroHp; hpMax = d.heroHpMax; }
					} else if (e.type == EventTypes.HUNGER_STATE){
						CombatEvents.HungerState h = CombatEvents.decodeHungerState(e, r);
						hungerSeen = true;
						if (hungerState == 2) hungry += e.clock - lastHungerClock;
						if (hungerState == 3) starving += e.clock - lastHungerClock;
						hungerState = h.state;
						lastHungerClock = e.clock;
					} else if (e.type == EventTypes.LEVEL_ENTER){
						LifecycleEvents.LevelEnter l = LifecycleEvents.decodeLevelEnter(e, r);
						floorsSeen.add(l.depth + ":" + l.branch);
					}
				} catch (Throwable oneBadEvent){ /* skip it, keep the rest of the run */ }
			}
			if (hungerSeen){
				if (hungerState == 2) hungry += lastClock - lastHungerClock;
				if (hungerState == 3) starving += lastClock - lastHungerClock;
				run.hungryTurns = hungry; run.starvingTurns = starving;
			}
			if (!floorsSeen.isEmpty()) run.floors = floorsSeen.size();
			if (facts){
				run.searches = searches; run.secretsFound = found; run.traps = traps; run.meals = meals; run.healPotions = heals;
				run.rests = rests; run.upgrades = upgrades; run.talents = talents; run.goldPickups = goldPickups; run.quests = quests;
				run.npcs = npcs; run.shopBuys = buys; run.alchemy = alchemy; run.thrown = thrown; run.wandZaps = zaps;
				run.scrollsRead = scrolls; run.potionsDrunk = potions;
			}
		} catch (Throwable unreadable){
			return null;
		}
		cache.put(key, run);
		return run;
	}

	//the simulator's own line per run (simlog.csv), joined to the bot's log by seed and bot seed
	static void addSimLines(List<Run> bots, String csv){
		if (csv == null || csv.isEmpty()) return;
		String[] lines = csv.split("\n");
		if (lines.length < 2) return;
		List<String> head = java.util.Arrays.asList(lines[0].trim().split(","));
		int iSeed = head.indexOf("seed"), iBot = head.indexOf("bot_seed"), iExp = head.indexOf("exploration"), iSeen = head.indexOf("seen_per_floor");
		int iLeft = head.indexOf("items_left"), iEnemies = head.indexOf("enemies_seen"), iSet = head.indexOf("settings");
		Map<String, String[]> bySeed = new HashMap<>();
		for (int i = 1; i < lines.length; i++){
			String[] c = splitCsv(lines[i]);
			if (iSeed < 0 || iBot < 0 || c.length <= Math.max(iSeed, iBot)) continue;
			bySeed.put(c[iSeed] + ":" + c[iBot], c);
		}
		for (Run r : bots){
			String[] c = bySeed.get(r.seed + ":" + r.botSeed);
			if (c == null) continue;
			if (iExp >= 0 && iExp < c.length) r.exploration = c[iExp];
			if (iSet >= 0 && iSet < c.length) r.habits = c[iSet];
			if (iLeft >= 0 && iLeft < c.length) r.itemsLeft = num(c[iLeft].replaceAll("[^0-9].*", ""));
			if (iEnemies >= 0 && iEnemies < c.length) r.enemiesSeen = num(c[iEnemies]);
			if (iSeen >= 0 && iSeen < c.length){
				double sum = 0; int n = 0;
				java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)%").matcher(c[iSeen]);
				while (m.find()){ sum += Integer.parseInt(m.group(1)); n++; }
				if (n > 0) r.seenPct = sum / n;
			}
		}
	}

	//"actors.mobs.DM100" as the log holds it, in words: "DM100", "great crab", "starvation"
	static String plainCause(String cause){
		if (cause == null || cause.isEmpty()) return "";
		String name = cause.substring(cause.lastIndexOf('.') + 1).replace("$", " ");
		if (name.equals("Hunger")) return "starvation";
		if (name.equals("Burning")) return "fire";
		if (name.equals("Ooze")) return "caustic ooze";
		if (name.equals("Poison")) return "poison";
		if (name.equals("Bleeding")) return "bleeding";
		if (name.equals("Chasm")) return "a fall";
		return name.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT).replace("dm ", "DM-").replaceAll("^dm(\\d)", "DM-$1");
	}

	private static String[] splitCsv(String line){
		List<String> out = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < line.length(); i++){
			char ch = line.charAt(i);
			if (ch == '"') quoted = !quoted;
			else if (ch == ',' && !quoted){ out.add(cur.toString()); cur.setLength(0); }
			else cur.append(ch);
		}
		out.add(cur.toString().trim());
		return out.toArray(new String[0]);
	}

	private static double num(String s){
		try { return Double.parseDouble(s.trim()); } catch (Exception e){ return -1; }
	}

	//---- filters -------------------------------------------------------------------------------------------------

	static final class Filter {
		String build = "", cls = "", style = "", intel = "", exploration = "", chris = "";
		int days = 0;   //0 = any date; otherwise the last N days

		boolean keeps(Run r, long now){
			if (!build.isEmpty() && !r.build.equals(build)) return false;
			if (!cls.isEmpty() && !r.cls.equalsIgnoreCase(cls)) return false;
			if (days > 0 && (r.start <= 0 || r.start < now - days * 86_400_000L)) return false;
			if (!r.bot) return true;   //the settings below are the bot's; a real run has none
			if (!style.isEmpty() && !r.style.equalsIgnoreCase(style)) return false;
			if (!intel.isEmpty() && !r.intel.equalsIgnoreCase(intel)) return false;
			if (!exploration.isEmpty() && !r.exploration.equalsIgnoreCase(exploration)) return false;
			boolean isChris = r.habits.contains("Play like Chris") || r.habits.contains("playLikeChris=On");
			if (chris.equals("On") && !isChris) return false;
			if (chris.equals("Off") && isChris) return false;
			return true;
		}

		String describe(){
			List<String> parts = new ArrayList<>();
			if (!build.isEmpty()) parts.add("build " + build);
			if (days > 0) parts.add("the last " + days + (days == 1 ? " day" : " days"));
			if (!cls.isEmpty()) parts.add("class " + cls.toLowerCase(Locale.ROOT));
			if (!style.isEmpty()) parts.add("play style " + style);
			if (!intel.isEmpty()) parts.add("intelligence " + intel);
			if (!exploration.isEmpty()) parts.add("exploration " + exploration);
			if (!chris.isEmpty()) parts.add("Play like Chris " + chris.toLowerCase(Locale.ROOT));
			return parts.isEmpty() ? "every run, no filter" : String.join(", ", parts);
		}
	}

	static List<Run> filter(List<Run> runs, Filter f){
		long now = System.currentTimeMillis();
		List<Run> out = new ArrayList<>();
		for (Run r : runs) if (r != null && f.keeps(r, now)) out.add(r);
		return out;
	}

	//---- averaging -----------------------------------------------------------------------------------------------

	private interface Get { double of(Run r); }

	//mean over the runs that have the number; NaN when none do
	private static double mean(List<Run> runs, Get g){
		double sum = 0; int n = 0;
		for (Run r : runs){ double v = g.of(r); if (v >= 0){ sum += v; n++; } }
		return n == 0 ? Double.NaN : sum / n;
	}

	private static double total(List<Run> runs, Get g){
		double sum = 0; int n = 0;
		for (Run r : runs){ double v = g.of(r); if (v >= 0){ sum += v; n++; } }
		return n == 0 ? Double.NaN : sum;
	}

	//total of one number over the total of another (searches per floor, hits per attack), only over runs that have both
	private static double ratio(List<Run> runs, Get top, Get bottom){
		double a = 0, b = 0;
		for (Run r : runs){ double x = top.of(r), y = bottom.of(r); if (x >= 0 && y > 0){ a += x; b += y; } }
		return b == 0 ? Double.NaN : a / b;
	}

	private static String n(double v, int decimals){
		if (Double.isNaN(v)) return "not recorded";
		return String.format(Locale.ROOT, "%." + decimals + "f", v);
	}

	private static String pct(double v){
		return Double.isNaN(v) ? "not recorded" : String.format(Locale.ROOT, "%.0f%%", v * 100);
	}

	//"bots 5.6, you 7.2" or just the bots' number when there are no real runs
	private static String both(List<Run> bots, List<Run> real, Get g, int decimals){
		String b = n(mean(bots, g), decimals);
		if (real == null || real.isEmpty()) return b;
		return b + " (you: " + n(mean(real, g), decimals) + ")";
	}

	private static String bothRatio(List<Run> bots, List<Run> real, Get top, Get bottom, int decimals){
		String b = n(ratio(bots, top, bottom), decimals);
		if (real == null || real.isEmpty()) return b;
		return b + " (you: " + n(ratio(real, top, bottom), decimals) + ")";
	}

	private static String bothPct(List<Run> bots, List<Run> real, Get top, Get bottom){
		String b = pct(ratio(bots, top, bottom));
		if (real == null || real.isEmpty()) return b;
		return b + " (you: " + pct(ratio(real, top, bottom)) + ")";
	}

	private static String top(List<Run> runs, int count, boolean byFloor){
		Map<String, Integer> c = new TreeMap<>();
		int ended = 0;
		for (Run r : runs){
			if (r.won) continue;
			String k = byFloor ? (r.deepest < 0 ? "" : "floor " + (int) r.deepest) : r.cause;
			if (k == null || k.isEmpty()) continue;
			c.put(k, c.getOrDefault(k, 0) + 1);
			ended++;
		}
		if (c.isEmpty()) return "not recorded";
		List<Map.Entry<String, Integer>> l = new ArrayList<>(c.entrySet());
		Collections.sort(l, (a, b) -> b.getValue() - a.getValue());
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < Math.min(count, l.size()); i++){
			if (i > 0) s.append(", ");
			s.append(l.get(i).getKey()).append(" ").append(l.get(i).getValue());
		}
		return s + " (of " + ended + " runs with a recorded ending)";
	}

	private static String share(List<Run> runs, String field){
		Map<String, Integer> c = new TreeMap<>();
		for (Run r : runs){
			String k = field.equals("cls") ? r.cls : field.equals("style") ? r.style : field.equals("intel") ? r.intel : field.equals("build") ? r.build : r.exploration;
			if (k == null || k.isEmpty()) k = "not recorded";
			c.put(k, c.getOrDefault(k, 0) + 1);
		}
		List<Map.Entry<String, Integer>> l = new ArrayList<>(c.entrySet());
		Collections.sort(l, (a, b) -> b.getValue() - a.getValue());
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < Math.min(6, l.size()); i++){
			if (i > 0) s.append(", ");
			s.append(l.get(i).getKey().toLowerCase(Locale.ROOT)).append(" ").append(l.get(i).getValue());
		}
		return s.toString();
	}

	//one line per run for a spreadsheet; an empty cell is a number the log does not hold
	static String csv(List<Run> runs){
		StringBuilder t = new StringBuilder("who,class,play_style,intelligence,exploration,build,started,outcome,killed_by,deepest_floor,hero_level,turns,floors,searches,meals,starving_turns,healing_potions,upgrade_scrolls,kills,damage_dealt,damage_taken,traps,items_taken,items_left,gold,percent_seen\n");
		java.text.SimpleDateFormat day = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT);
		for (Run r : runs){
			t.append(r.bot ? "bot" : "you").append(',').append(r.cls).append(',').append(r.style).append(',').append(r.intel).append(',').append(r.exploration).append(',')
					.append(r.build).append(',').append(r.start > 0 ? day.format(new Date(r.start)) : "").append(',').append(r.outcome).append(',').append(r.cause.replace(',', ' '));
			for (double v : new double[]{r.deepest, r.level, r.turns, r.floors, r.searches, r.meals, r.starvingTurns, r.healPotions, r.upgrades, r.kills, r.damageDealt, r.damageTaken, r.traps, r.itemsTaken, r.itemsLeft, r.gold, r.seenPct}){
				t.append(',').append(v < 0 ? "" : String.format(Locale.ROOT, v == Math.rint(v) ? "%.0f" : "%.1f", v));
			}
			t.append('\n');
		}
		return t.toString();
	}

	//---- the report ----------------------------------------------------------------------------------------------

	static String text(List<Run> bots, List<Run> real, Filter f){
		StringBuilder t = new StringBuilder();
		boolean you = real != null && !real.isEmpty();
		t.append("Filter: ").append(f.describe()).append(".\n");
		t.append("Based on ").append(bots.size()).append(bots.size() == 1 ? " bot run" : " bot runs");
		t.append(you ? " and " + real.size() + " of your real runs" : "; your real runs are not available here, so there is no side by side").append(".\n");
		if (bots.isEmpty()){
			t.append("\nNo bot run matches this filter.");
			return t.toString();
		}
		if (bots.size() < 30) t.append("That is a small number of runs: treat every figure below as rough.\n");
		long first = Long.MAX_VALUE, last = 0;
		for (Run r : bots) if (r.start > 0){ first = Math.min(first, r.start); last = Math.max(last, r.start); }
		SimpleDateFormat day = new SimpleDateFormat("MMM d", Locale.ROOT);

		t.append("\nSETUP\n");
		t.append("Classes: ").append(share(bots, "cls")).append(". Play styles: ").append(share(bots, "style")).append(". Intelligence: ").append(share(bots, "intel")).append(".\n");
		t.append("Exploration setting: ").append(share(bots, "exploration")).append(". Builds: ").append(share(bots, "build")).append(".\n");
		if (last > 0) t.append("Runs played from ").append(day.format(new Date(first))).append(" to ").append(day.format(new Date(last))).append(".\n");

		t.append("\nHOW RUNS END\n");
		int wins = 0; for (Run r : bots) if (r.won) wins++;
		t.append("The bots won ").append(wins).append(" of ").append(bots.size()).append(" runs (").append(pct((double) wins / bots.size())).append(")");
		if (you){ int w = 0; for (Run r : real) if (r.won) w++; t.append("; you won ").append(w).append(" of ").append(real.size()).append(" (").append(pct((double) w / real.size())).append(")"); }
		t.append(".\nAverage deepest floor: ").append(both(bots, real, r -> r.deepest, 2)).append(". Average hero level at the end: ").append(both(bots, real, r -> r.level, 1)).append(".\n");
		t.append("What killed the bots most: ").append(top(bots, 6, false)).append(".\n");
		t.append("Where bot runs ended most: ").append(top(bots, 6, true)).append(".\n");
		if (you) t.append("What killed you most: ").append(top(real, 6, false)).append(".\n");

		//each intelligence level against the win rate the owner set for it
		StringBuilder levels = new StringBuilder();
		for (SimProfile.Intelligence level : SimProfile.Intelligence.values()){
			int runsAt = 0, winsAt = 0;
			for (Run r : bots) if (r.intel.equalsIgnoreCase(level.title)){ runsAt++; if (r.won) winsAt++; }
			if (runsAt == 0) continue;
			levels.append(level.title).append(": ").append(winsAt).append(" wins in ").append(runsAt).append(" runs (")
					.append(String.format(Locale.ROOT, "%.1f%%", 100.0 * winsAt / runsAt)).append(", target ").append(level.targetWinPercent).append("%")
					.append(runsAt < 200 ? ", too few runs to judge" : "").append("). ");
		}
		t.append("Win rate by intelligence against its target: ").append(levels.length() == 0 ? "not recorded" : levels.toString().trim()).append("\n");

		t.append("\nTIME\n");
		t.append("A bot run lasts ").append(both(bots, real, r -> r.turns, 0)).append(" turns on average, and spends ")
				.append(bothRatio(bots, real, r -> r.turns, r -> r.floors, 0)).append(" turns on each floor.\n");

		t.append("\nEXPLORING AND SEARCHING\n");
		t.append("Share of each floor the bots saw: ").append(Double.isNaN(mean(bots, r -> r.seenPct)) ? "not recorded" : n(mean(bots, r -> r.seenPct), 0) + "%").append(you ? " (you: not recorded)" : "").append(".\n");
		t.append("Searches on purpose per floor: ").append(bothRatio(bots, real, r -> r.searches, r -> r.floors, 1))
				.append(". Hidden things found per search: ").append(bothRatio(bots, real, r -> r.secretsFound, r -> r.searches, 2)).append(".\n");

		t.append("\nEATING AND HUNGER\n");
		t.append("Meals per floor: ").append(bothRatio(bots, real, r -> r.meals, r -> r.floors, 2)).append(".\n");
		t.append("Share of all turns spent hungry: ").append(bothPct(bots, real, r -> r.hungryTurns, r -> r.turns))
				.append(". Share spent starving: ").append(bothPct(bots, real, r -> r.starvingTurns, r -> r.turns)).append(".\n");
		t.append("Starving turns in an average run: ").append(both(bots, real, r -> r.starvingTurns, 0)).append(".\n");

		t.append("\nHEALING AND RESTING\n");
		t.append("Healing potions drunk per run: ").append(both(bots, real, r -> r.healPotions, 2)).append(".\n");
		t.append("Health when drinking one: ").append(healAt(bots)).append(you ? " (you: " + healAt(real) + ")" : "").append(".\n");
		t.append("Turns spent waiting or resting per floor: ").append(bothRatio(bots, real, r -> r.rests, r -> r.floors, 1)).append(".\n");

		t.append("\nUPGRADES AND TALENTS\n");
		t.append("Upgrade scrolls read per run: ").append(both(bots, real, r -> r.upgrades, 2)).append(". Talent points spent per run: ").append(both(bots, real, r -> r.talents, 1)).append(".\n");
		t.append("Strength at the end: ").append(both(bots, real, r -> r.strength, 1)).append(".\n");

		t.append("\nCOMBAT\n");
		t.append("Enemies killed per run: ").append(both(bots, real, r -> r.kills, 1)).append(". Enemies seen per run: ")
				.append(n(mean(bots, r -> r.enemiesSeen), 1)).append(you ? " (you: not recorded)" : "").append(".\n");
		t.append("The hero's attacks that hit: ").append(bothPct(bots, real, r -> r.heroHits, r -> r.heroAttacks))
				.append(". Enemy attacks that hit the hero: ").append(bothPct(bots, real, r -> r.hitsOnHero, r -> r.attacksOnHero)).append(".\n");
		t.append("Damage dealt per run: ").append(both(bots, real, r -> r.damageDealt, 0)).append(". Damage taken per run: ").append(both(bots, real, r -> r.damageTaken, 0)).append(".\n");
		t.append("Wand zaps per run: ").append(both(bots, real, r -> r.wandZaps, 1)).append(". Things thrown per run: ").append(both(bots, real, r -> r.thrown, 1)).append(".\n");

		t.append("\nTRAPS\n");
		t.append("Traps the hero set off per floor: ").append(bothRatio(bots, real, r -> r.traps, r -> r.floors, 2)).append(".\n");

		t.append("\nITEMS AND ALCHEMY\n");
		t.append("Items picked up per run: ").append(both(bots, real, r -> r.itemsTaken, 1)).append(". Items seen and left behind per run: ")
				.append(n(mean(bots, r -> r.itemsLeft), 1)).append(you ? " (you: not recorded)" : "").append(".\n");
		t.append("Scrolls read per run: ").append(both(bots, real, r -> r.scrollsRead, 1)).append(". Potions drunk per run: ").append(both(bots, real, r -> r.potionsDrunk, 1)).append(".\n");
		t.append("Alchemy and cooking per run: ").append(both(bots, real, r -> r.alchemy, 2)).append(".\n");

		t.append("\nSHOPS AND GOLD\n");
		t.append("Gold held at the end: ").append(both(bots, real, r -> r.gold, 0)).append(". Gold piles picked up per run: ").append(both(bots, real, r -> r.goldPickups, 1)).append(".\n");
		t.append("Things bought per run: ").append(both(bots, real, r -> r.shopBuys, 2)).append(".\n");

		t.append("\nQUESTS AND BOSSES\n");
		t.append("Quest steps per run: ").append(both(bots, real, r -> r.quests, 2)).append(". Talks with characters per run: ").append(both(bots, real, r -> r.npcs, 2)).append(".\n");
		t.append("Runs that got past each boss floor: ").append(past(bots)).append(you ? ". You: " + past(real) : "").append(".\n");
		t.append("\nTotals for the bots: ").append(n(total(bots, r -> r.turns), 0)).append(" turns, ").append(n(total(bots, r -> r.floors), 0)).append(" floors, ")
				.append(n(total(bots, r -> r.kills), 0)).append(" enemies killed.");
		return t.toString();
	}

	private static String healAt(List<Run> runs){
		double sum = 0, n = 0;
		for (Run r : runs){ sum += r.healHpSum; n += r.healHpCount; }
		return n == 0 ? "not recorded" : String.format(Locale.ROOT, "%.0f%% of full health on average, over %.0f potions", sum / n, n);
	}

	private static String past(List<Run> runs){
		int[] boss = {5, 10, 15, 20, 25};
		String[] name = {"Goo", "Tengu", "DM-300", "Dwarf King", "Yog"};
		StringBuilder s = new StringBuilder();
		int known = 0;
		for (Run r : runs) if (r.deepest >= 0) known++;
		if (known == 0) return "not recorded";
		for (int i = 0; i < boss.length; i++){
			int c = 0;
			for (Run r : runs) if (r.deepest > boss[i] || (r.won && boss[i] == 25)) c++;
			if (i > 0) s.append(", ");
			s.append(name[i]).append(" ").append(c);
		}
		return s + " (of " + known + ")";
	}
}
