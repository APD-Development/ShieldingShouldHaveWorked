// Run leaderboards: the ruleset-adjusted score, and the check a submitted run must pass before it is ranked.
import { readLog, fields, runStart, runEnd, sessionStart, levelEnter, EVENT, OUTCOME, SEED_REVIEW, LogError } from './runlog.js';

// The custom-rules sliders, in the order the game stores them (CustomDungeonRules.Slider; a test reads the Java enum to
// keep this list in step).
export const SLIDERS = ['ENEMY_HP', 'ENEMY_DAMAGE', 'ENEMY_DEFENSE', 'ENEMY_ACCURACY', 'ENEMY_EVASION', 'ENEMY_SPAWN',
  'BOSS_HP', 'BOSS_DAMAGE', 'PLAYER_HP', 'PLAYER_DAMAGE', 'PLAYER_ACCURACY', 'PLAYER_EVASION', 'PLAYER_DEFENSE',
  'FOOD', 'HUNGER', 'HEALING', 'EQUIPMENT', 'UPGRADE_SCROLLS'];

// LEADERBOARD SLIDER MULTIPLIERS: PLACEHOLDER. Chris, Nov 29: the slider multipliers aren't final, so every slider is 1.0
// until he replaces this table. Each entry is either one number for every value of that slider, or a table of
// { sliderValue: multiplier } (a value missing from such a table counts as 1.0). A run's leaderboard score is
// round(score x the product of its sliders' multipliers). Changing this table re-ranks every stored run the next time
// the leaderboard is read; stored scores are never rewritten.
export const LEADERBOARD_SLIDER_MULTIPLIERS = {
  ENEMY_HP: 1.0, ENEMY_DAMAGE: 1.0, ENEMY_DEFENSE: 1.0, ENEMY_ACCURACY: 1.0, ENEMY_EVASION: 1.0, ENEMY_SPAWN: 1.0,
  BOSS_HP: 1.0, BOSS_DAMAGE: 1.0, PLAYER_HP: 1.0, PLAYER_DAMAGE: 1.0, PLAYER_ACCURACY: 1.0, PLAYER_EVASION: 1.0,
  PLAYER_DEFENSE: 1.0, FOOD: 1.0, HUNGER: 1.0, HEALING: 1.0, EQUIPMENT: 1.0, UPGRADE_SCROLLS: 1.0,
};

export function sliderMultiplier(name, value, table = LEADERBOARD_SLIDER_MULTIPLIERS) {
  const m = table[name];
  if (typeof m === 'number') return m;
  if (m && typeof m === 'object') { const v = m[String(value)]; return typeof v === 'number' ? v : 1.0; }
  return 1.0;
}

export function adjustedScore(score, sliders, table = LEADERBOARD_SLIDER_MULTIPLIERS) {
  let f = 1.0;
  for (const name of SLIDERS) f *= sliderMultiplier(name, sliders[name], table);
  return Math.round(Number(score) * f);
}

// "1,100,100,...": the version and one value per slider, as RunStart.customRules stores it
export function parseSliders(text) {
  if (typeof text !== 'string' || !text) return null;
  const p = text.split(',');
  if (p.length !== SLIDERS.length + 1 || p[0] !== '1') return null;
  const out = {};
  for (let i = 0; i < SLIDERS.length; i++) {
    const v = Number(p[i + 1]);
    if (!Number.isInteger(v)) return null;
    out[SLIDERS[i]] = v;
  }
  return out;
}

const OUTCOME_NAME = { [OUTCOME.DIED]: 'died', [OUTCOME.WON]: 'won' };

// A leaderboard run carries no device information. The game blanks the phone model (the fourth tag of the "Build and device"
// fact, run.info) before sending; a log that still has it is refused rather than stored.
function hasPhoneModel(log, e) {
  const f = fields(log, e);
  if (f.str() !== 'run.info') return false;
  f.str(); f.str();
  const values = f.u();
  for (let i = 0; i < values; i++) f.s();
  const tags = f.u();
  for (let i = 0; i < tags; i++) { const t = f.str(); if (i === 3 && t !== '') return true; }
  return false;
}

