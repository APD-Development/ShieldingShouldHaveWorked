# APD Simulator feature list (owner, Nov 29)

The owner's list of 82 things the simulator itself should do ("Here do this too"). Status is from the code, kept up to date by whoever works on it. Work top to bottom unless the owner says otherwise; small and finished beats large and half done. NOT BUILT means nothing exists yet.

1. Pause and resume any run.  
   **DONE (Pause button)**
2. Step forward one turn at a time while paused.  
   **DONE (S22): while paused the speed button reads Step and plays one turn**
3. Speed control, with max speed wrapping back to 1x.  
   **DONE (S11)**
4. Follow the hero, or pan and zoom the map freely.  
   **NOT BUILT**
5. Watch several runs at once in a grid, and tap one to go full screen.  
   **NOT BUILT**
6. Switch between running bots without stopping them.  
   **NOT BUILT**
7. See what the bot is trying to do right now and why, like 'heading to stairs: floor 94 percent seen'.  
   **DONE (after S23): two lines above the status line: the bot's latest action with its reason**
8. See the bot's planned path drawn on the map.  
   **NOT BUILT**
9. Overlay showing tiles seen, tiles walked, and tiles never seen.  
   **NOT BUILT**
10. Overlay showing every spot the bot searched, colored by how many times.  
   **NOT BUILT**
11. Open the bot's inventory, bags, equipped gear and gold.  
   **DONE (S22): Bag button opens the game's own inventory window, every bag tab, look only; Visual only**
12. Open the bot's hero screen: stats, talents, subclass, buffs, hunger.  
   **DONE (after S23): Hero button in the log window opens the game's own hero window (stats, talents, buffs); Visual only**
13. Tap any enemy or item on screen to see its info, like in the game.  
   **NOT BUILT**
14. Scrolling message log of everything the game said.  
   **DONE (after S23): tap the two "what the bot is doing" lines; the window lists the last 50 game messages (Visual)**
15. Bot decision log: every choice with its reason, like 'drank healing at 12 percent HP'.  
   **DONE (after S23): same window, the last 50 decisions with their reasons, with Copy**
16. Floor progress bar showing percent seen and turns spent on this floor.  
   **DONE as text (after S23): "Floor 3: 82% seen, 143 turns here" above the status line; no bar**
17. Take over a run mid-game and play it yourself from where the bot is.  
   **DONE (Drive button)**
18. Hand the run back to the bot after playing.  
   **DONE (Drive button again)**
19. Rewind a run to an earlier checkpoint.  
   **NOT BUILT**
20. Fork a run from any point and continue it with different settings.  
   **NOT BUILT**
21. Give the bot a one-off order, like go to the stairs, eat now, or search here.  
   **NOT BUILT**
22. Breakpoints: auto-pause when HP drops below a set percent, a boss is reached, it starts starving, it gets stuck, a rare item appears, or a bug fires.  
   **PARTLY (after S23): "Pause the run" setting with one choice at a time: health under 25%, a boss floor, starving, a bug found; no stuck or rare item, no custom percent**
23. Pick the seed: random, daily, a typed seed, or one of your own past seeds.  
   **PARTLY: random, typed, own past seeds; no daily**
24. Run the same seed with several different settings side by side.  
   **NOT BUILT**
25. Queue a batch of runs, with a count and a stop rule: N runs, until a win, until a bug, or forever.  
   **PARTLY: Stop setting (forever, N runs, and the others in SimProfile.Stop); no queue**
26. Save and load setting presets, including a Play like Chris preset.  
   **DONE (S24): ten presets, Play like Chris, and one saved set of your own ("Save these as My saved settings" and "My saved settings")**
27. A/B test: two presets on the same seeds, results compared automatically.  
   **NOT BUILT**
28. Coverage mode: run the set of combinations that tests every pair of settings.  
   **NOT BUILT**
29. Pick which APD build the bots run on.  
   **NOT BUILT**
30. Choose how many runs at once per device.  
   **DONE on PC (workers); phone plays one at a time**
31. Headless app for speed and Visual app for watching.  
   **DONE**
32. Replay any finished run turn by turn.  
   **NOT BUILT**
33. Scrub a timeline to any turn, and jump straight to the death.  
   **NOT BUILT**
34. Floor replay map of the path walked, like in APD.  
   **NOT BUILT**
35. Watch the bot's run next to your own run on the same seed.  
   **NOT BUILT**
36. Export a replay as a video or GIF to share.  
   **NOT BUILT**
37. Replay a bug report from the exact moment it happened.  
   **DONE**
38. Benchmark button: averages and breakdown in plain sentences, like the How Chris plays report.  
   **DONE first version (S22): Benchmark report button, sentences in sections, from the run logs**
39. Filter every stat by build, date, class, and any bot setting.  
   **PARTLY (S22): filters for class, play style, intelligence, exploration, Play like Chris, build and last 1/7/30 days; no free date range, no other bot settings**
40. Bots compared side by side with your real runs.  
   **DONE first version (S22): each number in the Benchmark report shows the owner's real runs next to it where the logs have it; needs the real history to be reachable on the device**
