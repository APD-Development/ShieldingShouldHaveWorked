// Run leaderboards (Chris, Nov 29): submitting a finished run, ranking by ruleset-adjusted score, and holding runs whose log
// doesn't match what was submitted as "under review".
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { gzipSync, crc32 } from 'node:zlib';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { handle, periodOf } from '../src/app.js';
import { testDb } from './d1-node.js';
import { readLog, runStart, EVENT } from '../src/runlog.js';
import { SLIDERS, LEADERBOARD_SLIDER_MULTIPLIERS, adjustedScore, sliderMultiplier, fromLog, check } from '../src/leaderboard.js';

const HERE = dirname(fileURLToPath(import.meta.url));
// written by the game's own log writer (core LeaderboardRunTest keeps it in step)
const FIXTURE = readFileSync(join(HERE, 'fixtures', 'leaderboard-run.apdlog'));
// the same run from a build that records the phone model, as written, and as the game sends it (phone model blanked)
const DEVICE_FIXTURE = readFileSync(join(HERE, 'fixtures', 'leaderboard-run-device.apdlog'));
const DEVICE_SENT = readFileSync(join(HERE, 'fixtures', 'leaderboard-run-device-sent.apdlog'));
const SLIDER_VALUES = { ENEMY_HP: 100, ENEMY_DAMAGE: 125, ENEMY_DEFENSE: 100, ENEMY_ACCURACY: 100, ENEMY_EVASION: 100, ENEMY_SPAWN: 100,
  BOSS_HP: 100, BOSS_DAMAGE: 100, PLAYER_HP: 100, PLAYER_DAMAGE: 100, PLAYER_ACCURACY: 100, PLAYER_EVASION: 100, PLAYER_DEFENSE: 100,
  FOOD: 100, HUNGER: 100, HEALING: 100, EQUIPMENT: 100, UPGRADE_SCROLLS: 15 };
// what the app sends for the fixture (LeaderboardRun.json)
const claim = (over = {}) => ({ runId: 'lbfixture0001', seed: '5118448767497', heroClass: 'DUELIST', score: 1234, depth: 3, outcome: 'died',
  appVersion: '4.0.9-apd', ruleset: { challenges: 3, difficulty: 3, balance: 1, exotic: 0, rulesetId: 'r1-test', sliders: { ...SLIDER_VALUES } },
  log: gzipSync(FIXTURE).toString('base64'), ...over });


// the fixture as a different run: same bytes with another run id (same length), every checksum redone
function otherRun(id = 'lbfixture0002') {
  const b = Buffer.from(FIXTURE.toString('latin1').split('lbfixture0001').join(id), 'latin1');
  const bodyLen = b.readUInt16BE(5);
  b.writeUInt32BE(crc32(b.subarray(4, 7 + bodyLen)), 7 + bodyLen);
  let pos = 7 + bodyLen + 4;
  while (pos < b.length) {
    let len = 0, shift = 0, p = pos + 2, byte;
    do { byte = b[p++]; len |= (byte & 0x7f) << shift; shift += 7; } while (byte & 0x80);
    const end = p + len;
    b.writeUInt32BE(crc32(b.subarray(pos + 1, end)), end);
    pos = end + 4;
  }
  return b;
}

function setup(on = true) {
  const mail = [];
  let clock = 1_800_000_000_000, ip = 0;
  const env = { DB: testDb(), EMAIL_SIGNIN: 'on', ADMIN_EMAILS: 'chris@x.com', now: () => clock,
    MAILER: { async send(to, s, text) { mail.push({ to, text }); } }, GOOGLE: { async verify() { return null; } } };
  if (on) env.LEADERBOARDS = 'on';
  const call = async (method, path, body, token) => {
    const headers = { 'content-type': 'application/json', 'cf-connecting-ip': `10.2.0.${++ip}` };
    if (token) headers.authorization = `Bearer ${token}`;
    const r = await handle(new Request(`https://x${path}`, { method, headers, body: body ? JSON.stringify(body) : undefined }), env);
    return { status: r.status, body: await r.json() };
  };
  const join = async (email, name, ageOk = true) => {
    await call('POST', '/v1/auth/register', { email, password: 'longenough', displayName: name });
    const code = mail.filter((m) => m.to === email).pop().text.match(/\d{6}/)[0];
    const v = await call('POST', '/v1/auth/verify', { email, code });
    if (ageOk) await call('POST', '/v1/account/age', { passed: true }, v.body.token);
    return v.body.token;
  };
  return { env, call, join, tick: (ms) => { clock += ms; } };
}

