package net.kdt.pojavlaunch.fragments;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceFragmentCompat;
import androidx.recyclerview.widget.RecyclerView;

import net.kdt.pojavlaunch.R;

/** Gives the inherited launcher screens the same look as the Gazyava ones. */
public final class GzStyle extends FragmentManager.FragmentLifecycleCallbacks {
    @Override
    public void onFragmentViewCreated(@NonNull FragmentManager manager, @NonNull Fragment fragment,
                                      @NonNull View view, @Nullable Bundle state) {
        // Gazyava screens and the main menu draw themselves
        if (fragment instanceof DialogFragment || fragment instanceof MainMenuFragment
                || fragment.getClass().getSimpleName().startsWith("Gz")) return;
        view.setBackground(new GzBackground());
        if (fragment instanceof PreferenceFragmentCompat) {
            preferences((PreferenceFragmentCompat) fragment);
        } else {
            walk(view, view);
        }
        GzFx.appear(view, 0);
    }

    private static void walk(View root, View view) {
        int old = view.getContext().getResources().getColor(R.color.background_app);
        Drawable background = view.getBackground();
        if (view != root && background instanceof ColorDrawable && ((ColorDrawable) background).getColor() == old)
            view.setBackground(null);
        Class<?> type = view.getClass();
        if (type == Button.class || type == androidx.appcompat.widget.AppCompatButton.class) {
            GzUi.style((Button) view, false);
        }
        if (view instanceof ViewGroup && !(view instanceof RecyclerView)) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) walk(root, group.getChildAt(i));
        }
    }

    /** Every settings row becomes a card. Rows are recycled, so style them on attach. */
    private static void preferences(PreferenceFragmentCompat fragment) {
        RecyclerView list = fragment.getListView();
        Context c = list.getContext();
        fragment.setDivider(new ColorDrawable(0));
        fragment.setDividerHeight(GzUi.dp(c, 8));
        int side = GzUi.dp(c, 10);
        list.setPadding(side, side, side, side);
        list.setClipToPadding(false);
        list.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override public void onChildViewAttachedToWindow(@NonNull View row) {
                // Category titles are not clickable and stay without a card
                if (!row.isClickable()) {
                    row.setBackground(null);
                    return;
                }
                int left = row.getPaddingLeft(), top = row.getPaddingTop();
                int right = row.getPaddingRight(), bottom = row.getPaddingBottom();
                row.setBackground(row.getContext().getDrawable(R.drawable.gz_row));
                row.setPadding(Math.max(left, GzUi.dp(row.getContext(), 12)), top, right, bottom);
            }
            @Override public void onChildViewDetachedFromWindow(@NonNull View row) {}
        });
    }
}
