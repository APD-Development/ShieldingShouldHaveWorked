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

package com.shatteredpixel.shatteredpixeldungeon.apd.replay;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.Difficulty;
import com.shatteredpixel.shatteredpixeldungeon.apd.recorder.ApdPlay;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ApdEvent;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.EventTypes;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.GenerationEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ItemEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LogHeader;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//Rebuilds the pick-one choices of a run recorded before telemetry 1.17, for its upgrade file (Chris, Nov 29):
//
// - Sad ghost, Wandmaker, Blacksmith, Imp: the offered items are the run's own ITEM_GENERATED quest rewards (owner = that quest giver),
//   paired with the one the player actually received. A run without those events gets its quest floors regenerated from the seed, the
//   same way seed floors are (FloorReplay).
// - Trinket catalyst: the TRINKET deck is rebuilt from the seed and every trinket draw is replayed in order (each catalyst's 4 options,
//   each Scroll of Transmutation into a trinket).
//
// Every rebuilt choice is checked against what the player really received. When the received item is not among the rebuilt options,
// the choice is written as "could not be rebuilt" with only the received item, never with guessed options. Rows say how they were
// rebuilt (PickOne.FROM_ITEMS / FROM_SEED), kept apart from live recordings (PickOne.LIVE).
public final class PickOneRebuild implements RunUpgrade.Extras {

	public static final PickOneRebuild INSTANCE = new PickOneRebuild();

	private PickOneRebuild(){}

	public static void install(){
		RunUpgrade.setExtras(INSTANCE);
	}

	@Override
	public String id(){
		return "picks=1";
	}

	//---- counts for the report (per quest giver), over every run rebuilt since the last reset ----

	public static final class Tally {
		public int choices;          //a pick happened (or for "never picked", an offer was reached)
		public int fromItems;        //rebuilt from recorded items and matched
		public int fromSeed;         //rebuilt from the seed and matched
		public int notRebuilt;       //a pick whose item was not among the rebuilt options, or no seed to rebuild from
		public int neverPicked;      //offered and reached, nothing taken
		public int seedChecked;      //runs with recorded offers that were also regenerated from the seed
		public int seedAgreed;       //... and the regenerated offer was the same
		public List<String> notes = new ArrayList<>();

		@Override
		public String toString(){
			return "choices " + choices + ", rebuilt and matched " + (fromItems + fromSeed) + " (from recorded items " + fromItems + ", from the seed "
					+ fromSeed + "), could not be rebuilt " + notRebuilt + ", offered but never picked " + neverPicked
					+ "; seed regeneration agreed with the recorded offer " + seedAgreed + "/" + seedChecked;
		}
	}

	public static final Map<String, Tally> TALLY = new LinkedHashMap<>();
	//tests: keep the disagreements between recorded and regenerated offers in the tally notes
	public static boolean DEBUG = false;

	public static synchronized void resetTally(){
		TALLY.clear();
	}

	private static synchronized Tally tally( String giver ){
		Tally t = TALLY.get(giver);
		if (t == null){
			t = new Tally();
			TALLY.put(giver, t);
		}
		return t;
	}

	//---- the run, as its log tells it ----

	private static final class Truth {
		long clock;
		int level;
		String enchant;
		Truth( long clock, int level, String enchant ){
			this.clock = clock;
			this.level = level;
			this.enchant = enchant == null ? "" : enchant;
		}
	}

	private static final class ItemInfo {
		String cls = "";
		int origin = -1;
		final List<Truth> truths = new ArrayList<>();
		long firstAcquire = -1;
		int acquireDepth = -1, acquireBranch = -1;
		final List<Long> touches = new ArrayList<>();   //every event of the item but sightings

		Truth at( long clock ){
			Truth best = null;
			for (Truth t : truths) if (t.clock <= clock) best = t;
			return best != null ? best : truths.isEmpty() ? null : truths.get(0);
		}
	}

	private static final class Enter {
		long clock;
		int depth, branch;
	}

	private static final class TrinketEvent {
		long clock;
		int depth, branch;
		boolean catalyst;            //a catalyst used (else a transmutation)
		String picked = "";          //the trinket received
		int pickedLevel;
		String from = "";            //transmutation: the trinket it was made from
	}

