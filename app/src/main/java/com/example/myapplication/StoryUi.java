package com.example.myapplication;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** The prologue pages, the journal of fragments, and the two endings. */
final class StoryUi {
    private StoryUi() {}

    /** Records a fragment and tells the reader the first time it is found. */
    static void collect(SignedInActivity activity, Story.Fragment fragment) {
        if (activity.currentUid == null) return;
        if (Story.collect(activity, activity.currentUid, fragment)) {
            activity.showMessage(activity.getString(R.string.story_fragment, fragment.word,
                    Story.found(activity, activity.currentUid).size(), Story.Fragment.values().length));
        }
    }

    /** Shows the prologue one page at a time. */
    static void prologue(Context context, String uid, int page, Runnable done) {
        if (page >= Story.PROLOGUE.length) {
            Story.markPrologueSeen(context, uid);
            if (done != null) done.run();
            return;
        }
        boolean last = page == Story.PROLOGUE.length - 1;
        new MaterialAlertDialogBuilder(context)
                .setTitle(page == 0 ? context.getString(R.string.story_title) : null)
                .setMessage(Story.PROLOGUE[page])
                .setCancelable(false)
                .setPositiveButton(last ? R.string.story_begin : R.string.story_next,
                        (d, w) -> prologue(context, uid, page + 1, done))
                .setNegativeButton(R.string.story_skip, (d, w) -> prologue(context, uid, Story.PROLOGUE.length, done))
                .show();
    }

    static void journal(Context context, String uid, Runnable replayDone) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        TextView head = new TextView(context);
        head.setText(R.string.story_journal);
        head.setTextAppearance(R.style.TextAppearance_Discuss_Heading);
        box.addView(head);
        java.util.Set<String> found = Story.found(context, uid);
        TextView count = new TextView(context);
        count.setText(context.getString(R.string.story_count, found.size(), Story.Fragment.values().length));
        count.setTextAppearance(R.style.TextAppearance_Discuss_Kicker);
        box.addView(count);
        for (Story.Fragment fragment : Story.Fragment.values()) {
            TextView line = new TextView(context);
            line.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
            line.setTextSize(15);
            line.setPadding(0, pad / 2, 0, 0);
            if (found.contains(fragment.name())) {
                line.setText(fragment.word + "\n" + fragment.text);
            } else {
                line.setText("🔒 ? ? ?\n" + fragment.how);
            }
            box.addView(line);
        }
        if (Story.complete(context, uid)) {
            String ending = Story.ending(context, uid);
            if (ending == null) {
                MaterialButton send = new MaterialButton(context);
                send.setText(R.string.story_transmit);
                send.setOnClickListener(v -> {
                    dialog.dismiss();
                    chooseEnding(context, uid);
                });
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                params.topMargin = pad;
                box.addView(send, params);
            } else {
                TextView done = new TextView(context);
                done.setText("A".equals(ending) ? R.string.ending_a : R.string.ending_b);
                done.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
                done.setPadding(0, pad, 0, 0);
                box.addView(done);
            }
        }
        MaterialButton replay = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        replay.setText(R.string.story_replay);
        replay.setOnClickListener(v -> {
            dialog.dismiss();
            prologue(context, uid, 0, replayDone);
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = pad / 2;
        box.addView(replay, rp);
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.addView(box);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private static void chooseEnding(Context context, String uid) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.story_choose_title)
                .setMessage(R.string.story_choose_body)
                .setPositiveButton(R.string.story_choice_a, (d, w) -> finish(context, uid, "A"))
                .setNegativeButton(R.string.story_choice_b, (d, w) -> finish(context, uid, "B"))
                .show();
    }

    private static void finish(Context context, String uid, String ending) {
        Story.setEnding(context, uid, ending);
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.story_end_title)
                .setMessage("A".equals(ending) ? R.string.ending_a : R.string.ending_b)
                .setPositiveButton(R.string.action_done, null)
                .show();
    }
}
