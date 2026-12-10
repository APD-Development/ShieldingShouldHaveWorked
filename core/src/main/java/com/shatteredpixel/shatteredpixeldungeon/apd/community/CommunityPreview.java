/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */


package com.shatteredpixel.shatteredpixeldungeon.apd.community;

// Informational local preview only. No account, queue, transport, or gameplay access.
public final class CommunityPreview {
    private CommunityPreview() {}
    public static final String COMMENTS = "Every submission gets its own comment thread. Players can comment, reply, suggest improvements and ask the author questions, and the author can reply. Talk keeps going during voting. Comments aren't votes and never raise the score.";
    public static final String COMMENT_PLACEHOLDER = "Comment threads will show up here under each submission. This offline preview doesn't load any submissions or comments. Posting and replying come in a later update.";
    public enum Page {
        SUBMISSIONS("Community submissions", "Month 1: propose ideas and discuss them",
                "Month 1 is for posting your ideas and talking about them. Players can read submissions, ask authors questions and suggest improvements, and authors can join in. Big ideas are welcome. Being hard or slow to build doesn't rule one out."),
        QUALIFICATION("Qualification voting", "Month 2: vote to select the top 16",
                "In Month 2, players upvote as many submissions as they like, but never their own. The top 16 go to Month 3, plus anything tied with 16th. Talk keeps going during voting. Comments aren't votes and don't raise a score. Android and Steam share one community."),
        TOURNAMENT("Tournament brackets", "Month 3: weekly head-to-head elimination",
                "Month 3 is a 16-seed bracket over four weeks, like March Madness: 1 vs 16, 2 vs 15, 3 vs 14 and so on. Each round, the highest seed left plays the lowest, 8 to 4 to 2 to 1. Each player gets one vote per matchup each week until one idea wins. A tie goes to the higher seed. Later on, different categories may run in overlapping cycles."),
        WINNERS("Community selected content", "Follow selected ideas into development",
                "Winning ideas get built. I aim for about two months, but a winner won't be dropped if it takes longer."),
        REVIEWS("Run reviews and challenges", "Peer-review runs and attempt disputed situations",
                "Players will send in runs for other players to review and talk through the good and bad calls. A reviewer who calls a decision bad has to try the same spot themselves. How much of the run they replay isn't decided yet. Players write the reviews, not AI."),
        MODS("Mods and competitions", "Future compatible mods and character competitions",
                "Community mods you can download on your phone are planned. A monthly modded-character contest, with player voting, could pick characters to add to APD. The rules aren't set yet."),
        EVENTS("Community events", "Future shared community activities",
                "Events are planned for the shared Android and Steam community. How they work and who can join isn't decided yet."),
        DEVELOPMENT("Development and testing", "Follow and test winning content in progress",
                "Later, players will be able to follow winning ideas as they're built and test them along the way. This preview has no live progress feed or testing hookup.");
        public final String title;
        public final String summary;
        public final String explanation;
        Page(String title, String summary, String explanation) {
            this.title = title;
            this.summary = summary;
            this.explanation = explanation;
        }
        public String availability() {
            String planned;
            switch (this) {
                case SUBMISSIONS: planned = "submit ideas, read player submissions and join threaded discussions"; break;
                case QUALIFICATION: planned = "vote on player submissions and see which 16 qualify"; break;
                case TOURNAMENT: planned = "follow brackets and vote in weekly elimination rounds"; break;
                case WINNERS: planned = "explore community selected additions as they enter development"; break;
                case REVIEWS: planned = "submit runs, discuss decisions and attempt reviewed situations"; break;
                case MODS: planned = "browse compatible mods and participate in character competitions"; break;
                case EVENTS: planned = "explore and participate in community events"; break;
                default: planned = "follow winning ideas and test content during development"; break;
            }
            return "Right now you can read this offline preview. Interactive features come in later updates. Nothing you do here sends a submission, vote, review or download.\n\nComing later: " + planned + ".";
        }
    }
}
