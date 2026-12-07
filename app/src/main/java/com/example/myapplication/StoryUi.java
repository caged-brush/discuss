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

    static void journal(Context context, String uid, Place place, Runnable replayDone) {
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
        expedition(context, box, uid, place, pad, () -> {
            dialog.dismiss();
            journal(context, uid, place, replayDone);
        });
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

    private static String gained(Context context, Expedition.Found found) {
        return found.gained < found.base
                ? context.getString(R.string.exp_gained, found.gained, found.base)
                : context.getString(R.string.exp_gained_plain, found.gained);
    }

    private static TextView text(Context context, String value, int top, boolean kicker) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextAppearance(kicker ? R.style.TextAppearance_Discuss_Kicker : R.style.TextAppearance_Discuss_Supporting);
        view.setPadding(0, top, 0, 0);
        return view;
    }

    private static MaterialButton button(Context context, String label, boolean enabled, Runnable click) {
        MaterialButton button = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(label);
        button.setEnabled(enabled);
        button.setOnClickListener(v -> click.run());
        return button;
    }

    /** Energy, the Weight, travel, search, sharing and the clues gathered so far. */
    private static void expedition(Context context, LinearLayout box, String uid, Place place, int pad, Runnable refresh) {
        int energy = Expedition.energy(context, uid);
        int truth = Expedition.truth(context, uid);
        int weight = Expedition.weight(context, uid);
        box.addView(text(context, context.getString(R.string.exp_energy, energy, Expedition.MAX_ENERGY,
                energy >= Expedition.MAX_ENERGY ? context.getString(R.string.exp_full)
                        : context.getString(R.string.exp_full_in, Expedition.hoursToFull(context, uid))), pad / 2, false));
        com.google.android.material.progressindicator.LinearProgressIndicator bar =
                new com.google.android.material.progressindicator.LinearProgressIndicator(context);
        bar.setMax(Expedition.MAX_ENERGY);
        bar.setProgress(energy);
        box.addView(bar);
        box.addView(text(context, context.getString(R.string.exp_truth, Math.min(truth, Expedition.TRUTH_GOAL),
                Expedition.TRUTH_GOAL, weight), pad / 4, false));
        box.addView(text(context, context.getString(R.string.exp_weight_note), pad / 8, false));

        String label = place == null ? null : place.fullLabel();
        String here = Expedition.lastPlace(context, uid);
        boolean canTravel = label != null && !label.isEmpty() && energy >= Expedition.TRAVEL_COST && !label.equals(here);
        MaterialButton travel = button(context, label == null || label.isEmpty()
                ? context.getString(R.string.exp_pick_place)
                : context.getString(R.string.exp_travel, label, Expedition.TRAVEL_COST), canTravel, () -> {
                    if (Expedition.travel(context, uid, label)) refresh.run();
                });
        box.addView(travel);
        if (here != null) box.addView(text(context, context.getString(R.string.exp_here, here), 0, true));
        box.addView(button(context, context.getString(R.string.exp_search), Expedition.canSearch(context, uid), () -> {
            Expedition.Found found = Expedition.search(context, uid, new java.util.Random());
            if (found == null) return;
            String body = found.clue.text + "\n\n" + gained(context, found);
            new MaterialAlertDialogBuilder(context)
                    .setTitle(context.getString(R.string.exp_found, found.clue.tier.letter, found.clue.title))
                    .setMessage(body)
                    .setOnDismissListener(d -> refresh.run())
                    .setPositiveButton(R.string.action_done, null)
                    .show();
        }));

        java.util.Set<String> owned = Expedition.owned(context, uid);
        boolean canShare = !owned.isEmpty() && Expedition.canShareToday(context, uid);
        box.addView(button(context, context.getString(canShare || owned.isEmpty() ? R.string.exp_share : R.string.exp_shared_today),
                canShare, () -> shareClue(context, uid, owned, refresh)));
        box.addView(button(context, context.getString(R.string.exp_redeem), true, () ->
                IconSocial.ask(context, R.string.exp_redeem, 20, "", code -> {
                    Expedition.Clue clue = Expedition.parse(code);
                    if (clue == null) {
                        new MaterialAlertDialogBuilder(context).setMessage(R.string.exp_bad_code)
                                .setPositiveButton(R.string.action_done, null).show();
                        return;
                    }
                    Expedition.Found found = Expedition.take(context, uid, clue);
                    new MaterialAlertDialogBuilder(context)
                            .setTitle(context.getString(R.string.exp_found, clue.tier.letter, clue.title))
                            .setMessage(found.duplicate ? context.getString(R.string.exp_have_it)
                                    : clue.text + "\n\n" + gained(context, found))
                            .setOnDismissListener(d -> refresh.run())
                            .setPositiveButton(R.string.action_done, null)
                            .show();
                })));

        for (String id : new java.util.TreeSet<>(owned)) {
            Expedition.Clue clue = Expedition.find(id);
            if (clue == null) continue;
            box.addView(text(context, "[" + clue.tier.letter + "] " + clue.title + "\n" + clue.text, pad / 2, false));
        }
    }

    private static void shareClue(Context context, String uid, java.util.Set<String> owned, Runnable refresh) {
        java.util.List<Expedition.Clue> list = new java.util.ArrayList<>();
        for (String id : new java.util.TreeSet<>(owned)) {
            Expedition.Clue clue = Expedition.find(id);
            if (clue != null) list.add(clue);
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = "[" + list.get(i).tier.letter + "] " + list.get(i).title;
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.exp_share_title)
                .setItems(names, (d, which) -> {
                    Expedition.Clue clue = list.get(which);
                    android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(android.content.Intent.EXTRA_TEXT, context.getString(R.string.exp_share_text,
                            clue.tier.letter, clue.title, clue.text, Expedition.code(clue)));
                    android.content.Intent chooser = android.content.Intent.createChooser(send, null);
                    if (!(context instanceof android.app.Activity)) chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(chooser);
                    Expedition.markShared(context, uid);
                    refresh.run();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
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
