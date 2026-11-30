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

package com.shatteredpixel.shatteredpixeldungeon.apd.support;

import com.shatteredpixel.shatteredpixeldungeon.apd.ApdFeatures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

//"Support the developer" (Chris, Nov 29): in-app support purchases through the store the game was installed from (Google Play
//billing on Play, Steam's payment system on Steam). A purchase unlocks nothing and changes nothing in the game, the
//leaderboards or prize eligibility. Off unless ApdFeatures.support(). The game never mentions paying any other way and never
//links to an outside payment page; the only outside link here is "Join the Discord".
public final class SupportStore {

	private SupportStore(){}

	//the product ids, cheapest first. The same ids are set up in Play Console (one-time, consumable) and Steamworks.
	//Chris, Nov 30: six tiers, US$2, 5, 10, 25, 50 and 100 (prices are set in each store; the number in the id is the US price).
	public static final List<String> PRODUCTS = Collections.unmodifiableList(java.util.Arrays.asList(
			"support_2", "support_5", "support_10", "support_25", "support_50", "support_100"));

	//the Discord invite. Empty = no "Join the Discord" button.
	public static final String DISCORD_INVITE = "https://discord.gg/YmcbvRXf9";

	public static final String NOTE = "Supporting the game is a one-time purchase through your store. It unlocks nothing and changes nothing: "
			+ "not the game, not the leaderboards, not who can win a prize. It helps me keep making the game.";

	public static final class Product {
		public final String id, title, price;
		public Product( String id, String title, String price ){ this.id = id; this.title = title; this.price = price; }
	}

	public enum Outcome { THANKS, PENDING, CANCELLED, UNAVAILABLE, FAILED }

	//what the platform's store does. Calls back on any thread; the window moves the answer to the render thread.
	public interface Platform {
		//the support products this store sells, with its own prices, in PRODUCTS order; empty when the store can't sell right now
		void products( Consumer<List<Product>> done );
		//starts the store's purchase screen. A completed purchase is consumed so it can be bought again.
		void buy( String productId, Consumer<Outcome> done );
	}

	public static volatile Platform platform = null;

	public static boolean shown(){
		return ApdFeatures.support() && platform != null;
	}

	public static boolean discordShown(){
		return ApdFeatures.support() && !DISCORD_INVITE.isEmpty();
	}

	//keeps only known products, in PRODUCTS order
	public static List<Product> ordered( List<Product> fromStore ){
		List<Product> out = new ArrayList<>();
		if (fromStore == null) return out;
		for (String id : PRODUCTS) for (Product p : fromStore) if (p != null && id.equals(p.id)){ out.add(p); break; }
		return out;
	}

	public static String message( Outcome o ){
		switch (o){
			case THANKS: return "Thank you! That really helps.";
			case PENDING: return "Your purchase is waiting on the store. It finishes on its own once the store confirms it.";
			case CANCELLED: return "No purchase was made.";
			case UNAVAILABLE: return "The store isn't available right now. Try again later.";
			default: return "Something went wrong with the store. No purchase was made.";
		}
	}
}