test('the server reads the log the game writes', () => {
  const log = readLog(FIXTURE);
  assert.equal(log.sealed, true);
  assert.equal(log.header.runId, 'lbfixture0001');
  const s = runStart(log, log.events.find((e) => e.type === EVENT.RUN_START));
  assert.deepEqual([s.seed, s.heroClass, s.challenges, s.difficulty, s.difficultyBalance, s.rulesetId, s.apdVersionName],
    [5118448767497, 'DUELIST', 3, 3, 1, 'r1-test', '4.0.9-apd']);
  assert.equal(s.customRules, '1,100,125,100,100,100,100,100,100,100,100,100,100,100,100,100,100,100,15');
  assert.deepEqual(check(claim(), fromLog(FIXTURE)), []);
});

test('the slider list is the game\'s, in the game\'s order', () => {
  const java = readFileSync(join(HERE, '..', '..', '..', 'core', 'src', 'main', 'java', 'com', 'shatteredpixel', 'shatteredpixeldungeon',
    'apd', 'difficulty', 'CustomDungeonRules.java'), 'utf8');
  const body = java.slice(java.indexOf('enum Slider'), java.indexOf(';', java.indexOf('enum Slider')));
  assert.deepEqual([...body.matchAll(/([A-Z_]+)\(\d+,\d+\)/g)].map((m) => m[1]), SLIDERS);
});

test('every slider multiplier is the 1.0 placeholder, and the table can be per value later', () => {
  assert.deepEqual(Object.keys(LEADERBOARD_SLIDER_MULTIPLIERS), SLIDERS);
  for (const n of SLIDERS) assert.equal(LEADERBOARD_SLIDER_MULTIPLIERS[n], 1.0);
  assert.equal(adjustedScore(1234, SLIDER_VALUES), 1234);
  const later = { ...LEADERBOARD_SLIDER_MULTIPLIERS, ENEMY_DAMAGE: { 125: 1.5 } };
  assert.equal(sliderMultiplier('ENEMY_DAMAGE', 125, later), 1.5);
  assert.equal(sliderMultiplier('ENEMY_DAMAGE', 150, later), 1.0);
  assert.equal(adjustedScore(1234, SLIDER_VALUES, later), 1851);
});

test('with the server switch off, every leaderboard route is not there', async () => {
  const { call, join } = setup(false);
  const t = await join('a@x.com', 'Ana');
  for (const [m, p] of [['POST', '/v1/runs'], ['GET', '/v1/leaderboard'], ['GET', '/v1/runs/mine'], ['GET', '/v1/admin/runs']]) {
    const r = await call(m, p, m === 'POST' ? claim() : null, t);
    assert.equal(r.status, 404, p);
  }
});

test('a run that matches its log is ranked and shown with its rules', async () => {
  const { call, join } = setup();
  const t = await join('a@x.com', 'Ana');
  const r = await call('POST', '/v1/runs', claim(), t);
  assert.equal(r.status, 201);
  assert.deepEqual([r.body.status, r.body.reasons, r.body.rank, r.body.adjustedScore], ['ranked', [], 1, 1234]);
  const board = await call('GET', '/v1/leaderboard');
  assert.equal(board.body.runs.length, 1);
  const row = board.body.runs[0];
  assert.deepEqual([row.rank, row.displayName, row.heroClass, row.depth, row.outcome, row.score, row.adjustedScore],
    [1, 'Ana', 'DUELIST', 3, 'died', 1234, 1234]);
  assert.deepEqual(row.ruleset, { rulesetId: 'r1-test', challenges: 3, difficulty: 3, balance: 1, exotic: 0, sliders: SLIDER_VALUES });
  // nothing about the account but the display name the player chose for Community
  assert.ok(!JSON.stringify(board.body).includes('a@x.com'));
  assert.ok(!('accountId' in row) && !('email' in row) && !('log' in row));
  // sending the same run again keeps the first
  const again = await call('POST', '/v1/runs', claim(), t);
  assert.deepEqual([again.status, again.body.duplicate, again.body.status], [200, true, 'ranked']);
});

