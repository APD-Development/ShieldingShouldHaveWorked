-- Prize winners. A winner is a ranked leaderboard run picked by the admin for a board and period. The winner proves it is
-- theirs by signing in to the account that submitted the run, or by posting the one-time claim code that only that account
-- can see. Payouts happen outside the game; the game only shows winners. Deleting the account or the run deletes the win.
CREATE TABLE leaderboard_winners (
  id TEXT PRIMARY KEY,
  run_id TEXT NOT NULL REFERENCES leaderboard_runs(id) ON DELETE CASCADE,
  account_id TEXT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  board TEXT NOT NULL,              -- 'week', 'month', 'year', 'weekly-seed' or 'bounty'
  period_start INTEGER,             -- the period's start (UTC milliseconds); null for a bounty
  prize TEXT NOT NULL,              -- what was won, as shown
  claim_code TEXT NOT NULL,         -- shown only to the winning account
  status TEXT NOT NULL,             -- 'announced', 'claimed' or 'removed'
  claimed_at INTEGER,
  created_at INTEGER NOT NULL
);
CREATE INDEX leaderboard_winners_by_account ON leaderboard_winners(account_id);
