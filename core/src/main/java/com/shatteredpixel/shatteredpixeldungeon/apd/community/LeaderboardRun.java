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

package com.shatteredpixel.shatteredpixeldungeon.apd.community;

import com.shatteredpixel.shatteredpixeldungeon.apd.difficulty.CustomDungeonRules;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ApdEvent;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.EventTypes;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LifecycleEvents;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadResult;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ReadStatus;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.RunLogReader;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

//One finished run, ready to submit to the leaderboards (Chris, Nov 29). Everything in it is read from the run's own sealed log:
//the log itself, its seed, its rules (every slider and challenge), score, class, depth, outcome and the app version. No name,
//email, device id or phone model (SubmittedLog blanks it): the server links the run to the account from the signed-in session. The server checks these values
//against the log before the run is ranked.
public final class LeaderboardRun {

	public final String runId, seed, heroClass, outcome, appVersion, rulesetId;
	public final int depth, challenges, difficulty, balance, exotic;
	public final long score;
	public final Map<String, Integer> sliders;
	public final byte[] gzLog;
	public final long logBytes;

	private LeaderboardRun( String runId, String seed, String heroClass, String outcome, String appVersion, String rulesetId, int depth,
	                        int challenges, int difficulty, int balance, int exotic, long score, Map<String, Integer> sliders, byte[] gzLog, long logBytes ){
		this.runId = runId; this.seed = seed; this.heroClass = heroClass; this.outcome = outcome; this.appVersion = appVersion;
		this.rulesetId = rulesetId; this.depth = depth; this.challenges = challenges; this.difficulty = difficulty; this.balance = balance;
		this.exotic = exotic; this.score = score; this.sliders = sliders; this.gzLog = gzLog; this.logBytes = logBytes;
	}

	//the run, or why it can't be submitted (a player-facing sentence)
	public static final class Result {
		public final LeaderboardRun run;
		public final String refusal;
		Result( LeaderboardRun run, String refusal ){ this.run = run; this.refusal = refusal; }
	}

	//the largest compressed log the server takes
	public static final int MAX_GZ_BYTES = 1800 * 1024;

