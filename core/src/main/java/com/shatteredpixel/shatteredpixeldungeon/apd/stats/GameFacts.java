/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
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

package com.shatteredpixel.shatteredpixeldungeon.apd.stats;

//The kinds of fact the game's own mechanics declare (see FactKinds). Declaring a kind is the whole job of making a mechanic's history
//queryable: UIMSD generates its dataset, columns, filters and aggregates from the declaration. Keys and field order are permanent.
//
//PUBLIC kinds hold only what the player could see or do at that moment. Anything that would give away hidden information (the true
//class of an unidentified item, an effect with no icon) is an INTERNAL kind, shown only once the run is over.
public final class GameFacts {

	private GameFacts(){}

	/** forces the kinds to be registered */
	static void init(){
	}

	//---- movement and exploring ----

	//the hero changed cell: one observation per step, at full resolution (delta-encoded in the log)
	public static final FactKind MOVE_STEP = FactKinds.register(FactKind.builder("move.step", "Step").area("Movement")
			.description("Every step the hero took.")
			.value("cell", "Cell", "The cell the hero stepped onto (row times floor width plus column).", FactKind.PLAIN)
			.value("width", "Floor width", "How many cells wide the floor is, to turn a cell into a row and column.", FactKind.PLAIN)
			.value("travelling", "Walking", "1 for ordinary physical walking, 0 for an instantaneous relocation that also changed the hero's cell.", FactKind.PLAIN)
			.series().build());

	//one observation per deliberate movement command; separate from the per-cell move.step series
	public static final FactKind MOVE_COMMAND = FactKinds.register(FactKind.builder("move.command", "Movement command").area("Movement")
			.description("Every manual step, point-to-point travel or stair navigation command the hero began.")
			.value("destination", "Destination", "The command's destination cell (row times floor width plus column).", FactKind.PLAIN)
			.value("width", "Floor width", "How many cells wide the floor is, to turn the destination into a row and column.", FactKind.PLAIN)
			.tag("mode", "Mode", "step, travel or stairs")
			.since(1, 15).build());

	//the hero's condition at the start of each turn the hero takes (hunger is the game's hunger counter, higher is hungrier)
	public static final FactKind HERO_STATE = FactKinds.register(FactKind.builder("hero.state", "Hero state").plural("Hero states").area("Character")
			.description("The hero's health, shield and hunger at the start of every turn the hero took.")
			.value("hp", "Health", "Hit points at the start of the turn.", FactKind.PLAIN)
			.value("hpMax", "Max health", "Maximum hit points at the start of the turn.", FactKind.PLAIN)
			.value("shield", "Shield", "Shielding at the start of the turn.", FactKind.PLAIN)
			.value("hunger", "Hunger", "The hunger counter at the start of the turn. It goes up as time passes, and is reset by eating.", FactKind.PLAIN)
			.since(1, 9).series().build());

	//a turn spent resting or waiting
	public static final FactKind REST = FactKinds.register(FactKind.builder("explore.rest", "Rest turn").plural("Rest turns").area("Movement")
			.description("Every turn the hero waited or rested.")
			.value("full", "Resting", "1 for resting (searching as well), 0 for a single wait.", FactKind.PLAIN)
			.series().build());

	public static final FactKind SEARCH = FactKinds.register(FactKind.builder("explore.search", "Search").area("Movement")
			.description("Every time the hero searched, on purpose or just by walking about.")
			.value("intentional", "On purpose", "1 when the hero chose to search.", FactKind.PLAIN)
			.value("found", "Found something", "1 when it turned something up.", FactKind.PLAIN).build());

	//a chest, tomb, skeleton or other container was opened
	public static final FactKind OPEN = FactKinds.register(FactKind.builder("explore.open", "Container opened").plural("Containers opened").area("Movement")
			.description("Every chest, tomb, skeleton or pile of remains the hero opened.").subject("Container")
			.value("items", "Items inside", "How many items were in it when it was opened.", FactKind.PLAIN).build());

	public static final FactKind TRAP = FactKinds.register(FactKind.builder("trap.trigger", "Trap triggered").plural("Traps triggered").area("Movement")
			.description("Every trap that went off where the hero could see it.").subject("Trap").actor()
			.value("hero", "Hero set it off", "1 when the hero triggered it, 0 for someone else.", FactKind.PLAIN).build());

	//a page of a journal document (the guidebook, a region's notes) was found or read for the first time
	public static final FactKind PAGE = FactKinds.register(FactKind.builder("journal.page", "Journal page").plural("Journal pages").area("Exploration")
			.description("Every journal page found, and every page read for the first time.").subject("Document")
			.tag("action", "Change", "found or read").tag("page", "Page", "The page's name in the journal.").since(1, 9).build());

	//a hidden door or trap was revealed
	public static final FactKind DISCOVER = FactKinds.register(FactKind.builder("explore.discover", "Secret revealed").plural("Secrets revealed").area("Movement")
			.description("Every secret door or trap that was revealed, by searching or by magic.").subject("Secret")
			.value("cell", "Cell", "The cell it was on.", FactKind.PLAIN)
			.since(1, 9).build());

	//the hero used a well
	public static final FactKind WELL = FactKinds.register(FactKind.builder("explore.well", "Well used").plural("Wells used").area("Exploration")
			.description("Every time the hero drank from a well.").subject("Well").since(1, 9).build());

