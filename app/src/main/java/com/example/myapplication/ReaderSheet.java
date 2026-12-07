package com.example.myapplication;

import android.app.Activity;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.database.DatabaseReference;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A tall reading sheet for a legend. Its top can carry a picture; below the story it can show
 * what the real news says about the same town, so both sides of a place read together.
 */
final class ReaderSheet {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    static final class Spec {
        String kicker = "";
        String title = "";
        String place;
        String text = "";
        /** For old news: how today's headlines repeat it; null for none. */
        String echo;
        /** Reading a story from the list records this place, which wakes sealed legends there. */
        String unlockPlace;
        /** Town whose real news belongs beside this story; null for none. */
        String newsCity;
        /** Load that news straight away instead of waiting for a tap. */
        boolean autoNews;
        /** Where the cover picture is stored, or null. */
        DatabaseReference image;
        /** What the "Open full story" button does; null hides the button. */
        Runnable open;
    }

    private ReaderSheet() {}

    static void show(Activity activity, Spec spec) {
        View view = LayoutInflater.from(activity).inflate(R.layout.sheet_reader, null);
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        float density = activity.getResources().getDisplayMetrics().density;
        int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.92f);
        dialog.setContentView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height));
        BottomSheetBehavior<?> behavior = dialog.getBehavior();
        behavior.setSkipCollapsed(true);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        behavior.setMaxWidth((int) (720 * density));

        ((TextView) view.findViewById(R.id.readerKicker)).setText(spec.kicker);
        ((TextView) view.findViewById(R.id.readerTitle)).setText(spec.title);
        TextView place = view.findViewById(R.id.readerPlace);
        place.setText(spec.place);
        place.setVisibility(spec.place == null || spec.place.isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) view.findViewById(R.id.readerBody)).setText(spec.text);
        if (spec.echo != null && !spec.echo.isEmpty()) {
            view.findViewById(R.id.readerEchoHeading).setVisibility(View.VISIBLE);
            TextView echo = view.findViewById(R.id.readerEcho);
            echo.setText(spec.echo);
            echo.setVisibility(View.VISIBLE);
        }
        view.findViewById(R.id.readerClose).setOnClickListener(v -> dialog.dismiss());
        MaterialButton open = view.findViewById(R.id.readerOpen);
        if (spec.open != null) {
            open.setVisibility(View.VISIBLE);
            open.setOnClickListener(v -> {
                dialog.dismiss();
                spec.open.run();
            });
        }

        if (spec.image != null) {
            spec.image.get().addOnCompleteListener(task -> {
                if (!dialog.isShowing() || !task.isSuccessful() || task.getResult() == null) return;
                Bitmap bitmap = Covers.decode(task.getResult().getValue(String.class));
                if (bitmap == null) return;
                ImageView image = view.findViewById(R.id.readerImage);
                image.setImageBitmap(bitmap);
                image.setVisibility(View.VISIBLE);
            });
        }

        if (spec.newsCity != null && !spec.newsCity.isEmpty()) {
            MaterialButton cross = view.findViewById(R.id.readerCross);
            if (spec.autoNews) {
                loadNews(activity, dialog, view, spec);
            } else {
                cross.setText(activity.getString(R.string.reader_cross, spec.newsCity));
                cross.setVisibility(View.VISIBLE);
                cross.setOnClickListener(v -> {
                    cross.setVisibility(View.GONE);
                    loadNews(activity, dialog, view, spec);
                });
            }
        }
        dialog.show();
    }

    private static void loadNews(Activity activity, BottomSheetDialog dialog, View view, Spec spec) {
        String city = spec.newsCity;
        view.findViewById(R.id.readerSeam).setVisibility(View.VISIBLE);
        TextView heading = view.findViewById(R.id.readerNewsHeading);
        heading.setText(activity.getString(R.string.reader_real_heading, city));
        heading.setVisibility(View.VISIBLE);
        View progress = view.findViewById(R.id.readerProgress);
        progress.setVisibility(View.VISIBLE);
        IO.execute(() -> {
            List<NewsItem> found = new ArrayList<>();
            try {
                Set<String> urls = new HashSet<>();
                for (NewsItem item : NewsHub.shared().search("\"" + city + "\"", 20)) {
                    if (ArticleView.isArticleUrl(item.url) && urls.add(item.url)) found.add(item);
                    if (found.size() == 6) break;
                }
            } catch (IOException e) {
                found.clear();
            }
            activity.runOnUiThread(() -> {
                if (!dialog.isShowing()) return;
                progress.setVisibility(View.GONE);
                LinearLayout list = view.findViewById(R.id.readerNewsList);
                if (found.isEmpty()) {
                    heading.setText(activity.getString(R.string.reader_none, city));
                    return;
                }
                for (NewsItem item : found) {
                    View row = LayoutInflater.from(activity).inflate(R.layout.item_reader_news, list, false);
                    ((TextView) row.findViewById(R.id.readerNewsSource)).setText(item.source == null ? "" : item.source);
                    ((TextView) row.findViewById(R.id.readerNewsTitle)).setText(item.title);
                    row.setOnClickListener(v -> activity.startActivity(ArticleView.intent(
                            activity, item.title, item.url, item.author, item.description)
                            .putExtra(ArticleView.EXTRA_UNLOCK, spec.unlockPlace)));
                    list.addView(row);
                }
            });
        });
    }
}
