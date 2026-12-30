package com.imequickswitch.app;

import android.Manifest;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.text.TextUtils;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ImeManagerHelper {
    private static final String PREFS_NAME = "ime_quick_switch_prefs";
    private static final String KEY_SELECTED_IMES = "selected_imes_ordered";
    private static final String KEY_INITIALIZED = "selected_imes_initialized";

    public static final String ADB_GRANT_CMD =
            "adb shell pm grant com.imequickswitch.app android.permission.WRITE_SECURE_SETTINGS";

    public static final class ImeEntry {
        public final String id;
        public final String packageName;
        public final String label;
        public final Drawable icon;
        public final boolean enabled;

        public ImeEntry(String id, String packageName, String label, Drawable icon, boolean enabled) {
            this.id = id;
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
            this.enabled = enabled;
        }
    }

    public static final class SwitchResult {
        public final boolean success;
        public final String message;
        public final String newImeId;
        public final String newImeLabel;

        public SwitchResult(boolean success, String message, String newImeId, String newImeLabel) {
            this.success = success;
            this.message = message;
            this.newImeId = newImeId;
            this.newImeLabel = newImeLabel;
        }
    }

    private ImeManagerHelper() {}

    public static boolean hasWriteSecureSettings(Context context) {
        return context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static String getCurrentImeId(Context context) {
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                InputMethodInfo cur = imm.getCurrentInputMethodInfo();
                if (cur != null && !TextUtils.isEmpty(cur.getId())) {
                    return cur.getId();
                }
            }
        }
        try {
            String id = Settings.Secure.getString(
                    context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            return id == null ? "" : id;
        } catch (SecurityException ignored) {
            return "";
        }
    }

    public static Set<String> getEnabledImeIds(Context context) {
        Set<String> result = new HashSet<>();
        InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                if (info != null && !TextUtils.isEmpty(info.getId())) {
                    result.add(info.getId());
                }
            }
            if (!result.isEmpty()) {
                return result;
            }
        }
        try {
            String raw = Settings.Secure.getString(
                    context.getContentResolver(), Settings.Secure.ENABLED_INPUT_METHODS);
            if (!TextUtils.isEmpty(raw)) {
                for (String token : raw.split(":")) {
                    if (TextUtils.isEmpty(token)) continue;
                    int semi = token.indexOf(';');
                    String id = semi >= 0 ? token.substring(0, semi) : token;
                    if (!TextUtils.isEmpty(id)) {
                        result.add(id);
                    }
                }
            }
        } catch (SecurityException ignored) {
        }
        return result;
    }

    private static boolean isIgnoredSystemProxy(InputMethodInfo info) {
        String id = info.getId();
        return id != null && (id.contains("AutofillInputMethodServiceProxy")
                || id.startsWith("com.google.android.gms/"));
    }

    public static List<ImeEntry> getInstalledImes(Context context) {
        InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) return Collections.emptyList();

        PackageManager pm = context.getPackageManager();
        Set<String> enabledIds = getEnabledImeIds(context);
        List<InputMethodInfo> rawList = imm.getInputMethodList();
        List<ImeEntry> entries = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        for (InputMethodInfo info : rawList) {
            if (isIgnoredSystemProxy(info)) continue;
            String id = info.getId();
            if (!seenIds.add(id)) continue;

            CharSequence cs = info.loadLabel(pm);
            String label = TextUtils.isEmpty(cs) ? info.getPackageName() : cs.toString().trim();
            Drawable icon = null;
            try {
                icon = info.loadIcon(pm);
            } catch (Exception ignored) {
            }
            entries.add(new ImeEntry(id, info.getPackageName(), label, icon, enabledIds.contains(id)));
        }
        return entries;
    }

    public static Map<String, ImeEntry> getInstalledImeMap(Context context) {
        Map<String, ImeEntry> map = new HashMap<>();
        for (ImeEntry e : getInstalledImes(context)) {
            map.put(e.id, e);
        }
        return map;
    }

    public static String getImeDisplayName(Context context, String imeId) {
        if (TextUtils.isEmpty(imeId)) return "未知";
        Map<String, ImeEntry> map = getInstalledImeMap(context);
        ImeEntry entry = map.get(imeId);
        if (entry != null) return entry.label;
        int slash = imeId.indexOf('/');
        return slash > 0 ? imeId.substring(0, slash) : imeId;
    }

    public static List<String> getSelectedImeIds(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Map<String, ImeEntry> installed = getInstalledImeMap(context);

        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            List<String> defaults = new ArrayList<>();
            for (ImeEntry e : getInstalledImes(context)) {
                if (e.enabled) {
                    defaults.add(e.id);
                }
            }
            if (defaults.isEmpty()) {
                for (ImeEntry e : getInstalledImes(context)) {
                    defaults.add(e.id);
                    if (defaults.size() >= 2) break;
                }
            }
            saveSelectedImeIds(context, defaults);
            return defaults;
        }

        String raw = prefs.getString(KEY_SELECTED_IMES, "");
        List<String> selected = new ArrayList<>();
        if (!TextUtils.isEmpty(raw)) {
            for (String line : raw.split("\n")) {
                String trimmed = line.trim();
                if (!TextUtils.isEmpty(trimmed) && installed.containsKey(trimmed) && !selected.contains(trimmed)) {
                    selected.add(trimmed);
                }
            }
        }
        return selected;
    }

    public static void saveSelectedImeIds(Context context, List<String> ids) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(ids.get(i));
        }
        prefs.edit()
                .putBoolean(KEY_INITIALIZED, true)
                .putString(KEY_SELECTED_IMES, sb.toString())
                .apply();
        requestTileRefresh(context);
    }

    public static void requestTileRefresh(Context context) {
        try {
            TileService.requestListeningState(
                    context, new ComponentName(context, ImeSwitchTileService.class));
        } catch (Exception ignored) {
        }
    }

    private static void ensureImeEnabled(ContentResolver cr, String imeId) {
        try {
            String raw = Settings.Secure.getString(cr, Settings.Secure.ENABLED_INPUT_METHODS);
            if (!TextUtils.isEmpty(raw)) {
                for (String token : raw.split(":")) {
                    int semi = token.indexOf(';');
                    String id = semi >= 0 ? token.substring(0, semi) : token;
                    if (imeId.equals(id)) {
                        return;
                    }
                }
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_INPUT_METHODS, raw + ":" + imeId);
            } else {
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_INPUT_METHODS, imeId);
            }
        } catch (SecurityException ignored) {
        }
    }

    public static SwitchResult switchToNextIme(Context context) {
        if (!hasWriteSecureSettings(context)) {
            return new SwitchResult(false, "请先通过 ADB 授予 WRITE_SECURE_SETTINGS 权限", null, null);
        }

        List<String> selected = getSelectedImeIds(context);
        if (selected.isEmpty()) {
            return new SwitchResult(false, "请先在「输入法快切」中选择要轮流切换的输入法", null, null);
        }

        String currentId = getCurrentImeId(context);
        int curIndex = selected.indexOf(currentId);

        if (selected.size() == 1 && curIndex == 0) {
            return new SwitchResult(false, "请至少选择 2 个输入法才能轮流切换", currentId,
                    getImeDisplayName(context, currentId));
        }

        String nextId = curIndex >= 0
                ? selected.get((curIndex + 1) % selected.size())
                : selected.get(0);

        try {
            ContentResolver cr = context.getContentResolver();
            ensureImeEnabled(cr, nextId);
            Settings.Secure.putString(cr, Settings.Secure.DEFAULT_INPUT_METHOD, nextId);
            Settings.Secure.putString(cr, Settings.Secure.SELECTED_INPUT_METHOD_SUBTYPE, "-1");
            String nextLabel = getImeDisplayName(context, nextId);
            return new SwitchResult(true, "已切换：" + nextLabel, nextId, nextLabel);
        } catch (SecurityException se) {
            return new SwitchResult(false, "权限不足，请重新执行 ADB 授权", null, null);
        } catch (Exception e) {
            return new SwitchResult(false, "切换失败：" + e.getMessage(), null, null);
        }
    }
}
