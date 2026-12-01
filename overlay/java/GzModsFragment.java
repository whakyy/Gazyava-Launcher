package net.kdt.pojavlaunch.fragments;

import android.content.Context;
import android.os.Bundle;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.Log;
import android.util.LruCache;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageView;
import net.kdt.pojavlaunch.R;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.utils.DownloadUtils;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.HashSet;
import java.util.Set;

/** Search and install Modrinth mods into the selected profile. */
public class GzModsFragment extends Fragment {
    public static final String TAG = "GzModsFragment";
    private static final String API = "https://api.modrinth.com/v2/";

    private LinearLayout mResults;
    private TextView mStatus;
    private String mGameVersion, mLoader;
    private File mModsDir;
    private int mSearchId;
    private String mSort = "downloads";
    private final ExecutorService mIcons = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> mIconCache = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    @Override
    public void onDestroy() {
        mIcons.shutdownNow();
        super.onDestroy();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context c = requireContext();
        LinearLayout root = GzUi.column(c);
        root.setBackgroundResource(R.drawable.gz_bg);
        int pad = GzUi.dp(c, 12);
        root.setPadding(pad, pad, pad, pad);

        root.addView(GzUi.text(c, "Моды", 28, 0xFFFFFFFF));
        Button back = GzUi.button(c, "← Назад");
        back.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        root.addView(back);
        mStatus = GzUi.text(c, "", 14, 0xFFAAAAAA);
        root.addView(mStatus);

        EditText query = new EditText(c);
        query.setHint("Название мода");
        query.setSingleLine(true);
        query.setTextColor(0xFFFFFFFF);
        query.setHintTextColor(0xFF777777);
        query.setBackground(GzUi.round(c, 0x1FFFFFFF, 16));
        query.setPadding(GzUi.dp(c, 14), GzUi.dp(c, 12), GzUi.dp(c, 14), GzUi.dp(c, 12));
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        root.addView(query);
        Button search = GzUi.button(c, "Найти");
        GzUi.style(search, true);
        root.addView(search);

        LinearLayout chips = new LinearLayout(c);
        root.addView(chips);
        String[] sortNames = {"Популярные", "Новые", "Обновлённые"};
        String[] sortIds = {"downloads", "newest", "updated"};
        Button[] chipButtons = new Button[sortIds.length];
        for (int i = 0; i < sortIds.length; i++) {
            int selected = i;
            Button chip = GzUi.button(c, sortNames[i]);
            chip.setTextSize(12);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(GzUi.dp(c, 2), GzUi.dp(c, 6), GzUi.dp(c, 2), 0);
            chip.setLayoutParams(p);
            GzUi.style(chip, i == 0);
            chip.setOnClickListener(v -> {
                if (mLoader == null) return;
                mSort = sortIds[selected];
                for (int j = 0; j < chipButtons.length; j++) GzUi.style(chipButtons[j], j == selected);
                query.setText("");
                search("");
            });
            chipButtons[i] = chip;
            chips.addView(chip);
        }

        ScrollView scroll = new ScrollView(c);
        mResults = GzUi.column(c);
        scroll.addView(mResults);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        readProfile();
        if (mLoader == null) {
            mStatus.setText("В выбранном профиле нет загрузчика модов. Сначала установи Fabric (создай новый профиль) и выбери его.");
            search.setEnabled(false);
        } else {
            mStatus.setText("Моды для " + mGameVersion + " (" + mLoader + ")");
            search.setOnClickListener(v -> search(query.getText().toString()));
            query.setOnEditorActionListener((v, action, event) -> {
                if (action != EditorInfo.IME_ACTION_SEARCH) return false;
                search(query.getText().toString());
                return true;
            });
            search("");
        }
        return root;
    }

