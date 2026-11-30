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
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.*;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;

/** Staff on-hit rules; no target scans, proc calls or casting-level rolls. */
public final class StaffExplanation {
    private StaffExplanation() {}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    private static float probability(float value){return Float.isNaN(value)?0:Math.max(0,Math.min(1,value));}
    private static String chance(float low,float high){return n(100*probability(low))+(low==high?"":"-"+n(100*probability(high)))+"% per hit";}
    public static String details(MagesStaff staff,Wand wand,Hero hero){
        if(wand==null||hero==null)return "";
        if(!staff.levelKnown||!wand.levelKnown)return "Identify the staff's upgrades to see its on-hit math for its level.";
        int[] bounds=wand.previewEffectiveLevels();int low=bounds[0],high=bounds[1],staffLevel=staff.buffedLvl();
        float power=Wand.procChanceMultiplier(hero);
        String result="_Battlemage's imbued staff effect_\n"
            +(hero.subClass==HeroSubClass.BATTLEMAGE?"You're a Battlemage, so this applies. ":"Only the Battlemage gets this. ")
            +"Each staff hit gives the Battlemage's wand 0.5 charge if it isn't full. The wand effect below is on top of the staff's damage and enchantment. "
            +"Current staff level: "+staffLevel+"; imbued wand level: "+low+(low==high?"":" to "+high)+". "
            +"Staff effect power right now: "+n(power)+". It is 1 normally, or 1 + Empowered Strike rank / 2 while that strike is ready. Each effect uses it for its own chance, duration or amount. "
            +"When the trigger value is over 1, the chance stays at 100% and the extra makes it stronger: max(1, trigger value).";
        if(wand instanceof WandOfBlastWave)result+="\n\n_Blast Wave_\nA paralyzed target that hasn't been burst in the last three turns loses its Paralysis and takes an extra magic damage roll from 8 + 2 × wand level to 12 + 3 × wand level. Range right now: "+(8+2*low)+"-"+(12+3*high)+" damage. The roll is multiplied by staff effect power and rounded, before other damage rules. It always happens when a target qualifies. It isn't a random chance. It can't hit the same target again for three turns.";
        else if(wand instanceof WandOfCorrosion){int a=Math.max(0,low),b=Math.max(0,high);float q1=(a+1f)/(a+3f)*power,q2=(b+1f)/(b+3f)*power;result+="\n\n_Corrosion_\nTrigger value = (1 + max(0, wand level)) / (3 + max(0, wand level)) × staff effect power. Chance right now: "+chance(q1,q2)+". If it triggers, it causes Ooze for its normal duration × max(1, trigger value). Current duration: "+n(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Ooze.DURATION*Math.max(1,q1))+(q1==q2?"":"-"+n(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Ooze.DURATION*Math.max(1,q2)))+" turns. Extra strength makes it last longer, not hit harder. Longer Ooze already on the target is kept.";}
        else if(wand instanceof WandOfCorruption){int a=Math.max(0,low),b=Math.max(0,high);float q1=(a+1f)/(a+6f)*power,q2=(b+1f)/(b+6f)*power;result+="\n\n_Corruption_\nTrigger value = (1 + max(0, wand level)) / (6 + max(0, wand level)) × staff effect power. Chance right now: "+chance(q1,q2)+". Causes Amok for round((4 + 2 × max(0, wand level)) × max(1, trigger value)) turns. Current duration: "+Math.round((4+2*a)*Math.max(1,q1))+(q1==q2?"":"-"+Math.round((4+2*b)*Math.max(1,q2)))+" turns before resistance. Triggering it again keeps the longer one. They don't add.";}
        else if(wand instanceof WandOfDisintegration)result+="\n\n_Disintegration_\nAdds round(staff effect power) = "+Math.round(power)+" tiles to the staff's melee reach. It doesn't add damage. Other reach and target rules still apply. Extra reach doesn't let you see or hit through a solid wall.";
        else if(wand instanceof WandOfFireblast)result+="\n\n_Fireblast_\nIn the 3 × 3 area around the target, each tile with a burning creature adds 0.25 to the trigger value. A tile with fire but no burning creature adds 0.05 instead. Cap the total at 1, then multiply by staff effect power. The chance can't go over 100%. Strength = max(1, that final value). A burst can use up nearby Burning and fire to hit enemies for round(strength × a roll from 2 + 2 × wand level to 8 + 4 × wand level), before their defenses. The area damage needs fire on the floor. A burning creature alone can set it off but won't always cause area damage.";
        else if(wand instanceof WandOfFrost)result+="\n\n_Frost_\nThe target must already be Chilled. Trigger value = (round down(Chill turns left) − 1) / 9 × staff effect power. At 0 or below it can't trigger. At 1 or above it always does. If it triggers, it Freezes for round(normal Frost duration × max(1, trigger value)) turns. The freeze happens after the hit, so the hit doesn't break it. Immunity and other special rules still matter.";
        else if(wand instanceof WandOfLightning){result+="\n\n_Lightning_\nTrigger value = (wand level + 1) / (wand level + 4) × staff effect power. ";if(low==high)result+="Current activation: "+chance((low+1f)/(low+4f)*power,(low+1f)/(low+4f)*power)+". ";else result+="Wild Magic rolls this two ways, so no single chance is shown. ";result+="If it triggers, you get Lightning Charge for 10 × max(1, trigger value) turns. Getting it again keeps the longer one. While it lasts, this wand's lightning jumps one tile farther, and Lightning wand zaps don't hit charged characters.";}
        else if(wand instanceof WandOfLivingEarth)result+="\n\n_Living Earth_\nRock Armor gained = round(the hit's damage × 0.33 × staff effect power). With your current power, before rounding that's "+n(33f*power)+"% of the hit's damage. These are armor points that get used up, not a percent off every attack. If you have an Earth Guardian, this heals it instead, up to its max HP, and can raise its max. Otherwise it goes into Rock Armor, which holds up to twice (8 + 4 × its wand level). Rock Armor blocks up to half of each hit, rounded up, using up its points. You get a guardian at 8 + 4 × wand level points, checked on your next zap.";
        else if(wand instanceof WandOfMagicMissile)result+="\n\n_Magic Missile_\nEvery other wand you carry gets 0.5 × staff effect power = "+n(.5f*power)+" charge on the hit, up to full. The staff's own wand already got its charge. This adds charge. It doesn't speed up recharging.";
        else if(wand instanceof WandOfPrismaticLight)result+="\n\n_Prismatic Light_\nGives Cripple for round((1 + staff level) × staff effect power) = "+BuffExplanation.turns(Math.round((1+staffLevel)*power))+", before the target's resistance. This uses the staff level, not a boosted wand level. Triggering it again keeps the longer one. They don't add.";
        else if(wand instanceof WandOfRegrowth)result+="\n\n_Regrowth_\nNeeds grass, tall grass or furrowed grass under you or the target. Healing = round(damage dealt × (max(0, staff level) + 2) / (max(0, staff level) + 6) / 2), then multiplied by staff effect power and rounded again. Right now that first part is "+n(100*(Math.max(0,staffLevel)+2f)/(Math.max(0,staffLevel)+6f)/2f)+"% of the damage. The healing goes into herbal healing on your tile. It heals over time, not all at once, and healing modifiers and missing HP still matter. Moving off the tile ends it.";
        else if(wand instanceof WandOfTransfusion)result+="\n\n_Transfusion_\nThe target has to be charmed by you. Gives a Barrier of round(2 × (5 + wand level) × staff effect power) points, right now "+Math.round(2*(5+low)*power)+(low==high?"":"-"+Math.round(2*(5+high)*power))+" points. A stronger Barrier you already have is kept. Your next Transfusion zap on an ally or charmed enemy also costs no health. Zapping enemies doesn't use it up.";
        else if(wand instanceof WandOfWarding){int level=Math.max(0,staffLevel);float q=(level+1f)/(level+5f)*power;result+="\n\n_Warding_\nTrigger value = (1 + max(0, staff level)) / (5 + max(0, staff level)) × staff effect power. Chance right now: "+chance(q,q)+". If it triggers, every ward is repaired, using max(1, trigger value). Tier 2 repairs round(1 × trigger value) spent zap. Tier 3 repairs a random 1-2 times the trigger value, rounded. Sentry tiers 4, 5 and 6 instead heal round(9, 12 or 16 × trigger value) HP, limited by missing HP. Tier 1 has no repair amount. A higher staff level can also raise the ward's level before the repair. It's one roll for all of them.";}
        return result;
    }
}
