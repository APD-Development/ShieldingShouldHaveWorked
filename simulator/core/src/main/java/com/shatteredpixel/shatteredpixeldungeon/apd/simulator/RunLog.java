package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.badlogic.gdx.files.FileHandle;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

//One line per simulated run in simlog.csv (a spreadsheet opens it): every death, win, stuck run and its numbers, in both modes.
//The export button zips this file with the run list and every bug report.
final class RunLog {
	private RunLog(){}

	static final String FILE = "simlog.csv";
	static final String HEADER = "run,time,mode,class,seed_code,seed,bot_seed,aggression,intelligence,difficulty,challenges,outcome,floor,deepest,hero_level,turn,bug_reports,crashes,real_ms,digest,build,checkpoint,replay,profile,exploration,seen_per_floor,left_because,items_left,gold,enemies_seen,damage_dealt,searches,settings";

	private static String q(String s){
		return "\"" + (s == null ? "" : s.replace("\"", "'").replace("\n", " ").replace("\t", " ")) + "\"";
	}

	static void append(SimRuntime sim, String outcome, int floor, int heroLevel, long turn, int deepest, String digest, long realMs){
		try {
			FileHandle f = FileUtils.getFileHandle(FILE);
			StringBuilder b = new StringBuilder();
			//a log started by an older build has fewer columns: it is kept under another name and a new one begins
			if (f.exists()){
				String text = f.readString("UTF-8");
				int nl = text.indexOf('\n');
				if (!(nl < 0 ? text : text.substring(0, nl)).trim().equals(HEADER)){
					f.moveTo(FileUtils.getFileHandle("simlog-before-" + System.currentTimeMillis() + ".csv"));
					f = FileUtils.getFileHandle(FILE);
				}
			}
			if (!f.exists()) b.append(HEADER).append('\n');
			SimProfile p = sim.profileOfRun();
			b.append(sim.run).append(',').append(System.currentTimeMillis()).append(',').append(sim.headless ? "headless" : "visual").append(',')
					.append(sim.heroClass == null ? "" : sim.heroClass.name()).append(',').append(DungeonSeed.convertToCode(sim.seed)).append(',')
					.append(sim.seed).append(',').append(sim.botSeed).append(',').append(sim.playStyleInUse()).append(',').append(p.intelligence.title).append(',')
					.append(p.difficulty).append(',').append(p.challenges).append(',').append(q(outcome)).append(',').append(floor).append(',').append(deepest).append(',')
					.append(heroLevel).append(',').append(turn).append(',').append(sim.bugsThisRun).append(',').append(sim.crashesThisRun).append(',')
					.append(realMs).append(',').append(digest).append(',').append(q(Game.version)).append(',').append(sim.startedFrom.isEmpty() ? 0 : 1).append(',')
					.append(sim.replaying ? 1 : 0).append(',').append(q(p.encode().replace('\t', '|')));
			SimBot bot = sim.bot;
			b.append(',').append(q(bot == null ? "" : bot.exploration())).append(',').append(q(bot == null ? "" : bot.seenSummary())).append(',')
					.append(q(bot == null ? "" : String.join("; ", bot.leftBecause))).append(',').append(bot == null ? 0 : bot.itemsLeftBehind).append(',')
					.append(com.shatteredpixel.shatteredpixeldungeon.Statistics.goldCollected).append(',').append(bot == null ? 0 : bot.enemiesSeen).append(',')
					.append(bot == null ? 0 : bot.damageDealt).append(',').append(bot == null ? 0 : bot.searchesOnPurpose).append(',')
					.append(q("play style=" + (bot == null ? p.aggression : bot.aggression).title + ", intelligence=" + p.intelligence.title + ", " + (bot == null ? p.habits : bot.habits).describe())).append('\n');
			f.writeString(b.toString(), true, "UTF-8");
		} catch (Throwable ignored){
		}
	}

