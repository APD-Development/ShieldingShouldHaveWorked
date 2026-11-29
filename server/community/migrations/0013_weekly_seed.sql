-- The weekly same-seed, same-rules leaderboard: one seed and one set of rules per week (weeks start Monday 00:00 UTC).
CREATE TABLE weekly_seeds (
  week_start INTEGER PRIMARY KEY,   -- ms since the epoch, a Monday 00:00 UTC
  seed TEXT NOT NULL,               -- the run seed, as the log records it
  ruleset_json TEXT NOT NULL,       -- challenges, difficulty, exotic and every slider every run on this board must use
  created_at INTEGER NOT NULL
);
