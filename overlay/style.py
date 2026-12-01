import pathlib, re
main = pathlib.Path('app_pojavlauncher/src/main')

def sub(path, pattern, repl):
    p = main / path
    new, n = re.subn(pattern, repl, p.read_text(encoding='utf-8'), count=1)
    if not n:
        raise SystemExit(f'{path}: {pattern} not found')
    p.write_text(new, encoding='utf-8')

# one palette for every screen, including those without the animated background
for name, value in (('background_app', '#121214'), ('background_status_bar', '#1A1A1D'),
                    ('background_bottom_bar', '#0C0C0D'), ('background_overlay', '#333338'),
                    ('minebutton_color', '#F2F2F2')):
    sub('res/values/colors.xml', rf'(<color name="{name}">)[^<]*(</color>)', rf'\g<1>{value}\g<2>')

# switches, checkboxes, sliders, text cursors and dialogs
items = '''
        <item name="colorPrimary">#1A1A1D</item>
        <item name="colorAccent">#F2F2F2</item>
        <item name="colorControlActivated">#F2F2F2</item>
        <item name="alertDialogTheme">@style/GzDialog</item>
        <item name="android:alertDialogTheme">@style/GzDialog</item>'''
sub('res/values/styles.xml', r'<style name="AppTheme"[^>]*>', lambda m: m[0] + items)
sub('res/values/styles.xml', r'</resources>', '''    <style name="GzDialog" parent="Theme.AppCompat.Dialog.Alert">
        <item name="colorAccent">#F2F2F2</item>
        <item name="android:colorAccent">#F2F2F2</item>
        <item name="android:windowBackground">@drawable/gz_dialog</item>
    </style>
</resources>''')

# big buttons are white, so their text has to be dark
sub('java/com/kdt/mcgui/MineButton.java', r'(\n\s*setTextSize\()', r'\n\t\tsetTextColor(0xFF0A0A0A);\1')

sub('java/net/kdt/pojavlaunch/LauncherActivity.java', r'\n([ \t]*)setContentView\([^;]*;',
    lambda m: m[0] + '\n' + m[1] + 'getSupportFragmentManager().registerFragmentLifecycleCallbacks('
    'new net.kdt.pojavlaunch.fragments.GzStyle(), true);')
