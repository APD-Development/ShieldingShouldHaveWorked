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

import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.duelist.ElementalStrike;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.Smite;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.*;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.RunicBlade;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.*;
import com.shatteredpixel.shatteredpixeldungeon.apd.ArcanaInfoDisplay;

/** Reviewed built-in enchantment contributions. Never invokes a proc, damage roll or mutating ring getter. */
public final class EnchantmentExplanation {
    private EnchantmentExplanation(){}
    private static String n(float x){return ObfuscationExplanation.number(x);}
    private static String pct(float x){return n(100*Math.max(0,Math.min(1,x)))+"%";}
    public static float knownPower(Hero hero){
        return withRingPower(hero,ArcanaInfoDisplay.knownArcanaPower(hero));
    }
    public static float knownPowerWithoutArcana(Hero hero){
        if(!Float.isFinite(ArcanaInfoDisplay.knownArcanaPower(hero)))return Float.NaN;
        return withRingPower(hero,1f);
    }
    private static float withRingPower(Hero hero,float power){
        if(!Float.isFinite(power))return Float.NaN;
        Berserk rage=hero.buff(Berserk.class);if(rage!=null)power=rage.enchantFactor(power);
        RunicBlade.RunicSlashTracker slash=hero.buff(RunicBlade.RunicSlashTracker.class);if(slash!=null)power+=slash.boost;
        if(hero.buff(Smite.SmiteTracker.class)!=null)power+=3;
        ElementalStrike.DirectedPowerTracker directed=hero.buff(ElementalStrike.DirectedPowerTracker.class);if(directed!=null)power+=directed.enchBoost;
        if(hero.buff(Talent.SpiritBladesTracker.class)!=null&&hero.pointsInTalent(Talent.SPIRIT_BLADES)==4)power+=.1f;
        if(hero.buff(Talent.StrikingWaveTracker.class)!=null&&hero.pointsInTalent(Talent.STRIKING_WAVE)==4)power+=.2f;
        return power;
    }
    private static float chance(String name,int level,Hero hero){
        switch(name){
            case "Blazing":case "Blooming":return (level+1f)/(level+3f);
            case "Chilling":return (level+1f)/(level+4f);
            case "Shocking":case "Venomous":return 1/3f;
            case "Blocking":case "Lucky":return (level+4f)/(level+40f);
            case "Eldritch":case "Elastic":return (level+1f)/(level+5f);
            case "Vorpal":return 1/4f;
            case "Corrupting":return (level+5f)/(level+25f);
            case "Vampiric":return hero==null||hero.HT<=0?Float.NaN:.05f+.25f*(hero.HT-hero.HP)/(float)hero.HT;
            default:return Float.NaN;
        }
    }
    private static String chanceFormula(String name){
        switch(name){
            case "Blazing":case "Blooming":return "(level + 1) / (level + 3)";
            case "Chilling":return "(level + 1) / (level + 4)";
            case "Shocking":case "Venomous":return "1 / 3";
            case "Blocking":case "Lucky":return "(level + 4) / (level + 40)";
            case "Eldritch":case "Elastic":return "(level + 1) / (level + 5)";
            case "Vorpal":return "1 / 4";
            case "Corrupting":return "(level + 5) / (level + 25)";
            case "Vampiric":return "0.05 + 0.25 × your fraction of HP missing";
            default:return "";
        }
    }
    private static String playerNumber(float value){return com.shatteredpixel.shatteredpixeldungeon.messages.Messages.decimalFormat(value!=0&&Math.abs(value)<.01f?"0.##E0":"0.##",value);}
    private static String playerChance(float base,float power,Hero hero){
        String value="_"+playerNumber(100*Math.max(0,Math.min(1,base*power)))+"%_";
        float without=knownPowerWithoutArcana(hero);
        if(ArcanaInfoDisplay.hasKnownArcana(hero)&&Float.isFinite(without)&&Math.abs(Math.min(1,base*power)-Math.min(1,base*without))>.00001f)
            {} //APD: current value only
        return value;
    }
    /** Complete ordinary enchantment text; do not append the old generic Arcana breakdown. */
    public static String playerDescription(Weapon weapon,Hero hero){
        return com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart.inspect(()->playerDescriptionInInspection(weapon,hero));
    }
    private static String playerDescriptionInInspection(Weapon weapon,Hero hero){
        if(weapon.enchantment==null)return "";
        String fallback=weapon.enchantment.desc();
        if(weapon.enchantment.curse()||!weapon.enchantment.getClass().getPackage().getName().equals(Blazing.class.getPackage().getName()))return fallback;
        if(hero!=null&&hero.buff(MagicImmune.class)!=null)return fallback+" Magic immunity is turning off this enchantment.";
        if(hero!=null&&!weapon.hasEnchant(weapon.enchantment.getClass(),hero))return fallback+" Something else you have active is replacing this enchantment.";
        if(weapon.enchantment instanceof Vampiric&&hero!=null&&com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomHealingHooks.disabled())return "Healing is off in your current rules, so this enchantment doesn't heal.";
        if(!weapon.levelKnown)return fallback;
        float power=knownPower(hero);if(!Float.isFinite(power))return fallback;
        String name=weapon.enchantment.getClass().getSimpleName();int level=Math.max(0,weapon.buffedLvl());float base=chance(name,level,hero),strength=Math.max(1,base*power);
        String chance=Float.isFinite(base)?playerChance(base,power,hero):"";
        switch(name){
            case "Elastic":return "Has a "+chance+" chance to knock an enemy back up to _"+Math.round(2*strength)+" tiles_. Walls and obstacles can shorten the push.";
            case "Blazing":return "Has a "+chance+" chance to ignite an enemy or deal extra fire damage if it's already burning.";
            case "Chilling":return "Has a "+chance+" chance to slow an enemy with _"+playerNumber(3*strength)+" turns_ of chill. Repeated hits build up to _"+playerNumber(6*strength)+" turns_.";
            case "Venomous":return "Has a "+chance+" chance to poison an enemy for _"+playerNumber((3+level/2f)*strength)+" turns_. Fresh poison starts after a _3-turn_ delay.";
            case "Blocking":return "Has a "+chance+" chance to grant _"+Math.max(0,Math.round((2+weapon.buffedLvl())*strength))+" shielding_. It lasts up to _5 turns_ unless damage uses it up. Hold Fast can make it last longer.";
            case "Blooming":return "Has a "+chance+" chance to grow grass around the enemy. More upgrades grow more grass, if there's room.";
            case "Shocking":return "Has a "+chance+" chance to arc lightning to other nearby creatures for _"+playerNumber(50*strength)+"%_ of the hit's damage. Spares you, your allies and the target you struck. Water helps it spread.";
            case "Eldritch":return "Has a "+chance+" chance to frighten creatures that witness the attack for _"+playerNumber(5*strength)+" turns_. Spares you and your allies. Normally spares the target you struck.";
            case "Vorpal":return "Has a "+chance+" chance to replace a hit's immediate damage with bleeding. Harder hits cause heavier bleeding, which weakens over time.";
            case "Lucky":return "Has a "+chance+" chance to make a killing blow drop extra loot, unless you've outleveled that enemy."+(base*power>1?" At 100%, more enchantment power can improve the reward instead.":"");
            case "Corrupting":return "Has a "+chance+" chance to turn an enemy you kill into a corrupted ally. Some enemies can't be corrupted."+(strength>1.1f?" The new ally also gains _"+Math.round(5*(strength-1))+" turns_ of adrenaline.":"");
            case "Vampiric":{
                int healing=com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomCombatHooks.percentage(com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules.Slider.HEALING);
                return "Has a "+chance+" chance to heal you for about _"+playerNumber(50*strength*healing/100f)+"%_ of the attack's damage, limited by missing health. It triggers more often when you're low on health.";
            }
            case "Kinetic":{
                Kinetic.ConservedDamage stored=hero==null?null:hero.buff(Kinetic.ConservedDamage.class);
                String amount=Math.abs(power-1f)<.00001f?"excess damage":"_"+playerNumber(100*power)+"%_ of new excess damage";
                float without=knownPowerWithoutArcana(hero);
                
                return "Stores "+amount+" from killing blows for your next Kinetic hit. It fades over time. Stored bonus: _"+(stored==null?0:stored.damageBonus())+" damage_.";
            }
            case "Projecting":{
                boolean ranged=weapon instanceof MissileWeapon||weapon instanceof SpiritBow;
                int current=ranged?Math.round(4*power):Projecting.additionalReach(power,weapon.RCH);
                float without=knownPowerWithoutArcana(hero);int baseReach=ranged?Math.round(4*without):Projecting.additionalReach(without,weapon.RCH);
                String comparison="";
                return ranged?"Shots can pass through walls at targets within _"+current+" tiles_ of you"+comparison+".":"Adds up to _"+current+" "+(current==1?"tile":"tiles")+"_ to melee reach"+comparison+".";
            }
            case "Crystal":return "Deals an extra _"+playerNumber(25*power)+"%_ magic damage. "+(weapon instanceof MissileWeapon?"":"Can shatter if worn out. Repairs slowly over time. ")+((Crystal)weapon.enchantment).conditionDescription();
            case "Grim":return "Can instantly kill an enemy weakened by your hit. It becomes more likely as the enemy loses health. Some enemies resist or are immune.";
            case "Unstable":return "Uses a random enchantment on each attack.";
            default:return fallback;
        }
    }
    public static String itemSummary(Weapon weapon,Hero hero){String text=describe(weapon,hero,false);if(text.isEmpty())text=CurseExplanation.weapon(weapon,hero,false);return (text.isEmpty()?"":"\n\n"+text)+ArcanaInfoDisplay.weapon(weapon);}
    public static String describe(Weapon weapon,Hero hero,boolean detailed){
        return com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart.inspect(()->describeInInspection(weapon,hero,detailed));
    }
    private static String describeInInspection(Weapon weapon,Hero hero,boolean detailed){
        if(weapon.enchantment==null||weapon.enchantment.curse()||!weapon.enchantment.getClass().getPackage().getName().equals(Blazing.class.getPackage().getName()))return "";
        if(hero!=null&&(!weapon.hasEnchant(weapon.enchantment.getClass(),hero)||hero.buff(MagicImmune.class)!=null))return "This enchantment is switched off or overridden right now, so it isn't doing anything.";
        if(!weapon.levelKnown)return "Identify the weapon's upgrades to see the enchantment math for its level. Hidden upgrades aren't counted here.";
        String name=weapon.enchantment.getClass().getSimpleName();int level=Math.max(0,weapon.buffedLvl());float power=knownPower(hero);
        if(!Float.isFinite(power))return "Combined enchantment values aren't shown until every bonus that affects them is identified.";
        float base=chance(name,level,hero),multiplied=base*power,strength=Math.max(1,multiplied);String effect;
        switch(name){
            case "Blazing":effect="Can set an enemy on fire for 8 turns. If the target's already burning, it also deals a fire damage roll based on depth, times "+n(.67f*strength)+", before rounding and the target's defenses.";break;
            case "Chilling":effect="Each trigger adds up to "+n(3*strength)+" turns of Chill, up to "+n(6*strength)+" turns total, before the target's resistance. More Chill slows it more, up to the normal cap.";break;
            case "Venomous":effect="Adds "+n((3+level/2f)*strength)+" turns of Poison. If the target wasn't poisoned, the first poison damage comes 3 turns later. Poison damage depends on how much is left.";break;
            case "Blocking":{int shield=Math.round((2+weapon.buffedLvl())*strength);effect=shield>0?"Grants "+shield+" shield points with a 5-turn timer. Hold Fast can slow or pause the timer. Taking damage can use up the shield sooner.":"At this weapon level it doesn't give any shield. It can still refresh the timer on a Blocking shield you already have.";break;}
            case "Blooming":effect="Tries to grow "+n((1+.1f*level)*strength)+" tiles of grass. A fraction of a tile rounds up or down at random. Walls and blocked tiles can mean less grass grows.";break;
            case "Shocking":effect="Other creatures the lightning reaches take "+n(50*strength)+"% of the hit's damage, before their defenses and rounding. That includes neutral creatures. You, your allies and the creature you struck are spared. Water can extend the chain.";break;
            case "Eldritch":effect="Creatures that can see the attacker or target get "+n(5*strength)+" turns of fear before resistance. It spares the attacker, the creature hit and the attacker's allies. If you see someone else's hit, its target gets 5 turns of Vertigo instead.";break;
            case "Elastic":effect="Tries to knock the target back up to "+Math.round(2*strength)+" tiles. Terrain, collisions and some targets can stop it short.";break;
            case "Vorpal":effect="Replaces immediate hit damage with bleeding when it activates. Bigger hits cause heavier bleeding, which weakens over time. Targets that can't bleed just take the normal hit.";break;
            case "Lucky":effect="A kill can drop extra loot, like gold or supplies. Once it always triggers, extra power can improve the loot.";break;
            case "Corrupting":effect="When an ally kills an enemy, it can come back as a corrupted ally. Enemies that are already corrupted, immune or still alive don't. With enough extra power, the new ally can also get Adrenaline.";break;
            case "Vampiric":effect="When it triggers, you heal "+n(50*strength)+"% of the attack's damage, rounded to whole HP, before healing rules and up to your missing HP. It only works on enemies. Neutral creatures don't count, except mimics. It does nothing if the attacker died. The chance rises as your HP falls, not with weapon upgrades.";break;
            case "Kinetic":{Kinetic.ConservedDamage stored=hero==null?null:hero.buff(Kinetic.ConservedDamage.class);effect="Adds the "+(stored==null?0:stored.damageBonus())+" stored damage to your next hit. Overkill on an enemy, minus the stored damage you just used, times current enchantment power, rounded, becomes the new stored bonus. Arcana scales what gets stored next, not what's already stored. The stored amount fades over time.";break;}
            case "Projecting":effect=weapon instanceof MissileWeapon||weapon instanceof SpiritBow?"Lets shots pass through walls and obstacles within "+Math.round(4*power)+" tiles of the target, not counting Shared Enchantment. The shot still needs somewhere to land. This isn't extra melee reach.":"Adds "+Projecting.additionalReach(power,weapon.RCH)+" tiles of melee reach, for "+(weapon.RCH+Projecting.additionalReach(power,weapon.RCH))+" total base reach before other reach rules. Reach rounds to whole tiles and can't go past the floor's edge. A little extra power can round to no extra tile.";break;
            case "Crystal":effect="Adds "+n(25*power)+"% of the attack's damage as magic damage, rounded up, before the target's defenses. It also wears out and repairs itself, and a melee weapon can shatter.";break;
            case "Grim":effect="Execution gets more likely as the enemy loses health. It checks after the hit, only if the target's still alive. Immunity and resistance can stop it. The chance isn't the same for every enemy.";break;
            case "Unstable":effect="Picks a random enchantment on each attack, and that one uses its own chance and strength. It can't pick Projecting or Crystal. Stored Kinetic damage can carry into the attack. There's no single chance or damage number for it.";break;
            default:return "";
        }
        if(name.equals("Projecting")&&weapon instanceof RunicBlade&&hero!=null&&hero.heroClass==HeroClass.DUELIST){float slash=((RunicBlade)weapon).runicSlashEnchantBoost();RunicBlade.RunicSlashTracker active=hero.buff(RunicBlade.RunicSlashTracker.class);float other=active==null?power:power-active.boost;effect+=" With Runic Slash's enchantment bonus and your other known effects, total reach would be "+(weapon.RCH+Projecting.additionalReach(other+slash,weapon.RCH))+" tiles.";}
        String result=Float.isFinite(base)?"Chance to trigger: "+pct(multiplied)+" per hit. "+effect:effect;
        if(!detailed)return result;
        String formula=chanceFormula(name);String special="";
        if(name.equals("Grim"))special="Execution chance = (0.5 + 0.05 × level) × power × (share of the target's HP missing after the hit)², at most 100%. Right now, before the target's HP: "+n((.5f+.05f*level)*power)+".\n\n";
        if(name.equals("Blazing"))special="Extra fire damage on a burning target = round(a depth-based roll × 0.67 × strength). If the hit sets it on fire, this uses 1 less strength.\n\n";
        if(name.equals("Kinetic"))special="Stored damage drops by max(2.5% of the stored amount, 0.1) each turn. The bonus shown rounds the stored amount up.\n\n";
        if(name.equals("Vorpal"))special="Bleeding amount = "+n(strength)+" × (2 + the hit's damage / 2), before Bleeding's first random cut and its later turns.\n\n";
        if(name.equals("Vampiric"))special="Healing = round(damage × 0.5 × "+n(strength)+"), then normal healing rules and the missing-HP limit apply.\n\n";
        if(name.equals("Venomous"))special="Each extra weapon level adds half a turn of Poison, before trigger strength. The base trigger chance doesn't go up with weapon level.\n\n";
        if(name.equals("Projecting")||name.equals("Crystal")||name.equals("Kinetic")||name.equals("Unstable"))special+="Weapon upgrades don't change this enchantment's power. They still raise the weapon's normal damage.\n\n";
        if(name.equals("Corrupting"))special="When strength is over 1.1 and an ally is made, it gets round(5 × (strength − 1)) turns of Adrenaline.\n\n";
        return "_"+name+" calculations_\nKnown enchantment power: "+n(power)+". Identified Arcana rings add their bonus, and Enraged Catalyst and active spells or abilities add theirs. Temporary bonuses can run out or get used up by an attack.\nLevel used = max(0, weapon level), right now "+level+". "+(formula.isEmpty()?"":"Base chance = "+formula+" = "+pct(base)+". Multiply by current power. The chance can't go over 100%. Power past that makes it stronger: strength = max(1, multiplied chance). With everything else the same, the next weapon level would give "+pct(chance(name,level+1,hero)*power)+" chance to trigger.\n\n")+special+result+"\n\nThis is damage before the target's defenses. Resistances, shields and the target's own rules still apply.";
    }
}
