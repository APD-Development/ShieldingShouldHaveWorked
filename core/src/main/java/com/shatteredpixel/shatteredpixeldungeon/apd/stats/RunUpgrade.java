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

import java.io.File;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

//The upgrade of a run recorded before telemetry 1.17 (Chris, Nov 28: "Old runs get upgraded, not just re-read").
//
//Everything the old events support is rebuilt as 1.17 observations and written, once, into upgrades/<log id>.apdlog next to the run's
//original log, which is never touched. The upgrade file travels with the run in exports. Every value in it is derived from the old log;
//a value the old log never recorded is -1 here and is shown as "not recorded", never as zero or a guess.
//
//Pure: reads a parsed log, no game state, no random numbers.
public final class RunUpgrade {

	private RunUpgrade(){}

	public static final String FOLDER = "upgrades";
	//bump when what is rebuilt changes: older upgrade files are then written again
	//2: pick-one choices rebuilt (Chris, Nov 29)
	public static final int VERSION = 2;
	public static final String WRITER_PREFIX = "APD-UPGRADE ";
	public static final TelemetryVersion FROM_BELOW = new TelemetryVersion(1, 17);

	//Rebuilt observations that need the game itself (the seed's floors, the trinket deck): supplied by the game side, so this class stays pure.
	public interface Extras {
		//what it adds to an upgrade, part of the writer string: an upgrade written without it is written again once it is there
		String id();
		//the extra observations for this old log, or null when they cannot be worked out right now (a game is open): the log is then
		//left for a later upgrade instead of being written without them
		List<FactEvents.Observation> extra( ReadResult r );
	}

	private static volatile Extras extras;

	public static void setExtras( Extras e ){
		extras = e;
	}

	//logs left for later by the last upgradeAll (their extras could not be worked out then)
	public static final Set<String> deferred = java.util.Collections.synchronizedSet(new HashSet<String>());

	//the writer build an upgrade of this log carries: the upgrade version and the original log's length, so a changed original is upgraded again
	public static String writerFor( long originalLength ){
		Extras e = extras;
		return WRITER_PREFIX + VERSION + " len=" + originalLength + (e == null ? "" : " " + e.id());
	}

	public static File fileFor( File root, String logId ){
		return new File(new File(root, FOLDER), logId + RunIndex.LOG_SUFFIX);
	}

	//true when this log needs an upgrade file (recorded before 1.17) and the one on disk is missing or out of date
	public static boolean needsUpgrade( File root, File log, ReadResult headerOnly ){
		if (headerOnly == null || headerOnly.header == null || headerOnly.header.telemetryVersion == null) return false;
		if (headerOnly.header.telemetryVersion.compareTo(FROM_BELOW) >= 0) return false;
		File up = fileFor(root, idOf(log));
		if (!up.isFile()) return true;
		try {
			ReadResult u = RunLogReader.read(up, new ReadOptions().onlyRunStartEvents(true));
			return u.header == null || !writerFor(log.length()).equals(u.header.writerBuild);
		} catch (Exception e){
			return true;
		}
	}

	private static String idOf( File f ){
		String n = f.getName();
		return n.endsWith(RunIndex.LOG_SUFFIX) ? n.substring(0, n.length() - RunIndex.LOG_SUFFIX.length()) : n;
	}

	//Upgrades every run log in runs/ recorded before 1.17 that has no current upgrade. Returns how many upgrade files were written.
	//Never changes an original log. A log that cannot be read is left without an upgrade.
	public static int upgradeAll( File root ){
		if (root == null) return 0;
		File[] logs = new File(root, "runs").listFiles();
		if (logs == null) return 0;
		int n = 0;
		for (File log : logs){
			String name = log.getName();
			if (!log.isFile() || !name.endsWith(RunIndex.LOG_SUFFIX) || !StatsStore.isValidRunId(idOf(log))) continue;
			try {
				ReadResult head = RunLogReader.read(log, new ReadOptions().onlyRunStartEvents(true));
				if (!needsUpgrade(root, log, head)) continue;
				if (head.header.writerBuild != null && head.header.writerBuild.contains("SYNTHETIC-DEMO")) continue;
				long length = log.length();
				ReadResult r = RunLogReader.read(log);
				if (write(root, idOf(log), r, length)) n++;
			} catch (Exception unreadable){
				//this log keeps no upgrade; its raw data is still shown as before
			}
		}
		return n;
	}

