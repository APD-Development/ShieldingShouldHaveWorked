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
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Barrier;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Dewdrop;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;

/** Read-only resource explanation; never consumes dew or healing credit. */
public final class DewExplanation {
    private DewExplanation(){}
    public static String details(Item item, Hero hero){
        String text="_Dew and your Waterskin_\nDew restores health. A Waterskin stores up to "+Waterskin.capacity()+" drops. Dew you pick up goes into it while it has room. Drinking uses drops and takes "+ObfuscationExplanation.number(Waterskin.drinkingTime())+" turn. A full Waterskin can instead bless an Ankh. ";
        if(item instanceof Waterskin)text+="This Waterskin contains "+((Waterskin)item).storedDrops()+" of "+Waterskin.capacity()+" drops. ";
        text+="Each drop is worth 5% of max HP, before rounding, the missing-HP limit and other healing effects. It rounds several drops together, so the total can differ from rounding each drop on its own. With Shielding Dew, extra healing becomes Barrier, up to that talent's cap. Barrier you already have counts toward it. It doesn't raise max HP. ";
        if(hero!=null){
            int current=hero.buff(Barrier.class)==null?0:hero.buff(Barrier.class).shielding();
            text+="\n\n_Your current values_\nMaximum HP: "+hero.HT+" HP. One drop: "+Dewdrop.baseDewEffect(hero,1)+" HP. Five drops together: "+Dewdrop.baseDewEffect(hero,5)+" HP, before those limits. Shielding Dew cap: "+Dewdrop.shieldingDewCap(hero)+" Barrier points. Current Barrier: "+BuffExplanation.points(current)+". Other effects can change how much you actually heal. ";
        }else text+="Your own HP and shield numbers only show during a run. ";
        return text+="\n\n_Calculation and exceptions_\nBase value = round(max HP × 0.05 × drops used). Shielding Dew cap = round(maximum HP × 0.2 × trained talent rank). The Waterskin uses as many drops as it takes to heal you fully, rounded up, but no more than it holds. Vial of Blood can use fewer drops and heal over time. The Healing rule changes how much you actually get. Auto-collecting still follows your enemy-in-view and capacity settings.";
    }
}
