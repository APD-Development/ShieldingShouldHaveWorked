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

package com.shatteredpixel.shatteredpixeldungeon.apd.recorder;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.FactKind;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.GameFacts;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.watabou.utils.Point;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

//Telemetry 1.17 (Chris, Nov 28, APD-telemetry-spec): the step-by-step record of exploring, searching, fighting, items, survival and the
//app itself. Reads the game, never changes it and never consumes a random number. Every method is reached through ApdPlay, which
//swallows errors, so a statistics problem can never reach gameplay.
//
//What a floor's record needs to survive a save and reload (tiles walked, rooms entered, creatures and traps already seen, turns spent)
//is kept in Level.apdTrace, a short text written into the floor's own save. Nothing in it is read by the game.
final class TraceTracker {

	private final FactTracker facts;

	TraceTracker( FactTracker facts ){
		this.facts = facts;
	}

	private static long turn(){
		return GameSnapshot.turn();
	}

	//while the summary of a floor being left is written, the hero is already on the next one: their last cell on the old floor is used
	private int heroCellOverride = Integer.MIN_VALUE;

	private int heroCell(){
		if (heroCellOverride != Integer.MIN_VALUE) return heroCellOverride;
		return Dungeon.hero == null ? -1 : Dungeon.hero.pos;
	}

	private int width(){
		if (heroCellOverride != Integer.MIN_VALUE && floorLevel != null) return floorLevel.width();
		return Dungeon.level == null ? 0 : Dungeon.level.width();
	}

	private void rec( FactKind k, String subject, String actor, long[] values, String[] tags ){
		//every 1.17 kind ends with the floor, its branch and the hero's cell (spec rule 2); the turn is the fact's clock
		long[] v = new long[(values == null ? 0 : values.length) + 3];
		if (values != null) System.arraycopy(values, 0, v, 0, values.length);
		boolean old = heroCellOverride != Integer.MIN_VALUE;
		v[v.length - 3] = old ? floorDepth : Dungeon.depth;
		v[v.length - 2] = old ? floorBranch : Dungeon.branch;
		v[v.length - 1] = heroCell();
		facts.record(k, turn(), subject, actor, v, tags);
	}

	private static int hpPct( Char c ){
		if (c == null || c.HT <= 0) return -1;
		return Math.round(100f * c.HP / c.HT);
	}

	//who stands on a cell, read from the floor's creatures (the game's own lookup is not used from the recorder)
	private static Char charAt( int cell ){
		if (cell < 0) return null;
		if (Dungeon.hero != null && Dungeon.hero.pos == cell) return Dungeon.hero;
		if (Dungeon.level == null || Dungeon.level.mobs == null) return null;
		for (Mob m : Dungeon.level.mobs.toArray(new Mob[0])) if (m != null && m.pos == cell && m.isAlive()) return m;
		return null;
	}

	static String shown( Item i ){
		try {
			return i == null ? "" : i.name();
		} catch (Throwable t){
			return "";
		}
	}