// Everything the run's own log says about it, worked out from the log alone.
export function fromLog(bytes) {
  const log = readLog(bytes);
  if (!log.sealed) throw new LogError('log_not_complete');
  if (log.sealEventCount !== log.eventCount) throw new LogError('log_not_complete');
  const starts = [], ends = [], sessions = [];
  let gaps = 0, rulesetChanges = 0, rollbacks = 0, maxDepth = 0, lastClock = 0, after = 0;
  for (const e of log.events) {
    // the game links the run to its ranking record right after the end; anything else after the end doesn't belong
    if (ends.length && e.type !== EVENT.RANKING_LINK) after++;
    switch (e.type) {
      case EVENT.RUN_START: starts.push(runStart(log, e)); break;
      case EVENT.RUN_END: ends.push({ ...runEnd(log, e), clock: e.clock }); break;
      case EVENT.SESSION_START: sessions.push(sessionStart(log, e)); break;
      case EVENT.LEVEL_ENTER: { const l = levelEnter(log, e); if (l.branch === 0) maxDepth = Math.max(maxDepth, l.depth); break; }
      case EVENT.GAP: gaps++; break;
      case EVENT.RULESET_CHANGE: rulesetChanges++; break;
      case EVENT.ROLLBACK: rollbacks++; break;
      case EVENT.FACT: case EVENT.FACT_INTERNAL: if (hasPhoneModel(log, e)) throw new LogError('log_has_device'); break;
      default:
    }
    lastClock = e.clock;
  }
  return { header: log.header, starts, ends, sessions, gaps, rulesetChanges, rollbacks, maxDepth, lastClock, eventsAfterEnd: after };
}

// Why a run can't be ranked, checked against its log: [] when everything adds up. claim is what the app sent.
export function check(claim, facts) {
  const why = [];
  const s = facts.starts[0];
  const end = facts.ends[facts.ends.length - 1];
  if (!s) return ['the log has no run start'];
  if (!end) return ['the log has no run end'];
  if (facts.ends.length !== 1) why.push('the log has more than one run end');
  if (s.partial || s.segment !== 0) why.push('the log starts in the middle of the run');
  if (facts.header.runId !== s.runId) why.push("the log's run id doesn't match its run start");
  for (const o of facts.starts.slice(1)) {
    if (o.runId !== s.runId || String(o.seed) !== String(s.seed) || o.heroClass !== s.heroClass || o.customRules !== s.customRules
      || o.challenges !== s.challenges || o.difficulty !== s.difficulty || o.rulesetId !== s.rulesetId) {
      why.push('the seed, class or rules change between sessions');
      break;
    }
  }
  if (s.seedType === SEED_REVIEW) why.push('a review playthrough is not a ranked run');
  if (facts.gaps > 0) why.push('the log is missing events');
  if (facts.rulesetChanges > 0 || end.rulesetChanges > 0) why.push('the rules changed during the run');
  if (facts.rollbacks > 0) why.push('the run was rolled back');
  if (facts.eventsAfterEnd > 0) why.push('the log goes on after the run ended');
  if (!(end.outcome in OUTCOME_NAME)) why.push('the run has no result');
  const sliders = parseSliders(s.customRules);
  if (!sliders) why.push("the run's sliders were not recorded");
  // the log against itself: the end must agree with how far the run went and how long it took
  if (end.deepest !== facts.maxDepth) why.push('the deepest floor at the end does not match the floors the log entered');
  if (end.depth > end.deepest) why.push('the final floor is deeper than the deepest floor');
  if (end.turns !== end.clock) why.push('the turn count at the end does not match the log');
  if (typeof end.score !== 'number' || end.score < 0) why.push('the score is not a usable number');
  // what was submitted against the log
  const last = facts.sessions.length ? facts.sessions[facts.sessions.length - 1] : s;
  const same = (a, b) => String(a) === String(b);
  if (!same(claim.runId, s.runId)) why.push('the run id does not match the log');
  if (!same(claim.seed, s.seed)) why.push('the seed does not match the log');
  if (!same(claim.heroClass, s.heroClass)) why.push('the class does not match the log');
  if (!same(claim.score, end.score)) why.push('the score does not match the log');
  if (!same(claim.depth, end.depth)) why.push('the depth does not match the log');
  if (!same(claim.outcome, OUTCOME_NAME[end.outcome])) why.push('the outcome does not match the log');
  if (!same(claim.appVersion, last.apdVersionName)) why.push('the app version does not match the log');
  const r = claim.ruleset || {};
  if (!same(r.challenges, s.challenges) || !same(r.difficulty, s.difficulty) || !same(r.balance, s.difficultyBalance)
    || !same(r.exotic, s.exoticChance) || !same(r.rulesetId, s.rulesetId)) why.push('the rules do not match the log');
  if (sliders) for (const n of SLIDERS) if (!r.sliders || !same(r.sliders[n], sliders[n])) { why.push('the sliders do not match the log'); break; }
  return why;
}

// The ruleset shown next to a run's score, from what the log recorded.
export function rulesetOf(s) {
  return { rulesetId: s.rulesetId, challenges: s.challenges, difficulty: s.difficulty, balance: s.difficultyBalance,
    exotic: s.exoticChance, sliders: parseSliders(s.customRules) };
}
