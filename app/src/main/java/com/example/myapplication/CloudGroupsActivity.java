package com.example.myapplication;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CloudGroupsActivity extends CloudActivity {
    static final String PICK_GROUP = "pick_synced_group";

    /** One row: a synced room, or a local group that is mirrored to the cloud when it is picked. */
    private static final class Row {
        final String label;
        final DatabaseReference room;
        /** Non-null for a local group. */
        final String localGroupId;
        final String localName;

        Row(String label, DatabaseReference room, String localGroupId, String localName) {
            this.label = label;
            this.room = room;
            this.localGroupId = localGroupId;
            this.localName = localName;
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (isFinishing()) return;
        boolean picker = getIntent().getBooleanExtra(PICK_GROUP, false);
        ScreenLayout.showPage(this, R.layout.activity_cloud_groups,
                getString(picker ? R.string.share_to_group : R.string.cloud_groups));
        ListView list = findViewById(R.id.cloudGroupList);
        list.setEmptyView(findViewById(R.id.cloudEmpty));
        showConnection(findViewById(R.id.cloudStatus));
        findViewById(R.id.cloudCreate).setOnClickListener(view ->
                FriendPicker.show(this, db, currentUid, R.string.cloud_new_group, true,
                        R.string.create_group, 0, null,
                        (name, friends) -> CloudGroups.create(currentUid, name, friends, this::writeResult)));
        findViewById(R.id.cloudCopyUid).setOnClickListener(view -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.cloud_your_id), currentUid));
            showMessage(getString(R.string.cloud_uid_copied));
        });

        watch(CloudGroups.directory(currentUid), snapshot -> {
            List<Row> rows = new ArrayList<>();
            Set<String> linkedRooms = new HashSet<>();
            if (picker) addLocalGroups(rows, linkedRooms);
            for (DataSnapshot owner : snapshot.getChildren()) {
                for (DataSnapshot room : owner.getChildren()) {
                    String name = room.getValue(String.class);
                    if (name == null || owner.getKey() == null || room.getKey() == null
                            || linkedRooms.contains(room.getKey())) continue;
                    rows.add(new Row(name, CloudGroups.root().child("syncedGroups")
                            .child(owner.getKey()).child(room.getKey()), null, null));
                }
            }
            List<String> labels = new ArrayList<>();
            for (Row row : rows) labels.add(row.label);
            list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
            list.setOnItemClickListener((parent, view, position, id) -> open(rows.get(position), picker));
        });
    }

    /** The user's local groups, so a scanned article can be shared to a group they already have. */
    private void addLocalGroups(List<Row> rows, Set<String> linkedRooms) {
        try (Cursor cursor = db.getGroups(currentUid)) {
            while (cursor.moveToNext()) {
                String groupId = cursor.getString(0);
                String name = cursor.getString(1);
                String linked = CloudGroups.linkedRoom(this, currentUid, groupId);
                if (linked != null) linkedRooms.add(linked);
                rows.add(new Row(getString(R.string.cloud_local_group, name),
                        linked == null ? null : CloudGroups.root().child("syncedGroups").child(currentUid).child(linked),
                        groupId, name));
            }
        }
    }

    private void open(Row row, boolean picker) {
        DatabaseReference room = row.room;
        if (row.localGroupId != null) {
            room = mirror(row);
        }
        if (picker) {
            setResult(RESULT_OK, CloudGroups.address(new Intent(), room));
            finish();
        } else {
            startActivity(CloudGroups.address(new Intent(this, CloudGroupActivity.class), room));
        }
    }

    /**
     * Makes sure the local group has a synced room that lists all of its people, and returns it.
     * Local groups live only on this phone, so articles can only be shared through the room.
     */
    private DatabaseReference mirror(Row row) {
        Set<String> people = db.getGroupParticipants(row.localGroupId);
        people.remove(currentUid);
        if (row.room != null) {
            CloudGroups.addMembers(currentUid, row.room.getKey(), row.localName, people, this::writeResult);
            return row.room;
        }
        DatabaseReference room = CloudGroups.create(currentUid, row.localName, people, this::writeResult);
        CloudGroups.linkRoom(this, currentUid, row.localGroupId, room.getKey());
        return room;
    }
}
