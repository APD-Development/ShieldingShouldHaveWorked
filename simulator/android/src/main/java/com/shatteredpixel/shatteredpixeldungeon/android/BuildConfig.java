package com.shatteredpixel.shatteredpixeldungeon.android;

//The game's launcher (shared with the simulator app) reads the build's commit from a BuildConfig in this package.
//The simulator app's generated one lives in its own package, so this passes the value on.
public final class BuildConfig {
	private BuildConfig(){}
	public static final String APD_COMMIT = com.shatteredpixel.shatteredpixeldungeon.apdsim.BuildConfig.APD_COMMIT;
}
