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

import com.shatteredpixel.shatteredpixeldungeon.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.apd.ChaliceDamagePreview;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.*;

/** Reviewed artifact explanations, never an artifact use/recharge/proc. */
public final class ArtifactExplanation {
    private ArtifactExplanation(){}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    public static String summary(Artifact artifact){
        if(!artifact.isIdentified())return "";
        if(artifact.cursed){String curse=ArtifactEconomyExplanation.summary(artifact,Dungeon.hero);return curse.isEmpty()?"":"\n\n"+curse;}
        String effect="";
        if(artifact instanceof CapeOfThorns)effect="While it's active, it soaks up a random part of each hit. An attacker next to you takes that damage instead.";
        else if(artifact instanceof ChaliceOfBlood&&com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomHealingHooks.disabled())effect="Natural healing is off in this run's rules."+(artifact.level()<artifact.maximumUpgradeSteps()?" Pricking still costs health and upgrades the Chalice.":"");
        else if(artifact instanceof ChaliceOfBlood)effect="While you wear it, you heal _1 HP every "+n(10f-(1.33f+artifact.level()*.667f))+" turns_ before other healing. It doesn't heal you while you're starving.";
        else if(artifact instanceof HornOfPlenty){int nourishment=(int)(Hunger.STARVING/5f);if(Dungeon.isChallenged(Challenges.NO_FOOD))nourishment/=3;effect="Each charge refills _"+nourishment+" hunger_. Eat can use several charges, depending on how hungry you are and how much food is stored.";}
        if(artifact instanceof DriedRose)effect=RoseExplanation.summary((DriedRose)artifact);
        if(artifact instanceof CloakOfShadows)effect=CloakExplanation.summary((CloakOfShadows)artifact)+" "+ArtifactEconomyExplanation.summary(artifact,Dungeon.hero);
        if(artifact instanceof TalismanOfForesight)effect=TalismanExplanation.summary((TalismanOfForesight)artifact)+" "+ArtifactEconomyExplanation.summary(artifact,Dungeon.hero);
        if(effect.isEmpty())effect=ArtifactEconomyExplanation.summary(artifact,Dungeon.hero);
        if(effect.isEmpty())return "";
        if(Dungeon.hero!=null&&Dungeon.hero.buff(MagicImmune.class)!=null&&(artifact instanceof ChaliceOfBlood||artifact instanceof HornOfPlenty))effect="Magic immunity is blocking this artifact's normal activation and recharging. "+effect;
        return "\n\n"+effect;
    }
    public static String details(Artifact artifact){
        if(!artifact.isIdentified())return "Identify this artifact to see its exact stored amounts and upgrade math.";
        if(artifact.cursed)return ArtifactEconomyExplanation.details(artifact,Dungeon.hero);
        String state="";
        if(artifact.maximumCharges()>0)state=artifact.maximumCharges()==100?"Charge: _"+artifact.currentCharges()+"%_.\n\n":"Charges: _"+artifact.currentCharges()+"/"+artifact.maximumCharges()+"_.\n\n";
        if(artifact instanceof DriedRose)state="Summoning charge: _"+artifact.currentCharges()+"/"+artifact.maximumCharges()+"_. While your ghost is alive, its icon shows the ghost's health percentage.\n\n";
        int level=artifact.level();
        if(artifact instanceof CapeOfThorns)state+="_Charging and deflection_\nWhile it's inactive, it gains "+n(.5f+.05f*level)+" charge per point of damage you take: damage × (0.5 + 0.05 × level), rounded down. When it's full, the meter empties and it protects you for "+(10+level)+" turns, starting with the hit that filled it. Time left: "+BuffExplanation.turns(artifact.effectCountdown())+". Each hit can lose anywhere from none to all of its damage, and middle amounts are more likely. An attacker next to you takes the absorbed damage. Each upgrade adds 0.05 charge per damage and one more turn to each new activation.";
        else if(artifact instanceof ChaliceOfBlood)state+="_Healing and pricking_\nBase healing: one HP every 10 − (1.33 + 0.667 × level) = "+n(10f-(1.33f+level*.667f))+" turns. Each upgrade cuts 0.667 turn off that. Hunger, recharge bonuses and your run's healing rules still apply. "+(level<artifact.maximumUpgradeSteps()?"Your next prick can deal "+ChaliceDamagePreview.baseMin(level)+"-"+ChaliceDamagePreview.baseMax(level)+" damage before protection. Minimum = round up(3 + 2.5 × level²). Maximum = round down(7 + 3.5 × level²). Check the damage estimate on the confirmation before you prick. This can kill you.":"It's fully upgraded, so you can't prick it again.");
        else if(artifact instanceof HornOfPlenty)state+="_Food and recharge_\nEach charge restores a fifth of the hunger it takes to starve, rounded down. On Diet divides that by three. Snack uses one charge. Eat uses as many charges as it takes to bring your hunger down, and always at least one. Experience recharges the Horn at "+n((.25f+.125f*level)*5)+" charges per full hero level before recharge bonuses, up to its capacity. Formula: level progress × (0.25 + 0.125 × Horn level) × 5. Upgrades raise both this rate and the capacity.";
        if(artifact instanceof DriedRose)state+="\n\n"+RoseExplanation.details((DriedRose)artifact,Dungeon.hero);
        if(artifact instanceof CloakOfShadows)state+="\n\n"+CloakExplanation.details((CloakOfShadows)artifact,Dungeon.hero);
        if(artifact instanceof TalismanOfForesight)state+="\n\n"+TalismanExplanation.details((TalismanOfForesight)artifact);
        return (state+"\n\n"+ArtifactEconomyExplanation.details(artifact,Dungeon.hero)).trim();
    }
}