	//the floor's layout as it really was when the hero first arrived there in a session, for the run replay of a finished run. INTERNAL:
	//it shows rooms, secret doors and the exit before the player found them, so it is only shown once the run is over. One map per floor
	//per session (a reloaded game may write a second one for a floor it revisits; readers use the first). Cells are FloorMaps codes.
	public static final FactKind FLOOR_MAP = FactKinds.register(FactKind.builder("floor.map", "Floor map").plural("Floor maps").area("Exploration")
			.description("The layout of each floor the hero reached, as it really was on arrival (shown after the run).").internal()
			.value("depth", "Floor", "The floor the map is of.", FactKind.PLAIN)
			.value("branch", "Branch", "0 for the main dungeon, otherwise the side area's number.", FactKind.PLAIN)
			.value("width", "Width", "How many cells wide the floor is.", FactKind.PLAIN)
			.value("height", "Height", "How many cells tall the floor is.", FactKind.PLAIN)
			.tag("cells", "Cells", "One character per cell, row by row, for walls, floor, doors, water, chasms, the entrance and the exit.")
			.since(1, 16).build());

	//every creature on the floor (enemies, NPCs, allies, bosses) and where it stood, for the run replay of a finished run. INTERNAL:
	//it shows monsters the hero never saw. Written on the hero's turn only when something changed since the last one on that floor.
	//The tag is "cell:kind:class" entries joined by ';' (kind: H hostile, B boss or unique, F friendly NPC, A ally, D neutral).
	public static final FactKind FLOOR_ACTORS = FactKinds.register(FactKind.builder("floor.actors", "Creatures on the floor").plural("Creatures on the floor").area("Exploration")
			.description("Where every creature on the floor stood, turn by turn (shown after the run).").internal()
			.value("depth", "Floor", "The floor.", FactKind.PLAIN)
			.value("branch", "Branch", "0 for the main dungeon, otherwise the side area's number.", FactKind.PLAIN)
			.value("width", "Width", "How many cells wide the floor is.", FactKind.PLAIN)
			.tag("actors", "Creatures", "cell:kind:class for each creature, joined by ';'.")
			.since(1, 16).build());

	//---- the journal: what the player learned about the dungeon, and keys ----

	//a landmark was written in (or removed from) the journal: a shop, an alchemy pot, a well, a floor feeling
	public static final FactKind LANDMARK = FactKinds.register(FactKind.builder("journal.landmark", "Journal landmark").plural("Journal landmarks").area("Exploration")
			.description("Every landmark the journal noted or dropped: shops, alchemy, wells and what the floor felt like.").subject("Landmark")
			.value("depth", "Floor", "The floor the landmark is on.", FactKind.PLAIN)
			.tag("action", "Change", "added or removed").since(1, 9).build());

	//the hero successfully invoked an interaction with an NPC; only its player-visible name and current floor are recorded
	public static final FactKind NPC_INTERACT = FactKinds.register(FactKind.builder("npc.interact", "NPC interaction").plural("NPC interactions").area("Exploration")
			.description("Every time the hero interacted with a visible non-player character.").subject("Character")
			.value("depth", "Floor", "The floor the interaction happened on.", FactKind.PLAIN).since(1, 12).build());

	//a player-owned allied creature was created by a character the player could see; names are only what the player saw
	public static final FactKind ALLY_SUMMON = FactKinds.register(FactKind.builder("ally.summon", "Ally summoned").plural("Allies summoned").area("Abilities")
			.description("Every player-owned allied creature created by the hero or another visible ally.").subject("Ally").actor()
			.value("depth", "Floor", "The floor the ally appeared on.", FactKind.PLAIN).since(1, 13).build());

	//a visible boss crossed one of its explicit combat phases; phase numbering is local to that boss
	public static final FactKind BOSS_PHASE = FactKinds.register(FactKind.builder("boss.phase", "Boss phase").plural("Boss phases").area("Enemies")
			.description("Every visible boss phase transition after combat began.").subject("Boss")
			.value("phase", "Phase", "The boss-specific phase number after the transition.", FactKind.PLAIN)
			.value("depth", "Floor", "The floor where the transition happened.", FactKind.PLAIN)
			.tag("state", "State", "The visible kind of phase, such as enraged, arena, supercharged, shielded, fist or final.")
			.since(1, 16).build());

	//an NPC quest moved on a step: given, ready (what was asked for was found or beaten) or done (the reward stage was reached)
	public static final FactKind QUEST = FactKinds.register(FactKind.builder("npc.quest", "Quest step").plural("Quest steps").area("Exploration")
			.description("Each step of the Sad ghost, Wandmaker, Blacksmith and Imp quests as it happened.").subject("Quest giver")
			.value("depth", "Floor", "The floor the player was on.", FactKind.PLAIN)
			.tag("step", "Step", "given, ready or done").since(1, 10).build());

	//a key was picked up or used
	public static final FactKind KEY = FactKinds.register(FactKind.builder("journal.key", "Key").plural("Keys").area("Exploration")
			.description("Every key picked up or used.").subject("Key")
			.value("depth", "Floor", "The floor the key belongs to.", FactKind.PLAIN)
			.value("quantity", "Number", "How many keys changed hands.", FactKind.PLAIN)
			.tag("action", "Change", "added or used").since(1, 9).build());

