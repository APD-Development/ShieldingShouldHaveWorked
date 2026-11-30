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

import com.shatteredpixel.shatteredpixeldungeon.apd.stats.ByteSource;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.EventTypes;
import com.shatteredpixel.shatteredpixeldungeon.apd.stats.LogFormat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

//The copy of a run log that goes to the leaderboard. It is the log as written, except that the phone model is blanked: a
//leaderboard run carries no device information (Chris, Nov 29). The phone model lives in the "Build and device" fact
//(run.info), whose fourth tag is the device; its string table entry is rewritten as empty text with a fresh checksum, so the
//copy reads exactly like the original in every other way. The log on the phone is never changed.
public final class SubmittedLog {

	private SubmittedLog(){}

	static final String BUILD_AND_DEVICE = "run.info";
	static final int DEVICE_TAG = 3; //build, versionCode, commit, device

	//the copy to send. A log this can't read is returned unchanged; the caller only submits logs that already read as sealed.
	public static byte[] forLeaderboard( byte[] raw ){
		try {
			return blankDevice(raw);
		} catch (RuntimeException unreadable){
			return raw;
		}
	}

	private static final class Frame {
		final int start, end, type, payloadStart, payloadEnd;
		Frame( int start, int end, int type, int payloadStart, int payloadEnd ){
			this.start = start; this.end = end; this.type = type; this.payloadStart = payloadStart; this.payloadEnd = payloadEnd;
		}
	}

	static byte[] blankDevice( byte[] raw ){
		if (raw.length < 11) return raw;
		int bodyLen = ((raw[5] & 0xFF) << 8) | (raw[6] & 0xFF);
		int pos = 7 + bodyLen + 4;
		List<Frame> frames = new ArrayList<>();
		List<String> strings = new ArrayList<>();
		while (pos < raw.length){
			if ((raw[pos] & 0xFF) != LogFormat.SYNC) return raw;
			int type = raw[pos + 1] & 0xFF;
			ByteSource len = new ByteSource(raw, pos + 2, raw.length - pos - 2);
			int payloadLen = len.readUnsignedInt();
			int payloadStart = len.position();
			int payloadEnd = payloadStart + payloadLen;
			int end = payloadEnd + 4;
			if (payloadLen < 0 || end > raw.length) return raw;
			frames.add(new Frame(pos, end, type, payloadStart, payloadEnd));
			if (type == LogFormat.FRAME_STRING){
				ByteSource f = new ByteSource(raw, payloadStart, payloadLen);
				int id = f.readUnsignedInt();
				if (id != strings.size()) return raw;
				strings.add(new String(f.readRemaining(), StandardCharsets.UTF_8));
			}
			pos = end;
		}

		Set<Integer> device = new HashSet<>();
		for (Frame fr : frames){
			if (fr.type != LogFormat.FRAME_EVENT) continue;
			ByteSource f = new ByteSource(raw, fr.payloadStart, fr.payloadEnd - fr.payloadStart);
			long eventType = f.readUnsigned();
			if (eventType != EventTypes.FACT && eventType != EventTypes.FACT_INTERNAL) continue;
			f.readUnsigned(); //flags
			f.readSigned();   //clock step
			int key = f.readUnsignedInt();
			f.readUnsigned(); //subject
			f.readUnsigned(); //actor
			if (key >= strings.size() || !BUILD_AND_DEVICE.equals(strings.get(key))) continue;
			int values = f.readUnsignedInt();
			for (int i = 0; i < values; i++) f.readSigned();
			int tags = f.readUnsignedInt();
			for (int i = 0; i < tags; i++){
				int id = f.readUnsignedInt();
				if (i == DEVICE_TAG && id < strings.size() && !strings.get(id).isEmpty()) device.add(id);
			}
		}
		if (device.isEmpty()) return raw;

		ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length);
		out.write(raw, 0, frames.isEmpty() ? raw.length : frames.get(0).start);
		int id = 0;
		for (Frame fr : frames){
			if (fr.type == LogFormat.FRAME_STRING){
				if (device.contains(id)){
					byte[] blank = LogFormat.stringFrame(id, "");
					out.write(blank, 0, blank.length);
				} else {
					out.write(raw, fr.start, fr.end - fr.start);
				}
				id++;
			} else {
				out.write(raw, fr.start, fr.end - fr.start);
			}
		}
		return out.toByteArray();
	}
}
