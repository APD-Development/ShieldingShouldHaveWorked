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
                return "_Damage_\nHits creatures in your sight, including allies. Base damage is 10% of the target's maximum HP, plus a share of its current HP that grows as your health falls. That share reaches 90% when you're near a tenth of your max HP. "
                    +(hero==null||hero.HT<=0?"":"At your current health, it adds _"+n(power*22.5f)+"%_ of the target's current HP. ")
                    +"The target's defenses still apply.\n\n_Formula_\nPower = min(4, 4.45 × (your maximum HP − your current HP) / your maximum HP). Base damage = round(target maximum HP / 10 + target current HP × power × 0.225).\n\n_Aftereffects_\nSurvivors are blinded for "+n(Blindness.DURATION)+" turns. You are blinded for "+n(Blindness.DURATION)+" turns and weakened for "+n(Weakness.DURATION)+" turns, before resistance.";
            case "ScrollOfPsionicBlast":
                int count=visibleCreatureCount();int self=hero==null||count<0?0:com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfPsionicBlast.baseSelfDamage(hero.HT,count);
                return "_Blast damage_\nHits creatures in your sight, including allies. Base damage = round((target maximum HP + target current HP) / 2). The target's defenses still apply.\n\n_Risk to you_\nBase damage to you = max(0, round(your maximum HP × 0.5 × 0.9^N)). N counts all creatures caught in the blast, including allies. "
                    +(hero==null||count<0?"Your own damage estimate only shows during a run. ":"Based on _"+count+" creatures you can see_, this is _at most "+self+" base damage_ to you. More creatures caught in it lower it further. ")
                    +"Your defenses can reduce the health lost. This can kill you.\n\n_Aftereffects_\nSurvivors are blinded for "+n(Blindness.DURATION)+" turns. If you survive, you are blinded for "+n(Blindness.DURATION)+" turns and weakened for "+n(Weakness.DURATION*5)+" turns, before resistance.";
            case "ScrollOfRecharging":text="Gives Recharging for "+n(Recharging.DURATION)+" turns, added to any you already have. Each turn, wands gain up to 0.25 charge, up to full. Each wand still charges at its own rate.";break;
            case "ScrollOfMysticalEnergy":text="Gives 30 turns of Artifact Recharging. If you already have longer, that's kept. They don't add. This one can recharge the Horn too. Each artifact recharges at its own rate.";break;
            case "ScrollOfAntiMagic":text="Gives Magic Immunity for "+n(MagicImmune.DURATION)+" turns. It blocks magic effects, but it also switches off helpful magic and item bonuses.";break;
            case "ScrollOfForesight":text="Gives Foresight for "+n(Foresight.DURATION)+" turns. Its Search area reaches "+Foresight.DISTANCE+" tiles.";break;
            case "ScrollOfLullaby":text="Gives Drowsy for "+n(Drowsy.DURATION)+" turns to you and every creature you can see, allies too. Drowsy can then put them to sleep. Damage wakes them up.";break;
            case "ScrollOfTerror":text="Gives Terror for "+n(Terror.DURATION)+" turns to enemies you can see, and they run from you. Resistance and immunity still apply.";break;
            case "ScrollOfDread":text="Enemies you can see get Dread and flee from you. A target immune to Dread gets Terror for "+n(Terror.DURATION)+" turns, unless it resists or is immune.";break;
            case "ScrollOfRage":text="Calls the floor's monsters to where you are. Enemies you can see also go Amok for 5 turns. Amok enemies don't always attack each other.";break;
            case "ScrollOfMirrorImage":text="Tries to make 2 mirror images next to you. If there isn't room, you get fewer. The images fight on their own.";break;
            case "ScrollOfPrismaticImage":text="If you already have a Prismatic Image on the floor or waiting, it heals to full. Otherwise you get a Prismatic Guard with 10 + round down(2.5 × hero level) max HP. "+(hero==null?"":"New guard: "+PrismaticGuard.maxHP(hero)+" HP. ")+"That's the image's HP, not healing or max HP for you.";break;
            case "ScrollOfDivination":text="Reveals up to 4 potion, scroll and ring types you don't know yet. If fewer than 4 are unknown, you get fewer.";break;
            case "ScrollOfIdentify":text="Identifies the item you pick. Only that item is identified.";break;
            case "ScrollOfMagicMapping":text="Maps the current floor and finds hidden doors and traps.";break;
            case "ScrollOfUpgrade":text="Upgrades the item you pick by 1. Each item turns that into its own damage, protection, charge or ring effect. The Strength requirement doesn't always drop by exactly 1. Curses, losing a glyph or enchantment, and hardening work as usual.";break;
            case "ScrollOfEnchantment":text="Gives you three enchantments or glyphs to pick from for a weapon or armor. The first uses the common pool, the second the uncommon pool and the third the general pool with the earlier choices excluded. The third isn't always rare.";break;
            case "ScrollOfRemoveCurse":text="Removes curses from the item you pick. It doesn't identify the item. Some item and challenge effects still apply.";break;
            case "ScrollOfTransmutation":text="Turns the item you pick into another of the same kind. What you get and what carries over depends on the kind of item.";break;
            case "ScrollOfMetamorphosis":text="Swaps the talent you pick for one from another class. Your points move over. The new talent can work differently than it does for its own class, and its own details explain how.";break;
            case "ScrollOfTeleportation":text="Teleports you somewhere on the floor. It can't take you through walls or into locked rooms.";break;
            case "ScrollOfPassage":text="Takes you to floor max(1, current floor − 1 − ((current floor − 2) mod 5)). "+(hero==null?"":"On this floor that's floor "+Math.max(1,Dungeon.depth-1-(Dungeon.depth-2)%5)+". ")+"It takes you to that floor. It doesn't search, sell anything or teleport you anywhere else.";break;
            case "ScrollOfGathering":text="Gathers the loot lying around the floor into one pile by the downstairs. Only loot you've seen moves. Loot on traps or in rooms behind locked doors stays put. Containers, shop stock, carried gear, keys, quest items and Lost Backpacks stay put too. It needs a safe spot for the pile.";break;
            case "ScrollOfForwarding":text="Sends the loot lying around to a pile outside the next region's shop. The current region is skipped. Read late in the dungeon, it sends loot to the Imp shop on floor 20. "+(hero==null?"":com.shatteredpixel.shatteredpixeldungeon.apd.loot.LootScrollRules.destinationDepth(Dungeon.depth)<0?"There's no shop floor to send loot to from here. ":"It goes to floor "+com.shatteredpixel.shatteredpixeldungeon.apd.loot.LootScrollRules.destinationDepth(Dungeon.depth)+". ")+"Loot that hasn't arrived yet is kept safe in your save. Nothing is automatically sold. It only moves loot you've seen. Loot on traps or in locked rooms stays put, and so do containers, shop stock, keys, quest items and Lost Backpacks. Unlike Gathering, it can't send lit bombs to another floor.";break;
            case "ScrollOfSirensSong":text="The monster you pick is Enthralled. If it's immune, it's Charmed instead. Other visible enemy monsters get Charm for "+n(Charm.DURATION)+" turns, so they won't attack you. A charmed enemy won't attack you, but it isn't your ally.";break;
            case "ScrollOfChallenge":text="Makes a challenge arena for 100 turns. Incoming damage is multiplied by 0.67, before armor. It applies once per hit, whether the damage comes from a creature or something else. Hunger is paused while it lasts. Leaving the arena ends it. Its size is 1 tile out on floors 5, 10 and 20, and 2 or 3 tiles elsewhere depending on how much you can see.";break;
            default:return "";
        }
        return "_Known scroll effect_\n"+text+" Reading it works as normal. This screen doesn't read or use up the scroll.";
    }
}
