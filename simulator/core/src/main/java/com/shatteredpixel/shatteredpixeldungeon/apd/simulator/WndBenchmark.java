package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.badlogic.gdx.files.FileHandle;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeSet;

//The Benchmark report window: the report as text, with one button per filter under it. Tapping a filter moves it to
//its next value and shows the report again. Reading the run logs happens off the drawing thread (hundreds of logs
//take a few seconds on a phone the first time; after that they are remembered).
final class WndBenchmark {
	private WndBenchmark(){}

	//newest runs only, so the first reading stays short
	static final int MAX_BOT_RUNS = 600, MAX_REAL_RUNS = 300;

	private static final BenchReport.Filter filter = new BenchReport.Filter();
	private static List<BenchReport.Run> bots, real;
	private static WndSimText showing;

	static void open(){
		show("Benchmark", "Reading the run logs...", null);
		Thread t = new Thread(() -> {
			String text;
			try {
				load();
				text = null;
			} catch (Throwable problem){
				text = "The run logs could not be read: " + problem;
			}
			final String failed = text;
			Game.runOnRenderThread(() -> { if (failed != null) show("Benchmark", failed, null); else render(); });
		}, "apdsim-benchmark");
		t.setDaemon(true);
		t.start();
	}

	private static void load(){
		List<BenchReport.Run> b = new ArrayList<>();
		FileHandle dir = FileUtils.getFileHandle("apd/runs");
		if (dir.exists()){
			List<File> files = new ArrayList<>();
			for (FileHandle f : dir.list()) if (f.name().endsWith(".apdlog")) files.add(f.file());
			Collections.sort(files, (x, y) -> Long.compare(y.lastModified(), x.lastModified()));
			for (File f : files.subList(0, Math.min(MAX_BOT_RUNS, files.size()))){
				BenchReport.Run r = BenchReport.read(f, true);
				if (r != null) b.add(r);
			}
		}
		try { BenchReport.addSimLines(b, FileUtils.getFileHandle(RunLog.FILE).readString("UTF-8")); } catch (Throwable noLines){ /* the report says "not recorded" */ }
		List<BenchReport.Run> mine = new ArrayList<>();
		try {
			HistorySource hs = SimRuntime.history();
			if (hs != null) for (File f : hs.runLogs(MAX_REAL_RUNS)){
				BenchReport.Run r = BenchReport.read(f, false);
				if (r != null) mine.add(r);
			}
		} catch (Throwable noHistory){ /* no side by side */ }
		bots = b; real = mine;
	}

	private static String next(String now, List<String> values){
		int i = values.indexOf(now);
		return values.get((i + 1) % values.size());
	}

	private static List<String> seen(String field){
		TreeSet<String> s = new TreeSet<>();
		for (BenchReport.Run r : bots){
			String v = field.equals("build") ? r.build : field.equals("cls") ? r.cls : field.equals("style") ? r.style : field.equals("intel") ? r.intel : r.exploration;
			if (v != null && !v.isEmpty()) s.add(v);
		}
		List<String> out = new ArrayList<>();
		out.add("");
		out.addAll(s);
		return out;
	}

	private static String label(String name, String value){
		return name + ": " + (value.isEmpty() ? "any" : value.toLowerCase(java.util.Locale.ROOT));
	}

	private static void render(){
		if (bots == null) return;
		String text = BenchReport.text(BenchReport.filter(bots, filter), BenchReport.filter(real, filter), filter);
		LinkedHashMap<String, Runnable> a = new LinkedHashMap<>();
		a.put(label("Class", filter.cls), () -> { filter.cls = next(filter.cls, seen("cls")); render(); });
		a.put(label("Style", filter.style), () -> { filter.style = next(filter.style, seen("style")); render(); });
		a.put(label("Intelligence", filter.intel), () -> { filter.intel = next(filter.intel, seen("intel")); render(); });
		a.put(label("Exploration", filter.exploration), () -> { filter.exploration = next(filter.exploration, seen("exploration")); render(); });
		a.put(label("Like Chris", filter.chris), () -> { filter.chris = next(filter.chris, Arrays.asList("", "On", "Off")); render(); });
		a.put(label("Build", filter.build), () -> { filter.build = next(filter.build, seen("build")); render(); });
		a.put("Dates: " + (filter.days == 0 ? "any" : filter.days == 1 ? "today" : "last " + filter.days + " days"), () -> {
			filter.days = filter.days == 0 ? 1 : filter.days == 1 ? 7 : filter.days == 7 ? 30 : 0; render(); });
		a.put("Copy", () -> com.badlogic.gdx.Gdx.app.getClipboard().setContents(text));
		//the report as a text file and every run behind it as a spreadsheet file, in one zip
		a.put("Share", () -> {
			java.util.LinkedHashMap<String, String> files = new java.util.LinkedHashMap<>();
			files.put("benchmark-report.txt", text);
			List<BenchReport.Run> all = new ArrayList<>(BenchReport.filter(bots, filter));
			all.addAll(BenchReport.filter(real, filter));
			files.put("benchmark-runs.csv", BenchReport.csv(all));
			SimRuntime.get().platform.share(ReportShare.zipTexts("apd-sim-benchmark.zip", files), "APD simulator benchmark report");
		});
		show("Benchmark: how the bots are doing", text, a);
	}

	private static void show(String title, String text, LinkedHashMap<String, Runnable> actions){
		if (showing != null && showing.parent != null) showing.hide();
		showing = new WndSimText(title, text, actions);
		Game.scene().add(showing);
	}
}
