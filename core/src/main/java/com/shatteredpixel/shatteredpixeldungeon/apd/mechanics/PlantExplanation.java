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
            case "Sungrass":text=warden?"For the Warden, it heals up to her max HP, 1 HP per turn. Healing uses its existing stronger-pool/rate merge, healing modifiers and missing-health limit; this is not an immediate full heal.":"Adds the recipient's maximum HP to a location-bound herbal healing pool. Each one-unit update adds (40 + maximum HP) / 150 toward a request; only progress strictly greater than one spends its whole-number part and retains the fraction. Moving ends the effect, although that detecting update can finish its healing step. Healing rules can change how much you get.";break;
            case "Earthroot":text=warden?"For your Warden, offers Barkskin strength hero level + 5, currently "+(hero.lvl+5)+" damage-blocking points, with a five-unit decay interval. Barkskin uses its existing conditional replacement rule and random protection roll; the strength is not a flat block on every hit.":"Gives armor equal to max HP that only works while you stay on that spot. Each hit on that tile blocks at most floor((scaling floor + 5) / 2) damage points"+(liveFloor?", currently "+((Dungeon.scalingDepth()+5)/2)+" points":"; a current floor result requires an active run")+". The blocked amount spends the reserve; the final hit can use the full per-hit limit even if less reserve remains. Moving prevents further absorption.";break;
            case "Blindweed":text=warden?"For your Warden, offers Invisibility for "+n(Invisibility.DURATION/2)+" scheduled turns, with normal invisibility-breaking actions.":"Offers Blindness for "+n(Blindness.DURATION)+" and Cripple for "+n(Cripple.DURATION)+" scheduled units. A hunting monster can return to wandering and be beckoned to a normal destination. Resistance and reapplication still apply; it does not guarantee an enemy forgets every later stimulus.";break;
            case "Firebloom":text="Creates 2 units of attributed fire-cloud volume at the plant. This is not two damage points or a guaranteed two-turn burn; flammability, exposure and Burning rules apply."+(warden?" Your Warden also receives Fire Imbue with a duration input of "+n(FireImbue.DURATION*.3f)+" scheduled units through its existing replacement path.":"");break;
            case "Icecap":text="Freezes the 3 × 3 tiles around the plant."+(warden?" Your Warden also receives Frost Imbue for "+n(FrostImbue.DURATION*.3f)+" scheduled units.":"");break;
            case "Swiftthistle":text="Resets Time Bubble to a six-unit action-time allowance plus one unit for the triggering action. Actions use up that time instead of passing normally. Attacks and other invisibility-dispelling actions end it; queued plant/trap presses keep their normal deferred handling."+(warden?" The Warden also gets 1 turn of Haste.":"");break;
            case "Starflower":text="Adds Bless for "+n(Bless.DURATION)+" scheduled units, using Bless's ordinary accuracy/evasion effects rather than fixed extra damage."+(warden?" Your Warden also gains "+n(Recharging.DURATION)+" scheduled units of wand Recharging through its additive path; charges still have capacity limits.":"");break;
            case "Fadeleaf":text="A hero uses the ordinary legal teleport handling; an eligible non-immovable monster can also be teleported."+(warden?" Where inter-floor travel is permitted, your Warden instead returns to main-branch floor max(1, current floor − 1), using the normal transition/arrival rules. Otherwise it teleports you somewhere on the same floor.":"");break;
            case "Mageroyal":text="Applies the Healing potion's ailment-cure list. It doesn't remove curses."+(warden?" Your Warden also receives environmental-cloud immunity for "+n(BlobImmunity.DURATION/2)+" scheduled units.":"");break;
            case "Sorrowmoss":text="Offers Poison for 5 + round(2 × scaling floor / 3) turns"+(liveFloor?", currently "+(5+Math.round(2*Dungeon.scalingDepth()/3f)):"; a current floor result requires an active run")+". That duration also controls the changing Poison tick damage; it is not guaranteed total HP lost. Poison keeps its resistance, attribution and stronger-duration merge."+(warden?" Your Warden also receives Toxic Imbue with a duration input of "+n(ToxicImbue.DURATION*.3f)+" scheduled units through its existing replacement path; its Poison immunity can prevent that negative effect.":"");break;
            case "Stormvine":text=warden?"For your Warden, offers Levitation for "+n(Levitation.DURATION/2)+" scheduled units, using normal flying and ground-hazard rules.":"Offers Vertigo for "+n(Vertigo.DURATION)+" scheduled units. Supported movement can go in an unintended direction; this is not a damage bonus or a fixed chance to miss attacks. Resistance and reapplication apply.";break;
            case "Rotberry":text=warden?"For your Warden, resets Adrenaline Surge to one added strength point, with its ordinary "+n(AdrenalineSurge.DURATION)+"-unit weakening interval. It isn't permanent.":"Creates 100 units of attributed Toxic Gas volume. Volume is not 100 damage points or a guaranteed 100-turn poison; spread, exposure and immunity determine its effects.";text+=" When it withers it drops one Rotberry seed. The lotus bonus doesn't apply.";break;
            case "BlandfruitBush":text="Drops one uncooked Blandfruit through the normal floor-drop action. Raw fruit cannot be eaten; cooking creates the separate food/potion effect. ";break;
            default:return "";
        }
        return "_Plant effect and units_\n"+text+" Planting consumes a seed and its ordinary action time; discovering or inspecting a seed does not activate it.";
    }
}