	private static final class Run {
		String build = "";
		boolean seedKnown;
		long seed;
		String heroClass = "";
		int challenges, exotic, difficulty, balance;
		int maxDepth;
		final Map<String, ItemInfo> items = new HashMap<>();
		//quest giver -> offered options (uid set), in the order they were generated
		final Map<String, List<PickOne.Option>> offered = new LinkedHashMap<>();
		final Map<String, Integer> offeredDepth = new HashMap<>();
		final Map<String, long[]> doneAt = new HashMap<>();   //giver -> {clock, depth}
		final List<Enter> enters = new ArrayList<>();
		final List<TrinketEvent> trinkets = new ArrayList<>();

		ItemInfo item( String uid ){
			ItemInfo i = items.get(uid);
			if (i == null){
				i = new ItemInfo();
				items.put(uid, i);
			}
			return i;
		}
	}

	private static String giverOf( String owner ){
		if (owner == null) return null;
		if (owner.endsWith(".Ghost")) return PickOne.GHOST;
		if (owner.endsWith(".Wandmaker")) return PickOne.WANDMAKER;
		if (owner.endsWith(".Blacksmith")) return PickOne.BLACKSMITH;
		if (owner.endsWith(".Imp")) return PickOne.IMP;
		return null;
	}

	private static String giverOfQuest( String npc ){
		if ("Sad ghost".equals(npc)) return PickOne.GHOST;
		if ("Wandmaker".equals(npc)) return PickOne.WANDMAKER;
		if ("Blacksmith".equals(npc)) return PickOne.BLACKSMITH;
		if ("Ambitious imp".equals(npc)) return PickOne.IMP;
		return null;
	}

	private static boolean isTrinket( String cls ){
		return cls != null && cls.startsWith("items.trinkets.") && !cls.endsWith("TrinketCatalyst");
	}

	private static boolean isCatalyst( String cls ){
		return cls != null && cls.endsWith("items.trinkets.TrinketCatalyst");
	}

