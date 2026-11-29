// Reads an APD run log (container format 1, see core/.../apd/stats/LogFormat.java) so a submitted run can be checked
// against what its own log says before it goes on a leaderboard.
//
//   file   = header frame*
//   header = "APDL" | containerFormat u8 | bodyLength u16 | body | crc32 u32
//   body   = telemetryMajor | telemetryMinor | createdAtMillis | runId | writerBuild
//   frame  = 0xA7 | frameType u8 | payloadLength (varint) | payload | crc32 u32
//
// Integers u16/u32 are big endian, varints are LEB128, signed varints are zigzag. Strings inside events are ids into a
// table built from string frames. This reader is strict: any damage, a missing seal or an unknown container format is
// an error, because a leaderboard run has to be a complete log.

const SYNC = 0xa7;
const FRAME_STRING = 1, FRAME_EVENT = 2, FRAME_SEAL = 3, FRAME_CLOCK = 4;
const MAX_FRAME_PAYLOAD = 16 * 1024 * 1024;

export const EVENT = { FACT: 300, FACT_INTERNAL: 301, GAP: 1, RUN_START: 256, RUN_END: 257, LEVEL_ENTER: 259, SESSION_START: 262, ROLLBACK: 263, RULESET_CHANGE: 264, RANKING_LINK: 298 };
export const OUTCOME = { DIED: 0, WON: 1, ABANDONED: 2 };
export const SEED_REVIEW = 4;
export const FLAG_PARTIAL = 1;

export class LogError extends Error {
  constructor(code) { super(code); this.code = code; }
}

