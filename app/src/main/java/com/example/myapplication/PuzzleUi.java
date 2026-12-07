package com.example.myapplication;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The Game Master's word puzzle, offered when a real story is opened: tap the right words to unseal it. */
final class PuzzleUi {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private PuzzleUi() {}

    /**
     * The player chose "Riddle challenge" on an open article. The page text is fetched and read for paragraphs, the GM turns it into a puzzle, and the
     * puzzle is shown with the article's own words tappable.
     */
    static void challenge(SignedInActivity activity, String url, String headline, String source, String summary) {
        String uid = activity.currentUid;
        if (uid == null) return;
        if (!Story.prologueSeen(activity, uid)) {
            activity.showMessage(activity.getString(R.string.puzzle_need_story));
            return;
        }
        new MaterialAlertDialogBuilder(activity).setTitle(R.string.puzzle_action)
                .setItems(new CharSequence[]{activity.getString(R.string.puzzle_mode_weave), activity.getString(R.string.puzzle_mode_riddle)},
                        (dialog, which) -> {
                            if (which == 0) WeaveUi.start(activity, url, headline, summary);
                            else riddle(activity, url, headline, source, summary);
                        })
                .setNegativeButton(R.string.action_cancel, null).show();
    }

    private static void riddle(SignedInActivity activity, String url, String headline, String source, String summary) {
        String uid = activity.currentUid;
        String id = Puzzles.idFor(url);
        if (!Puzzles.available(activity, uid, id)) {
            activity.showMessage(activity.getString(Puzzles.settled(activity, uid, id) ? R.string.puzzle_settled : R.string.puzzle_cap));
            return;
        }
        Puzzle cached = Puzzles.cached(activity, uid, id);
        if (cached != null) {
            show(activity, uid, cached);
            return;
        }
        androidx.appcompat.app.AlertDialog waiting = new MaterialAlertDialogBuilder(activity)
                .setMessage(R.string.puzzle_reading).setCancelable(false).show();
        int weight = Expedition.weight(activity, uid);
        boolean aiAllowed = Puzzles.mayCallAi(activity, uid);
        String rules = rules(activity);
        IO.execute(() -> {
            String article = GameMaster.articleText(ArticleText.fetch(url));
            new GameMaster(aiAllowed ? DeepSeekClient.fromBuildConfig() : null, rules).puzzleFor(
                    id, headline, source, summary, article, weight, puzzle -> activity.runOnUiThread(() -> {
                        waiting.dismiss();
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        if (puzzle == null) {
                            activity.showMessage(activity.getString(R.string.puzzle_none));
                            return;
                        }
                        Puzzles.cache(activity, uid, puzzle);
                        show(activity, uid, puzzle);
                    }));
        });
    }

    static String rules(Context context) {
        return asset(context, "gm_rules.md");
    }

