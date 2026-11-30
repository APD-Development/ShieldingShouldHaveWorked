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
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Paralysis;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Terror;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.Runestone;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Spell;

/** Rune and alchemy effects without selecting a target, guessing an item or rolling a replacement. */
public final class CraftingEffectExplanation {
    private CraftingEffectExplanation(){}
    public static String details(Item item){
        if(!(item instanceof Runestone||item instanceof Spell))return "";
        String effect;
        switch(item.getClass().getSimpleName()){
            case "StoneOfAggression":effect="A target that isn't a boss or miniboss gets Aggression for 20 turns. Monsters would rather attack it. It doesn't deal damage, doesn't control every creature, and doesn't let anything attack through walls.";break;
            case "StoneOfFear":effect="Whatever it hits gets Terror for "+ObfuscationExplanation.number(Terror.DURATION)+" turns and runs from you.";break;
            case "StoneOfDeepSleep":effect="A monster where it lands falls into Magical Sleep. It sleeps until something wakes it.";break;
            case "StoneOfClairvoyance":effect="Maps a radius of about 20 tiles around where it lands and finds secrets there. The floor's edges and normal mapping rules still apply.";break;
            case "StoneOfFlock":effect="Puts sheep on open tiles within 2 steps. Each sheep lasts 8 turns, give or take 2. Fewer open tiles means fewer sheep. Sheep don't fight for you.";break;
            case "StoneOfBlink":effect="Teleports you to where it lands. If someone's standing there, you land on the tile before it. It can't go through walls. ";break;
            case "StoneOfIntuition":effect="You guess what an item is. A right guess on a potion or scroll identifies its type. A right guess on a ring tells you the ring type, but not its upgrades or curse. Right or wrong, the first guess is free and the second uses up the stone. ";break;
            case "StoneOfDetectMagic":effect="Tells you whether the item you pick has good or bad magic. It doesn't identify the item. It doesn't remove curses. ";break;
            case "StoneOfAugmentation":effect="For weapons, Speed multiplies damage by 0.7 and attack time by 2/3; Damage multiplies damage by 1.5 and time by 5/3. Less attack time means faster attacks. For armor at level L, Evasion gives round(2 × (2 + L)) evasion and round(−1 × (2 + L)) protection; Defense swaps those signs. The armor's normal protection and evasion rules then use those numbers. Augmenting again swaps the tradeoff. It isn't an upgrade.";break;
            case "StoneOfEnchantment":effect="Gives a weapon or armor a random enchantment or glyph. It won't give the one the item already has, and the usual curse and eligibility rules still apply. ";break;
            case "StoneOfBlast":effect="It explodes like a conjured bomb. The base bomb roll is 4 + scaling depth to 12 + 3 × scaling depth, right now "+(4+Dungeon.scalingDepth())+"-"+(12+3*Dungeon.scalingDepth())+" damage, before armor and other defenses. It can hit you, your allies and loot on the floor.";break;
            case "StoneOfShock":effect="Hits everything within 2 steps of where it lands. Each one is Paralyzed for 1 turn. Call the number hit H. If it hits anything, your wands gain 1 + H charges. Wands can't go past full. ";break;
            case "CurseInfusion":effect="Curses the item you pick. Weapons, armor and wands gain 1 + (base level / 6, rounded down) levels while the curse infusion lasts. It adds levels, not flat damage, and isn't a permanent upgrade. Removing the curse works the normal way for that item. Rings curse the way rings normally do.";break;
            case "MagicalInfusion":effect="Pick an item to upgrade. It keeps its enchantment or glyph and its own stats. ";break;
            case "WildEnergy":effect="Does a cursed wand effect, then gives 1 wand charge and 4 artifact recharge. It also gives 8 turns of wand Recharging and 8 more turns of Artifact Recharging, which can recharge the Horn. Items can't go past full. The cursed effect is random and can hurt you. ";break;
            case "TelekineticGrab":effect="Picks up loose items and stuck thrown weapons, if you have room. It doesn't open chests. Picking everything up takes at most 1 turn. ";break;
            case "PhaseShift":effect="Tries to teleport the target. If it works, a target that isn't a boss or miniboss gets Paralysis for "+ObfuscationExplanation.number(Paralysis.DURATION)+" turns. Teleport limits and resistance still apply.";break;
            case "ReclaimTrap":effect="With no trap stored, it can disarm and store a trap you can see. That takes its cast time but doesn't use up a charge. With a trap stored, the next use sets that trap off where you aim. The trap then works the way that trap normally does.";break;
            case "BeaconOfReturning":effect="Marks where you're standing as the return point. Takes 1 turn. Coming back still needs a free spot.";break;
            case "Recycle":effect="Turns the consumable you pick into a different one of the same kind. Exotics stay exotic. You don't know what you'll get. ";break;
            case "Alchemize":effect="Lets you sell an item for gold or turn it into energy. What you get depends on the item's gold and energy value and how many you have. Thrown weapon stacks can show a warning. ";break;
            case "SummonElemental":effect="Summons an elemental. It needs an open tile next to you. ";break;
            case "UnstableSpell":effect="Picks a random scroll effect. Some effects are more likely than others. Each effect works the way that scroll normally does. ";break;
            default:return "";
        }
        return "_Runestone or alchemy effect_\n"+effect+" Using it and crafting it cost the usual amounts. Recipe quantities and energy are what it costs to make, not its duration or damage.";
    }
}
