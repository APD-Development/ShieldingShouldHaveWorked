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
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;

/** Known consumable effects only; does not identify, drink, shatter, heal or generate clouds. */
public final class PotionExplanation {
    private PotionExplanation(){}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    private static String timed(String effect,float duration){return "Gives "+effect+" for "+n(duration)+" turns before resistance. If you already have a longer one, that's kept. They don't add. This is time in the game, not real-world seconds.";}
    public static String details(Potion potion,Hero hero){
        String text=effect(potion,hero);
        if(text.isEmpty())return "";
        return "_Known potion effect_\n"+text+" Drinking takes one turn and uses up the potion. Reading this doesn't drink, throw or identify anything.";
    }
    /** Effect body only, so an imbued food is not described as a separate potion-drinking action. */
    public static String effect(Potion potion,Hero hero){
        if(potion==null||!potion.isKnown())return "";
        String text;
        switch(potion.getClass().getSimpleName()){
            case "ElixirOfMight":text="Permanently adds 1 Strength, and its temporary max HP bonus resets to last 5 more level-ups. At full strength the base bonus is round(4 + (15 + 5 × hero level) / 20). "+(hero==null?"":"At the current hero level that is "+com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfMight.HTBoost.boost(15+5*hero.lvl)+" base max HP, before run modifiers. ")+"What's left is round(level-ups remaining × the full bonus / 5). Each level-up uses one. Turns don't. Drinking another resets it to five. It doesn't stack.";break;
            case "ElixirOfArcaneArmor":text="Gives Arcane Armor of 5 + round down(hero level / 2). It weakens by 1 every 80 turns. "+(hero==null?"":"Current amount: "+(5+hero.lvl/2)+" points. ")+"Each magic hit rolls from 0 up to that strength to block. It loses 1 point at a time.";break;
            case "ElixirOfAquaticRejuvenation":text="Stores round(max HP × 1.5) healing. "+(hero==null?"":"At your current max HP: "+Math.round(hero.HT*1.5f)+" HP stored. ")+"If you already have more stored, that's kept. Each turn you stand in water while hurt, you heal max HP / 50 (at least 1) from what's stored. Healing rules change how much you get, but the full amount is still used up. On dry ground, flying or at full health it pauses and nothing is used up.";break;
            case "ElixirOfHoneyedHealing":text="Cures and heals like a Potion of Healing: round down(0.8 × max HP + 14) over time, with the same Vial, challenge and healing rules. Drinking it also fills 150 hunger and counts as eating for talents. That's food, not 150 extra HP. Shattering it on a creature cures and heals it, and can turn a hostile bee into an ally.";break;
            case "ElixirOfFeatherFall":text="Gives Feather Fall for "+n(com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfFeatherFall.FeatherBuff.DURATION)+" turns. A fall uses it and takes "+n(com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfFeatherFall.FeatherBuff.FALL_COST)+" more turns off what's left. It can run out before you fall. It isn't flying.";break;
            case "ElixirOfDragonsBlood":text="Gives Fire Imbue for "+n(FireImbue.DURATION)+" turns. Drinking another resets it. It doesn't stack. While it lasts, you're immune to fire and your attacks can set enemies on fire.";break;
            case "ElixirOfToxicEssence":text="Gives Toxic Imbue for "+n(ToxicImbue.DURATION)+" turns. Getting it again resets it. It doesn't stack.";break;
            case "ElixirOfIcyTouch":text=timed("Frost Imbue",FrostImbue.DURATION)+" Not every target stays frozen the whole time.";break;
            case "BlizzardBrew":case "InfernalBrew":text="It releases a strength-1080 gas cloud over the 3 × 3 tiles where it lands. Any share that would land in a wall goes to the middle tile. The cloud then spreads and hurts like normal. It can hit you and your allies too.";break;
            case "ShockingBrew":text="Puts strength-20 electricity on every tile within 3 walkable tiles of the impact. Walls block it. It can hit you and your allies too.";break;
            case "CausticBrew":text="Gives Ooze to everyone within 3 walkable tiles of where it lands for "+n(Ooze.DURATION)+" turns, you and your allies included.";break;
            case "AquaBrew":text="Makes a geyser where it lands. It spreads water nearby, puts out fires and pushes creatures 2 tiles. Fiery creatures also take damage. Walls stop the push, and it can hit you and your allies too.";break;
            case "UnstableBrew":text="Picks a random potion effect. Drinking it never picks an effect that only works thrown. Throwing it rerolls effects that don't work thrown. Some effects are more likely than others. With Pharmacophobia, drinking it can't pick Healing.";break;
            case "PotionOfHealing":text="The base healing pool is 0.8 × max HP + 14, rounded down. "+(hero==null?"":"At your current max HP that's "+(int)(.8f*hero.HT+14)+" base HP, before Vial, healing modifiers and missing HP. ")+"It heals over time, not all at once. It also cures Poison, Cripple, Weakness, Vulnerable, Bleeding, Blindness, Drowsy, Slow and Vertigo. With Pharmacophobia it poisons instead of healing. Check your Healing buff to see how much is left.";break;
            case "PotionOfShielding":text="Gives Barrier equal to 0.6 × max HP + 10, rounded down. "+(hero==null?"":"At your current max HP that's "+(int)(.6f*hero.HT+10)+" shield points. ")+"A stronger Barrier you already have is kept. It doesn't heal or raise max HP. It fades and gets used up by damage like any shield. With Pharmacophobia it poisons instead.";break;
            case "PotionOfStrength":text="Permanently adds 1 Strength. That's 1 point, not a percent boost to damage or a heal. Gear requirements and strength bonuses use their own formulas. It doesn't identify or upgrade anything.";break;
            case "PotionOfExperience":text="Gives enough XP for a full level. "+(hero==null?"":"Current amount: "+hero.maxExp()+" XP. ")+"Your saved progress, the max-level rules and XP effects still apply.";break;
            case "PotionOfInvisibility":text=timed("Invisibility",Invisibility.DURATION)+" Attacking still ends invisibility. Some enemies can still sense you, and you can still take damage.";break;
            case "PotionOfHaste":text=timed("Haste",Haste.DURATION)+" Haste makes you move 3 times as fast.";break;
            case "PotionOfStamina":text=timed("Stamina",Stamina.DURATION)+" Stamina makes you move 1.5x faster. Attacks aren't affected.";break;
            case "PotionOfLevitation":text=timed("Levitation",Levitation.DURATION)+" Ground hazards treat you as flying. Throwing it releases a strength-1000 cloud of Confusion Gas instead. The gas spreads and thins out.";break;
            case "PotionOfMindVision":text=timed("Mind Vision",MindVision.DURATION)+" It shows the same creatures Mind Vision does. It doesn't find secrets or let you shoot through walls.";break;
            case "PotionOfMagicalSight":text=timed("Magical Sight",MagicalSight.DURATION)+" Magical sensing has its own rules for what it shows. Seeing a target doesn't mean you can shoot it.";break;
            case "PotionOfPurity":text=timed("gas and environmental-cloud immunity",BlobImmunity.DURATION)+" Throwing it clears those clouds in the area it reaches.";break;
            case "PotionOfToxicGas":case "PotionOfParalyticGas":text="Throwing it releases a strength-1000 cloud of its gas. That's how much gas, not damage. How it spreads and how much it hurts follows that gas's normal rules. It can hit you and your allies too.";break;
            case "PotionOfLiquidFlame":text="Shattering it starts fire on the 3 × 3 tiles around where it lands. Fire spreads and burns as normal. It can hit nearby allies.";break;
            case "PotionOfFrost":text="Shattering it freezes the 3 × 3 tiles around where it lands. Freezing works as normal.";break;
            case "PotionOfSnapFreeze":text="It hits the impact tile and the eight tiles around it, skipping walls. It freezes right away and gives Roots for "+n(Roots.DURATION*2)+" turns before resistance. Roots stop you moving but not attacking.";break;
            case "PotionOfMastery":text="Permanently lowers one weapon or armor's Strength requirement by 2. It only works once per item and doesn't work on the Spirit Bow. It isn't an upgrade and doesn't identify anything.";break;
            case "PotionOfEarthenArmor":text="Gives Barkskin of 2 + round down(hero level / 3). It weakens by 1 every 50 turns. "+(hero==null?"":"At your current level that's "+(2+hero.lvl/3)+" points. ")+"Each hit rolls from 0 up to that strength to block. Stronger Barkskin you already have is kept. It loses 1 strength at a time, not all at once.";break;
            case "PotionOfCleansing":text="Removes bad effects, except ally-control effects and Lost Inventory. Fills 450 hunger. Then gives 5 turns of Cleansing. It doesn't bring back a lost backpack or remove allies.";break;
            case "PotionOfCorrosiveGas":text="It releases a strength-225 gas cloud over the 3 × 3 tiles where it lands. Any share that would land in a wall goes to the middle tile. Corrosion starts at 2 + round down(scaling depth / 5). "+(hero==null?"":"At this depth that's "+(2+Dungeon.scalingDepth()/5)+". ")+"After that it hurts like normal Corrosion. It can hit your allies.";break;
            case "PotionOfShroudingFog":text="It releases a strength-1620 fog cloud over the 3 × 3 tiles where it lands. Any share that would land in a wall goes to the middle tile. The cloud blocks sight. It doesn't find hidden doors or identify items.";break;
            case "PotionOfStormClouds":text="It releases a strength-1080 cloud over the 3 × 3 tiles where it lands. Any share that would land in a wall goes to the middle tile. Water and electricity interact with it as normal. It can hit you too.";break;
            case "PotionOfDragonsBreath":text="The breath cone reaches at most 6 tiles across 60 degrees, and walls block it. It sets the area on fire, and creatures caught in it are Crippled for 5 turns.";break;
            case "PotionOfDivineInspiration":text="Adds 2 talent points to one tier you pick. A tier you already boosted can't be boosted again. You can only pick tiers your class has unlocked, and talent rank limits still apply. You choose the tier, then spend the points yourself.";break;
            default:return "";
        }
        return text;
    }
}