	//---- items ----

	//an item action chosen by the hero (drink, read, zap, eat, equip, throw, drop, ...). The subject is the item's name as the player sees it
	public static final FactKind ITEM_USE = FactKinds.register(FactKind.builder("item.use", "Item action").plural("Item actions").area("Items")
			.description("Every action chosen for an item: drink, read, zap, eat, throw, equip and the rest.").subject("Item")
			.value("quantity", "How many in the stack", "", FactKind.PLAIN)
			.tag("action", "Action").build());

	//a completed alchemy recipe using only the names visible to the player at the time
	public static final FactKind ALCHEMY_CRAFT = FactKinds.register(FactKind.builder("alchemy.craft", "Alchemy craft").plural("Alchemy crafts").area("Items")
			.description("Every successful alchemy recipe, with the ingredients and result as the player saw them.").subject("Result")
			.value("depth", "Floor", "The floor where the recipe was completed.", FactKind.PLAIN)
			.value("quantity", "Result quantity", "How many items the recipe produced.", FactKind.PLAIN)
			.value("energy", "Energy used", "Total energy spent on the recipe.", FactKind.PLAIN)
			.value("carriedEnergy", "Carried energy used", "Energy spent from the run's main energy pool.", FactKind.PLAIN)
			.value("toolkitEnergy", "Toolkit energy used", "Energy supplied by the Alchemist's Toolkit.", FactKind.PLAIN)
			.tag("ingredients", "Ingredients", "Displayed ingredient names and quantities.")
			.since(1, 14).build());

	//the same action with the hidden truth: the true class, and the numbers the player may not know yet
	public static final FactKind ITEM_USE_TRUTH = FactKinds.register(FactKind.builder("item.useTruth", "Item action (true item)").plural("Item actions (true item)")
			.area("Items").description("The same item actions with what the item really was.").subject("True item").internal()
			.value("level", "True level", "", FactKind.PLAIN)
			.value("charges", "Charges", "-1 when the item has none.", FactKind.PLAIN)
			.tag("action", "Action").build());

	//---- status effects ----

	public static final FactKind STATUS_START = FactKinds.register(FactKind.builder("status.start", "Effect began").plural("Effects began").area("Status effects")
			.description("Every status effect with an icon that began on the hero, or on a creature the hero could see.").subject("Effect").actor()
			.value("duration", "Duration", "In turns; -1 when it has no fixed length.", FactKind.PLAIN).build());

	public static final FactKind STATUS_END = FactKinds.register(FactKind.builder("status.end", "Effect ended").plural("Effects ended").area("Status effects")
			.description("Every status effect with an icon that ended.").subject("Effect").actor()
			.value("remaining", "Turns left", "In turns; -1 when it has no fixed length.", FactKind.PLAIN).build());

	//the real class of every effect: some effects (ring and armor ones) can give away what an unidentified item is, so this is hidden information
	public static final FactKind STATUS_START_TRUTH = FactKinds.register(FactKind.builder("status.startTruth", "Effect began (true effect)").plural("Effects began (true effect)")
			.area("Status effects").description("Every status effect that began, including ones with no icon, by what it really was.").subject("True effect").actor().internal()
			.value("duration", "Duration", "", FactKind.PLAIN).build());

	public static final FactKind STATUS_END_TRUTH = FactKinds.register(FactKind.builder("status.endTruth", "Effect ended (true effect)").plural("Effects ended (true effect)")
			.area("Status effects").description("Every status effect that ended, including ones with no icon, by what it really was.").subject("True effect").actor().internal()
			.value("remaining", "Turns left", "", FactKind.PLAIN).build());

	//---- character ----

	public static final FactKind TALENT = FactKinds.register(FactKind.builder("talent.upgrade", "Talent point").plural("Talent points").area("Character")
			.description("Every talent point spent.").subject("Talent")
			.value("points", "Points in it now", "", FactKind.PLAIN)
			.value("tier", "Tier", "", FactKind.PLAIN).build());

	public static final FactKind SUBCLASS = FactKinds.register(FactKind.builder("subclass.choose", "Subclass chosen").plural("Subclasses chosen").area("Character")
			.description("Every time a subclass was taken or lost.").subject("Subclass").build());

	public static final FactKind ABILITY_CHOOSE = FactKinds.register(FactKind.builder("ability.choose", "Armor ability chosen").plural("Armor abilities chosen")
			.area("Character").description("Every time an armor ability was chosen.").subject("Ability").build());

	public static final FactKind SPELL_CAST = FactKinds.register(FactKind.builder("spell.cast", "Spell cast").plural("Spell casts").area("Abilities")
			.description("Every spell the hero cast.").subject("Spell")
			.value("cost", "Charge cost", "", FactKind.PLAIN).build());

	public static final FactKind ABILITY_USE = FactKinds.register(FactKind.builder("ability.use", "Armor ability used").plural("Armor abilities used")
			.area("Abilities").description("Every time the hero used the ability of their class armor.").subject("Ability")
			.value("cost", "Charge cost", "", FactKind.PLAIN).build());

	//---- economy ----

	public static final FactKind GOLD = FactKinds.register(FactKind.builder("economy.gold", "Gold change").plural("Gold changes").area("Economy")
			.description("Every change in the hero's gold, with where it came from or went.")
			.value("delta", "Gold gained or spent", "Negative when spent.", FactKind.PLAIN)
			.value("total", "Gold after", "", FactKind.PLAIN)
			.tag("cause", "Cause").build());

