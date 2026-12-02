package com.example.myapplication;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

final class ScreenLayout {
    private ScreenLayout() {}

    static void showPage(AppCompatActivity activity, int layout, CharSequence title) {
        inflate(activity, layout);
        MaterialToolbar toolbar = activity.findViewById(R.id.screenToolbar);
        toolbar.setTitle(title);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationContentDescription(R.string.back);
        toolbar.setNavigationOnClickListener(view ->
                activity.getOnBackPressedDispatcher().onBackPressed());
        toolbar.setVisibility(View.VISIBLE);
    }

    static void showTab(SignedInActivity activity, int layout, int selectedTab) {
        inflate(activity, layout);
        BottomNavigationView navigation = activity.findViewById(R.id.bottomNavigation);
        MaterialToolbar toolbar = activity.findViewById(R.id.screenToolbar);
        toolbar.setTitle(navigation.getMenu().findItem(selectedTab).getTitle());
        toolbar.setVisibility(View.VISIBLE);
        navigation.setSelectedItemId(selectedTab);
        navigation.setVisibility(View.VISIBLE);
        navigation.setOnItemSelectedListener(item -> {
            int tab = item.getItemId();
            if (tab == selectedTab) return true;
            Class<?> destination;
            if (tab == R.id.navNews) destination = ArticleBrowse.class;
            else if (tab == R.id.navMap) destination = NewsMapActivity.class;
            else if (tab == R.id.navGroups) destination = GroupListActivity.class;
            else if (tab == R.id.navContacts) destination = ContactActivity.class;
            else destination = ProfileActivity.class;

            Intent intent = new Intent(activity, destination);
            if (tab == R.id.navNews) {
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            }
            activity.startActivity(intent);
            // Keep News as the task's first tab and replace the other tabs when switching.
            if (selectedTab != R.id.navNews && tab != R.id.navNews) activity.finish();
            return false;
        });
    }

    private static void inflate(AppCompatActivity activity, int layout) {
        View shell = activity.getLayoutInflater().inflate(R.layout.activity_shell, null);
        ViewGroup content = shell.findViewById(R.id.screenContent);
        activity.getLayoutInflater().inflate(layout, content, true);
        activity.setContentView(shell);
        ScreenInsets.apply(shell);
    }
}
