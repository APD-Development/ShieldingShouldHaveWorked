package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.watabou.noosa.ui.Component;

import java.util.LinkedHashMap;
import java.util.Map;

//A scrolling text window with a row of buttons under it.
class WndSimText extends Window {

	WndSimText(String title, String body, LinkedHashMap<String, Runnable> actions){
		this(title, body, actions, 0.8f);
	}

	//heightShare: how much of the screen's height the window takes (less on the run screen, where the status line and
	//the simulator's buttons sit along the bottom and must stay clear of the window's own buttons)
	WndSimText(String title, String body, LinkedHashMap<String, Runnable> actions, float heightShare){
		super();
		int width = PixelScene.landscape() ? 240 : 150;
		int height = (int) (PixelScene.uiCamera.height * heightShare);
		RenderedTextBlock t = PixelScene.renderTextBlock(title, 8);
		t.hardlight(Window.TITLE_COLOR);
		t.maxWidth(width);
		t.setPos(0, 0);
		add(t);
		float top = t.bottom() + 2;
		int rows = actions == null ? 0 : (actions.size() + 1) / 2;
		float buttonsH = rows * 18;
		ScrollPane pane = new ScrollPane(new Component());
		add(pane);
		RenderedTextBlock text = PixelScene.renderTextBlock(body.length() > 20000 ? body.substring(0, 20000) + "\n..." : body, 6);
		text.maxWidth(width - 4);
		text.setPos(0, 0);
		pane.content().add(text);
		pane.content().setSize(width, text.height() + 2);
		//the window is placed first: the text inside it takes its place on screen from the window
		resize(width, height);
		pane.setRect(0, top, width, height - top - buttonsH - 2);
		//a swipe that starts on a button still scrolls the list (a tap still presses the button)
		pane.allowDragFromButtons();
		int i = 0;
		if (actions != null){
			for (final Map.Entry<String, Runnable> e : actions.entrySet()){
				RedButton b = new RedButton(e.getKey(), 7){ @Override protected void onClick(){ e.getValue().run(); } };
				float bw = (width - 2) / 2f;
				b.setRect((i % 2) * (bw + 2), height - buttonsH + (i / 2) * 18, bw, 16);
				add(b);
				i++;
			}
		}
	}
}
