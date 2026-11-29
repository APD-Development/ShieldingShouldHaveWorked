package com.shatteredpixel.shatteredpixeldungeon.apd;

import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Chris, Nov 29 2026: the Android build shows ADHDPD on the listed screens only; desktop keeps ADHD Pixel Dungeon. */
public class ApdBrandTest {

	@Before public void setup(){ HeadlessTestSupport.start(); Messages.setup(Languages.ENGLISH); }
	@After public void restore(){ ApdBrand.androidForTests = null; Messages.setup(Languages.ENGLISH); }

	private static File messagesDir(){
		//core tests run from core/src/main/assets (see core/build.gradle)
		File d = new File("messages");
		if (!d.isDirectory()) d = new File("src/main/assets/messages");
		assertTrue("messages folder found", d.isDirectory());
		return d;
	}

	@Test public void headlessDefaultIsTheDesktopName(){
		assertEquals("ADHD Pixel Dungeon", ApdBrand.name());
		assertEquals("ADHD\nPIXEL DUNGEON", ApdBrand.welcomeHeading());
	}

	@Test public void androidNamesAndHeading(){
		ApdBrand.androidForTests = true;
		assertEquals("ADHDPD", ApdBrand.name());
		assertEquals("ADHDPD", ApdBrand.welcomeHeading());
		ApdBrand.androidForTests = false;
		assertEquals("ADHD Pixel Dungeon", ApdBrand.name());
	}

	//every language file: on Android the listed keys lose "ADHD Pixel Dungeon", every other key is byte-for-byte the same
	@Test public void everyLanguageRenamesOnlyTheListedKeys() throws Exception {
		File[] dirs = messagesDir().listFiles(File::isDirectory);
		int files = 0, renamed = 0;
		for (File dir : dirs){
			File[] props = dir.listFiles((d, n) -> n.endsWith(".properties"));
			for (File f : props){
				Properties p = new Properties();
				try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)){ p.load(r); }
				files++;
				for (String key : p.stringPropertyNames()){
					String value = p.getProperty(key);
					ApdBrand.androidForTests = false;
					assertEquals("desktop keeps " + f.getName() + " " + key, value, ApdBrand.forKey(key, value));
					ApdBrand.androidForTests = true;
					String android = ApdBrand.forKey(key, value);
					if (ApdBrand.RENAMED_KEYS.contains(key)){
						assertFalse(f.getName() + " " + key + " still says the full name on Android", android.contains("ADHD Pixel Dungeon"));
						if (value.contains("ADHD Pixel Dungeon")){
							assertTrue(android.contains("ADHDPD"));
							renamed++;
						}
					} else {
						assertEquals("not on Chris's list, unchanged: " + f.getName() + " " + key, value, android);
					}
				}
			}
		}
		assertTrue("all language files read", files > 100);
		assertTrue("the English and translated lines were renamed: " + renamed, renamed >= 150);
	}

	@Test public void listedEnglishScreensReadADHDPDOnAndroid(){
		ApdBrand.androidForTests = true;
		String[][] lines = {
				{"scenes.welcomescene.update_intro", "ADHDPD has been updated!"},
				{"scenes.welcomescene.patch_intro", "ADHDPD has been patched!"},
				{"scenes.welcomescene.save_warning", "ADHDPD was interrupted"},
				{"scenes.welcomescene.what_msg", "future version of ADHDPD"},
				{"ui.updatenotification$wndupdate.desc", "ADHDPD is regularly updated"},
				{"scenes.titlescene$changesbutton.desc", "ADHDPD is regularly updated"},
				{"windows.wndvictorycongrats.thank_you", "playing ADHDPD!"},
				{"windows.wndranking$statstab.copy_seed_desc", "new game in ADHDPD?"},
		};
		for (String[] l : lines){
			String text = Messages.get(l[0]);
			assertTrue(l[0] + ": " + text, text.contains(l[1]));
			assertFalse(text.contains("ADHD Pixel Dungeon"));
		}
		ApdBrand.androidForTests = false;
		assertTrue(Messages.get("windows.wndvictorycongrats.thank_you").contains("ADHD Pixel Dungeon"));
	}

	@Test public void creditsAndBirthdayLinesAreNeverRenamed(){
		ApdBrand.androidForTests = true;
		assertTrue(Messages.get("items.food.pasty.shattered_desc").contains("Shattered Pixel Dungeon"));
		assertTrue(Messages.get("items.food.pasty.vanilla_desc").contains("Pixel Dungeon"));
	}
}
