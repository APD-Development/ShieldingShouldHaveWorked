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

package com.shatteredpixel.shatteredpixeldungeon.android;

import android.app.Activity;

import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.ConsumeParams;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;
import com.shatteredpixel.shatteredpixeldungeon.apd.support.SupportStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

// "Support the developer" through Google Play billing. The products are one-time, consumable in-app products: a completed
// purchase is consumed right away so it can be bought again, and it unlocks nothing. Only created when ApdFeatures.support().
final class PlaySupportStore implements SupportStore.Platform {

	private final Activity activity;
	private BillingClient client; //made on first use, so nothing touches billing unless the player opens Support the developer
	private final Map<String, ProductDetails> details = new HashMap<>();
	private Consumer<SupportStore.Outcome> waiting;

	PlaySupportStore( Activity activity ){
		this.activity = activity;
	}

	private synchronized BillingClient client(){
		if (client == null){
			client = BillingClient.newBuilder(activity)
					.setListener(this::updated)
					.enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
					.enableAutoServiceReconnection()
					.build();
		}
		return client;
	}

	private void connected( Runnable then, Runnable failed ){
		BillingClient client = client();
		if (client.isReady()){ then.run(); return; }
		client.startConnection(new BillingClientStateListener(){
			@Override public void onBillingSetupFinished( BillingResult r ){
				if (r.getResponseCode() == BillingClient.BillingResponseCode.OK){
					finishLeftovers();
					then.run();
				} else failed.run();
			}
			@Override public void onBillingServiceDisconnected(){}
		});
	}

	@Override
	public void products( Consumer<List<SupportStore.Product>> done ){
		connected(() -> {
			List<QueryProductDetailsParams.Product> ask = new ArrayList<>();
			for (String id : SupportStore.PRODUCTS){
				ask.add(QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(BillingClient.ProductType.INAPP).build());
			}
			client().queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(ask).build(), (r, result) -> {
				List<SupportStore.Product> out = new ArrayList<>();
				if (r.getResponseCode() == BillingClient.BillingResponseCode.OK && result != null){
					synchronized (details){
						for (ProductDetails d : result.getProductDetailsList()){
							ProductDetails.OneTimePurchaseOfferDetails offer = d.getOneTimePurchaseOfferDetails();
							if (offer == null) continue;
							details.put(d.getProductId(), d);
							out.add(new SupportStore.Product(d.getProductId(), d.getName(), offer.getFormattedPrice()));
						}
					}
				}
				done.accept(out);
			});
		}, () -> done.accept(new ArrayList<>()));
	}

	@Override
	public void buy( String productId, Consumer<SupportStore.Outcome> done ){
		ProductDetails d;
		synchronized (details){ d = details.get(productId); }
		if (d == null){ done.accept(SupportStore.Outcome.UNAVAILABLE); return; }
		final ProductDetails product = d;
		connected(() -> activity.runOnUiThread(() -> {
			List<BillingFlowParams.ProductDetailsParams> list = new ArrayList<>();
			list.add(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).build());
			synchronized (this){ waiting = done; }
			BillingResult r = client().launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(list).build());
			if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) failed(r.getResponseCode());
		}), () -> done.accept(SupportStore.Outcome.UNAVAILABLE));
	}

	private void updated( BillingResult r, List<Purchase> purchases ){
		if (r.getResponseCode() != BillingClient.BillingResponseCode.OK || purchases == null){
			failed(r.getResponseCode() == BillingClient.BillingResponseCode.OK ? BillingClient.BillingResponseCode.ERROR : r.getResponseCode());
			return;
		}
		boolean pending = false;
		for (Purchase p : purchases){
			if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED) consume(p);
			else if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) pending = true;
		}
		answer(pending ? SupportStore.Outcome.PENDING : SupportStore.Outcome.THANKS);
	}

	//a pending purchase that completed while the game was closed is finished here
	private void finishLeftovers(){
		client().queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(), (r, list) -> {
			if (r.getResponseCode() != BillingClient.BillingResponseCode.OK || list == null) return;
			for (Purchase p : list) if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED) consume(p);
		});
	}

	private void consume( Purchase p ){
		client().consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(), (r, token) -> {});
	}

	//an earlier purchase that was never consumed blocks buying the same product again: finish it, then the player can retry
	private void failed( int code ){
		if (code == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) finishLeftovers();
		answer(outcomeOf(code));
	}

	private void answer( SupportStore.Outcome o ){
		Consumer<SupportStore.Outcome> w;
		synchronized (this){ w = waiting; waiting = null; }
		if (w != null) w.accept(o);
	}

	private static SupportStore.Outcome outcomeOf( int code ){
		switch (code){
			case BillingClient.BillingResponseCode.OK: return SupportStore.Outcome.THANKS;
			case BillingClient.BillingResponseCode.USER_CANCELED: return SupportStore.Outcome.CANCELLED;
			case BillingClient.BillingResponseCode.BILLING_UNAVAILABLE:
			case BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE:
			case BillingClient.BillingResponseCode.SERVICE_DISCONNECTED:
			case BillingClient.BillingResponseCode.ITEM_UNAVAILABLE:
			case BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED:
			case BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED:
			case BillingClient.BillingResponseCode.NETWORK_ERROR: return SupportStore.Outcome.UNAVAILABLE;
			default: return SupportStore.Outcome.FAILED;
		}
	}
}