test('a run whose submission does not match its log is held for review, not ranked', async () => {
  for (const [over, why] of [
    [{ score: 99999 }, 'the score does not match the log'],
    [{ seed: '42' }, 'the seed does not match the log'],
    [{ heroClass: 'WARRIOR' }, 'the class does not match the log'],
    [{ depth: 26 }, 'the depth does not match the log'],
    [{ outcome: 'won' }, 'the outcome does not match the log'],
    [{ appVersion: '9.9.9' }, 'the app version does not match the log'],
    [{ ruleset: { ...claim().ruleset, challenges: 0 } }, 'the rules do not match the log'],
    [{ ruleset: { ...claim().ruleset, sliders: { ...SLIDER_VALUES, ENEMY_DAMAGE: 100 } } }, 'the sliders do not match the log'],
  ]) {
    const s = setup();
    const tok = await s.join('b@x.com', 'Bo');
    const r = await s.call('POST', '/v1/runs', claim(over), tok);
    assert.equal(r.status, 201, why);
    assert.equal(r.body.status, 'under_review', why);
    assert.ok(r.body.reasons.includes(why), `${why}: ${r.body.reasons}`);
    assert.equal(r.body.rank, null);
    assert.equal((await s.call('GET', '/v1/leaderboard')).body.runs.length, 0, why);
    // the stored run is the log's, never the claim's
    assert.equal((await s.call('GET', '/v1/runs/mine', null, tok)).body.runs[0].score, 1234);
  }
});

test('a damaged or unfinished log is refused, an outsized one too', async () => {
  const { call, join } = setup();
  const t = await join('a@x.com', 'Ana');
  const bad = Buffer.from(FIXTURE);
  bad[bad.length - 10] ^= 0xff;
  assert.deepEqual([(await call('POST', '/v1/runs', claim({ log: gzipSync(bad).toString('base64') }), t)).status], [422]);
  const cut = FIXTURE.subarray(0, FIXTURE.length - 12); // the seal frame and part of the end are gone
  assert.equal((await call('POST', '/v1/runs', claim({ log: gzipSync(cut).toString('base64') }), t)).status, 422);
  assert.equal((await call('POST', '/v1/runs', claim({ log: 'not base64 at all!' }), t)).status, 400);
  assert.equal((await call('POST', '/v1/runs', claim({ log: 'A'.repeat(3 * 1024 * 1024) }), t)).status, 413);
});

test('a log that still has the phone model is refused; the copy the game sends is ranked', async () => {
  assert.ok(DEVICE_FIXTURE.includes(Buffer.from('Nubia NX809J')));
  assert.ok(!DEVICE_SENT.includes(Buffer.from('Nubia NX809J')));
  assert.throws(() => fromLog(DEVICE_FIXTURE), (e) => e.code === 'log_has_device');
  const { call, join } = setup();
  const t = await join('a@x.com', 'Ana');
  const refused = await call('POST', '/v1/runs', claim({ log: gzipSync(DEVICE_FIXTURE).toString('base64') }), t);
  assert.equal(refused.status, 422);
  assert.equal(refused.body.error, 'log_has_device');
  const ok = await call('POST', '/v1/runs', claim({ log: gzipSync(DEVICE_SENT).toString('base64') }), t);
  assert.equal(ok.status, 201, JSON.stringify(ok.body));
  assert.equal(ok.body.status, 'ranked', JSON.stringify(ok.body));
});

test('only a signed-in 16+ Community member can submit', async () => {
  const { call, join } = setup();
  assert.equal((await call('POST', '/v1/runs', claim())).status, 401);
  const young = await join('k@x.com', 'Kid', false);
  const r = await call('POST', '/v1/runs', claim(), young);
  assert.deepEqual([r.status, r.body.error], [403, 'age_gate']);
});

