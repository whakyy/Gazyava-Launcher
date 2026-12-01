package net.kdt.pojavlaunch.fragments;

import android.content.Context;
import android.os.Bundle;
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

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context c = requireContext();
        LinearLayout root = GzUi.column(c);
        root.setBackgroundColor(0xFF111111);
        int pad = GzUi.dp(c, 12);
        root.setPadding(pad, pad, pad, pad);

        Button back = GzUi.button(c, "Назад");
        back.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        root.addView(back);
        mStatus = GzUi.text(c, "", 14, 0xFFAAAAAA);
        root.addView(mStatus);

        EditText query = new EditText(c);
        query.setHint("Название мода");
        query.setSingleLine(true);
        query.setTextColor(0xFFFFFFFF);
        query.setHintTextColor(0xFF777777);
        root.addView(query);
        Button search = GzUi.button(c, "Найти");
        root.addView(search);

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
                String index = text.trim().isEmpty() ? "downloads" : "relevance";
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
            mResults.addView(GzUi.text(c, title, 17, 0xFFFFFFFF));
            mResults.addView(GzUi.text(c, hit.get("description").getAsString(), 12, 0xFF999999));
            Button install = GzUi.button(c, "Установить");
            install.setOnClickListener(v -> install(install, projectId, title));
            mResults.addView(install);
        }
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