	static boolean write( File root, String logId, ReadResult r, long originalLength ){
		List<FactEvents.Observation> obs = build(r);
		Extras e = extras;
		if (e != null){
			List<FactEvents.Observation> more;
			try {
				more = e.extra(r);
			} catch (RuntimeException failed){
				more = new ArrayList<>();
			}
			if (more == null){
				deferred.add(logId);
				return false;
			}
			deferred.remove(logId);
			if (!more.isEmpty()){
				obs = new ArrayList<>(obs);
				obs.addAll(more);
				//in the order they happened; equal turns keep their order (the sort is stable)
				java.util.Collections.sort(obs, (a, b) -> Long.compare(a.clock, b.clock));
			}
		}
		File dir = new File(root, FOLDER);
		if (!dir.isDirectory() && !dir.mkdirs()) return false;
		File target = fileFor(root, logId);
		File tmp = new File(dir, logId + ".tmp");
		tmp.delete();
		RunLogWriter w = RunLogWriter.create(tmp, TelemetryVersion.CURRENT, logId, writerFor(originalLength), r.header.createdAtMillis);
		if (w.isDisabled()){
			tmp.delete();
			return false;
		}
		//series kinds (tiles walked) go as series events: runs of the same kind, subject and tags in one event
		for (int i = 0; i < obs.size(); ){
			FactEvents.Observation o = obs.get(i);
			FactKind k = FactKinds.get(o.key);
			if (k == null){ i++; continue; }
			if (!k.series){
				FactEvents.emit(w, k.eventType(), o.clock, o);
				i++;
				continue;
			}
			int j = i;
			while (j < obs.size() && j - i < 256 && sameSeries(o, obs.get(j))) j++;
			long[] clocks = new long[j - i];
			long[][] rows = new long[j - i][];
			for (int x = i; x < j; x++){
				clocks[x - i] = obs.get(x).clock;
				rows[x - i] = obs.get(x).values;
			}
			FactEvents.emitSeries(w, k.eventType(), o.key, o.subject, o.actor, o.tags, o.values.length, clocks, rows, j - i);
			i = j;
		}
		if (!w.close(true, 5000)){
			tmp.delete();
			return false;
		}
		target.delete();
		if (!tmp.renameTo(target)){
			tmp.delete();
			return false;
		}
		return true;
	}

	private static boolean sameSeries( FactEvents.Observation a, FactEvents.Observation b ){
		if (!a.key.equals(b.key) || !a.subject.equals(b.subject) || !a.actor.equals(b.actor) || a.values.length != b.values.length
				|| a.tags.length != b.tags.length || b.clock < a.clock) return false;
		for (int i = 0; i < a.tags.length; i++) if (!a.tags[i].equals(b.tags[i])) return false;
		return true;
	}

	//---- what is rebuilt ----------------------------------------------------------------------------------------------

	private static final int NR = -1;  //not recorded

	private static final String[] ESCAPES = { "ScrollOfTeleportation", "PotionOfInvisibility", "PotionOfLevitation", "StoneOfBlink",
			"ScrollOfPassage", "BeaconOfReturning", "StoneOfDeepSleep", "StoneOfFear", "ScrollOfTerror", "ScrollOfMirrorImage" };

	private static final class FloorAcc {
		final BitSet walked = new BitSet();
		long turns, hungry, starving, starvingDamage, trapsByHero;
		String map;
		int mapWidth;
	}

