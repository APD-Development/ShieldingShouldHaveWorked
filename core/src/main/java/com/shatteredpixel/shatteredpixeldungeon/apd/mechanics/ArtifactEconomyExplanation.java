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
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.*;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.*;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.apd.qol.RingItemEffects;

/** Describes existing resource rules. Never ticks a charger, discovers traps, finds ghosts or spends a charge. */
public final class ArtifactEconomyExplanation {
    private ArtifactEconomyExplanation(){}
    private static String n(float x){return ObfuscationExplanation.number(x);}
    public static float baseGain(Artifact item){
        if(!item.isIdentified())return Float.NaN;
        int level=item.level(),missing=item.maximumCharges()-item.currentCharges();
        if(item instanceof AlchemistsToolkit)return 2+level;
        if(item instanceof HornOfPlenty)return (.25f+.125f*level)*5;
        if(item instanceof MasterThievesArmband)return 3+.15f*level;
        if(item instanceof SandalsOfNature)return (3f+2*level)/6f;
        if(item instanceof CloakOfShadows||item instanceof HolyTome){float adjusted=missing;if(level>7)adjusted+=5*(level-7)/3f;return 1/(45-adjusted);}
        if(item instanceof TimekeepersHourglass)return 1/(90f-missing*3f);
        if(item instanceof UnstableSpellbook)return 1/(120f-missing*5f);
        if(item instanceof SkeletonKey)return 1/(120f-missing*7.5f);
        if(item instanceof LloydsBeacon)return 1/(100f-missing*10f);
        if(item instanceof TalismanOfForesight)return .05f+level*.005f;
        if(item instanceof DriedRose)return 1/5f;
        if(item instanceof EtherealChains)return 1/(40f-(5+2*level-item.currentCharges())*2f);
        return Float.NaN;
    }
    private static float rechargeFactor(Hero hero){
        Integer energy=RingItemEffects.knownBonus(hero,RingOfEnergy.class,true);if(energy==null)return Float.NaN;
        float factor=RingOfEnergy.ringChargeMultiplier(energy);
        if(hero.heroClass!=HeroClass.ROGUE&&hero.hasTalent(Talent.LIGHT_CLOAK))factor*=1+.2f*hero.pointsInTalent(Talent.LIGHT_CLOAK)/3f;
        return factor;
    }
    public static float knownGain(Artifact item,Hero hero){
        float base=baseGain(item);if(item instanceof LloydsBeacon)return base;
        float result=base*rechargeFactor(hero);
        if(hero!=null&&!item.isEquipped(hero)){
            if(item instanceof CloakOfShadows)result*=.75f*hero.pointsInTalent(Talent.LIGHT_CLOAK)/3f;
            if(item instanceof HolyTome)result*=.75f*hero.pointsInTalent(Talent.LIGHT_READING)/3f;
        }
        return result;
    }
    private static String units(Artifact item){
        if(item instanceof AlchemistsToolkit)return "energy points per full hero level of experience";
        if(item instanceof HornOfPlenty||item instanceof MasterThievesArmband)return "charges per full hero level of experience";
        if(item instanceof SandalsOfNature)return "meter points per grass tile trampled";
        if(item instanceof TalismanOfForesight||item instanceof DriedRose)return "meter points per turn of normal recharging";
        return "charge per turn of normal recharging";
    }
    public static String summary(Artifact item,Hero hero){
        if(!item.isIdentified())return "";
        if(item.cursed){
            if(item instanceof CloakOfShadows||item instanceof HolyTome||item instanceof LloydsBeacon||item instanceof CapeOfThorns)
                return com.shatteredpixel.shatteredpixeldungeon.messages.Messages.get(item,"desc_cursed");
            // These individually reviewed artifacts already explain their curse in their worn description.
            if(item instanceof TimekeepersHourglass||item instanceof UnstableSpellbook||item instanceof MasterThievesArmband||item instanceof SandalsOfNature
                    ||item instanceof DriedRose||item instanceof EtherealChains||item instanceof HornOfPlenty||item instanceof ChaliceOfBlood||item instanceof TalismanOfForesight
                    ||item instanceof AlchemistsToolkit||item instanceof SkeletonKey)
                return item.isEquipped(hero)?"":com.shatteredpixel.shatteredpixeldungeon.messages.Messages.get(item,"desc_cursed");
            return cursed(item);
        }
        float base=baseGain(item),known=knownGain(item,hero);if(!Float.isFinite(base)||base<=0)return "";
        if(hero!=null&&hero.buff(MagicImmune.class)!=null&&!(item instanceof LloydsBeacon))return "It can't recharge while you're immune to magic.";
        if(item instanceof EtherealChains&&item.currentCharges()>=5+2*item.level())return "Natural recharge stops at _"+(5+2*item.level())+" charges_. Gaining experience can add more.";
        if(item.maximumCharges()>0&&item.currentCharges()>=item.maximumCharges())return "Fully charged: _"+item.currentCharges()+"/"+item.maximumCharges()+"_.";
        float gain=Float.isFinite(known)?known:base;
        if(gain<=0)return "Equip this artifact to recharge it.";
        String qualifier=Float.isFinite(known)?"":" before ring bonuses";
        String value=com.shatteredpixel.shatteredpixeldungeon.messages.Messages.decimalFormat("0.##",gain);
        if(item instanceof AlchemistsToolkit)return "Each full level of experience gives _"+value+" energy_"+qualifier+".";
        if(item instanceof HornOfPlenty||item instanceof MasterThievesArmband)return "Each full level of experience gives _"+value+("1".equals(value)?" charge_":" charges_")+qualifier+".";
        if(item instanceof SandalsOfNature)return "Trampling tall grass restores _"+value+"% charge_"+qualifier+".";
        String time=com.shatteredpixel.shatteredpixeldungeon.messages.Messages.decimalFormat("0.##",1f/gain);
        String recharge="At the current charge, restores _"+(item instanceof TalismanOfForesight||item instanceof DriedRose?"1% charge":"1 charge")+"_ in about _"+time+("1".equals(time)?" turn_":" turns_")+qualifier+" while it's recharging.";
        if(item instanceof EtherealChains)recharge+=" Natural recharge stops at _"+(5+2*item.level())+" charges_. Experience can add more.";
        return recharge;
    }
    private static String cursed(Artifact item){
        if(item instanceof CloakOfShadows||item instanceof HolyTome||item instanceof TalismanOfForesight
                ||item instanceof AlchemistsToolkit||item instanceof SkeletonKey||item instanceof LloydsBeacon)
            return com.shatteredpixel.shatteredpixeldungeon.messages.Messages.get(item,"desc_cursed");
        if(item instanceof DriedRose)return "While this cursed Rose is equipped, each normal turn has a 1% chance to spawn a wraith on an open tile next to you, if there is one. It doesn't recharge normally.";
        if(item instanceof EtherealChains)return "While the cursed Chains are equipped, each turn has a 1% chance to Cripple you for 10 turns. They don't charge normally.";
        if(item instanceof TimekeepersHourglass)return "While this cursed Hourglass is equipped, each normal turn has a 10% chance to cost you an extra turn. Slow and Haste change how long that turn is. It doesn't recharge normally.";
        if(item instanceof MasterThievesArmband)return "While this cursed Armband is equipped and you have gold, each normal turn has a 20% chance to take one gold coin. It can't take you below 0 gold. You can't steal with it, and it doesn't charge.";
        if(item instanceof HornOfPlenty)return "While cursed, food fills you 0.67x as much, after On Diet. This lowers how much food fills you, not how long eating takes. The Horn doesn't charge normally.";
        if(item instanceof SandalsOfNature)return "While the cursed footwear's Naturalism is active, trampled grass doesn't drop its usual seeds, runestones or dew. Berries and talent drops still happen. The footwear doesn't charge normally.";
        if(item instanceof ChaliceOfBlood)return "A cursed Chalice multiplies the healing delay by 1.5, so natural healing takes 50% longer. Other hunger, regeneration and healing rules still apply. You can't prick yourself with it, and artifact recharging doesn't heal you through it.";
        if(item instanceof UnstableSpellbook)return "While cursed, you can only read Remove Curse and Anti-magic scrolls. Other reading limits still apply. You can't read from the Spellbook, add scrolls to it, or recharge it normally.";
        if(item instanceof CapeOfThorns)return "The curse binds the Cape to you while it is worn. Its damage storage and deflection still work normally.";
        return "This artifact is cursed. While cursed, none of its normal benefits are active.";
    }
    public static String details(Artifact item,Hero hero){
        if(!item.isIdentified())return "";if(item.cursed)return cursed(item);
        int level=item.level(),missing=item.maximumCharges()-item.currentCharges();String extra="";
        if(item instanceof AlchemistsToolkit)extra="Stores "+item.currentCharges()+" alchemy energy. A full hero-level of experience provides 2 + Toolkit level = "+(2+level)+" energy before recharge bonuses. Energize spends 6 energy per upgrade, up to +10.\n\n"+(level==10?"It's fully upgraded. It's ready on its next warm-up check.":"Equipping starts a warm-up. Once it's set up, a full warm-up takes (10 − Toolkit level)² = "+((10-level)*(10-level))+((10-level)*(10-level)==1?" turn":" turns")+" at this level. Partial warm-up progress is kept if you upgrade it. The icon's percentage shows warm-up progress, not stored energy.");
        else if(item instanceof EtherealChains)extra="Natural recharge fills up to "+(5+2*level)+" charges (5 + 2 × growth). Below that limit, base gain = 1 / (40 − 2 × missing charges) per turn. A full hero level of experience adds 6 charges. Above the natural limit, that gain is multiplied by limit / current charges. Recharge effects stop working at twice the natural recharge limit, but one big boost that starts just below it can go past that.";
        else if(item instanceof CloakOfShadows||item instanceof HolyTome)extra="Base turns per new charge = 45 − missing whole charges − extra high-level bonus, where the extra bonus is 5 × (upgrade steps − 7) / 3 once you're past 7 upgrade steps, and 0 before that. Current base interval: "+n(1/baseGain(item))+" turns. Recharge bonuses shorten this by dividing it. "+(item instanceof CloakOfShadows?"The Cloak passively recharges only when not cloaked. When it's not worn, Light Cloak lets it charge at 0.75 × talent rank / 3 of the normal rate. Invisibility normally uses a charge every 4 turns and can end early if you attack or use magic.":"When it's not worn, Light Reading lets it charge at 0.75 × talent rank / 3 of the normal rate. Each spell has its own requirements, charge cost and effect. Recharging doesn't lower those costs.");
        else if(item instanceof TimekeepersHourglass)extra="Natural recharge takes 90 − 3 × missing charges = "+n(90f-3*missing)+" turns per charge before recharge bonuses.\n\n_Stasis_\nSpends up to 2 charges for 5 turns each. You can't act or be hurt while everything else keeps going.\n\n_Time Freeze_\nEach charge pays for 2 turns of your actions. Partial time carries over between actions. Faster actions fit more uses into that time. Attacking or using magic ends it early. Traps and plants stepped on during the freeze activate when it ends.";
        else if(item instanceof UnstableSpellbook)extra="Natural recharge takes 120 − 5 × missing charges = "+n(120f-5*missing)+" turns per charge before recharge bonuses. A regular reading costs 1 charge and rolls a random scroll effect, never Transmutation. If that type has been added, you can spend 1 more charge to choose its exotic effect instead. Adding a scroll it asks for uses up that scroll, takes 2 turns and upgrades the book.";
        else if(item instanceof SkeletonKey)extra="Base turns per passive charge = 120 − 7.5 × missing charges = "+n(120f-7.5f*missing)+" turns before recharge bonuses.";
        else if(item instanceof LloydsBeacon)extra="Base turns per passive charge = 100 − 10 × missing charges = "+n(100f-10*missing)+" turns. Ring of Energy doesn't affect this. Returning to your mark and teleporting (aimed or random) have their own rules for where you land and what it costs. Charging doesn't let you return somewhere you normally couldn't.";
        else if(item instanceof TalismanOfForesight)extra="Passive recharge = 0.05 + 0.005 × upgrade level = "+n(.05f+.005f*level)+" percentage points per turn before recharge bonuses, while it's not cursed and you can regenerate normally. Its 100% meter is charge, not a chance to detect a secret.";
        else if(item instanceof SandalsOfNature)extra="Each grass trample gives (3 + 2 × growth steps) / 6 = "+n((3f+2*level)/6)+" base meter points before recharge bonuses. These are growth steps, currently "+level+" / "+item.maximumUpgradeSteps()+", not the +level shown. Feeding it 3 + 3 × growth different seed types makes it grow, up to max. Each seed's ability shows its own meter cost and target limit. Extra seed and dew drops from grass come from Naturalism.";
        else if(item instanceof MasterThievesArmband)extra="_Enemy theft_\nCosts 1 charge and no time. Blinds and cripples for "+(3+level/2)+" turns, or "+(5+level/2)+" when the enemy is unaware. Loot chance = the enemy's usual loot chance × "+n(1+.1f*level)+", or 0.5 higher when the enemy is unaware. Each enemy only rolls once, and enemies far below your level may drop nothing.\n\n_Shop theft_\nEach charge covers "+n(10+level/2f)+" gold of the item's base value: 10 + level / 2. It uses just enough charges to cover that value, if you have them. Success chance = min(100%, charges used × value per charge / item value × 100%). Charges are spent only on success. Check the shop's chance before stealing. Failure makes the shopkeeper flee.";
        else if(item instanceof DriedRose)extra="With no ghost out, it charges 0.2 points per turn toward 100. With the ghost out, it heals the ghost by its max HP / 500 each turn instead. It doesn't do both at once. Petals and the ghost's gear change other stats, not this meter rate. Whole points are added once progress goes past 1, so landing exactly on 1 can wait a turn.";
        else if(item instanceof CapeOfThorns)extra="Artifact recharging from other sources adds round(4 × power) meter points while the ghost isn't out.";
        else if(item instanceof ChaliceOfBlood)extra="Artifact recharging effects heal 5 × power / the current healing delay. It doesn't work while starving.";
        String external="";
        if(item instanceof AlchemistsToolkit)external="0.25 alchemy energy";
        else if(item instanceof CloakOfShadows||item instanceof HolyTome||item instanceof HornOfPlenty||item instanceof TimekeepersHourglass||item instanceof LloydsBeacon)external="0.25 charge";
        else if(item instanceof UnstableSpellbook||item instanceof MasterThievesArmband)external="0.1 charge";
        else if(item instanceof SkeletonKey)external="0.133 charge";
        else if(item instanceof EtherealChains)external="0.5 charge";
        else if(item instanceof SandalsOfNature||item instanceof TalismanOfForesight)external="2% charge";
        else if(item instanceof DriedRose)external="4% charge without a summoned ghost. Otherwise, "+n(1+level/3f)+" × recharge power HP for the ghost, rounded and limited by its missing health";
        if(!external.isEmpty())extra+="\n\nRecharge effects add "+external+" per point of recharge power.";
        if(item instanceof CloakOfShadows||item instanceof HolyTome)extra+=" The unworn "+(item instanceof CloakOfShadows?"Light Cloak":"Light Reading")+" modifier also applies.";
        String growth=item.maximumUpgradeSteps()==10?"":"\n\nGrowth: "+level+" of "+item.maximumUpgradeSteps()+", shown as +"+item.visiblyUpgraded()+". These formulas use that growth number.";
        return ("_How it charges_\n"+summary(item,hero)+"\n\n"+extra+growth).trim();
    }
}
