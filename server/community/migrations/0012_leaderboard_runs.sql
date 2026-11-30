-- Runs submitted to the leaderboards. A run is linked to its account only by account_id (the server's own id); the
-- run data itself carries no name, email or device id. Deleting the account deletes its runs.
CREATE TABLE leaderboard_runs (
  id TEXT PRIMARY KEY,
  account_id TEXT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  run_id TEXT NOT NULL,             -- the run's own id from its log
  log_gz BLOB NOT NULL,             -- the run's log, gzip, exactly as submitted
  log_sha256 TEXT NOT NULL,         -- of the uncompressed log
  seed TEXT NOT NULL,
  hero_class TEXT NOT NULL,
  depth INTEGER NOT NULL,
  outcome TEXT NOT NULL,            -- 'won' or 'died'
  score INTEGER NOT NULL,
  ruleset_json TEXT NOT NULL,       -- challenges, difficulty, balance, exotic, ruleset id and every slider, as the log recorded them
  app_version TEXT NOT NULL,
  status TEXT NOT NULL,             -- 'ranked', 'under_review' or 'removed'
  reasons_json TEXT NOT NULL DEFAULT '[]', -- why it is under review
  created_at INTEGER NOT NULL,
  UNIQUE (account_id, run_id)
);
CREATE INDEX leaderboard_runs_by_status ON leaderboard_runs(status, created_at);
