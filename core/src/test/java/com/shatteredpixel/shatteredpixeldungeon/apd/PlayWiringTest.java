package com.shatteredpixel.shatteredpixeldungeon.apd;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import java.util.TreeMap;

//The recording of what the hero does depends on one-line ApdPlay hooks in the game code. This test reads the game's source and fails when a hook
//is removed, duplicated or forgotten, so a refactor of the game cannot silently stop a kind of history from being recorded.
public class PlayWiringTest {

	//file -> number of ApdPlay.<method> calls it must contain (the restore pair counts as two)
	private static final Map<String, Integer> HOOKS = new TreeMap<>();
	static {
		HOOKS.put("actors/hero/Hero.java", 18);         //turn, move, rest, talent, search, NPC interaction; 1.17: search begin/end/detail, interrupt, attack, dying, two revives, bag full, wall search mode
		HOOKS.put("items/Item.java", 4);                //item action; 1.17: identified, upgraded, thrown
		HOOKS.put("scenes/AlchemyScene.java", 2);       //successful alchemy craft; 1.17: opened
		HOOKS.put("actors/buffs/Buff.java", 2);         //attached, detached
		HOOKS.put("actors/Char.java", 3);               //restore begin / end, summon ownership
		HOOKS.put("items/TengusMask.java", 1);          //subclass
		HOOKS.put("items/KingsCrown.java", 1);          //armor ability chosen
		HOOKS.put("items/armor/curses/Overgrowth.java", 2);
		HOOKS.put("windows/WndClericSpells.java", 2);   //spell casts
		HOOKS.put("items/artifacts/HolyTome.java", 1);  //quick spell
		HOOKS.put("actors/hero/abilities/ArmorAbility.java", 3);   //1.17: the target cell
		HOOKS.put("items/Gold.java", 2);                //the call and its cause lookup on one line
		HOOKS.put("windows/WndTradeItem.java", 8);      //buy: 2, sell: 3, sell one: 3
		HOOKS.put("actors/mobs/npcs/Shopkeeper.java", 2);
		HOOKS.put("levels/traps/Trap.java", 1);
		HOOKS.put("items/Heap.java", 1);               //container opened
		HOOKS.put("levels/Level.java", 2);             //secret revealed; 1.17: seed planted
		HOOKS.put("actors/blobs/WellWater.java", 1);   //well used
		HOOKS.put("journal/Document.java", 2);         //page found, page read
		HOOKS.put("actors/mobs/Goo.java", 1);             //enraged phase
		HOOKS.put("actors/mobs/Tengu.java", 1);           //arena phase
		HOOKS.put("actors/mobs/DM300.java", 2);           //supercharged and normal/final
		HOOKS.put("actors/mobs/DwarfKing.java", 2);       //shielded and final
		HOOKS.put("actors/mobs/YogDzewa.java", 2);        //fist phases and final
		HOOKS.put("actors/mobs/npcs/Ghost.java", 3);      //quest given, ready, done
		HOOKS.put("actors/mobs/npcs/Wandmaker.java", 2);  //quest given, done
		HOOKS.put("actors/mobs/npcs/Blacksmith.java", 2); //quest given, done
		HOOKS.put("actors/mobs/npcs/Imp.java", 4);        //quest given (old and new), done (old and new)
		HOOKS.put("journal/Notes.java", 4);            //landmark added/removed, key added/used
		//telemetry 1.17 (APD-telemetry-spec, Nov 28)
		HOOKS.put("actors/mobs/Mob.java", 1);              //surprise attack
		HOOKS.put("plants/Plant.java", 1);
		HOOKS.put("items/KindofMisc.java", 1);             //equipped cursed
		HOOKS.put("items/KindOfWeapon.java", 2);
		HOOKS.put("items/armor/Armor.java", 2);          //equipped cursed, worn until known
		HOOKS.put("levels/features/Door.java", 1);
		HOOKS.put("items/scrolls/ScrollOfMagicMapping.java", 1);   //what revealed the next cells
		HOOKS.put("items/stones/StoneOfClairvoyance.java", 1);
		HOOKS.put("items/artifacts/TalismanOfForesight.java", 1);
		HOOKS.put("actors/buffs/Healing.java", 1);
		HOOKS.put("actors/mobs/Mimic.java", 5);            //each way a mimic stops hiding
		HOOKS.put("items/wands/Wand.java", 2);           //zap, used until known
		HOOKS.put("scenes/GameScene.java", 4);             //examine, pause, resume, scene closed
		HOOKS.put("items/weapon/melee/MeleeWeapon.java", 1);
		HOOKS.put("items/bags/Bag.java", 1);
		HOOKS.put("items/artifacts/DriedRose.java", 4);    //the ghost's weapon and armor, given and taken back
		HOOKS.put("windows/WndSadGhost.java", 5);          //reward choice; pick-one: taken, option put back (cancel, back), window closed
		HOOKS.put("windows/WndWandmaker.java", 5);         //reward choice; pick-one: taken, option put back (cancel, back), window closed
		HOOKS.put("windows/WndImpOld.java", 1);
		HOOKS.put("items/trinkets/TrinketCatalyst.java", 3); //pick-one: taken, option put back (cancel, back)
		HOOKS.put("items/quest/EscapeCrystal.java", 4);   //pick-one (Imp vault): left with an item, backed out, option descriptions
		HOOKS.put("levels/rooms/quest/vault/VaultFinalRoom.java", 1); //pick-one: the vault's treasures as placed
		HOOKS.put("windows/WndBlacksmith.java", 5);        //reward choice, upgrade cause; pick-one: taken, option put back (cancel, back)
		HOOKS.put("apd/qol/WallSearchSession.java", 1);
		HOOKS.put("windows/WndInfoCell.java", 1);
		HOOKS.put("windows/WndWallSearchResume.java", 1);
		//how an item was identified (spec item 33)
		HOOKS.put("items/weapon/Weapon.java", 1);
		HOOKS.put("items/rings/Ring.java", 1);
		HOOKS.put("items/weapon/missiles/MissileWeapon.java", 2);
		HOOKS.put("items/stones/StoneOfIntuition.java", 1);
		HOOKS.put("items/trinkets/ShardOfOblivion.java", 1);
		HOOKS.put("items/scrolls/ScrollOfIdentify.java", 1);
		HOOKS.put("items/scrolls/exotic/ScrollOfDivination.java", 2);
		HOOKS.put("items/weapon/melee/MagesStaff.java", 1);
		HOOKS.put("actors/hero/Talent.java", 2);
		HOOKS.put("actors/blobs/SacrificialFire.java", 1);
		HOOKS.put("apd/qol/RatKingQuickSearch.java", 2);
	}

	@Test
	public void everyHookIsStillInTheGameSource() throws Exception {
		File root = new File(System.getProperty("apd.game.src"));
		for (Map.Entry<String, Integer> e : HOOKS.entrySet()){
			String src = new String(Files.readAllBytes(new File(root, e.getKey()).toPath()), "UTF-8");
			int n = 0, at = 0;
			while ((at = src.indexOf("ApdPlay.", at)) >= 0){
				n++;
				at += 8;
			}
			assertEquals(e.getKey() + " must call ApdPlay " + e.getValue() + " times", (int) e.getValue(), n);
		}
	}
}
