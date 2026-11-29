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
	private float explainWidth;
	//settings no finished run on this device has used at anything but Auto (from the simulator's line per run)
	private static String runSettingsText;
	private static boolean neverRun(BotSettings.Def d){
		if (d.key.equals("playLikeChris")) return runSettingsText != null && !runSettingsText.contains("Play like Chris");
		//(every run lists every setting, most of them as Auto: only another value counts as having been run)
		return runSettingsText != null && !java.util.regex.Pattern.compile(d.key + "=(?!Auto)").matcher(runSettingsText).find();
	}
	static void loadRunSettings(){
		try {
			com.badlogic.gdx.files.FileHandle f = com.watabou.utils.FileUtils.getFileHandle(RunLog.FILE);
			runSettingsText = f.exists() ? f.readString("UTF-8") : "";
		} catch (Throwable t){ runSettingsText = null; }
	}

	private final List<Object[]> rows = new ArrayList<>();   //{setting, top, value text, name text}

	WndBotSettings(final SimProfile p){
		super();
		profile = p;
		loadRunSettings();
		width = PixelScene.landscape() ? 240 : 150;
		explainWidth = width * 0.55f;
		int height = (int) (PixelScene.uiCamera.height * 0.86f);

		RenderedTextBlock title = PixelScene.renderTextBlock("Bot settings", 9);
		title.hardlight(TITLE);
		title.setPos(0, 0);
		add(title);
		RenderedTextBlock hint = PixelScene.renderTextBlock("Tap a value (right) to change it. Tap a name (left) for what it does. Auto: the bot plays as it did before this setting existed.", 5);
		hint.maxWidth(width);
		hint.hardlight(AUTO);
		hint.setPos(0, title.bottom() + 2);
		add(hint);
		float top = hint.bottom() + 3;

		ScrollPane pane = new ScrollPane(new Component()){
			@Override public void onClick(float x, float y){
				for (Object[] r : presetRows){
					float rowTop = (Float) r[1];
					if (y >= rowTop && y < rowTop + PRESET_ROW){
						profile.habits.applyPreset((String) r[0], new java.util.Random());
						profile.save();
						for (Object[] row : rows) show(row);
						showPresets();
						return;
					}
				}
				for (Object[] r : rows){
					float rowTop = (Float) r[1];
					if (y >= rowTop && y < rowTop + ROW){
						BotSettings.Def d = (BotSettings.Def) r[0];
						//the name (the left part of the row) explains the setting; the value (the right part) changes it
						if (x < explainWidth){
							StringBuilder t = new StringBuilder(BotSettings.HELP.containsKey(d.key) ? BotSettings.HELP.get(d.key) : "No explanation written yet.");
							t.append("\n\nChoices: ").append(String.join(", ", d.values)).append(".");
							if (!d.built) t.append("\n\nThis setting is recorded with every run but the bot does not act on it yet.");
							com.watabou.noosa.Game.scene().addToFront(new WndSimText(d.title, t.toString(), null, 0.4f));
							return;
						}
						profile.habits.cycle(d.key);
						profile.save();
						if (d.key.equals("playLikeChris")) for (Object[] row : rows) show(row); else show(r);
						showPresets();
						return;
					}
				}
			}
		};
		add(pane);
		Component c = pane.content();
		float y = 0;
		int stripe = 0;
		//presets first: one tap sets everything below
		RenderedTextBlock ph = PixelScene.renderTextBlock("PRESETS: ONE TAP SETS EVERYTHING BELOW", 6);
		ph.hardlight(HEAD);
		ph.setPos(1, y + 2);
		c.add(ph);
		y = ph.bottom() + 2;
		for (String[] ps : BotSettings.PRESETS){
			ColorBlock bg = new ColorBlock(width, PRESET_ROW - 1, 0xFF3A2A2A);
			bg.x = 0;
			bg.y = y;
			c.add(bg);
			RenderedTextBlock name = PixelScene.renderTextBlock(ps[0], 7);
			name.setPos(3, y + 2);
			c.add(name);
			RenderedTextBlock what = PixelScene.renderTextBlock(ps[1], 5);
			what.maxWidth(width - 6);
			what.hardlight(AUTO);
			what.setPos(3, name.bottom() + 1);
			c.add(what);
			presetRows.add(new Object[]{ps[0], y, name});
			y += PRESET_ROW;
		}
		showPresets();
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
				RenderedTextBlock name = PixelScene.renderTextBlock(d.title + (d.built ? "" : " (not active yet)") + (neverRun(d) ? " (never run)" : ""), 6);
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
		//Find: type a word, the list moves to the first setting whose name, choices or explanation has it
		final ScrollPane list = pane;
		com.shatteredpixel.shatteredpixeldungeon.ui.RedButton find = new com.shatteredpixel.shatteredpixeldungeon.ui.RedButton("Find", 6){
			@Override protected void onClick(){
				com.watabou.noosa.Game.scene().addToFront(new com.shatteredpixel.shatteredpixeldungeon.windows.WndTextInput("Find a setting", "A word from its name, its choices or what it does.", "", 30, false, "Find", "Cancel"){
					@Override public void onSelect(boolean positive, String text){
						if (!positive || text == null || text.trim().isEmpty()) return;
						String want = text.trim().toLowerCase(java.util.Locale.ROOT);
						for (Object[] r : rows){
							BotSettings.Def d = (BotSettings.Def) r[0];
							String all = (d.title + " " + String.join(" ", d.values) + " " + (BotSettings.HELP.containsKey(d.key) ? BotSettings.HELP.get(d.key) : "")).toLowerCase(java.util.Locale.ROOT);
							if (all.contains(want)){ list.scrollTo(0, (Float) r[1]); return; }
						}
					}
				});
			}
		};
		find.setRect(width - 34, 0, 34, 11);
		add(find);
	}

	private static final int PRESET_ROW = 24;
	private final List<Object[]> presetRows = new ArrayList<>();   //{preset name, top, name text}

	//the preset in use is shown in yellow
	private void showPresets(){
		String now = profile.habits.presetName();
		for (Object[] r : presetRows){
			RenderedTextBlock name = (RenderedTextBlock) r[2];
			if (r[0].equals(now)) name.hardlight(CHANGED); else name.resetColor();
		}
	}

	private void show(Object[] row){
		BotSettings.Def d = (BotSettings.Def) row[0];
		RenderedTextBlock value = (RenderedTextBlock) row[2];
		String v = profile.habits.get(d.key);
		//with Play like Chris on, the other rows show what the profile uses (they are not editable until it is off)
		boolean chris = profile.habits.is("playLikeChris", "On") && !d.key.equals("playLikeChris");
		if (chris) v = profile.habits.effective().get(d.key) + " (Chris)";
		value.text(v);
		value.hardlight(v.equals(BotSettings.AUTO) ? AUTO : CHANGED);
		value.setPos(width - 3 - value.width(), (Float) row[1] + (ROW - 1 - value.height()) / 2f);
	}
}