	public static final FactKind TRADE = FactKinds.register(FactKind.builder("economy.trade", "Shop trade").plural("Shop trades").area("Economy")
			.description("Every item bought from or sold to a shopkeeper.").subject("Item")
			.value("price", "Price", "", FactKind.PLAIN)
			.value("quantity", "Quantity", "", FactKind.PLAIN)
			.tag("side", "Bought or sold").build());

	//---- time ----

	//cumulative time actually spent playing (idle gaps are not counted): the "per hour" measure is built from it
	public static final FactKind TIME_ACTIVE = FactKinds.register(FactKind.builder("time.active", "Time played").plural("Time played").area("Time")
			.description("How long the run has been played so far, checked at every floor change and save.")
			.value("millis", "Milliseconds played", "", FactKind.PLAIN).build());

	//---- telemetry 1.17 (Chris, Nov 28: APD-telemetry-spec, "my run logs record everything I do"). Every kind below carries the hero's
	//cell; the turn, floor and branch come from the run timeline like every other fact. -1 always means "not known", never zero.

	public static final FactKind TILE_SEEN = FactKinds.register(FactKind.builder("explore.tileSeen", "Tile seen").plural("Tiles seen").area("Exploration")
			.description("Every tile the first time the player saw it, or the first time an effect revealed it, with how.").series()
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).tag("how", "How", "sight, or the effect that revealed it")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind TILE_WALKED = FactKinds.register(FactKind.builder("explore.tileWalked", "Tile walked").plural("Tiles walked").area("Exploration")
			.description("Every tile the hero stepped on for the first time.").series()
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ROOM_VISIT = FactKinds.register(FactKind.builder("explore.room", "Room entered or left").plural("Rooms entered or left").area("Exploration")
			.description("Every time the hero walked into or out of a room, with the kind of room and whether it was the first visit.").subject("Room")
			.value("room", "Room number", "The room's number on its floor.", FactKind.PLAIN).value("first", "First visit", "1 the first time the hero entered this room.", FactKind.PLAIN).tag("action", "Action", "entered or left")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ROOM_STATE = FactKinds.register(FactKind.builder("explore.roomState", "Room on leaving the floor").plural("Rooms on leaving the floor").area("Exploration")
			.description("Every room of a floor when the hero left it: entered, only seen from outside, or never seen. Hidden rooms are included, so this is shown once the run is over.").subject("Room").internal()
			.value("room", "Room number", "", FactKind.PLAIN).value("tilesSeen", "Tiles seen %", "Percent of the room's floor the player had seen.", FactKind.PLAIN).tag("state", "State", "entered, seen from outside, never seen")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind FLOOR_EXPLORED = FactKinds.register(FactKind.builder("explore.floor", "Floor on leaving").plural("Floors on leaving").area("Exploration")
			.description("A summary of each floor when the hero left it or the run ended on it. It counts hidden rooms, so it is shown once the run is over.").internal()
			.value("seenPct", "Seen %", "Reachable tiles seen.", FactKind.HUNDREDTHS).value("walkedPct", "Walked %", "Reachable tiles walked on (only tiles walked while this was recorded).", FactKind.HUNDREDTHS).value("roomsEntered", "Rooms entered", "-1 on a floor that has no rooms (boss floors and the like): not known, not zero.", FactKind.PLAIN).value("roomsTotal", "Rooms on the floor", "-1 on a floor that has no rooms.", FactKind.PLAIN).value("roomsUnexplored", "Rooms never entered", "-1 on a floor that has no rooms.", FactKind.PLAIN).value("itemsLeft", "Items seen and left", "", FactKind.PLAIN).value("turns", "Turns on the floor", "All visits so far, across saves and reloads.", FactKind.PLAIN).value("starvingTurns", "Turns starving", "", FactKind.PLAIN).value("starvingDamage", "Starvation damage", "", FactKind.PLAIN).value("trapsSeen", "Traps seen", "", FactKind.PLAIN).value("trapsTriggered", "Traps triggered", "", FactKind.PLAIN).tag("how", "How the visit ended", "left or run ended")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SECRET_FOUND = FactKinds.register(FactKind.builder("explore.secretFound", "Secret found").plural("Secrets found").area("Exploration")
			.description("Every hidden door or trap the player found, and whether by searching on purpose or by noticing it.").subject("Secret")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).tag("how", "How", "search, passive or another effect")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SECRET_MISSED = FactKinds.register(FactKind.builder("explore.secretMissed", "Secret never found").plural("Secrets never found").area("Exploration")
			.description("Every hidden door and trap still hidden when the hero left the floor. Shown once the run is over.").subject("Secret").internal()
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind FEATURE_SEEN = FactKinds.register(FactKind.builder("explore.featureSeen", "Feature seen").plural("Features seen").area("Exploration")
			.description("The first time the player saw stairs, a locked door, a well, an altar, a pedestal or another dungeon feature.").subject("Feature")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind FEATURE_USE = FactKinds.register(FactKind.builder("explore.featureUse", "Feature used").plural("Features used").area("Exploration")
			.description("Every time the hero used a dungeon feature: stairs, wells, altars, pedestals, the alchemy pot and so on.").subject("Feature")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).tag("how", "How", "for stairs: up or down")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind DOOR_OPEN = FactKinds.register(FactKind.builder("explore.door", "Door opened").plural("Doors opened").area("Exploration")
			.description("Every door the hero opened by walking through it.")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SEARCH_DETAIL = FactKinds.register(FactKind.builder("explore.searchDetail", "Search detail").plural("Search details").area("Movement")
			.description("Every search: where, how many turns, how many tiles it covered and what it found.")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).value("turns", "Turns taken", "", FactKind.PLAIN).value("covered", "Tiles covered", "", FactKind.PLAIN).value("found", "Secrets found", "", FactKind.PLAIN).tag("mode", "Kind of search", "wall (on purpose) or passive (while moving or resting)").tag("what", "What it found", "secret door, trap, both or nothing")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind EXAMINE = FactKinds.register(FactKind.builder("explore.examine", "Cell examined").plural("Cells examined").area("Movement")
			.description("Every time the player tapped a cell to look at it (a normal search).").subject("What was there")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind CHOICE = FactKinds.register(FactKind.builder("choice.made", "Choice made").plural("Choices made").area("Character")
			.description("Every choice in a window that changes the run: subclass, armor ability, quest rewards, with the options that were offered.").subject("Window")
			.tag("chosen", "Chosen", "").tag("options", "Options offered", "separated by ;")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ENEMY_SEEN = FactKinds.register(FactKind.builder("enemy.seen", "Creature seen").plural("Creatures seen").area("Enemies")
			.description("Every creature the player saw, the first time they saw it.").subject("Creature")
			.value("distance", "Distance", "Cells between the hero and it.", FactKind.PLAIN).tag("kind", "Kind", "enemy, boss, ally, neutral or NPC")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ZAP = FactKinds.register(FactKind.builder("wand.zap", "Wand zap").plural("Wand zaps").area("Abilities")
			.description("Every wand zap, counted as an attack: what it was aimed at, and the charges the player could see were left.").subject("Wand").actor()
			.value("cell", "Target cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).value("charges", "Charges left", "-1 when the player did not know.", FactKind.PLAIN).tag("result", "Result", "creature hit, nothing, or cursed")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind WEAPON_ABILITY = FactKinds.register(FactKind.builder("weapon.ability", "Weapon ability used").plural("Weapon abilities used").area("Abilities")
			.description("Every weapon ability the hero used, counted as an attack, with the weapon and the target.").subject("Weapon").actor()
			.value("cell", "Target cell", "-1 when it had no target.", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).value("charges", "Charges used", "In hundredths.", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ABILITY_TARGET = FactKinds.register(FactKind.builder("ability.target", "Armor ability target").plural("Armor ability targets").area("Abilities")
			.description("Where every armor ability was aimed, and at whom.").subject("Ability").actor()
			.value("cell", "Target cell", "-1 when it had no target.", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind RETREAT = FactKinds.register(FactKind.builder("combat.retreat", "Retreat step").plural("Retreat steps").area("Enemies")
			.description("Every step the hero took away from the nearest enemy it could see, with the hero's health at the start of the step.").actor()
			.value("hpPct", "Health %", "", FactKind.PLAIN).value("before", "Distance before", "", FactKind.PLAIN).value("after", "Distance after", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind FIGHT = FactKinds.register(FactKind.builder("combat.fight", "Fight").plural("Fights").area("Enemies")
			.description("The start and end of every fight (a stretch of turns with an enemy in view), with every enemy involved and how it ended.")
			.value("hpPct", "Health %", "", FactKind.PLAIN).value("enemies", "Enemies involved", "", FactKind.PLAIN).value("turns", "Turns", "For the end: how long the fight lasted.", FactKind.PLAIN).tag("phase", "Start or end", "").tag("who", "Enemies", "separated by ;").tag("how", "How it ended", "killed, lost sight, left the floor, hero died; empty at the start")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SURPRISE = FactKinds.register(FactKind.builder("combat.surprise", "Surprise attack").plural("Surprise attacks").area("Enemies")
			.description("Every surprise attack the hero made, and how the surprise was set up.").subject("Target")
			.value("damage", "Damage", "-1 when not known yet.", FactKind.PLAIN).tag("setup", "Set up by", "asleep, not noticed, invisible, through a door, other")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind KITE = FactKinds.register(FactKind.builder("combat.kite", "Attack after stepping away").plural("Attacks after stepping away").area("Enemies")
			.description("Every attack the hero made within two turns of stepping away from an enemy.").actor()
			.value("turns", "Turns since the step", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind BEHAVIOUR = FactKinds.register(FactKind.builder("enemy.behaviour", "Enemy behaviour changed").plural("Enemy behaviour changes").area("Enemies")
			.description("Every time a creature was charmed, terrified, put to sleep, corrupted or made to fight others.").subject("Effect").actor()
			.value("turns", "Turns", "-1 when not known.", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ALLY_ACTION = FactKinds.register(FactKind.builder("ally.action", "Ally action").plural("Ally actions").area("Abilities")
			.description("What the hero's allies did: damage dealt, kills, being hurt and dying.").subject("Ally").actor()
			.value("amount", "Amount", "Damage, or 0.", FactKind.PLAIN).tag("action", "Action", "dealt damage, killed, was hurt, died")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ALLY_GEAR = FactKinds.register(FactKind.builder("ally.gear", "Ally gear").plural("Ally gear changes").area("Abilities")
			.description("Every weapon or armor given to the ghost of the Dried Rose.").subject("Item")
			.tag("slot", "Slot", "weapon or armor")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ITEM_LEFT_BEHIND = FactKinds.register(FactKind.builder("floor.itemLeft", "Item left behind").plural("Items left behind").area("Items")
			.description("Every item the player had seen on a floor but left there when they left the floor, with how far it lay from the hero's path.").subject("Item")
			.value("quantity", "Quantity", "", FactKind.PLAIN).value("cell", "Cell", "", FactKind.PLAIN).value("fromPath", "Distance from path", "Cells from the nearest tile the hero walked on.", FactKind.PLAIN).tag("lying", "Where it lay", "on the floor, for sale, in a chest and so on")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ITEM_CHANGE = FactKinds.register(FactKind.builder("item.change", "Item changed").plural("Items changed").area("Items")
			.description("Every change made to an item: transmuted, enchanted, reforged, augmented, inscribed, imbued and so on, with before and after.").subject("Before")
			.tag("after", "After", "").tag("how", "How", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind IDENTIFY = FactKinds.register(FactKind.builder("item.identify", "Item identified").plural("Items identified").area("Items")
			.description("Every item identified, and how.").subject("Item")
			.tag("how", "How", "scroll, stone, use, wearing it, shop, or another way")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind USE_KNOWN = FactKinds.register(FactKind.builder("item.useKnown", "Item used (known or not)").plural("Items used (known or not)").area("Items")
			.description("Every item used or thrown, and whether the player knew what it was at that moment.").subject("Item")
			.value("known", "Known", "1 known, 0 not known.", FactKind.PLAIN).tag("action", "Action", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind UPGRADE = FactKinds.register(FactKind.builder("item.upgrade", "Upgrade").plural("Upgrades").area("Items")
			.description("Every upgrade, with the item and its level before and after as the player could see it.").subject("Item")
			.value("before", "Level before", "-1 when the player did not know.", FactKind.PLAIN).value("after", "Level after", "-1 when the player did not know.", FactKind.PLAIN).tag("how", "How", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind CURSE = FactKinds.register(FactKind.builder("item.curse", "Curse event").plural("Curse events").area("Items")
			.description("Cursed items put on, curses discovered and curses removed, with how.").subject("Item")
			.tag("event", "Event", "equipped cursed, discovered, removed").tag("how", "How", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind BAG_FULL = FactKinds.register(FactKind.builder("item.bagFull", "Bag full").plural("Bag full").area("Items")
			.description("Every time an item could not be picked up because the bag was full.").subject("Item")
			.value("cell", "Cell", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind BAG_GAINED = FactKinds.register(FactKind.builder("item.bag", "Bag gained").plural("Bags gained").area("Items")
			.description("Every bag the hero got, in order, and how.").subject("Bag")
			.value("order", "Order", "1 for the first bag of the run.", FactKind.PLAIN).tag("how", "How", "bought, picked up or other")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind THROW = FactKinds.register(FactKind.builder("item.throw", "Item thrown").plural("Items thrown").area("Items")
			.description("Every item thrown, with the target cell and creature.").subject("Item").actor()
			.value("cell", "Target cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind HEAL_EFFECT = FactKinds.register(FactKind.builder("heal.effect", "Healing effect").plural("Healing effects").area("Character")
			.description("Every healing over time (the Healing effect and the like) from start to end, with the total it healed.").subject("Source")
			.value("total", "Total healed", "", FactKind.PLAIN).value("hpPctBefore", "Health % before", "", FactKind.PLAIN).value("hpPctAfter", "Health % after", "-1 at the start.", FactKind.PLAIN).tag("phase", "Start or end", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ESCAPE = FactKinds.register(FactKind.builder("survival.escape", "Escape").plural("Escapes").area("Character")
			.description("Every escape item or effect used (teleport, invisibility, blink, levitation, stairs with enemies in view), with the hero's health.").subject("Escape")
			.value("hpPct", "Health %", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind REST_SPAN = FactKinds.register(FactKind.builder("survival.rest", "Rest").plural("Rests").area("Movement")
			.description("Every stretch of resting or waiting: how long, health before and after, whether it also searched, and how it ended.")
			.value("turns", "Turns", "", FactKind.PLAIN).value("hpBefore", "Health before", "", FactKind.PLAIN).value("hpAfter", "Health after", "", FactKind.PLAIN).value("searched", "Also searching", "1 when resting searched as well.", FactKind.PLAIN).tag("ended", "How it ended", "stopped, interrupted")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind REVIVE = FactKinds.register(FactKind.builder("survival.revive", "Revival").plural("Revivals").area("Character")
			.description("Every time the hero came back from death: how, health after and what had killed them.").subject("How")
			.value("hpAfter", "Health after", "", FactKind.PLAIN).tag("killer", "Killed by", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind BOSS_FIGHT = FactKinds.register(FactKind.builder("boss.fight", "Boss fight").plural("Boss fights").area("Enemies")
			.description("Every boss fight from start to end, with health, items used, turns and the result.").subject("Boss")
			.value("hpPct", "Health %", "", FactKind.PLAIN).value("itemsUsed", "Items used", "For the end: item actions during the fight.", FactKind.PLAIN).value("turns", "Turns", "", FactKind.PLAIN).tag("phase", "Start or end", "").tag("result", "Result", "won, hero died, left; empty at the start")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind PLANT = FactKinds.register(FactKind.builder("dungeon.plant", "Plant triggered").plural("Plants triggered").area("Exploration")
			.description("Every plant that went off, who set it off and where.").subject("Plant").actor()
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind MIMIC = FactKinds.register(FactKind.builder("enemy.mimic", "Mimic revealed").plural("Mimics revealed").area("Enemies")
			.description("Every mimic that revealed itself, and how.").subject("Mimic")
			.tag("how", "How", "opened, attacked, hurt, or other")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind TRAP_SEEN = FactKinds.register(FactKind.builder("trap.seen", "Trap seen").plural("Traps seen").area("Movement")
			.description("Every trap the player saw, the first time they saw it.").subject("Trap")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind ENERGY = FactKinds.register(FactKind.builder("alchemy.energy", "Alchemy energy change").plural("Alchemy energy changes").area("Items")
			.description("Every change in alchemy energy, gained or spent.")
			.value("delta", "Change", "", FactKind.PLAIN).value("total", "Energy after", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SETTINGS = FactKinds.register(FactKind.builder("settings.active", "Settings in use").plural("Settings in use").area("Settings")
			.description("The APD settings in force: at the start of every session and every time one changed.")
			.tag("settings", "Settings", "name=value pairs, separated by ;").tag("changed", "What changed", "names that differ from the previous record, empty for the first")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind TIME_FOREGROUND = FactKinds.register(FactKind.builder("time.foreground", "Play time").plural("Play time").area("Time")
			.description("Real time with the game on screen. Active time has the player giving input; a gap of more than 30 seconds without input counts as idle instead.")
			.value("activeMillis", "Active milliseconds", "", FactKind.PLAIN).value("idleMillis", "Idle milliseconds", "", FactKind.PLAIN).tag("why", "Written because", "floor change, save, pause, end")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind APP_STATE = FactKinds.register(FactKind.builder("app.state", "App event").plural("App events").area("Time")
			.description("Every pause, move to the background, resume and close of the app, with the time of day.")
			.value("wallMillis", "Time", "Milliseconds since 1970 by the device clock.", FactKind.PLAIN).tag("state", "Event", "paused, resumed, closed")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind RUN_INFO = FactKinds.register(FactKind.builder("run.info", "Build and device").plural("Build and device").area("Time")
			.description("The game build, its source commit and the device model, once per session.")
			.tag("build", "Build", "").tag("versionCode", "Version code", "").tag("commit", "Commit", "").tag("device", "Device", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind RUN_END = FactKinds.register(FactKind.builder("run.endReason", "Why the run ended").plural("Why runs ended").area("Time")
			.description("Why the run ended: the hero died, the run was won, the player erased it, a new game in the same slot replaced it, its save went missing, or the reason is not known.")
			.tag("reason", "Reason", "died, won, erased by the player, replaced by a new game, the save went missing, ended (reason not known)")
			.value("wallMillis", "Wall clock", "The phone's clock when the run ended, in milliseconds since 1970.", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());
	public static final FactKind FLOOR_HUNGER = FactKinds.register(FactKind.builder("explore.floorHunger", "Hunger on a floor").plural("Hunger on floors").area("Character")
			.description("When a floor is left: turns spent hungry (not starving), turns starving and starvation damage, over all visits.")
			.value("hungryTurns", "Turns hungry", "", FactKind.PLAIN).value("starvingTurns", "Turns starving", "", FactKind.PLAIN).value("starvingDamage", "Starvation damage", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind TRAP_OUTCOME = FactKinds.register(FactKind.builder("trap.outcome", "What became of a trap").plural("What became of traps").area("Exploration")
			.description("When a floor is left: every trap the hero saw or set off, and whether they set it off, avoided it, or something else did.").subject("Trap")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).tag("outcome", "Outcome", "seen and avoided, seen then set off by you, set off by you before it was seen, set off by something else, gone")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SPECIAL_ROOM = FactKinds.register(FactKind.builder("explore.specialRoom", "Special room").plural("Special rooms").area("Exploration")
			.description("When a floor is left: each special room (vaults, puzzle and challenge rooms), items picked up while in it and items you saw left in it.").subject("Room")
			.value("room", "Room number", "", FactKind.PLAIN).value("taken", "Items taken", "", FactKind.PLAIN).value("left", "Items left", "Items you saw still lying in it.", FactKind.PLAIN).tag("state", "State", "solved (everything you saw taken), some loot taken, loot left, nothing in it, seen never entered, never seen")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind LURE = FactKinds.register(FactKind.builder("combat.lure", "Creature lured into a hazard").plural("Creatures lured into hazards").area("Enemies")
			.description("A hostile creature chasing the hero set off a trap or was hurt by gas, fire or another hazard.").subject("Hazard").actor()
			.value("damage", "Damage", "0 when it only set off a trap.", FactKind.PLAIN).tag("how", "How", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind HERO_STATUS = FactKinds.register(FactKind.builder("status.hero", "Status effect on the hero").plural("Status effects on the hero").area("Status effects")
			.description("Each status effect on the hero: when it began, what most likely caused it (the enemy that hit you that turn, a trap, an item you used, gas or terrain you stood in, or unknown), how long it lasted and the damage it did.").subject("Effect").actor()
			.value("turns", "Turns", "-1 when it began before this session.", FactKind.PLAIN).value("damage", "Damage", "Damage the effect itself did. -1 when not known.", FactKind.PLAIN).tag("phase", "Phase", "start, end").tag("causeKind", "Cause kind", "enemy attack, trap, item used, gas or terrain, unknown")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind THROW_OUTCOME = FactKinds.register(FactKind.builder("item.throwOutcome", "Throw outcome").plural("Throw outcomes").area("Items")
			.description("What happened to a thrown item: hit or missed its target, and picked back up (with the turns since the throw).").subject("Item").actor()
			.value("turns", "Turns after the throw", "", FactKind.PLAIN).tag("outcome", "Outcome", "hit, missed, picked back up")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind QUEST_STEP = FactKinds.register(FactKind.builder("quest.step", "Quest progress").plural("Quest progress").area("Exploration")
			.description("Each step of a quest: offered and accepted (the game has no refusal), progress (a quest item picked up, the objective done), completed, or abandoned when the run ended.").subject("Quest giver").actor()
			.value("quantity", "Quantity", "", FactKind.PLAIN).tag("step", "Step", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind EQUIP_REASON = FactKinds.register(FactKind.builder("item.equipReason", "Why gear changed").plural("Why gear changed").area("Items")
			.description("Every item equipped or taken off, and why: you did it, it was swapped for another, it left your hands, it was changed by something, or unknown.").subject("Item")
			.value("slot", "Slot", "0 weapon, 1 armor, 2 artifact, 3 misc, 4 ring, 5 second weapon", FactKind.PLAIN).tag("change", "Change", "equipped, taken off").tag("reason", "Reason", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SEED = FactKinds.register(FactKind.builder("dungeon.seed", "Seed planted").plural("Seeds planted").area("Exploration")
			.description("Every seed planted on the floor the hero is on, and whether the hero planted or threw it.").subject("Seed")
			.value("cell", "Cell", "", FactKind.PLAIN).value("width", "Floor width", "", FactKind.PLAIN).tag("how", "How", "planted or thrown by you, another way")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	//rebuilt for runs recorded before 1.17 (written into their upgrade file, never by a live recording)
	public static final FactKind PICKUP_INTO_STACK = FactKinds.register(FactKind.builder("item.pickupIntoStack", "Picked up into a stack").plural("Picked up into a stack").area("Items")
			.description("A piece picked up into a stack the hero already held. Runs before 1.17 never wrote these as pickups; rebuilt from the merge.").subject("Item")
			.tag("uid", "Item id", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind SOLD = FactKinds.register(FactKind.builder("item.sold", "Item sold").plural("Items sold").area("Economy")
			.description("An item that left the hero's hands on the very turn a sale of an item with that name was recorded. Runs before 1.17 did not mark sales on the item.").subject("Item")
			.value("price", "Price", "", FactKind.PLAIN).tag("uid", "Item id", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	public static final FactKind DAMAGE_SOURCE = FactKinds.register(FactKind.builder("damage.source", "Damage source").plural("Damage sources").area("Character")
			.description("Damage that was recorded with no source name, with its source taken from the recorded detail (the true kind of what dealt it).").subject("Target").actor().internal()
			.value("amount", "Damage", "", FactKind.PLAIN)
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

	//Every pick-one choice (Chris, Nov 29: trinket catalyst, Sad Ghost, Wandmaker, Blacksmith, Imp): one row per option offered, taken or
	//passed, and one row each time the player backed out without picking. Hidden truth (true level, enchant or glyph). Runs before 1.17
	//get these rebuilt in their upgrade file, with "Recorded" saying how; a choice that could not be rebuilt says so and lists no options.
	public static final FactKind PICK_ONE = FactKinds.register(FactKind.builder("pick.one", "Pick-one choice").plural("Pick-one choices").area("Items")
			.description("Every pick-one choice: trinket catalyst, Sad ghost, Wandmaker, Blacksmith and Imp. Each option offered, which one was taken, which were passed, and every time you backed out without picking.").subject("Offered by").internal()
			.value("level", "Level", "The option's true upgrade level.", FactKind.PLAIN)
			.value("option", "Option", "Its place among the options, from 1. 0 when you backed out without looking at one.", FactKind.PLAIN)
			.value("options", "Options offered", "How many options there were.", FactKind.PLAIN)
			.tag("item", "Item", "").tag("enchant", "Enchant or glyph", "empty when it had none")
			.tag("outcome", "Outcome", "taken, passed, backed out, or never picked")
			.tag("recorded", "Recorded", "live, rebuilt from recorded items, rebuilt from the seed, or could not be rebuilt")
			.tag("offered", "All options", "separated by ;").tag("note", "Note", "")
			.value("floor", "Floor", "The floor (depth) it happened on.", FactKind.PLAIN).value("branch", "Branch", "The floor's branch (0 is the main dungeon).", FactKind.PLAIN).value("hero", "Hero cell", "Where the hero stood (row times floor width plus column), -1 when not known.", FactKind.PLAIN)
			.since(1, 17).build());

}
