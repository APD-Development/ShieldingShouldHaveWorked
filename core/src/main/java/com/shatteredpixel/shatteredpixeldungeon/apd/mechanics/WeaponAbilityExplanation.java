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
            formula="Bonus input: "+base+" + "+(rounded?"round(":"")+n(scale)+" × effective weapon level"+(rounded?")":"")+"; apply the weapon's damage augmentation to that bonus separately.";
            if(level!=null){int input=base+(rounded?Math.round(scale*level):(int)(scale*level));formula+=" Current effective level: "+level+"; resulting added amount: "+weapon.augment.damageFactor(input)+" damage points.";}
            else formula+=" This item's upgrade-dependent result is withheld while contributing levels or ring effects are unknown.";
        }
        switch(type){
            case "WornShortsword":case "Shortsword":case "Sword":case "Longsword":case "Greatsword":
                effect="Cleave adds its bonus to a normal attack and always hits. A kill takes no time. It uses up a ready Cleave, or readies one for 4 turns. That benefit makes the next Cleave charge-free. A surviving target costs normal attack time and clears that benefit. Special dodges and defenses still apply.";break;
            case "Cudgel":case "HandAxe":case "Mace":case "BattleAxe":case "WarHammer":
                effect="Heavy Blow adds its bonus only when the monster is surprised by the hero; against an unsurprised monster the added bonus is zero. If the target survives, it's Dazed. The attack uses guaranteed-hit accuracy in the ordinary contest and normal attack time; it is not guaranteed final damage or a bonus on every ordinary attack.";break;
            case "Spear":case "Glaive":
                effect="Spike requires a nonadjacent visible target in legal attack reach. It adds its bonus and always hits. If the target survives, it's pushed back 1 tile. Collision and immovability can limit movement; normal attack time and defenses remain.";break;
            case "Rapier":case "Katana":case "Tanto":case "Wakizashi":case "Tachi":case "Nodachi":
                effect="Lunge requires an unrooted hero, a target at least two tiles away and a legal landing cell within the ability's reach conditions. It moves toward the target before its attack, adding its damage bonus with normal defenses and attack time. If movement completes without a valid attack, the branch still spends one charge and movement time of 1 divided by movement speed; it does not process a completed weapon ability or grant a free hit through an obstacle.";break;
            case "Gloves":case "Sai":case "Gauntlet":
                effect="Combo Strike multiplies its added bonus by the recorded recent-hit count. Its normal attack damage factor remains 1; the added amount is not a multiplier of all final damage. The attempt consumes the recorded hit benefit and uses normal attack time. Always hitting doesn't get past special dodges, immunity or shields.";break;
            case "Greataxe":
                effect="Retribution is available only strictly below 50% HP; exactly half health does not qualify. It adds its bonus and always hits. A kill takes no ordinary attack time; a survivor costs normal attack time. Charges, target eligibility and defenses keep their normal rules.";break;
            case "Flail":
                effect="Each Spin adds one spin, up to three, takes 1 turn and lasts at least 3 turns. The first spin costs a charge; further spins while the tracker exists cost zero charges. A next attack consumes the spin benefit and adds spins × the bonus below, even if a special dodge defeats the attempt.";break;
            case "Dagger":case "Dirk":case "AssassinsBlade":
                int range=type.equals("Dagger")?5:type.equals("Dirk")?4:3;
                effect="Sneak moves to a visible unoccupied cell reachable by the passable-or-avoidable path within "+range+" tiles; rooting prevents it. Moving takes no time and gives at least 1 + weapon level turns of Invisibility (the counter shows one more). Longer Invisibility you already have is kept. "+(level==null?"Its upgrade-dependent duration remains hidden.":"Current offered scheduled duration: "+(1+level)+" turns.");break;
            case "Sickle":case "WarScythe":
                float start=type.equals("Sickle")?15:30,increment=type.equals("Sickle")?2.5f:4.5f;
                effect="Harvest replaces the attack's direct damage contribution with an offered bleeding input: damage augmentation applied to round("+n(start)+" + "+n(increment)+" × effective level). Bleeding is a damage-over-time strength, not guaranteed total HP loss; its later ticks, random reduction and defenses keep their normal rules. The attack uses normal attack time. "+(level==null?"Upgrade-dependent results remain hidden.":"Current offered input before subsequent defenses: "+weapon.augment.damageFactor(Math.round(start+increment*level))+" points.");break;
            case "RoundShield":case "Greatshield":case "Buckler":case "Targe":case "KiteShield":
                int durationBase=type.equals("Buckler")?7:type.equals("Targe")?6:type.equals("RoundShield")?5:type.equals("KiteShield")?4:3;
                effect="Guard offers at least "+durationBase+" + effective level scheduled time units and spends one turn to set up. While it's up, you always dodge. After it has blocked, a invisibility-breaking action can end the Guard early; its normal expiry and direct-effect rules still apply. "+(level==null?"Its upgrade-dependent duration remains hidden.":"Current offered scheduled duration: "+(durationBase+level)+" turns.");break;
            case "Quarterstaff":case "Scimitar":
                effect="The stance takes no time and lasts at least 3 + weapon level turns. "+(type.equals("Quarterstaff")?"Defensive Stance multiplies the applicable evasion contest score by 3; it is not a fixed dodge percentage.":"Sword Dance adds 0.6 to attack speed and multiplies accuracy by 1.5.")+(level==null?" Its upgrade-dependent duration remains hidden.":" Current offered scheduled duration: "+(3+level)+" game-time units.");break;
            case "RunicBlade":
                effect="Runic Slash boosts enchantment power by 3 + 0.5 × weapon level for that hit. "+(level==null?"The upgrade-dependent boost remains hidden.":"Current boost: "+n(((RunicBlade)weapon).runicSlashEnchantBoost())+".")+" Each enchantment uses that boost through its own probability, strength and cap rules. The attack uses normal attack time and normal defenses.";break;
            case "Whip":effect="Lash hits every enemy you can see in reach, for the time of one attack. Charmed enemies are skipped. Each target is hit normally and always gets hit. This is not unlimited area damage through walls; inspection does not count hidden enemies or attempt an attack.";break;
            case "Pickaxe":
                effect="Pierce always hits and takes normal attack time. Its added damage input below applies only to inorganic targets, Swarms, Bees, Crabs, Spinners and Scorpios; other eligible targets get zero added damage from this ability. A successful hit on a surviving target offers three scheduled turns of Vulnerable through the usual buff rules. Vulnerable makes subsequent attacks deal more damage while it lasts. The normal target defenses, special dodges and ability charge rules still apply. This is a conditional flat damage bonus, not a universal 100% damage multiplier.";break;
            case "Crossbow":effect="Charged Shot readies your next shot instantly. You can't ready it twice. It doesn't fire anything yet, and the shot still takes normal time.";break;
            default:return "";
        }
        return "_Duelist weapon ability_\n"+effect+"\n"+formula+" Ability access, charge capacity, target-specific costs and other talents remain governed by the class and weapon rules. Viewing this panel never readies an ability or spends a charge.";
    }
}
