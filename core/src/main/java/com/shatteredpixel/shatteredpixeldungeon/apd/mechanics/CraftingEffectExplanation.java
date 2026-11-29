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
            case "StoneOfAggression":effect="A target that isn't a boss or miniboss gets Aggression for 20 turns. Supported monster targeting can favor this marked character; that is not direct damage, universal control of every creature or permission to attack through blocked terrain.";break;
            case "StoneOfFear":effect="Offers the affected character Terror for "+ObfuscationExplanation.number(Terror.DURATION)+" turns with the user recorded as the feared character.";break;
            case "StoneOfDeepSleep":effect="A monster where it lands falls into Magical Sleep. It sleeps until something wakes it.";break;
            case "StoneOfClairvoyance":effect="Maps a radius of about 20 tiles around where it lands and finds secrets there. The distance is tiles, not a search probability or a duration. Floor boundaries and the mapping rules still apply.";break;
            case "StoneOfFlock":effect="Puts sheep on open tiles within 2 steps. Each sheep lasts 8 turns, give or take 2. Fewer open tiles means fewer sheep. Sheep don't fight for you.";break;
            case "StoneOfBlink":effect="Teleports you to where it lands. If someone's standing there, you land on the tile before it. It can't go through walls. ";break;
            case "StoneOfIntuition":effect="Makes the player's selected type guess. A correct potion/scroll guess reveals its type under the normal item rules; a correct ring guess reveals the ring type without promising hidden upgrade or curse identification. Right or wrong, the first guess is free and the second uses up the stone. ";break;
            case "StoneOfDetectMagic":effect="Tells you whether the item you pick has good or bad magic. It doesn't identify the item. It doesn't remove curses. ";break;
            case "StoneOfAugmentation":effect="For weapons, Speed multiplies the damage input by 0.7 and ordinary attack-time input by 2/3; Damage multiplies damage by 1.5 and time by 5/3. Lower attack time means faster attacks. For armor at effective level L, Evasion supplies evasion input round(2 × (2 + L)) and protection input round(−1 × (2 + L)); Defense reverses those signs. The armor's own minimum/maximum protection and evasion equations apply those inputs. Augmenting again swaps the tradeoff; it isn't an upgrade.";break;
            case "StoneOfEnchantment":effect="Gives a weapon or armor a random enchantment or glyph. Selection rarity, trigger chance and effect strength are different quantities. Current-property exclusions and curse/eligibility rules remain. ";break;
            case "StoneOfBlast":effect="Uses the attributed conjured-bomb detonation. The base middle-biased bomb roll is 4 + scaling depth to 12 + 3 × scaling depth, currently "+(4+Dungeon.scalingDepth())+"-"+(12+3*Dungeon.scalingDepth())+" raw damage points, before its source, armor and later defense rules. It can hit you, your allies and loot on the floor.";break;
            case "StoneOfShock":effect="Hits everything within 2 steps of where it lands. Each one is Paralyzed for 1 turn. Call the number hit H. If it hits anything, your wands gain 1 + H charges. Capacities and item charging rules still apply; the count is not electrical damage or a guarantee of that many free casts. ";break;
            case "CurseInfusion":effect="Curses the item you pick. Supported weapons, armor and wands gain the curse-infusion level contribution 1 + integer division of base level by 6 while that infusion applies. It is a level contribution, not flat damage or an independently stacking permanent upgrade; removing the relevant curse uses the item's normal cleanup rules. Rings curse the way rings normally do. Existing curse/enchantment replacement rules remain; inspection does not choose a curse or inspect hidden selected-item values.";break;
            case "MagicalInfusion":effect="Pick an item to upgrade. The selected item keeps the normal hardened-enchantment or glyph handling and its own upgrade statistics; it is not a universal flat damage bonus or automatic identification of every item. Confirmation, cancellation, energy and item-consumption rules remain in that flow. ";break;
            case "WildEnergy":effect="Does a cursed wand effect, then gives 1 wand charge and 4 artifact recharge. It also gives 8 turns of wand Recharging and 8 more turns of Artifact Recharging, which can recharge the Horn. Immediate charge, artifact power and timed progress are separate; item capacities and curses still apply. The cursed effect is random and can hurt you. ";break;
            case "TelekineticGrab":effect="Picks up loose items and stuck thrown weapons, if you have room. It doesn't open chests. Its accumulated pickup-time adjustment limits the normal successful collection sequence to at most one ordinary time unit; failed/unsupported targets use their own time branch. ";break;
            case "PhaseShift":effect="Attempts the normal character teleport. On success, the target's monster state and beckoning use the rules; a target that is neither boss nor miniboss is offered Paralysis for "+ObfuscationExplanation.number(Paralysis.DURATION)+" turns. Teleport restrictions and resistance still apply.";break;
            case "ReclaimTrap":effect="With no trap stored, it can disarm and record an eligible active visible trap; that capture branch spends its normal cast time without consuming a full spell use. With a stored trap, the next-use branch removes that record and activates a reclaimed instance at its target. Stored trap type, activation, immunity and source rules remain trap-specific.";break;
            case "BeaconOfReturning":effect="Records the normal current floor, branch and position as a return point through its normal one-unit setup action. Coming back still needs a free spot. Dropping and saved-tracker handling keep their normal rules; inspection does not set or overwrite a return point.";break;
            case "Recycle":effect="Turns the consumable you pick into a different one of the same kind. Exotics stay exotic. You don't know what you'll get. ";break;
            case "Alchemize":effect="Lets you sell an item for gold or turn it into energy. The item's own value, energy value, quantities and special thrown-stack warnings determine the available result; gold and alchemy energy are different resources. ";break;
            case "SummonElemental":effect="Uses the elemental-selection and nearby-spawn rules. Eligible open neighboring cells, ally state and source-specific elemental behavior determine the outcome; a blocked area can prevent a normal placement. ";break;
            case "UnstableSpell":effect="Picks a random scroll effect. Some effects are more likely than others. Each selected effect keeps its own target, damage and resource rules. ";break;
            default:return "";
        }
        return "_Runestone or alchemy effect_\n"+effect+" Normal use and recipe costs remain unchanged; the quantities and energy in the recipe are crafting resources, not the effect's duration or damage.";
    }
}
