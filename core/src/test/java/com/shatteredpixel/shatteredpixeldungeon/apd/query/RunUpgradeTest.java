package com.shatteredpixel.shatteredpixeldungeon.apd.query;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.shatteredpixel.shatteredpixeldungeon.apd.archive.ArchiveExporter;
import com.shatteredpixel.shatteredpixeldungeon.apd.archive.ArchiveImporter;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.Fact;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.GameFacts;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ItemEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.TelemetryVersion;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;

//Chris, Nov 28: runs recorded before 1.17 are upgraded, not just re-read. The upgrade is written into the run's stored data, travels
//in exports, the original log is kept untouched, and anything never recorded stays blank.
public class RunUpgradeTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final String RS = "r1-aaaaaaaaaaaa";
	private static final TelemetryVersion OLD = new TelemetryVersion(1, 16);

	private File oldRun( File root ){
		new SyntheticLog(root, "old", OLD, 100).start("run-old", 0, "WARRIOR", RS, 0, 30, false).enter(2)
				.registered("u1", "items.weapon.missiles.darts.Dart", 0, false, ItemEvents.ORIGIN_GENERATED).acquired("u1", "dart", 1, true, 0)
				.registered("u2", "items.weapon.missiles.darts.Dart", 0, false, ItemEvents.ORIGIN_GENERATED).seen("u2", "dart", 1)
				.lineage(ItemEvents.LIN_MERGE, "u2", "u1")
				.heal(3, true, "potion.healing").heal(4, true, "potion.healing")
				.tick(10).leave().end(LifecycleEvents.OUTCOME_DIED, "rat", 2, 2, 10).close(true);
		return new File(new File(root, "runs"), "old.apdlog");
	}

	@Test
	public void anOldRunIsUpgradedOnceAndItsOriginalIsUntouched() throws Exception {
		File root = tmp.newFolder("h");
		File log = oldRun(root);
		byte[] before = Files.readAllBytes(log.toPath());
		assertEquals(1, RunUpgrade.upgradeAll(root));
		assertEquals("already up to date", 0, RunUpgrade.upgradeAll(root));
		assertArrayEquals(before, Files.readAllBytes(log.toPath()));
		assertTrue(RunUpgrade.fileFor(root, "old").isFile());
	}

	@Test
	public void aNewRunGetsNoUpgrade() throws Exception {
		File root = tmp.newFolder("h");
		new SyntheticLog(root, "new", TelemetryVersion.CURRENT, 100).start("run-new", 0, "WARRIOR", RS, 0, 30, false).enter(1).leave()
				.end(LifecycleEvents.OUTCOME_DIED, "rat", 1, 1, 10).close(true);
		assertEquals(0, RunUpgrade.upgradeAll(root));
		assertFalse(RunUpgrade.fileFor(root, "new").isFile());
	}

	@Test
	public void theUpgradeIsPartOfTheRunAndMarkedDerived() throws Exception {
		File root = tmp.newFolder("h");
		oldRun(root);
		Catalog c = new DatasetStore(root).load();
		Dataset pick = c.dataset(FactDatasets.idOf(GameFacts.PICKUP_INTO_STACK));
		assertEquals(1, pick.rows.size());
		assertEquals(Fact.PROV_DERIVED, pick.rows.get(0).prov(pick.def.indexOf(FactDatasets.SUBJECT)));
		Dataset heal = c.dataset(FactDatasets.idOf(GameFacts.HEAL_EFFECT));
		Row end = heal.rows.get(heal.rows.size() - 1);
		assertEquals(7, end.num(heal.def.indexOf(FactDatasets.valueColumn(GameFacts.HEAL_EFFECT.values().get(0)))));
		//the floor summary: seen % was never recorded and stays blank, never 0
		Dataset floor = c.dataset(FactDatasets.idOf(GameFacts.FLOOR_EXPLORED));
		Row f = floor.rows.get(0);
		assertFalse(f.isKnown(floor.def.indexOf(FactDatasets.valueColumn(GameFacts.FLOOR_EXPLORED.values().get(0)))));
		assertEquals(Fact.PROV_DERIVED, f.prov(floor.def.indexOf(FactDatasets.valueColumn(GameFacts.FLOOR_EXPLORED.values().get(6)))));
	}

	@Test
	public void anExportCarriesTheUpgradeAndAnImportKeepsIt() throws Exception {
		File root = tmp.newFolder("h");
		File log = oldRun(root);
		byte[] original = Files.readAllBytes(log.toPath());
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ArchiveExporter.Report er = ArchiveExporter.export(root, out, "test", 5L);
		assertTrue(er.summary(), er.ok);
		assertEquals(1, er.upgradeFiles);
		File other = tmp.newFolder("other");
		ArchiveImporter.Report ir = ArchiveImporter.importArchive(other, new ByteArrayInputStream(out.toByteArray()));
		assertTrue(ir.summary(), ir.ok);
		assertEquals(1, ir.upgrades);
		assertArrayEquals(original, Files.readAllBytes(new File(new File(other, "runs"), "old.apdlog").toPath()));
		assertArrayEquals(Files.readAllBytes(RunUpgrade.fileFor(root, "old").toPath()), Files.readAllBytes(RunUpgrade.fileFor(other, "old").toPath()));
	}
}
