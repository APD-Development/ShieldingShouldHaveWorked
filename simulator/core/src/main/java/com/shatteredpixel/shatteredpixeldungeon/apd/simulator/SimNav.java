package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.CorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.watabou.utils.PathFinder;

//Breadth-first paths over what the hero knows about the floor (seen or mapped cells), avoiding known traps, chasms and fire.
final class SimNav {

	final int width, length;
	final boolean[] walk;
	final int[] dist;
	final int[] from;
	final int origin;
	//set before building, by the bot (Cautious and Normal keep off a red sentry's floor)
	static boolean avoidSentries;
	//piranha pools stay off limits even when ordinary water is allowed again; only the very last resort lifts it
	static boolean keepOutOfPiranhaWater = true;
	static boolean avoidWater = true;
	//planning a crossing with a potion of levitation: chasms and traps can be passed over
	static boolean flying;
	static boolean[] piranhaWater;
	boolean careful;
	private boolean[] waterEdges;

	SimNav(Level level, int origin, boolean throughMobs){
		this(level, origin, throughMobs, true);
	}

	//avoidTraps false: walks over traps it can see (only traps already triggered are avoided, as they are spent)
	SimNav(Level level, int origin, boolean throughMobs, boolean avoidTraps){
		this(level, origin, throughMobs, avoidTraps, null);
	}

	SimNav(Level level, int origin, boolean throughMobs, boolean avoidTraps, java.util.Set<Integer> refused){
		this.width = level.width();
		this.length = level.length();
		this.origin = origin;
		walk = new boolean[length];
		//already standing in gas or fire: crossing more of it is allowed, to get out
		boolean escaping = crossFire || (origin >= 0 && origin < length && danger(level, origin));
		for (int i = 0; i < length; i++){
			boolean known = level.visited[i] || level.mapped[i] || level.heroFOV[i];
			if (!known) continue;
			int t = level.map[i];
			boolean pass = level.passable[i] || t == Terrain.DOOR || t == Terrain.OPEN_DOOR || (level.avoid[i] && !level.pit[i]);
			if (t == Terrain.LOCKED_DOOR || t == Terrain.CRYSTAL_DOOR || t == Terrain.LOCKED_EXIT || t == Terrain.HERO_LKD_DR) pass = false;
			if (level.pit[i] || t == Terrain.CHASM) pass = flying && !level.solid[i];
			Trap trap = level.traps.get(i);
			if (avoidTraps && !flying && trap != null && trap.visible && trap.active) pass = false;
			if (!escaping && danger(level, i)) pass = false;
			walk[i] = pass;
		}
		//a piranha's pool (the water connected to where one was seen) and the cells beside it are off limits:
		//piranhas bite anyone standing next to their water and cannot leave it
		//(this used to be switched off together with the trap rule once the bot got desperate, which is how bots ended up
		//pacing beside a pool until the piranha killed them)
		if ((avoidWater || keepOutOfPiranhaWater) && piranhaWater != null && piranhaWater.length == length){
			for (int i = 0; i < length; i++){
				if (!piranhaWater[i]) continue;
				if (i != origin) walk[i] = false;
				for (int d : PathFinder.NEIGHBOURS8){
					int n = i + d;
					if (n >= 0 && n < length && n != origin && Math.abs((n % width) - (i % width)) <= 1) walk[n] = false;
				}
			}
		}
		if (!throughMobs){
			for (Char c : Actor.chars()){
				if (c != Dungeon.hero && c.pos >= 0 && c.pos < length && level.heroFOV[c.pos] && !(c instanceof Mob && ((Mob) c).alignment == Char.Alignment.ALLY)){
					walk[c.pos] = false;
				}
			}
		}
		//a step onto a chest, tomb, skeleton or remains is a tap on it, and a tap opens it: the bot only opens those on
		//purpose (from the cell beside them), so paths go around
		for (com.shatteredpixel.shatteredpixeldungeon.items.Heap heap : level.heaps.valueList()){
			if (heap.pos < 0 || heap.pos >= length || heap.pos == origin) continue;
			if (heap.type != com.shatteredpixel.shatteredpixeldungeon.items.Heap.Type.HEAP
					&& heap.type != com.shatteredpixel.shatteredpixeldungeon.items.Heap.Type.FOR_SALE) walk[heap.pos] = false;
		}
		if (extraAvoid != null && extraAvoid.length == length){
			for (int i = 0; i < length; i++) if (extraAvoid[i] && i != origin) walk[i] = false;
		}
		if (refused != null) for (int c : refused) if (c >= 0 && c < length) walk[c] = false;
		//red sentries fire on anyone standing on their room's special floor
		if (avoidSentries){
			for (com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob m : level.mobs){
				if (!(m instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SentryRoom.Sentry)) continue;
				if (!(level.visited[m.pos] || level.mapped[m.pos] || level.heroFOV[m.pos])) continue;
				for (int i = 0; i < length; i++){
					if (i != origin && level.map[i] == Terrain.EMPTY_SP && level.distance(i, m.pos) <= 16) walk[i] = false;
				}
			}
		}
		//stairs are the end of a path, never part of one: a step onto them leaves the floor
		boolean[] terminal = new boolean[length];
		for (com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition t : level.transitions){
			int c = t.cell();
			if (c >= 0 && c < length && c != origin) terminal[c] = true;
		}
		if (origin >= 0 && origin < length) walk[origin] = true;
		dist = new int[length];
		from = new int[length];
		java.util.Arrays.fill(dist, -1);
		int[] queue = new int[length];
		int head = 0, tail = 0;
		if (origin >= 0 && origin < length){
			dist[origin] = 0;
			from[origin] = origin;
			queue[tail++] = origin;
		}
		int[] deferred = new int[length * 8];
		int dHead = 0, dTail = 0;
		while (head < tail || dHead < dTail){
			if (head >= tail){
				//only water-edge cells are left: allow them now
				int c = deferred[dHead++];
				if (dist[c] >= 0) continue;
				int best = -1;
				for (int d : PathFinder.NEIGHBOURS8){
					int n = c + d;
					if (n >= 0 && n < length && dist[n] >= 0 && Math.abs((n % width) - (c % width)) <= 1 && (best < 0 || dist[n] < dist[best])) best = n;
				}
				if (best < 0) continue;
				dist[c] = dist[best] + 1;
				from[c] = best;
				queue[tail++] = c;
				continue;
			}
			int c = queue[head++];
			if (terminal[c]) continue;
			for (int d : PathFinder.NEIGHBOURS8){
				int n = c + d;
				if (n < 0 || n >= length || dist[n] >= 0) continue;
				if (Math.abs((n % width) - (c % width)) > 1) continue;
				if (!walk[n]) continue;
				//no diagonal moves through doors (the game forbids them too)
				if (d != -1 && d != 1 && d != -width && d != width){
					if (isDoor(level.map[n]) || isDoor(level.map[c])) continue;
				}
				if (waterEdges != null && waterEdges[n]){
					deferred[dTail++] = n;
					continue;
				}
				dist[n] = dist[c] + 1;
				from[n] = c;
				queue[tail++] = n;
			}
		}
	}

