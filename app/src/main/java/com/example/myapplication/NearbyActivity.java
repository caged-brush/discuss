package com.example.myapplication;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;

import java.util.concurrent.TimeUnit;

/** Lists people in the same town who chose to be found, and adds them to the contacts. */
public class NearbyActivity extends SignedInActivity {
    private static final long FRESH_MS = TimeUnit.DAYS.toMillis(30);

    private LinearLayout list;
    private TextView status;
    private View progress;
    private View findButton;

    private final ActivityResultLauncher<String[]> locationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
                if (LocationHelper.hasPermission(this)) findPeople();
                else status.setText(R.string.map_location_denied);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        ScreenLayout.showPage(this, R.layout.activity_nearby, getString(R.string.nearby_title));
        list = findViewById(R.id.nearbyList);
        status = findViewById(R.id.nearbyStatus);
        progress = findViewById(R.id.nearbyProgress);
        findButton = findViewById(R.id.nearbyFind);
        findButton.setOnClickListener(view -> findPeople());
    }

    private void findPeople() {
        if (!LocationHelper.hasPermission(this)) {
            locationPermission.launch(LocationHelper.PERMISSIONS);
            return;
        }
        list.removeAllViews();
        progress.setVisibility(View.VISIBLE);
        findButton.setEnabled(false);
        status.setText(R.string.map_locating);
        LocationHelper.findPlace(this, place -> {
            if (isFinishing()) return;
            String key = NearbyPresence.townKey(place);
            if (key == null) {
                finished(getString(R.string.nearby_no_place));
                return;
            }
            // A visible user keeps their own listing current while they look around.
            if (NearbyPresence.enabled(this, currentUid)) {
                NearbyPresence.publish(this, currentUid, FirebaseAuth.getInstance().getCurrentUser() == null
                        ? null : FirebaseAuth.getInstance().getCurrentUser().getDisplayName(), place);
            }
            String town = place.name(Place.LOCAL) == null ? place.fullLabel() : place.name(Place.LOCAL);
            NearbyPresence.town(key).get().addOnCompleteListener(this, task -> {
                if (!task.isSuccessful() || task.getResult() == null) {
                    finished(getString(R.string.nearby_failed));
                    return;
                }
                int shown = show(task.getResult());
                finished(shown == 0 ? getString(R.string.nearby_none, town)
                        : getResources().getQuantityString(R.plurals.nearby_found, shown, shown, town));
            });
        });
    }

    private void finished(String message) {
        progress.setVisibility(View.GONE);
        findButton.setEnabled(true);
        status.setText(message);
    }

    private int show(DataSnapshot town) {
        int shown = 0;
        long now = System.currentTimeMillis();
        for (DataSnapshot person : town.getChildren()) {
            String uid = person.getKey();
            String name = person.child("name").getValue(String.class);
            Long updated = person.child("updatedAt").getValue(Long.class);
            if (uid == null || uid.equals(currentUid) || name == null) continue;
            if (updated == null || now - updated > FRESH_MS) continue;
            if (db.hasBlockBetween(currentUid, uid)) continue;
            addRow(uid, name);
            shown++;
        }
        return shown;
    }

    private void addRow(String uid, String name) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = new TextView(this);
        label.setText(name);
        label.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton add = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        boolean known = db.hasContact(currentUid, uid);
        add.setText(known ? R.string.nearby_added : R.string.action_add);
        add.setEnabled(!known);
        add.setOnClickListener(view -> {
            db.ensureUser(uid, name);
            db.addContact(currentUid, uid);
            add.setText(R.string.nearby_added);
            add.setEnabled(false);
        });
        row.addView(add);
        list.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }
}
