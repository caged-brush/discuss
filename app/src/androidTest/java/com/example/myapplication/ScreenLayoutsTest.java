package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.webkit.WebView;
import android.widget.FrameLayout;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ScreenLayoutsTest {
    @Test
    public void everyScreenInflatesAtCompactWidthInBothThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context base = InstrumentationRegistry.getInstrumentation().getTargetContext();
            int[] layouts = {
                    R.layout.welcome_page, R.layout.activity_login, R.layout.activity_sign_in,
                    R.layout.activity_article_browse, R.layout.activity_article_view, R.layout.activity_group_list,
                    R.layout.activity_create_group_chat, R.layout.activity_group_chat, R.layout.activity_contact,
                    R.layout.activity_profile, R.layout.activity_shared_articles, R.layout.activity_cloud_groups,
                    R.layout.activity_cloud_chat, R.layout.activity_scan_article, R.layout.activity_scanned_article
            };
            for (int nightMode : new int[]{android.content.res.Configuration.UI_MODE_NIGHT_NO,
                    android.content.res.Configuration.UI_MODE_NIGHT_YES}) {
                android.content.res.Configuration configuration =
                        new android.content.res.Configuration(base.getResources().getConfiguration());
                configuration.uiMode = (configuration.uiMode & ~android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                        | nightMode;
                Context theme = new ContextThemeWrapper(base.createConfigurationContext(configuration),
                        R.style.Theme_MyApplication);
                LayoutInflater inflater = LayoutInflater.from(theme);
                int width = (int) (320 * theme.getResources().getDisplayMetrics().density);
                int height = (int) (640 * theme.getResources().getDisplayMetrics().density);
                for (int layout : layouts) {
                    View shell = inflater.inflate(R.layout.activity_shell, null);
                    FrameLayout content = shell.findViewById(R.id.screenContent);
                    View screen = inflater.inflate(layout, content, false);
                    content.addView(screen);
                    shell.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                    shell.layout(0, 0, width, height);
                    assertEquals(width, screen.getWidth());
                    assertTrue(screen.getHeight() > 0);
                    WebView article = screen.findViewById(R.id.articleBody);
                    if (article != null) {
                        ((android.view.ViewGroup) article.getParent()).removeView(article);
                        article.destroy();
                    }
                }
            }
        });
    }
}