	static boolean isDoor(int t){
		return t == Terrain.DOOR || t == Terrain.OPEN_DOOR;
	}

	//set for one path only: the hero is already burning, so flames between them and water are worth crossing
	static boolean crossFire;
	//cells the bot will not step on (traps it was shown for a moment), set before building a path
	static boolean[] extraAvoid;
	//cells the bot has marked as about to hurt (a boss's bomb, flames and shock field), set before building a path
	static boolean[] extraDanger;

	static boolean danger(Level level, int cell){
		if (extraDanger != null && cell >= 0 && cell < extraDanger.length && extraDanger[cell]) return true;
		for (Class<? extends Blob> c : new Class[]{Fire.class, ToxicGas.class, CorrosiveGas.class}){
			Blob b = level.blobs.get(c);
			if (b != null && b.volume > 0 && b.cur != null && b.cur[cell] > 0) return true;
		}
		return false;
	}

	boolean reachable(int cell){
		return cell >= 0 && cell < length && dist[cell] >= 0;
	}

	//the first step towards cell, or -1
	int firstStep(int cell){
		if (!reachable(cell) || cell == origin) return -1;
		int c = cell;
		while (from[c] != origin) c = from[c];
		return c;
	}

	//the closest reachable cell that is next to (or is) target, so things that block movement can still be approached
	int approach(Level level, int target){
		if (reachable(target)) return target;
		int best = -1;
		for (int d : PathFinder.NEIGHBOURS8){
			int n = target + d;
			if (n < 0 || n >= length) continue;
			if (Math.abs((n % width) - (target % width)) > 1) continue;
			if (reachable(n) && (best < 0 || dist[n] < dist[best])) best = n;
		}
		return best;
	}
}
