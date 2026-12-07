package com.example.myapplication;

import android.content.Context;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListPopupWindow;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.List;
import java.util.function.IntConsumer;

/** Drop-down menus that open under the control that was tapped, in place of list dialogs. */
final class Dropdown {
    private Dropdown() {}

    /** A menu under {@code anchor}. The checked entry, if any, is marked with a tick. */
    static void menu(View anchor, List<String> labels, int checked, IntConsumer pick) {
        Context context = anchor.getContext();
        String[] shown = new String[labels.size()];
        for (int i = 0; i < shown.length; i++) shown[i] = (i == checked ? "\u2713  " : "") + labels.get(i);
        ListPopupWindow popup = new ListPopupWindow(context);
        popup.setAnchorView(anchor);
        popup.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, shown));
        popup.setModal(true);
        float density = context.getResources().getDisplayMetrics().density;
        popup.setWidth(Math.max(anchor.getWidth(), (int) (240 * density)));
        popup.setOnItemClickListener((parent, view, position, id) -> {
            popup.dismiss();
            pick.accept(position);
        });
        popup.show();
    }

    /** Fills an exposed drop-down field (a TextInputLayout with a MaterialAutoCompleteTextView). */
    static void field(MaterialAutoCompleteTextView view, List<String> labels, int checked, IntConsumer pick) {
        view.setSimpleItems(labels.toArray(new String[0]));
        if (checked >= 0 && checked < labels.size()) view.setText(labels.get(checked), false);
        view.setOnItemClickListener((parent, item, position, id) -> pick.accept(position));
    }
}
