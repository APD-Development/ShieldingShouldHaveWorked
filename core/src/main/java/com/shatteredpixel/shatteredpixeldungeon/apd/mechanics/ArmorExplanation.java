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
import com.shatteredpixel.shatteredpixeldungeon.apd.qol.RingItemEffects;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfMight;

/** Armor's own contribution, without rolling defense or querying hidden ring levels. */
public final class ArmorExplanation {
    private ArmorExplanation() {}

    public static Integer knownStrength(Hero hero) {
        Integer might = RingItemEffects.knownBonus(hero, RingOfMight.class, false);
        return might == null ? null : hero.previewStrength(might);
    }

    public static String details(Armor armor, Hero hero) {
        String rules = "_Armor, strength and augmentation_\nProtection is a roll between this armor's minimum and maximum, usually near the middle. Then subtract 2 × max(0, requirement − strength), down to 0. Armor-piercing, magic and special attacks can work differently.\n"
                + "For each missing strength point, your evasion is divided by 1.5 and your movement speed by 1.2, so each step takes 1.2^missing times as long. Momentum can add evasion after that, then the armor's augment adds its evasion points. The Stone glyph replaces normal dodging. Evasion is a score, not a dodge chance.\n"
                + "The armor's strength requirement goes down at upgrade levels +1, +3, +6, +10 and so on. Negative levels count as 0 here. A Potion of Mastery reduces the requirement by another 2. Temporary level boosts change protection, but the strength requirement uses the armor's real level.\n";
        if (!armor.levelKnown) return rules + "Numbers that depend on upgrades stay hidden until the armor is identified.";
        int level = armor.buffedLvl();
        String result = rules + "For normal armor, max protection starts at tier × (2 + level), plus augmentation. With Faith Is My Armor it starts at 1 + tier + level. Call that M and the level L. Normally the maximum stays M, except when L > M: then it becomes floor((L − M + 1) / 2). The minimum is L when L < that final maximum, otherwise L minus that maximum. Faith Is My Armor instead keeps its own maximum and sets the minimum to 0.\n" + "Current armor level: " + level + ". Base protection: " + armor.DRMin() + "-" + armor.DRMax()
                + " damage points. Strength requirement: " + armor.STRReq() + " points.\n"
                + "At one higher level with the same challenge and augmentation: " + armor.DRMin(level + 1) + "-" + armor.DRMax(level + 1) + " base protection points.\n"
                + "The current augment adds " + armor.augment.defenseFactor(level) + " to max protection and "
                + armor.augment.evasionFactor(level) + " evasion points after the strength penalty. Evasion isn't a dodge chance. The protection range shown already counts challenge rules and the minimum protection for low levels.\n";
        Integer strength = knownStrength(hero);
        if (strength == null) return result + "Numbers that depend on your strength aren't shown until every bonus that affects them is known.";
        int missing = Math.max(0, armor.STRReq() - strength);
        return result + "Known strength: " + strength + ". Missing strength: " + missing + ". Protection roll penalty: " + 2 * missing
                + " points. Armor after that penalty: " + Math.max(0, armor.DRMin() - 2 * missing) + "-" + Math.max(0, armor.DRMax() - 2 * missing)
                + " points. Evasion is multiplied by this before other effects: " + ObfuscationExplanation.number((float)Math.pow(1.5, -missing))
                + ". Walking time is multiplied by this before other movement effects: " + ObfuscationExplanation.number((float)Math.pow(1.2, missing)) + ".";
    }
}