	private static Run parse( ReadResult r ){
		Run run = new Run();
		run.build = r.header == null || r.header.writerBuild == null ? "" : r.header.writerBuild;
		boolean started = false;
		//per clock: catalysts used, trinkets made (crafted / observed), trinkets transformed away, trinkets transformed into
		Map<Long, TrinketEvent> catalystAt = new LinkedHashMap<>();
		Map<Long, String> transformedFrom = new HashMap<>();
		Map<Long, String[]> transformedTo = new LinkedHashMap<>();
		int depth = 0, branch = 0;
		for (ApdEvent e : r.events){
			try {
				switch (e.type){
					case EventTypes.RUN_START: {
						if (started) break;
						started = true;
						LifecycleEvents.RunStart s = LifecycleEvents.decodeRunStart(e, r);
						boolean redacted = r.header != null && r.header.writerBuild != null && r.header.writerBuild.startsWith(LogHeader.REDACTED_PREFIX);
						run.seedKnown = !redacted && s.seedType != LifecycleEvents.SEED_REVIEW && s.seed != 0;
						run.seed = s.seed;
						run.heroClass = s.heroClass == null ? "" : s.heroClass.toUpperCase();
						run.challenges = s.challenges;
						run.exotic = s.exoticChance == LifecycleEvents.EXOTIC_NOT_RECORDED ? 0 : s.exoticChance;
						run.difficulty = s.difficulty;
						run.balance = s.difficultyBalance;
						break;
					}
					case EventTypes.LEVEL_ENTER: {
						LifecycleEvents.LevelEnter l = LifecycleEvents.decodeLevelEnter(e, r);
						Enter en = new Enter();
						en.clock = e.clock;
						en.depth = l.depth;
						en.branch = l.branch;
						run.enters.add(en);
						depth = l.depth;
						branch = l.branch;
						run.maxDepth = Math.max(run.maxDepth, l.depth);
						break;
					}
					case EventTypes.ITEM_GENERATED: {
						GenerationEvents.ItemGenerated g = GenerationEvents.decodeItemGenerated(e, r);
						ItemInfo i = run.item(g.uid);
						i.cls = g.trueClass;
						i.truths.add(new Truth(e.clock, g.trueLevel, g.enchant));
						run.maxDepth = Math.max(run.maxDepth, g.where.depth);
						String giver = g.container == GenerationEvents.C_QUEST_REWARD ? giverOf(g.owner) : null;
						if (giver != null){
							List<PickOne.Option> l = run.offered.get(giver);
							if (l == null){
								l = new ArrayList<>();
								run.offered.put(giver, l);
								run.offeredDepth.put(giver, g.where.depth);
							}
							boolean dup = false;
							for (PickOne.Option o : l) if (o.uid.equals(g.uid)) dup = true;
							if (!dup){
								PickOne.Option o = new PickOne.Option(g.trueClass, g.trueLevel, g.enchant);
								o.uid = g.uid;
								l.add(o);
							}
						}
						break;
					}
					case EventTypes.ITEM_REGISTERED: {
						ItemEvents.Registered g = ItemEvents.decodeRegistered(e, r);
						ItemInfo i = run.item(g.uid);
						if (i.cls.isEmpty()) i.cls = g.trueClass;
						if (i.origin < 0) i.origin = g.origin;
						i.truths.add(new Truth(e.clock, g.trueLevel, g.enchant));
						if (g.origin != ItemEvents.ORIGIN_COPY && g.origin != ItemEvents.ORIGIN_GENERATED){
							if (isTrinket(g.trueClass)){
								if (g.origin == ItemEvents.ORIGIN_TRANSFORMED){
									transformedTo.put(e.clock, new String[]{ g.trueClass, String.valueOf(g.where.depth), String.valueOf(g.where.branch) });
								} else {
									TrinketEvent t = catalystAt.get(e.clock);
									if (t == null){
										t = new TrinketEvent();
										t.clock = e.clock;
										catalystAt.put(e.clock, t);
									}
									if (t.picked.isEmpty()){
										t.picked = g.trueClass;
										t.pickedLevel = g.trueLevel;
										t.depth = g.where.depth;
										t.branch = g.where.branch;
									}
								}
							}
						}
						break;
					}
					case EventTypes.ITEM_TRUTH_CHANGED: {
						ItemEvents.TruthChanged t = ItemEvents.decodeTruthChanged(e, r);
						run.item(t.uid).truths.add(new Truth(e.clock, t.newLevel, t.newEnchant));
						run.item(t.uid).touches.add(e.clock);
						break;
					}
					case EventTypes.ITEM_ACQUIRED: {
						ItemEvents.Acquired a = ItemEvents.decodeAcquired(e, r);
						ItemInfo i = run.item(a.uid);
						if (i.firstAcquire < 0){
							i.firstAcquire = e.clock;
							i.acquireDepth = a.where.depth;
							i.acquireBranch = a.where.branch;
						}
						i.touches.add(e.clock);
						run.maxDepth = Math.max(run.maxDepth, a.where.depth);
						break;
					}
					case EventTypes.ITEM_LEFT: {
						ItemEvents.Left l = ItemEvents.decodeLeft(e, r);
						ItemInfo i = run.item(l.uid);
						i.touches.add(e.clock);
						if (isCatalyst(i.cls)){
							TrinketEvent t = catalystAt.get(e.clock);
							if (t == null){
								t = new TrinketEvent();
								t.clock = e.clock;
								catalystAt.put(e.clock, t);
							}
							t.catalyst = true;
						} else if (isTrinket(i.cls) && l.reason == ItemEvents.LEFT_TRANSFORMED){
							transformedFrom.put(e.clock, i.cls);
						}
						break;
					}
					case EventTypes.ITEM_EQUIPPED: case EventTypes.ITEM_UNEQUIPPED: case EventTypes.ITEM_KNOWLEDGE: {
						String uid = e.reader(r).string();
						if (uid != null) run.item(uid).touches.add(e.clock);
						break;
					}
					case EventTypes.FACT: {
						for (FactEvents.Observation o : FactEvents.decode(e, r)){
							if (!"npc.quest".equals(o.key) || o.tags.length == 0 || !"done".equals(o.tags[0])) continue;
							String giver = giverOfQuest(o.subject);
							if (giver != null && !run.doneAt.containsKey(giver)){
								run.doneAt.put(giver, new long[]{ o.clock, o.values.length > 0 ? o.values[0] : depth });
							}
						}
						break;
					}
					default:
				}
			} catch (RuntimeException unreadable){
				//one unreadable event adds nothing
			}
		}
		//a trinket that turned up without coming from a transmutation came from a catalyst (the only other way to get one), even when the
		//catalyst's own use is not in the log (a trinket first seen after recording started, or a log without the catalyst's events)
		for (TrinketEvent t : catalystAt.values()){
			if (t.picked.isEmpty()) continue;
			t.catalyst = true;
			run.trinkets.add(t);
		}
		for (Map.Entry<Long, String[]> to : transformedTo.entrySet()){
			String from = transformedFrom.get(to.getKey());
			if (from == null) continue;
			TrinketEvent t = new TrinketEvent();
			t.clock = to.getKey();
			t.catalyst = false;
			t.picked = to.getValue()[0];
			t.from = from;
			t.depth = Integer.parseInt(to.getValue()[1]);
			t.branch = Integer.parseInt(to.getValue()[2]);
			run.trinkets.add(t);
		}
		java.util.Collections.sort(run.trinkets, (a, b) -> Long.compare(a.clock, b.clock));
		return run;
	}

