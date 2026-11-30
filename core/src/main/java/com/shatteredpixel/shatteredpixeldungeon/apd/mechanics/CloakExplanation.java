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
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;

/** Public known-item state only. Does not activate, tick, recharge or upgrade a Cloak. */
public final class CloakExplanation {
    private CloakExplanation() {}
    public static int experiencePerPayment(CloakOfShadows cloak,Hero hero){
        if(!cloak.isIdentified()||hero==null)return -1;
        int level=cloak.level(),difference=hero.lvl-(1+2*level);
        if(level>=7)difference-=level-6;
        return (int)Math.round(10f*Math.pow(difference>=0?1.1f:0.75f,Math.abs(difference)));
    }
    public static String summary(CloakOfShadows cloak){
        if(!cloak.isIdentified())return "";
        return "Turning it on takes _1 turn_. Staying cloaked costs _1 charge every 4 turns_, starting on the first turn. Attacking or using magic can end it early. It doesn't recharge on its own while you're cloaked, but recharge effects still add charge.";
    }
    public static String details(CloakOfShadows cloak,Hero hero){
        if(!cloak.isIdentified())return "";
        int remaining=cloak.remainingStealthUpdates(),level=cloak.level();
        String text="_Stealth and charges_\n"+summary(cloak)
            +" You need an uncursed Cloak, a charge and no Magic Immunity. You have to wear it, unless Light Cloak lets you use it from your bag. Turning it off costs no time or charge."
            +(remaining<0?"\nStealth is off.":remaining==0?"\nThe next stealth check needs 1 charge.":"\nNext charge payment in about _"+remaining+(remaining==1?" turn":" turns")+"_.")
            +"\n\nThe first stealth check spends a charge. Each payment resets the countdown to four turns. If you can't pay, invisibility ends and you're interrupted. If an attack or spell breaks invisibility while a payment is due and you have a charge left, it still spends that charge. Invisibility from other sources can stay on."
            +"\n\n_Upgrading_\nEach charge you pay earns Cloak progress, not hero XP. Target hero level = 1 + 2 × Cloak level + max(0, Cloak level − 6). Let D = hero level − target. Progress = round(10 × 1.1^D) for D ≥ 0, or round(10 × 0.75^(−D)) for D < 0."
            +(hero==null?" Your own numbers only show during a run.":" Each payment earns you _"+experiencePerPayment(cloak,hero)+" Cloak progress points_ right now.")
            +(level>=cloak.maximumUpgradeSteps()?" It's fully upgraded. Using it more won't upgrade it.":" Next upgrade: _"+((level+1)*50)+" progress points_ ((Cloak level + 1) × 50). One payment can give at most one upgrade, and leftover progress carries over.")
            +" Each upgrade adds one charge of capacity, up to 10, but doesn't fill it. Current capacity: _"+cloak.maximumCharges()+" charges_.";
        return text;
    }
}
