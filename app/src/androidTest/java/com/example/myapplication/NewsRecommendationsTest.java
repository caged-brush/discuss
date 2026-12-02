package com.example.myapplication;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.kwabenaberko.newsapilib.models.Article;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class NewsRecommendationsTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final String uid = UUID.randomUUID().toString();
    private final NewsRecommendations recommendations = new NewsRecommendations(context, uid);

    @After
    public void cleanUp() {
        context.deleteSharedPreferences("news_preferences_" + uid);
    }

    @Test
    public void explicitInterestsReadingAndFeedbackChangeOrdering() {
        Article sports = article("sports", "Hockey tournament");
        Article software = article("software", "Digital software cybersecurity");
        Article basketball = article("basketball", "Basketball athletes compete");
        List<Article> feed = Arrays.asList(sports, software, basketball);

        assertEquals(feed, recommendations.rank(feed));
        recommendations.setInterests(Collections.singleton("Technology"));
        assertEquals(software, recommendations.rank(feed).get(0));

        recommendations.setInterests(Collections.emptySet());
        recommendations.opened("https://example.com/hockey", "Hockey training", null);
        assertEquals(sports, recommendations.rank(Arrays.asList(basketball, sports)).get(0));

        recommendations.feedback(sports.getUrl(), sports.getTitle(), null, -1);
        recommendations.feedback(basketball.getUrl(), basketball.getTitle(), null, 1);
        NewsRecommendations reopened = new NewsRecommendations(context, uid);
        assertEquals(Arrays.asList(basketball, software, sports), reopened.rank(feed));
        assertEquals(feed, new NewsRecommendations(context, uid + "-other").rank(feed));
    }

    private Article article(String slug, String title) {
        Article article = new Article();
        article.setTitle(title);
        article.setUrl("https://example.com/" + slug);
        return article;
    }
}