test('reviewing a held run: the admin can read its log and rank or remove it', async () => {
  const { call, join } = setup();
  const chris = await join('chris@x.com', 'Chris');
  const t = await join('a@x.com', 'Ana');
  const held = await call('POST', '/v1/runs', claim({ score: 5 }), t);
  assert.equal(held.body.status, 'under_review');
  assert.equal((await call('GET', '/v1/admin/runs', null, t)).status, 403);
  const list = await call('GET', '/v1/admin/runs', null, chris);
  assert.equal(list.body.runs.length, 1);
  const log = await call('GET', `/v1/admin/runs/${held.body.id}/log`, null, chris);
  assert.deepEqual(Buffer.from(log.body.log, 'base64'), gzipSync(FIXTURE));
  assert.equal((await call('POST', `/v1/admin/runs/${held.body.id}/status`, { status: 'ranked' }, chris)).status, 200);
  assert.equal((await call('GET', '/v1/leaderboard')).body.runs.length, 1);
  assert.equal((await call('POST', `/v1/admin/runs/${held.body.id}/status`, { status: 'removed' }, chris)).status, 200);
  assert.equal((await call('GET', '/v1/leaderboard')).body.runs.length, 0);
  assert.equal((await call('GET', '/v1/runs/mine', null, t)).body.runs.length, 0);
});

test('each account shows once, with its best run; deleting the account deletes its runs', async () => {
  const { call, join, env, tick } = setup();
  const a = await join('a@x.com', 'Ana');
  const b = await join('b@x.com', 'Bo');
  await call('POST', '/v1/runs', claim(), a);
  tick(1000); // same score: the earlier run is ahead
  const bo = await call('POST', '/v1/runs', claim({ runId: 'lbfixture0002', log: gzipSync(otherRun()).toString('base64') }), b);
  assert.equal(bo.body.status, 'ranked', JSON.stringify(bo.body));
  const board = await call('GET', '/v1/leaderboard');
  assert.deepEqual(board.body.runs.map((r) => [r.rank, r.displayName]), [[1, 'Ana'], [2, 'Bo']]);
  assert.equal((await call('DELETE', '/v1/account', null, a)).status, 200);
  assert.deepEqual((await call('GET', '/v1/leaderboard')).body.runs.map((r) => r.displayName), ['Bo']);
  const left = await env.DB.prepare('SELECT COUNT(*) AS n FROM leaderboard_runs').first();
  assert.equal(left.n, 1);
});

test('weekly, monthly and yearly boards only count runs submitted in that period', async () => {
  const { call, join, tick } = setup();
  const a = await join('a@x.com', 'Ana');
  const { periodOf } = await import('../src/app.js');
  // 1_800_000_000_000 is Friday 2027-01-15 08:00 UTC
  const w = periodOf('week', 1_800_000_000_000);
  assert.equal(new Date(w.startsAt).toISOString(), '2027-01-11T00:00:00.000Z');
  assert.equal(w.endsAt - w.startsAt, 7 * 24 * 3600 * 1000);
  assert.equal(new Date(periodOf('month', 1_800_000_000_000).startsAt).toISOString(), '2027-01-01T00:00:00.000Z');
  assert.equal(new Date(periodOf('year', 1_800_000_000_000).endsAt).toISOString(), '2028-01-01T00:00:00.000Z');
  await call('POST', '/v1/runs', claim(), a);
  const count = async (q) => (await call('GET', `/v1/leaderboard?${q}`)).body.runs.length;
  assert.deepEqual([await count('period=week'), await count('period=month'), await count('period=year'), await count('period=all')], [1, 1, 1, 1]);
  tick(7 * 24 * 3600 * 1000); // next week
  assert.deepEqual([await count('period=week'), await count('period=month'), await count('period=year'), await count('period=all')], [0, 1, 1, 1]);
  tick(30 * 24 * 3600 * 1000); // next month
  assert.deepEqual([await count('period=week'), await count('period=month'), await count('period=year')], [0, 0, 1]);
  assert.equal((await call('GET', '/v1/leaderboard')).body.period.name, 'week');
  assert.equal((await call('GET', '/v1/leaderboard?period=decade')).status, 400);
});