let CRC_TABLE = null;
function crc32(bytes, start, end) {
  if (!CRC_TABLE) {
    CRC_TABLE = new Uint32Array(256);
    for (let n = 0; n < 256; n++) {
      let c = n;
      for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
      CRC_TABLE[n] = c >>> 0;
    }
  }
  let c = 0xffffffff;
  for (let i = start; i < end; i++) c = CRC_TABLE[(c ^ bytes[i]) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

// A cursor over bytes. Varints use BigInt past 2^53 so seeds and scores are exact.
class Bytes {
  constructor(b, pos = 0, end = b.length) { this.b = b; this.pos = pos; this.end = end; }
  left() { return this.end - this.pos; }
  u8() { if (this.pos >= this.end) throw new LogError('truncated'); return this.b[this.pos++]; }
  u16() { return (this.u8() << 8) | this.u8(); }
  u32() { return ((this.u8() << 24) >>> 0) + (this.u8() << 16) + (this.u8() << 8) + this.u8(); }
  uvarBig() {
    let v = 0n, shift = 0n;
    for (let i = 0; i < 10; i++) {
      const x = this.u8();
      v |= BigInt(x & 0x7f) << shift;
      if ((x & 0x80) === 0) return v;
      shift += 7n;
    }
    throw new LogError('bad_varint');
  }
  svarBig() { const z = this.uvarBig(); return (z >> 1n) ^ -(z & 1n); }
  uvar() { return num(this.uvarBig()); }
  svar() { return num(this.svarBig()); }
  bytes(n) { if (n < 0 || n > this.left()) throw new LogError('truncated'); const s = this.b.subarray(this.pos, this.pos + n); this.pos += n; return s; }
  str() { return utf8(this.bytes(this.uvar())); }
  bool() { return this.u8() !== 0; }
}

// a BigInt as a Number when exact, else as a decimal string (seeds can be any 64-bit value)
function num(v) { return v >= BigInt(Number.MIN_SAFE_INTEGER) && v <= BigInt(Number.MAX_SAFE_INTEGER) ? Number(v) : v.toString(); }
const decoder = new TextDecoder('utf-8', { fatal: true });
function utf8(b) { try { return decoder.decode(b); } catch { throw new LogError('bad_text'); } }

// Reads a whole log. Returns { header, events: [{type, flags, clock, payload}], strings, sealed, sealEventCount }.
export function readLog(bytes) {
  const b = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  if (b.length < 11 || b[0] !== 0x41 || b[1] !== 0x50 || b[2] !== 0x44 || b[3] !== 0x4c) throw new LogError('not_a_run_log');
  const top = new Bytes(b, 4);
  if (top.u8() !== 1) throw new LogError('unknown_log_format');
  const bodyLen = top.u16();
  const bodyStart = top.pos;
  const body = new Bytes(b, bodyStart, bodyStart + bodyLen);
  top.pos = bodyStart + bodyLen;
  if (top.pos + 4 > b.length) throw new LogError('truncated');
  if (top.u32() !== crc32(b, 4, bodyStart + bodyLen)) throw new LogError('damaged');
  const header = { telemetryMajor: body.uvar(), telemetryMinor: body.uvar(), createdAtMillis: body.uvar(), runId: body.str(), writerBuild: body.str() };

  const strings = [];
  const events = [];
  let clock = 0, sealed = false, sealEventCount = -1, eventCount = 0;
  const p = new Bytes(b, top.pos);
  while (p.left() > 0) {
    if (sealed) throw new LogError('data_after_seal');
    const start = p.pos;
    if (p.u8() !== SYNC) throw new LogError('damaged');
    const type = p.u8();
    const len = p.uvar();
    if (typeof len !== 'number' || len > MAX_FRAME_PAYLOAD) throw new LogError('damaged');
    const payload = p.bytes(len);
    const crcEnd = p.pos;
    if (p.left() < 4) throw new LogError('truncated');
    if (p.u32() !== crc32(b, start + 1, crcEnd)) throw new LogError('damaged');
    const f = new Bytes(payload);
    switch (type) {
      case FRAME_STRING: {
        const id = f.uvar();
        if (id !== strings.length) throw new LogError('damaged');
        strings.push(utf8(f.bytes(f.left())));
        break;
      }
      case FRAME_EVENT: {
        const t = f.uvar(), flags = f.uvar(), delta = f.svar();
        if (t === 0) throw new LogError('damaged');
        clock += delta;
        eventCount++;
        events.push({ type: t, flags, clock, payload: f.bytes(f.left()) });
        break;
      }
      case FRAME_CLOCK: clock = f.svar(); break;
      case FRAME_SEAL: sealEventCount = f.uvar(); f.svar(); sealed = true; break;
      default: break; // a frame type a newer build added: skipped, like the game does
    }
  }
  return { header, events, strings, sealed, sealEventCount, eventCount };
}

// The fields of one event, read in order. string() looks up the string table.
export function fields(log, event) {
  const p = new Bytes(event.payload);
  return {
    has: () => p.left() > 0,
    u: () => p.uvar(),
    s: () => p.svar(),
    b: () => p.bool(),
    str: () => { const id = p.uvar(); if (typeof id !== 'number' || id >= log.strings.length) throw new LogError('damaged'); return log.strings[id]; },
  };
}

// RUN_START, as LifecycleEvents.decodeRunStart reads it
export function runStart(log, e) {
  const f = fields(log, e);
  const s = {
    runId: f.str(), segment: f.u(), startKind: f.u(), apdVersionCode: f.u(), apdVersionName: f.str(), baseGame: f.str(),
    initialVersion: f.u(), seed: f.s(), seedType: f.u(), customSeedText: f.str(), challenges: f.u(), heroClass: f.str(),
    rulesetId: f.str(), rulesetText: f.str(), exoticChance: f.u(), introActive: f.b(), externalModsPresent: f.b(),
    platform: f.str(), realTimeMillis: f.u(), difficulty: 0, difficultyBalance: 0, customRules: '',
    partial: (e.flags & FLAG_PARTIAL) !== 0,
  };
  if (f.has()) { s.difficulty = f.u(); s.difficultyBalance = f.has() ? f.u() : 0; }
  if (f.has()) s.customRules = f.str();
  return s;
}

// RUN_END, as LifecycleEvents.decodeRunEnd reads it
export function runEnd(log, e) {
  const f = fields(log, e);
  return { outcome: f.u(), cause: f.str(), depth: f.u(), deepest: f.u(), heroLevel: f.u(), score: f.s(), turns: f.u(), rulesetChanges: f.u() };
}

export function sessionStart(log, e) {
  const f = fields(log, e);
  return { apdVersionCode: f.u(), apdVersionName: f.str(), platform: f.str() };
}

export function levelEnter(log, e) {
  const f = fields(log, e);
  return { depth: f.u(), branch: f.u() };
}