	//---- the seed's quest offers (FloorReplay) ----

	private static final class SeedOffers {
		final Map<String, List<PickOne.Option>> offered = new LinkedHashMap<>();
		final Map<String, Integer> depth = new HashMap<>();
	}

	private static final int LAST_QUEST_FLOOR = 19;

	//null: a game is open, try later. An empty result: this run cannot be regenerated.
	private static SeedOffers seedOffers( Run run, int upTo ) throws FloorReplay.Refused {
		SeedOffers out = new SeedOffers();
		if (!run.seedKnown || upTo < 2) return out;
		HeroClass cls;
		try {
			cls = HeroClass.valueOf(run.heroClass);
		} catch (IllegalArgumentException e){
			return out;
		}
		int diff = run.difficulty > 0 ? Difficulty.normalize(run.difficulty) : Difficulty.DEFAULT;
		int bal = run.difficulty > 0 ? run.balance : Difficulty.balanceRevision(diff);
		if (!Difficulty.supportsRevision(diff, bal)) return out;
		FloorReplay.replay(run.seed, run.challenges, run.exotic, diff, bal, cls, Math.min(LAST_QUEST_FLOOR, upTo), (d, level) -> {
			capture(out, PickOne.GHOST, d, Ghost.Quest.weapon == null ? null : Arrays.<Item>asList(Ghost.Quest.weapon, Ghost.Quest.armor), Ghost.Quest.enchant, Ghost.Quest.glyph);
			capture(out, PickOne.WANDMAKER, d, Wandmaker.Quest.wand1 == null ? null : Arrays.<Item>asList(Wandmaker.Quest.wand1, Wandmaker.Quest.wand2), null, null);
			capture(out, PickOne.BLACKSMITH, d, Blacksmith.Quest.smithRewards, Blacksmith.Quest.smithEnchant, Blacksmith.Quest.smithGlyph);
			capture(out, PickOne.IMP, d, Imp.Quest.rewardOptions, null, null);
		});
		return out;
	}

	private static void capture( SeedOffers out, String giver, int depth, List<? extends Item> items, Object enchant, Object glyph ){
		if (out.offered.containsKey(giver) || items == null || items.isEmpty()) return;
		out.offered.put(giver, ApdPlay.pickOptions(items, enchant, glyph));
		out.depth.put(giver, depth);
	}

	//---- rebuilding ----

	@Override
	public List<FactEvents.Observation> extra( ReadResult r ){
		Run run = parse(r);
		List<FactEvents.Observation> out = new ArrayList<>();
		try {
			boolean anyQuest = !run.offered.isEmpty() || !run.doneAt.isEmpty();
			SeedOffers seed = anyQuest || run.maxDepth >= 2 ? seedOffers(run, run.maxDepth) : new SeedOffers();
			for (String giver : new String[]{ PickOne.GHOST, PickOne.WANDMAKER, PickOne.BLACKSMITH, PickOne.IMP }){
				quest(run, seed, giver, out);
			}
			catalysts(run, out);
		} catch (FloorReplay.Refused busy){
			return null;
		}
		return out;
	}