	//the observations an old log supports, in the order they happened
	public static List<FactEvents.Observation> build( ReadResult r ){
		List<FactEvents.Observation> out = new ArrayList<>();
		if (r == null || r.header == null) return out;
		List<ApdEvent> events = RunTimeline.of(r.events).canonical();
		boolean ended = false;
		for (ApdEvent e : events) if (e.type == EventTypes.RUN_END) ended = true;

		int depth = 0, branch = 0, width = 0, hero = -1;
		long floorKey = -1, visitStart = -1;
		Map<Long, FloorAcc> floors = new HashMap<>();
		int hungerState = CombatEvents.HUNGER_NORMAL;
		long hungerSince = -1;
		int hp = -1, hpMax = -1;
		//searches and secrets by turn
		Map<Long, Integer> intentionalSearchAt = new HashMap<>();
		Map<Long, Integer> passiveFoundAt = new HashMap<>();
		Map<Long, Integer> discoveredAt = new HashMap<>();
		//healing effect ticks
		long healStart = -1, healLast = -1, healTotal = 0;
		int healPctBefore = NR, healPctAfter = NR;
		//quests
		Set<String> openQuests = new LinkedHashSet<>();
		//items
		Map<String, String> itemName = new HashMap<>();
		Set<String> acquired = new HashSet<>();
		Set<String> held = new HashSet<>();
		List<long[]> sellClocks = new ArrayList<>();
		List<String> sellNames = new ArrayList<>();
		List<Long> sellPrices = new ArrayList<>();
		//rest: consecutive single waits
		long restStart = -1, restLast = -1;
		long activePrev = -1, activeClock = 0;
		int restHpBefore = NR;

		for (int i = 0; i < events.size(); i++){
			ApdEvent e = events.get(i);
			long clock = e.clock;
			try {
				switch (e.type){
					case EventTypes.LEVEL_ENTER: {
						LifecycleEvents.LevelEnter l = LifecycleEvents.decodeLevelEnter(e, r);
						long key = l.depth * 1000L + l.branch;
						boolean reload = "CONTINUE".equals(l.entryMode) && key == floorKey && visitStart >= 0;
						if (!reload){
							if (floorKey >= 0 && visitStart >= 0){
								floorAcc(floors, floorKey).turns += Math.max(0, clock - visitStart);
								leaveFloor(out, floors, floorKey, depth, branch, hero, width, clock, "left", hungerState, hungerSince, ended);
							}
							depth = l.depth;
							branch = l.branch;
							floorKey = key;
							visitStart = clock;
							hero = -1;
							if (hungerSince >= 0) hungerSince = clock;
						}
						break;
					}
					case EventTypes.LEVEL_EXIT: {
						if (floorKey >= 0 && visitStart >= 0){
							addHunger(floorAcc(floors, floorKey), hungerState, hungerSince, clock);
							if (hungerSince >= 0) hungerSince = clock;
							floorAcc(floors, floorKey).turns += Math.max(0, clock - visitStart);
							LifecycleEvents.LevelExit x = LifecycleEvents.decodeLevelExit(e);
							leaveFloor(out, floors, floorKey, depth, branch, hero, width, clock,
									x.reason == LifecycleEvents.EXIT_RUN_ENDED ? "run ended" : "left", -1, -1, ended);
							visitStart = -1;
						}
						break;
					}
					case EventTypes.HUNGER_STATE: {
						CombatEvents.HungerState h = CombatEvents.decodeHungerState(e, r);
						if (floorKey >= 0) addHunger(floorAcc(floors, floorKey), hungerState, hungerSince, clock);
						hungerState = h.state;
						hungerSince = clock;
						break;
					}
					case EventTypes.DAMAGE: {
						CombatEvents.Damage d = CombatEvents.decodeDamage(e, r);
						String label = d.source.label;
						String cls = "";
						for (int k = i + 1; k < events.size() && k <= i + 4; k++){
							if (events.get(k).type == EventTypes.DAMAGE_DETAIL){
								cls = CombatEvents.decodeDamageDetail(events.get(k), r).srcClass;
								break;
							}
						}
						if (d.target.kind == CombatEvents.KIND_HERO && floorKey >= 0 && (cls.endsWith("Hunger") || "Hunger".equals(label) || "Starving".equals(label))){
							floorAcc(floors, floorKey).starvingDamage += d.shown;
						}
						if (ended && (label == null || label.isEmpty()) && cls != null && !cls.isEmpty()){
							out.add(obs(GameFacts.DAMAGE_SOURCE, clock, d.target.name, readable(cls), new long[]{ d.shown }, null, depth, branch, hero));
						}
						break;
					}
					case EventTypes.HEAL: {
						CombatEvents.Heal h = CombatEvents.decodeHeal(e, r);
						String src = "";
						for (int k = i + 1; k < events.size() && k <= i + 4; k++){
							if (events.get(k).type == EventTypes.HEAL_DETAIL){
								src = CombatEvents.decodeHealDetail(events.get(k), r).source;
								break;
							}
						}
						if ("potion.healing".equals(src)){
							if (healStart < 0 || clock - healLast > 1){
								if (healStart >= 0) out.add(healEnd(healStart, healLast, healTotal, healPctBefore, healPctAfter, depth, branch, hero));
								healStart = clock;
								healTotal = 0;
								healPctBefore = h.hpMax > 0 ? Math.round(100f * (h.hpAfter - h.amount) / h.hpMax) : NR;
								out.add(obs(GameFacts.HEAL_EFFECT, clock, "Healing", "", new long[]{ 0, healPctBefore, NR }, new String[]{ "start" }, depth, branch, hero));
							}
							healTotal += h.amount;
							healLast = clock;
							healPctAfter = h.hpMax > 0 ? Math.round(100f * h.hpAfter / h.hpMax) : NR;
						}
						break;
					}
					case EventTypes.HERO_REVIVED: {
						CombatEvents.HeroRevived v = CombatEvents.decodeHeroRevived(e, r);
						out.add(obs(GameFacts.REVIVE, clock, v.kind == 0 ? "Blessed ankh" : "Ankh", "", new long[]{ v.hpAfter }, new String[]{ "not recorded" }, depth, branch, hero));
						break;
					}
					case EventTypes.RUN_END: {
						if (healStart >= 0){
							out.add(healEnd(healStart, healLast, healTotal, healPctBefore, healPctAfter, depth, branch, hero));
							healStart = -1;
						}
						LifecycleEvents.RunEnd end = LifecycleEvents.decodeRunEnd(e, r);
						String why = end.outcome == LifecycleEvents.OUTCOME_DIED ? "the hero died" : end.outcome == LifecycleEvents.OUTCOME_WON ? "the run was won" : "the run ended";
						for (String q : openQuests) out.add(obs(GameFacts.QUEST_STEP, clock, q, "", new long[]{ 0 }, new String[]{ "abandoned: " + why }, depth, branch, hero));
						openQuests.clear();
						String reason = end.outcome == LifecycleEvents.OUTCOME_DIED ? "died" : end.outcome == LifecycleEvents.OUTCOME_WON ? "won"
								: "abandoned (why was not recorded)";
						out.add(obs(GameFacts.RUN_END, clock, "", "", new long[]{ NR }, new String[]{ reason }, depth, branch, hero));
						break;
					}
					case EventTypes.ITEM_SEEN: {
						ItemEvents.Seen s = ItemEvents.decodeSeen(e, r);
						itemName.put(s.uid, s.state.name);
						break;
					}
					case EventTypes.ITEM_ACQUIRED: {
						ItemEvents.Acquired a = ItemEvents.decodeAcquired(e, r);
						itemName.put(a.uid, a.state.name);
						acquired.add(a.uid);
						held.add(a.uid);
						break;
					}
					case EventTypes.ITEM_KNOWLEDGE: {
						ItemEvents.Knowledge k = ItemEvents.decodeKnowledge(e, r);
						String before = itemName.get(k.uid);
						itemName.put(k.uid, k.state.name);
						if (held.contains(k.uid) && k.state.identified && before != null && !before.equals(k.state.name)){
							out.add(obs(GameFacts.IDENTIFY, clock, k.state.name, "", null, new String[]{ "not recorded" }, depth, branch, hero));
						}
						break;
					}
					case EventTypes.ITEM_TRUTH_CHANGED: {
						if (!ended) break;   //hidden truth: only for a run that is over
						ItemEvents.TruthChanged t = ItemEvents.decodeTruthChanged(e, r);
						if (!held.contains(t.uid)) break;
						String n = itemName.containsKey(t.uid) ? itemName.get(t.uid) : "";
						if (t.newLevel > t.oldLevel) out.add(obs(GameFacts.UPGRADE, clock, n, "", new long[]{ t.oldLevel, t.newLevel }, new String[]{ "not recorded" }, depth, branch, hero));
						if (t.newCursed != t.oldCursed) out.add(obs(GameFacts.CURSE, clock, n, "", null, new String[]{ t.newCursed ? "became cursed" : "curse removed", "not recorded" }, depth, branch, hero));
						break;
					}
					case EventTypes.ITEM_LEFT: {
						ItemEvents.Left l = ItemEvents.decodeLeft(e, r);
						held.remove(l.uid);
						String n = l.state.name;
						if (l.reason == ItemEvents.LEFT_THROWN){
							out.add(obs(GameFacts.THROW, clock, n, "", new long[]{ NR, width > 0 ? width : NR }, null, depth, branch, hero));
						} else if (l.reason == ItemEvents.LEFT_UNKNOWN){
							for (int k = 0; k < sellNames.size(); k++){
								if (sellClocks.get(k)[0] == clock && sellNames.get(k).equals(n)){
									out.add(obs(GameFacts.SOLD, clock, n, "", new long[]{ sellPrices.get(k) }, new String[]{ l.uid }, depth, branch, hero));
									sellClocks.remove(k);
									sellNames.remove(k);
									sellPrices.remove(k);
									break;
								}
							}
						}
						break;
					}
					case EventTypes.ITEM_LINEAGE: {
						ItemEvents.Lineage l = ItemEvents.decodeLineage(e, r);
						if (l.kind == ItemEvents.LIN_MERGE && acquired.contains(l.to)){
							for (String f : l.from){
								if (acquired.contains(f)) continue;
								acquired.add(f);
								String n = itemName.containsKey(f) ? itemName.get(f) : (itemName.containsKey(l.to) ? itemName.get(l.to) : "");
								out.add(obs(GameFacts.PICKUP_INTO_STACK, clock, n, "", null, new String[]{ f }, depth, branch, hero));
							}
						} else if (l.kind == ItemEvents.LIN_TRANSFORM && l.from.size() == 1 && held.contains(l.from.get(0))){
							String before = itemName.containsKey(l.from.get(0)) ? itemName.get(l.from.get(0)) : "";
							String after = itemName.containsKey(l.to) ? itemName.get(l.to) : "not recorded";
							out.add(obs(GameFacts.ITEM_CHANGE, clock, before, "", null, new String[]{ after, l.cause.isEmpty() ? "not recorded" : l.cause }, depth, branch, hero));
						}
						for (String f : l.from) if (l.kind == ItemEvents.LIN_MERGE) held.remove(f);
						break;
					}
					default:
						if (!FactEvents.isFactEvent(e.type)) break;
						for (FactEvents.Observation o : FactEvents.decode(e, r)){
							String k = o.key;
							if (k.equals("move.step") && o.values.length >= 2){
								hero = (int) o.values[0];
								width = (int) o.values[1];
								if (floorKey >= 0 && hero >= 0){
									FloorAcc f = floorAcc(floors, floorKey);
									if (!f.walked.get(hero)){
										f.walked.set(hero);
										out.add(obs(GameFacts.TILE_WALKED, o.clock, "", "", new long[]{ hero, width }, null, depth, branch, hero));
									}
								}
							} else if (k.equals("floor.map") && o.values.length >= 4 && o.tags.length > 0){
								FloorAcc f = floorAcc(floors, o.values[0] * 1000L + o.values[1]);
								f.map = o.tags[0];
								f.mapWidth = (int) o.values[2];
								if (width <= 0) width = f.mapWidth;
							} else if (k.equals("hero.state") && o.values.length >= 2){
								hp = (int) o.values[0];
								hpMax = (int) o.values[1];
							} else if (k.equals("explore.search") && o.values.length >= 2){
								if (o.values[0] == 1) intentionalSearchAt.put(o.clock, (int) o.values[1]);
								else if (o.values[1] == 1) passiveFoundAt.put(o.clock, 1);
								if (o.values[0] == 1 || o.values[1] == 1){
									boolean intentional = o.values[0] == 1;
									Integer found = discoveredAt.get(o.clock);
									int foundN = found == null ? (o.values[1] == 1 ? NR : 0) : found;
									FloorAcc f = floorKey >= 0 ? floors.get(floorKey) : null;
									String place = !ended || f == null || f.map == null ? "not recorded" : place(f.map, f.mapWidth, hero);
									out.add(obs(GameFacts.SEARCH_DETAIL, o.clock, "", "", new long[]{ hero, width > 0 ? width : NR, intentional ? 2 : 0, NR, foundN },
											new String[]{ intentional ? "search" : "passive", o.values[1] == 1 ? "found something" : "nothing", place }, depth, branch, hero));
								}
							} else if (k.equals("explore.discover") && o.values.length >= 1){
								Integer n = discoveredAt.get(o.clock);
								discoveredAt.put(o.clock, n == null ? 1 : n + 1);
								//the search that found it is written with the same turn, after or before: decided from the search records of that turn
								boolean bySearch = intentionalSearchAt.containsKey(o.clock) || searchAtSameClock(events, r, i, o.clock, true);
								boolean byPassive = !bySearch && (passiveFoundAt.containsKey(o.clock) || searchAtSameClock(events, r, i, o.clock, false));
								out.add(obs(GameFacts.SECRET_FOUND, o.clock, o.subject, "", new long[]{ o.values[0], width > 0 ? width : NR },
										new String[]{ bySearch ? "search" : byPassive ? "passive" : "not recorded" }, depth, branch, hero));
							} else if (k.equals("trap.trigger") && o.values.length >= 1 && o.values[0] == 1 && floorKey >= 0){
								floorAcc(floors, floorKey).trapsByHero++;
								out.add(obs(GameFacts.TRAP_OUTCOME, o.clock, o.subject, "", new long[]{ NR, width > 0 ? width : NR }, new String[]{ "set off by you (whether it was seen first: not recorded)" }, depth, branch, hero));
							} else if (k.equals("npc.quest") && o.tags.length > 0){
								String step = o.tags[0];
								if (step.equals("given")){ openQuests.add(o.subject); out.add(obs(GameFacts.QUEST_STEP, o.clock, o.subject, "", new long[]{ 0 }, new String[]{ "offered and accepted" }, depth, branch, hero)); }
								else if (step.equals("ready")) out.add(obs(GameFacts.QUEST_STEP, o.clock, o.subject, "", new long[]{ 0 }, new String[]{ "progress: objective done, reward waiting" }, depth, branch, hero));
								else if (step.equals("done")){ openQuests.remove(o.subject); out.add(obs(GameFacts.QUEST_STEP, o.clock, o.subject, "", new long[]{ 0 }, new String[]{ "completed" }, depth, branch, hero)); }
							} else if (k.equals("economy.trade") && o.tags.length > 0 && "sell".equals(o.tags[0]) && o.values.length >= 1){
								sellClocks.add(new long[]{ o.clock });
								sellNames.add(o.subject);
								sellPrices.add(o.values[0]);
							} else if (k.equals("item.useTruth") && o.tags.length > 0){
								String cls = o.subject.substring(o.subject.lastIndexOf('.') + 1);
								for (String x : ESCAPES){
									if (x.equals(cls) && !"DROP".equals(o.tags[0]) && !"THROW".equals(o.tags[0])){
										out.add(obs(GameFacts.ESCAPE, o.clock, readable(cls), "", new long[]{ hpMax > 0 ? Math.round(100f * hp / hpMax) : NR }, null, depth, branch, hero));
										break;
									}
								}
							} else if (k.equals("explore.rest") && o.values.length >= 1){
								if (o.values[0] == 0 && restStart >= 0 && o.clock - restLast <= 1){
									restLast = o.clock;
								} else {
									if (restStart >= 0) out.add(restSpan(restStart, restLast, restHpBefore, hp, hpMax, depth, branch, hero));
									restStart = o.clock;
									restLast = o.clock;
									restHpBefore = hp;
									if (o.values[0] == 1){
										//a rest until healed goes on by itself: how long it lasted was not recorded
										out.add(obs(GameFacts.REST_SPAN, o.clock, "", "", new long[]{ NR, hp, NR, NR }, new String[]{ "not recorded" }, depth, branch, hero));
										restStart = -1;
									}
								}
							} else if (k.equals("time.active") && o.values.length >= 1){
								//a running total per session: only the last value of each session is kept
								if (activePrev >= 0 && o.values[0] < activePrev) out.add(obs(GameFacts.TIME_FOREGROUND, activeClock, "", "", new long[]{ activePrev, NR }, new String[]{ "session (time played)" }, depth, branch, hero));
								activePrev = o.values[0];
								activeClock = o.clock;
							}
						}
				}
			} catch (RuntimeException unreadable){
				//one unreadable event adds nothing
			}
		}
		if (restStart >= 0) out.add(restSpan(restStart, restLast, restHpBefore, hp, hpMax, depth, branch, hero));
		if (activePrev >= 0) out.add(obs(GameFacts.TIME_FOREGROUND, activeClock, "", "", new long[]{ activePrev, NR }, new String[]{ "session (time played)" }, depth, branch, hero));
		if (healStart >= 0) out.add(healEnd(healStart, healLast, healTotal, healPctBefore, healPctAfter, depth, branch, hero));
		return out;
	}

