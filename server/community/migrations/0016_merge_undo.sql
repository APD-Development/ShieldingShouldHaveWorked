-- A moderator's combine can be undone (Chris, Nov 30). Each combine records exactly what it moved, so undoing it puts
-- the upvotes, comments and names back where they were.
CREATE TABLE submission_merges (
  id TEXT PRIMARY KEY,
  from_id TEXT NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
  into_id TEXT NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
  admin_id TEXT NOT NULL,
  from_votes TEXT NOT NULL,    -- JSON [[account_id, created_at]]: every upvote the combined idea had
  added_votes TEXT NOT NULL,   -- JSON [account_id]: upvotes the combine added to the kept idea
  comment_ids TEXT NOT NULL,   -- JSON [comment_id]: comments moved to the kept idea
  added_credits TEXT NOT NULL, -- JSON [account_id]: names the combine added to the kept idea
  created_at INTEGER NOT NULL,
  undone_at INTEGER
);
CREATE INDEX submission_merges_into ON submission_merges (into_id);