	private static void quest( Run run, SeedOffers seed, String giver, List<FactEvents.Observation> out ){
		Tally t = tally(giver);
		List<PickOne.Option> recorded = run.offered.get(giver);
		List<PickOne.Option> fromSeed = seed.offered.get(giver);
		boolean hasRecorded = recorded != null && !recorded.isEmpty();
		if (hasRecorded && fromSeed != null){
			t.seedChecked++;
			if (sameOffer(recorded, fromSeed)){ t.seedAgreed++; if (DEBUG) t.notes.add("AGREE " + run.build); }
			else if (DEBUG) t.notes.add("DIFFER " + run.build + " recorded [" + PickOne.offered(recorded) + "] seed [" + PickOne.offered(fromSeed) + "] floor " + run.offeredDepth.get(giver) + "/" + seed.depth.get(giver));
		}
		if (hasRecorded){
			//the quest's own enchant or glyph is not in the generation record (it goes onto the reward when taken): taken from the seed
			//regeneration only when that regenerated the same offer
			List<PickOne.Option> opts = copy(recorded);
			boolean enchantsFromSeed = fromSeed != null && sameOffer(recorded, fromSeed);
			if (enchantsFromSeed) for (int i = 0; i < opts.size(); i++) if (opts.get(i).enchant.isEmpty()) opts.get(i).enchant = fromSeed.get(i).enchant;
			int taken = -1;
			long when = -1;
			int depth = -1, branch = 0;
			if (PickOne.IMP.equals(giver)){
				taken = keptFromVault(run, opts, run.offeredDepth.get(giver));
				int held = taken < 0 ? pickedUpInVault(run, opts) : -1;
				if (held >= 0){
					//picked up in the vault, but the old log never shows it again after leaving: whether it was the one kept is not known
					ItemInfo i = run.items.get(opts.get(held).uid);
					t.choices++;
					t.notRebuilt++;
					out.add(PickOne.notRebuilt(giver, opts.get(held), "picked up in the vault, but the log does not show whether it was the one kept when leaving",
							i.firstAcquire, i.acquireDepth, i.acquireBranch, -1));
					return;
				}
				if (taken >= 0){
					ItemInfo i = run.items.get(opts.get(taken).uid);
					when = i.firstAcquire;
					depth = i.acquireDepth;
					branch = i.acquireBranch;
				}
			} else {
				for (int i = 0; i < opts.size(); i++){
					ItemInfo info = run.items.get(opts.get(i).uid);
					if (info == null || info.firstAcquire < 0) continue;
					if (when < 0 || info.firstAcquire < when){
						when = info.firstAcquire;
						taken = i;
						depth = info.acquireDepth;
						branch = info.acquireBranch;
					}
				}
			}
			if (taken >= 0){
				//the taken one as it really was right after it was taken (the quest's enchant or glyph is on it now)
				ItemInfo info = run.items.get(opts.get(taken).uid);
				Truth tr = info.at(when);
				if (tr != null && opts.get(taken).enchant.isEmpty()) opts.get(taken).enchant = tr.enchant;
				String note = enchantsFromSeed || !hasQuestEnchant(giver) ? "" : "the enchant or glyph of the options not taken was not recorded";
				t.choices++;
				t.fromItems++;
				out.addAll(PickOne.made(giver, opts, taken, PickOne.FROM_ITEMS, note, when, depth, branch, -1));
				return;
			}
			long[] reached = reachedAt(run, giver, run.offeredDepth.get(giver));
			if (reached != null){
				t.choices++;
				t.neverPicked++;
				out.addAll(PickOne.made(giver, opts, -1, PickOne.FROM_ITEMS, neverNote(giver), reached[0], (int) reached[1], (int) reached[2], -1));
			}
			return;
		}
		//no recorded offer: regenerate from the seed
		long[] reached = reachedAt(run, giver, seed.depth.get(giver));
		if (fromSeed == null){
			long[] done = run.doneAt.get(giver);
			if (done != null && (PickOne.GHOST.equals(giver) || PickOne.WANDMAKER.equals(giver))){
				//the reward was taken, but neither the offer nor the seed is in this log
				t.choices++;
				t.notRebuilt++;
				out.add(PickOne.notRebuilt(giver, null, run.seedKnown ? "the seed's floors could not be regenerated for this run" : "this run's log has no seed to rebuild from",
						done[0], (int) done[1], 0, -1));
			}
			return;
		}
		int qDepth = seed.depth.get(giver);
		String takenUid = null;
		int taken = -1;
		long when = -1;
		int depth = qDepth, branch = 0;
		//what the player received there: the first item first acquired on the quest's floor with the class of one of the options
		List<String> candidates = new ArrayList<>();
		for (Map.Entry<String, ItemInfo> e : run.items.entrySet()){
			ItemInfo i = e.getValue();
			if (i.firstAcquire < 0 || i.acquireDepth != qDepth) continue;
			for (PickOne.Option o : fromSeed) if (o.cls.equals(i.cls)){ candidates.add(e.getKey()); break; }
		}
		if (PickOne.IMP.equals(giver)){
			List<PickOne.Option> withUids = new ArrayList<>();
			for (String uid : candidates){
				ItemInfo i = run.items.get(uid);
				Truth tr = i.at(i.firstAcquire);
				PickOne.Option o = new PickOne.Option(i.cls, tr == null ? 0 : tr.level, tr == null ? "" : tr.enchant);
				o.uid = uid;
				withUids.add(o);
			}
			int kept = keptFromVault(run, withUids, qDepth);
			if (kept >= 0) takenUid = withUids.get(kept).uid;
			else {
				int held = pickedUpInVault(run, withUids);
				if (held >= 0){
					ItemInfo i = run.items.get(withUids.get(held).uid);
					t.choices++;
					t.notRebuilt++;
					out.add(PickOne.notRebuilt(giver, withUids.get(held), "picked up in the vault, but the log does not show whether it was the one kept when leaving",
							i.firstAcquire, i.acquireDepth, i.acquireBranch, -1));
					return;
				}
			}
		} else {
			for (String uid : candidates){
				ItemInfo i = run.items.get(uid);
				if (takenUid == null || i.firstAcquire < run.items.get(takenUid).firstAcquire) takenUid = uid;
			}
		}
		if (takenUid != null){
			ItemInfo i = run.items.get(takenUid);
			Truth tr = i.at(i.firstAcquire);
			PickOne.Option got = new PickOne.Option(i.cls, tr == null ? 0 : tr.level, tr == null ? "" : tr.enchant);
			when = i.firstAcquire;
			depth = i.acquireDepth;
			branch = i.acquireBranch;
			for (int k = 0; k < fromSeed.size(); k++) if (fromSeed.get(k).sameAs(got)){ taken = k; break; }
			t.choices++;
			if (taken >= 0){
				t.fromSeed++;
				out.addAll(PickOne.made(giver, fromSeed, taken, PickOne.FROM_SEED, "", when, depth, branch, -1));
			} else {
				t.notRebuilt++;
				out.add(PickOne.notRebuilt(giver, got, "what was received is not among the options regenerated from the seed", when, depth, branch, -1));
			}
			return;
		}
		long[] done = run.doneAt.get(giver);
		if (done != null && (PickOne.GHOST.equals(giver) || PickOne.WANDMAKER.equals(giver))){
			//the reward was taken but no item of an offered kind was received on that floor: the regenerated offer does not match
			t.choices++;
			t.notRebuilt++;
			out.add(PickOne.notRebuilt(giver, null, "the reward was taken, but nothing among the options regenerated from the seed was received",
					done[0], (int) done[1], 0, -1));
			return;
		}
		if (reached != null){
			t.choices++;
			t.neverPicked++;
			out.addAll(PickOne.made(giver, fromSeed, -1, PickOne.FROM_SEED, neverNote(giver), reached[0], (int) reached[1], (int) reached[2], -1));
		}
	}

