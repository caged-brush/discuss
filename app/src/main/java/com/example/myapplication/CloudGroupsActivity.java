package com.example.myapplication;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;

import java.util.ArrayList;
import java.util.List;

public class CloudGroupsActivity extends CloudActivity {
    static final String PICK_GROUP = "pick_synced_group";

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
                askText(R.string.group_name, CloudGroups.TITLE_LIMIT, "", name ->
                        CloudGroups.create(currentUid, name, this::writeResult)));
        findViewById(R.id.cloudCopyUid).setOnClickListener(view -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.cloud_your_id), currentUid));
            showMessage(getString(R.string.cloud_uid_copied));
        });

        watch(CloudGroups.directory(currentUid), snapshot -> {
            List<DatabaseReference> rooms = new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (DataSnapshot owner : snapshot.getChildren()) {
                for (DataSnapshot room : owner.getChildren()) {
                    String name = room.getValue(String.class);
                    if (name == null || owner.getKey() == null || room.getKey() == null) continue;
                    names.add(name);
                    rooms.add(CloudGroups.root().child("syncedGroups").child(owner.getKey()).child(room.getKey()));
                }
            }
            list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
            list.setOnItemClickListener((parent, view, position, id) -> {
                DatabaseReference room = rooms.get(position);
                if (picker) {
                    setResult(RESULT_OK, CloudGroups.address(new Intent(), room));
                    finish();
                } else {
                    startActivity(CloudGroups.address(new Intent(this, CloudGroupActivity.class), room));
                }
            });
        });
    }
}