test('the weekly same-seed board only ranks runs on this week\'s seed under exactly its rules', async () => {
  const { call, join } = setup();
  const chris = await join('chris@x.com', 'Chris');
  const a = await join('a@x.com', 'Ana');
  assert.equal((await call('GET', '/v1/weekly-seed')).body.weeklySeed, null);
  assert.equal((await call('GET', '/v1/leaderboard?board=weekly-seed')).body.runs.length, 0);
  const rules = { challenges: 3, difficulty: 3, exotic: 0, sliders: { ...SLIDER_VALUES } };
  assert.equal((await call('POST', '/v1/admin/weekly-seed', { seed: '5118448767497', ruleset: rules }, a)).status, 403);
  assert.equal((await call('POST', '/v1/admin/weekly-seed', { seed: '5118448767497', ruleset: rules }, chris)).status, 200);
  const ws = (await call('GET', '/v1/weekly-seed')).body.weeklySeed;
  assert.equal(ws.seed, '5118448767497');
  await call('POST', '/v1/runs', claim(), a);
  assert.equal((await call('GET', '/v1/leaderboard?board=weekly-seed')).body.runs.length, 1);
  // other rules for the same seed: off this board, still on the weekly one
  await call('POST', '/v1/admin/weekly-seed', { seed: '5118448767497', ruleset: { ...rules, sliders: { ...SLIDER_VALUES, ENEMY_DAMAGE: 100 } } }, chris);
  assert.equal((await call('GET', '/v1/leaderboard?board=weekly-seed')).body.runs.length, 0);
  assert.equal((await call('GET', '/v1/leaderboard?period=week')).body.runs.length, 1);
  await call('POST', '/v1/admin/weekly-seed', { seed: '42', ruleset: rules }, chris);
  assert.equal((await call('GET', '/v1/leaderboard?board=weekly-seed')).body.runs.length, 0);
});

test('prize winners: only the winning account sees the claim code, the admin checks it once, everyone sees the winner', async () => {
  const { call, join, env } = setup();
  const chris = await join('chris@x.com', 'Chris');
  const ana = await join('a@x.com', 'Ana');
  const bo = await join('b@x.com', 'Bo');
  const run = await call('POST', '/v1/runs', claim(), ana);
  const held = await call('POST', '/v1/runs', claim({ score: 5 }), bo);
  const week = periodOf('week', env.now()).startsAt;
  // only the admin names winners, and only ranked runs can win
  assert.equal((await call('POST', '/v1/admin/winners', { runId: run.body.id, board: 'week', periodStart: week, prize: '$20' }, ana)).status, 403);
  assert.deepEqual((await call('POST', '/v1/admin/winners', { runId: held.body.id, board: 'week', periodStart: week, prize: '$20' }, chris)).body.error, 'run_not_ranked');
  assert.equal((await call('POST', '/v1/admin/winners', { runId: run.body.id, board: 'daily', periodStart: week, prize: '$20' }, chris)).body.error, 'bad_board');
  const win = await call('POST', '/v1/admin/winners', { runId: run.body.id, board: 'week', periodStart: week + 3600_000, prize: '$20' }, chris);
  assert.equal(win.status, 201);
  assert.equal(win.body.periodStart, week, 'any time in the week names that week');
  assert.ok(!('claimCode' in win.body), 'the admin is not shown the code: the winner has to bring it');
  assert.equal((await call('POST', '/v1/admin/winners', { runId: run.body.id, board: 'week', periodStart: week, prize: '$20' }, chris)).body.error, 'already_a_winner');

  // public list: the winner's display name, run and prize, never the code or email
  const pub = await call('GET', '/v1/winners');
  assert.equal(pub.body.winners.length, 1);
  const w = pub.body.winners[0];
  assert.deepEqual([w.displayName, w.board, w.prize, w.claimed, w.run.score, w.run.heroClass], ['Ana', 'week', '$20', false, 1234, 'DUELIST']);
  assert.ok(!JSON.stringify(pub.body).includes('APD-') && !JSON.stringify(pub.body).includes('a@x.com'));

  // only Ana sees her code
  assert.equal((await call('GET', '/v1/winners/mine', null, bo)).body.winners.length, 0);
  assert.equal((await call('GET', '/v1/winners/mine')).status, 401);
  const mine = await call('GET', '/v1/winners/mine', null, ana);
  const code = mine.body.winners[0].claimCode;
  assert.match(code, /^APD-[0-9A-F]{5}-[0-9A-F]{5}$/);

  // a wrong code doesn't claim it; the right one (any case, stray spaces) does, once
  const wrong = await call('POST', `/v1/admin/winners/${win.body.id}/claim`, { code: 'APD-00000-00000' }, chris);
  assert.deepEqual([wrong.body.match, wrong.body.status], [false, 'announced']);
  assert.equal((await call('POST', `/v1/admin/winners/${win.body.id}/claim`, { code }, ana)).status, 403);
  const right = await call('POST', `/v1/admin/winners/${win.body.id}/claim`, { code: ` ${code.toLowerCase()} ` }, chris);
  assert.deepEqual([right.body.match, right.body.status], [true, 'claimed']);
  assert.equal((await call('POST', `/v1/admin/winners/${win.body.id}/claim`, { code }, chris)).body.error, 'prize_already_claimed');
  assert.equal((await call('GET', '/v1/winners')).body.winners[0].claimed, true);
  assert.ok(!('claimCode' in (await call('GET', '/v1/winners/mine', null, ana)).body.winners[0]), 'a used code is not shown again');

  // a bounty has no period; a removed win disappears and can be named again
  const bounty = await call('POST', '/v1/admin/winners', { runId: run.body.id, board: 'bounty', prize: 'Hardest bounty' }, chris);
  assert.deepEqual([bounty.status, bounty.body.periodStart], [201, null]);
  assert.equal((await call('POST', `/v1/admin/winners/${bounty.body.id}/remove`, {}, chris)).status, 200);
  assert.equal((await call('GET', '/v1/winners')).body.winners.length, 1);
  assert.equal((await call('POST', '/v1/admin/winners', { runId: run.body.id, board: 'bounty', prize: 'Hardest bounty' }, chris)).status, 201);
});

