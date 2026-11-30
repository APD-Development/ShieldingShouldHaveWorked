package com.shatteredpixel.shatteredpixeldungeon.apd;

import com.badlogic.gdx.Gdx;

//The owner's feature switches. Every one is OFF in the normal build. A private test build adds the asset "apd/features.txt"
//(see android/build.gradle, -PapdTestBuild), whose lines name the switches to turn on:
//  testBuild        shows the "PRIVATE TEST BUILD" banner
//  grudge           hidden Cleric Grudge humor; enabled in Developer and approved Alpha-Testers builds
//  demoUnlock       the UIMSD unlock gate and its demo
//  clericPlayable   Cleric can be picked to start a run (the un-ban; the ruleset changes only for runs played this way)
//  leaderboards     run submission and leaderboards (Chris, Nov 30: on for the Dec 1 launch, see LEADERBOARDS_IN_THIS_RELEASE)
//  support          "Support the developer" (in-app support purchases) and "Join the Discord" (Chris, Nov 30: on for the Dec 1 launch)
//Unknown lines and '#' comments are ignored. Tests can set the switches directly.
public final class ApdFeatures {

	//THE central switch for the Cleric Grudge / Lore feature (its UI, settings, popups, counters, notifications and background tracking all
	//read grudge() and nothing else). Public releases remain gated while approved test builds can enable it.
	//Alpha-Testers enable extendedPlayback and grudge; the Developer build uses testBuild.
	//(Cleric as a playable class is a separate switch, clericPlayable, and is not affected.)
	public static final boolean GRUDGE_LORE_IN_THIS_RELEASE = false;

	//Chris, Nov 30: leaderboards, donations and the Discord link go live with the Dec 1 launch, in every build.
	public static final boolean LEADERBOARDS_IN_THIS_RELEASE = true;
	public static final boolean SUPPORT_IN_THIS_RELEASE = true;

	private static boolean loaded;
	private static boolean testBuild, grudge, demoUnlock, clericPlayable, extendedPlayback, leaderboards, support;

	private ApdFeatures(){}

	public static synchronized boolean extendedPlayback(){ ensure(); return testBuild || extendedPlayback; }
	public static synchronized boolean testBuild(){ ensure(); return testBuild; }
	public static synchronized boolean grudge(){ ensure(); return (GRUDGE_LORE_IN_THIS_RELEASE || testBuild || extendedPlayback) && grudge; }
	public static synchronized boolean demoUnlock(){ ensure(); return demoUnlock; }
	public static synchronized boolean clericPlayable(){ ensure(); return clericPlayable; }
	//"Submit to leaderboard" after a run, the Leaderboards in Community and the "Submit runs to leaderboards" setting
	public static synchronized boolean leaderboards(){ ensure(); return LEADERBOARDS_IN_THIS_RELEASE || leaderboards; }
	//"Support the developer" and "Join the Discord" in APD Settings (a Support section that only exists with this on)
	public static synchronized boolean support(){ ensure(); return SUPPORT_IN_THIS_RELEASE || support; }

	private static void ensure(){
		if (loaded) return;
		//An early settings/scene lookup can happen before Android has installed its file service.
		//Keep the switches off for that lookup, but retry once the packaged assets can be read.
		if (Gdx.files == null) return;
		loaded = true;
		try {
			if (Gdx.files.internal( "apd/features.txt" ).exists()){
				parse( Gdx.files.internal( "apd/features.txt" ).readString( "UTF-8" ) );
			}
		} catch (Exception e){
			//a missing or unreadable file means every switch stays off
		}
	}

	public static synchronized void parse( String text ){
		testBuild = grudge = demoUnlock = clericPlayable = extendedPlayback = leaderboards = support = false;
		loaded = true;
		for (String raw : text.split( "\\r?\\n" )){
			String s = raw.trim();
			if (s.startsWith( "#" )) continue;
			switch (s){
				case "extendedPlayback": extendedPlayback = true; break;
				case "testBuild": testBuild = true; break;
				case "grudge": grudge = true; break;
				case "demoUnlock": demoUnlock = true; break;
				case "clericPlayable": clericPlayable = true; break;
				case "leaderboards": leaderboards = true; break;
				case "support": support = true; break;
			}
		}
	}

	//tests only: back to the normal build
	public static synchronized void resetForTest(){
		testBuild = grudge = demoUnlock = clericPlayable = extendedPlayback = leaderboards = support = false;
		loaded = true;
	}
}

