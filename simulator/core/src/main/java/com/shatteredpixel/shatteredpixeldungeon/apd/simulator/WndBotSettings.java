package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.ui.Component;

import java.util.ArrayList;
import java.util.List;

//The bot's habit settings as one list: a heading for each group, then a slim row for each setting with its name on the
//left and its value on the right. A tap on a row moves the setting to its next value. A value that is not "Auto" is
//shown in yellow, so what has been changed stands out. The rows are not buttons, so a swipe anywhere scrolls the list.
class WndBotSettings extends Window {

	private static final int ROW = 15;
	private static final int TITLE = 0xFFFF44, HEAD = 0x7FB8FF, CHANGED = 0xFFFF44, AUTO = 0xAAAAAA, OFF = 0x888888;

	private final SimProfile profile;
	private final int width;
	private final List<Object[]> rows = new ArrayList<>();   //{setting, top, value text, name text}

	WndBotSettings(final SimProfile p){
		super();
		profile = p;
		width = PixelScene.landscape() ? 240 : 150;
		int height = (int) (PixelScene.uiCamera.height * 0.86f);

		RenderedTextBlock title = PixelScene.renderTextBlock("Bot settings", 9);
		title.hardlight(TITLE);
		title.setPos(0, 0);
		add(title);
		RenderedTextBlock hint = PixelScene.renderTextBlock("Tap a setting to change it. Auto: the bot plays as it did before this setting existed.", 5);
		hint.maxWidth(width);
		hint.hardlight(AUTO);
		hint.setPos(0, title.bottom() + 2);
		add(hint);
		float top = hint.bottom() + 3;

		ScrollPane pane = new ScrollPane(new Component()){
			@Override public void onClick(float x, float y){
				for (Object[] r : rows){
					float rowTop = (Float) r[1];
					if (y >= rowTop && y < rowTop + ROW){
						BotSettings.Def d = (BotSettings.Def) r[0];
						profile.habits.cycle(d.key);
						profile.save();
						show(r);
						return;
					}
				}
			}
		};
		add(pane);
		Component c = pane.content();
		float y = 0;
		int stripe = 0;
		for (String[] group : BotSettings.GROUPS){
			RenderedTextBlock head = PixelScene.renderTextBlock(group[0].toUpperCase(java.util.Locale.ROOT), 6);
			head.hardlight(HEAD);
			head.setPos(1, y + 4);
			c.add(head);
			y = head.bottom() + 2;
			for (int i = 1; i < group.length; i++){
				BotSettings.Def d = BotSettings.def(group[i]);
				if (d == null) continue;
				ColorBlock bg = new ColorBlock(width, ROW - 1, stripe++ % 2 == 0 ? 0xFF2B2B33 : 0xFF34343E);
				bg.x = 0;
				bg.y = y;
				c.add(bg);
				RenderedTextBlock name = PixelScene.renderTextBlock(d.title + (d.built ? "" : " (not active yet)"), 6);
				if (!d.built) name.hardlight(OFF);
				name.setPos(3, y + (ROW - 1 - name.height()) / 2f);
				c.add(name);
				RenderedTextBlock value = PixelScene.renderTextBlock("", 6);
				c.add(value);
				Object[] row = {d, y, value, name};
				rows.add(row);
				show(row);
				y += ROW;
			}
		}
		c.setSize(width, y + 2);
		//the window is placed first: the list inside it takes its place on screen from the window
		resize(width, height);
		pane.setRect(0, top, width, height - top);
	}

	private void show(Object[] row){
		BotSettings.Def d = (BotSettings.Def) row[0];
		RenderedTextBlock value = (RenderedTextBlock) row[2];
		String v = profile.habits.get(d.key);
		value.text(v);
		value.hardlight(v.equals(BotSettings.AUTO) ? AUTO : CHANGED);
		value.setPos(width - 3 - value.width(), (Float) row[1] + (ROW - 1 - value.height()) / 2f);
	}
}
