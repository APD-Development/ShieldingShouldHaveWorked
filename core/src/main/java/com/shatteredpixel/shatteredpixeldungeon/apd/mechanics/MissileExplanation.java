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
        String text="_Thrown weapon durability_\nFull durability is 100. The normal number of uses starts at "+n(weapon.baseDurabilityUses())+" × 1.5^(normal weapon level). Durable Projectiles, the holster, augmentation and Sharpshooting all change it. Temporary level boosts don't count here. Crystal halves that and caps it at 50. If uses come to 100 or more before rounding, it doesn't wear out at all. Otherwise uses are rounded to a whole number, and each use spends 100 / uses + 0.001 durability. Tipped darts wear out their own way. The uses shown above are estimates. ";
        if(weapon instanceof Bolas)text+="\n_Bolas_\nA hit gives Cripple for "+n(Cripple.DURATION/2)+" turns before resistance. This slows movement.";
        if(weapon instanceof Tomahawk){
            text+="\n_Tomahawk bleeding_\nA hit causes Bleeding between 3 + level / 2 and 6 + level, usually near the middle, then adjusted by the weapon's damage augment. Level includes the weapon's level and Sharpshooting. Bleeding gets weaker each turn.";
            Integer sharpshooting=RingItemEffects.knownBonus(hero,RingOfSharpshooting.class,true);
            if(weapon.isIdentified()&&sharpshooting!=null){int level=weapon.buffedLvl()+sharpshooting;text+=" Current strength range before defenses: "+n(weapon.augment.damageFactor(((Tomahawk)weapon).minBleed(level)))+"-"+n(weapon.augment.damageFactor(((Tomahawk)weapon).maxBleed(level)))+" points.";}
        }
        if(weapon instanceof FishingSpear)text+="\n_Fishing spear against piranhas_\nAgainst piranhas, damage is at least half the piranha's current HP, rounded down. Only piranhas. This screen doesn't check any piranha's HP.";
        if(weapon instanceof Shuriken)text+="\n_Shuriken's time-free throw_\nWhen it's off cooldown, the throw takes no time and starts a 19-turn cooldown (the counter shows 20). While it's on cooldown, throws take normal time.";
        if(weapon instanceof HeavyBoomerang)text+="\n_Returning boomerang_\nIf the boomerang survives, it comes back after 5 turns. It comes back to where you threw it from, not to where you are now. If it comes back to you, you catch it with no pickup delay. If someone else is standing there, it can hit them instead. Collisions, durability, backpack space and changing floors work as normal.";
        if(weapon instanceof ForceCube)text+="\n_Force cube impact area_\nIt hits the tile it lands on and the 8 around it, a 3 × 3 area. Each creature there is hit separately, including you and your allies. It presses each tile, which can set off traps, except Tengu's dart traps on the outer tiles. Thrown into an empty pit, it just falls.";
        if(weapon instanceof com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.TippedDart)text+="\n_Dart tips_\nTip wear follows the dart's special calculation, including Durable Tips, the lotus and Charged Shot. A used-up tip leaves a normal dart. ";
        return text+dartEffect(weapon)+MetalExplanation.forWeapon(weapon);
    }
    private static String dartEffect(MissileWeapon weapon){
        String effect;
        switch(weapon.getClass().getSimpleName()){
            case "AdrenalineDart":effect="On an allied target, gives Adrenaline for "+n(Adrenaline.DURATION)+" turns and does no normal hit damage. On an enemy, gives Cripple for "+n(Cripple.DURATION/2)+" turns. With Charged Shot it doesn't hit you.";break;
            case "BlindingDart":effect="Gives Blindness for "+n(Blindness.DURATION)+" turns. With Charged Shot it only does this to enemies.";break;
            case "ChillingDart":effect="Gives Chill for 6 turns on dry terrain, or "+n(Chill.DURATION)+" in water. With Charged Shot it only does this to enemies.";break;
            case "ParalyticDart":effect="Paralyzes for 5 turns. With Charged Shot it only does this to enemies.";break;
            case "PoisonDart":effect="Gives Poison for 3 + round down(scaling floor / 2) turns, right now "+(3+Dungeon.scalingDepth()/2)+" turns. The longer the Poison, the more each turn of it hurts. With Charged Shot it only does this to enemies.";break;
            case "RotDart":effect="Causes Corrosion for 10 turns with strength equal to the scaling floor. Bosses and minibosses get 5 turns at round down(scaling floor / 3). Current normal/boss strengths: "+Dungeon.scalingDepth()+" / "+(Dungeon.scalingDepth()/3)+". Each use wears the tip by 20, so it lasts 5 uses, whatever your dart talents. With Charged Shot it doesn't corrode allies.";break;
            case "ShockingDart":effect="Gives a separate electricity damage roll from 5 + round down(scaling floor / 4) to 10 + round down(scaling floor / 4), right now "+(5+Dungeon.scalingDepth()/4)+"-"+(10+Dungeon.scalingDepth()/4)+" base damage. Damage modifiers and defenses still apply. With Charged Shot it only hits enemies.";break;
            case "HealingDart":effect="Cures like a Potion of Healing and heals round down(0.5 × target max HP + 30) over time. Hitting an ally does no damage and no on-hit effects. With Charged Shot it doesn't heal you or enemies. ";break;
            case "HolyDart":effect="Allied hits give Bless for "+Math.round(Bless.DURATION)+" turns and do no normal hit damage. Undead or demonic enemies instead take a separate bonus roll from 10 + round down(scaling floor / 3) to 20 + round down(scaling floor / 3), right now "+(10+Dungeon.scalingDepth()/3)+"-"+(20+Dungeon.scalingDepth()/3)+" base damage before other modifiers. A normal shot can Bless enemies too. Charged Shot doesn't Bless you or enemies.";break;
            case "CleansingDart":effect="Hitting an ally does no damage and gives Cleansing for twice as long. Hitting an enemy removes its good buffs (not Champion ones), and if it survives it wanders off. It can remove a buff that was keeping an enemy alive. With Charged Shot it doesn't affect you. Immunities and buffs it can't remove still apply.";break;
            case "DisplacingDart":effect="Tries to teleport the target to an open tile 8-10 steps from you. It picks one you can see, nearest first. If none, it picks the nearest one you can't see and shows it to you for 5 turns. It fails on targets that can't be moved, when a large character wouldn't fit, or when no open tile is free. With Charged Shot it doesn't teleport allies. ";break;
            case "IncendiaryDart":effect="A hit sets the target on fire. With Charged Shot it only burns enemies. Landing on an empty tile, or your own, starts a small fire instead.";break;
            default:return "";
        }
        return "\n_Dart's on-hit effect_\n"+effect+" Durations are in turns, before resistance. The effect is on top of the hit's damage.";
    }

}
