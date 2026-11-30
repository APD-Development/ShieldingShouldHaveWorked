package com.shatteredpixel.shatteredpixeldungeon.apd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;

import org.junit.After;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

//Chris, Nov 29: run submission and leaderboards stay OFF in every Play build until he says otherwise.
public class LeaderboardSwitchTest {

	@After
	public void reset(){
		ApdFeatures.resetForTest();
	}

	@Test
	public void onInEveryBuildForTheLaunch(){
		//Chris, Nov 30: leaderboards go live with the Dec 1 launch, with or without a feature file
		ApdFeatures.resetForTest();
		assertTrue(ApdFeatures.LEADERBOARDS_IN_THIS_RELEASE);
		assertTrue(ApdFeatures.leaderboards());
		ApdFeatures.parse("testBuild\ngrudge\n");
		assertTrue(ApdFeatures.leaderboards());
		ApdFeatures.parse("leaderboards\n");
		assertTrue(ApdFeatures.leaderboards());
	}

	//The Play bundle is built without -PapdTestBuild and without a P build name, so it gets no feature file at all. Only the private
	//developer build's file names the switch; the Alpha-Testers file doesn't.
	@Test
	public void onlyTheDeveloperBuildTurnsItOn() throws Exception {
		String gradle = new String(Files.readAllBytes(new File("../../../../android/build.gradle").toPath()), StandardCharsets.UTF_8);
		int lines = 0;
		for (String line : gradle.split("\n")){
			if (!line.contains("leaderboards")) continue;
			lines++;
			assertTrue(line, line.contains("apdFeaturesFile.text"));
		}
		assertEquals(1, lines);
		assertTrue(gradle.contains("if (project.hasProperty('apdTestBuild')) {"));
	}

	@Test
	public void theSettingStartsOff(){
		HeadlessTestSupport.start();
		assertFalse(SPDSettings.apdLeaderboardSubmit());
	}
}
