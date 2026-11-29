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
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;

/** Known scroll calculations without reading hidden target HP, applying buffs or generating loot. */
public final class ScrollExplanation {
    private ScrollExplanation(){}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    /** Publicly apparent creatures only: a lower bound, never the hidden cast target count. */
    public static int visibleCreatureCount(){
        if(Dungeon.level==null||Dungeon.level.heroFOV==null||Dungeon.level.mobs==null)return -1;
        int count=0;for(Mob mob:Dungeon.level.mobs){int cell=mob.pos;if(cell>=0&&cell<Dungeon.level.heroFOV.length&&Dungeon.level.heroFOV[cell]&&mob.invisible<=0
            &&!(mob instanceof com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic&&mob.alignment==com.shatteredpixel.shatteredpixeldungeon.actors.Char.Alignment.NEUTRAL))count++;}
        return count;
    }
    public static String details(Scroll scroll,Hero hero){
        if(!scroll.isKnown())return "";
        String text;
        switch(scroll.getClass().getSimpleName()){
            case "ScrollOfRetribution":
                float power=hero==null||hero.HT<=0?0:com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRetribution.powerForHealth(hero.HP,hero.HT);
                return "_Damage_\nHits creatures in your sight, including allies. Base damage is 10% of the target's maximum HP, plus a share of its current HP that grows as your health falls. That share reaches 90% near one-tenth of your maximum health. "
                    +(hero==null||hero.HT<=0?"":"At your current health, it adds _"+n(power*22.5f)+"%_ of the target's current HP. ")
                    +"The target's defenses still apply.\n\n_Formula_\nPower = min(4, 4.45 × (your maximum HP − your current HP) / your maximum HP). Base damage = round(target maximum HP / 10 + target current HP × power × 0.225).\n\n_Aftereffects_\nSurvivors are blinded for "+n(Blindness.DURATION)+" turns. You are blinded for "+n(Blindness.DURATION)+" turns and weakened for "+n(Weakness.DURATION)+" turns, before resistance.";
            case "ScrollOfPsionicBlast":
                int count=visibleCreatureCount();int self=hero==null||count<0?0:com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfPsionicBlast.baseSelfDamage(hero.HT,count);
                return "_Blast damage_\nHits creatures in your sight, including allies. Base damage = round((target maximum HP + target current HP) / 2). The target's defenses still apply.\n\n_Risk to you_\nBase damage to you = max(0, round(your maximum HP × 0.5 × 0.9^N)). N counts all creatures caught in the blast, including allies. "
                    +(hero==null||count<0?"A current self-damage estimate needs an active run. ":"Based on _"+count+" creatures you can see_, this is _at most "+self+" base damage_ to you. Additional affected creatures can reduce it further. ")
                    +"Your defenses can reduce the health lost. This can kill you.\n\n_Aftereffects_\nSurvivors are blinded for "+n(Blindness.DURATION)+" turns. If you survive, you are blinded for "+n(Blindness.DURATION)+" turns and weakened for "+n(Weakness.DURATION*5)+" turns, before resistance.";
            case "ScrollOfRecharging":text="Offers Recharging for "+n(Recharging.DURATION)+" turns through the additive scheduled-duration path. Each turn, wands gain up to 0.25 charge, up to full. Charging rates and capacity remain item-specific.";break;
            case "ScrollOfMysticalEnergy":text="Gives 30 turns of Artifact Recharging. If you already have longer, that's kept; they don't add. The effect permits Horn recharge for this source. Equipped artifacts convert recharge power using their own rates, curse rules and capacities; the duration is not a universal count of whole artifact charges.";break;
            case "ScrollOfAntiMagic":text="Offers Magic Immunity for "+n(MagicImmune.DURATION)+" turns. It blocks magical effects and also suppresses beneficial magic and item bonuses.";break;
            case "ScrollOfForesight":text="Offers Foresight for "+n(Foresight.DURATION)+" turns. Its normal Search footprint uses the rounded distance input of "+Foresight.DISTANCE+" tiles and its existing mapping/discovery path. Eligibility, terrain and the effect's own checks remain in force; inspection does not map terrain or reveal a secret.";break;
            case "ScrollOfLullaby":text="Offers Drowsy for "+n(Drowsy.DURATION)+" turns to the hero and the normal visible creatures, including allies. Drowsy can then put them to sleep. This is not a guarantee of immediate sleep or a fixed duration of helplessness; damage, immunity and state can affect the transition.";break;
            case "ScrollOfTerror":text="Offers Terror for "+n(Terror.DURATION)+" turns to eligible visible non-allied creatures, with the reader recorded as the feared character. Resistance, immunity, movement and interruption rules still apply.";break;
            case "ScrollOfDread":text="Enemies you can see get Dread and flee from you. An immune target instead receives the Terror offer of "+n(Terror.DURATION)+" units, still subject to its own immunity and resistance.";break;
            case "ScrollOfRage":text="Calls the floor's monsters toward the reader's position. Enemies you can see also go Amok for 5 turns. Amok enemies don't always attack each other.";break;
            case "ScrollOfMirrorImage":text="Tries to make 2 mirror images next to you. Occupancy and terrain can leave fewer than two valid placements. Images use their existing copied combat and survival rules; this is not two permanent inventory-controlled allies, extra maximum HP for the hero or a guarantee of two immediate attacks.";break;
            case "ScrollOfPrismaticImage":text="If a Prismatic Image already exists on the floor or in the normal stasis slot, it is healed to its own maximum HP. Otherwise it gives a Prismatic Guard with 10 + floor(2.5 × hero level) max HP. "+(hero==null?"":"Current new-guard offer: "+PrismaticGuard.maxHP(hero)+" HP. ")+"That is the image's health resource, not healing or maximum HP added to the hero.";break;
            case "ScrollOfDivination":text="Reveals up to 4 currently unknown potion, scroll and ring types, using the category weights and availability rules. Fewer than four unknown types yields fewer reveals; inspection does not draw a type or alter knowledge.";break;
            case "ScrollOfIdentify":text="Identifies the item you pick. Only that item is identified.";break;
            case "ScrollOfMagicMapping":text="Maps the current floor and finds hidden doors and traps.";break;
            case "ScrollOfUpgrade":text="Upgrades the item you pick by 1. Each item converts that step into its own damage, protection, charge or ring effects. The Strength requirement doesn't always drop by exactly 1. Curse removal, losing glyphs or enchantments, hardening and talents follow their own rules.";break;
            case "ScrollOfEnchantment":text="Gives you three enchantments or glyphs to pick from for a weapon or armor. The first uses the common pool, the second the uncommon pool and the third the general pool with the earlier choices excluded. The third isn't always rare.";break;
            case "ScrollOfRemoveCurse":text="Removes curses through the item-selection and container rules. Removing a curse doesn't identify the item. Some effects tied to an item or a challenge keep their own restrictions; inspection does not remove, identify or unequip anything.";break;
            case "ScrollOfTransmutation":text="Turns the item you pick into another of the same kind. What you get and what carries over depends on the kind of item. Inspection never chooses the result or changes the original item.";break;
            case "ScrollOfMetamorphosis":text="Swaps the talent you pick for one from another class. Rank, tier, point transfer and exclusions remain governed by that process. Alternate-class talent effects can differ from their native-class effects; their own calculation panels describe the current context.";break;
            case "ScrollOfTeleportation":text="Attempts a legal destination under the floor's teleportation rules. Reachability, cells, restrictions and alternate target behavior remain in force; it is not movement through any selected wall or guaranteed access to a locked room. No destination is rolled or revealed by inspection.";break;
            case "ScrollOfPassage":text="Takes you to floor max(1, current floor − 1 − ((current floor − 2) mod 5)). "+(hero==null?"":"For the current dungeon floor this selects floor "+Math.max(1,Dungeon.depth-1-(Dungeon.depth-2)%5)+" before those restrictions. ")+"It is a floor transition, not a free search, automatic shop sale or arbitrary teleport destination.";break;
            case "ScrollOfGathering":text="Gathers the loot lying around the floor into one pile by the downstairs. Only loot the hero has seen moves; loot on traps or in rooms behind locked doors stays put. Containers, shop stock, carried gear, keys, quest items and Lost Backpack follow the exclusions. It needs a safe spot for the pile.";break;
            case "ScrollOfForwarding":text="Sends the loot lying around to a pile outside the next region's shop. The current region is skipped; late casts route to the Imp shop on floor 20. "+(hero==null?"":com.shatteredpixel.shatteredpixeldungeon.apd.loot.LootScrollRules.destinationDepth(Dungeon.depth)<0?"The current floor has no main-dungeon destination. ":"The normal main-dungeon routing rule selects floor "+com.shatteredpixel.shatteredpixeldungeon.apd.loot.LootScrollRules.destinationDepth(Dungeon.depth)+" before existing validity checks. ")+"Loot that hasn't arrived yet is kept safe in your save. Nothing is automatically sold. It moves only loot the hero has seen and leaves loot on traps or in locked rooms, plus containers, shop stock, keys, quest items and Lost Backpacks in place. Unlike Gathering, it cannot send armed bombs between floors.";break;
            case "ScrollOfSirensSong":text="The selected eligible non-allied monster is offered enthrallment under its existing immunity rules; an immune selected target gets the normal Charm offer instead. Other visible non-allied monsters are offered Charm for "+n(Charm.DURATION)+" turns with the reader as the protected character. Charm is not a universal alliance or a guarantee of harmlessness to everyone; damage and resistance keep their normal effects.";break;
            case "ScrollOfChallenge":text="Creates the terrain-bounded challenge arena for 100 resource-time units, using its area expansion and in-arena rules. At its incoming-damage stage, damage is multiplied by 0.67 before later rounding and defenses. Character attacks apply that stage in normal attack processing; non-character damage uses its separate hero-damage path, preventing the normal double application. Hunger is paused while the effect applies. Leaving the recorded area ends it on its next position check. Area distance is 1 on floors 5, 10 and 20, otherwise 3 or 2 under the visible-area sizing rule.";break;
            default:return "";
        }
        return "_Known scroll effect_\n"+text+" Normal reading and target-selection costs remain unchanged; this explanation does not read or consume the scroll.";
    }
}
