package com.shatteredpixel.shatteredpixeldungeon.apd.support;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.shatteredpixel.shatteredpixeldungeon.apd.ApdFeatures;

import org.junit.After;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

//Chris, Nov 29: "Support the developer" uses the store's own payment (Play billing, Steam), is off in Play builds until he says,
//and the game never mentions paying any other way or links to an outside payment page. Supporting changes nothing in the game.
public class SupportStoreTest {

	@After public void reset(){
		ApdFeatures.resetForTest();
		SupportStore.platform = null;
	}

	private static final SupportStore.Platform FAKE = new SupportStore.Platform(){
		public void products( java.util.function.Consumer<List<SupportStore.Product>> done ){ done.accept(new ArrayList<>()); }
		public void buy( String id, java.util.function.Consumer<SupportStore.Outcome> done ){ done.accept(SupportStore.Outcome.CANCELLED); }
	};

	@Test public void shownInTheNormalBuildWhenTheStoreIsThere(){
		//Chris, Nov 30: donations go live with the Dec 1 launch
		ApdFeatures.resetForTest();
		SupportStore.platform = FAKE;
		assertTrue(ApdFeatures.SUPPORT_IN_THIS_RELEASE);
		assertTrue(SupportStore.shown());
		ApdFeatures.parse("support\n");
		assertTrue(SupportStore.shown());
		SupportStore.platform = null;
		assertFalse("no store on this platform", SupportStore.shown());
	}

	@Test public void onlyTheDeveloperBuildTurnsItOn() throws Exception {
		String gradle = new String(Files.readAllBytes(new File("../../../../android/build.gradle").toPath()), StandardCharsets.UTF_8);
		int lines = 0;
		for (String line : gradle.split("\n")){
			if (!line.contains("\\nsupport\\n")) continue;
			lines++;
			assertTrue(line, line.contains("apdFeaturesFile.text"));
		}
		assertEquals(1, lines);
	}

	@Test public void joinTheDiscordInTheNormalBuild(){
		ApdFeatures.resetForTest();
		assertTrue(SupportStore.discordShown());
		ApdFeatures.parse("support\n");
		assertTrue(SupportStore.discordShown());
		assertEquals("https://discord.gg/YmcbvRXf9", SupportStore.DISCORD_INVITE);
	}

	@Test public void sixTiersCheapestFirst(){
		//Chris, Nov 30: $2, $5, $10, $25, $50, $100
		assertEquals(Arrays.asList("support_2", "support_5", "support_10", "support_25", "support_50", "support_100"), SupportStore.PRODUCTS);
	}

	@Test public void productsKeepTheGamesOrderAndDropUnknownOnes(){
		List<SupportStore.Product> store = Arrays.asList(new SupportStore.Product("support_100", "$100", "$100.00"),
				new SupportStore.Product("other_thing", "Other", "$1.00"), new SupportStore.Product("support_2", "$2", "$2.00"),
				new SupportStore.Product("support_small", "Old id", "$1.99"), new SupportStore.Product("support_25", "$25", "$25.00"), null);
		List<SupportStore.Product> out = SupportStore.ordered(store);
		assertEquals(3, out.size());
		assertEquals("support_2", out.get(0).id);
		assertEquals("support_25", out.get(1).id);
		assertEquals("support_100", out.get(2).id);
		assertTrue(SupportStore.ordered(null).isEmpty());
	}

	@Test public void everyOutcomeHasPlainWordsAndNoneClaimsAPurchaseThatDidntHappen(){
		for (SupportStore.Outcome o : SupportStore.Outcome.values()) assertFalse(SupportStore.message(o).isEmpty());
		assertTrue(SupportStore.message(SupportStore.Outcome.CANCELLED).contains("No purchase was made"));
		assertTrue(SupportStore.message(SupportStore.Outcome.FAILED).contains("No purchase was made"));
		assertTrue(SupportStore.NOTE.contains("unlocks nothing"));
		assertTrue(SupportStore.NOTE.contains("not who can win a prize"));
	}

	//no other way to pay is named anywhere the support feature shows text, and the only outside link is the Discord invite
	@Test public void noOutsidePaymentIsMentionedOrLinked() throws Exception {
		Pattern outside = Pattern.compile("(?i)paypal|patreon|ko-?fi|cash ?app|venmo|zelle|buy ?me ?a ?coffee|donat|http");
		String[] files = {
				"../../../src/main/java/com/shatteredpixel/shatteredpixeldungeon/apd/support/SupportStore.java",
				"../../../src/main/java/com/shatteredpixel/shatteredpixeldungeon/windows/WndSupport.java",
				"../../../../android/src/main/java/com/shatteredpixel/shatteredpixeldungeon/android/PlaySupportStore.java" };
		for (String f : files){
			String text = new String(Files.readAllBytes(new File(f).toPath()), StandardCharsets.UTF_8);
			//the license header is upstream text with a gnu.org link; check everything after it
			text = text.substring(text.indexOf("package "));
			text = text.replace(SupportStore.DISCORD_INVITE, "DISCORD_INVITE");
			assertFalse(f, outside.matcher(text).find());
		}
		String pane = new String(Files.readAllBytes(new File("../../../src/main/java/com/shatteredpixel/shatteredpixeldungeon/windows/APDSettingsPane.java").toPath()), StandardCharsets.UTF_8);
		for (String line : pane.split("\n")) if (line.contains("ApdSettingsSection.SUPPORT,")) assertFalse(line, outside.matcher(line).find());
		assertTrue(SupportStore.DISCORD_INVITE.isEmpty() || SupportStore.DISCORD_INVITE.matches("https://discord\\.(gg|com/invite)/[A-Za-z0-9-]+"));
	}

	@Test public void theSupportSectionOnlyAppearsWhenItHasSomething() throws Exception {
		String pane = new String(Files.readAllBytes(new File("../../../src/main/java/com/shatteredpixel/shatteredpixeldungeon/windows/APDSettingsPane.java").toPath()), StandardCharsets.UTF_8);
		assertTrue(pane.contains("if(choice==ApdSettingsSection.SUPPORT&&btnSupport==null&&btnDiscord==null)continue;"));
		assertTrue(pane.contains("if (com.shatteredpixel.shatteredpixeldungeon.apd.support.SupportStore.shown()){"));
		assertTrue(pane.contains("if (com.shatteredpixel.shatteredpixeldungeon.apd.support.SupportStore.discordShown()){"));
	}
}
