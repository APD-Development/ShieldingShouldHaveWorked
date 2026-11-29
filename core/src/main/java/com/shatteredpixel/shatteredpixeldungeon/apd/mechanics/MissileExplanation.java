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

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.apd.qol.RingItemEffects;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.*;

/** Describes thrown effects without querying future targets or invoking dart wear calculations. */
public final class MissileExplanation {
    private MissileExplanation(){}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    public static String details(MissileWeapon weapon,Hero hero){
        if(weapon instanceof com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow.SpiritArrow)return "";
        String text="_Thrown-weapon durability units_\nA full durability reserve is 100 points. The ordinary expected-use input starts at "+n(weapon.baseDurabilityUses())+" × 1.5^(ordinary weapon level). Durable Projectiles, the holster, augmentation and Sharpshooting all change it. Temporary level boosts don't count here. Crystal halves that and caps it at 50. For the ordinary rounded path, an unrounded input of at least 100 gives no wear; otherwise round the use input to whole uses and spend 100 / rounded uses + 0.001 durability points per qualifying use. Subclasses such as tipped darts apply their additional wear rules and their own rounding stage. The uses shown above are estimates. ";
        if(weapon instanceof Bolas)text+="\n_Bolas_\nA qualifying hit offers Cripple for "+n(Cripple.DURATION/2)+" turns before normal resistance and reapplication rules. This slows movement; it is not extra damage or a guaranteed number of missed enemy attacks.";
        if(weapon instanceof Tomahawk){
            text+="\n_Tomahawk bleeding_\nA hit causes Bleeding between 3 + level / 2 and 6 + level, usually near the middle, then damage augmentation applies. Level includes the weapon's level and Sharpshooting. Bleeding then uses its own random strength-reduction, damage-tick and defense rules; the strength is not guaranteed total health lost.";
            Integer sharpshooting=RingItemEffects.knownBonus(hero,RingOfSharpshooting.class,true);
            if(weapon.isIdentified()&&sharpshooting!=null){int level=weapon.buffedLvl()+sharpshooting;text+=" Current offered strength range before subsequent defenses: "+n(weapon.augment.damageFactor(((Tomahawk)weapon).minBleed(level)))+"-"+n(weapon.augment.damageFactor(((Tomahawk)weapon).maxBleed(level)))+" points.";}
        }
        if(weapon instanceof FishingSpear)text+="\n_Fishing spear against piranhas_\nAgainst piranhas, damage is at least half the piranha's current HP, rounded down. Only piranhas. No target HP is queried while inspecting.";
        if(weapon instanceof Shuriken)text+="\n_Shuriken's time-free throw_\nWhen it's off cooldown, the throw takes no time and starts a 19-turn cooldown (the counter shows 20). While the tracker is present, subsequent throws use normal cast timing.";
        if(weapon instanceof HeavyBoomerang)text+="\n_Returning boomerang_\nA surviving boomerang schedules a return after five updates on the recorded floor and branch. It comes back to where you threw it from, not to where you are now. A return to the hero can be collected with no normal pickup delay; an occupied destination follows the return-hit rules and can attack another character occupying that return cell. Collision, durability, inventory space and floor changes keep their normal effects.";
        if(weapon instanceof ForceCube)text+="\n_Force cube impact area_\nA impact processes the center cell and its eight immediate neighbors: a 3 × 3 area. Characters there receive separate attack processing; allies and the hero can be affected. Cell presses can trigger traps, with the Tengu-dart-trap exception for neighboring cells. Thrown into an empty pit, it just falls.";
        if(weapon instanceof com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.TippedDart)text+="\n_Dart tips_\nTip wear follows the dart's special calculation, including Durable Tips, lotus preservation and Charged Shot. Used-up tips return ordinary darts under the normal rules; a status effect's strength or duration is separate from how many tipped uses remain. ";
        return text+dartEffect(weapon)+MetalExplanation.forWeapon(weapon);
    }
    private static String dartEffect(MissileWeapon weapon){
        String effect;
        switch(weapon.getClass().getSimpleName()){
            case "AdrenalineDart":effect="On an allied target, offers Adrenaline for "+n(Adrenaline.DURATION)+" scheduled units and returns zero ordinary hit damage; on an enemy, offers Cripple for "+n(Cripple.DURATION/2)+" units. Its Charged Shot branch excludes the thrower.";break;
            case "BlindingDart":effect="Offers Blindness for "+n(Blindness.DURATION)+" scheduled units; Charged Shot applies this status only across opposing alignments.";break;
            case "ChillingDart":effect="Offers Chill for 6 scheduled units on dry terrain, or "+n(Chill.DURATION)+" in water. Charged Shot applies it only across opposing alignments.";break;
            case "ParalyticDart":effect="Paralyzes for 5 turns. Charged Shot applies it only across opposing alignments.";break;
            case "PoisonDart":effect="Offers Poison for 3 + floor(scaling floor / 2) turns, currently "+(3+Dungeon.scalingDepth()/2)+" units. This duration also controls Poison's separate damage-per-tick rule; it is not guaranteed total damage. Charged Shot applies it only across opposing alignments.";break;
            case "RotDart":effect="Offers Corrosion with a 10-unit duration input and strength equal to the scaling floor; bosses and minibosses instead use 5 units and floor(scaling floor / 3) strength. Current ordinary/boss strengths: "+Dungeon.scalingDepth()+" / "+(Dungeon.scalingDepth()/3)+". Each use wears the tip by 20, so it lasts 5 uses, whatever your dart talents. Charged Shot excludes allied targets from this corrosion.";break;
            case "ShockingDart":effect="Offers a separate middle-biased electricity damage roll from 5 + floor(scaling floor / 4) to 10 + floor(scaling floor / 4), currently "+(5+Dungeon.scalingDepth()/4)+"-"+(10+Dungeon.scalingDepth()/4)+" base damage points. Attribution, damage modifiers and defenses still apply. With Charged Shot it only hits enemies.";break;
            case "HealingDart":effect="Cures like a Potion of Healing and heals floor(0.5 × target max HP + 30) over time. Hitting an ally does no damage and no on-hit effects. Charged Shot excludes the thrower and opposing-alignment targets from this healing. ";break;
            case "HolyDart":effect="Allied hits offer Bless for "+Math.round(Bless.DURATION)+" scheduled units and return zero ordinary hit damage. Undead or demonic enemies instead receive a separate middle-biased bonus roll from 10 + floor(scaling floor / 3) to 20 + floor(scaling floor / 3), currently "+(10+Dungeon.scalingDepth()/3)+"-"+(20+Dungeon.scalingDepth()/3)+" base damage points before later modifiers. A normal shot can Bless enemies too. Charged Shot doesn't Bless you or enemies.";break;
            case "CleansingDart":effect="Hitting an ally does no damage and gives Cleansing for twice as long. Hitting an enemy removes its good buffs (not Champion ones), and if it survives it wanders off. It can remove a buff that was keeping an enemy alive. Charged Shot excludes the thrower. Immunity, excluded buffs and target state still apply.";break;
            case "DisplacingDart":effect="Tries to teleport the target to an open tile 8-10 steps from you. It prefers visible candidates and then the one nearest the defender; if no visible candidate exists it uses the nearest eligible unseen candidate and offers 5 scheduled units of character awareness. Immovable targets, large-character space, occupancy and lack of legal cells can prevent it. Charged Shot excludes allied targets. ";break;
            case "IncendiaryDart":effect="Offers attributed Burning on a qualifying hit; Charged Shot burns only across opposing alignments. Landing on an empty tile, or your own, starts a small fire instead.";break;
            default:return "";
        }
        return "\n_Dart's on-hit effect_\n"+effect+" Durations are in turns, before resistance. The effect is separate from physical hit damage, accuracy and durability; inspection applies none of them.";
    }

}
