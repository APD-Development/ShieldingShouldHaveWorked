package com.shatteredpixel.shatteredpixeldungeon.apd.simulator;

import com.badlogic.gdx.files.FileHandle;
import com.watabou.utils.FileUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

//Zips one report (seed, settings, last 50 turns, error) so it can be shared to any app the phone offers.
final class ReportShare {
	private ReportShare(){}

	static File zip(FileHandle report, String text){
		try {
			FileHandle dir = FileUtils.getFileHandle("simshare/");
			dir.mkdirs();
			for (FileHandle old : dir.list()) old.delete();
			File out = dir.child(report.nameWithoutExtension() + ".zip").file();
			try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out))){
				zip.putNextEntry(new ZipEntry("apd-sim-report-" + report.nameWithoutExtension() + ".txt"));
				zip.write(text.getBytes(StandardCharsets.UTF_8));
				zip.closeEntry();
			}
			return out;
		} catch (Exception e){
			return null;
		}
	}

	//Any texts in one zip (the Benchmark report and its table of runs)
	static File zipTexts(String zipName, java.util.Map<String, String> files){
		try {
			FileHandle dir = FileUtils.getFileHandle("simshare/");
			dir.mkdirs();
			for (FileHandle old : dir.list()) old.delete();
			File out = dir.child(zipName).file();
			try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out))){
				for (java.util.Map.Entry<String, String> e : files.entrySet()){
					zip.putNextEntry(new ZipEntry(e.getKey()));
					zip.write(e.getValue().getBytes(StandardCharsets.UTF_8));
					zip.closeEntry();
				}
			}
			return out;
		} catch (Exception e){
			return null;
		}
	}

	//Every report in one zip: one text file with all of them one after another (easy to paste or read in one go),
	//plus each report as its own file.
	static File zipAll(java.util.List<FileHandle> reports){
		try {
			FileHandle dir = FileUtils.getFileHandle("simshare/");
			dir.mkdirs();
			for (FileHandle old : dir.list()) old.delete();
			File out = dir.child("apd-sim-all-reports.zip").file();
			StringBuilder all = new StringBuilder(reports.size() + " APD SIMULATOR BUG REPORTS\n");
			try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out))){
				int n = 0;
				for (FileHandle f : reports){
					String text;
					try { text = f.readString("UTF-8"); } catch (Exception unreadable){ continue; }
					n++;
					all.append("\n\n==================== REPORT ").append(n).append(" of ").append(reports.size()).append(" ====================\n\n").append(text);
					zip.putNextEntry(new ZipEntry("apd-sim-report-" + f.nameWithoutExtension() + ".txt"));
					zip.write(text.getBytes(StandardCharsets.UTF_8));
					zip.closeEntry();
				}
				zip.putNextEntry(new ZipEntry("ALL-REPORTS.txt"));
				zip.write(all.toString().getBytes(StandardCharsets.UTF_8));
				zip.closeEntry();
			}
			return out;
		} catch (Exception e){
			return null;
		}
	}
}
