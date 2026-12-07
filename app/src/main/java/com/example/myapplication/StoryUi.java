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
            if (!Story.howToSeen(context, uid)) howTo(context, uid, done);
            else if (done != null) done.run();
            return;
        }
        boolean last = page == Story.PROLOGUE.length - 1;
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        android.widget.ImageView art = new android.widget.ImageView(context);
        art.setAdjustViewBounds(true);
        art.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        art.setImageResource(Story.PROLOGUE_ART[Math.min(page, Story.PROLOGUE_ART.length - 1)]);
        box.addView(art, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        TextView words = text(context, Story.PROLOGUE[page], pad / 2, false);
        words.setPadding(pad, pad / 2, pad, 0);
        box.addView(words);
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.addView(box);
        new MaterialAlertDialogBuilder(context)
                .setTitle(page == 0 ? context.getString(R.string.story_title) : null)
                .setView(scroll)
                .setCancelable(false)
                .setPositiveButton(last ? R.string.story_begin : R.string.story_next,
                        (d, w) -> prologue(context, uid, page + 1, done))
                .setNegativeButton(R.string.story_skip, (d, w) -> prologue(context, uid, Story.PROLOGUE.length, done))
                .show();
    }

    /** Four steps that explain the loop; shown once after the prologue and from the Journal. */
    static void howTo(Context context, String uid, Runnable done) {
        Story.markHowToSeen(context, uid);
        Sprites.builder(context, R.drawable.sprite_gm_wizard, context.getString(R.string.howto_body))
                .setTitle(R.string.howto_title)
                .setOnDismissListener(d -> { if (done != null) done.run(); })
                .setPositiveButton(R.string.action_done, null).show();
    }

    static void journal(Context context, String uid, Place place, Runnable leave, Runnable replayDone) {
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
        expedition(context, box, uid, place, pad, leave, () -> {
            dialog.dismiss();
            journal(context, uid, place, leave, replayDone);
        }, dialog::dismiss);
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
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = pad;
            if (ending != null) {
                TextView done = new TextView(context);
                done.setText("A".equals(ending) ? R.string.ending_a : R.string.ending_b);
                done.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
                done.setPadding(0, pad, 0, 0);
                box.addView(done);
            } else if (!Story.bossDown(context, uid)) {
                boolean journeying = Expedition.journeyActive(context, uid) && !Expedition.tripActive(context, uid);
                box.addView(text(context, context.getString(R.string.boss_ready), pad, false));
                MaterialButton face = new MaterialButton(context);
                face.setText(R.string.boss_face);
                face.setEnabled(journeying);
                face.setOnClickListener(v -> {
                    dialog.dismiss();
                    fight(context, uid, () -> journal(context, uid, place, leave, replayDone), Battle.boss(), true);
                });
                box.addView(face, params);
                if (!journeying) box.addView(text(context, context.getString(R.string.boss_need_journey), 0, true));
            } else {
                MaterialButton send = new MaterialButton(context);
                send.setText(R.string.story_transmit);
                send.setOnClickListener(v -> {
                    dialog.dismiss();
                    chooseEnding(context, uid);
                });
                box.addView(send, params);
            }
        }
        MaterialButton how = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        how.setText(R.string.howto_title);
        how.setOnClickListener(v -> howTo(context, uid, null));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = pad / 2;
        box.addView(how, hp);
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

    private static String gearLine(Context context, Expedition.Clue clue) {
        Gear.Item item = Gear.forClue(clue.id);
        return item == null ? "" : "\n" + context.getString(R.string.gear_found, item.name, item.describe());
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

    static String formatTime(long ms) {
        long seconds = (ms + 999) / 1000;
        return seconds >= 60 ? (seconds / 60) + "m " + (seconds % 60) + "s" : seconds + "s";
    }

    /** Lands a finished trip and plays out what waits at the new place. Returns true if the traveller arrived. */
    static boolean arrive(Context context, String uid, Runnable refresh) {
        String reached = Expedition.arrive(context, uid);
        if (reached == null) return false;
        char event = Expedition.takeEvent(context, uid);
        if (event == 'F') fight(context, uid, refresh);
        else if (event == 'S') chooseBuff(context, uid, context.getString(R.string.shrine_title),
                context.getString(R.string.shrine_body), refresh);
        else foundClue(context, uid, refresh);
        return true;
    }

    /** Pick one of three random boons: at the start of a journey and at every shrine. */
    static void chooseBuff(Context context, String uid, String title, String intro, Runnable refresh) {
        java.util.List<Buffs.Buff> offer = Buffs.offer(new java.util.Random(), Expedition.buffs(context, uid));
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(text(context, intro, 0, false));
        androidx.appcompat.app.AlertDialog[] dialog = new androidx.appcompat.app.AlertDialog[1];
        for (Buffs.Buff buff : offer) {
            box.addView(button(context, buff.name + "\n" + buff.text, true, () -> {
                dialog[0].dismiss();
                Expedition.takeBuff(context, uid, buff);
                Sfx.play(context, R.raw.sfx_coins);
                refresh.run();
            }));
        }
        dialog[0] = new MaterialAlertDialogBuilder(context).setTitle(title).setView(box).setCancelable(false).create();
        dialog[0].show();
    }

    /** A marked place on the map: shows the trip time and lets the traveller set out for it. */
    static void visitNode(Context context, String uid, Expedition.Node node, Runnable refresh) {
        confirmTravel(context, uid, node.name, node.lat, node.lon, refresh);
    }

    /** Shows the trip time to any spot and lets the traveller set out for it. */
    static void confirmTravel(Context context, String uid, String name, double lat, double lon, Runnable refresh) {
        double[] at = Expedition.position(context, uid);
        double km = at == null ? 0 : Expedition.distanceKm(at[0], at[1], lat, lon);
        boolean onTrip = Expedition.tripActive(context, uid);
        boolean can = !onTrip && Expedition.energy(context, uid) >= Expedition.TRAVEL_COST;
        androidx.appcompat.app.AlertDialog.Builder builder = new MaterialAlertDialogBuilder(context).setTitle(name)
                .setMessage(context.getString(R.string.node_body, Math.round(km), formatTime(Expedition.tripMillis(km)), Expedition.TRAVEL_COST)
                        + (onTrip ? "\n\n" + context.getString(R.string.node_busy) : can ? "" : "\n\n" + context.getString(R.string.node_no_energy)))
                .setNegativeButton(R.string.action_cancel, null);
        if (can) builder.setPositiveButton(R.string.node_go, (d, w) -> {
            if (!Expedition.startTrip(context, uid, name, lat, lon)) return;
            Sfx.play(context, R.raw.sfx_step);
            refresh.run();
        });
        builder.show();
    }

    /** Energy, the Weight, travel, search, sharing and the clues gathered so far. */
    private static void expedition(Context context, LinearLayout box, String uid, Place place, int pad, Runnable leave,
                                   Runnable refresh, Runnable close) {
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

        boolean journey = Expedition.journeyActive(context, uid);
        if (!journey) {
            box.addView(text(context, context.getString(R.string.exp_not_journeying), pad / 2, true));
        } else {
            int hp = Expedition.hp(context, uid);
            box.addView(text(context, context.getString(R.string.exp_journey, hp, Expedition.MAX_HP,
                    Expedition.carried(context, uid).size()), pad / 2, true));
            com.google.android.material.progressindicator.LinearProgressIndicator hpBar =
                    new com.google.android.material.progressindicator.LinearProgressIndicator(context);
            hpBar.setMax(Expedition.MAX_HP);
            hpBar.setProgress(hp);
            box.addView(hpBar);
        }
        String label = place == null ? null : place.fullLabel();
        String here = Expedition.lastPlace(context, uid);
        boolean onTrip = journey && Expedition.tripActive(context, uid);
        boolean canTravel = journey && !onTrip && label != null && !label.isEmpty()
                && energy >= Expedition.TRAVEL_COST && !label.equals(here);
        String eta = "";
        if (canTravel && place != null) {
            double[] at = Expedition.position(context, uid);
            double km = at == null ? 0 : Expedition.distanceKm(at[0], at[1], place.lat, place.lon);
            eta = context.getString(R.string.exp_eta, formatTime(Expedition.tripMillis(km)), Math.round(km));
        }
        MaterialButton travel = button(context, !journey ? context.getString(R.string.exp_need_journey)
                : onTrip ? context.getString(R.string.exp_on_trip, Expedition.tripPlace(context, uid), formatTime(Expedition.tripRemaining(context, uid)))
                : label == null || label.isEmpty() ? context.getString(R.string.exp_pick_place)
                : context.getString(R.string.exp_travel, label, Expedition.TRAVEL_COST) + eta, canTravel, () -> {
                    if (place == null || !Expedition.startTrip(context, uid, label, place.lat, place.lon)) return;
                    Sfx.play(context, R.raw.sfx_step);
                    refresh.run();
                });
        if (onTrip) {
            // Keep the countdown ticking while the journal is open; the map screen resolves the arrival.
            Runnable tick = new Runnable() {
                @Override
                public void run() {
                    if (!travel.isAttachedToWindow()) return;
                    if (!Expedition.tripActive(context, uid)) {
                        refresh.run();
                        return;
                    }
                    travel.setText(context.getString(R.string.exp_on_trip, Expedition.tripPlace(context, uid),
                            formatTime(Expedition.tripRemaining(context, uid))));
                    travel.postDelayed(this, 1000);
                }
            };
            travel.postDelayed(tick, 1000);
        }
        box.addView(travel);
        if (here != null && journey) box.addView(text(context, context.getString(R.string.exp_here, here), 0, true));
        if (journey) {
            java.util.List<String> names = new java.util.ArrayList<>();
            for (String id : new java.util.TreeSet<>(Expedition.buffs(context, uid))) {
                Buffs.Buff buff = Buffs.find(id);
                if (buff != null) names.add(buff.name);
            }
            box.addView(text(context, context.getString(R.string.buffs_line, names.isEmpty() ? "\u2014" : android.text.TextUtils.join(", ", names)), 0, true));
        }
        if (journey) {
            box.addView(button(context, context.getString(R.string.exp_return), true, () -> {
                close.run();
                leave.run();
            }));
        }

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

        Battle.Stats stats = Buffs.apply(Gear.stats(owned), Expedition.buffs(context, uid));
        box.addView(text(context, context.getString(R.string.gear_title, stats.atk, stats.def, stats.crit, stats.dodge, stats.lifesteal), pad / 2, true));
        for (Gear.Slot slot : Gear.Slot.values()) {
            Gear.Item worn = Gear.wornIn(owned, slot);
            box.addView(worn == null
                    ? text(context, slot.name().charAt(0) + slot.name().substring(1).toLowerCase() + ": \u2014", pad / 8, false)
                    : Sprites.row(context, Sprites.forGear(worn), worn.name + "\n" + worn.describe(), pad / 8));
        }
        for (Gear.Item spare : Gear.bag(owned)) {
            box.addView(Sprites.row(context, Sprites.forGear(spare), context.getString(R.string.bag_spare, spare.name, spare.describe()), pad / 8));
        }
        int potions = Expedition.potions(context, uid);
        box.addView(Sprites.row(context, R.drawable.sprite_potion, context.getString(R.string.potions_line, potions, Expedition.POTION_HEAL), pad / 4));
        if (journey && potions > 0 && Expedition.hp(context, uid) < Expedition.MAX_HP) {
            box.addView(button(context, context.getString(R.string.potion_drink, Expedition.POTION_HEAL), true, () -> {
                Expedition.drinkPotion(context, uid);
                Sfx.play(context, R.raw.sfx_potion);
                refresh.run();
            }));
        }
        for (String id : new java.util.TreeSet<>(owned)) {
            Expedition.Clue clue = Expedition.find(id);
            if (clue == null) continue;
            box.addView(text(context, "[" + clue.tier.letter + "] " + clue.title + "\n" + clue.text, pad / 2, false));
        }
    }

    private static void foundClue(Context context, String uid, Runnable refresh) {
        java.util.Random random = new java.util.Random();
        Expedition.Tier tier = Expedition.roll(Expedition.weight(context, uid), random);
        java.util.List<Expedition.Clue> pool = new java.util.ArrayList<>();
        for (Expedition.Clue clue : Expedition.CLUES) if (clue.tier == tier) pool.add(clue);
        Expedition.Clue clue = pool.get(random.nextInt(pool.size()));
        Sfx.play(context, R.raw.sfx_page);
        Expedition.Found found = Expedition.take(context, uid, clue);
        Expedition.setHp(context, uid, Expedition.hp(context, uid) + 10);
        Gear.Item dropped = found.duplicate ? null : Gear.forClue(clue.id);
        picture(context, R.drawable.story_treasure,
                        found.duplicate ? context.getString(R.string.exp_have_it)
                        : clue.text + "\n\n" + gained(context, found) + gearLine(context, clue) + "\n" + context.getString(R.string.exp_carried_note))
                .setTitle(context.getString(R.string.exp_found, clue.tier.letter, clue.title))
                .setOnDismissListener(d -> refresh.run())
                .setPositiveButton(R.string.action_done, null)
                .show();
    }

    /** A dialog with a wide picture above the text, used for story art. */
    static androidx.appcompat.app.AlertDialog.Builder picture(Context context, int art, CharSequence message) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        android.widget.ImageView image = new android.widget.ImageView(context);
        image.setAdjustViewBounds(true);
        image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        image.setImageResource(art);
        box.addView(image, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        TextView words = text(context, message.toString(), pad / 2, false);
        words.setPadding(pad, pad / 2, pad, 0);
        box.addView(words);
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.addView(box);
        return new MaterialAlertDialogBuilder(context).setView(scroll);
    }

    private static void fight(Context context, String uid, Runnable refresh) {
        fight(context, uid, refresh, Battle.monster(Expedition.weight(context, uid), new java.util.Random()), false);
    }

    /** An auto-resolved fight, Magic Tower style: see the odds first, then fight, drink, or slip away. */
    static void fight(Context context, String uid, Runnable refresh, Battle.Monster foe, boolean boss) {
        java.util.Random random = new java.util.Random();
        Battle.Stats you = Buffs.apply(Gear.stats(Expedition.owned(context, uid)), Expedition.buffs(context, uid));
        int hp = Expedition.hp(context, uid);
        int potions = Expedition.potions(context, uid);
        Battle.Forecast forecast = Battle.forecast(you, hp, foe, random, potions);
        String body = context.getString(R.string.fight_foe_stats, foe.hp, foe.atk, foe.def, foe.loaded)
                + "\n" + context.getString(R.string.fight_you_stats, hp, you.atk, you.def, you.crit, you.dodge, you.lifesteal)
                + "\n" + context.getString(R.string.fight_potions, potions)
                + "\n\n" + context.getString(R.string.fight_forecast, forecast.winPercent, forecast.averageLoss);
        androidx.appcompat.app.AlertDialog.Builder builder = Sprites.builder(context, Sprites.forMonster(foe.name), body)
                .setTitle(context.getString(R.string.fight_blocks, foe.name))
                .setCancelable(false)
                .setPositiveButton(R.string.fight_go, (d, w) -> resolve(context, uid, refresh, foe, boss, you, hp, potions, random))
                .setNegativeButton(R.string.fight_slip, (d, w) -> refresh.run());
        if (potions > 0 && hp < Expedition.MAX_HP) {
            builder.setNeutralButton(context.getString(R.string.fight_drink, potions), (d, w) -> {
                Expedition.drinkPotion(context, uid);
                Sfx.play(context, R.raw.sfx_potion);
                fight(context, uid, refresh, foe, boss);
            });
        }
        builder.show();
    }

    private static void resolve(Context context, String uid, Runnable refresh, Battle.Monster foe, boolean boss,
                                Battle.Stats you, int hp, int potions, java.util.Random random) {
        Battle.Result result = Battle.fight(you, hp, foe, random, potions);
        Sfx.play(context, result.won ? R.raw.sfx_crit : R.raw.sfx_lose);
        Expedition.setHp(context, uid, result.hpLeft);
        Expedition.spendPotions(context, uid, result.potionsUsed);
        boolean drop = result.won && !boss && random.nextInt(100) < 35;
        if (drop) Expedition.addPotions(context, uid, 1);
        String text = android.text.TextUtils.join("\n", result.log);
        if (drop) text += "\n\n" + context.getString(R.string.fight_potion_drop);
        Sprites.builder(context, result.won ? R.drawable.sprite_hero : Sprites.forMonster(foe.name), text)
                .setTitle(result.won ? R.string.fight_won : R.string.fight_fallen_title)
                .setCancelable(false)
                .setPositiveButton(R.string.fight_continue, (d2, w2) -> {
                    if (result.won && boss) {
                        Story.setBossDown(context, uid);
                        Sprites.builder(context, R.drawable.sprite_hero, context.getString(R.string.boss_won))
                                .setTitle(R.string.boss_won_title)
                                .setOnDismissListener(x -> refresh.run())
                                .setPositiveButton(R.string.action_done, null).show();
                    } else if (result.won) {
                        foundClue(context, uid, refresh);
                    } else {
                        int[] lost = Expedition.fall(context, uid);
                        Sprites.builder(context, Sprites.forMonster(foe.name), context.getString(R.string.fight_fallen, lost[0], lost[1]))
                                .setTitle(R.string.fight_fallen_title)
                                .setOnDismissListener(x -> refresh.run())
                                .setPositiveButton(R.string.action_done, null)
                                .show();
                    }
                })
                .show();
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
