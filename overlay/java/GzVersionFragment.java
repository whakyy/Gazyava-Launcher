package net.kdt.pojavlaunch.fragments;

import android.app.AlertDialog;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Files of the selected version: import from the phone, switch off, delete. */
public class GzVersionFragment extends Fragment {
    public static final String TAG = "GzVersionFragment";
    private static final String OFF = ".disabled";
    private static final String[] TABS = {"🧩 Моды", "🎨 Паки", "✨ Шейдеры", "🌍 Миры"};
    private static final String[] FOLDERS = {"mods", "resourcepacks", "shaderpacks", "saves"};
    private static final String[] HELP = {
            "Файлы .jar. Нужна версия с Fabric, Forge, NeoForge или Quilt, а мод должен подходить под эту версию.",
            "Файлы .zip. Потом включи пак в игре: Настройки → Пакеты ресурсов.",
            "Файлы .zip. Нужен мод Iris или OptiFine.",
            "Архив .zip с миром (внутри должен быть level.dat)."};

    private int mTab;
    private boolean mBusy;
    private LinearLayout mList;
    private TextView mInfo, mHelp;
    private Button mSeparate, mAdd;
    private final Button[] mTabButtons = new Button[TABS.length];

    private final ActivityResultLauncher<String[]> mPicker = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) importFiles(new ArrayList<>(uris));
            });

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) mTab = state.getInt("tab");
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("tab", mTab);
    }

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
        root.addView(GzUi.text(c, "Моя версия", 28, 0xFFFFFFFF));

        LinearLayout versionCard = GzUi.card(c);
        mInfo = GzUi.text(c, "", 15, 0xFFFFFFFF);
        versionCard.addView(mInfo);
        mSeparate = GzUi.button(c, "");
        mSeparate.setOnClickListener(v -> toggleSeparate());
        versionCard.addView(mSeparate);
        Button files = GzUi.button(c, "📂 Открыть папку версии");
        files.setOnClickListener(v -> openFolder());
        versionCard.addView(files);
        root.addView(versionCard);
        GzFx.appear(versionCard, 80);

        LinearLayout tabs = null;
        for (int i = 0; i < TABS.length; i++) {
            if (i % 2 == 0) {
                tabs = new LinearLayout(c);
                root.addView(tabs);
            }
            int index = i;
            Button tab = GzUi.button(c, TABS[i]);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(GzUi.dp(c, 2), GzUi.dp(c, 6), GzUi.dp(c, 2), 0);
            tab.setLayoutParams(p);
            tab.setOnClickListener(v -> {
                mTab = index;
                refresh();
            });
            mTabButtons[i] = tab;
            tabs.addView(tab);
        }

        mHelp = GzUi.text(c, "", 13, 0xFFA8A8B0);
        root.addView(mHelp);
        mAdd = GzUi.button(c, "＋ Добавить из файлов телефона");
        GzUi.style(mAdd, true);
        mAdd.setOnClickListener(v -> {
            if (!mBusy) mPicker.launch(new String[]{"*/*"});
        });
        root.addView(mAdd);
        mList = GzUi.column(c);
        root.addView(mList);
        return scroll;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private static MinecraftProfile profile() {
        LauncherProfiles.load();
        return LauncherProfiles.getCurrentProfile();
    }

    private File folder() {
        return new File(Tools.getGameDirPath(profile()), FOLDERS[mTab]);
    }

    private static boolean ensure(File dir) {
        return dir.isDirectory() || dir.mkdirs();
    }

    private void toast(String text) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show();
    }

    private void refresh() {
        if (mList == null) return;
        Context c = requireContext();
        MinecraftProfile profile = profile();
        boolean separate = profile.gameDir != null;
        mInfo.setText((profile.name == null || profile.name.isEmpty() ? "Без названия" : profile.name)
                + "\nВерсия: " + profile.lastVersionId
                + "\n" + (separate ? "📦 Своя папка: моды и миры не мешаются с другими" : "🔗 Общая папка с другими версиями"));
        mSeparate.setText(separate ? "Вернуть общую папку" : "📦 Сделать свою папку для этой версии");
        for (int i = 0; i < TABS.length; i++) GzUi.style(mTabButtons[i], i == mTab);
        mHelp.setText(HELP[mTab]);
        mAdd.setEnabled(!mBusy);
        mAdd.setText(mBusy ? "Копирую…" : "＋ Добавить из файлов телефона");

        mList.removeAllViews();
        File[] items = folder().listFiles(this::visible);
        if (items == null || items.length == 0) {
            mList.addView(GzUi.text(c, "Тут пока пусто", 15, 0xFF777780));
            return;
        }
        Arrays.sort(items, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        mList.addView(GzUi.text(c, "Всего: " + items.length, 13, 0xFFA8A8B0));
        for (File item : items) mList.addView(row(c, item));
    }

    private boolean visible(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (name.startsWith(".")) return false;
        if (mTab == 3) return file.isDirectory();
        if (name.endsWith(OFF)) name = name.substring(0, name.length() - OFF.length());
        if (mTab == 0) return file.isFile() && name.endsWith(".jar");
        return file.isDirectory() || name.endsWith(".zip");
    }

    private View row(Context c, File file) {
        LinearLayout card = GzUi.card(c);
        boolean off = file.getName().endsWith(OFF);
        String name = off ? file.getName().substring(0, file.getName().length() - OFF.length()) : file.getName();
        card.addView(GzUi.text(c, name, 15, off ? 0xFF77777F : 0xFFFFFFFF));
        if (file.isFile()) card.addView(GzUi.text(c, Formatter.formatShortFileSize(c, file.length()), 12, 0xFF8A8A92));
        if (mTab != 3) {
            Switch toggle = new Switch(c);
            toggle.setText(off ? "Выключен" : "Включён");
            toggle.setTextColor(0xFFCCCCD2);
            toggle.setChecked(!off);
            toggle.setOnCheckedChangeListener((v, on) -> {
                File target = new File(file.getParentFile(), on ? name : name + OFF);
                if (target.exists() || !file.renameTo(target)) toast("Не получилось: файл с таким именем уже есть или занят");
                refresh();
            });
            card.addView(toggle);
        }
        Button delete = GzUi.button(c, "🗑 Удалить");
        delete.setOnClickListener(v -> new AlertDialog.Builder(c)
                .setTitle("Удалить?")
                .setMessage(name + (mTab == 3 ? "\nМир пропадёт навсегда." : ""))
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> {
                    if (!delete(file)) toast("Не всё удалилось");
                    refresh();
                }).show());
        card.addView(delete);
        return card;
    }

    /** Never follows symlinks out of the deleted folder. */
    private static boolean delete(File file) {
        if (file.isDirectory() && !isLink(file)) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) delete(child);
        }
        return file.delete();
    }

    private static boolean isLink(File file) {
        try {
            File parent = file.getParentFile();
            File real = parent == null ? file : new File(parent.getCanonicalFile(), file.getName());
            return !real.getCanonicalFile().equals(real.getAbsoluteFile());
        } catch (IOException e) {
            return true;
        }
    }

    private void toggleSeparate() {
        if (mBusy) return;
        LauncherProfiles.load();
        MinecraftProfile profile = LauncherProfiles.getCurrentProfile();
        boolean separate = profile.gameDir != null;
        new AlertDialog.Builder(requireContext())
                .setTitle(separate ? "Вернуть общую папку?" : "Сделать свою папку?")
                .setMessage(separate
                        ? "Версия снова будет брать файлы из общей папки. Файлы из своей папки не удалятся, но в игре их не будет видно."
                        : "У версии будут свои моды, паки и миры. Настройки игры и список серверов скопируются. Старые моды и миры останутся в общей папке.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Да", (d, w) -> {
                    File old = Tools.getGameDirPath(profile);
                    if (separate) {
                        profile.gameDir = null;
                    } else {
                        String id = String.valueOf(profile.lastVersionId).replaceAll("[^A-Za-z0-9._-]", "_");
                        // a new number each time a different profile already took the folder
                        String dir = "./instances/" + id;
                        for (int n = 2; used(dir); n++) dir = "./instances/" + id + "-" + n;
                        profile.gameDir = dir;
                        File fresh = Tools.getGameDirPath(profile);
                        if (!ensure(fresh)) {
                            toast("Не удалось создать папку");
                            return;
                        }
                        for (String name : new String[]{"options.txt", "servers.dat"}) {
                            File from = new File(old, name), to = new File(fresh, name);
                            if (from.isFile() && !to.exists()) {
                                try (InputStream in = new java.io.FileInputStream(from)) {
                                    copy(in, to);
                                } catch (IOException e) {
                                    toast("Не скопировался " + name);
                                }
                            }
                        }
                    }
                    LauncherProfiles.write();
                    refresh();
                }).show();
    }

    private static boolean used(String dir) {
        for (MinecraftProfile other : LauncherProfiles.mainProfileJson.profiles.values())
            if (dir.equals(other.gameDir)) return true;
        return false;
    }

    private void openFolder() {
        File dir = Tools.getGameDirPath(profile());
        if (!ensure(dir)) {
            toast("Не удалось создать папку");
            return;
        }
        try {
            Tools.openPath(requireContext(), dir, false);
        } catch (Exception e) {
            toast("Нет приложения, чтобы открыть папку");
        }
    }

    private void importFiles(List<Uri> uris) {
        int tab = mTab;
        File folder = folder();
        Context app = requireContext().getApplicationContext();
        mBusy = true;
        refresh();
        PojavApplication.sExecutorService.execute(() -> {
            int added = 0;
            StringBuilder errors = new StringBuilder();
            for (Uri uri : uris) {
                String name = "файл";
                try {
                    name = displayName(app, uri);
                    String lower = name.toLowerCase(Locale.ROOT);
                    String extension = tab == 0 ? ".jar" : ".zip";
                    if (!lower.endsWith(extension)) throw new IOException("нужен " + extension);
                    if (!ensure(folder)) throw new IOException("не создать папку");
                    try (InputStream in = app.getContentResolver().openInputStream(uri)) {
                        if (in == null) throw new IOException("не открывается");
                        if (tab == 3) {
                            importWorld(in, folder, name.substring(0, name.length() - 4), app.getCacheDir());
                        } else {
                            File part = new File(folder, name + ".part");
                            try {
                                copy(in, part);
                                // renameTo replaces an older copy only after the new one is complete
                                if (!part.renameTo(new File(folder, name))) throw new IOException("не сохранить");
                                new File(folder, name + OFF).delete();
                            } finally {
                                part.delete();
                            }
                        }
                    }
                    added++;
                } catch (Exception e) {
                    errors.append('\n').append(name).append(": ").append(e.getMessage());
                }
            }
            String result = "Добавлено: " + added + errors;
            Tools.runOnUiThread(() -> {
                mBusy = false;
                if (!isAdded()) return;
                toast(result);
                refresh();
            });
        });
    }

    private static String displayName(Context c, Uri uri) throws IOException {
        String name = null;
        try (Cursor cursor = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        }
        if (name == null) name = uri.getLastPathSegment();
        if (name != null) name = new File(name).getName();
        if (name == null || name.isEmpty() || name.startsWith(".")) throw new IOException("плохое имя файла");
        return name;
    }

    private static void copy(InputStream in, File target) throws IOException {
        try (OutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
        }
    }

    private static void importWorld(InputStream in, File saves, String name, File cache) throws IOException {
        File temp = new File(cache, "gz-world-" + System.nanoTime());
        try {
            if (!temp.mkdirs()) throw new IOException("не создать папку");
            String root = temp.getCanonicalPath() + File.separator;
            try (ZipInputStream zip = new ZipInputStream(in)) {
                byte[] buffer = new byte[65536];
                for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                    File out = new File(temp, entry.getName());
                    if (!out.getCanonicalPath().startsWith(root)) throw new IOException("опасный архив");
                    if (entry.isDirectory()) continue;
                    if (!ensure(out.getParentFile())) throw new IOException("не создать папку");
                    try (OutputStream stream = new FileOutputStream(out)) {
                        for (int n; (n = zip.read(buffer)) != -1; ) stream.write(buffer, 0, n);
                    }
                }
            }
            File world = findWorld(temp, 0);
            if (world == null) throw new IOException("в архиве нет level.dat");
            String base = world.equals(temp) ? name : world.getName();
            File target = new File(saves, base);
            for (int n = 2; target.exists(); n++) target = new File(saves, base + " (" + n + ")");
            move(world, target);
        } finally {
            delete(temp);
        }
    }

    private static File findWorld(File dir, int depth) {
        if (new File(dir, "level.dat").isFile()) return dir;
        File[] children = dir.listFiles();
        if (depth < 3 && children != null) for (File child : children) {
            if (!child.isDirectory()) continue;
            File found = findWorld(child, depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    /** Copies because the cache and the game folder can be on different storage. */
    private static void move(File from, File to) throws IOException {
        if (from.isDirectory()) {
            if (!ensure(to)) throw new IOException("не создать папку");
            File[] children = from.listFiles();
            if (children != null) for (File child : children) move(child, new File(to, child.getName()));
        } else {
            try (InputStream in = new java.io.FileInputStream(from)) {
                copy(in, to);
            }
        }
    }
}
