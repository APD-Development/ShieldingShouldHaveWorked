/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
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

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.NPC;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;

import java.util.List;

//The game's one-line entry points for recording what the hero does and what happens around them (movement, items, status effects, talents,
//spells, gold, shops, traps). Each returns at once (one volatile read) unless a run is being recorded, never throws, and never changes the
//game or consumes its random numbers. To record a new kind of thing, declare a FactKind (GameFacts) and call ApdFacts.record where it
//happens; the calls below are the ones the game itself makes.
public final class ApdPlay {

	private ApdPlay(){}

	//true while the game is restoring creatures from a save: effects put back on a creature did not just begin
	private static int restoring;

	public static void restoreBegin(){
		restoring++;
	}

	public static void restoreEnd(){
		if (restoring > 0) restoring--;
	}

	//a cause for the gold change that Gold.doPickUp is about to make, when the pickup is really something else (selling)
	private static String goldCause;

	public static void setGoldCause( String cause ){
		goldCause = cause;
	}

	public static void clearGoldCause(){
		goldCause = null;
	}

	public static String goldCauseOr( String fallback ){
		return goldCause != null ? goldCause : fallback;
	}

	private static PlayTracker t(){
		return ApdFacts.active ? ApdFacts.play : null;
	}

	//Hero.act: the hero is about to take a turn
	public static void onHeroTurn(){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onHeroTurn(); } catch (Throwable ignored){}
	}

	//Hero.move: the hero is now on cell 'to'
	public static void onHeroMoved( Hero hero, int to, boolean travelling ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onHeroMoved(hero, to, travelling); } catch (Throwable ignored){}
	}

	//Hero.actMove: one observation when a manual step, point-to-point travel or stair walk command begins
	public static void onMoveCommand( int destination, String mode ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onMoveCommand(destination, mode); } catch (Throwable ignored){}
	}

	//a visible boss crossed one of its explicit gameplay phase boundaries
	public static void onBossPhase( String boss, int phase, String state ){
		com.shatteredpixel.shatteredpixeldungeon.apd.diagnostics.CombatJournal.bossPhase( boss, phase, state );
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onBossPhase(boss, phase, state); } catch (Throwable ignored){}
	}

	public static void onHeroRested( boolean full ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onHeroRested(full); } catch (Throwable ignored){}
	}

	public static void onHeroSearched( boolean intentional, boolean found ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onHeroSearched(intentional, found); } catch (Throwable ignored){}
	}

	//Heap.open: the hero opened a container
	public static void onHeapOpened( com.shatteredpixel.shatteredpixeldungeon.items.Heap heap ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onHeapOpened(heap); } catch (Throwable ignored){}
	}

	public static void onTrapTriggered( Trap trap, Char who ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onTrapTriggered(trap, who); } catch (Throwable ignored){}
	}

	//Item.execute: the hero chose an action for an item
	public static void onItemAction( Item item, String action ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onItemAction(item, action); } catch (Throwable ignored){}
	}

	//Document.findPage / readPage: a page was found, or read for the first time
	public static void onPage( String document, String page, boolean found ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onPage(document, page, found); } catch (Throwable ignored){}
	}

	//Level.discover: a secret cell is about to be revealed
	public static void onSecretRevealed( int terrainBefore, int cell ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onSecretRevealed(terrainBefore, cell); } catch (Throwable ignored){}
	}

	//WellWater.affect: the hero used the well
	public static void onWellUsed( Object well ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onWellUsed(well); } catch (Throwable ignored){}
	}

	//Hero.actInteract: a visible NPC accepted the hero's interaction; quest progress is recorded separately
	public static void onNpcInteraction( NPC npc ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onNpcInteraction(npc); } catch (Throwable ignored){}
	}

	//a creature explicitly inherited player ownership from the visible character that created it
	public static void onAllySummoned( Char summoned, Char creator ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onAllySummoned(summoned, creator); } catch (Throwable ignored){}
	}

	//AlchemyScene.combine: a recipe completed; the ingredient list is the player-visible pre-brew snapshot
	public static void onAlchemyCrafted( List<Item> ingredients, Item result, int totalEnergy, int carriedEnergy, int toolkitEnergy ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onAlchemyCrafted(ingredients, result, totalEnergy, carriedEnergy, toolkitEnergy); } catch (Throwable ignored){}
	}

	//an NPC quest moved on: "given", "ready" (the thing asked for was found or beaten) or "done" (the reward stage was reached)
	public static void onQuest( String npc, String step ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onQuest(npc, step); } catch (Throwable ignored){}
	}

	//Notes.add / Notes.remove for a landmark, after the journal changed
	public static void onLandmark( String landmark, int depth, boolean added ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onLandmark(landmark, depth, added); } catch (Throwable ignored){}
	}

	//Notes.add / Notes.remove for a key, after the journal changed
	public static void onKey( Item key, int depth, int quantity, boolean added ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onKey(key, depth, quantity, added); } catch (Throwable ignored){}
	}

	//Buff.attachTo (after it worked) and Buff.detach (before it is removed)
	public static void onBuffAttached( Buff buff, Char target ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onBuff(buff, target, true); } catch (Throwable ignored){}
	}

	public static void onBuffDetached( Buff buff, Char target ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { p.onBuff(buff, target, false); } catch (Throwable ignored){}
	}

	public static void onTalentUpgraded( Hero hero, Talent talent ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onTalentUpgraded(hero, talent); } catch (Throwable ignored){}
	}

	public static void onSubclassChosen( Object subclass ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onSubclass(subclass); } catch (Throwable ignored){}
	}

	public static void onAbilityChosen( Object ability ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onAbilityChosen(ability); } catch (Throwable ignored){}
	}

	//a spell is about to be cast / an armor ability is about to be used
	public static void onSpellCast( Object spell, float chargeCost ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onSpell(spell, chargeCost); } catch (Throwable ignored){}
	}

	public static void onAbilityUsed( Object ability, float chargeCost ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onAbilityUsed(ability, chargeCost); } catch (Throwable ignored){}
	}

	//the hero's gold has just changed because of 'cause' ("pickup", "shop.buy", "shop.sell", "shop.buyback")
	public static void onGoldChanged( String cause ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.pollGold(cause); } catch (Throwable ignored){}
	}

	//an item was bought from or sold to a shopkeeper ("buy", "sell", "buyback")
	public static void onTrade( String side, Item item, int price, int quantity ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onTrade(side, item, price, quantity); } catch (Throwable ignored){}
	}

	// ---- telemetry 1.17 (APD-telemetry-spec, Chris Nov 28): recording only, never a gameplay change ----

	//the build's source commit and the phone model, set by the launcher before any run starts
	public static volatile String buildCommit = "";
	public static volatile String deviceModel = "";

	private interface Call { void run( TraceTracker t ) throws Throwable; }

	private static void trace( Call c ){
		PlayTracker p = t();
		if (p == null || restoring > 0) return;
		try { c.run(p.trace); } catch (Throwable ignored){}
	}

	//Hero.search: one search action begins and ends (Level.discover calls in between were found by it)
	public static void onSearchBegin( final boolean intentional ){ trace(t -> t.onSearchBegin(intentional)); }
	public static void onSearchEnd(){ trace(TraceTracker::onSearchEnd); }
	//the next search is a wall search (the Wall Search walk or its resume), not an ordinary one
	public static void noteSearchMode( final String mode ){ trace(t -> t.noteSearchMode(mode)); }
	public static void onSearchDetail( final boolean intentional, final int pos, final int turns, final int covered, final int doors, final int traps ){
		trace(t -> t.onSearchDetail(intentional, pos, turns, covered, doors, traps));
	}

	//GameScene.examineCell: the player looked at a cell
	public static void onExamine( final int cell, final String what ){ trace(t -> t.onExamine(cell, what)); }

	//something other than sight is about to reveal cells (magic mapping, clairvoyance): how the next newly seen cells were seen
	public static void noteRevealCause( final String cause ){ trace(t -> t.noteRevealCause(cause)); }

	//Door.enter: a closed door was opened
	public static void onDoorOpened( final int cell ){ trace(t -> t.onDoorOpened(cell)); }

	public static void onWandZap( final Item wand, final int cell, final Char target, final boolean cursed, final int chargesKnown ){
		trace(t -> t.onWandZap(wand, cell, target, cursed, chargesKnown));
	}

	public static void onWeaponAbility( final Item weapon, final Char target, final float charges ){
		trace(t -> t.onWeaponAbility(weapon, target, charges));
	}

	public static void onAbilityTarget( final Object ability, final int cell ){ trace(t -> t.onAbilityTarget(ability, cell)); }

	//Mob.defenseProc: the hero landed a surprise attack
	public static void onSurprise( final com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob target, final Char attacker, final int damage ){
		trace(t -> t.onSurprise(target, attacker, damage));
	}

	//Hero.attack: for kiting (an attack right after stepping away)
	public static void onHeroAttack( final Char target ){ trace(t -> t.onHeroAttack(target)); }

	//every damage dealt (CombatTracker): allies, starvation
	public static void onDamage( final Char target, final Object src, final int amount, final boolean killed ){
		trace(t -> t.onDamage(target, src, amount, killed));
	}

	public static void onHealingTick( final Char target, final int amount ){ trace(t -> t.onHealingTick(target, amount)); }

	//a window offered a choice and the player made it
	public static void onChoice( final String window, final String chosen, final List<String> options ){ trace(t -> t.onChoice(window, chosen, options)); }

	//---- pick-one choices (GameFacts.PICK_ONE) ----
	//The options are read at once (the game changes the taken item right after), as they really are. enchant/glyph: the quest's own enchant
	//or glyph that goes onto a weapon or armor when it is taken (Sad ghost, Blacksmith), null for none.

	public static java.util.List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> pickOptions( java.util.List<? extends Item> items, Object enchant, Object glyph ){
		java.util.List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> out = new java.util.ArrayList<>();
		if (items == null) return out;
		for (Item it : items){
			if (it == null) continue;
			out.add(pickOption(it, enchant, glyph));
		}
		return out;
	}

	//an item class as the recording writes it ("items.wands.WandOfFrost")
	public static String className( Class<?> c ){
		return GameSnapshot.shortName(c);
	}

	public static com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option pickOption( Item it, Object enchant, Object glyph ){
		ItemFacts.Truth t = ItemFacts.truth(it);
		com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option o = new com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option(t.trueClass, t.level, t.enchant);
		if (o.enchant.isEmpty()){
			if (it instanceof com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon && enchant != null) o.enchant = enchant.getClass().getSimpleName();
			else if (it instanceof com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor && glyph != null) o.enchant = glyph.getClass().getSimpleName();
		}
		return o;
	}

	//a choice was made: taken is one of items (by identity), or null when none of them was taken
	public static void onPickOne( final String giver, java.util.List<? extends Item> items, Item taken, Object enchant, Object glyph ){
		if (!ApdFacts.isActive()) return;
		try {
			final java.util.List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> opts = pickOptions(items, enchant, glyph);
			int idx = -1;
			if (items != null) for (int i = 0, k = 0; i < items.size(); i++){
				if (items.get(i) == null) continue;
				if (items.get(i) == taken) idx = k;
				k++;
			}
			final int at = idx;
			trace(t -> t.onPickOne(giver, opts, at, null));
		} catch (Throwable ignored){}
	}

	//the same with options already described (the Imp's vault treasures, kept in the quest's save); other: what was taken when it was not
	//one of the options, null for nothing
	public static void onPickOne( final String giver, final java.util.List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> opts, final int taken,
	                              final com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option other ){
		if (!ApdFacts.isActive()) return;
		trace(t -> t.onPickOne(giver, opts, taken, other));
	}

	//the player backed out: viewed is the option looked at and put back, null when the whole window was closed
	public static void onPickOneBackedOut( final String giver, java.util.List<? extends Item> items, Item viewed, Object enchant, Object glyph ){
		if (!ApdFacts.isActive()) return;
		try {
			final java.util.List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> opts = pickOptions(items, enchant, glyph);
			int idx = -1;
			if (items != null) for (int i = 0, k = 0; i < items.size(); i++){
				if (items.get(i) == null) continue;
				if (items.get(i) == viewed) idx = k;
				k++;
			}
			final int at = idx;
			trace(t -> t.onPickOneBackedOut(giver, opts, at));
		} catch (Throwable ignored){}
	}

	public static void onPickOneBackedOut( final String giver, final java.util.List<com.shatteredpixel.shatteredpixeldungeon.apd.stats.PickOne.Option> opts, final int viewed ){
		if (!ApdFacts.isActive()) return;
		trace(t -> t.onPickOneBackedOut(giver, opts, viewed));
	}

	public static void onItemChange( final String before, final String after, final String how ){ trace(t -> t.onItemChange(before, after, how)); }

	public static void noteIdentifyHow( final String how ){ trace(t -> t.noteIdentifyHow(how)); }
	//how the next identify or upgrade in this turn happens, when the item used is not the cause (a blacksmith, a scroll read on another item)
	public static void noteHow( final String how ){ trace(t -> t.noteIdentifyHow(how)); }
	public static void onIdentified( final Item item ){ trace(t -> t.onIdentified(item)); }

	public static void onUpgrade( final Item item, final int levelBefore, final boolean knownBefore, final String how ){
		trace(t -> t.onUpgrade(item, levelBefore, knownBefore, how));
	}

	public static void onCurse( final Item item, final String event, final String how ){ trace(t -> t.onCurse(item, event, how)); }

	public static void onBagFull( final Item item ){ trace(t -> t.onBagFull(item)); }

	public static void onBagGained( final Item bag, final String how ){ trace(t -> t.onBagGained(bag, how)); }

	public static void onThrow( final Item item, final int cell ){ trace(t -> t.onThrow(item, cell)); }

	public static void onAllyGear( final Item item, final String slot ){ trace(t -> t.onAllyGear(item, slot)); }

	public static void onPlant( final Object plant, final Char who, final int cell ){ trace(t -> t.onPlant(plant, who, cell)); }

	public static void onMimic( final Char mimic, final String how ){ trace(t -> t.onMimic(mimic, how)); }

	public static void onFeatureUse( final String feature, final int cell ){ trace(t -> t.onFeatureUse(feature, cell)); }
	public static void onFeatureUse( final String feature, final int cell, final String how ){ trace(t -> t.onFeatureUse(feature, cell, how)); }

	//ApdCombat.onAttackRolled: who hit the hero (a likely cause of a status effect), whether a throw hit
	public static void noteAttackRolled( final Char attacker, final Char defender, final boolean hit ){ trace(t -> t.noteAttackRolled(attacker, defender, hit)); }

	//ItemTracker: an item reached the hero's hands at this cell
	public static void onPickedUp( final Item item, final int cell ){ trace(t -> t.onPickedUp(item, cell)); }

	//ItemTracker: an equipment slot changed, and why
	public static void onEquipChange( final String item, final int slot, final boolean on, final String reason ){ trace(t -> t.onEquipChange(item, slot, on, reason)); }

	//what the hero did this turn, as a cause (the hint, else the item used), or "" when nothing is known
	static String causeNow(){
		PlayTracker p = t();
		if (p == null) return "";
		try { return p.trace.causeNow(); } catch (Throwable e){ return ""; }
	}

	//RatKingQuickSearch: the paid search revealed the entrance
	public static void onRatQuickSearch( final int door, final float turns ){ trace(t -> t.onRatQuickSearch(door, turns)); }

	//Level.plant on the hero's floor
	public static void onSeedPlanted( final Object seed, final int cell ){ trace(t -> t.onSeedPlanted(seed, cell)); }

	//Hero.interrupt: rest spans end here
	public static void onHeroInterrupted(){ trace(TraceTracker::onInterrupted); }

	public static void onHeroDying( final Object cause ){ trace(t -> t.onHeroDying(cause)); }

	public static void onRevive( final String how ){ trace(t -> t.onRevive(how)); }

	//GameScene.onPause / resume: the app went to the background or came back
	public static void onAppPaused( final String why ){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onAppPaused(why); } catch (Throwable ignored){}
	}

	public static void onAppResumed(){
		PlayTracker p = t();
		if (p == null) return;
		try { p.onAppResumed(); } catch (Throwable ignored){}
	}
}