	static String readable( Class<?> c ){
		if (c == null) return "";
		String n = c.getSimpleName();
		if (n.isEmpty()) n = c.getName().substring(c.getName().lastIndexOf('.') + 1);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < n.length(); i++){
			char ch = n.charAt(i);
			if (i > 0 && Character.isUpperCase(ch) && !Character.isUpperCase(n.charAt(i - 1))) sb.append(' ');
			sb.append(i == 0 ? ch : Character.toLowerCase(ch));
		}
		return sb.toString();
	}

	// ---------------------------------------------------------------------------------------------------------------
	// per floor state, kept in Level.apdTrace so it survives a save and reload

	static final class FloorState {
		final BitSet seen = new BitSet();       //tiles already recorded as seen
		final BitSet walked = new BitSet();
		final Set<Integer> roomsEntered = new HashSet<>();
		final Set<Integer> mobsSeen = new HashSet<>();
		final Set<Integer> trapsSeen = new HashSet<>();
		final Set<Integer> featuresSeen = new HashSet<>();
		final Set<Integer> trapsByHero = new HashSet<>();     //trap cells the hero set off
		final Set<Integer> trapsByOthers = new HashSet<>();   //trap cells something else set off
		final Map<Integer, Integer> roomLoot = new HashMap<>(); //room number -> items picked up while standing in it
		long hungryTurns;
		long turnsBefore;      //turns spent on this floor in earlier visits and sessions
		long starvingTurns, starvingDamage, trapsTriggered;
		boolean primed;        //'seen' was filled from the level without being written
		boolean partial;       //the record of this floor began after the hero had already explored part of it (an older save)

		String encode(){
			StringBuilder sb = new StringBuilder("v1");
			sb.append('|').append(b64(walked));
			sb.append('|').append(join(roomsEntered));
			sb.append('|').append(join(mobsSeen));
			sb.append('|').append(join(trapsSeen));
			sb.append('|').append(join(featuresSeen));
			sb.append('|').append(turnsBefore).append(',').append(starvingTurns).append(',').append(starvingDamage).append(',').append(trapsTriggered);
			sb.append('|').append(partial ? 1 : 0);
			sb.append('|').append(join(trapsByHero));
			sb.append('|').append(join(trapsByOthers));
			StringBuilder loot = new StringBuilder();
			for (Map.Entry<Integer, Integer> e : roomLoot.entrySet()){ if (loot.length() > 0) loot.append(','); loot.append(e.getKey()).append(':').append(e.getValue()); }
			sb.append('|').append(loot);
			sb.append('|').append(hungryTurns);
			return sb.toString();
		}

		static FloorState decode( String s ){
			FloorState f = new FloorState();
			if (s == null || !s.startsWith("v1|")) return f;
			String[] p = s.split("\\|", -1);
			try {
				if (p.length > 1) f.walked.or(unb64(p[1]));
				if (p.length > 2) split(p[2], f.roomsEntered);
				if (p.length > 3) split(p[3], f.mobsSeen);
				if (p.length > 4) split(p[4], f.trapsSeen);
				if (p.length > 5) split(p[5], f.featuresSeen);
				if (p.length > 6){
					String[] n = p[6].split(",");
					f.turnsBefore = Long.parseLong(n[0]);
					f.starvingTurns = Long.parseLong(n[1]);
					f.starvingDamage = Long.parseLong(n[2]);
					f.trapsTriggered = Long.parseLong(n[3]);
				}
				if (p.length > 7) f.partial = "1".equals(p[7]);
				if (p.length > 8) split(p[8], f.trapsByHero);
				if (p.length > 9) split(p[9], f.trapsByOthers);
				if (p.length > 10 && !p[10].isEmpty()) for (String x : p[10].split(",")){
					int i = x.indexOf(':');
					f.roomLoot.put(Integer.parseInt(x.substring(0, i)), Integer.parseInt(x.substring(i + 1)));
				}
				if (p.length > 11) f.hungryTurns = Long.parseLong(p[11]);
			} catch (RuntimeException bad){
				//a damaged trace only loses what it held
			}
			return f;
		}

		private static String join( Set<Integer> s ){
			StringBuilder sb = new StringBuilder();
			for (Integer i : s){ if (sb.length() > 0) sb.append(','); sb.append(i); }
			return sb.toString();
		}

		private static void split( String s, Set<Integer> out ){
			if (s.isEmpty()) return;
			for (String x : s.split(",")) out.add(Integer.parseInt(x));
		}

		private static String b64( BitSet b ){
			return java.util.Base64.getEncoder().encodeToString(b.toByteArray());
		}

		private static BitSet unb64( String s ){
			if (s.isEmpty()) return new BitSet();
			return BitSet.valueOf(java.util.Base64.getDecoder().decode(s));
		}
	}

	private Level floorLevel;
	private int floorDepth, floorBranch;
	private FloorState floor;
	private long floorEnterTurn;
	private int curRoom = -2;
	//false for a new run: the first floor this tracker sees in a resumed run was loaded from a save
	private boolean resumed;
	private boolean firstFloor = true;

	void setResumed( boolean r ){
		resumed = r;
		//bags already held count toward the order, so the next bag is numbered after them (spec item 39)
		if (r && Dungeon.hero != null){
			for (Item i : Dungeon.hero.belongings){
				if (i instanceof com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag && bagsCounted.add(i)) bags++;
			}
		}
	}

	private FloorState floor(){
		Level l = Dungeon.level;
		if (l == null) return null;
		if (l != floorLevel || floor == null){
			floorLevel = l;
			floorDepth = Dungeon.depth;
			floorBranch = Dungeon.branch;
			boolean hadTrace = l.apdTrace != null;
			floor = FloorState.decode(l.apdTrace);
			floorEnterTurn = turn();
			curRoom = -2;
			prime(floor, l, hadTrace);
			firstFloor = false;
		}
		return floor;
	}

	//what was already seen before this record began is not new and is not written as seen now
	private void prime( FloorState f, Level l, boolean hadTrace ){
		if (f.primed) return;
		f.primed = true;
		if (hadTrace || (resumed && firstFloor)){
			for (int c = 0; c < l.length(); c++) if (l.visited[c] || l.mapped[c]) f.seen.set(c);
			if (!hadTrace){
				f.partial = f.seen.cardinality() > 0;
				//a reload never moves the hero: their own cell is the one walked cell we do know
				if (Dungeon.hero != null && Dungeon.hero.pos >= 0) f.walked.set(Dungeon.hero.pos);
			}
			return;
		}
		//a floor entered by stairs: cells already visited but not in view were seen in a visit this record does not have
		int old = 0;
		for (int c = 0; c < l.length(); c++){
			boolean inView = l.heroFOV != null && c < l.heroFOV.length && l.heroFOV[c];
			if ((l.visited[c] && !inView) || (l.mapped[c] && !l.visited[c] && !inView)){ f.seen.set(c); old++; }
		}
		if (old > 0) f.partial = true;
	}

	//the floor's state is written back into its save before every save and when it is left
	void store(){
		if (floorLevel != null && floor != null){
			FloorState f = floor;
			long saveTurns = f.turnsBefore;
			f.turnsBefore = saveTurns + Math.max(0, turn() - floorEnterTurn);
			floorLevel.apdTrace = f.encode();
			f.turnsBefore = saveTurns;
		}
	}

	void onFloorEntered(){
		FloorState f = floor();
		if (f == null) return;
		recordSettings(false);
	}

	// ---------------------------------------------------------------------------------------------------------------
	// the hero's turn

	private int lastFightEnemies;
	private long fightStart = -1;
	private final LinkedHashMap<Integer, String> fightWho = new LinkedHashMap<>();
	private long lastRetreatTurn = -100;
	private String lastRetreatFrom = "";
	private boolean kiteRecorded = true;

	void onHeroTurn(){
		FloorState f = floor();
		Hero h = Dungeon.hero;
		if (f == null || h == null) return;
		Level l = Dungeon.level;
		scanTiles(f, l);
		scanTraps(f, l);
		scanMobs(f, l, h);
		Hunger hunger = h.buff(Hunger.class);
		if (hunger != null && hunger.isStarving()) f.starvingTurns++;
		else if (hunger != null && hunger.isHungry()) f.hungryTurns++;
		pollEnergy();
		recordSettings(true);
		restTick(h);
		bossTick(h, l);
	}

	private String revealCause = "";
	private long revealCauseTurn = -1;

	void noteRevealCause( String cause ){
		revealCause = cause == null ? "" : cause;
		revealCauseTurn = turn();
	}

	private static final int[] FEATURES = { Terrain.ENTRANCE, Terrain.EXIT, Terrain.LOCKED_DOOR, Terrain.CRYSTAL_DOOR, Terrain.LOCKED_EXIT,
			Terrain.UNLOCKED_EXIT, Terrain.WELL, Terrain.EMPTY_WELL, Terrain.ALCHEMY, Terrain.PEDESTAL, Terrain.STATUE, Terrain.STATUE_SP,
			Terrain.ENTRANCE_SP, Terrain.BOOKSHELF, Terrain.BARRICADE, Terrain.EMPTY_DECO };

	private static boolean feature( int t ){
		for (int x : FEATURES) if (x == t) return true;
		return false;
	}

	private void scanTiles( FloorState f, Level l ){
		int w = l.width();
		boolean recentCause = revealCauseTurn >= 0 && turn() - revealCauseTurn <= 1;
		for (int c = 0; c < l.length(); c++){
			if (f.seen.get(c)) continue;
			boolean v = l.visited[c], m = l.mapped[c];
			if (!v && !m) continue;
			f.seen.set(c);
			String how;
			if (v && l.heroFOV != null && c < l.heroFOV.length && l.heroFOV[c]) how = "sight";
			else if (recentCause) how = revealCause;
			else if (v) how = "sight";
			else how = "another effect";
			rec(GameFacts.TILE_SEEN, "", "", new long[]{ c, w }, new String[]{ how });
			int t = l.map[c];
			if (feature(t) && f.featuresSeen.add(c)){
				rec(GameFacts.FEATURE_SEEN, tileName(l, t), "", new long[]{ c, w }, null);
			}
		}
	}

	private static String tileName( Level l, int t ){
		try {
			return l.tileName(t);
		} catch (Throwable e){
			return "Terrain " + t;
		}
	}

	private void scanTraps( FloorState f, Level l ){
		if (l.traps == null || l.heroFOV == null) return;
		for (Trap t : l.traps.valueList()){
			if (t == null || !t.visible || t.pos < 0 || t.pos >= l.heroFOV.length || !(l.heroFOV[t.pos] || l.mapped[t.pos])) continue;
			if (!f.trapsSeen.add(t.pos)) continue;
			String name;
			try { name = t.name(); } catch (Throwable e){ name = readable(t.getClass()); }
			rec(GameFacts.TRAP_SEEN, name, "", new long[]{ t.pos, l.width() }, null);
		}
	}

	private static String mobKind( Mob m ){
		switch (PlayTracker.actorKind(m)){
			case 'F': return "NPC";
			case 'A': return "ally";
			case 'D': return "neutral";
			case 'B': return "boss";
			default: return "enemy";
		}
	}

	private void scanMobs( FloorState f, Level l, Hero h ){
		if (l.mobs == null) return;
		for (Mob m : l.mobs.toArray(new Mob[0])){
			if (m == null || !m.isAlive() || !CombatTracker.visible(m) || m.invisible > 0) continue;
			if (!f.mobsSeen.add(m.apdPeekId())) continue;
			rec(GameFacts.ENEMY_SEEN, CombatTracker.nameOf(m), "", new long[]{ l.distance(h.pos, m.pos) }, new String[]{ mobKind(m) });
		}
		//fights: a stretch of hero turns with a hostile creature in view
		int now = 0;
		for (Mob m : h.getVisibleEnemies()){
			if (m == null || !m.isAlive()) continue;
			now++;
			fightWho.put(m.apdPeekId(), CombatTracker.nameOf(m));
		}
		if (lastFightEnemies == 0 && now > 0){
			fightStart = turn();
			rec(GameFacts.FIGHT, "", "", new long[]{ hpPct(h), fightWho.size(), 0 }, new String[]{ "start", who(), "" });
		} else if (lastFightEnemies > 0 && now == 0 && fightStart >= 0){
			endFight(allDead(l) ? "killed" : "lost sight");
		}
		lastFightEnemies = now;
	}

	private boolean allDead( Level l ){
		for (Integer id : fightWho.keySet()){
			for (Mob m : l.mobs){
				if (m != null && m.apdPeekId() == id && m.isAlive()) return false;
			}
		}
		return true;
	}

	private String who(){
		StringBuilder sb = new StringBuilder();
		for (String n : fightWho.values()){ if (sb.length() > 0) sb.append(';'); sb.append(n); }
		return sb.toString();
	}

	void endFight( String how ){
		if (fightStart < 0) return;
		rec(GameFacts.FIGHT, "", "", new long[]{ hpPct(Dungeon.hero), fightWho.size(), Math.max(0, turn() - fightStart) }, new String[]{ "end", who(), how });
		fightStart = -1;
		fightWho.clear();
		lastFightEnemies = 0;
	}

	// ---------------------------------------------------------------------------------------------------------------
	// movement

	private int lastPos = -1;
	private Level lastPosLevel;

	void onHeroMoved( int to ){
		FloorState f = floor();
		Hero h = Dungeon.hero;
		if (f == null || h == null) return;
		Level l = Dungeon.level;
		int from = lastPosLevel == l ? lastPos : -1;
		lastPos = to;
		lastPosLevel = l;
		if (to >= 0 && !f.walked.get(to)){
			f.walked.set(to);
			rec(GameFacts.TILE_WALKED, "", "", new long[]{ to, l.width() }, null);
		}
		rooms(f, l, to);
		if (from >= 0 && from != to) retreat(h, l, from, to);
	}

	private void retreat( Hero h, Level l, int from, int to ){
		Mob near = null;
		int best = Integer.MAX_VALUE;
		for (Mob m : h.getVisibleEnemies()){
			if (m == null || !m.isAlive()) continue;
			int d = l.distance(from, m.pos);
			if (d < best){ best = d; near = m; }
		}
		if (near == null) return;
		int after = l.distance(to, near.pos);
		if (after <= best) return;
		int hpBefore = hpPct(h);
		rec(GameFacts.RETREAT, "", CombatTracker.nameOf(near), new long[]{ hpBefore, best, after }, null);
		lastRetreatTurn = turn();
		lastRetreatFrom = CombatTracker.nameOf(near);
		kiteRecorded = false;
	}

	//the hero attacked: right after stepping away is kiting
	void onHeroAttack( Char target ){
		if (kiteRecorded || target == null) return;
		long since = turn() - lastRetreatTurn;
		if (since > 2) return;
		kiteRecorded = true;
		rec(GameFacts.KITE, "", CombatTracker.nameOf(target), new long[]{ since }, null);
	}

	private void rooms( FloorState f, Level l, int cell ){
		if (!(l instanceof RegularLevel)) return;
		List<Room> rs = ((RegularLevel) l).rooms();
		if (rs == null) return;
		Point p = l.cellToPoint(cell);
		int now = -1;
		for (int i = 0; i < rs.size(); i++){
			Room r = rs.get(i);
			if (r != null && r.inside(p)){ now = i; break; }
		}
		if (now == curRoom) return;
		if (curRoom >= 0 && curRoom < rs.size()){
			rec(GameFacts.ROOM_VISIT, readable(rs.get(curRoom).getClass()), "", new long[]{ curRoom, 0 }, new String[]{ "left" });
		}
		curRoom = now;
		if (now >= 0){
			boolean first = f.roomsEntered.add(now);
			rec(GameFacts.ROOM_VISIT, readable(rs.get(now).getClass()), "", new long[]{ now, first ? 1 : 0 }, new String[]{ "entered" });
		}
	}

	void onDoorOpened( int cell ){
		rec(GameFacts.DOOR_OPEN, "", "", new long[]{ cell, width() }, null);
	}

	// ---------------------------------------------------------------------------------------------------------------
	// leaving a floor

	//the hero is about to leave this floor (or the run ended on it): write what it looked like
	void onFloorLeft( boolean runEnded, String how ){
		FloorState f = floor;
		Level l = floorLevel;
		if (f == null || l == null) return;
		boolean moved = l != Dungeon.level;
		if (moved) heroCellOverride = lastPosLevel == l ? lastPos : -1;
		try {
			floorLeft(f, l, runEnded, how, moved);
		} finally {
			heroCellOverride = Integer.MIN_VALUE;
		}
	}

	private void floorLeft( FloorState f, Level l, boolean runEnded, String how, boolean moved ){
		if (!moved) scanTiles(f, l);
		int w = l.width();
		//reachable: walkable cells connected to the entrance on the floor as it really is
		BitSet reach = reachable(l);
		int reachN = reach.cardinality(), seenN = 0, walkedN = 0;
		for (int c = reach.nextSetBit(0); c >= 0; c = reach.nextSetBit(c + 1)){
			if (l.visited[c] || l.mapped[c]) seenN++;
			if (f.walked.get(c)) walkedN++;
		}
		int roomsTotal = 0, entered = 0;
		if (l instanceof RegularLevel && ((RegularLevel) l).rooms() != null){
			List<Room> rs = ((RegularLevel) l).rooms();
			for (int i = 0; i < rs.size(); i++){
				Room r = rs.get(i);
				if (r == null) continue;
				roomsTotal++;
				int cells = 0, seen = 0;
				for (int y = r.top + 1; y < r.bottom; y++) for (int x = r.left + 1; x < r.right; x++){
					int c = x + y * w;
					if (c < 0 || c >= l.length()) continue;
					cells++;
					if (l.visited[c] || l.mapped[c]) seen++;
				}
				boolean in = f.roomsEntered.contains(i);
				if (in) entered++;
				String state = in ? "entered" : seen > 0 ? "seen from outside" : "never seen";
				rec(GameFacts.ROOM_STATE, readable(r.getClass()), "", new long[]{ i, cells == 0 ? -1 : Math.round(100f * seen / cells) }, new String[]{ state });
			}
		}
		//secrets still hidden
		for (int c = 0; c < l.length(); c++){
			int t = l.map[c];
			if (t == Terrain.SECRET_DOOR) rec(GameFacts.SECRET_MISSED, "Secret door", "", new long[]{ c, w }, null);
			else if (t == Terrain.SECRET_TRAP) rec(GameFacts.SECRET_MISSED, "Secret trap", "", new long[]{ c, w }, null);
		}
		int itemsLeft = itemsLeftBehind(f, l);
		rec(GameFacts.FLOOR_HUNGER, "", "", new long[]{ f.hungryTurns, f.starvingTurns, f.starvingDamage }, null);
		trapOutcomes(f, l);
		specialRooms(f, l);
		long turns = f.turnsBefore + Math.max(0, turn() - floorEnterTurn);
		rec(GameFacts.FLOOR_EXPLORED, "", "", new long[]{
				reachN == 0 ? -1 : 10000L * seenN / reachN,
				reachN == 0 ? -1 : 10000L * walkedN / reachN,
				roomsTotal == 0 ? -1 : entered, roomsTotal == 0 ? -1 : roomsTotal, roomsTotal == 0 ? -1 : roomsTotal - entered,
				itemsLeft, turns, f.starvingTurns, f.starvingDamage, f.trapsSeen.size(), f.trapsTriggered },
				new String[]{ (runEnded ? "run ended" : "left") + (f.partial ? " (record began partway through the floor)" : "") });
		boolean enemiesNear = fightStart >= 0;
		if (fightStart >= 0) endFight(runEnded ? "run ended" : "left the floor");
		if (!runEnded && how != null && !how.isEmpty()){
			rec(GameFacts.FEATURE_USE, "Level change", "", new long[]{ heroCell(), w }, new String[]{ how });
			if (enemiesNear) rec(GameFacts.ESCAPE, "Level change", "", new long[]{ hpPct(Dungeon.hero) }, new String[0]);
		}
		store();
		floor = null;
		floorLevel = null;
		lastPosLevel = null;
	}

	//every trap the hero saw or set off on this floor, and what became of it (spec item 48: avoided = seen and never set off by you)
	private void trapOutcomes( FloorState f, Level l ){
		Set<Integer> cells = new java.util.TreeSet<>(f.trapsSeen);
		cells.addAll(f.trapsByHero);
		for (Integer c : cells){
			Trap t = l.traps == null ? null : l.traps.get(c);
			String name;
			try { name = t == null ? "Trap" : t.name(); } catch (Throwable e){ name = t == null ? "Trap" : readable(t.getClass()); }
			boolean seen = f.trapsSeen.contains(c);
			String outcome;
			if (f.trapsByHero.contains(c)) outcome = seen ? "seen, then set off by you" : "set off by you before it was seen";
			else if (f.trapsByOthers.contains(c)) outcome = "seen, set off by something else, never by you";
			else if (t == null || !t.active) outcome = "seen, gone without you setting it off";
			else outcome = "seen and avoided";
			rec(GameFacts.TRAP_OUTCOME, name, "", new long[]{ c, l.width() }, new String[]{ outcome });
		}
	}

	//special rooms (vaults, puzzle and challenge rooms): what was taken from them and what was left
	private void specialRooms( FloorState f, Level l ){
		if (!(l instanceof RegularLevel) || ((RegularLevel) l).rooms() == null) return;
		List<Room> rs = ((RegularLevel) l).rooms();
		int w = l.width();
		for (int i = 0; i < rs.size(); i++){
			Room r = rs.get(i);
			if (!(r instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SpecialRoom)) continue;
			int left = 0, cells = 0, seen = 0;
			for (int y = r.top + 1; y < r.bottom; y++) for (int x = r.left + 1; x < r.right; x++){
				int c = x + y * w;
				if (c < 0 || c >= l.length()) continue;
				cells++;
				if (l.visited[c] || l.mapped[c]) seen++;
				Heap h = l.heaps == null ? null : l.heaps.get(c);
				if (h != null && !h.isEmpty() && (l.visited[c] || l.mapped[c])) left += h.type == Heap.Type.HEAP || h.type == Heap.Type.FOR_SALE ? h.items.size() : 1;
			}
			Integer taken = f.roomLoot.get(i);
			int got = taken == null ? 0 : taken;
			String state;
			if (!f.roomsEntered.contains(i)) state = seen > 0 ? "seen, never entered" : "never seen";
			else if (got > 0 && left == 0) state = "solved: everything you saw in it taken";
			else if (got > 0) state = "entered, some loot taken, some left";
			else if (left > 0) state = "entered, loot left";
			else state = "entered, nothing in it";
			rec(GameFacts.SPECIAL_ROOM, readable(r.getClass()), "", new long[]{ i, got, left }, new String[]{ state });
		}
	}

	private static BitSet reachable( Level l ){
		BitSet out = new BitSet();
		int start = -1;
		try { start = l.entrance(); } catch (Throwable ignored){}
		if (start < 0 || start >= l.length()) start = Dungeon.hero == null ? -1 : Dungeon.hero.pos;
		if (start < 0) return out;
		int w = l.width();
		ArrayDeque<Integer> q = new ArrayDeque<>();
		q.add(start);
		out.set(start);
		while (!q.isEmpty()){
			int c = q.poll();
			for (int d : com.watabou.utils.PathFinder.NEIGHBOURS8){
				int n = c + d;
				if (n < 0 || n >= l.length() || out.get(n)) continue;
				if (Math.abs((n % w) - (c % w)) > 1) continue;
				int t = l.map[n];
				boolean walk = l.passable[n] || t == Terrain.SECRET_DOOR || t == Terrain.LOCKED_DOOR || t == Terrain.CRYSTAL_DOOR || t == Terrain.DOOR;
				if (!walk) continue;
				out.set(n);
				q.add(n);
			}
		}
		return out;
	}

	private int itemsLeftBehind( FloorState f, Level l ){
		if (l.heaps == null) return 0;
		int n = 0;
		int w = l.width();
		for (Heap heap : l.heaps.valueList()){
			if (heap == null || heap.isEmpty() || heap.pos < 0 || heap.pos >= l.length() || !l.visited[heap.pos]) continue;
			int dist = -1;
			for (int c = f.walked.nextSetBit(0); c >= 0; c = f.walked.nextSetBit(c + 1)){
				int d = l.distance(c, heap.pos);
				if (dist < 0 || d < dist) dist = d;
				if (dist == 0) break;
			}
			String lying = heap.type == null ? "" : heap.type.name().toLowerCase(java.util.Locale.ENGLISH).replace('_', ' ');
			if (heap.type == Heap.Type.HEAP || heap.type == Heap.Type.FOR_SALE){
				for (Item i : heap.items){
					n++;
					rec(GameFacts.ITEM_LEFT_BEHIND, shown(i), "", new long[]{ i.quantity(), heap.pos, dist }, new String[]{ heap.type == Heap.Type.FOR_SALE ? "for sale" : "on the floor" });
				}
			} else {
				//a closed container: the player never saw what was inside
				n++;
				String title;
				try { title = heap.title(); } catch (Throwable e){ title = lying; }
				rec(GameFacts.ITEM_LEFT_BEHIND, title, "", new long[]{ 1, heap.pos, dist }, new String[]{ lying });
			}
		}
		return n;
	}

	// ---------------------------------------------------------------------------------------------------------------
	// searching and secrets

	private int searchDepth;
	private boolean searchIntentional;

	void onSearchBegin( boolean intentional ){ searchDepth++; searchIntentional = intentional; }
	void onSearchEnd(){ if (searchDepth > 0) searchDepth--; }

	void onSecretRevealed( int terrainBefore, int cell ){
		String what = terrainBefore == Terrain.SECRET_DOOR ? "Secret door" : terrainBefore == Terrain.SECRET_TRAP ? "Secret trap" : "";
		if (what.isEmpty()) return;
		String how = searchDepth > 0 ? (searchIntentional ? "search" : "passive")
				: revealCauseTurn >= 0 && turn() - revealCauseTurn <= 1 && !revealCause.isEmpty() ? revealCause : "another effect";
		rec(GameFacts.SECRET_FOUND, what, "", new long[]{ cell, width() }, new String[]{ how });
	}

	private String searchMode = "";
	private long searchModeTurn = -1;

	void noteSearchMode( String mode ){
		searchMode = mode == null ? "" : mode;
		searchModeTurn = turn();
	}

	void onSearchDetail( boolean intentional, int cell, int turns, int covered, int doors, int traps ){
		//the search after every step finds nothing almost always: only its finds are written (spec item 14)
		if (!intentional && doors + traps == 0) return;
		String mode = !intentional ? "passive" : searchModeTurn == turn() && !searchMode.isEmpty() ? searchMode : "search";
		searchModeTurn = -1;
		//spec item 45: a search made while resting is the rest span's "searched", and its turns are the search's, never also the rest's
		if (resting && intentional) restSearched = true;
		String what = doors > 0 && traps > 0 ? "secret door and trap" : doors > 0 ? (doors > 1 ? "secret doors" : "secret door")
				: traps > 0 ? (traps > 1 ? "traps" : "trap") : "nothing";
		rec(GameFacts.SEARCH_DETAIL, "", "", new long[]{ cell, width(), turns, covered, doors + traps },
				new String[]{ mode, what });
	}

	void onExamine( int cell, String what ){
		rec(GameFacts.EXAMINE, what == null ? "" : what, "", new long[]{ cell, width() }, null);
	}

	// ---------------------------------------------------------------------------------------------------------------
	// choices, combat extras

	void onChoice( String window, String chosen, List<String> options ){
		StringBuilder sb = new StringBuilder();
		if (options != null) for (String o : options){ if (sb.length() > 0) sb.append(';'); sb.append(o); }
		rec(GameFacts.CHOICE, window, "", null, new String[]{ chosen == null ? "" : chosen, sb.toString() });
	}

	//pick-one rows (spec: Chris, Nov 29); the shared row builder adds floor, branch and hero at the end, rec adds them again from now
	void onPickOne( String giver, List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> opts, int taken,
	                com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option other ){
		List<FactEvents.Observation> rows = com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.made(giver, opts, taken,
				com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.LIVE,
				taken < 0 && other != null ? "took something else: " + other.describe() : taken < 0 ? "left with none of them" : "", 0, 0, 0, 0);
		for (FactEvents.Observation o : rows){
			//live: leaving without one of them is passing every option, not "never picked" (that is for a rebuilt offer with no pick found)
			if (taken < 0) o.tags[2] = com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.PASSED;
			recPick(o);
		}
	}

	void onPickOneBackedOut( String giver, List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> opts, int viewed ){
		recPick(com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.backedOut(giver, opts, viewed,
				com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.LIVE, 0, 0, 0, 0));
	}

	private void recPick( FactEvents.Observation o ){
		long[] v = new long[o.values.length - 3];
		System.arraycopy(o.values, 0, v, 0, v.length);
		rec(GameFacts.PICK_ONE, o.subject, "", v, o.tags);
	}

	void onWandZap( Item wand, int cell, Char target, boolean cursed, int chargesLeftKnown ){
		String result = cursed ? "cursed" : target != null ? "creature hit" : "nothing";
		rec(GameFacts.ZAP, shown(wand), target == null ? "" : CombatTracker.nameOf(target), new long[]{ cell, width(), chargesLeftKnown }, new String[]{ result });
	}

	void onWeaponAbility( Item weapon, Char target, float charges ){
		rec(GameFacts.WEAPON_ABILITY, shown(weapon), target == null ? "" : CombatTracker.nameOf(target),
				new long[]{ target == null ? -1 : target.pos, width(), Math.round(charges * 100) }, null);
	}

	void onAbilityTarget( Object ability, int cell ){
		Char at = charAt(cell);
		rec(GameFacts.ABILITY_TARGET, ability == null ? "" : readable(ability.getClass()), at == null || at == Dungeon.hero ? "" : CombatTracker.nameOf(at),
				new long[]{ cell, width() }, null);
	}

	void onSurprise( Mob target, Char attacker, int damage ){
		if (attacker != Dungeon.hero || target == null) return;
		Hero h = Dungeon.hero;
		Level l = Dungeon.level;
		String setup;
		if (h.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Preparation.class) != null) setup = "preparation";
		else if (h.invisible > 0) setup = "invisible";
		else if (target.state == target.SLEEPING) setup = "asleep";
		else if (l != null && (l.map[h.pos] == Terrain.OPEN_DOOR || l.map[h.pos] == Terrain.DOOR || l.map[target.pos] == Terrain.OPEN_DOOR)) setup = "through a door";
		else setup = "not noticed";
		rec(GameFacts.SURPRISE, CombatTracker.nameOf(target), "", new long[]{ damage }, new String[]{ setup });
	}

	private static final String[] BEHAVIOURS = { "Charm", "Terror", "Dread", "MagicalSleep", "Sleep", "Corruption", "Amok", "Paralysis", "Vertigo" };

	void onBuff( Buff buff, Char target, boolean began ){
		if (buff == null || target == null) return;
		if (began && target != Dungeon.hero && target instanceof Mob && CombatTracker.visible(target)){
			String n = buff.getClass().getSimpleName();
			for (String b : BEHAVIOURS){
				if (b.equals(n)){
					float turns = -1;
					if (buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.buffs.FlavourBuff){
						try { turns = ((com.shatteredpixel.shatteredpixeldungeon.actors.buffs.FlavourBuff) buff).cooldown(); } catch (Throwable ignored){}
					}
					rec(GameFacts.BEHAVIOUR, readable(buff.getClass()), CombatTracker.nameOf(target), new long[]{ Math.round(turns) }, null);
				}
			}
		}
		if (target == Dungeon.hero && !(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Healing)) heroStatus(buff, began);
		if (target == Dungeon.hero && buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Healing){
			if (began){
				healStartPct = hpPct(target);
				healTotal = 0;
				healSource = lastItemUsedTurn == turn() ? lastItemUsed : "unknown";
				rec(GameFacts.HEAL_EFFECT, healSource, "", new long[]{ 0, healStartPct, -1 }, new String[]{ "start" });
				healOpen = true;
			} else if (healOpen){
				rec(GameFacts.HEAL_EFFECT, healSource, "", new long[]{ healTotal, healStartPct, hpPct(target) }, new String[]{ "end" });
				healOpen = false;
			}
		}
	}

	//spec item 50: each status effect on the hero, with what most likely caused it and the damage it did
	private static final class Status {
		long start; String source = "unknown"; String kind = "unknown"; long damage; String name = "";
	}
	private final Map<Buff, Status> statuses = new java.util.IdentityHashMap<>();
	private String lastAttackerOnHero = "";
	private long lastAttackerTurn = -1;

	void noteAttackRolled( Char attacker, Char defender, boolean hit ){
		if (defender == Dungeon.hero && attacker != null && hit){
			lastAttackerOnHero = CombatTracker.nameOf(attacker);
			lastAttackerTurn = turn();
		}
		if (attacker == Dungeon.hero && defender != null && pendingThrowName != null && pendingThrowTurn == turn() && !pendingThrowResolved){
			pendingThrowResolved = true;
			rec(GameFacts.THROW_OUTCOME, pendingThrowName, CombatTracker.nameOf(defender), new long[]{ 0 }, new String[]{ hit ? "hit" : "missed" });
		}
	}

	private static String buffName( Buff b ){
		try {
			String n = b.name();
			if (n != null && !n.isEmpty() && !n.equals(com.shatteredpixel.shatteredpixeldungeon.messages.Messages.NO_TEXT_FOUND)) return n;
		} catch (Throwable ignored){}
		return readable(b.getClass());
	}

	private void heroStatus( Buff buff, boolean began ){
		if (buff.icon() == com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator.NONE) return;
		if (began){
			Status st = new Status();
			st.start = turn();
			st.name = buffName(buff);
			long t = turn();
			if (lastAttackerTurn == t && !lastAttackerOnHero.isEmpty()){ st.source = lastAttackerOnHero; st.kind = "enemy attack"; }
			else if (lastTrapTurn == t){ st.source = lastTrapName; st.kind = "trap"; }
			else if (lastItemUsedTurn == t && !lastItemUsed.isEmpty()){ st.source = lastItemUsed; st.kind = "item used"; }
			else {
				String blob = blobAtHero();
				if (!blob.isEmpty()){ st.source = blob; st.kind = "gas or terrain"; }
			}
			statuses.put(buff, st);
			rec(GameFacts.HERO_STATUS, st.name, st.source, new long[]{ 0, 0 }, new String[]{ "start", st.kind });
		} else {
			Status st = statuses.remove(buff);
			if (st == null){
				//it began before this record (a reload): its start, source and earlier damage are not known
				rec(GameFacts.HERO_STATUS, buffName(buff), "unknown", new long[]{ -1, -1 }, new String[]{ "end", "began before this session" });
			} else {
				rec(GameFacts.HERO_STATUS, st.name, st.source, new long[]{ Math.max(0, turn() - st.start), st.damage }, new String[]{ "end", st.kind });
			}
		}
	}

	private static String blobAtHero(){
		Hero h = Dungeon.hero;
		Level l = Dungeon.level;
		if (h == null || l == null || l.blobs == null) return "";
		for (com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob b : l.blobs.values()){
			if (b != null && b.volume > 0 && b.cur != null && h.pos >= 0 && h.pos < b.cur.length && b.cur[h.pos] > 0) return readable(b.getClass());
		}
		return "";
	}

	private boolean healOpen;
	private int healStartPct;
	private long healTotal;
	private String healSource = "";

	void onHealingTick( Char target, int amount ){
		if (target == Dungeon.hero && healOpen && amount > 0) healTotal += amount;
	}

	//every damage event: allies, starvation
	void onDamage( Char target, Object src, int amount, boolean killed ){
		if (src instanceof Char && src != Dungeon.hero && ((Char) src).alignment == Char.Alignment.ALLY && amount > 0){
			rec(GameFacts.ALLY_ACTION, CombatTracker.nameOf((Char) src), target == null ? "" : CombatTracker.nameOf(target), new long[]{ amount },
					new String[]{ killed ? "killed" : "dealt damage" });
		}
		if (target != null && target != Dungeon.hero && target.alignment == Char.Alignment.ALLY && CombatTracker.visible(target)){
			rec(GameFacts.ALLY_ACTION, CombatTracker.nameOf(target), src instanceof Char ? CombatTracker.nameOf((Char) src) : "", new long[]{ amount },
					new String[]{ killed ? "died" : "was hurt" });
		}
		if (target == Dungeon.hero && src instanceof Hunger){
			FloorState f = floor();
			if (f != null) f.starvingDamage += amount;
		}
		if (target == Dungeon.hero && src instanceof Buff){
			Status st = statuses.get(src);
			if (st != null) st.damage += amount;
		}
		if (target instanceof Mob && amount > 0 && (src instanceof com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob || src instanceof Trap)
				&& luredBy((Mob) target) && CombatTracker.visible(target)){
			String what = src instanceof Trap ? safeTrapName((Trap) src) : readable(src.getClass());
			rec(GameFacts.LURE, what, CombatTracker.nameOf(target), new long[]{ amount }, new String[]{ killed ? "killed by a hazard while chasing you" : "hurt by a hazard while chasing you" });
		}
	}

	// ---------------------------------------------------------------------------------------------------------------
	// items

	private String lastItemUsed = "";
	private long lastItemUsedTurn = -1;

	private static final String[] ESCAPES = { "ScrollOfTeleportation", "PotionOfInvisibility", "PotionOfLevitation", "StoneOfBlink",
			"ScrollOfPassage", "BeaconOfReturning", "StoneOfDeepSleep", "StoneOfFear", "ScrollOfTerror", "ScrollOfMirrorImage" };

	void onItemAction( Item item, String action ){
		if (item == null) return;
		String name = shown(item);
		lastItemUsed = name;
		lastItemUsedTurn = turn();
		boolean known = item.isIdentified() || !(item instanceof com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion
				|| item instanceof com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll
				|| item instanceof com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring
				|| item instanceof com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand) || anyKnown(item);
		rec(GameFacts.USE_KNOWN, name, "", new long[]{ known ? 1 : 0 }, new String[]{ action == null ? "" : action });
		if (bossOpen) bossItems++;
		if (known && action != null && !action.equals("DROP")){
			String cls = item.getClass().getSimpleName();
			for (String e : ESCAPES){
				if (e.equals(cls)){ rec(GameFacts.ESCAPE, name, "", new long[]{ hpPct(Dungeon.hero) }, null); break; }
			}
		}
		if (action != null && action.equals("THROW")) pendingThrow = item;
	}

	private static boolean anyKnown( Item item ){
		try {
			if (item instanceof com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion) return ((com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion) item).isKnown();
			if (item instanceof com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll) return ((com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll) item).isKnown();
			if (item instanceof com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring) return ((com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring) item).isKnown();
		} catch (Throwable ignored){}
		return false;
	}

	private Item pendingThrow;

	private String pendingThrowName;
	private long pendingThrowTurn = -1;
	private boolean pendingThrowResolved;
	//throws not yet picked back up: shown name, landing cell and turn, on this floor
	private final List<Object[]> unrecovered = new ArrayList<>();

	void onThrow( Item item, int cell ){
		pendingThrowName = shown(item);
		pendingThrowTurn = turn();
		pendingThrowResolved = false;
		unrecovered.add(new Object[]{ pendingThrowName, cell, turn(), Dungeon.level });
		if (unrecovered.size() > 64) unrecovered.remove(0);
		Char at = charAt(cell);
		rec(GameFacts.THROW, shown(item), at == null || at == Dungeon.hero ? "" : CombatTracker.nameOf(at), new long[]{ cell, width() }, null);
		pendingThrow = null;
	}

	private static final String[][] QUEST_ITEMS = {
			{ "CorpseDust", "Wandmaker" }, { "Embers", "Wandmaker" }, { "Seed", "Wandmaker" },
			{ "DarkGold", "Blacksmith" }, { "Pickaxe", "Blacksmith" }, { "DwarfToken", "Ambitious imp" } };

	//an item reached the hero's hands (ItemTracker, after the acquisition is written) at this cell
	void onPickedUp( Item item, int cell ){
		if (item == null) return;
		String name = shown(item);
		Level l = Dungeon.level;
		//a thrown item picked back up: same shown name, picked up where it landed
		for (int i = 0; i < unrecovered.size(); i++){
			Object[] t = unrecovered.get(i);
			if (t[3] == l && ((Integer) t[1]) == cell && name.equals(t[0])){
				unrecovered.remove(i);
				rec(GameFacts.THROW_OUTCOME, name, "", new long[]{ Math.max(0, turn() - (Long) t[2]) }, new String[]{ "picked back up" });
				break;
			}
		}
		if (l != null && cell >= 0 && cell < l.length() && l.map[cell] == Terrain.PEDESTAL){
			rec(GameFacts.FEATURE_USE, "Pedestal", "", new long[]{ cell, l.width() }, new String[]{ "took " + name });
		}
		FloorState f = floor();
		if (f != null && curRoom >= 0){
			Integer n = f.roomLoot.get(curRoom);
			f.roomLoot.put(curRoom, n == null ? 1 : n + 1);
		}
		String cls = item.getClass().getSimpleName();
		for (String[] q : QUEST_ITEMS){
			if (!q[0].equals(cls)) continue;
			if (q[0].equals("Seed") && !(item.getClass().getName().contains("Rotberry"))) continue;
			if (!openQuests.contains(q[1])) continue;
			rec(GameFacts.QUEST_STEP, q[1], name, new long[]{ item.quantity() }, new String[]{ "progress: got a quest item" });
		}
	}

	// quests (spec item 51). The game has no refusal: a quest is offered and accepted in the same moment.
	private final Set<String> openQuests = new java.util.LinkedHashSet<>();

	void onQuest( String npc, String step ){
		if (npc == null) return;
		if ("given".equals(step)){
			openQuests.add(npc);
			rec(GameFacts.QUEST_STEP, npc, "", new long[]{ 0 }, new String[]{ "offered and accepted" });
		} else if ("ready".equals(step)){
			rec(GameFacts.QUEST_STEP, npc, "", new long[]{ 0 }, new String[]{ "progress: objective done, reward waiting" });
		} else if ("done".equals(step)){
			openQuests.remove(npc);
			rec(GameFacts.QUEST_STEP, npc, "", new long[]{ 0 }, new String[]{ "completed" });
		}
	}

	//a resumed run: the quests already given and not done, from the log (no step is written again)
	void restoreQuest( String npc, String step ){
		if ("given".equals(step)) openQuests.add(npc);
		else if ("done".equals(step)) openQuests.remove(npc);
	}

	void questsAtRunEnd( String why ){
		for (String q : openQuests) rec(GameFacts.QUEST_STEP, q, "", new long[]{ 0 }, new String[]{ "abandoned: " + why });
		openQuests.clear();
	}

	//spec item 40: why an item was equipped or taken off
	void onEquipChange( String item, int slot, boolean on, String reason ){
		rec(GameFacts.EQUIP_REASON, item == null ? "" : item, "", new long[]{ slot }, new String[]{ on ? "equipped" : "taken off", reason == null || reason.isEmpty() ? "unknown" : reason });
	}

	String causeNow(){
		long t = turn();
		if (identifyHowTurn == t && !identifyHow.isEmpty()) return identifyHow;
		if (lastItemUsedTurn == t && !lastItemUsed.isEmpty()) return lastItemUsed;
		return "";
	}

	//a Rat King quick search: one search record for all the turns it was paid for (spec item 45)
	void onRatQuickSearch( int door, float turns ){
		rec(GameFacts.SEARCH_DETAIL, "", "", new long[]{ door, width(), Math.round(turns), 0, 1 }, new String[]{ "Rat King quick search", "secret door" });
	}

	void onSeedPlanted( Object seed, int cell ){
		String name = seed instanceof Item ? shown((Item) seed) : seed == null ? "" : readable(seed.getClass());
		String how = lastItemUsedTurn == turn() && name.equals(lastItemUsed) ? "planted or thrown by you" : "another way";
		rec(GameFacts.SEED, name, "", new long[]{ cell, width() }, new String[]{ how });
	}

	void onItemChange( String before, String after, String how ){
		rec(GameFacts.ITEM_CHANGE, before == null ? "" : before, "", null, new String[]{ after == null ? "" : after, how == null ? "" : how });
	}

	private String identifyHow = "";
	private long identifyHowTurn = -1;

	void noteIdentifyHow( String how ){
		identifyHow = how == null ? "" : how;
		identifyHowTurn = turn();
	}

	//the cause of a change to an item right now: a hint the game gave, else the item the hero used this turn, else unknown
	private String howNow( Item item ){
		if (identifyHowTurn == turn() && !identifyHow.isEmpty()) return identifyHow;
		if (lastItemUsedTurn == turn() && !lastItemUsed.isEmpty()) return lastItemUsed.equals(shown(item)) ? "used it" : lastItemUsed;
		return "unknown";
	}

	void onIdentified( Item item ){
		if (item == null || Dungeon.hero == null || !Dungeon.hero.belongings.contains(item)) return;
		rec(GameFacts.IDENTIFY, shown(item), "", null, new String[]{ howNow(item) });
	}

	void onUpgrade( Item item, int levelBefore, boolean knownBefore, String how ){
		if (item == null || Dungeon.hero == null || !Dungeon.hero.belongings.contains(item)) return;
		rec(GameFacts.UPGRADE, shown(item), "", new long[]{ knownBefore ? levelBefore : -1, item.levelKnown ? item.visiblyUpgraded() : -1 },
				new String[]{ how == null || how.isEmpty() ? howNow(item) : how });
	}

	private String lastCurseKey = "";

	void onCurse( Item item, String event, String how ){
		String key = shown(item) + "|" + turn();
		//equipping a cursed item reveals the curse too: that is one event, written by the equip
		if ("curse revealed".equals(event) && key.equals(lastCurseKey)) return;
		if ("equipped cursed".equals(event)) lastCurseKey = key;
		rec(GameFacts.CURSE, shown(item), "", null, new String[]{ event, how == null || how.isEmpty() ? howNow(item) : how });
	}

	void onBagFull( Item item ){
		rec(GameFacts.BAG_FULL, shown(item), "", new long[]{ Dungeon.hero == null ? -1 : Dungeon.hero.pos }, null);
	}

	private int bags;
	private final Set<Object> bagsCounted = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());

	void onBagGained( Item bag, String how ){
		if (bag == null || !bagsCounted.add(bag)) return;
		rec(GameFacts.BAG_GAINED, shown(bag), "", new long[]{ ++bags }, new String[]{ how });
	}

	void onAllyGear( Item item, String slot ){
		rec(GameFacts.ALLY_GEAR, shown(item), "", null, new String[]{ slot });
	}

	private int lastEnergy = Integer.MIN_VALUE;

	void pollEnergy(){
		int now = Dungeon.energy;
		if (lastEnergy == Integer.MIN_VALUE){ lastEnergy = now; return; }
		if (now == lastEnergy) return;
		rec(GameFacts.ENERGY, "", "", new long[]{ now - lastEnergy, now }, null);
		lastEnergy = now;
	}

	// ---------------------------------------------------------------------------------------------------------------
	// survival

	private boolean resting;
	private long restStart;
	private int restHpBefore;
	private boolean restSearched;
	private boolean restedThisTurn;

	void onHeroRested( boolean full ){
		Hero h = Dungeon.hero;
		if (h == null) return;
		if (!resting){
			resting = true;
			restStart = turn();
			restHpBefore = h.HP;
			restSearched = false;
		}
		restedThisTurn = true;
	}

	private void restTick( Hero h ){
		if (resting && !restedThisTurn && !h.resting) endRest(h, "stopped");
		restedThisTurn = false;
	}

	void onInterrupted(){
		Hero h = Dungeon.hero;
		if (resting && h != null) endRest(h, "interrupted");
	}

	private void endRest( Hero h, String how ){
		resting = false;
		rec(GameFacts.REST_SPAN, "", "", new long[]{ Math.max(1, turn() - restStart), restHpBefore, h.HP, restSearched ? 1 : 0 }, new String[]{ how });
	}

	private String lastKiller = "";

	void onHeroDying( Object cause ){
		lastKiller = cause == null ? "unknown" : cause instanceof Char ? CombatTracker.nameOf((Char) cause)
				: cause instanceof Class ? readable((Class<?>) cause) : readable(cause.getClass());
	}

	void onRevive( String how ){
		Hero h = Dungeon.hero;
		rec(GameFacts.REVIVE, how, "", new long[]{ h == null ? -1 : h.HP }, new String[]{ lastKiller.isEmpty() ? "unknown" : lastKiller });
	}

	private boolean bossOpen;
	private String bossName = "";
	private long bossStart;
	private int bossItems;

	private void bossTick( Hero h, Level l ){
		Mob boss = null;
		if (l.mobs != null) for (Mob m : l.mobs){
			if (m != null && m.isAlive() && Char.hasProp(m, Char.Property.BOSS) && CombatTracker.visible(m)){ boss = m; break; }
		}
		if (!bossOpen && boss != null && l.locked){
			bossOpen = true;
			bossName = CombatTracker.nameOf(boss);
			bossStart = turn();
			bossItems = 0;
			rec(GameFacts.BOSS_FIGHT, bossName, "", new long[]{ hpPct(h), 0, 0 }, new String[]{ "start", "" });
		} else if (bossOpen && !l.locked){
			endBoss("won");
		}
	}

	void endBoss( String result ){
		if (!bossOpen) return;
		bossOpen = false;
		rec(GameFacts.BOSS_FIGHT, bossName, "", new long[]{ hpPct(Dungeon.hero), bossItems, Math.max(0, turn() - bossStart) }, new String[]{ "end", result });
	}

	void onTrapTriggered( Trap trap, Char who ){
		FloorState f = floor();
		if (f == null || trap == null) return;
		if (who == Dungeon.hero){
			f.trapsTriggered++;
			f.trapsByHero.add(trap.pos);
			lastTrapTurn = turn();
			String n;
			try { n = trap.name(); } catch (Throwable e){ n = readable(trap.getClass()); }
			lastTrapName = n;
		} else {
			f.trapsByOthers.add(trap.pos);
			if (who instanceof Mob && luredBy((Mob) who)){
				String n;
				try { n = trap.name(); } catch (Throwable e){ n = readable(trap.getClass()); }
				rec(GameFacts.LURE, n, CombatTracker.nameOf(who), new long[]{ 0 }, new String[]{ "set off a trap while chasing you" });
			}
		}
	}

	private long lastTrapTurn = -1;
	private String lastTrapName = "";

	private static String safeTrapName( Trap t ){
		try { return t.name(); } catch (Throwable e){ return readable(t.getClass()); }
	}

	//spec item 25: luring = a hostile creature that is chasing the hero gets hurt by a trap or by gas, fire or another hazard
	private static boolean luredBy( Mob m ){
		return m.alignment == Char.Alignment.ENEMY && m.state == m.HUNTING && Dungeon.hero != null && Dungeon.hero.isAlive();
	}

	void onPlant( Object plant, Char who, int cell ){
		rec(GameFacts.PLANT, plant == null ? "" : readable(plant.getClass()), who == null ? "" : who == Dungeon.hero ? "hero" : CombatTracker.nameOf(who),
				new long[]{ cell, width() }, null);
	}

	void onMimic( Char mimic, String how ){
		if (mimic == null) return;
		rec(GameFacts.MIMIC, CombatTracker.nameOf(mimic), "", null, new String[]{ how == null || how.isEmpty() ? "unknown" : how });
	}

	void onFeatureUse( String feature, int cell ){
		onFeatureUse(feature, cell, "used");
	}

	void onFeatureUse( String feature, int cell, String how ){
		rec(GameFacts.FEATURE_USE, feature, "", new long[]{ cell, width() }, new String[]{ how == null || how.isEmpty() ? "used" : how });
	}

	// ---------------------------------------------------------------------------------------------------------------
	// app, settings, run info

	private String lastSettings;

	static String settingsText(){
		StringBuilder sb = new StringBuilder();
		Map<String, Object> m = new LinkedHashMap<>();
		try {
			m.put("autoPickupWalkover", SPDSettings.autoPickupWalkoverMode());
			m.put("autoPickupWhenFull", SPDSettings.autoPickupWhenFull());
			m.put("fullPackSwapPrompt", SPDSettings.fullPackSwapPrompt());
			m.put("continueOnTrapDiscovery", SPDSettings.continueOnTrapDiscovery());
			m.put("adaptiveWallSearch", SPDSettings.adaptiveSearchChoice());
			m.put("singleTapSearch", SPDSettings.singleTapSearch());
			m.put("ratKingQuickSearch", SPDSettings.ratKingQuickSearch());
			m.put("gameSpeed", SPDSettings.playbackSpeed());
			m.put("adultHumor", SPDSettings.apdAdultHumor());
			m.put("stairShortcut", SPDSettings.stairNavigationShortcut());
			m.put("autoEnterStairs", SPDSettings.autoEnterStairs());
			m.put("enhancedTileVisibility", SPDSettings.enhancedTileVisibility());
			m.put("waitStopFullHealth", SPDSettings.waitStopFullHealth());
			m.put("waitStopStarving", SPDSettings.waitStopStarving());
			m.put("waitStopCritical", SPDSettings.waitStopCritical());
			m.put("waitCriticalPercent", SPDSettings.waitCriticalPercent());
			m.put("autoEatWhileWaiting", SPDSettings.autoEatWhileWaiting());
			m.put("autoEatWhenHungry", SPDSettings.autoEatWhenHungry());
			m.put("autoCollectGrassDew", SPDSettings.autoCollectGrassDew());
			m.put("autoCollectDewWithEnemies", SPDSettings.autoCollectDewWithEnemies());
			m.put("confirmWaterskin", SPDSettings.confirmWaterskin());
			m.put("confirmKnownTraps", SPDSettings.confirmKnownTraps());
			m.put("healingConfirmation", SPDSettings.healingConfirmationThreshold());
			m.put("foodInHealing", SPDSettings.apdFoodInHealing());
			m.put("hotbarMode", SPDSettings.apdHotbarMode());
			m.put("quickslotWaterskin", SPDSettings.quickslotWaterskin());
			m.put("trophyOutlines", SPDSettings.trophyOutlines());
			m.put("dotOverlay", SPDSettings.dotOverlayEnabled());
			m.put("difficulty", SPDSettings.apdDifficulty());
			m.put("exoticSetting", SPDSettings.apdExoticSetting());
			m.put("exoticChance", SPDSettings.apdExoticChance());
			m.put("challenges", SPDSettings.challenges());
		} catch (Throwable t){
			//a setting that cannot be read is left out, never guessed
		}
		for (Map.Entry<String, Object> e : m.entrySet()){
			if (sb.length() > 0) sb.append(';');
			sb.append(e.getKey()).append('=').append(e.getValue());
		}
		return sb.toString();
	}

	private long settingsCheckedAt = -1;

	void recordSettings( boolean onlyIfChanged ){
		long t = turn();
		if (onlyIfChanged && t == settingsCheckedAt) return;
		settingsCheckedAt = t;
		String now = settingsText();
		if (lastSettings != null && now.equals(lastSettings)) return;
		String changed = "";
		if (lastSettings != null){
			Map<String, String> a = kv(lastSettings), b = kv(now);
			StringBuilder sb = new StringBuilder();
			for (String k : b.keySet()) if (!b.get(k).equals(a.get(k))){ if (sb.length() > 0) sb.append(';'); sb.append(k); }
			changed = sb.toString();
		}
		lastSettings = now;
		rec(GameFacts.SETTINGS, "", "", null, new String[]{ now, changed });
	}

	private static Map<String, String> kv( String s ){
		Map<String, String> m = new HashMap<>();
		for (String p : s.split(";")){
			int i = p.indexOf('=');
			if (i > 0) m.put(p.substring(0, i), p.substring(i + 1));
		}
		return m;
	}

	void recordRunInfo(){
		String build = com.watabou.noosa.Game.version == null ? "unknown" : com.watabou.noosa.Game.version;
		rec(GameFacts.RUN_INFO, "", "", null, new String[]{ build, String.valueOf(com.watabou.noosa.Game.versionCode),
				ApdPlay.buildCommit == null || ApdPlay.buildCommit.isEmpty() ? "unknown" : ApdPlay.buildCommit,
				ApdPlay.deviceModel == null || ApdPlay.deviceModel.isEmpty() ? "unknown" : ApdPlay.deviceModel });
	}

	void onAppState( String state ){
		rec(GameFacts.APP_STATE, "", "", new long[]{ System.currentTimeMillis() }, new String[]{ state });
	}

	void recordTime( long activeMillis, long idleMillis, String why ){
		rec(GameFacts.TIME_FOREGROUND, "", "", new long[]{ activeMillis, idleMillis }, new String[]{ why });
	}

	void recordEndReason( int outcome, String reason ){
		String r;
		if (reason != null && !reason.isEmpty()) r = reason;
		else if (outcome == com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents.OUTCOME_DIED) r = "died";
		else if (outcome == com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents.OUTCOME_WON) r = "won";
		else r = "ended (reason not known)";
		rec(GameFacts.RUN_END, "", "", new long[]{ System.currentTimeMillis() }, new String[]{ r });
	}

	List<String> debugState(){
		List<String> out = new ArrayList<>();
		out.add("floor=" + (floor == null ? "none" : floor.encode()));
		return out;
	}
}
