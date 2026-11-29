package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.badlogic.gdx.graphics.Pixmap;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.tiles.DungeonTilemap;
import com.watabou.gltextures.SmartTexture;
import com.watabou.noosa.Image;

import java.util.List;
import java.util.Map;

//Colours laid over the dungeon while a bot plays (Visual), one tile each:
//SEEN: tiles the hero has never seen in red, tiles he has walked on in green, seen but not walked on left clear.
//SEARCHED: every spot the bot searched on purpose in blue, stronger the more often.
//PATH: the way to wherever the bot is heading right now in yellow, the destination in orange.
//One pixel per tile, stretched to tile size, redrawn a few times a second.
final class SimOverlay extends Image {

	static final String[] MODES = {"off", "seen and walked", "searched", "planned path"};
	static int mode;

	private final SimRuntime sim;
	private Pixmap pix;
	private SmartTexture tex;
	private int tick, drawnMode = -1, drawnDepth = -1;

	SimOverlay(SimRuntime sim){
		super();
		this.sim = sim;
	}

	@Override
	public void update(){
		super.update();
		Level level = Dungeon.level;
		if (level == null || sim.bot == null || mode == 0){
			visible = false;
			return;
		}
		visible = true;
		if (++tick % 6 != 0 && drawnMode == mode && drawnDepth == Dungeon.depth) return;
		int w = level.width(), h = level.height();
		if (pix == null || pix.getWidth() != w || pix.getHeight() != h){
			if (pix != null) pix.dispose();
			pix = new Pixmap(w, h, Pixmap.Format.RGBA8888);
			tex = new SmartTexture(pix);
			texture(tex);
			scale.set(DungeonTilemap.SIZE);
			x = 0; y = 0;
		}
		pix.setColor(0);
		pix.fill();
		SimBot bot = sim.bot;
		if (mode == 1){
			for (int c = 0; c < level.length(); c++){
				boolean seen = level.visited[c] || level.mapped[c];
				if (!seen) pix.drawPixel(c % w, c / w, 0xFF000050);
				else if (bot.walkedCells.contains(c)) pix.drawPixel(c % w, c / w, 0x00FF0055);
			}
		} else if (mode == 2){
			for (Map.Entry<Integer, Integer> e : bot.searchCounts.entrySet()){
				int c = e.getKey();
				int alpha = Math.min(0xDD, 0x55 + 0x44 * (e.getValue() - 1));
				pix.drawPixel(c % w, c / w, 0x2266FF00 | alpha);
			}
		} else if (mode == 3){
			List<Integer> path = bot.plannedPath();
			for (int i = 0; i < path.size(); i++){
				int c = path.get(i);
				pix.drawPixel(c % w, c / w, i == path.size() - 1 ? 0xFF880099 : 0xFFEE0066);
			}
		}
		tex.bitmap(pix);
		drawnMode = mode;
		drawnDepth = Dungeon.depth;
	}

	@Override
	public void destroy(){
		super.destroy();
		if (pix != null){ pix.dispose(); pix = null; }
		if (tex != null){ tex.delete(); tex = null; }
	}
}