41. Per-run summary page.  
   **DONE (S24): tap a run in the Run log for its summary page (everything recorded about it), with Watch it and Copy**
42. Charts across builds, showing whether a change made the bots better or worse.  
   **NOT BUILT**
43. Alerts when a new build makes things worse, like lower depth, more starving, or new crashes.  
   **NOT BUILT**
44. Win rate per intelligence level against its target.  
   **DONE (after S23): in the Benchmark report, each intelligence level with its wins, runs, rate and target, and a warning under 200 runs**
45. Show how many runs each number is based on, so small samples aren't trusted.  
   **PARTLY (S22): the Benchmark report states how many runs it is based on and warns under 30**
46. Where runs end: deaths by floor, and top killers.  
   **DONE (S22): in the Benchmark report (top killers, floors where runs end, runs past each boss)**
47. Export any report as a PDF for ElevenReader, or as a spreadsheet.  
   **PARTLY (after S23): the Benchmark report shares as a zip with the report as text and every run as a spreadsheet (csv); no PDF**
48. Automatic bug reports.  
   **DONE**
49. Phone notification when a bug is found.  
   **DONE**
50. Last 30 actions saved with every run.  
   **DONE**
51. List of all bug reports, filtered by type and severity.  
   **DONE (S24): the bug list filters by kind and lists the most severe first**
52. Identical bugs grouped together with a count.  
   **PARTLY: same bug is counted ("seen N times"), no grouping page**
53. Mark a bug as known, fixed, or ignore.  
   **DONE (after S23): Mark button on a report cycles none, known, fixed, ignore; the list shows it**
54. Screenshot attached to every bug report.  
   **NOT BUILT**
55. One-tap export of a bug report ready to send to the coding chat.  
   **DONE (Share, and Share all as one file, S18)**
56. Export logs.  
   **DONE**
57. Import logs from other devices, like your PC or Pie's phone, and merge them into one dataset.  
   **NOT BUILT**
58. Storage meter showing how much the logs use.  
   **DONE (after S23): the home screen says how many MB the simulator keeps and how many run logs**
59. Auto-cleanup: keep full logs for bugs, crashes and wins plus a sample, and only summaries for the rest.  
   **NOT BUILT**
60. Delete selected runs or everything older than a date.  
   **DONE (S24): "Delete old run logs" (older than 1, 7 or 30 days), "Delete all bug reports", "Clear simulator history"; no picking single runs**
61. Back up and restore all simulator data.  
   **PARTLY (S24): "Back up everything (one file)" shares one zip; there is no restore**
62. Run only while charging.  
   **DONE (after S23): "Only while charging" switch on the home screen**
63. Pause automatically when the phone gets hot or the battery is low.  
   **DONE (battery under 20 percent, phone hot)**
64. Control the running notification: pause, resume, and stop from the notification.  
   **PARTLY: Stop only**
65. Show runs per hour and speed for each device.  
   **DONE (after S23): the home screen says runs per hour on this device, from its latest 30 runs**
66. Batch finished.  
   **DONE (after S23, not seen on a phone): with Notifications set to "bugs, wins, records, batch done"**
67. First win ever, and every win after.  
   **DONE (after S23, not seen on a phone): same setting; every win notifies**
68. New deepest floor record.  
   **DONE (after S23, not seen on a phone): same setting**
69. Daily summary of how the bots did.  
   **DONE (S24, not seen on a phone): the first run that ends on a new day reports the day before**
70. Your choice of which notifications are on.  
   **DONE (S24): a switch for each kind: a new bug, a bot wins, a new deepest floor, the batch is finished, yesterday's summary**
71. Start a run straight on any floor or boss.  
   **DONE (Start from checkpoints)**
72. Boss test runs.  
   **DONE**
73. Seed determinism check.  
   **DONE**
74. Save and reload check.  
   **DONE**
75. Set dungeon rules and challenges for bot runs.  
   **PARTLY (S24): "Dungeon rules" setting with default, the owner's usual (enemy spawns 200%), spawns 300%, and the owner's hard set; no free sliders, no challenges**
76. Build a test scenario: place enemies, items and traps, then let the bot play it.  
   **NOT BUILT**
77. Give the bot specific items at the start, for testing an item.  
   **DONE (S24): "Start with" setting: item names typed in, put into the pack identified at the start of every run**
78. Search the settings.  
   **DONE (S24): Find button on the Bot settings page moves the list to the first setting that matches a word**
79. Explanation for every setting when you tap it.  
   **DONE (S24): tap a setting's name for what it does and its choices**
80. Reset everything to defaults.  
   **DONE (after S23): "Reset every setting to default" on the home screen (asks first; runs and reports are kept)**
81. Mark settings that have never been tested in any run.  
   **DONE (S24): "(never run)" after a setting no logged run on this device has used**
82. View and edit the Play like Chris profile, with the evidence behind each value.  
   **PARTLY: the profile is shown in Bot settings, not editable, evidence is in a PDF only**
