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
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.*;

/** Detonation rules only: never arms a fuse, computes a hidden blast area or rolls protection. */
public final class BombExplanation {
    private BombExplanation(){}
    public static String details(Bomb bomb){
        int depth=Dungeon.scalingDepth(),low=4+depth,high=12+3*depth;
        String text="_Bomb range, timing and damage units_\nThis bomb's blast range is "+bomb.previewExplosionRange()+" tiles, and walls block it. A normal lit fuse goes off after 2 turns; special fuses have their own stages. "+(bomb.fuse==null?"It has no fuse right now.":"It has a lit fuse. Looking at it doesn't make it burn faster.")+" The base bomb damage roll is middle-biased from 4 + scaling depth to 12 + 3 × scaling depth: currently "+low+"-"+high+" raw damage points. Armor and difficulty change it after that. It can hit you, your allies and loot on the floor. ";
        if(bomb.explodesDestructively())text+="This type explodes like a normal bomb, and armor reduces the damage. ";
        else text+="This type replaces the ordinary destructive base-blast path with its special effect; the base range above is not a claim that an additional physical blast always occurs. ";
        if(bomb instanceof ArcaneBomb)text+="\n_Arcane blast_\nHits everything within 2 tiles with that roll, ignoring armor. Resistances, immunities and shields still work.";
        if(bomb instanceof HolyBomb)text+="\n_Holy bonus_\nUndead and demons take an extra roll from the same range, times 0.5. It's rolled separately, so it isn't always exactly 50% more.";
        if(bomb instanceof FlashBangBomb)text+="\n_Flashbang bonus_\nThe extra shock damage is another roll divided by 4. A surviving affected character is offered Paralysis for "+ObfuscationExplanation.number(Paralysis.DURATION)+" turns under normal resistance and escape rules.";
        if(bomb instanceof Firebomb)text+="\n_Fire_\nEligible affected non-pit cells are seeded with 10 fire-volume units; pits use 2. Fire spread, terrain and Burning use their normal rules.";
        if(bomb instanceof FrostBomb)text+="\n_Freezing_\nTiles in the blast freeze, and creatures there are Frozen for 2 turns. Freezing volume, Frost duration and final damage are separate; thawing and carried-item protection retain their own rules.";
        if(bomb instanceof SmokeBomb)text+="\n_Smoke_\nIt fills the area with smoke, thickest in the middle. Volume is not 1000 turns or guaranteed evasion; visibility and terrain rules still apply.";
        if(bomb instanceof ShrapnelBomb)text+="\n_Shrapnel_\nIt hits everything you can see within 8 tiles, not just the small bomb area. Each target rolls damage separately, and armor reduces it. ";
        if(bomb instanceof RegrowthBomb)text+="\n_Regrowth_\nTiles in the blast grow grass. It usually grows 2 plants, sometimes 3, plus one special plant if there's room. The special choice weights are 6 Dewcatcher, 3 Seedpod and 1 Starflower. Terrain and available cells can reduce successful placements; these are conditional generation weights, not guaranteed loot drops or healing.";
        if(bomb instanceof WoollyBomb)text+="\n_Sheep_\nAfter the blast, sheep appear on open tiles nearby. The lifetime input is 20 on boss floors or 200 elsewhere; sheep use their normal lifetime processing. The blast still hurts you.";
        if(bomb instanceof Noisemaker)text+="\n_Noisemaker fuse_\nInstead of exploding, it starts making noise and goes off when something comes near. Once triggered it cannot be picked up through the ordinary pickup path; occupancy and its own fuse logic govern detonation.";
        return text+"";
    }
}
