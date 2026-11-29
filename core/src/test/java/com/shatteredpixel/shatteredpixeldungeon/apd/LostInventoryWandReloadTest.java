package com.shatteredpixel.shatteredpixeldungeon.apd;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.LostInventory;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.MagicalHolster;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfTransfusion;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.watabou.utils.Bundle;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Found by the APD Simulator: wands left in the lost pack must not start recharging when the game is reloaded. */
public class LostInventoryWandReloadTest {

	private Hero previousHero;

	@Before public void setup(){
		HeadlessTestSupport.start();
		previousHero = Dungeon.hero;
	}

	@After public void restore(){
		Dungeon.hero = previousHero;
	}

	private Hero mage(){
		Hero hero = new Hero();
		hero.heroClass = HeroClass.MAGE;
		Talent.initClassTalents(hero);
		Dungeon.hero = hero;
		return hero;
	}

	//what reviving on an unblessed ankh leaves behind: no buffs except LostInventory, no wand charging
	private void revive(Hero hero, Wand... wands){
		for (com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff b : new ArrayList<>(hero.buffs())) b.detach();
		for (Wand w : wands) w.stopCharging();
		Buff.affect(hero, LostInventory.class);
	}

	private Hero reload(Hero hero){
		Bundle bundle = new Bundle();
		hero.storeInBundle(bundle);
		Hero restored = new Hero();
		Dungeon.hero = restored;
		restored.restoreFromBundle(bundle);
		return restored;
	}

	@Test public void lostWandStaysInactiveAfterReload(){
		Hero hero = mage();
		WandOfTransfusion wand = new WandOfTransfusion();
		assertTrue(wand.collect(hero.belongings.backpack));
		revive(hero, wand);
		assertEquals(0, hero.buffs(Wand.Charger.class).size());

		Hero restored = reload(hero);
		assertTrue(restored.belongings.lostInventory());
		assertEquals(0, restored.buffs(Wand.Charger.class).size());
	}

	@Test public void keptWandStillRechargesAfterReload(){
		Hero hero = mage();
		WandOfTransfusion wand = new WandOfTransfusion();
		assertTrue(wand.collect(hero.belongings.backpack));
		wand.keptThoughLostInvent = true;
		revive(hero, wand);
		wand.charge(hero);

		Hero restored = reload(hero);
		assertEquals(1, restored.buffs(Wand.Charger.class).size());
	}

	@Test public void wandWithoutLostInventoryStillRechargesAfterReload(){
		Hero hero = mage();
		WandOfTransfusion wand = new WandOfTransfusion();
		assertTrue(wand.collect(hero.belongings.backpack));

		Hero restored = reload(hero);
		assertEquals(1, restored.buffs(Wand.Charger.class).size());
	}

	@Test public void lostWandsInAHolsterStayInactiveAfterReload(){
		Hero hero = mage();
		MagicalHolster holster = new MagicalHolster();
		assertTrue(holster.collect(hero.belongings.backpack));
		WandOfTransfusion lost = new WandOfTransfusion();
		WandOfMagicMissile kept = new WandOfMagicMissile();
		assertTrue(lost.collect(hero.belongings.backpack));
		assertTrue(kept.collect(hero.belongings.backpack));
		assertTrue(holster.contains(lost));
		assertTrue(holster.contains(kept));
		kept.keptThoughLostInvent = true;
		revive(hero, lost, kept);
		kept.charge(hero, MagicalHolster.HOLSTER_SCALE_FACTOR);

		Hero restored = reload(hero);
		assertEquals(1, restored.buffs(Wand.Charger.class).size());
		assertTrue(restored.buffs(Wand.Charger.class).iterator().next().wand() instanceof WandOfMagicMissile);
	}

	@Test public void lostUnequippedStaffStaysInactiveAfterReload(){
		Hero hero = mage();
		MagesStaff staff = new MagesStaff(new WandOfTransfusion());
		assertTrue(staff.collect(hero.belongings.backpack));
		revive(hero);
		assertEquals(0, hero.buffs(Wand.Charger.class).size());

		Hero restored = reload(hero);
		assertEquals(0, restored.buffs(Wand.Charger.class).size());
	}

}
