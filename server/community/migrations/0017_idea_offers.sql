-- When the server shows a player a matching idea (409 similar_idea), it remembers the offer for an hour, so the player can
-- combine into exactly that idea even if the meaning check answers differently the second time.
CREATE TABLE submission_offers (
  account_id TEXT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  submission_id TEXT NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
  created_at INTEGER NOT NULL,
  PRIMARY KEY (account_id, submission_id)
);
