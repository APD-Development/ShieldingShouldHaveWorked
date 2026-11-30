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
import com.shatteredpixel.shatteredpixeldungeon.apd.qol.RingItemEffects;
import com.shatteredpixel.shatteredpixeldungeon.items.KindOfWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfFuror;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.*;

/** Weapon ability explanations; never resolves targets, spends charges or rolls an attack. */
public final class WeaponAbilityExplanation {
    private WeaponAbilityExplanation(){}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    private static boolean known(MeleeWeapon weapon,Hero hero){
        if(!weapon.levelKnown||!weapon.cursedKnown)return false;
        if(hero==null)return true;
        if(RingItemEffects.knownBonus(hero,RingOfFuror.class,true)==null)return false;
        if(hero.hasTalent(Talent.TWIN_UPGRADES))for(KindOfWeapon held:new KindOfWeapon[]{hero.belongings.weapon(),hero.belongings.secondWep()})if(held!=null&&!held.levelKnown)return false;
        return true;
    }
    public static String details(MeleeWeapon weapon,Hero hero){
        String type=weapon.getClass().getSimpleName(),effect,formula="";
        int base=0;float scale=0;boolean rounded=false;
        switch(type){
            case "WornShortsword":base=3;scale=1;break;
            case "Shortsword":base=4;scale=1;break;
            case "Sword":base=5;scale=1;break;
            case "Longsword":base=6;scale=1;break;
            case "Greatsword":base=7;scale=1;break;
            case "Cudgel":base=3;scale=1.5f;rounded=true;break;
            case "HandAxe":base=4;scale=1.5f;rounded=true;break;
            case "Mace":case "BattleAxe":base=5;scale=1.5f;rounded=true;break;
            case "WarHammer":base=6;scale=1.5f;rounded=true;break;
            case "Spear":base=9;scale=2;rounded=true;break;
            case "Glaive":base=12;scale=2.5f;rounded=true;break;
            case "Rapier":base=5;scale=1.5f;rounded=true;break;
            case "Katana":base=8;scale=2;rounded=true;break;
            case "Tanto":base=2;scale=0.5f;rounded=true;break;
            case "Wakizashi":base=4;scale=1;rounded=true;break;
            case "Tachi":base=6;scale=1.5f;rounded=true;break;
            case "Nodachi":base=10;scale=2.5f;rounded=true;break;
            case "Gloves":base=3;scale=1;break;
            case "Sai":base=4;scale=1;break;
            case "Gauntlet":base=5;scale=1;break;
            case "Greataxe":base=15;scale=2;break;
            case "Flail":base=8;scale=2;break;
            case "Pickaxe":base=8;scale=2;break;
        }
        boolean visible=known(weapon,hero);Integer level=visible?weapon.buffedLvl():null;
        if(base!=0){
            formula="Bonus: "+base+" + "+(rounded?"round(":"")+n(scale)+" × weapon level"+(rounded?")":"")+". The weapon's damage augmentation then applies to that bonus.";
            if(level!=null){int input=base+(rounded?Math.round(scale*level):(int)(scale*level));formula+=" Current level: "+level+"; resulting added amount: "+weapon.augment.damageFactor(input)+" damage points.";}
            else formula+=" The exact number shows once every level and ring effect on it is known.";
        }
        switch(type){
            case "WornShortsword":case "Shortsword":case "Sword":case "Longsword":case "Greatsword":
                effect="Cleave adds its bonus to a normal attack and always hits. A kill takes no time. It uses up a ready Cleave, or readies one for 4 turns. A ready Cleave costs no charge. If the target survives, it takes normal attack time and clears the ready Cleave. Special dodges and defenses still apply.";break;
            case "Cudgel":case "HandAxe":case "Mace":case "BattleAxe":case "WarHammer":
                effect="Heavy Blow only adds its bonus against a surprised enemy. If the target survives, it's Dazed. The attack always hits and takes normal attack time.";break;
            case "Spear":case "Glaive":
                effect="Spike needs a visible target in reach that isn't next to you. It adds its bonus and always hits. If the target survives, it's pushed back 1 tile. Collision and immovability can limit movement. Attack time and defenses work as normal.";break;
            case "Rapier":case "Katana":case "Tanto":case "Wakizashi":case "Tachi":case "Nodachi":
                effect="Lunge needs you not to be rooted, a target at least two tiles away and an open tile to land on within its reach. It moves toward the target before its attack, adding its damage bonus with normal defenses and attack time. If you move but don't attack, it still costs one charge and a step's time. It doesn't count as a finished weapon ability and doesn't give a free hit through an obstacle.";break;
            case "Gloves":case "Sai":case "Gauntlet":
                effect="Combo Strike multiplies its bonus by your recent hit count. It adds damage. It doesn't multiply it. It uses up those recent hits and takes normal attack time. Always hitting doesn't get past special dodges, immunity or shields.";break;
            case "Greataxe":
                effect="Retribution only works below 50% HP. Exactly half doesn't count. It adds its bonus and always hits. A kill takes no time. Otherwise it takes normal attack time. Charges, targets and defenses work as normal.";break;
            case "Flail":
                effect="Each Spin adds one spin, up to three, takes 1 turn and lasts at least 3 turns. The first spin costs a charge. More spins while you're still spinning are free. Your next attack uses up the spins and adds spins × the bonus below, even if a special dodge defeats the attempt.";break;
            case "Dagger":case "Dirk":case "AssassinsBlade":
                int range=type.equals("Dagger")?5:type.equals("Dirk")?4:3;
                effect="Sneak moves you to a visible empty tile you can walk to within "+range+" tiles. Rooting prevents it. Moving takes no time and gives at least 1 + weapon level turns of Invisibility (the counter shows one more). Longer Invisibility you already have is kept. "+(level==null?"The exact duration shows once the weapon is identified.":"Current duration: "+(1+level)+" turns.");break;
            case "Sickle":case "WarScythe":
                float start=type.equals("Sickle")?15:30,increment=type.equals("Sickle")?2.5f:4.5f;
                effect="Harvest deals no direct damage. Instead it causes bleeding: round("+n(start)+" + "+n(increment)+" × effective level), then changed by the weapon's damage augmentation. Bleeding gets weaker each turn. The attack uses normal attack time. "+(level==null?"The exact amount shows once the weapon is identified.":"Current amount before defenses: "+weapon.augment.damageFactor(Math.round(start+increment*level))+" points.");break;
            case "RoundShield":case "Greatshield":case "Buckler":case "Targe":case "KiteShield":
                int durationBase=type.equals("Buckler")?7:type.equals("Targe")?6:type.equals("RoundShield")?5:type.equals("KiteShield")?4:3;
                effect="Guard gives at least "+durationBase+" + effective level turns and takes one turn to set up. While it's up, you always dodge. After it has blocked, an invisibility-breaking action can end the Guard early. Its normal expiry and direct-effect rules still apply. "+(level==null?"The exact duration shows once the weapon is identified.":"Current duration: "+(durationBase+level)+" turns.");break;
            case "Quarterstaff":case "Scimitar":
                effect="The stance takes no time and lasts at least 3 + weapon level turns. "+(type.equals("Quarterstaff")?"Defensive Stance multiplies your evasion by 3.":"Sword Dance adds 0.6 to attack speed and multiplies accuracy by 1.5.")+(level==null?" The exact duration shows once the weapon is identified.":" Current duration: "+(3+level)+" turns.");break;
            case "RunicBlade":
                effect="Runic Slash boosts enchantment power by 3 + 0.5 × weapon level for that hit. "+(level==null?"The exact boost shows once the weapon is identified.":"Current boost: "+n(((RunicBlade)weapon).runicSlashEnchantBoost())+".")+" Each enchantment uses that boost with its own chance, strength and cap rules. The attack uses normal attack time and normal defenses.";break;
            case "Whip":effect="Lash hits every enemy you can see in reach, for the time of one attack. Charmed enemies are skipped. Each target always gets hit. Walls still block it.";break;
            case "Pickaxe":
                effect="Pierce always hits and takes normal attack time. The added damage below only works on inorganic targets, Swarms, Bees, Crabs, Spinners and Scorpios. Other targets get no added damage from it. If the target survives, it gets 3 turns of Vulnerable. Vulnerable makes later attacks deal more damage while it lasts. The normal target defenses, special dodges and ability charge rules still apply. It's a flat bonus against those targets only; it doesn't double all damage.";break;
            case "Crossbow":effect="Charged Shot readies your next shot instantly. You can't ready it twice. It doesn't fire anything yet, and the shot still takes normal time.";break;
            default:return "";
        }
        return "_Duelist weapon ability_\n"+effect+"\n"+formula+" Ability access, charge capacity, target-specific costs and other talents follow the class and weapon rules. Looking at this panel doesn't ready an ability or spend a charge.";
    }
}
