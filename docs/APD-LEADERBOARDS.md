# Run submission, leaderboards and prizes

Chris, Nov 29, 2026: due in the game by January 1, 2027. Every part is behind its own switch and OFF in every Play build until Chris says otherwise.

## Switches

| Part | Game switch | Server switch | Status |
|---|---|---|---|
| Run submission + leaderboards | `ApdFeatures.leaderboards()` (feature-file line `leaderboards`) | `LEADERBOARDS = "on"` | built and tested |
| Prize winners and claim codes | `ApdFeatures.leaderboards()` | `LEADERBOARDS = "on"` | built and tested |
| Play this week's seed | `ApdFeatures.leaderboards()` | `LEADERBOARDS = "on"` | built and tested |
| Support the developer + Join the Discord | `ApdFeatures.support()` (feature-file line `support`) | none | Google Play billing built (Android build checked by CI); Steam not built, needs a Steam app first |

Feature-file lines exist only in the private developer build (`-PapdTestBuild`, see `android/build.gradle`). The Play bundle is built without it, so it has no feature file and every switch is off. `LeaderboardSwitchTest` and `SupportStoreTest` pin this. On the server, every leaderboard route answers 404 until `LEADERBOARDS` is set to `on` (like `EMAIL_SIGNIN`).

## 1. Submitting a run

- After a run, the run's ranking window shows **Submit to leaderboard**. It appears only when the switch is on, the setting **Submit runs to leaderboards** is on (Settings > Statistics & History, off by default) and a Community server is set.
- Nothing is sent when the button is tapped. Community opens (sign-in and the 16+ gate first), shows exactly what will be sent, and only **Submit** sends it.
- What is sent (`apd/community/LeaderboardRun`): the run's sealed log (gzip), its seed, its rules (every slider, the challenges, difficulty, balance revision, exotic chance, ruleset id), score, class, depth, outcome and app version. All of it is read from the run's own log. There is no name, email, account or device field (`LeaderboardRunTest` checks the exact field list). Logs from builds that record the phone model (the `run.info` "Build and device" fact) are sent with the phone model blanked (`apd/community/SubmittedLog`); the log on the phone is unchanged, and the server refuses any log that still has a phone model (`log_has_device`). The server links the run to the account from the signed-in session, by the account's internal id.
- Only won or lost runs with a complete log can be submitted. Quit runs, review playthroughs, unfinished logs and runs whose rules weren't recorded are refused on the device with a reason.

## 2. Leaderboards

- Boards: this week, this month, this year (UTC; weeks start Monday 00:00) and all time, each account's best ranked run, highest adjusted score first, ties to the earlier run.
- **Adjusted score** = round(score × the product of the run's slider multipliers). The multipliers are the table `LEADERBOARD_SLIDER_MULTIPLIERS` in `server/community/src/leaderboard.js`: **every slider is 1.0, a placeholder until the final multipliers replace it.** Each entry can be one number or a `{ sliderValue: multiplier }` table. Changing it re-ranks stored runs the next time a board is read; stored scores never change.
- Every run is shown with its rules next to its score (difficulty, how many challenges, every slider that isn't at its default).
- **This week's seed**: one seed and one set of rules per week, set with `POST /v1/admin/weekly-seed` (a seed players can type in: 0 up to 26^9). Only runs on that seed with exactly those rules (challenges, difficulty, exotic chance, every slider) count. **Play this week's seed** (on that board) sets the next run's seed, challenges, difficulty, exotic chance and sliders to the week's after the player confirms, then opens hero select; the player's own settings are kept and **Put my usual settings back** restores them (`apd/community/WeeklySeedSetup`).
- A closed board can be read with `&at=<ms>` (any time inside that period), which is how last week's, month's or year's winner is picked.

## 3. Checking runs before they're ranked

The server reads the submitted log itself (`server/community/src/runlog.js`, the same format as `apd/stats/LogFormat`) and refuses a log that is damaged, unsealed, cut short or too big. Then it holds the run **under review** (not ranked) if anything doesn't add up:

- what was submitted (run id, seed, class, score, depth, outcome, app version, rules, sliders) against the log's own run start and run end;
- the log against itself: one run id, seed, class and rules throughout, starts at the beginning of the run, no missing events, no rule changes or rollbacks during the run, nothing after the end, the deepest floor at the end equal to the floors the log entered, the turn count at the end equal to the log's clock.

One run, one player: a run that another account already submitted (the same run id, or the exact same log) is held under review with the reason "another account already submitted this run". The first submission keeps its place. The same player sending a run again just gets their first submission back.

What is stored comes from the log, never from the claim. An admin can list runs under review, download a run's log, and rank or remove it (`/v1/admin/runs`). Checked against Chris's 118 recorded runs: every complete won or lost run with nothing unusual passed. The ones held were quit runs, logs that start partway through a run, runs with a rollback, and one damaged old run.

What this does not do yet: replay the run from its seed in the game itself. A log made up from scratch so that it agrees with itself would pass these checks. Runs that use bugs or exploits are excluded by the prize rules and by review, not by these checks.

## 4. Prize winners

- A moderator names a winner in Community > Moderation > **Leaderboard winners**: last week's, last month's or last year's board (the closed board, by adjusted score), or the **Hardest bounty** (ranked runs won on the All hardest preset with all 9 challenges on). Only a ranked run can win. The moderator types what the prize is.
- Each win gets a one-time claim code (`APD-XXXXX-XXXXX`) that only the winning account sees, in Leaderboards > **My prizes**. The winner proves the run is theirs by signing in to that account, or by posting the code where the prize rules say. The moderator checks a posted code in **Check a claim code**: a match marks the prize claimed and the code is never shown or accepted again. The moderator is never shown the code.
- Leaderboards > **Winners** shows every winner: display name, board and period, prize, the run and its rules, and whether it's claimed. Never the code or email.
- Payouts happen outside the game. The game only shows winners.
- Server: `GET /v1/winners`, `GET /v1/winners/mine`, `POST /v1/admin/winners`, `POST /v1/admin/winners/:id/claim`, `POST /v1/admin/winners/:id/remove`; table `leaderboard_winners` (migration 0014). Deleting the account or the run deletes the win.

## 5. Support the developer

- APD Settings > **Support** (the section only exists with the `support` switch on): **Support the developer** and **Join the Discord** (https://discord.gg/YmcbvRXf9).
- Support is a one-time purchase through the store the game came from. Products, all one-time and consumable: `support_2`, `support_5`, `support_10`, `support_25`, `support_50`, `support_100` (Chris, Nov 30: US$2, 5, 10, 25, 50, 100). Prices and names come from the store. A purchase is consumed right away so it can be bought again. It unlocks nothing and changes nothing in the game, the leaderboards or who can win a prize; the screen says so.
- Android: Google Play billing 8.3.0 (`android/.../PlaySupportStore`). The billing client is made only when the player opens Support the developer. A pending purchase finishes on its own; one that completed while the game was closed is finished next time.
- The game never mentions paying any other way and never links to an outside payment page; the only outside link is the Discord invite (`SupportStoreTest` checks the support code and settings text).
- Steam: not built. It needs a Steam app (App ID) and a publisher Web API key before it can be built and tested.
- Adding Play billing adds the billing permission to every Android build, the Play bundle included, even with the switch off. That is what lets the support products be created in Play Console.

## Not built yet

- Steam's payment system for Support the developer (needs the Steam app).
- A seed replay check in the game's own code, for runs under review.