    private void readProfile() {
        LauncherProfiles.load();
        MinecraftProfile profile = LauncherProfiles.getCurrentProfile();
        mModsDir = new File(Tools.getGameDirPath(profile), "mods");
        mLoader = null;
        String id = profile.lastVersionId;
        if (id == null) return;
        String lower = id.toLowerCase(java.util.Locale.ROOT);
        for (String loader : new String[]{"fabric", "quilt", "neoforge", "forge"}) {
            if (lower.contains(loader)) { mLoader = loader; break; }
        }
        if (mLoader == null) return;
        try {
            JsonObject json = JsonParser.parseString(Tools.read(
                    new File(Tools.DIR_HOME_VERSION, id + "/" + id + ".json").getAbsolutePath())).getAsJsonObject();
            mGameVersion = json.get("inheritsFrom").getAsString();
        } catch (Exception e) {
            // Fabric and Quilt ids end with the game version
            if (lower.startsWith("fabric-loader-") || lower.startsWith("quilt-loader-")) {
                String[] parts = id.split("-", 4);
                if (parts.length == 4) mGameVersion = parts[3];
            }
        }
        if (mGameVersion == null) mLoader = null;
    }

    private static String enc(String s) throws IOException { return URLEncoder.encode(s, "UTF-8"); }

    private String loadersJson() {
        return "quilt".equals(mLoader) ? "[\"quilt\",\"fabric\"]" : "[\"" + mLoader + "\"]";
    }

    /** Runs on the UI thread only while the screen is still open. */
    private void ui(Runnable r) {
        Tools.runOnUiThread(() -> { if (isAdded()) r.run(); });
    }

    private void search(String text) {
        int searchId = ++mSearchId;
        mResults.removeAllViews();
        mResults.addView(GzUi.text(requireContext(), "Загрузка…", 14, 0xFFAAAAAA));
        PojavApplication.sExecutorService.execute(() -> {
            try {
                String loaders = "quilt".equals(mLoader)
                        ? "[\"categories:quilt\",\"categories:fabric\"]" : "[\"categories:" + mLoader + "\"]";
                String facets = "[[\"project_type:mod\"],[\"versions:" + mGameVersion + "\"]," + loaders
                        + ",[\"client_side:required\",\"client_side:optional\"]]";
                String index = text.trim().isEmpty() ? mSort : "relevance";
                JsonArray hits = JsonParser.parseString(DownloadUtils.downloadString(API + "search?limit=30&index=" + index
                        + "&query=" + enc(text.trim()) + "&facets=" + enc(facets))).getAsJsonObject().getAsJsonArray("hits");
                ui(() -> { if (searchId == mSearchId) show(hits); });
            } catch (Exception e) {
                ui(() -> {
                    if (searchId != mSearchId) return;
                    mResults.removeAllViews();
                    mResults.addView(GzUi.text(requireContext(), "Ошибка поиска: " + e.getMessage(), 14, 0xFFFFFFFF));
                });
            }
        });
    }

