package com.example.myapplication;

import android.text.InputFilter;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

abstract class CloudActivity extends SignedInActivity {
    private final Map<Query, ValueEventListener> listeners = new LinkedHashMap<>();

    private final Map<String, String> names = new java.util.HashMap<>();

    @Override
    protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        if (currentUid == null) return;
        watch(FirebaseDatabase.getInstance().getReference("userNames"), snapshot -> {
            names.clear();
            for (DataSnapshot name : snapshot.getChildren()) {
                String value = name.getValue(String.class);
                if (value != null && name.getKey() != null) names.put(name.getKey(), value);
            }
            namesChanged();
        });
    }

    /** Called when usernames arrive or change, so screens that show authors can redraw. */
    protected void namesChanged() {}

    /** True between onStart and onStop, when listeners are attached. */
    private boolean listening;

    protected void watch(Query query, Consumer<DataSnapshot> receive) {
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                receive.accept(snapshot);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showMessage(getString(R.string.cloud_access_failed, error.getMessage()));
            }
        };
        listeners.put(query, listener);
        // A watch registered after onStart (for example from inside another listener) must attach now.
        if (listening) query.addValueEventListener(listener);
    }

    @Override
    protected void onStart() {
        super.onStart();
        listening = true;
        listeners.forEach(Query::addValueEventListener);
    }

    @Override
    protected void onStop() {
        listening = false;
        listeners.forEach(Query::removeEventListener);
        super.onStop();
    }

    protected void showConnection(TextView label) {
        watch(FirebaseDatabase.getInstance().getReference(".info/connected"), snapshot -> label.setText(
                Boolean.TRUE.equals(snapshot.getValue(Boolean.class)) ? R.string.cloud_connected : R.string.cloud_offline));
    }

    protected void writeResult(DatabaseError error, DatabaseReference reference) {
        if (error != null && !isDestroyed() && !isFinishing()) {
            showMessage(getString(R.string.cloud_access_failed, error.getMessage()));
        }
    }

    protected void askText(int title, int limit, String initial, Consumer<String> submit) {
        EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMaxLines(6);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        input.setText(initial);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title).setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_done, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String text = input.getText().toString().trim();
                    if (text.isEmpty()) {
                        input.setError(getString(R.string.cloud_required));
                        return;
                    }
                    submit.accept(text);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    protected String sender(DataSnapshot entry) {
        String uid = entry.child("author").getValue(String.class);
        if (currentUid.equals(uid)) return getString(R.string.message_self);
        String known = uid == null ? null : names.get(uid);
        if (known != null) return known;
        return getString(R.string.cloud_member, uid == null ? "?" : uid.substring(0, Math.min(8, uid.length())));
    }
}
