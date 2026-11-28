package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ui.Component;

//Every habit setting of the bot, one button each; a tap moves it to its next value. "Auto" means the bot does what it
//did before the setting existed. Settings the bot does not act on yet say so, and are still written into every run's
//summary so nothing is hidden.
class WndBotSettings extends Window {

	WndBotSettings(final SimProfile p){
		super();
		int width = PixelScene.landscape() ? 240 : 150;
		int height = (int) (PixelScene.uiCamera.height * 0.8f);
		ScrollPane pane = new ScrollPane(new Component());
		add(pane);
		Component c = pane.content();
		float y = 0;
		for (final BotSettings.Def d : BotSettings.ALL){
			RedButton b = new RedButton(label(p, d), 6){
				@Override protected void onClick(){
					p.habits.cycle(d.key);
					p.save();
					text(label(p, d));
				}
			};
			b.multiline = true;
			b.setRect(0, y, width, 20);
			c.add(b);
			y += 22;
		}
		c.setSize(width, y);
		//the window is placed first: the list inside it takes its place on screen from the window
		resize(width, height);
		pane.setRect(0, 0, width, height);
	}

	private static String label(SimProfile p, BotSettings.Def d){
		return d.title + ": " + p.habits.get(d.key) + (d.built ? "" : "\n(recorded only, the bot does not act on it yet)");
	}
}
