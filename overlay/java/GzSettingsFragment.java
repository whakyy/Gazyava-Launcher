package net.kdt.pojavlaunch.fragments;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.util.function.IntConsumer;

/** Main game settings on one screen. */
public class GzSettingsFragment extends Fragment {
    public static final String TAG = "GzSettingsFragment";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context c = requireContext();
        ScrollView scroll = new ScrollView(c);
        scroll.setBackgroundResource(R.drawable.gz_bg);
        LinearLayout root = GzUi.column(c);
        int pad = GzUi.dp(c, 16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);
        root.addView(GzUi.text(c, "Настройки игры", 26, 0xFFFFFFFF));

        int total = Tools.getTotalDeviceMemory(c);
        int maxRam = Math.max(1024, total * 3 / 4);
        LinearLayout ramCard = GzUi.card(c);
        root.addView(ramCard);
        slider(ramCard, "Память для игры", " МБ", 512, maxRam, 128, LauncherPreferences.PREF_RAM_ALLOCATION,
                v -> save("allocation", v));
        ramCard.addView(GzUi.text(c, "В телефоне всего " + total + " МБ", 12, 0xFF888888));
        LinearLayout screenCard = GzUi.card(c);
        root.addView(screenCard);
        slider(screenCard, "Разрешение (меньше = больше FPS)", "%", 25, 100, 5,
                Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100), v -> save("resolutionRatio", v));

        LinearLayout rendererCard = GzUi.card(c);
        root.addView(rendererCard);
        rendererCard.addView(GzUi.text(c, "Рендер для выбранного профиля", 16, 0xFFFFFFFF));
        Button renderer = GzUi.button(c, rendererName(c));
        renderer.setOnClickListener(v -> chooseRenderer(renderer));
        rendererCard.addView(renderer);
        rendererCard.addView(GzUi.text(c, "Если игра вылетает, попробуй LTW или Zink", 12, 0xFF888888));

        Button back = GzUi.button(c, "Назад");
        back.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        root.addView(back);
        return scroll;
    }

    private void save(String key, int value) {
        LauncherPreferences.DEFAULT_PREF.edit().putInt(key, value).apply();
        LauncherPreferences.loadPreferences(requireContext());
    }

    private void slider(LinearLayout root, String title, String unit, int min, int max, int step, int value, IntConsumer onDone) {
        Context c = root.getContext();
        int start = Math.max(min, Math.min(max, value));
        TextView label = GzUi.text(c, title + ": " + start + unit, 16, 0xFFFFFFFF);
        SeekBar bar = new SeekBar(c);
        bar.setMax((max - min) / step);
        bar.setProgress((start - min) / step);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean user) {
                if (user) label.setText(title + ": " + (min + progress * step) + unit);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { onDone.accept(min + s.getProgress() * step); }
        });
        root.addView(label);
        root.addView(bar);
    }

    private String rendererName(Context c) {
        LauncherProfiles.load();
        String id = LauncherProfiles.getCurrentProfile().pojavRendererName;
        Tools.RenderersList list = Tools.getCompatibleRenderers(c);
        int index = id == null ? -1 : list.rendererIds.indexOf(id);
        return index < 0 ? "По умолчанию" : list.rendererDisplayNames[index];
    }

    private void chooseRenderer(Button button) {
        Context c = requireContext();
        Tools.RenderersList list = Tools.getCompatibleRenderers(c);
        String[] names = new String[list.rendererDisplayNames.length + 1];
        names[0] = "По умолчанию";
        System.arraycopy(list.rendererDisplayNames, 0, names, 1, list.rendererDisplayNames.length);
        new AlertDialog.Builder(c).setItems(names, (d, which) -> {
            LauncherProfiles.load();
            MinecraftProfile profile = LauncherProfiles.getCurrentProfile();
            profile.pojavRendererName = which == 0 ? null : list.rendererIds.get(which - 1);
            LauncherProfiles.write();
            button.setText(names[which]);
        }).show();
    }
}
