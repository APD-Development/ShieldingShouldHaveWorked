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
    private static String timed(String effect,float duration){return "Offers "+effect+" for "+n(duration)+" turns before normal resistance and reapplication rules. If you already have a longer one, that's kept; they don't add. This is time in the game, not real-world seconds.";}
    public static String details(Potion potion,Hero hero){
        String text=effect(potion,hero);
        if(text.isEmpty())return "";
        return "_Known potion effect_\n"+text+" Where ordinary drinking is available, it spends one turn and consumes the potion; special targeting and shattering paths retain their own action rules. Viewing this explanation never drinks, throws or identifies an unknown potion.";
    }
    /** Effect body only, so an imbued food is not described as a separate potion-drinking action. */
    public static String effect(Potion potion,Hero hero){
        if(potion==null||!potion.isKnown())return "";
        String text;
        switch(potion.getClass().getSimpleName()){
            case "ElixirOfMight":text="Permanently adds one base Strength point and resets its temporary maximum-health contribution to five remaining level-up steps. At full strength the base contribution is round(4 + (15 + 5 × hero level) / 20). "+(hero==null?"":"At the current hero level that is "+com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfMight.HTBoost.boost(15+5*hero.lvl)+" base maximum-HP points before run modifiers. ")+"The remaining contribution is round(remaining level steps × that full contribution / 5). Each hero level-up spends one step; ordinary turns do not spend steps. Drinking another resets it to five; it doesn't stack.";break;
            case "ElixirOfArcaneArmor":text="Gives Arcane Armor strength 5 + floor(hero level / 2). It weakens by 1 every 80 turns. "+(hero==null?"":"Current offer: "+(5+hero.lvl/2)+" protection points. ")+"Each magic hit rolls from 0 up to that strength to block. Each decay step loses one strength point.";break;
            case "ElixirOfAquaticRejuvenation":text="Stores round(max HP × 1.5) healing. "+(hero==null?"":"At current maximum HP: "+Math.round(hero.HT*1.5f)+" base HP in the offered reserve. ")+"If you already have more stored, that's kept. Each turn you stand in water while hurt, you heal max HP / 50 (at least 1) from what's stored. Run healing modifiers apply separately; the base amount is spent from the reserve even when modified healing differs. On dry ground, flying or at full health it pauses and nothing is used up.";break;
            case "ElixirOfHoneyedHealing":text="Uses the regular healing potion's cure list and gradual base pool, integer part of 0.8 × maximum HP + 14, with the same Vial, challenge and healing-modifier rules. Drinking it also fills 150 hunger and counts as eating for talents. That is hunger relief, not 150 extra HP or another inventory food item. Shattering on a character uses its cure/heal path; an eligible hostile bee can also become allied under the bee rule.";break;
            case "ElixirOfFeatherFall":text="Offers a separate Feather Fall effect for "+n(com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfFeatherFall.FeatherBuff.DURATION)+" turns. A fall uses its protection and subtracts "+n(com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.ElixirOfFeatherFall.FeatherBuff.FALL_COST)+" additional turns from the remaining protection. Time passing can expire it first. It isn't flying.";break;
            case "ElixirOfDragonsBlood":text="Sets the normal Fire Imbue resource to "+n(FireImbue.DURATION)+" turns. Drinking another resets it; it doesn't stack. Supported fire immunity and attack ignition use the imbue's existing rules; its duration is not flat extra physical damage or immunity to all heat-looking magic.";break;
            case "ElixirOfToxicEssence":text="Sets Toxic Imbue's resource to "+n(ToxicImbue.DURATION)+" turns, replacing its previous resource rather than adding another full duration.";break;
            case "ElixirOfIcyTouch":text=timed("Frost Imbue",FrostImbue.DURATION)+" Not every target stays frozen the whole time.";break;
            case "BlizzardBrew":case "InfernalBrew":text="The initial 3 × 3 impact placement totals 1080 cloud-volume units, moving solid-neighbor shares into the center. The cloud uses its own spreading, terrain, exposure and damage/status rules. Volume is not fixed damage or a guaranteed number of affected turns for each character; allies and the hero retain their normal risks.";break;
            case "ShockingBrew":text="Seeds 20 units of electricity on each cell reachable from the impact through the non-solid distance map within 3 steps. Walls block it. Electricity volume, exposure and final damage are separate; the hero and allies keep their normal risks.";break;
            case "CausticBrew":text="Checks cells reachable through the non-solid distance map within 3 steps and offers Ooze to characters there for "+n(Ooze.DURATION)+" turns before its normal status rules. The hero and allies can be affected.";break;
            case "AquaBrew":text="Activates the geyser effect at the impact cell. It spreads water nearby, puts out fires and pushes creatures 2 tiles. Fiery creatures also take damage. Walls stop the push, and it can hit you and your allies too.";break;
            case "UnstableBrew":text="Picks a random potion effect. Drinking rerolls throw-only effects; shattering rerolls outcomes that are neither required nor throw effects. Some effects are more likely than others. Pharmacophobia removes Healing from the drinking selection. Each selected potion uses its own effect, target and duration rules; inspection does not choose an outcome or advance randomness.";break;
            case "PotionOfHealing":text="The base healing pool is the integer part of 0.8 × maximum HP + 14. "+(hero==null?"":"At current maximum HP, that is "+(int)(.8f*hero.HT+14)+" base HP before Vial, healing modifiers and missing-health limits. ")+"It heals over time, not all at once. It also cures Poison, Cripple, Weakness, Vulnerable, Bleeding, Blindness, Drowsy, Slow and Vertigo. Pharmacophobia replaces the healing branch with its poison effect. Inspect the active Healing effect for its actual remaining pool and next scheduled offer; this panel never spends fractional healing credit.";break;
            case "PotionOfShielding":text="Gives Barrier equal to 0.6 × max HP + 10, rounded down. "+(hero==null?"":"At current maximum HP, that is "+(int)(.6f*hero.HT+10)+" shield points. ")+"A stronger Barrier you already have is kept. This does not heal HP or increase maximum HP; normal shield decay and damage consumption remain. Pharmacophobia uses its poison branch instead.";break;
            case "PotionOfStrength":text="Permanently adds one point to base Strength. A point is a score, not a percentage increase to all damage or an immediate HP heal. Equipment requirements and any strength-based bonuses use their own formulas; this potion does not itself identify or upgrade a weapon.";break;
            case "PotionOfExperience":text="Gives enough XP for a full level. "+(hero==null?"":"Current offer: "+hero.maxExp()+" experience points. ")+"Current saved progress, maximum-level handling and experience-related effects still apply.";break;
            case "PotionOfInvisibility":text=timed("Invisibility",Invisibility.DURATION)+" Supported attacks and other breaking actions still end invisibility. Sensing and special enemy detection remain separate; invisibility is not immunity to every damage source.";break;
            case "PotionOfHaste":text=timed("Haste",Haste.DURATION)+" Haste multiplies movement rate by 3, dividing an otherwise unchanged walking step's time by 3.";break;
            case "PotionOfStamina":text=timed("Stamina",Stamina.DURATION)+" Stamina makes you move 1.5x faster. Attacks aren't affected.";break;
            case "PotionOfLevitation":text=timed("Levitation",Levitation.DURATION)+" Supported ground hazards and terrain use the flying rules. Shattering instead seeds 1000 units of Confusion Gas. Gas volume is not 1000 turns of guaranteed confusion; spreading, concentration and terrain determine exposure.";break;
            case "PotionOfMindVision":text=timed("Mind Vision",MindVision.DURATION)+" It shows the same creatures Mind Vision does. It doesn't find secrets or let you shoot through walls.";break;
            case "PotionOfMagicalSight":text=timed("Magical Sight",MagicalSight.DURATION)+" Magical sensing has its own visibility and exclusion rules. Seeing a target doesn't mean you can shoot it.";break;
            case "PotionOfPurity":text=timed("gas and environmental-cloud immunity",BlobImmunity.DURATION)+" Shattering clears its cloud types within the terrain-reachable area.";break;
            case "PotionOfToxicGas":case "PotionOfParalyticGas":text="Shattering seeds 1000 units of its stated gas. That's the size of the gas cloud, not damage. Spread, concentration, terrain, exposure, resistance and the gas's own formulas determine its effects. It can hit you and your allies too.";break;
            case "PotionOfLiquidFlame":text="Shattering it starts fire on the 3 × 3 tiles around where it lands. Terrain flammability, exposure, immunity and Burning's own formulas determine the outcome; nearby allies can be affected.";break;
            case "PotionOfFrost":text="Shattering it freezes the 3 × 3 tiles around where it lands. Freezing, terrain, carried-item protection, resistance and thawing keep their normal rules.";break;
            case "PotionOfSnapFreeze":text="The impact checks the center and its eight immediate neighbors, excluding solid cells. It applies the immediate freezing effect and offers Roots for "+n(Roots.DURATION*2)+" turns before normal resistance and reapplication. Rooting blocks ordinary movement rather than all attacks; freezing and thawing keep their separate rules.";break;
            case "PotionOfMastery":text="Permanently lowers one weapon or armor's Strength requirement by 2. It cannot stack that flag on the same item or apply it to the Spirit Bow. It isn't an upgrade and doesn't identify anything.";break;
            case "PotionOfEarthenArmor":text="Gives Barkskin strength 2 + floor(hero level / 3). It weakens by 1 every 50 turns. "+(hero==null?"":"At current hero level, the offered strength is "+(2+hero.lvl/3)+" protection points. ")+"Each hit rolls from 0 up to that strength to block. Stronger existing Barkskin uses its normal replacement rule; each decay step loses one strength point, not the entire effect after 50 turns.";break;
            case "PotionOfCleansing":text="Removes negative effects, excluding ally-control effects and Lost Inventory. Fills 450 hunger. Then gives 5 turns of Cleansing. It doesn't bring back a lost backpack or remove allies.";break;
            case "PotionOfCorrosiveGas":text="The initial 3 × 3 gas placement totals 225 volume units, moving the shares for solid neighbors into the center. Starting corrosion strength is 2 + floor(scaling dungeon depth / 5). "+(hero==null?"":"For the current scaling depth, that is "+(2+Dungeon.scalingDepth()/5)+" strength points before later gas/status rules. ")+"Exposure, spreading, resistance and the active Corrosion effect determine later damage; allies are not automatically protected.";break;
            case "PotionOfShroudingFog":text="The initial 3 × 3 fog placement totals 1620 volume units, moving solid-neighbor shares to the center. The cloud changes visibility under its existing rules; volume is not a guaranteed number of turns or a percentage chance to evade every attack. It doesn't find hidden doors or identify items.";break;
            case "PotionOfStormClouds":text="The initial 3 × 3 placement totals 1080 cloud-volume units, moving solid-neighbor shares into the center. Its water and electrical interactions use the cloud and terrain rules. It can hit you too.";break;
            case "PotionOfDragonsBreath":text="The breath cone reaches at most 6 tiles across 60 degrees, bounded by its targeting and solid-terrain rules. Eligible cells can be ignited; affected characters receive their normal burning treatment and a 5-unit Cripple offer. Fire damage, resistance and terrain interactions remain separate; cone size is not a fixed damage amount.";break;
            case "PotionOfDivineInspiration":text="Adds 2 talent points to one tier you pick. Previously boosted tiers cannot be boosted again by the same tracker rule, and normal tier/class availability still applies. Talent rank limits still apply. You choose the tier, then spend the points yourself.";break;
            default:return "";
        }
        return text;
    }
}
