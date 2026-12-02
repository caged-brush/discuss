package com.example.myapplication;

import android.database.Cursor;
import android.text.InputFilter;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/** A dialog that lists the signed-in user's contacts as checkboxes, optionally with a group-name field. */
final class FriendPicker {
    interface Result {
        /** {@code name} is null when the dialog had no name field. */
        void onPicked(String name, List<String> uids);
    }

    private FriendPicker() {}

    /** Contacts the user can still invite: not blocked in either direction. */
    static List<ContactAdapter.Contact> available(DBHandler db, String uid) {
        List<ContactAdapter.Contact> result = new ArrayList<>();
        try (Cursor cursor = db.getContacts(uid)) {
            while (cursor.moveToNext()) {
                ContactAdapter.Contact contact = new ContactAdapter.Contact(cursor);
                if (!db.hasBlockBetween(uid, contact.uid)) result.add(contact);
            }
        }
        return result;
    }

    /**
     * @param withName   adds a group-name field the user must fill in
     * @param neutralLabel text of an extra button (for example "Enter user ID"), or 0 for none
     * @param neutral    runs when the extra button is tapped
     */
    static void show(SignedInActivity activity, DBHandler db, String uid, int title, boolean withName,
                     int positiveLabel, int neutralLabel, Runnable neutral, Result result) {
        float density = activity.getResources().getDisplayMetrics().density;
        int pad = (int) (20 * density);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, (int) (8 * density), pad, 0);

        EditText name = null;
        if (withName) {
            name = new EditText(activity);
            name.setHint(R.string.group_name);
            name.setSingleLine(true);
            name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(CloudGroups.TITLE_LIMIT)});
            content.addView(name);
        }

        List<ContactAdapter.Contact> friends = available(db, uid);
        List<CheckBox> boxes = new ArrayList<>();
        TextView heading = new TextView(activity);
        heading.setText(friends.isEmpty() ? R.string.contact_required : R.string.select_contacts);
        heading.setPadding(0, (int) (16 * density), 0, (int) (4 * density));
        content.addView(heading);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        for (ContactAdapter.Contact friend : friends) {
            CheckBox box = new CheckBox(activity);
            box.setText(activity.getString(R.string.username_handle, friend.username));
            box.setMinHeight((int) (48 * density));
            boxes.add(box);
            list.addView(box);
        }
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity)
                .setTitle(title).setView(content)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(positiveLabel, null);
        if (neutralLabel != 0 && neutral != null) {
            builder.setNeutralButton(neutralLabel, (dialog, which) -> neutral.run());
        }
        AlertDialog dialog = builder.create();
        EditText nameField = name;
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String typed = nameField == null ? null : nameField.getText().toString().trim();
            if (nameField != null && typed.isEmpty()) {
                nameField.setError(activity.getString(R.string.group_name_required));
                return;
            }
            List<String> picked = new ArrayList<>();
            for (int i = 0; i < boxes.size(); i++) {
                if (boxes.get(i).isChecked()) picked.add(friends.get(i).uid);
            }
            if (nameField == null && picked.isEmpty()) {
                heading.setError(activity.getString(R.string.cloud_pick_one));
                return;
            }
            dialog.dismiss();
            result.onPicked(typed, picked);
        }));
        dialog.show();
    }
}