	private static boolean searchAtSameClock( List<ApdEvent> events, ReadResult r, int i, long clock, boolean intentional ){
		for (int k = i + 1; k < events.size(); k++){
			ApdEvent e = events.get(k);
			if (e.clock != clock) break;
			if (!FactEvents.isFactEvent(e.type)) continue;
			try {
				for (FactEvents.Observation o : FactEvents.decode(e, r)){
					if (o.key.equals("explore.search") && o.values.length >= 2 && (o.values[0] == 1) == intentional && (intentional || o.values[1] == 1)) return true;
				}
			} catch (RuntimeException ignored){}
		}
		return false;
	}

	private static FactEvents.Observation restSpan( long start, long last, int hpBefore, int hp, int hpMax, int depth, int branch, int hero ){
		return obs(GameFacts.REST_SPAN, start, "", "", new long[]{ last - start + 1, hpBefore, hp, NR }, new String[]{ "not recorded" }, depth, branch, hero);
	}

	private static FactEvents.Observation healEnd( long start, long last, long total, int before, int after, int depth, int branch, int hero ){
		return obs(GameFacts.HEAL_EFFECT, last, "Healing", "", new long[]{ total, before, after }, new String[]{ "end" }, depth, branch, hero);
	}

	private static FloorAcc floorAcc( Map<Long, FloorAcc> floors, long key ){
		FloorAcc f = floors.get(key);
		if (f == null){
			f = new FloorAcc();
			floors.put(key, f);
		}
		return f;
	}

