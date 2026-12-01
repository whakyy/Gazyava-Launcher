import pathlib
p = pathlib.Path('app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/fragments/MainMenuFragment.java')
s = p.read_text(encoding='utf-8')
anchor = '        ImageButton mEditProfileButton'
if anchor not in s:
    raise SystemExit('Menu anchor not found')
code = ''
for button, cls in (('gz_mods_button', 'GzModsFragment'), ('gz_settings_button', 'GzSettingsFragment')):
    code += f'        view.findViewById(R.id.{button}).setOnClickListener(v -> Tools.swapFragment(requireActivity(), {cls}.class, {cls}.TAG, null));\n'
code += ('        view.findViewById(R.id.gz_version_button).setOnClickListener(v -> {\n'
         '            if (!hasOnlineProfile()) hasNoOnlineProfileDialog(requireActivity());\n'
         '            else Tools.swapFragment(requireActivity(), GzVersionFragment.class, GzVersionFragment.TAG, null);\n'
         '        });\n')
code += '        GzFx.menu(view);\n'
p.write_text(s.replace(anchor, code + anchor), encoding='utf-8')
