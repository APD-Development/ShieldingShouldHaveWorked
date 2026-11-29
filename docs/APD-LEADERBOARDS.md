# Run submission, leaderboards and prizes

Chris, Nov 29, 2026: due in the game by January 1, 2027. Every part is behind its own switch and OFF in every Play build until Chris says otherwise.

## Switches

| Part | Game switch | Server switch | Status |
|---|---|---|---|
| Run submission + leaderboards | `ApdFeatures.leaderboards()` (feature-file line `leaderboards`) | `LEADERBOARDS = "on"` | built and tested |
| Prize winner proof | not built yet | not built yet | to do |
| Support the developer (Google Play billing / Steam) | not built yet | none | to do |

Feature-file lines exist only in the private developer build (`-PapdTestBuild`, see `android/build.gradle`). The Play bundle is built without it, so it has no feature file and every switch is off. `LeaderboardSwitchTest` pins this. On the server, every leaderboard route answers 404 until `LEADERBOARDS` is set to `on` (like `EMAIL_SIGNIN`).

## 1. Submitting a run

- After a run, the run's ranking window shows **Submit to leaderboard**. It appears only when the switch is on, the setting **Submit runs to leaderboards** is on (Settings > Statistics & History, off by default) and a Community server is set.
- Nothing is sent when the button is tapped. Community opens (sign-in and the 16+ gate first), shows exactly what will be sent, and only **Submit** sends it.
- What is sent (`apd/community/LeaderboardRun`): the run's sealed log (gzip), its seed, its rules (every slider, the challenges, difficulty, balance revision, exotic chance, ruleset id), score, class, depth, outcome and app version. All of it is read from the run's own log. There is no name, email, account or device field (`LeaderboardRunTest` checks the exact field list). The server links the run to the account from the signed-in session, by the account's internal id.
- Only won or lost runs with a complete log can be submitted. Quit runs, review playthroughs, unfinished logs and runs whose rules weren't recorded are refused on the device with a reason.

## 2. Leaderboards

- Boards: this week, this month, this year (UTC; weeks start Monday 00:00) and all time, each account's best ranked run, highest adjusted score first, ties to the earlier run.
- **Adjusted score** = round(score × the product of the run's slider multipliers). The multipliers are the table `LEADERBOARD_SLIDER_MULTIPLIERS` in `server/community/src/leaderboard.js`: **every slider is 1.0, a placeholder until the final multipliers replace it.** Each entry can be one number or a `{ sliderValue: multiplier }` table. Changing it re-ranks stored runs the next time a board is read; stored scores never change.
- Every run is shown with its rules next to its score (difficulty, how many challenges, every slider that isn't at its default).
- **This week's seed**: one seed and one set of rules per week, set with `POST /v1/admin/weekly-seed`. Only runs on that seed with exactly those rules (challenges, difficulty, exotic chance, every slider) count.

## 3. Checking runs before they're ranked

The server reads the submitted log itself (`server/community/src/runlog.js`, the same format as `apd/stats/LogFormat`) and refuses a log that is damaged, unsealed, cut short or too big. Then it holds the run **under review** (not ranked) if anything doesn't add up:

- what was submitted (run id, seed, class, score, depth, outcome, app version, rules, sliders) against the log's own run start and run end;
- the log against itself: one run id, seed, class and rules throughout, starts at the beginning of the run, no missing events, no rule changes or rollbacks during the run, nothing after the end, the deepest floor at the end equal to the floors the log entered, the turn count at the end equal to the log's clock.

What is stored comes from the log, never from the claim. An admin can list runs under review, download a run's log, and rank or remove it (`/v1/admin/runs`). Checked against Chris's 118 recorded runs: every complete won or lost run with nothing unusual passed. The ones held were quit runs, logs that start partway through a run, runs with a rollback, and one damaged old run.

What this does not do yet: replay the run from its seed in the game itself. A log made up from scratch so that it agrees with itself would pass these checks. Runs that use bugs or exploits are excluded by the prize rules and by review, not by these checks.

## Not built yet

- Prize winner proof (part 4): a one-time code shown only in the winning account, and the winners list.
- Support the developer (part 5): Google Play billing on the Play build, Steam's payment system on the Steam build, and "Join the Discord".
- A "Play this week's seed" button that starts a run with the week's seed and rules (players can type the seed shown today).
- A seed replay check in the game's own code, for runs under review.
