-- Community ideas (Chris, Nov 30).
-- Each player combined into a ticket keeps their own idea text on it ("Also suggested by <name>").
ALTER TABLE submission_credits ADD COLUMN title TEXT;
ALTER TABLE submission_credits ADD COLUMN body TEXT;
-- Ideas are matched by meaning: each idea's embedding is stored once (JSON array) so it isn't worked out again.
ALTER TABLE submissions ADD COLUMN embedding TEXT;
-- "It's different" on an idea that is the same as another goes to Chris's review queue (status 'review'); review_match is
-- the idea it matched. Uncleared at the end of the submission month it is either credited on the matching ballot idea
-- (status 'combined') or rolled over (status 'rolled', hidden) and shown when the next season's submissions open.
ALTER TABLE submissions ADD COLUMN review_match TEXT;
