package com.shatteredpixel.shatteredpixeldungeon.apd.query.research;

import com.shatteredpixel.shatteredpixeldungeon.apd.query.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.apd.query.Datasets;
import com.shatteredpixel.shatteredpixeldungeon.apd.query.QueryResult;

/**
 * Stable read-only opener for the comparable-progress document.
 * Population A is always earlier and B is always recent; opening never rewrites either snapshot.
 */
public final class ComparableProgressEntry {
    public static final String TITLE = "Comparable personal progress";

    private ComparableProgressEntry() {}

    public static final class Opened {
        public final QueryResult earlier, recent;
        public final ComparableProgress.Result result;
        public final String problem;

        private Opened(QueryResult earlier, QueryResult recent,
                       ComparableProgress.Result result, String problem) {
            this.earlier = earlier;
            this.recent = recent;
            this.result = result;
            this.problem = problem;
        }

        public ResearchDocument document() {
            if (!problem.isEmpty()) {
                ResearchDocument document = new ResearchDocument(TITLE);
                document.notes.add(problem);
                return document;
            }
            return ResearchDocument.progress(earlier, recent, result);
        }
    }

    public static Opened open(Catalog catalog, ResearchPins pins, String currentRules,
                              boolean allowInternal, String measure) {
        if (catalog == null) return failed("Recorded history isn't available.");
        if (pins == null || pins.a == null || pins.b == null)
            return failed("Save both groups first: A is the earlier runs, B the recent ones.");
        if (!Datasets.RUNS.equals(pins.a.dataset) || !Datasets.RUNS.equals(pins.b.dataset))
            return failed("Both saved groups have to use the Runs table. No condition from another table was skipped.");
        if (measure == null || measure.isEmpty())
            return failed("Choose a recorded numeric metric or win rate.");
        if ((pins.a.showInternal || pins.b.showInternal) && !allowInternal)
            return failed("A saved group uses hidden information. Turn that on in table Options first. Runs still going stay hidden.");

        QueryResult earlier = ResearchData.select(catalog, pins.a, currentRules);
        QueryResult recent = ResearchData.select(catalog, pins.b, currentRules);
        if (earlier == null || recent == null)
            return failed("A saved table, condition or rule set isn't available in this version. Nothing was skipped and no answer was made up.");
        return new Opened(earlier, recent, ComparableProgress.compare(earlier, recent, measure), "");
    }

    private static Opened failed(String problem) {
        return new Opened(null, null, null, problem);
    }
}
