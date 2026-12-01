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
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Game settings explained in plain words. */
public class GzSettingsFragment extends Fragment {
    public static final String TAG = "GzSettingsFragment";

    private SeekBar mRam, mResolution;
    private Button mRenderer;
    private final Button[] mPresets = new Button[3];
    private static final int[] PRESET_RESOLUTION = {50, 75, 100};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context c = requireContext();
        ScrollView scroll = new ScrollView(c);
        scroll.setBackground(new GzBackground());
        LinearLayout root = GzUi.column(c);
        int pad = GzUi.dp(c, 14);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);
        Button back = GzUi.button(c, "← Назад");
        back.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        root.addView(back);
        root.addView(GzUi.text(c, "Настройки", 28, 0xFFFFFFFF));

        int total = Tools.getTotalDeviceMemory(c);
        int maxRam = Math.max(1024, total * 3 / 4);
        int bestRam = Math.max(1024, Math.min(4096, total * 35 / 100 / 128 * 128));

        LinearLayout presetCard = card(root, "⚡ Быстрый выбор", "Не хочешь разбираться? Нажми одну кнопку");
        String[] names = {"🚀 Меньше лагов\nкартинка попроще", "⚖️ Золотая середина\nсоветуем начать с этого", "💎 Красивая картинка\nнужно мощное устройство"};
        for (int i = 0; i < names.length; i++) {
            int index = i;
            mPresets[i] = GzUi.button(c, names[i]);
            mPresets[i].setOnClickListener(v -> {
                int resolution = PRESET_RESOLUTION[index];
                mResolution.setProgress((resolution - 25) / 5);
                mRam.setProgress((bestRam - 512) / 128);
                save("resolutionRatio", resolution);
                save("allocation", 512 + mRam.getProgress() * 128);
                highlight(resolution);
                Toast.makeText(c, "Готово! Память и чёткость настроены", Toast.LENGTH_SHORT).show();
            });
            presetCard.addView(mPresets[i]);
        }

        LinearLayout ramCard = card(root, "🧠 Память для игры",
                "Сколько оперативки получит Minecraft. Слишком много тоже плохо: устройству не хватит самому.\nСоветуем для тебя: " + bestRam + " МБ (всего " + total + " МБ)");
        mRam = slider(ramCard, 512, maxRam, 128, LauncherPreferences.PREF_RAM_ALLOCATION,
                v -> v + " МБ", v -> save("allocation", v));

        LinearLayout screenCard = card(root, "🖼 Чёткость картинки",
                "Лагает? Сдвинь влево: картинка станет мыльнее, но FPS вырастет.");
        mResolution = slider(screenCard, 25, 100, 5, Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100),
                v -> v + "%", v -> { save("resolutionRatio", v); highlight(v); });
        highlight(Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100));

        LinearLayout rendererCard = card(root, "🎮 Графический движок (рендер)",
                "Отвечает за то, запустится ли игра. Для 26.3 бери LTW. Меняется только у выбранного профиля.");
        mRenderer = GzUi.button(c, "");
        mRenderer.setOnClickListener(v -> chooseRenderer());
        rendererCard.addView(mRenderer);
        showRenderer();

        LinearLayout moreCard = card(root, "⚙️ Всё остальное", "Управление, Java и другие подробные настройки");
        Button more = GzUi.button(c, "Открыть все настройки");
        more.setOnClickListener(v -> Tools.swapFragment(requireActivity(),
                net.kdt.pojavlaunch.prefs.screens.LauncherPreferenceFragment.class, "GzAllSettings", null));
        moreCard.addView(more);
        return scroll;
    }

    private LinearLayout card(LinearLayout root, String title, String help) {
        Context c = root.getContext();
        LinearLayout card = GzUi.card(c);
        card.addView(GzUi.text(c, title, 18, 0xFFFFFFFF));
        card.addView(GzUi.text(c, help, 13, 0xFFA8A8B0));
        root.addView(card);
        GzFx.appear(card, 60 + root.getChildCount() * 60);
        return card;
    }

    private void highlight(int resolution) {
        for (int i = 0; i < mPresets.length; i++) GzUi.style(mPresets[i], PRESET_RESOLUTION[i] == resolution);
    }

    private void save(String key, int value) {
        LauncherPreferences.DEFAULT_PREF.edit().putInt(key, value).apply();
        LauncherPreferences.loadPreferences(requireContext());
    }

    private SeekBar slider(LinearLayout card, int min, int max, int step, int value,
                           IntFunction<String> format, IntConsumer onDone) {
        Context c = card.getContext();
        int start = Math.max(min, Math.min(max, value));
        TextView label = GzUi.text(c, format.apply(start), 22, 0xFFFFFFFF);
        SeekBar bar = new SeekBar(c);
        bar.setMax((max - min) / step);
        bar.setProgress((start - min) / step);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean user) {
                label.setText(format.apply(min + progress * step));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { onDone.accept(min + s.getProgress() * step); }
        });
        card.addView(label);
        card.addView(bar);
        return bar;
    }

    private static String friendly(String id, String original) {
        if (id.contains("ltw")) return "✅ LTW — советуем для 26.3";
        if (id.contains("mobileglues")) return "⚠️ MobileGlues — может вылетать на 26.3";
        if (id.contains("zink")) return "🐢 " + original + " — запасной вариант";
        return original;
    }

    private void showRenderer() {
        LauncherProfiles.load();
        String id = LauncherProfiles.getCurrentProfile().pojavRendererName;
        Tools.RenderersList list = Tools.getCompatibleRenderers(requireContext());
        int index = id == null ? -1 : list.rendererIds.indexOf(id);
        mRenderer.setText(index < 0 ? "Общий (из старых настроек). Нажми, чтобы выбрать"
                : friendly(id, list.rendererDisplayNames[index]));
    }

    private void chooseRenderer() {
        Context c = requireContext();
        Tools.RenderersList list = Tools.getCompatibleRenderers(c);
        String[] names = new String[list.rendererDisplayNames.length + 1];
        names[0] = "Общий (из старых настроек)";
        for (int i = 0; i < list.rendererDisplayNames.length; i++)
            names[i + 1] = friendly(list.rendererIds.get(i), list.rendererDisplayNames[i]);
        new AlertDialog.Builder(c).setTitle("Выбери рендер").setItems(names, (d, which) -> {
            LauncherProfiles.load();
            MinecraftProfile profile = LauncherProfiles.getCurrentProfile();
            profile.pojavRendererName = which == 0 ? null : list.rendererIds.get(which - 1);
            LauncherProfiles.write();
            showRenderer();
        }).show();
    }
}
