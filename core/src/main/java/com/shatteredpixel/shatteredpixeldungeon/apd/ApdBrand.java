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
package com.shatteredpixel.shatteredpixeldungeon.apd;

import com.watabou.utils.DeviceCompat;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * The game's name as players see it. Google Play pulls third-party apps with "Pixel Dungeon" in the name,
 * so the Android build says ADHDPD (Chris, Nov 29 2026). Desktop/Steam keeps ADHD Pixel Dungeon until he decides.
 * Only the screens Chris listed use this: About, credits, the GPL window, the support prompt, the birthday lines
 * and the Changes history keep their wording on every platform.
 */
public final class ApdBrand {

	public static final String FULL = "ADHD Pixel Dungeon";
	public static final String ANDROID = "ADHDPD";

	/** Message keys whose "ADHD Pixel Dungeon" becomes ADHDPD on Android, in every language. */
	public static final Set<String> RENAMED_KEYS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
			"scenes.welcomescene.update_intro",
			"scenes.welcomescene.patch_intro",
			"scenes.welcomescene.save_warning",
			"scenes.welcomescene.what_msg",
			"ui.updatenotification$wndupdate.desc",
			"scenes.titlescene$changesbutton.desc",
			"windows.wndvictorycongrats.thank_you",
			"windows.wndranking$statstab.copy_seed_desc"
	)));

	/** Tests only: force the Android or desktop name. null = the real platform. */
	public static Boolean androidForTests = null;

	private ApdBrand() {}

	public static boolean android(){
		return androidForTests != null ? androidForTests : DeviceCompat.isAndroid();
	}

	/** "ADHDPD" on Android, "ADHD Pixel Dungeon" elsewhere. */
	public static String name(){
		return android() ? ANDROID : FULL;
	}

	/** The welcome screen heading: one line on Android, two elsewhere. */
	public static String welcomeHeading(){
		return android() ? ANDROID : "ADHD\nPIXEL DUNGEON";
	}

	/** Message text for a looked-up key (lower case), renamed on Android when the key is one of {@link #RENAMED_KEYS}. */
	public static String forKey(String key, String value){
		if (value == null || !android() || !RENAMED_KEYS.contains(key)) return value;
		return value.replace(FULL, ANDROID);
	}
}
