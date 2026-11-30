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
package com.shatteredpixel.shatteredpixeldungeon.apd.mechanics;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;

/** Additional reviewed status rules, with no random rolls or effect-handler calls. */
public final class BuffExplanation {
    private BuffExplanation(){}
    private static String n(float x){return ObfuscationExplanation.number(x);}
    /** "1 turn" vs "N turns" for a runtime amount, using the same number formatting as n(). */
    public static String turns(float x){String t=n(x);return t+("1".equals(t)?" turn":" turns");}
    /** "1 point" vs "N points" for a runtime count. */
    public static String points(long x){return x+(x==1?" point":" points");}
    public static String details(Buff buff){
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.items.BrokenSeal.WarriorShield){
            com.shatteredpixel.shatteredpixeldungeon.items.BrokenSeal.WarriorShield shield=(com.shatteredpixel.shatteredpixeldungeon.items.BrokenSeal.WarriorShield)buff;
            int cooldown=shield.remainingCooldown();
            String text="_Seal shield_\nCurrent shield: "+points(shield.shielding())+"."+" Shield when it last triggered: "+points(shield.activationShield())+"."+" ";
            if(buff.target==Dungeon.hero && Dungeon.hero!=null)text+="Next activation: "+shield.maxShield()+" shield points. ";
            text+=cooldown>0?"Recharge remaining: "+cooldown+(cooldown==1?" turn":" turns")+" while regeneration is allowed. ":cooldown<0?"Saved recharge credit: "+(-cooldown)+(cooldown==-1?" turn":" turns")+", taken off the next recharge. ":"Ready to activate. ";
            return text+"Damage that isn't hunger triggers it when you're at half HP or less, or when a hit would take you there. Each time it triggers, it gives its full shield and starts "+shield.cooldownDuration()+" turns of recharge, minus any saved credit. Being hungry doesn't stop it recharging.\n\n_Shield expiry_\nTurns with no enemies: "+n(shield.enemyFreeProgress())+" of 5. It goes up by 1 each turn with no enemies in sight and no Gladiator combo going. Hold Fast slows or stops it. Enemies or a combo reset it. At 5, the rest of the shield goes away and can give back some recharge time.\n\n_Details_\nWarrior sealed-armor capacity = 3 + 2 × armor tier + Iron Will rank. Armor upgrades don't raise it. On other classes, Iron Will gives its rank instead. It triggers at round down(max HP / 2) HP. Recharge refund = "+shield.cooldownDuration()+" × (shield left / original shield) / 2. Subtract it from remaining recharge, round down, and stop at zero.";
        }

        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfMight.HTBoost && buff.target instanceof Hero){
            com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfMight.HTBoost boost=(com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfMight.HTBoost)buff;
            return "_Temporary maximum health_\nBonus max HP: _"+boost.boost()+" HP_, before your run's health modifier. Level-ups remaining: _"+boost.remainingLevelSteps()+" of 5_. Each level-up weakens the bonus until it's gone. Turns don't. It's based on your level. Other max HP bonuses don't raise it.";
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfAquaticRejuvenation.AquaHealing){
            return "_Healing in water_\nHealing left: "+((com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfAquaticRejuvenation.AquaHealing)buff).remainingHealingPool()+" HP. While you stand in water, it heals about 2% of max HP per turn, at least 1 HP, before healing modifiers. It pauses on dry ground, while flying and at full health. Your healing rules change how much you get back, but the store still drops by the normal amount, even with healing off.";
        }
        if(buff instanceof Barkskin || buff instanceof ArcaneArmor){
            int interval=buff instanceof Barkskin?((Barkskin)buff).decayInterval():((ArcaneArmor)buff).decayInterval();
            return "_Fading protection_\nEach update lowers the most it can block by 1. Later drops are "+interval+(interval==1?" turn":" turns")+" apart. Protection ends when that reaches zero. Each protected hit blocks a random amount up to the current max. Other defenses still apply.";
        }
        if(buff instanceof RevealedArea)return "_Temporary local sight_\nReveals the 3 × 3 area where it landed. It stays put; it doesn't follow the target. It doesn't find hidden doors.";
        if(buff instanceof PinCushion){int count=0;for(com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon item:((PinCushion)buff).getStuckItems())count+=item.quantity();return "_Embedded projectiles_\nProjectiles you can get back: "+count+". They drop where the target is when this ends. Each one in a stack counts. Ones that already broke from wear are gone.";}
        if(buff instanceof GravityChaosTracker){GravityChaosTracker gravity=(GravityChaosTracker)buff;return "_Unpredictable gravity_\nPulses left: "+gravity.left+". Each pulse pushes movable characters in one random direction, normally 1-3 turns after the previous pulse. Walls and other characters limit how far they move. Blocked characters can delay a pulse. "+(gravity.positiveOnly?"This one doesn't push allies.":"Allies can be pushed too.");}
        if(buff instanceof SwarmIntelTracker)return "_Enemy alert range_\nBiggest alert range among monsters you can see: "+((SwarmIntelTracker)buff).observedAlertRange()+" tiles. The indicator can stay up for a moment after none are in view.";
        if(buff.target==com.shatteredpixel.shatteredpixeldungeon.Dungeon.hero&&Dungeon.hero!=null){
            if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.HolyWeapon.HolyWepBuff)return SpellExplanation.effects(com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.HolyWeapon.INSTANCE,Dungeon.hero);
            if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.HolyWard.HolyArmBuff)return SpellExplanation.effects(com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.HolyWard.INSTANCE,Dungeon.hero);
            if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.AuraOfProtection.AuraBuff)return SpellExplanation.effects(com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.AuraOfProtection.INSTANCE,Dungeon.hero);
            if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.ShieldOfLight.ShieldOfLightTracker)return SpellExplanation.effects(com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.ShieldOfLight.INSTANCE,Dungeon.hero);
            if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.DivineSense.DivineSenseTracker)return SpellExplanation.effects(com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.DivineSense.INSTANCE,Dungeon.hero);
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.GuidingLight.Illuminated&&Dungeon.hero!=null)return SpellExplanation.effects(com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.GuidingLight.INSTANCE,Dungeon.hero);
        if(buff instanceof ScrollEmpower){
            ScrollEmpower empower=(ScrollEmpower)buff;
            return "_Stronger wand casts_\nWand casts left: "+empower.remainingUses()+". Your carried wands cast as if upgraded twice, without gaining charges or permanent upgrades. The boost comes after Degradation. Desperate Power, Wild Magic and Magic Charge can still change the final cast.\n\n_Using the bonus_\nEach cast normally uses 1, whatever its charge cost. If another wand's Magic Charge would give a higher level, that one is used up instead. Refreshing keeps the bigger number of uses. They don't add. Lasts until its uses are spent.";
        }
        if(buff instanceof HoldFast){
            HoldFast hold=(HoldFast)buff;
            if(!(buff.target instanceof Hero))return "Only heroes get Hold Fast's bonus.";
            Hero owner=(Hero)buff.target;
            return (owner.pos==hold.pos?"_Holding position_\nThe bonus is on while you stay here.":"_Left the position_\nThe bonus is off because you moved.")
                +"\n"+TalentExplanation.details(Talent.HOLD_FAST,owner.pointsInTalent(Talent.HOLD_FAST));
        }
        if(buff instanceof MagicalSight)return "_Sight through walls_\nSenses nearby terrain through walls, up to "+MagicalSight.DISTANCE+" tiles away, without shortening normal sight. Overlapping ranges don't add. The bigger one wins. It removes Blindness and blocks it while it lasts. Seeing the tile doesn't find a hidden door or trap on it.";
        if(buff instanceof MindVision){int distance=((MindVision)buff).distance;return "_Mind Vision_\nSenses creatures across this floor and reveals the nearby area around them. Also senses local terrain within "+distance+(distance==1?" tile":" tiles")+", on top of normal sight. If two ranges overlap, the bigger one counts. Mimics that haven't been disturbed don't show up. It doesn't let you shoot through walls.";}
        if(buff instanceof Shadows){
            Shadows shadows=(Shadows)buff;
            return "_Concealed in foliage_\nKeeps you invisible but limits normal sight to nearby terrain. Other senses can help. Enemies can investigate your last known position, and area effects can still hurt you. Attacks and magic can break concealment.\n\n_Refresh and hunger_\nRefresh countdown: "+n(shadows.remainingShadowUpdates())+(shadows.remainingShadowUpdates()==1?" update":" updates")+", normally one update per turn. Foliage resets this to 2 instead of adding time. Ends when it runs out or an enemy is next to you. Hunger rises at two thirds of its usual rate, before Salt Cube and run modifiers. It doesn't protect you from starvation damage.";
        }
        if(buff instanceof MonkEnergy){
            MonkEnergy energy=(MonkEnergy)buff;
            if(Dungeon.hero==null)return "Monk energy pays for abilities. Capacity and empowerment depend on your level, so they only show during a run.";
            int cap=energy.energyCap(),rank=Dungeon.hero.pointsInTalent(Talent.MONASTIC_VIGOR);
            StringBuilder costs=new StringBuilder();for(MonkEnergy.MonkAbility ability:MonkEnergy.MonkAbility.abilities){if(costs.length()>0)costs.append(", ");costs.append(ability.name()).append(" ").append(ability.energyCost());}
            return "_Monk energy and empowerment_\nEnergy: _"+n(energy.energy)+"/"+cap+"_. Capacity = max(10, 5 + round down(hero level / 2)). Partial energy is kept. Ability energy costs: "+costs+". Waiting doesn't refill energy."
                +"\n\nKills normally give 1 energy. Bosses give 5, minibosses 3, and ghouls, ripper demons, Yog larvae and wraiths 0.5 unless they count as bosses or minibosses. You don't gain any while the floor blocks natural recovery. Unencumbered Spirit adds a bonus for your armor and another for your weapon: +100% for tier 1 or lower at rank 3, +75% for tier 2 or lower at rank 2+, or +50% for tier 3 or lower at rank 1+. Empty equipment slots give no bonus. Brawler's Stance drops the weapon bonus while it's active. Energy normally stops at the cap. A kill during an unarmed ability can go over it until the ability spends energy, then the cap comes back."
                +"\n\nYou're empowered when energy / capacity ≥ 1.2 − 0.2 × Monastic Vigor rank. At your rank that's "+Float.toString(1.2f-.2f*rank)+". You're at "+Float.toString(energy.energy/cap)+". At rank 2, rounded percentages can hide the line just above 80%. Empowered now: _"+(energy.abilitiesEmpowered(Dungeon.hero)?"yes":"no")+"_."
                +(energy.cooldown>0?" Ability cooldown: "+turns(energy.cooldown)+".":"")
                +"\n\n"+MonkAbilityExplanation.details(energy,Dungeon.hero);
        }
        if(buff instanceof Momentum){
            Momentum momentum=(Momentum)buff;
            String rate=buff.target!=null&&Dungeon.hero!=null?"Walking speed from this effect: _"+n(momentum.speedMultiplier())+"× normal_.":"Freerunning normally doubles walking speed.";
            return "_Momentum_\nStored momentum: _"+momentum.storedStacks()+" of 10_. Freerunning turns left: _"+momentum.remainingRunUpdates()+"_. Recovery turns left: _"+momentum.remainingCooldownUpdates()+"_. "+rate+" Attacks are unchanged.\n\n_Starting a run_\nEach momentum point buys 2 turns of freerunning. Recovery starts with the run at 10 + 4 × momentum spent, and counts down during it. Each normal step builds 1 momentum when you're ready to run. Stopping quickly loses it.\n\n_Stealth and evasion_\nWith Speedy Stealth, each invisible turn gives 2 momentum. At rank 2+, invisibility pauses freerunning's countdown while recovery continues. Rank 3 also doubles walking speed while invisible outside freerunning, without granting freerunning's extra evasion.\nWhile freerunning in armor, normal dodging gains half your level in evasion, rounded down, plus Evasive Armor rank per point of excess strength. Stone uses its own defense rule.";
        }
        if(buff instanceof Invisibility)return "_Invisibility and enemy awareness_\nEnemies can't see you, but may check where they last saw you. Attacks and many magical actions break invisibility. Area effects, environmental damage and special senses can still affect you. If something else is also keeping you invisible, losing one source won't always reveal you.";
        if(buff instanceof Invulnerability)return "_Temporary damage protection_\nBlocks damage while it lasts. It doesn't stop every status effect or instant-death effect. Getting hit doesn't wear it down.";
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.plants.Swiftthistle.TimeBubble)return "_Time Bubble_\nFree time left: "+turns(((com.shatteredpixel.shatteredpixeldungeon.plants.Swiftthistle.TimeBubble)buff).remainingActionTime())+". Each action takes its normal time out of this while the rest of the dungeon waits. The starting amount includes the action that turns it on. Attacking or using magic ends the bubble. Plants and traps you step on don't go off until it ends.";
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.plants.Sungrass.Health){
            com.shatteredpixel.shatteredpixeldungeon.plants.Sungrass.Health healing=(com.shatteredpixel.shatteredpixeldungeon.plants.Sungrass.Health)buff;
            String result="_Herbal healing_\nHealing left: "+healing.remainingPool()+" HP before healing adjustments. Each turn adds (40 + max HP) / 150 to the progress. Once it passes 1 HP, you heal the whole part and the rest carries over. The last heal can be a bit more than what's left. More herbal healing adds to the total. Moving ends it, though you can get one last heal as it ends.";
            if(buff.target==Dungeon.hero&&Dungeon.hero!=null)result+="\nProgress: "+n(healing.healingProgress())+" HP. Next base heal: "+healing.nextUnmodifiedRequest()+" HP, before your run's healing rule and max HP limit.";
            return result;
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLivingEarth.RockArmor){
            com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLivingEarth.RockArmor armor=(com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLivingEarth.RockArmor)buff;
            return "_Rock Armor_\nArmor left: "+armor.remainingReserve()+" points. Each attack blocks min(armor left, round up(damage / 2)) and uses that many points. Other defenses apply separately. Guardian at: "+armor.guardianThreshold()+" points = 8 + 4 × wand power. Most it can hold: "+(2*armor.guardianThreshold())+". Once you reach the guardian amount, a Living Earth zap can summon it if there's room.";
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.plants.Earthroot.Armor){
            com.shatteredpixel.shatteredpixeldungeon.plants.Earthroot.Armor armor=(com.shatteredpixel.shatteredpixeldungeon.plants.Earthroot.Armor)buff;
            return "_Earthroot protection_\nBlocks up to "+armor.perHitLimit()+" damage per attack while you stay on the protected tile. Left: "+points(armor.remainingReserve())+"."+" Blocked damage uses it up. The last hit can still block the full per-hit amount. Moving ends protection.\nPer-hit limit = round down((dungeon depth + 5) / 2). During the ascent, depth counts as 26.";
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLightning.LightningCharge)return "_Lightning Charge_\nProtects against Lightning wand damage. A charged caster's lightning jumps 1 tile farther along open paths: up to 2 tiles from a dry target, or 3 from a target standing in water. Other sources of electricity can still hurt you. Reapplying keeps the longer time remaining.";
        if(buff instanceof Paralysis){
            String result="_Breaking paralysis_\nTaking damage can break paralysis, even before shield points absorb the hit. More damage taken and lower HP make it more likely.\n\n_Escape check_\nTwo rolls: one from 0 to the damage taken, and one from 0 to current HP. Both lean toward the middle. It breaks free when the damage roll is at least the HP roll. Each roll is round down((two random numbers from 0 to 1, added) × (max + 1) / 2).\nAfter paralysis ends, the counted damage drops by 10% each turn, rounded up. Other effects can still stop it from acting.";
            if(buff.target==Dungeon.hero&&Dungeon.hero!=null){Paralysis.ParalysisResist resistance=Dungeon.hero.buff(Paralysis.ParalysisResist.class);result+="\nCounted damage right now: "+(resistance==null?0:resistance.accumulatedDamage())+" damage points.";}
            return result;
        }
        if(buff instanceof Drowsy)return "_Falling asleep_\nTurns into Magical Sleep when the timer runs out, unless you're immune to sleep. Getting hit can snap you out of it, even if you lose no HP. Healing sleep ends right away at full health or if your rules turn healing off.";
        if(buff instanceof MagicalSleep)return "_Sleeping and recovering_\nNormally restores 1 HP per turn to sleeping allies. Healing rules can change this amount. Allies wake at full health, and the hero wakes if restorative healing is disabled. Enemies don't get healed. Damage can wake it up early.";
        if(buff instanceof FireImbue){FireImbue fire=(FireImbue)buff;return "_Fire imbue_\nAttacks have a "+n(100f/FireImbue.IGNITION_ROLL_SIDES)+"% chance to ignite targets that can burn. It protects you from Burning and puts out any you have. Remaining duration: "+turns(fire.remainingDuration())+".";}
        if(buff instanceof FrostImbue)return "_Frost imbue_\nAttacks add "+n(FrostImbue.CHILL_DURATION)+" turns of Chill, adjusted by the target's resistance. More hits add more Chill. Chill can slow actions to half speed. Slow overrides it instead of stacking. It protects you from Chill and Frost and removes them when it starts. Other cold-related damage can still hurt you.";
        if(buff instanceof Adrenaline)return "_Faster movement_\nDoubles movement speed, so the same step takes half as long. Other movement effects still apply. Monsters also attack in two thirds of the time. You don't get faster attacks. Damage is unchanged.";
        if(buff instanceof Cripple)return "_Movement penalty_\nHalves movement speed, so the same step takes twice as long. Other movement effects still apply. It doesn't slow attacks or lower damage.";
        if(buff instanceof Stamina)return "_Movement bonus_\nYou move 50% faster, so each step takes two thirds of the time. Attacks and damage are unchanged. Other movement effects still apply.";
        if(buff instanceof Fury)return "_Fury_\nIncreases physical attack damage by 50% before defenses and other attack effects. It ends on its next check if HP is above "+n(100*Fury.LEVEL)+"% of max. At exactly that amount, it stays on.";
        if(buff instanceof Healing){Healing healing=(Healing)buff;return "_Healing over time_\nNext base heal: "+healing.nextRequestedHealing()+" HP. Healing reserve: "+healing.remainingHealingPool()+" HP. Healing rules and missing HP decide how much you get back, but the store still drops by the base amount.\n\n_Per-turn calculation_\n"+n(100*healing.healingRate())+"% of the remaining pool, rounded, plus "+healing.flatHealing()+" HP. At least 1 HP is used while any is left, and never more than what's left. "+(healing.healingPerTickLimit()==Integer.MAX_VALUE?"No Blood Vial limit applies.":"Blood Vial limits this to "+healing.healingPerTickLimit()+" HP per turn.")+" A new dose keeps the bigger store, the stronger rate and the bigger flat bonus. The stores don't add up.";}
        if(buff instanceof Burning){Burning burning=(Burning)buff;return "_Burning_\nBase damage per turn: 1-"+burning.apdRandomMaximum()+", and middle values are more likely. Remaining duration: "+turns(burning.apdRemaining())+". Protection and other damage rules can change health lost.\nStanding in water puts it out, but something that just caught fire can take one turn of damage first. Some potion splashes put it out too. Burning can ignite terrain and exposed items. Containers protect their contents.";}
        if(buff instanceof Corrosion){Corrosion corrosion=(Corrosion)buff;return "_Growing corrosion_\nNext base damage: "+corrosion.apdNextRaw()+" damage points. Remaining duration: "+turns(corrosion.apdRemaining())+". Base damage grows each turn: first by 1, then by 0.5 once it reaches "+(Dungeon.scalingDepth()/2+2)+". Half points are rounded down.\nProtection and other damage rules can change health lost. Reapplying keeps the stronger damage and longer duration. They don't add up.";}
        if(buff instanceof Ooze){Ooze ooze=(Ooze)buff;return "_Caustic ooze_\nNext base damage: "+ooze.apdNextRaw()+" damage points. Remaining duration: "+turns(ooze.apdRemaining())+". "+(Dungeon.scalingDepth()<5?"On this floor it damages every other turn.":"On this floor it damages every turn.")+" Protection and other damage rules can change health lost.\nStanding in water washes it off. A fresh coat can still hurt once before it washes off. While flying, water can't wash it off.";}
        if(buff instanceof AdrenalineSurge){AdrenalineSurge surge=(AdrenalineSurge)buff;return "_Temporary strength_\nAdded strength: "+surge.boost()+". Loses 1 strength in "+turns(Math.max(0,surge.visualcooldown()))+", then another every "+turns(surge.weakeningInterval())+" until the bonus is gone.";}
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.warrior.Endure.EndureTracker){
            com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.warrior.Endure.EndureTracker endure=(com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.warrior.Endure.EndureTracker)buff;
            if(!endure.enduring)return "_Retaliation ready_\nExtra damage per hit: _"+endure.damageBonus+"_.\nHits remaining: _"+endure.hitsLeft+"_.\n\nThis bonus was locked in when Endure ended. Enemy defenses still apply. Misses don't use up a hit. The bonus fades if unused.";
            String state="Stored retaliation: "+endure.damageBonus+" damage points. Your talents decide the final bonus per hit.";
            return "_Endure state_\n"+state+(buff.target instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero?AbilityExplanation.effects(new com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.warrior.Endure(),(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero)buff.target):"");
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.huntress.NaturesPower.naturesPowerTracker){
            com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.huntress.NaturesPower.naturesPowerTracker power=(com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.huntress.NaturesPower.naturesPowerTracker)buff;
            return "_Nature's Power extensions_\nRemaining extension opportunities: "+power.extensionsLeft+". It only uses up a charge if it actually extends something."+(buff.target instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero?AbilityExplanation.effects(new com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.huntress.NaturesPower(),(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero)buff.target):"");
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.AscendedForm.AscendBuff){
            com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.AscendedForm.AscendBuff form=(com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.AscendedForm.AscendBuff)buff;
            return "_Current ascended resources_\nForm shield: "+points(form.shielding())+"."+" Remaining form updates: "+form.left+". Counted spell casts: "+form.spellCasts+". Flash uses counted: "+form.flashCasts+"."+(buff.target instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero?AbilityExplanation.effects(new com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.AscendedForm(),(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero)buff.target):"");
        }
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.PowerOfMany.PowerBuff)return "_Powered ally_\nAn ally you already have keeps its own stats and gear."+AbilityExplanation.effects(new com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.PowerOfMany(),Dungeon.hero);
        if(buff instanceof com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.duelist.Challenge.DuelParticipant){
            com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.duelist.Challenge.DuelParticipant duel=(com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.duelist.Challenge.DuelParticipant)buff;
            String current="_Current duel counter_\nRemaining duel updates: "+duel.remainingDuelUpdates()+".";
            if(buff.target==Dungeon.hero)current+=" HP and shield damage you've taken: "+points(duel.trackedDamage())+"."+" This is what the heal is based on, not what you'll actually get back.";
            return current+AbilityExplanation.effects(new com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.duelist.Challenge(),Dungeon.hero);
        }
        if(buff instanceof AscensionChallenge){
            AscensionChallenge ascent=(AscensionChallenge)buff;
            return "_Amulet's curse_\nCurrent pressure: "+n(ascent.pressure())+". Entering a new non-boss ascent floor adds 2. Defeating an enemy strengthened by the ascent removes 1, or 0.5 for a ghoul or ripper demon, down to zero. Other enemies don't lower it.\n\n_Pressure thresholds_\n2+: enemies more than 8 tiles away are drawn toward you.\n4+: enemies move twice as fast unless hunting or fleeing.\n6+: your walking speed is halved and can't go above normal speed. Attacks are unchanged.\n8+: on non-boss floors, adds (pressure − 4) / 4 damage per turn, before protection. Fractions carry over until a whole point can be dealt. Boss floors and pressure below 8 clear this damage buildup.\nCurrent buildup: "+n(ascent.damageProgress())+" damage points. Next turn: "+ascent.nextPressureInput()+" damage points before protection. Enemy stat bonuses depend on their type, separately from these thresholds.";
        }
        if(buff instanceof Hunger){
            Hunger hunger=(Hunger)buff;
            return "_Hunger_\nCurrent hunger: "+n(hunger.hungerPoints())+" points. Hungry at "+n(Hunger.HUNGRY)+" and starving at "+n(Hunger.STARVING)+" points. Food lowers this number, normally stopping at zero. Hunger normally rises by 1 point per turn. Shadows slows it to two thirds; Salt Cube and your hunger setting can also change the rate. The hunger setting doesn't change how filling food is.\n\n_Starvation damage_\nReaching starvation deals 1 base damage right away. After that, damage builds by 0.1% of max HP per turn and hits in whole points once the buildup passes 1. Buildup: "+n(hunger.starvationDamageProgress())+" damage points. Next starving turn that isn't paused: "+hunger.nextStarvationInput()+" base damage before protection. If you're already starving, you still take damage.\n\nHunger and starvation damage pause on locked floors, during the introduction, while Well Fed, or while Challenge Arena is active.";
        }
        if(buff instanceof Blindness)return "_Limited vision_\nYou can only see nearby tiles. You can still attack visible adjacent targets, and other senses can help locate distant enemies. Overlapping sensing ranges don't add. The biggest one counts. You can't read scrolls or tomes normally while blind. It doesn't lower accuracy.";
        if(buff instanceof Amok)return "_Angry target selection_\nWhen choosing a new target, normally prefers visible enemy monsters, then visible allies, then the visible hero. It doesn't pick friends and foes at random, and it isn't permanent. Distance, reachability, its current target, fear, charm and special enemy behavior can change whom it attacks.";
        if(buff instanceof Charm)return "_Charmed_\nCan't attack the charmer directly. Each time it's hit, the charm gets 5 turns shorter, even if shields or defenses soak the damage. Some sources ignore hits from allies or protect against the next shortening. A hit from an ally that's ignored doesn't use up that protection.";
        if(buff instanceof Terror)return "_Fleeing in terror_\nRuns from whatever scared it. Each time it's hit, the fear gets 5 turns shorter, no matter how much damage the hit does. Some sources protect against one shortening. This happens before it loses HP, so even a shielded hit can shorten the fear.";
        if(buff instanceof Dread)return "_Fleeing the floor_\nCan leave when out of your sight and at least "+Dread.FLEE_DISTANCE+" tiles away. Drops no loot and gives half XP, rounded down. Fear left: "+((Dread)buff).remainingFearUpdates()+". It normally drops by 1 each turn, and by 5 each time it gets hit. Replaces normal Terror.";
        if(buff instanceof Vertigo)return "_Unpredictable walking_\nEach step goes in a random direction. If that tile is blocked or taken, it stays put. It doesn't keep trying for an open tile. Large characters still need enough space. Teleporting still works normally. Ally swapping is blocked while either character has Vertigo.";
        if(buff instanceof Light)return "_More light_\nRaises base sight to at least "+Light.DISTANCE+" tiles. A bigger normal range is kept. Farsight and sight-altering trinkets still apply. Walls and blindness still limit vision. When Light ends, base sight returns to the floor's normal range.";
        if(buff instanceof LifeLink)return "_Sharing damage_\nDamage is split evenly between the creature hit and everything it's Life Linked to. Each share rounds up, then that creature's own defenses apply. With one link, each receives half before rounding.\n\n_Share calculation_\nround up(incoming damage / (active link count + 1)). Since each share rounds up, the shares together can add up to more than the original hit. Hunger isn't split, and shared damage isn't split twice.";
        if(buff instanceof SoulMark){
            int siphon=Dungeon.hero==null?0:Dungeon.hero.pointsInTalent(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent.SOUL_SIPHON),eater=Dungeon.hero==null?0:Dungeon.hero.pointsInTalent(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent.SOUL_EATER);
            return "_Soul Mark healing_\nPhysical hits against a marked creature restore _40%_ of the counted damage as HP, rounded up, before healing modifiers. Damage is counted before armor, up to the creature's remaining HP plus shielding. Later protection can reduce the creature's health lost without reducing this healing.\n\n_Your talents_\nWith Soul Siphon, other creatures' attacks count at _"+n(100f*.4f*siphon/3f)+"%_ of their damage, rounded to the nearest point first. Soul Eater restores _"+n(eater/3f)+" nutrition_ per counted damage point. A marked enemy's death has a _"+n(Math.min(100,10*eater))+"% chance_ to activate food-related talents without consuming food. Allies and enemies that don't drop loot don't give this bonus.";
        }
        if(buff instanceof Bless || buff instanceof Hex || buff instanceof Daze){
            float factor=buff instanceof Bless?Bless.ROLL_FACTOR:buff instanceof Hex?Hex.ROLL_FACTOR:Daze.ROLL_FACTOR;
            return "_Accuracy and evasion_\n"+(factor>1?"Strengthens":"Weakens")+" attack and dodge rolls by "+n(100*Math.abs(factor-1))+"%. This isn't a hit or dodge chance. An attack hits when its roll is at least the defender's roll.\n\n_Combined effects_\nBless ×"+n(Bless.ROLL_FACTOR)+", Hex ×"+n(Hex.ROLL_FACTOR)+" and Daze ×"+n(Daze.ROLL_FACTOR)+" multiply together. Bless and Hex together give ×"+n(Bless.ROLL_FACTOR*Hex.ROLL_FACTOR)+" before other bonuses. If both sides are guaranteed, the dodge wins.";
        }
        if(buff instanceof Frost)return "_Frozen_\nStops normal actions. An incoming hit can break the ice before shields absorb its damage. Puts out Burning and, if the freeze works, removes Chill. Thawing over a water tile adds "+n(Chill.DURATION/2f)+" turns of Chill before resistance.\n\n_Freezing belongings_\nOutside the vault, the hero can lose one exposed, non-unique backpack potion or mystery meat: the potion shatters, or the meat becomes frozen carpaccio. Containers protect their contents. A thief's stolen potion or meat can also freeze.";
        if(buff instanceof Levitation)return "_Floating above the ground_\nRemoves Roots and avoids normal ground traps and pits. While flying, water can't wash off Ooze or put out Burning. Webs and sacrificial fire can still affect you. Walls still block movement, and doors can open as you pass. When levitation ends, ground hazards on your current tile can affect you, including pits.";
        if(buff instanceof Roots)return "_Rooted movement_\nPrevents walking and movement abilities that check for Roots. You can still attack or wait. Teleporting still works. Flying prevents Roots, and Levitation removes them.";
        if(buff instanceof MagicImmune)return "_Anti-magic protection_\nBlocks specific magical attacks and statuses, including Hex, Weakness and Magical Sleep. Removes matching statuses when applied. Physical attacks and other unblocked effects can still hurt you.\n\n_Suppressed equipment_\nRing bonuses, weapon enchantments and armor glyphs stop working. You normally can't use or charge wands. Armor abilities still work, including Wild Magic's wand casts. Nothing is permanently downgraded or uncursed.";
        if(buff instanceof ToxicImbue){int releases=Math.max(0,(int)Math.ceil(((ToxicImbue)buff).emissionUpdatesLeft()));return "_Spreading toxic gas_\nGas releases left: "+releases+". It releases gas every turn, even if you just wait. It protects you from Poison and Toxic Gas until "+n(ToxicImbue.PROTECTION_AFTER_EMISSION)+" turns after the gas stops, and removes Poison when it starts. The gas can hurt allies. The gas icon can disappear while the protection lasts.\n\n_Gas amount_\nEach release adds "+(9*ToxicImbue.GAS_PER_CELL)+" gas: "+ToxicImbue.GAS_PER_CELL+" to each open tile next to you and the rest on your tile. That's how much gas, not damage. The cloud spreads and harms vulnerable creatures under the gas's normal rules.";}
        if(buff instanceof LockedFloor)return "_Recovery on a locked floor_\nRecovery grace: "+turns(((LockedFloor)buff).remainingGraceTime())+". Passive recovery needs at least 1, plus its other usual conditions. Each normal locked-floor update uses 1 while enough remains. Starts at 50, or 20 with Badder Bosses. Encounter progress can restore it up to 50. Setbacks can reduce it below zero.\nHunger and starvation damage stay paused even when recovery grace runs out. Unlocking ends this effect.";
        if(buff instanceof BlobImmunity)return "_Protection from environmental hazards_\nProtects against harmful gases, fire and freezing fields, electricity, webs and certain special flames. It doesn't block normal attacks. Burning and Poison can still hurt you.";
        if(buff instanceof Foresight)return "_Foresight-assisted searching_\nSearches and maps within "+Foresight.DISTANCE+" tiles, including through walls. Reveals hidden doors and traps nearby, even ones Search can't find. It covers your search radius, not the whole floor. Automatic checks cost no extra Search action. Choosing Search still takes its normal time and hunger. Revealed walls still block projectiles.";
        if(buff instanceof EnhancedRings)return "_Temporary ring upgrade_\nYour rings gain the benefits of one extra upgrade while this lasts. Each ring uses its own upgrade rules. Might's strength bonus and Sharpshooting's durability don't change, since they use real upgrades. It isn't permanent, and anti-magic still shuts rings off.";
        if(buff instanceof PrismaticGuard){PrismaticGuard guard=(PrismaticGuard)buff;return "_Waiting prismatic image_\nStored health: "+n(guard.storedHealth())+" / "+guard.maxHP()+" HP. Maximum = 10 + floor(2.5 × hero level). While below this maximum, recovers 0.1 HP per turn when passive recovery is allowed. Its icon rounds health down.\n\n_Appearing beside you_\nNeeds a directly visible enemy within 4 tiles and a free, walkable neighboring tile. Sleeping, wandering or passive enemies, and enemies the image can't hurt, don't trigger it. Mind Vision alone isn't enough. It shows up with its stored HP rounded down and keeps any Power of Many time left. This is the image's health, not shielding for you.";}
        if(buff instanceof GreaterHaste)return "_Instant movement_\nRemaining haste units: "+((GreaterHaste)buff).remainingHasteUnits()+". Walking costs no time, but each step uses 1 unit. Each turn also uses 1, so doing other things uses it up too. Attacks still take normal time. Obstacles, traps and movement restrictions still apply.";
        if(buff instanceof WellFed)return "_Nutrition and healing_\nNormal hunger stops, and you heal 1 HP every "+WellFed.HEAL_INTERVAL+" updates while hurt, adjusted by healing rules. Salt Cube stretches the timing and length without cutting the number of heals.\n\n_Timing_\nUpdates left: "+((WellFed)buff).remainingNutritionUpdates()+". Each update takes 1 off. You heal at each multiple of "+WellFed.HEAL_INTERVAL+". Updates are normally a turn apart, and Salt Cube spaces them out. It ends when the count drops below zero. A reset gives "+ObfuscationExplanation.number(Hunger.STARVING)+" updates, or a third of that on On Diet. Effects that use up hunger can shorten it.";
        if(buff instanceof Preparation)return PreparedShotExplanation.preparation((Preparation)buff);
        if(buff instanceof SnipersMark)return PreparedShotExplanation.sniper((SnipersMark)buff);
        if(buff instanceof PhysicalEmpower){PhysicalEmpower empower=(PhysicalEmpower)buff;return "_Added physical damage_\nAdds "+empower.dmgBoost+" damage to each of the next "+empower.left+" hero physical damage rolls, before later effects and defenses. Multiple rolls in one action can use several charges. A new bonus only replaces this one if its total (damage per roll × rolls left) is bigger. They don't add up.";}
        if(buff instanceof WandEmpower){WandEmpower empower=(WandEmpower)buff;return "_Added wand damage_\nAdds "+empower.dmgBoost+" damage to each of the next "+empower.left+" direct wand damage rolls, before defenses. A zap with several damage rolls can use several charges. Indirect damage might not get it. Reapplying replaces the damage bonus and keeps the larger number of rolls left.";}
        if(buff instanceof Degrade){
            StringBuilder result=new StringBuilder("_Weakened upgrades_\nUpgrade levels above +3 give smaller bonuses while Degraded. Your real upgrades and strength requirements stay unchanged. Wands keep their normal charge capacity, thrown weapons keep their durability, and artifacts are unaffected.\n\n_Upgrade rule_\nFor levels above +3, use √[2 × (level − 1)] + 1, rounded to the nearest whole level. Lower levels stay unchanged.");
            if(buff.target==Dungeon.hero&&buff.target instanceof Hero){
                Hero hero=(Hero)buff.target;boolean heading=false;
                for(Item item:new Item[]{hero.belongings.weapon(),hero.belongings.armor(),hero.belongings.ring(),hero.belongings.misc()}){
                    if(item!=null&&!(item instanceof com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact)&&item.levelKnown){
                        if(!heading){result.append("\n\n_Known equipment, before other bonuses_");heading=true;}
                        int level=item.level(),reduced=Degrade.reduceLevel(level);
                        result.append("\n").append(item.name()).append(": _").append(level>=0?"+":"").append(level).append(" → ").append(reduced>=0?"+":"").append(reduced).append("_");
                    }
                }
            }
            return result.toString();
        }
        if(buff instanceof Doom)return "_Doom_\nIncreases incoming damage by _67%_ before other protection and rounding. Immunity and defenses still apply. It doesn't wear off on its own.";
        if(buff instanceof Corruption)return "_Corruption_\nTurns a creature against its former allies. It gradually takes damage based on _1% of maximum HP per turn_, before protection. Fractions carry over until a whole damage point can be dealt, so small health pools lose HP less often. Corruption doesn't wear off on its own.";
        if(buff instanceof Berserk){Berserk rage=(Berserk)buff;return "_Rage and damage_\nCurrent rage: "+n(100*rage.rageFraction())+"%. Damage is multiplied by min(1.5, 1 + rage / 2), where 100% rage means rage = 1. Right now: "+n(rage.damageFactor(1))+" times normal. Rage over 100% doesn't push it past 1.5. The berserk shield is 8 + 2 × armor level (0 with no armor), times 1 + 2 × (fraction of HP missing)³, times rage if rage is over 100%, rounded. While berserking, the shield loses round up(total shield × 0.025) each turn. Hold Fast slows this.";}
        if(buff instanceof ChampionEnemy){
            ChampionEnemy champion=(ChampionEnemy)buff;
            String result="_Champion bonuses_\nAttack damage: "+n(100*champion.meleeDamageFactor())+"% of normal. Accuracy and dodge rolls: "+n(100*champion.evasionAndAccuracyFactor())+"% of normal. Damage taken: "+n(100*champion.damageTakenFactor())+"% of normal, rounded up. These change rolls, they aren't hit or dodge chances. Other defenses and immunities still apply.";
            if(buff instanceof ChampionEnemy.Growing)result+="\nGrowth raises attack, accuracy and dodge rolls by 1 percentage point every four turns, without a cap. Damage taken falls as it grows: its percentage equals 10,000 divided by the attack-damage percentage above.";
            if(buff instanceof ChampionEnemy.Projecting)result+="\nReach attacks need a clear path of up to 4 tiles with nothing in the way.";
            if(buff instanceof ChampionEnemy.Giant)result+="\nReach attacks need a clear path of up to 2 tiles with nothing in the way. Large-creature movement restrictions still apply.";
            if(buff instanceof ChampionEnemy.AntiMagic)result+="\nImmune to many spells and harmful effects, including Hex, Weakness, Charm and Magical Sleep. Some magical attacks can still hurt it.";
            return result;
        }
        return "";
    }
}