	private static boolean hasQuestEnchant( String giver ){
		return PickOne.GHOST.equals(giver) || PickOne.BLACKSMITH.equals(giver);
	}

	private static String neverNote( String giver ){
		if (PickOne.BLACKSMITH.equals(giver)) return "the smith's items were offered, none was taken";
		if (PickOne.IMP.equals(giver)) return "the vault was entered, none of its treasures was kept";
		return "the reward was offered, none was taken";
	}

	//when the player reached the choice: Sad ghost / Wandmaker: the quest was done; Blacksmith: the quest was done (the smith's items are
	//offered for favor); Imp: the vault was entered. {clock, depth, branch}, or null when it was never reached.
	private static long[] reachedAt( Run run, String giver, Integer questDepth ){
		if (PickOne.IMP.equals(giver)){
			if (questDepth == null) return null;
			for (Enter e : run.enters) if (e.depth == questDepth && e.branch > 0) return new long[]{ e.clock, e.depth, e.branch };
			return null;
		}
		long[] done = run.doneAt.get(giver);
		return done == null ? null : new long[]{ done[0], done[1], 0 };
	}

	//the Imp's vault: the treasure the hero still had after leaving it (any event of it after the first return to the main dungeon)
	private static int keptFromVault( Run run, List<PickOne.Option> opts, Integer questDepth ){
		if (questDepth == null) return -1;
		long in = -1, out = -1;
		for (Enter e : run.enters){
			if (in < 0 && e.depth == questDepth && e.branch > 0) in = e.clock;
			else if (in >= 0 && e.branch == 0){
				out = e.clock;
				break;
			}
		}
		if (out < 0) return -1;
		for (int i = 0; i < opts.size(); i++){
			ItemInfo info = run.items.get(opts.get(i).uid);
			if (info == null || info.firstAcquire < 0) continue;
			for (long c : info.touches) if (c >= out) return i;
		}
		return -1;
	}