    static String asset(Context context, String name) {
        try (java.io.InputStream in = context.getAssets().open(name)) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            return "";
        }
    }

    private static void show(SignedInActivity activity, String uid, Puzzle puzzle) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        box.addView(label(activity, activity.getString(R.string.puzzle_kicker, puzzle.tier.letter), true, 0));
        box.addView(label(activity, puzzle.question, false, pad / 2));
        int need = puzzle.answer.size();
        TextView counter = label(activity, "", true, pad / 2);
        box.addView(counter);

        Set<Integer> chosen = new HashSet<>();
        TextView passage = new TextView(activity);
        passage.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        passage.setTextSize(19);
        passage.setLineSpacing(0, 1.35f);
        passage.setPadding(0, pad / 2, 0, 0);
        passage.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        passage.setHighlightColor(0);
        box.addView(passage);
        TextView note = label(activity, "", false, pad / 2);
        box.addView(note);
        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            android.text.SpannableStringBuilder text = new android.text.SpannableStringBuilder();
            for (int i = 0; i < puzzle.words.size(); i++) {
                int index = i;
                int from = text.length();
                text.append(puzzle.words.get(i));
                int to = text.length();
                text.setSpan(new android.text.style.ClickableSpan() {
                    @Override
                    public void onClick(android.view.View view) {
                        if (!chosen.remove(index)) chosen.add(index);
                        redraw[0].run();
                    }

                    @Override
                    public void updateDrawState(android.text.TextPaint paint) {
                        paint.setUnderlineText(false);
                        if (chosen.contains(index)) {
                            paint.bgColor = 0xFFF2C46D;
                            paint.setColor(0xFF3B1F0B);
                            paint.setFakeBoldText(true);
                        }
                    }
                }, from, to, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.append(' ');
            }
            passage.setText(text);
            counter.setText(activity.getString(R.string.puzzle_picked, chosen.size(), need,
                    Puzzles.triesLeft(activity, uid, puzzle.id)));
        };
        redraw[0].run();
        Runnable update = redraw[0];

        MaterialButton unseal = button(activity, activity.getString(R.string.puzzle_unseal));
        unseal.setOnClickListener(view -> {
            Set<Integer> picks = new HashSet<>(chosen);
            if (picks.size() != need) {
                note.setText(activity.getString(R.string.puzzle_need, need));
                return;
            }
            if (puzzle.correct(picks)) {
                dialog.dismiss();
                solved(activity, uid, puzzle);
                return;
            }
            int left = Puzzles.miss(activity, uid, puzzle.id);
            chosen.clear();
            if (left <= 0) {
                dialog.dismiss();
                new MaterialAlertDialogBuilder(activity).setMessage(R.string.puzzle_sealed)
                        .setPositiveButton(R.string.action_done, null).show();
            } else {
                note.setText(activity.getString(R.string.puzzle_wrong, left));
                update.run();
            }
        });
        box.addView(unseal);
        MaterialButton hint = button(activity, activity.getString(R.string.puzzle_hint));
        hint.setOnClickListener(view -> note.setText(
                puzzle.hint.isEmpty() ? activity.getString(R.string.puzzle_no_hint) : puzzle.hint));
        box.addView(hint);
        MaterialButton later = button(activity, activity.getString(R.string.puzzle_later));
        later.setOnClickListener(view -> dialog.dismiss());
        box.addView(later);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(box);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private static void solved(SignedInActivity activity, String uid, Puzzle puzzle) {
        Puzzles.Reward reward = Puzzles.solve(activity, uid, puzzle, new Random());
        Sfx.play(activity, R.raw.sfx_coins);
        StringBuilder message = new StringBuilder(
                puzzle.reveal.isEmpty() ? activity.getString(R.string.puzzle_solved) : puzzle.reveal);
        message.append("\n\n");
        if (reward.clue != null) {
            Expedition.Clue clue = reward.clue.clue;
            message.append(activity.getString(R.string.puzzle_reward_clue, clue.tier.letter, clue.title))
                    .append('\n').append(clue.text);
            Gear.Item item = Gear.forClue(clue.id);
            if (item != null) {
                message.append("\n\n").append(activity.getString(R.string.gear_found, item.name, item.describe()));
            }
        } else {
            message.append(activity.getString(R.string.puzzle_reward_energy, reward.energy));
            if (reward.potion) message.append("\n").append(activity.getString(R.string.puzzle_reward_potion));
        }
        Sprites.builder(activity, R.drawable.sprite_gm_wizard, message).setTitle(R.string.puzzle_solved)
                .setPositiveButton(R.string.action_done, null).show();
    }

    static TextView label(Context context, String text, boolean kicker, int top) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextAppearance(kicker ? R.style.TextAppearance_Discuss_Kicker : R.style.TextAppearance_Discuss_Supporting);
        if (!kicker) view.setTextSize(17);
        view.setPadding(0, top, 0, 0);
        return view;
    }

    static MaterialButton button(Context context, String text) {
        MaterialButton button = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(text);
        button.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return button;
    }
}
