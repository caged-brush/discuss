package com.example.myapplication;

import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Word Weave: tap words in the article, spread apart, to build one sentence; the GM scores how interesting it is. */
final class WeaveUi {
    private WeaveUi() {}

    static void start(SignedInActivity activity, String url, String headline, String summary) {
        String uid = activity.currentUid;
        String id = Puzzles.idFor(url);
        if (!Puzzles.available(activity, uid, id + "w")) {
            activity.showMessage(activity.getString(Puzzles.settled(activity, uid, id + "w") ? R.string.puzzle_settled : R.string.puzzle_cap));
            return;
        }
        List<String> cached = Puzzles.weavePassage(activity, uid, id);
        if (cached != null) {
            show(activity, uid, id, headline, cached);
            return;
        }
        androidx.appcompat.app.AlertDialog waiting = new MaterialAlertDialogBuilder(activity)
                .setMessage(R.string.puzzle_reading).setCancelable(false).show();
        PuzzleUi.IO.execute(() -> {
            String article = GameMaster.articleText(ArticleText.fetch(url));
            List<String> words = Weave.passage(article, headline, summary);
            activity.runOnUiThread(() -> {
                waiting.dismiss();
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (words.size() < 20) {
                    activity.showMessage(activity.getString(R.string.puzzle_none));
                    return;
                }
                Puzzles.cacheWeavePassage(activity, uid, id, words);
                show(activity, uid, id, headline, words);
            });
        });
    }

    private static void show(SignedInActivity activity, String uid, String id, String headline, List<String> words) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        box.addView(PuzzleUi.label(activity, activity.getString(R.string.weave_kicker), true, 0));
        box.addView(PuzzleUi.label(activity, activity.getString(R.string.weave_rules, Weave.PICKS, Weave.MIN_GAP - 1), false, pad / 2));
        TextView mine = PuzzleUi.label(activity, "", false, pad / 2);
        mine.setTextSize(20);
        mine.setTypeface(mine.getTypeface(), android.graphics.Typeface.BOLD_ITALIC);
        box.addView(mine);

        List<Integer> order = new ArrayList<>();
        TextView passage = new TextView(activity);
        passage.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        passage.setTextSize(17);
        passage.setLineSpacing(0, 1.35f);
        passage.setPadding(0, pad / 2, 0, 0);
        passage.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        passage.setHighlightColor(0);
        box.addView(passage);
        TextView note = PuzzleUi.label(activity, "", false, pad / 2);
        box.addView(note);
        MaterialButton submit = PuzzleUi.button(activity, activity.getString(R.string.weave_submit));

        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            android.text.SpannableStringBuilder text = new android.text.SpannableStringBuilder();
            for (int i = 0; i < words.size(); i++) {
                int index = i;
                int from = text.length();
                text.append(words.get(i));
                int to = text.length();
                text.setSpan(new android.text.style.ClickableSpan() {
                    @Override
                    public void onClick(android.view.View view) {
                        int at = order.indexOf(index);
                        if (at >= 0) {
                            order.remove(at);
                            note.setText("");
                        } else if (order.size() >= Weave.PICKS) {
                            note.setText(activity.getString(R.string.weave_full, Weave.PICKS));
                        } else if (!Weave.farEnough(order, index)) {
                            note.setText(activity.getString(R.string.weave_close, Weave.MIN_GAP - 1));
                        } else {
                            order.add(index);
                            Sfx.play(activity, R.raw.sfx_click);
                            note.setText("");
                        }
                        redraw[0].run();
                    }

                    @Override
                    public void updateDrawState(android.text.TextPaint paint) {
                        paint.setUnderlineText(false);
                        if (order.contains(index)) {
                            paint.bgColor = 0xFFF2C46D;
                            paint.setColor(0xFF3B1F0B);
                            paint.setFakeBoldText(true);
                        }
                    }
                }, from, to, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.append(' ');
            }
            passage.setText(text);
            mine.setText(order.isEmpty() ? activity.getString(R.string.weave_empty)
                    : "“" + Weave.sentence(words, order) + "”");
            submit.setEnabled(order.size() == Weave.PICKS);
        };
        redraw[0].run();

        submit.setOnClickListener(view -> {
            dialog.dismiss();
            judge(activity, uid, id, headline, Weave.sentence(words, order));
        });
        box.addView(submit);
        MaterialButton clear = PuzzleUi.button(activity, activity.getString(R.string.weave_clear));
        clear.setOnClickListener(view -> {
            order.clear();
            note.setText("");
            redraw[0].run();
        });
        box.addView(clear);
        MaterialButton later = PuzzleUi.button(activity, activity.getString(R.string.puzzle_later));
        later.setOnClickListener(view -> dialog.dismiss());
        box.addView(later);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(box);
        dialog.setContentView(scroll);
        dialog.show();
    }

    /** Sends the sentence to the GM (or scores it offline), then pays the reward. One judged sentence per story. */
    private static void judge(SignedInActivity activity, String uid, String id, String headline, String sentence) {
        androidx.appcompat.app.AlertDialog waiting = new MaterialAlertDialogBuilder(activity)
                .setMessage(R.string.weave_judging).setCancelable(false).show();
        Weave.Judgement[] verdict = new Weave.Judgement[1];
        Runnable finish = () -> activity.runOnUiThread(() -> {
            waiting.dismiss();
            Weave.Judgement result = verdict[0];
            Sfx.play(activity, R.raw.sfx_coins);
            Puzzles.Reward reward = Puzzles.solveWeave(activity, uid, id, result.score, new Random());
            StringBuilder message = new StringBuilder("“").append(sentence).append("”\n\n")
                    .append(activity.getString(R.string.weave_score, result.score));
            if (!result.comment.isEmpty()) message.append("\n").append(result.comment);
            message.append("\n\n");
            if (reward.clue != null) {
                Expedition.Clue clue = reward.clue.clue;
                message.append(activity.getString(R.string.puzzle_reward_clue, clue.tier.letter, clue.title)).append('\n').append(clue.text);
                Gear.Item item = Gear.forClue(clue.id);
                if (item != null) message.append("\n\n").append(activity.getString(R.string.gear_found, item.name, item.describe()));
            } else {
                message.append(activity.getString(R.string.puzzle_reward_energy, reward.energy));
                if (reward.potion) message.append("\n").append(activity.getString(R.string.puzzle_reward_potion));
            }
            if (activity.isFinishing() || activity.isDestroyed()) return;
            Sprites.builder(activity, R.drawable.sprite_gm_wizard, message).setTitle(R.string.weave_result)
                    .setPositiveButton(R.string.action_done, null).show();
        });
        DeepSeekClient ai = DeepSeekClient.fromBuildConfig();
        if (!ai.isConfigured() || !Puzzles.mayCallAi(activity, uid)) {
            verdict[0] = Weave.offline(sentence);
            finish.run();
            return;
        }
        List<AiMessage> messages = new ArrayList<>();
        messages.add(AiMessage.system(PuzzleUi.asset(activity, "gm_weave.md")));
        messages.add(AiMessage.user(Weave.request(headline, sentence)));
        ai.chat(messages, new AiClient.Callback() {
            @Override
            public void onReply(String text) {
                Weave.Judgement parsed = Weave.parse(text);
                verdict[0] = parsed != null ? parsed : Weave.offline(sentence);
                finish.run();
            }

            @Override
            public void onError(AiException error) {
                verdict[0] = Weave.offline(sentence);
                finish.run();
            }
        });
    }
}
