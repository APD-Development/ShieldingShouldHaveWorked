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
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant;

/** Species rules and public hero values only; no triggering, destination search or random roll. */
public final class PlantExplanation {
    private PlantExplanation(){}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    public static String details(Class<? extends Plant> species,Hero hero){
        if(species==null||species==Plant.class)return "";
        String text;boolean warden=hero!=null&&hero.subClass==HeroSubClass.WARDEN;
        boolean liveFloor=hero!=null&&hero==Dungeon.hero&&Dungeon.level!=null;
        switch(species.getSimpleName()){
            case "Sungrass":text=warden?"For the Warden, it heals up to her max HP, 1 HP per turn. It heals over time, not all at once.":"Stores healing equal to the target's max HP, which only works while they stay on that spot. Each turn adds (40 + max HP) / 150 to the progress. Once it passes 1, the whole part heals and the rest carries over. Moving ends it, though the turn you move can still heal. Healing rules can change how much you get.";break;
            case "Earthroot":text=warden?"For your Warden, gives Barkskin of hero level + 5, right now "+(hero.lvl+5)+" points, which weakens every 5 turns. Each hit rolls from 0 up to Barkskin's strength to block.":"Gives armor equal to max HP that only works while you stay on that spot. Each hit on that tile blocks at most round down((scaling floor + 5) / 2) damage"+(liveFloor?", right now "+((Dungeon.scalingDepth()+5)/2)+" points":". The current number only shows during a run")+". Blocked damage uses it up. The last hit can still block the full per-hit limit, even if less is left. Moving ends it.";break;
            case "Blindweed":text=warden?"For your Warden, gives Invisibility for "+n(Invisibility.DURATION/2)+" turns. Actions that break invisibility still end it.":"Gives Blindness for "+n(Blindness.DURATION)+" and Cripple for "+n(Cripple.DURATION)+" turns. A monster that's hunting you can lose track and go back to wandering.";break;
            case "Firebloom":text="Starts a fire of strength 2 at the plant."+(warden?" Your Warden also gets Fire Imbue for "+n(FireImbue.DURATION*.3f)+" turns.":"");break;
            case "Icecap":text="Freezes the 3 × 3 tiles around the plant."+(warden?" Your Warden also gets Frost Imbue for "+n(FrostImbue.DURATION*.3f)+" turns.":"");break;
            case "Swiftthistle":text="Gives you a Time Bubble with 6 turns of free time, plus 1 for the step that set it off. Actions use that time while everything else waits. Attacks and other actions that break invisibility end it. Plants and traps you step on still wait until it ends."+(warden?" The Warden also gets 1 turn of Haste.":"");break;
            case "Starflower":text="Adds Bless for "+n(Bless.DURATION)+" turns."+(warden?" Your Warden also gains "+n(Recharging.DURATION)+" turns of wand Recharging. It can't go past full.":"");break;
            case "Fadeleaf":text="It teleports you, and can teleport monsters that can be moved."+(warden?" Where you can change floors, your Warden instead goes up to floor max(1, current floor − 1). Otherwise it teleports you somewhere on the same floor.":"");break;
            case "Mageroyal":text="Cures the same ailments as a Potion of Healing. It doesn't remove curses."+(warden?" Your Warden also gets immunity to harmful clouds for "+n(BlobImmunity.DURATION/2)+" turns.":"");break;
            case "Sorrowmoss":text="Gives Poison for 5 + round(2 × scaling floor / 3) turns"+(liveFloor?", right now "+(5+Math.round(2*Dungeon.scalingDepth()/3f)):". The current number only shows during a run")+". The longer the Poison, the more each turn of it hurts. Resistance applies, and a longer Poison replaces a shorter one."+(warden?" Your Warden also gets Toxic Imbue for "+n(ToxicImbue.DURATION*.3f)+" turns. Its Poison immunity can block that.":"");break;
            case "Stormvine":text=warden?"For your Warden, gives Levitation for "+n(Levitation.DURATION/2)+" turns.":"Gives Vertigo for "+n(Vertigo.DURATION)+" turns. You might walk the wrong way. Resistance applies.";break;
            case "Rotberry":text=warden?"For your Warden, gives Adrenaline Surge of +1 strength, which wears off after the normal "+n(AdrenalineSurge.DURATION)+" turns. It isn't permanent.":"Releases a strength-100 cloud of Toxic Gas. The gas spreads and thins out.";text+=" When it withers it drops one Rotberry seed. The lotus bonus doesn't apply.";break;
            case "BlandfruitBush":text="Drops one uncooked Blandfruit. You can't eat it raw. Cook it first. ";break;
            default:return "";
        }
        return "_Plant effect_\n"+text+" Planting uses the seed and takes a turn.";
    }
}