	public static Result fromLog( File log ){
		if (log == null || !log.isFile()) return refuse("This run's log isn't on this device.");
		ReadResult r;
		byte[] raw;
		try {
			raw = Files.readAllBytes(log.toPath());
			r = RunLogReader.read(log);
		} catch (IOException e){
			return refuse("This run's log couldn't be read.");
		}
		if (r.header == null || r.status != ReadStatus.SEALED || !r.sealed) return refuse("This run's log isn't complete yet.");
		LifecycleEvents.RunStart start = null;
		LifecycleEvents.RunEnd end = null;
		String version = null;
		for (ApdEvent e : r.events){
			try {
				if (e.type == EventTypes.RUN_START && start == null){
					start = LifecycleEvents.decodeRunStart(e, r);
					if (LifecycleEvents.isPartial(e) || start.segment != 0) return refuse("This run's log starts partway through the run.");
					version = start.apdVersionName;
				} else if (e.type == EventTypes.SESSION_START){
					version = LifecycleEvents.decodeSessionStart(e, r).apdVersionName;
				} else if (e.type == EventTypes.RUN_END){
					end = LifecycleEvents.decodeRunEnd(e, r);
				}
			} catch (RuntimeException unreadable){
				return refuse("This run's log couldn't be read.");
			}
		}
		if (start == null || end == null) return refuse("This run hasn't ended.");
		String outcome = end.outcome == LifecycleEvents.OUTCOME_WON ? "won" : end.outcome == LifecycleEvents.OUTCOME_DIED ? "died" : null;
		if (outcome == null) return refuse("Only runs that were won or lost can go on the leaderboard.");
		if (start.seedType == LifecycleEvents.SEED_REVIEW) return refuse("Review playthroughs can't go on the leaderboard.");
		Map<String, Integer> sliders = new LinkedHashMap<>();
		try {
			CustomDungeonRules rules = CustomDungeonRules.fromPreferenceText(start.customRules);
			for (CustomDungeonRules.Slider s : CustomDungeonRules.Slider.values()) sliders.put(s.name(), rules.get(s));
		} catch (RuntimeException notRecorded){
			return refuse("This run's rules weren't recorded, so it can't be ranked.");
		}
		raw = SubmittedLog.forLeaderboard(raw);
		byte[] gz;
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length / 3 + 64);
			try (GZIPOutputStream z = new GZIPOutputStream(out)){ z.write(raw); }
			gz = out.toByteArray();
		} catch (IOException e){
			return refuse("This run's log couldn't be read.");
		}
		if (gz.length > MAX_GZ_BYTES) return refuse("This run's log is too big to send.");
		return new Result(new LeaderboardRun(start.runId, Long.toString(start.seed), start.heroClass, outcome, version == null ? "" : version,
				start.rulesetId, end.depth, start.challenges, start.difficulty, start.difficultyBalance, start.exoticChance, end.score,
				sliders, gz, raw.length), null);
	}

	private static Result refuse( String why ){
		return new Result(null, why);
	}

	//the body of POST /v1/runs
	public String json(){
		StringBuilder rs = new StringBuilder("{");
		rs.append("\"challenges\":").append(challenges).append(",\"difficulty\":").append(difficulty).append(",\"balance\":").append(balance)
				.append(",\"exotic\":").append(exotic).append(",\"rulesetId\":").append(CommunityApi.quote(rulesetId)).append(",\"sliders\":{");
		boolean first = true;
		for (Map.Entry<String, Integer> e : sliders.entrySet()){
			if (!first) rs.append(',');
			first = false;
			rs.append(CommunityApi.quote(e.getKey())).append(':').append(e.getValue());
		}
		rs.append("}}");
		return "{\"runId\":" + CommunityApi.quote(runId) + ",\"seed\":" + CommunityApi.quote(seed) + ",\"heroClass\":" + CommunityApi.quote(heroClass)
				+ ",\"score\":" + score + ",\"depth\":" + depth + ",\"outcome\":" + CommunityApi.quote(outcome)
				+ ",\"appVersion\":" + CommunityApi.quote(appVersion) + ",\"ruleset\":" + rs
				+ ",\"log\":" + CommunityApi.quote(java.util.Base64.getEncoder().encodeToString(gzLog)) + "}";
	}

	//what the player is shown before sending: exactly what goes up
	public List<String> describe(){
		List<String> out = new ArrayList<>();
		out.add("Class: " + (heroClass.isEmpty() ? "?" : heroClass.charAt(0) + heroClass.substring(1).toLowerCase()));
		out.add("Result: " + ("won".equals(outcome) ? "won" : "died on floor " + depth));
		out.add("Score: " + score);
		out.add("Rules: " + rulesText());
		out.add("Seed, app version (" + appVersion + ") and the run's log (" + Math.max(1, (gzLog.length + 1023) / 1024) + " KB)");
		return out;
	}

	//the rules in one line: difficulty, challenges, and the sliders that aren't at their default
	public String rulesText(){
		int on = Integer.bitCount(challenges);   //challenges is the game's bit set of enabled challenges
		StringBuilder b = new StringBuilder("difficulty " + difficulty + ", " + on + (on == 1 ? " challenge" : " challenges"));
		List<String> changed = new ArrayList<>();
		for (CustomDungeonRules.Slider s : CustomDungeonRules.Slider.values()){
			Integer v = sliders.get(s.name());
			if (v != null && v != s.defaultValue()) changed.add(s.name().toLowerCase().replace('_', ' ') + " " + v + (s == CustomDungeonRules.Slider.UPGRADE_SCROLLS ? "" : "%"));
		}
		b.append(changed.isEmpty() ? ", sliders at default" : ", " + String.join(", ", changed));
		return b.toString();
	}
}
