package com.example.myapplication;

import android.content.Context;

/**
 * The category an author picks when sharing a scanned article. Surface tags are real-world posts
 * (Entertainment and Sports sit under "News around me"). Beneath tags are fiction, folklore and
 * myth, written in-world; the app tells people about this once, at signup, not on each post.
 */
final class ArticleTag {
    final String key;
    final int labelRes;
    /** True for "News around me" and its sub-categories. */
    final boolean news;
    /** True for the fictional realm. */
    final boolean beneath;

    private ArticleTag(String key, int labelRes, boolean news, boolean beneath) {
        this.key = key;
        this.labelRes = labelRes;
        this.news = news;
        this.beneath = beneath;
    }

    static final ArticleTag NEWS = new ArticleTag("around_me", R.string.tag_around_me, true, false);
    static final ArticleTag ENTERTAINMENT = new ArticleTag("entertainment", R.string.tag_entertainment, true, false);
    static final ArticleTag SPORTS = new ArticleTag("sports", R.string.tag_sports, true, false);
    static final ArticleTag DAILY_LIFE = new ArticleTag("trivia", R.string.tag_trivia, false, false);
    static final ArticleTag GOSSIP = new ArticleTag("gossip", R.string.tag_gossip, false, false);
    static final ArticleTag HOT_TAKE = new ArticleTag("hot_takes", R.string.tag_hot_takes, false, false);

    static final ArticleTag STRANGE = new ArticleTag("strange_tales", R.string.tag_strange_tales, false, true);
    static final ArticleTag FOLKLORE = new ArticleTag("folklore", R.string.tag_folklore, false, true);
    static final ArticleTag MYTH = new ArticleTag("myth", R.string.tag_myth, false, true);
    static final ArticleTag URBAN_LEGEND = new ArticleTag("urban_legend", R.string.tag_urban_legend, false, true);
    static final ArticleTag SCP_FILE = new ArticleTag("scp_file", R.string.tag_scp_file, false, true);
    static final ArticleTag ROMANCE = new ArticleTag("romance", R.string.tag_romance, false, true);

    private static final ArticleTag[] SURFACE = {NEWS, DAILY_LIFE, GOSSIP, HOT_TAKE};
    private static final ArticleTag[] BENEATH = {STRANGE, FOLKLORE, MYTH, URBAN_LEGEND, SCP_FILE, ROMANCE};
    /** What kind of news: general, or one of its sub-categories. */
    static final ArticleTag[] NEWS_KINDS = {NEWS, ENTERTAINMENT, SPORTS};
    private static final ArticleTag[] ALL = {NEWS, ENTERTAINMENT, SPORTS, DAILY_LIFE, GOSSIP, HOT_TAKE,
            STRANGE, FOLKLORE, MYTH, URBAN_LEGEND, SCP_FILE, ROMANCE};

    /** The tags offered first in a realm. Choosing News on the Surface then offers {@link #NEWS_KINDS}. */
    static ArticleTag[] top(boolean beneath) {
        return beneath ? BENEATH : SURFACE;
    }

    /** The tag for a stored key, or null for articles shared before tags existed. */
    static ArticleTag find(String key) {
        for (ArticleTag tag : ALL) {
            if (tag.key.equals(key)) return tag;
        }
        return null;
    }

    /** Readers can rate how believable every tag is except daily-life notes. */
    boolean canRateCredibility() {
        return this != DAILY_LIFE;
    }

    /** "News around me · Sports", or the tag's own name. Beneath posts carry no fiction label by design. */
    String display(Context context) {
        if (news && this != NEWS) {
            return context.getString(NEWS.labelRes) + " · " + context.getString(labelRes);
        }
        return context.getString(labelRes);
    }
}