	//newest first; each row split into fields (quotes removed)
	static List<String[]> rows(int max){
		List<String[]> out = new ArrayList<>();
		try {
			FileHandle f = FileUtils.getFileHandle(FILE);
			if (!f.exists()) return out;
			String[] lines = f.readString("UTF-8").split("\n");
			for (int i = lines.length - 1; i >= 1 && out.size() < max; i--){
				String[] cells = lines[i].split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);
				for (int c = 0; c < cells.length; c++) cells[c] = cells[c].replace("\"", "");
				if (cells.length >= 21) out.add(cells);
			}
		} catch (Throwable ignored){}
		return out;
	}

	//simlog.csv + the run list + every bug report, zipped for the share sheet
	//Backup: everything the simulator keeps (run logs, checkpoints, reports, its lists and its settings) in one zip
	static File backupZip(){
		try {
			FileHandle dir = FileUtils.getFileHandle("simshare/");
			dir.mkdirs();
			for (FileHandle old : dir.list()) old.delete();
			File out = dir.child("apd-simulator-backup-" + System.currentTimeMillis() + ".zip").file();
			try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out))){
				for (String name : new String[]{"apd", "simcheckpoints", ReportStore.DIR.replace("/", ""), FILE, "simruns.txt", "simlast.txt", "simseeds.txt", "simulator-settings.xml"}){
					addToZip(zip, FileUtils.getFileHandle(name), name);
				}
			}
			return out;
		} catch (Throwable t){
			return null;
		}
	}
	private static void addToZip(ZipOutputStream zip, FileHandle f, String path) throws java.io.IOException {
		if (f == null || !f.exists()) return;
		if (f.isDirectory()){ for (FileHandle c : f.list()) addToZip(zip, c, path + "/" + c.name()); return; }
		zip.putNextEntry(new ZipEntry(path));
		zip.write(f.readBytes());
		zip.closeEntry();
	}

	//yesterday in one sentence, from this file's lines (for the daily summary notification); "" when nothing was played
	static String daySummary(String day){
		try {
			FileHandle f = FileUtils.getFileHandle(FILE);
			if (!f.exists()) return "";
			String[] lines = f.readString("UTF-8").split("\n");
			java.util.List<String> head = java.util.Arrays.asList(lines[0].trim().split(","));
			int iTime = head.indexOf("time"), iDeep = head.indexOf("deepest"), iOut = head.indexOf("outcome"), iBugs = head.indexOf("bug_reports");
			int runs = 0, wins = 0, bugs = 0; long deep = 0;
			for (int i = 1; i < lines.length; i++){
				String[] c = lines[i].split(",");
				if (iTime < 0 || c.length <= Math.max(iTime, Math.max(iDeep, Math.max(iOut, iBugs))) || !c[iTime].startsWith(day)) continue;
				runs++;
				try { deep += Long.parseLong(c[iDeep].trim()); bugs += Integer.parseInt(c[iBugs].trim()); } catch (NumberFormatException skip){ /* a shifted line */ }
				if (c[iOut].contains("won")) wins++;
			}
			if (runs == 0) return "";
			return String.format(java.util.Locale.ROOT, "%s: %d runs, average deepest floor %.1f, %d wins, %d bug reports.", day, runs, deep / (double) runs, wins, bugs);
		} catch (Throwable t){
			return "";
		}
	}

	static File exportZip(){
		try {
			FileHandle dir = FileUtils.getFileHandle("simshare/");
			dir.mkdirs();
			for (FileHandle old : dir.list()) old.delete();
			File out = dir.child("apd-simulator-log-" + System.currentTimeMillis() + ".zip").file();
			try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out))){
				for (String name : new String[]{FILE, "simruns.txt", "simlast.txt"}){
					FileHandle f = FileUtils.getFileHandle(name);
					if (!f.exists()) continue;
					zip.putNextEntry(new ZipEntry(name));
					zip.write(f.readBytes());
					zip.closeEntry();
				}
				FileHandle reports = FileUtils.getFileHandle(ReportStore.DIR);
				if (reports.exists()) for (FileHandle r : reports.list(".txt")){
					zip.putNextEntry(new ZipEntry("reports/" + r.name()));
					zip.write(r.readString("UTF-8").getBytes(StandardCharsets.UTF_8));
					zip.closeEntry();
				}
			}
			return out;
		} catch (Throwable t){
			return null;
		}
	}
}
