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

import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.LiquidMetal;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart;
import java.util.ArrayList;

/** Explains the existing material rules without applying repair, wear or recycling. */
public final class MetalExplanation {
    private MetalExplanation(){}
    private static String n(float value){return ObfuscationExplanation.number(value);}
    public static String details(){
        return "_Repair material and durability_\nA thrown weapon has 100 durability when full. A full 100 durability takes 5 × (weapon tier + 1) × 1.35^(permanent weapon level) metal. Each metal restores 100 / that amount durability. A partial repair costs round up(that amount × (0.999 − current durability / 100)) metal. The 0.999 keeps rounding from charging you an extra metal. You can only restore as much as your metal covers. If your weapons are at full uses but one is missing from the stack, it can make a spare instead. Darts can't be repaired this way.\n\n_Recycling a stack_\nThe recipe uses up the whole stack and "+LiquidMetal.Recipe.energyCost()+" alchemy energy. The weapon has to be identified and uncursed. For a weapon whose default stack has three items, metal per weapon = 5 × (tier + 1). Other default stack sizes use 3 / default stack size instead, replacing that tier formula. Multiply by 1.35^min(5, level). Levels past +5 don't give more when recycling, but still count for repair. Stack weight = current quantity − 1 + 0.25 + 0.0075 × current durability points. The other items count as whole, and the worn one counts for what's left of it. Round(weight × yield per weapon) gives metal units. If the upgrade level is unknown, the exact yield isn't shown. You find out when it's used up. Recycling uses up the stack.";
    }
    public static String forWeapon(MissileWeapon weapon){
        if(!weapon.levelKnown||!weapon.cursedKnown)return "\n_Liquid Metal_\nIdentify this weapon to see its exact metal math.";
        String text="\n_Liquid Metal for this stack_\n";
        if(weapon instanceof Dart)text+="Darts and tipped darts can't be repaired with metal. ";
        else{
            float scale=LiquidMetal.repairMetalScale(weapon);
            text+="Metal for a full 100 durability: "+n(scale)+". Each metal restores "+n(100/scale)+" durability. What you actually spend depends on wear, missing weapons and how much metal you have. ";
        }
        ArrayList<Item> inputs=new ArrayList<>();inputs.add(weapon);LiquidMetal.Recipe recipe=new LiquidMetal.Recipe();
        if(recipe.testIngredients(inputs))text+="Recycling this stack gives "+recipe.sampleOutput(inputs).quantity()+" metal for "+recipe.cost(inputs)+" alchemy energy and uses up the stack. ";
        else text+="This stack can't be recycled right now because it's cursed. ";
        return text+"This uses the weapon's known permanent level and the stack's current condition. Temporary level boosts aren't counted.";
    }
}