test('with the server switch off, the winners routes are not there', async () => {
  const { call } = setup(false);
  assert.equal((await call('GET', '/v1/winners')).status, 404);
  assert.equal((await call('GET', '/v1/winners/mine')).status, 404);
});

test('a closed board can be looked back at with ?at=', async () => {
  const { call, join, tick, env } = setup();
  const ana = await join('a@x.com', 'Ana');
  await call('POST', '/v1/runs', claim(), ana);
  const then = env.now();
  tick(8 * 24 * 3600 * 1000);
  assert.equal((await call('GET', '/v1/leaderboard?period=week')).body.runs.length, 0);
  const back = await call('GET', `/v1/leaderboard?period=week&at=${then}`);
  assert.equal(back.body.runs.length, 1);
  assert.equal(back.body.period.startsAt, periodOf('week', then).startsAt);
  // a time in the future is ignored: the board is the current one
  assert.equal((await call('GET', `/v1/leaderboard?period=week&at=${env.now() + 30 * 24 * 3600 * 1000}`)).body.runs.length, 0);
});

test('the weekly seed must be one players can type in', async () => {
  const { call, join } = setup();
  const chris = await join('chris@x.com', 'Chris');
  const rules = { challenges: 3, difficulty: 3, exotic: 0, sliders: { ...SLIDER_VALUES } };
  for (const seed of ['-1', '5429503678976', '99999999999999', 'abc', ''])
    assert.equal((await call('POST', '/v1/admin/weekly-seed', { seed, ruleset: rules }, chris)).body.error, 'bad_seed', seed);
  assert.equal((await call('POST', '/v1/admin/weekly-seed', { seed: '5429503678975', ruleset: rules }, chris)).status, 200);
  assert.equal((await call('POST', '/v1/admin/weekly-seed', { seed: '0', ruleset: rules }, chris)).status, 200);
});

test('the same run sent from a second account is held for review; the first keeps its place', async () => {
  const { call, join } = setup();
  const ana = await join('a@x.com', 'Ana');
  const bo = await join('b@x.com', 'Bo');
  const first = await call('POST', '/v1/runs', claim(), ana);
  assert.equal(first.body.status, 'ranked');
  const copy = await call('POST', '/v1/runs', claim(), bo);
  assert.equal(copy.status, 201);
  assert.equal(copy.body.status, 'under_review');
  assert.ok(copy.body.reasons.includes('another account already submitted this run'));
  const board = await call('GET', '/v1/leaderboard');
  assert.deepEqual(board.body.runs.map((r) => r.displayName), ['Ana']);
  // the same player sending it again is still just a duplicate, not a copy
  assert.equal((await call('POST', '/v1/runs', claim(), ana)).body.duplicate, true);
});