	private static void addHunger( FloorAcc f, int state, long since, long now ){
		if (since < 0 || now <= since) return;
		if (state == CombatEvents.HUNGER_HUNGRY) f.hungry += now - since;
		else if (state == CombatEvents.HUNGER_STARVING) f.starving += now - since;
	}

	private static void leaveFloor( List<FactEvents.Observation> out, Map<Long, FloorAcc> floors, long key, int depth, int branch, int hero, int width,
	                                long clock, String how, int hungerState, long hungerSince, boolean ended ){
		FloorAcc f = floorAcc(floors, key);
		if (hungerState >= 0) addHunger(f, hungerState, hungerSince, clock);
		long walkedPct = NR;
		//the true map is hidden information while a run is going: only an ended run's walked share is worked out from it
		if (ended && f.map != null && f.mapWidth > 0){
			int reachable = 0, walked = 0;
			for (int c = 0; c < f.map.length(); c++){
				char ch = f.map.charAt(c);
				if (ch == FloorMaps.WALL || ch == FloorMaps.CHASM || ch == FloorMaps.HIDDEN_DOOR) continue;
				reachable++;
				if (f.walked.get(c)) walked++;
			}
			if (reachable > 0) walkedPct = 10000L * walked / reachable;
		}
		out.add(obs(GameFacts.FLOOR_HUNGER, clock, "", "", new long[]{ f.hungry, f.starving, f.starvingDamage }, null, depth, branch, hero));
		out.add(obs(GameFacts.FLOOR_EXPLORED, clock, "", "", new long[]{ NR, walkedPct, NR, NR, NR, NR, f.turns, f.starving, f.starvingDamage, NR, f.trapsByHero },
				new String[]{ how }, depth, branch, hero));
	}

