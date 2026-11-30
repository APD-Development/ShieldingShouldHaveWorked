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
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.curses.Wayward;
import com.shatteredpixel.shatteredpixeldungeon.apd.ArcanaInfoDisplay;
import com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomResourceHooks;

/** Known curses only. Private heat counters, unknown curse identities and hidden levels stay hidden. */
public final class CurseExplanation {
    private CurseExplanation(){}
    private static String n(float x){return ObfuscationExplanation.number(x);}
    private static String pct(float x){return n(100*Math.max(0,Math.min(1,x)))+"%";}
    private static String chance(float base,float power,boolean detailed){return "Current chance: "+pct(base*power)+" on a hit. "+(detailed?"Base chance "+pct(base)+" × known effect power "+n(power)+", up to 100%. Not every curse gets stronger once it always triggers. ":"");}
    public static String weapon(Weapon weapon,Hero hero,boolean detailed){
        if(weapon.enchantment==null||!weapon.enchantment.curse()||!weapon.cursedKnown||!weapon.enchantment.getClass().getPackage().getName().equals(Wayward.class.getPackage().getName()))return "";
        if(hero!=null&&(!weapon.hasEnchant(weapon.enchantment.getClass(),hero)||hero.buff(MagicImmune.class)!=null))return "This curse is switched off or overridden right now.";
        float power=EnchantmentExplanation.knownPower(hero);if(!Float.isFinite(power))return "Combined curse values aren't shown until every bonus that affects them is identified.";
        String name=weapon.enchantment.getClass().getSimpleName(),effect;float base;
        switch(name){
            case "Annoying":base=1/20f;effect="Alerts monsters on the floor to the attacker and breaks invisibility.";break;
            case "Dazzling":base=1/10f;effect="Anyone who can see the target can be blinded. The attacker gets "+n(Blindness.DURATION)+" turns of Blindness. Others who see it get half that, before resistance. It can hit allies.";break;
            case "Displacing":base=1/12f;effect="Can teleport the target somewhere random, if it can be moved and there's somewhere to send it. A hunting monster that teleports away stops chasing you.";break;
            case "Friendly":base=1/10f;effect="Can charm the attacker and target to each other: "+n(Charm.DURATION)+" turns for the attacker, half that for the target, before resistance. It deals no damage to someone who already has the attacker charmed.";break;
            case "Polarized":base=.5f;effect="When the curse triggers, the hit deals 1.5x damage, rounded. Otherwise it deals no damage. More power changes how often it triggers, not the 1.5x damage.";if(detailed)effect+=" Before rounding, armor and later effects, the average is 1.5 × the trigger chance (at most 100%) = "+n(1.5f*Math.max(0,Math.min(1,base*power)))+".";break;
            case "Pressurized":base=1/8f;effect="Triggers a geyser at the struck target. The geyser's damage, water and knockback work as usual. On a melee hit, the knockback in the middle pushes away from the attacker.";break;
            case "Sacrificial":{
                base=1/10f;float input=hero==null||hero.HT<=0?0:(float)Math.pow(hero.HP/(float)hero.HT,2)*hero.HT/8f;
                return "Chance to make you bleed: "+pct(Math.max(0,Math.min(1,base*power))*Math.max(0,Math.min(1,input)))+" per hit at your current HP. The more HP you have, the more likely it is and the harder you bleed."+(detailed?"\n\nFirst roll chance = 0.1 × power, capped at 100%. Second roll chance = min(1, (current HP / maximum HP)² × maximum HP / 8), currently "+pct(input)+". Both rolls must pass. If both pass, you start Bleeding at max(1, that second-check amount), currently "+n(Math.max(1,input))+" points. Bleeding then takes its usual random cut and gets weaker each turn. Weapon upgrades don't change this curse.":"");
            }
            case "Wayward":base=.25f;effect="Can apply a "+n(Wayward.WaywardBuff.DURATION)+"-turn accuracy penalty. With a Wayward weapon, its accuracy is divided by 5. The next trigger removes Wayward instead of rolling again.";if(hero!=null&&hero.buff(Wayward.WaywardBuff.class)!=null)return "Wayward is active: this weapon has one fifth of its normal accuracy. The next trigger removes it instead of rolling again. "+(detailed?effect:"");break;
            case "Wondrous":base=1/8f;effect="Picks a random cursed wand effect. It can help or hurt, and Wondrous Resin can limit which effects come up. Each effect has its own damage and duration.";break;
            case "Explosive":return "It uses a hidden meter, not a set chance per hit. Each trigger lowers the meter by a random amount. The heat warnings give a rough idea, not an exact count. Explosions can harm the wielder and others nearby."+(detailed?"\n\nMeter loss = round(a random whole number from 0 to 10 × known effect power). Effect power right now: "+n(power)+". You get warnings before it blows up. A blast refills the meter by 100. If it's a thrown weapon, exploding can also use up extra durability. The warnings don't say exactly how many hits you have left.":"");
            default:return "";
        }
        return chance(base,power,detailed)+effect+(detailed?"\n\nWeapon upgrades don't change these chances.":"");
    }
    public static String armor(Armor armor,Hero hero,boolean detailed){
        if(armor.glyph==null||!armor.glyph.curse()||!armor.cursedKnown||!armor.glyph.getClass().getPackage().getName().equals(com.shatteredpixel.shatteredpixeldungeon.items.armor.curses.Bulk.class.getPackage().getName()))return "";
        if(hero!=null&&(!armor.hasGlyph(armor.glyph.getClass(),hero)||hero.buff(MagicImmune.class)!=null))return "This curse is switched off or overridden right now.";
        float power=ArcanaInfoDisplay.knownArcanaPower(hero);if(Float.isFinite(power))power+=ObfuscationExplanation.aura(hero);if(!Float.isFinite(power))return "Combined curse values aren't shown until every bonus that affects them is identified.";
        String name=armor.glyph.getClass().getSimpleName(),effect;float base;
        switch(name){
            case "Bulk":if(armor.levelKnown&&armor.buffedLvl()<0)return "This curse does nothing at your armor's current level.";return "While you're standing in a doorway, your movement speed is "+n(power/3f)+" before other movement effects. A smaller rate makes each step take longer. It doesn't slow your attacks."+(detailed?"\n\nDoor-tile movement rate = power / 3. Movement time is divided by this number. Armor level doesn't change the rate, but it only works at level 0 or higher.":"");
            case "AntiEntropy":base=1/8f;effect="Freezes the 8 tiles around you and can set you on fire for 4 turns unless you're in water.";break;
            case "Corrosion":base=1/10f;effect="Puts Ooze on everyone on your tile and the 8 around it, allies too, for "+n(Ooze.DURATION/2)+" turns before resistance. This is Ooze, not Corrosion. Water washes it off.";break;
            case "Displacement":base=1/20f;effect="Tries to teleport you and blocks the hit, even if there's nowhere to go.";break;
            case "Metabolism":{
                base=1/6f;int preliminary=hero==null?0:Math.max(0,Math.min((int)Hunger.STARVING/100,hero.HT-hero.HP));float foodCost=CustomResourceHooks.hungerAdvance(preliminary*10);
                effect="Can use up food to heal you when you're missing HP and not starving. Right now the base heal is "+preliminary+" HP and it costs "+n(foodCost)+" hunger, with your current hunger rules. Healing rules can change how much you actually get.";
                if(detailed)effect+=" Amount = min(round down(starvation threshold / 100), missing HP). Cost = that amount × 10 hunger, scaled by the hunger rule. The healing rule applies to round down(starvation threshold / 100) on its own, capped by missing HP.";break;
            }
            case "Multiplicity":base=1/20f;effect="If there's an open tile next to you, it can make a mirror image of you or a monster. On a hero it's 50/50 which one. It won't copy a boss, NPC or similar attacker. You get a normal monster for that floor instead. No room, or a large creature that doesn't fit, can stop it.";break;
            case "Overgrowth":base=1/20f;effect="Sets off a random plant effect on you. The Warden's usual plant bonuses don't apply to this. The plant works as it normally does.";break;
            case "Stench":base=1/8f;effect="Creates toxic gas around you. The gas spreads and thins out.";if(detailed)effect+=" Each burst adds 250 gas, which spreads and fades like normal gas.";break;
            default:return "";
        }
        return chance(base,power,detailed)+effect+(detailed?"\n\nArmor upgrades don't change these chances. Known Arcana and your current protective aura change its power. Immunities and terrain still apply.":"");
    }
}
