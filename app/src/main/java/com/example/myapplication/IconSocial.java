package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What readers can do around a map icon: see how many opened it, like it, continue its story, and
 * report it. Everything lives in side nodes so the icon itself stays the author's alone.
 */
final class IconSocial {
    static final int CONTINUE_LIMIT = 500;

    interface Host {
        void message(String text);

        void reload();

        default void continued() {}
    }

    private IconSocial() {}

    private static DatabaseReference ref(String node, String icon) {
        return FirebaseDatabase.getInstance().getReference(node).child(icon);
    }

    /** Icon keys this reader reported; they disappear from their map. */
    static Set<String> hidden(Context context, String uid) {
        return new HashSet<>(prefs(context, uid).getStringSet("hidden", new HashSet<>()));
    }

    private static SharedPreferences prefs(Context context, String uid) {
        return context.getApplicationContext().getSharedPreferences("icon_reports_" + uid, Context.MODE_PRIVATE);
    }

    static void attach(Context context, LinearLayout box, DataSnapshot icon, String uid, boolean own, Host host,
                       Runnable closeSheet) {
        String key = icon.getKey();
        if (key == null) return;
        float density = context.getResources().getDisplayMetrics().density;
        int pad = (int) (20 * density);

        TextView stats = supporting(context);
        stats.setPadding(0, pad / 2, 0, 0);
        stats.setVisibility(View.GONE);
        box.addView(stats);
        if (!own) ref("iconOpens", key).child(uid).setValue(true);

        // Opened count (author) and likes (everyone).
        MaterialButton like = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        like.setEnabled(!own);
        LinearLayout.LayoutParams likeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        box.addView(like, likeParams);
        final boolean[] liked = {false};
        final int[] likes = {0};
        Runnable paint = () -> like.setText(context.getString(liked[0] ? R.string.icon_liked : R.string.icon_like, likes[0]));
        paint.run();
        ref("iconLikes", key).get().addOnSuccessListener(snapshot -> {
            likes[0] = (int) snapshot.getChildrenCount();
            liked[0] = snapshot.hasChild(uid);
            paint.run();
        });
        like.setOnClickListener(v -> {
            DatabaseReference mine = ref("iconLikes", key).child(uid);
            if (liked[0]) {
                mine.removeValue();
                likes[0]--;
            } else {
                mine.setValue(true);
                likes[0]++;
            }
            liked[0] = !liked[0];
            paint.run();
        });
        if (own) {
            ref("iconOpens", key).get().addOnSuccessListener(snapshot -> {
                long opened = snapshot.getChildrenCount();
                if (opened > 0) stats.setVisibility(View.VISIBLE);
                if (opened > 0) stats.setText(context.getResources().getQuantityString(
                        R.plurals.icon_opened, (int) opened, (int) opened));
            });
        }

        // Continuations: other travellers add to the story.
        TextView head = supporting(context);
        head.setText(R.string.icon_continuations);
        head.setPadding(0, pad / 2, 0, 0);
        box.addView(head);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list);
        Runnable[] reload = new Runnable[1];
        reload[0] = () -> ref("iconContinuations", key).orderByChild("createdAt").limitToLast(30).get()
                .addOnSuccessListener(snapshot -> {
                    list.removeAllViews();
                    for (DataSnapshot part : snapshot.getChildren()) {
                        String text = part.child("text").getValue(String.class);
                        String author = part.child("author").getValue(String.class);
                        if (text == null) continue;
                        TextView line = new TextView(context);
                        line.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
                        line.setTextSize(15);
                        line.setPadding(0, pad / 4, 0, pad / 4);
                        line.setText("— " + text);
                        FirebaseDatabase.getInstance().getReference("userNames").child(author == null ? "-" : author)
                                .get().addOnSuccessListener(name -> {
                                    String who = name.getValue(String.class);
                                    if (who != null) line.setText("— " + text + "  (" + who + ")");
                                });
                        boolean removable = uid.equals(author) || own;
                        if (removable) line.setOnLongClickListener(v -> {
                            new MaterialAlertDialogBuilder(context)
                                    .setMessage(R.string.icon_continuation_remove)
                                    .setNegativeButton(R.string.action_cancel, null)
                                    .setPositiveButton(R.string.icon_delete, (d, w) -> part.getRef().removeValue(
                                            (error, r) -> reload[0].run()))
                                    .show();
                            return true;
                        });
                        list.addView(line);
                    }
                });
        reload[0].run();
        MaterialButton add = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        add.setText(R.string.icon_continue);
        add.setOnClickListener(v -> ask(context, R.string.icon_continue, CONTINUE_LIMIT, "", text -> {
            Map<String, Object> part = new HashMap<>();
            part.put("author", uid);
            part.put("text", text);
            part.put("createdAt", ServerValue.TIMESTAMP);
            ref("iconContinuations", key).push().setValue(part, (error, r) -> {
                if (error != null) host.message(error.getMessage());
                else {
                    reload[0].run();
                    host.continued();
                }
            });
        }));
        box.addView(add);

        if (!own) {
            MaterialButton report = new MaterialButton(context, null, android.R.attr.borderlessButtonStyle);
            report.setText(R.string.icon_report);
            report.setOnClickListener(v -> new MaterialAlertDialogBuilder(context)
                    .setMessage(R.string.icon_report_confirm)
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.icon_report, (d, w) -> {
                        ref("iconReports", key).child(uid).setValue(true);
                        Set<String> all = hidden(context, uid);
                        all.add(key);
                        prefs(context, uid).edit().putStringSet("hidden", all).apply();
                        closeSheet.run();
                        host.message(context.getString(R.string.icon_reported));
                        host.reload();
                    }).show());
            box.addView(report);
        }
    }

    /** A one-field text dialog that hands back the trimmed, non-empty text. */
    static void ask(Context context, int title, int limit, String initial, java.util.function.Consumer<String> done) {
        EditText input = new EditText(context);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMaxLines(6);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(limit)});
        input.setText(initial);
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(context);
        frame.setPadding(pad, pad / 2, pad, 0);
        frame.addView(input);
        new MaterialAlertDialogBuilder(context)
                .setTitle(title).setView(frame)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_done, (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (!text.isEmpty()) done.accept(text);
                }).show();
    }

    private static TextView supporting(Context context) {
        TextView view = new TextView(context);
        view.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        view.setVisibility(View.VISIBLE);
        return view;
    }
}