	//what kind of place a cell is on a recorded map: doorway, dead end (one way out), corridor (two), or room
	static String place( String map, int w, int cell ){
		if (map == null || w <= 0 || cell < 0 || cell >= map.length()) return "not recorded";
		char c = map.charAt(cell);
		if (c == FloorMaps.DOOR || c == FloorMaps.LOCKED_DOOR || c == FloorMaps.CRYSTAL_DOOR) return "doorway";
		int open = 0;
		for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++){
			if (dx == 0 && dy == 0) continue;
			int x = cell % w + dx, y = cell / w + dy;
			if (x < 0 || x >= w || y < 0) continue;
			int n = x + y * w;
			if (n >= map.length()) continue;
			char m = map.charAt(n);
			if (m != FloorMaps.WALL && m != FloorMaps.CHASM && m != FloorMaps.HIDDEN_DOOR) open++;
		}
		return open <= 1 ? "dead end" : open <= 2 ? "corridor" : "room";
	}

	private static FactEvents.Observation obs( FactKind k, long clock, String subject, String actor, long[] values, String[] tags, int depth, int branch, int hero ){
		int n = k.values().size();
		long[] v = new long[n];
		for (int i = 0; i < n; i++) v[i] = NR;
		if (values != null) for (int i = 0; i < values.length && i < n - 3; i++) v[i] = values[i];
		v[n - 3] = depth;
		v[n - 2] = branch;
		v[n - 1] = hero;
		String[] t = new String[k.tags().size()];
		for (int i = 0; i < t.length; i++) t[i] = tags != null && i < tags.length && tags[i] != null ? tags[i] : "";
		return new FactEvents.Observation(k.key, subject == null ? "" : subject, actor == null ? "" : actor, clock, v, t);
	}

	static String readable( String cls ){
		if (cls == null) return "";
		String n = cls.substring(cls.lastIndexOf('.') + 1);
		int dollar = n.lastIndexOf('$');
		if (dollar >= 0 && dollar < n.length() - 1) n = n.substring(dollar + 1);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < n.length(); i++){
			char ch = n.charAt(i);
			if (i > 0 && Character.isUpperCase(ch) && !Character.isUpperCase(n.charAt(i - 1))) sb.append(' ');
			sb.append(i == 0 ? ch : Character.toLowerCase(ch));
		}
		return sb.toString();
	}
}
