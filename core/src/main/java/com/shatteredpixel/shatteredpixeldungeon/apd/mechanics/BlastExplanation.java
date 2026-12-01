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
import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.mage.ElementalBlast;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.*;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;

/** Pure explanation of the blast's public staff type and selected talent ranks. */
public final class BlastExplanation {
    private BlastExplanation(){}
    private static String n(float x){return ObfuscationExplanation.number(x);}
    /** Existing normal description: public staff type and talents, never hidden levels or targets. */
    public static String summary(Hero hero){
        if(hero==null)return "";
        MagesStaff staff=hero.belongings.getItem(MagesStaff.class);
        if(staff==null||staff.wandClass()==null)return "";
        Class<? extends Wand> type=staff.wandClass();float power=1+.25f*hero.pointsInTalent(Talent.ELEMENTAL_POWER),factor=ElementalBlast.blastDamageFactor(type);
        String damage=Float.isFinite(factor)&&factor>0?"Base hit damage: _"+Math.round(15*power*factor)+"-"+Math.round(25*power*factor)+"_. ":"";
        String effect;
        if(type==WandOfMagicMissile.class)effect="Gives you _"+n(power*Recharging.DURATION/2)+" turns_ of wand recharging.";
        else if(type==WandOfLightning.class)effect="Electrifies water and paralyzes survivors for _"+n(power*Paralysis.DURATION/2)+" turns_.";
        else if(type==WandOfDisintegration.class)effect="Passes through walls.";
        else if(type==WandOfFireblast.class)effect="Sets creatures and grass on fire, opens doors and melts ice.";
        else if(type==WandOfCorrosion.class)effect="Inflicts _4 turns_ of corrosion, starting at _"+Math.round(6*power)+" damage_.";
        else if(type==WandOfBlastWave.class)effect="Pushes creatures outward. Obstacles can stop the push.";
        else if(type==WandOfLivingEarth.class)effect="Heals your Earth Guardian if the blast hits any creatures.";
        else if(type==WandOfFrost.class)effect="Puts out fires and freezes survivors for _"+n(power*Frost.DURATION)+" turns_.";
        else if(type==WandOfPrismaticLight.class)effect="Maps nearby terrain and reveals secrets, blinds creatures for _"+n(power*Blindness.DURATION/2)+" turns_, and grants _"+n(power*(Dungeon.isChallenged(Challenges.DARKNESS)?10:50))+" turns_ of Light.";
        else if(type==WandOfWarding.class)effect="Gives upgraded wards back spent zaps and heals sentries. Basic wards get nothing. This blast goes through walls.";
        else if(type==WandOfTransfusion.class)effect="Heals allies and charmed creatures by _"+Math.round(10*power)+" HP_, and extra healing becomes a shield. Other creatures are charmed for _"+n(power*Charm.DURATION/2)+" turns_, or take _"+Math.round(15*power)+"-"+Math.round(25*power)+" base damage_ if undead.";
        else if(type==WandOfCorruption.class)effect="Inflicts _"+n(power*5)+" turns_ of amok, making creatures attack each other.";
        else if(type==WandOfRegrowth.class)effect="Roots creatures for _"+n(power*Roots.DURATION)+" turns_. Each suitable plant-free tile has a _"+n(Math.min(100,33*power))+"%_ chance to grow tall grass.";
        else return "";
        return damage+effect+(type==WandOfWarding.class?"":" Its direct harmful effects don't hit allies.")
            +(type==WandOfFireblast.class||type==WandOfLightning.class?" Terrain hazards can still harm you and allies.":"");
    }
    public static String details(Hero hero){
        if(hero==null)return "";
        MagesStaff staff=hero.belongings.getItem(MagesStaff.class);
        if(staff==null||staff.wandClass()==null)return "\n\n_Elemental Blast_\nYou need an imbued Mage's Staff. The wand imbued into it picks the blast's effects. This doesn't check the staff's hidden upgrade level.";
        Class<? extends Wand> type=staff.wandClass();
        float power=1+.25f*hero.pointsInTalent(Talent.ELEMENTAL_POWER),factor=ElementalBlast.blastDamageFactor(type);
        int radius=4+hero.pointsInTalent(Talent.BLAST_RADIUS),barrier=hero.pointsInTalent(Talent.REACTIVE_BARRIER);
        String result="\n\n_Elemental Blast area and power_\nThe imbued "+Messages.get(type,"name")+" picks this blast. It hits a full circle with radius 4 + Blast Radius rank = "+radius+" tiles, and obstacles can block it. Disintegration and Warding blasts go through walls. The others don't. Casting takes one turn. Effect power = 1 + 0.25 × Elemental Power rank = "+n(power)+". It comes from the talent, not from upgrading a wand.";
        if(Float.isFinite(factor))result+="\nDirect hit damage = round(a 15-25 roll × effect power × this wand's multiplier "+n(factor)+"). Right now that's "+Math.round(15*power*factor)+"-"+Math.round(25*power*factor)+" damage, before the usual attack and target rules. Its effects can still hurt even when it does no direct damage.";
        if(type==WandOfMagicMissile.class)result+="\nGives you "+n(power*Recharging.DURATION/2)+" turns of Recharging. That's turns, not wand charges.";
        else if(type==WandOfLightning.class)result+="\nWater tiles become electrified. A surviving enemy gets "+n(power*Paralysis.DURATION/2)+" turns of Paralysis. Electricity follows its normal area and damage rules.";
        else if(type==WandOfFireblast.class)result+="\nOpens doors, melts ice, sets grass on fire and tries to set surviving enemies on fire. Burning uses its normal duration and damage rules.";
        else if(type==WandOfCorrosion.class)result+="\nSurviving enemies get Corrosion for four turns, starting at round(6 × effect power) = "+Math.round(6*power)+" damage.";
        else if(type==WandOfBlastWave.class)result+="\nEnemies are knocked back. Push strength = round down((radius + 1 − round down(straight-line distance in tiles)) × effect power). Walls and heavy targets can stop the push short.";
        else if(type==WandOfLivingEarth.class)result+="\nIf it hits anything, your Earth Guardian heals round(effect power × creatures hit × 5) HP, up to its max. It doesn't make new guardians.";
        else if(type==WandOfFrost.class)result+="\nPuts out fire in the blast, removes Burning from you, and gives surviving enemies "+n(power*Frost.DURATION)+" turns of Frost before their normal resistance and freezing rules.";
        else if(type==WandOfPrismaticLight.class)result+="\nMaps the area around the blast and reveals secrets there. Surviving enemies get "+n(power*Blindness.DURATION/2)+" turns of Blindness. You get "+n(power*(Dungeon.isChallenged(Challenges.DARKNESS)?10:50))+" turns of Light under your current challenges.";
        else if(type==WandOfWarding.class)result+="\nTier 2 wards get back round(effect power) zaps. Tier 3 wards get back round(a 1-2 roll × effect power). Tier 1 wards get nothing. Tier 4, 5 and 6 sentries heal round(9, 12 or 16 × effect power) HP, up to their max HP. It doesn't make new wards.";
        else if(type==WandOfTransfusion.class)result+="\nAllies and charmed characters heal round(10 × effect power) = "+Math.round(10*power)+" HP, and any extra becomes Barrier. Other living targets are charmed by you for "+n(power*Charm.DURATION/2)+" turns. Other undead take a 15-25 roll scaled by effect power instead.";
        else if(type==WandOfCorruption.class)result+="\nSurviving enemies get "+n(power*5)+" turns of Amok. It wears off.";
        else if(type==WandOfRegrowth.class)result+="\nEach plant-free tile has a "+n(Math.min(100,33*power))+"% chance to grow tall grass (0.33 × effect power). Targets that aren't your allies get "+n(power*Roots.DURATION)+" turns of Roots. Terrain, plants and target rules still apply.";
        result+="\nReactive Barrier at rank "+barrier+" gives round(min(4 + rank, characters affected) × 2.5 × rank) shield points, if you've learned it and the blast affected anyone. Each blast effect counts characters in its own way, so the count isn't just how many took damage. If you already have a stronger Barrier, you keep it. This screen can't know how many characters a blast will affect.";
        return result;
    }
}
