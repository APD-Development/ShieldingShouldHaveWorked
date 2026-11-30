package com.shatteredpixel.shatteredpixeldungeon.actors.mobs;

import static org.junit.Assert.*;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.apd.HeadlessTestSupport;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.PlateArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.glyphs.Thorns;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.enchantments.Blazing;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Longsword;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Chris, Nov 30: examining a statue names its gear with the enchantment or glyph and the upgrade level. */
public class StatueGearDescriptionTest {
	private Hero oldHero;

	@Before public void setUp(){ HeadlessTestSupport.start(); oldHero = Dungeon.hero; Dungeon.hero = new Hero(); }
	@After public void tearDown(){ Dungeon.hero = oldHero; }

	@Test public void animatedStatueNamesWeaponEnchantmentAndLevel(){
		Statue s = new Statue();
		Longsword w = new Longsword(); w.level(2); w.enchant(new Blazing());
		s.weapon = w;
		String d = s.description();
		assertTrue(d, d.contains("_" + w.name() + " +2_"));
		assertTrue(d, w.name().toLowerCase().contains("blazing"));
		assertFalse("examining doesn't identify it", w.levelKnown);
	}

	@Test public void zeroLevelStillShowsPlusZero(){
		Statue s = new Statue();
		Longsword w = new Longsword(); w.level(0);
		s.weapon = w;
		assertTrue(s.description(), s.description().contains(w.name() + " +0"));
	}

	@Test public void armoredStatueNamesBothWithLevels(){
		ArmoredStatue s = new ArmoredStatue();
		Longsword w = new Longsword(); w.level(1); w.enchant(new Blazing());
		Armor a = new PlateArmor(); a.level(3); a.inscribe(new Thorns());
		s.weapon = w; s.armor = a;
		String d = s.description();
		assertTrue(d, d.contains(w.name() + " +1"));
		assertTrue(d, d.contains(a.name() + " +3"));
		assertTrue(d, a.name().toLowerCase().contains("thorn"));
	}
}