    private void show(JsonArray hits) {
        Context c = requireContext();
        mResults.removeAllViews();
        if (hits.size() == 0) mResults.addView(GzUi.text(c, "Ничего не найдено", 14, 0xFFFFFFFF));
        for (JsonElement element : hits) {
            JsonObject hit = element.getAsJsonObject();
            String projectId = hit.get("project_id").getAsString();
            String title = hit.get("title").getAsString();
            LinearLayout card = GzUi.card(c);
            LinearLayout top = new LinearLayout(c);
            ImageView icon = new ImageView(c);
            icon.setBackground(GzUi.round(c, 0xFF2A2A2E, 14));
            icon.setClipToOutline(true);
            icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            top.addView(icon, new LinearLayout.LayoutParams(GzUi.dp(c, 64), GzUi.dp(c, 64)));
            loadIcon(icon, string(hit, "icon_url"));

            LinearLayout info = GzUi.column(c);
            info.setPadding(GzUi.dp(c, 12), 0, 0, 0);
            TextView name = GzUi.text(c, title, 17, 0xFFFFFFFF);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            info.addView(name);
            info.addView(GzUi.text(c, "↓ " + count(hit.get("downloads").getAsLong()) + "  •  " + string(hit, "author"), 12, 0xFFBBBBC2));
            top.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(top);

            TextView description = GzUi.text(c, string(hit, "description"), 13, 0xFF999999);
            description.setMaxLines(3);
            description.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(description);
            Button install = GzUi.button(c, "Установить");
            GzUi.style(install, true);
            install.setOnClickListener(v -> install(install, projectId, title));
            card.addView(install);
            mResults.addView(card);
        }
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    private static String count(long n) {
        if (n >= 1_000_000) return (n / 1_000_000) + " млн";
        if (n >= 1_000) return (n / 1_000) + " тыс.";
        return String.valueOf(n);
    }

    private void loadIcon(ImageView view, String url) {
        if (url.isEmpty()) return;
        Bitmap cached = mIconCache.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        mIcons.execute(() -> {
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                DownloadUtils.download(url, out);
                byte[] data = out.toByteArray();
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, options);
                options.inSampleSize = 1;
                while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 256) options.inSampleSize *= 2;
                options.inJustDecodeBounds = false;
                Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length, options);
                if (bitmap == null) return;
                mIconCache.put(url, bitmap);
                ui(() -> view.setImageBitmap(bitmap));
            } catch (Exception e) {
                Log.w(TAG, "Icon not loaded: " + url, e);
            }
        });
    }

    private void install(Button button, String projectId, String title) {
        button.setEnabled(false);
        button.setText("Скачивается…");
        PojavApplication.sExecutorService.execute(() -> {
            try {
                synchronized (GzModsFragment.class) {
                    download(projectId, null, new HashSet<>());
                }
                ui(() -> {
                    button.setText("Установлен ✓");
                    mStatus.setText(title + " установлен вместе с нужными библиотеками");
                });
            } catch (Exception e) {
                ui(() -> {
                    button.setEnabled(true);
                    button.setText("Повторить");
                    mStatus.setText("Не удалось установить " + title + ": " + e.getMessage());
                });
            }
        });
    }

    /** Installs the newest matching file and its required dependencies. */
    private void download(String projectId, String versionId, Set<String> done) throws IOException {
        JsonObject version;
        if (projectId == null) {
            version = JsonParser.parseString(DownloadUtils.downloadString(API + "version/" + enc(versionId))).getAsJsonObject();
            projectId = version.get("project_id").getAsString();
            if (!done.add(projectId)) return;
        } else {
            if (!done.add(projectId)) return;
            JsonArray versions = JsonParser.parseString(DownloadUtils.downloadString(API + "project/" + enc(projectId)
                    + "/version?loaders=" + enc(loadersJson())
                    + "&game_versions=" + enc("[\"" + mGameVersion + "\"]"))).getAsJsonArray();
            if (versions.size() == 0) throw new IOException("нет файла под " + mGameVersion);
            version = versions.get(0).getAsJsonObject();
        }

        for (JsonElement element : version.getAsJsonArray("dependencies")) {
            JsonObject dep = element.getAsJsonObject();
            if (!"required".equals(dep.get("dependency_type").getAsString())) continue;
            // Resolve by project so the file always matches this game version
            if (!dep.get("project_id").isJsonNull()) download(dep.get("project_id").getAsString(), null, done);
            else if (!dep.get("version_id").isJsonNull()) download(null, dep.get("version_id").getAsString(), done);
        }

        JsonArray files = version.getAsJsonArray("files");
        JsonObject file = files.get(0).getAsJsonObject();
        for (JsonElement element : files) {
            if (element.getAsJsonObject().get("primary").getAsBoolean()) file = element.getAsJsonObject();
        }
        String name = new File(file.get("filename").getAsString()).getName();
        File target = new File(mModsDir, name);
        if (target.exists()) return;
        if (!mModsDir.isDirectory() && !mModsDir.mkdirs()) throw new IOException("не создать папку mods");
        File part = new File(mModsDir, name + ".part");
        try {
            DownloadUtils.downloadFile(file.get("url").getAsString(), part);
            if (!part.renameTo(target)) throw new IOException("не сохранить " + name);
        } finally {
            if (part.exists()) part.delete();
        }
    }
}
