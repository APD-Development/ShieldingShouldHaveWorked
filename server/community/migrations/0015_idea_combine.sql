-- Combining ideas (Chris, Nov 29). The first poster's idea is the ticket; players whose ideas were combined into it are
-- listed on it too. Opening an idea is remembered, so a player can't read a ticket and then post it as their own.
CREATE TABLE submission_views (
  account_id TEXT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  submission_id TEXT NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
  first_at INTEGER NOT NULL,
  PRIMARY KEY (account_id, submission_id)
);
CREATE TABLE submission_credits (
  submission_id TEXT NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
  account_id TEXT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  how TEXT NOT NULL,                -- 'player' (they chose to combine), 'server' (near-exact copy) or 'moderator'
  created_at INTEGER NOT NULL,
  PRIMARY KEY (submission_id, account_id)
);
ALTER TABLE submissions ADD COLUMN merged_into TEXT; -- set when a moderator combined this idea into another