	//the first of the options picked up inside the vault (a branch level), -1 for none
	private static int pickedUpInVault( Run run, List<PickOne.Option> opts ){
		int best = -1;
		long when = -1;
		for (int i = 0; i < opts.size(); i++){
			ItemInfo info = run.items.get(opts.get(i).uid);
			if (info == null || info.firstAcquire < 0 || info.acquireBranch <= 0) continue;
			if (when < 0 || info.firstAcquire < when){
				when = info.firstAcquire;
				best = i;
			}
		}
		return best;
	}

	private static boolean sameOffer( List<PickOne.Option> recorded, List<PickOne.Option> seed ){
		if (recorded.size() != seed.size()) return false;
		for (int i = 0; i < recorded.size(); i++){
			PickOne.Option a = recorded.get(i), b = seed.get(i);
			if (!a.cls.equals(b.cls) || a.level != b.level) return false;
			//the recorded offer has no quest enchant on it (it goes on when taken); an enchant of the item itself must match
			if (!a.enchant.isEmpty() && !a.enchant.equals(b.enchant)) return false;
		}
		return true;
	}

	private static List<PickOne.Option> copy( List<PickOne.Option> l ){
		List<PickOne.Option> out = new ArrayList<>();
		for (PickOne.Option o : l){
			PickOne.Option c = new PickOne.Option(o.cls, o.level, o.enchant);
			c.uid = o.uid;
			out.add(c);
		}
		return out;
	}

	//---- trinket catalyst: the deck, replayed draw by draw ----

	private static void catalysts( Run run, List<FactEvents.Observation> out ) throws FloorReplay.Refused {
		if (run.trinkets.isEmpty()) return;
		Tally t = tally(PickOne.CATALYST);
		List<List<PickOne.Option>> drew = null;
		if (run.seedKnown){
			List<String> steps = new ArrayList<>();
			for (TrinketEvent e : run.trinkets) steps.add(e.catalyst ? null : e.from);
			drew = FloorReplay.trinketDraws(run.seed, run.challenges, steps);
		}
		boolean inStep = true;
		for (int k = 0; k < run.trinkets.size(); k++){
			TrinketEvent e = run.trinkets.get(k);
			if (!e.catalyst){
				//a transmutation: the deck stays in step only while what it gave matches the run
				if (drew != null && !drew.get(k).get(0).cls.equals(e.picked)) inStep = false;
				continue;
			}
			t.choices++;
			PickOne.Option got = new PickOne.Option(e.picked, e.pickedLevel, "");
			if (drew == null){
				t.notRebuilt++;
				out.add(PickOne.notRebuilt(PickOne.CATALYST, got, "this run's log has no seed to rebuild the trinket deck from", e.clock, e.depth, e.branch, -1));
				continue;
			}
			List<PickOne.Option> opts = new ArrayList<>();
			int taken = -1;
			for (PickOne.Option o : drew.get(k)){
				if (taken < 0 && o.cls.equals(e.picked)) taken = opts.size();
				opts.add(o);
			}
			if (taken < 0){
				t.notRebuilt++;
				out.add(PickOne.notRebuilt(PickOne.CATALYST, got, inStep
						? "the trinket received is not among the 4 rebuilt options (a catalyst may have been opened in another order)"
						: "the rebuilt deck fell out of step with the run at an earlier transmutation", e.clock, e.depth, e.branch, -1));
				continue;
			}
			t.fromSeed++;
			out.addAll(PickOne.made(PickOne.CATALYST, opts, taken, PickOne.FROM_SEED, "", e.clock, e.depth, e.branch, -1));
		}
	}
}
