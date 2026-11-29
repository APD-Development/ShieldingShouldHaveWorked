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

package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.apd.support.SupportStore;
import com.watabou.noosa.Game;

import java.util.List;

//"Support the developer": the store's support products with the store's own prices. Off unless ApdFeatures.support().
public final class WndSupport {

	private WndSupport(){}

	public static void open(){
		SupportStore.Platform store = SupportStore.platform;
		if (store == null){ show(new WndMessage(SupportStore.message(SupportStore.Outcome.UNAVAILABLE))); return; }
		store.products(list -> Game.runOnRenderThread(() -> choose(SupportStore.ordered(list))));
	}

	private static void choose( List<SupportStore.Product> products ){
		if (products.isEmpty()){ show(new WndMessage(SupportStore.message(SupportStore.Outcome.UNAVAILABLE))); return; }
		String[] labels = new String[products.size() + 1];
		for (int i = 0; i < products.size(); i++) labels[i] = products.get(i).title + ": " + products.get(i).price;
		labels[products.size()] = "Not now";
		show(new WndOptions("Support the developer", SupportStore.NOTE, labels){
			@Override protected void onSelect( int index ){
				if (index < 0 || index >= products.size()) return;
				SupportStore.Platform store = SupportStore.platform;
				if (store == null) return;
				store.buy(products.get(index).id, o -> Game.runOnRenderThread(() -> show(new WndMessage(SupportStore.message(o)))));
			}
		});
	}

	public static void discord(){
		if (SupportStore.discordShown()) ShatteredPixelDungeon.platform.openURI(SupportStore.DISCORD_INVITE);
	}

	private static void show( com.watabou.noosa.Gizmo w ){
		ShatteredPixelDungeon.scene().addToFront(w);
	}
}
