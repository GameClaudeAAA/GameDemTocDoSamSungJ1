package vn.dondep.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.IPackageStatsObserver;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageStats;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {

    // Mức gợi ý
    static final int LV_CRITICAL = 0;   // Không được tắt
    static final int LV_SYSTEM = 1;     // Hệ thống, nên giữ nếu không chắc
    static final int LV_SAFE = 2;       // Có thể tắt nếu không dùng
    static final int LV_USER = 3;       // Bạn tự cài

    // Quyết định của người dùng
    static final int D_NONE = 0, D_KEEP = 1, D_REMOVE = 2;

    static final long HEAVY_SIZE = 50L * 1024 * 1024;
    static final int HEAVY_RAM_KB = 40 * 1024;

    static class AppItem {
        String pkg, label, version;
        boolean system, updatedSystem, enabled, bootStart;
        long apkSize, totalSize = -1, cacheSize = -1, dataSize = -1;
        int pssKb;
        long installTime, updateTime;
        int level;
        int decision;
        ApplicationInfo ai;

        boolean heavy() { return totalSize >= HEAVY_SIZE || apkSize >= HEAVY_SIZE || pssKb >= HEAVY_RAM_KB; }
        long bestSize() { return totalSize >= 0 ? totalSize : apkSize; }
    }

    // ---- Danh sách gợi ý (dựa trên kinh nghiệm phổ biến, không phải tuyệt đối) ----
    static final Set<String> CRITICAL = new HashSet<String>();
    static final String[] CRITICAL_PREFIX = {
            "com.android.providers.", "com.sec.android.provider", "com.samsung.android.providers.",
            "com.android.inputmethod", "com.sec.android.inputmethod", "com.google.android.gsf",
            "com.android.server.", "com.sec.phone", "com.samsung.android.telephony",
    };
    static final Set<String> SAFE = new HashSet<String>();
    static final String[] SAFE_PREFIX = {
            "com.facebook.", "com.microsoft.", "com.skype.", "com.dsi.ant.", "com.flipboard.",
            "com.hancom.", "com.audible.", "com.sec.android.widgetapp.", "com.google.android.apps.magazines",
            "com.google.android.apps.books", "com.google.android.apps.plus", "com.google.android.play.games",
    };

    static {
        String[] c = {
                "android", "com.android.systemui", "com.android.phone", "com.android.settings",
                "com.android.packageinstaller", "com.android.shell", "com.android.defcontainer",
                "com.android.keychain", "com.android.bluetooth", "com.android.nfc",
                "com.android.inputdevices", "com.android.location.fused", "com.android.externalstorage",
                "com.android.documentsui", "com.android.contacts", "com.android.dialer", "com.android.mms",
                "com.android.incallui", "com.android.stk", "com.android.certinstaller",
                "com.android.cellbroadcastreceiver", "com.android.smspush", "com.android.proxyhandler",
                "com.android.vpndialogs", "com.android.backupconfirm", "com.android.sharedstoragebackup",
                "com.android.pacprocessor", "com.android.wallpapercropper", "com.android.mtp",
                "com.google.android.gms", "com.android.vending", "com.sec.android.app.launcher",
                "com.sec.android.app.SecSetupWizard", "com.google.android.setupwizard",
                "com.sec.android.app.camera", "com.android.server.telecom", "com.android.htmlviewer",
                "com.sec.android.app.servicemodeapp", "com.sec.android.app.factorykeystring",
                "com.sec.android.app.wlantest", "com.samsung.android.app.galaxyfinder",
                "com.android.settings.mt", "com.sec.android.app.popupcalculator",
        };
        Collections.addAll(CRITICAL, c);
        String[] s = {
                "com.google.android.music", "com.google.android.videos", "com.google.android.talk",
                "com.google.android.apps.docs", "com.google.android.apps.photos", "com.google.android.apps.maps",
                "com.google.android.youtube", "com.google.android.gm", "com.google.android.googlequicksearchbox",
                "com.google.android.apps.tachyon", "com.google.android.apps.genie.geniewidget",
                "com.google.android.apps.fitness", "com.google.android.keep", "com.google.android.marvin.talkback",
                "com.android.chrome", "com.android.browser", "com.sec.android.app.sbrowser",
                "com.sec.android.app.samsungapps", "com.sec.android.daemonapp", "com.android.email",
                "com.samsung.android.email.provider", "com.sec.android.app.kidshome", "com.samsung.android.app.memo",
                "com.sec.android.app.memo", "com.sec.android.app.music", "com.sec.android.app.videoplayer",
                "com.sec.android.app.voicenote", "com.samsung.android.app.watchmanager", "com.sec.android.app.billing",
                "com.samsung.android.themestore", "com.sec.android.app.translator",
                "com.sec.android.app.chromecustomizations", "com.android.printspooler", "com.android.musicfx",
                "com.android.dreams.basic", "com.android.dreams.phototable", "com.android.wallpaper.livepicker",
                "com.android.galaxy4", "com.android.noisefield", "com.android.phasebeam",
                "com.sec.android.service.health", "com.samsung.android.scloud", "com.sec.android.app.ocr",
                "com.sec.android.app.storycam", "com.sec.android.mimage.photoretouching",
                "com.samsung.android.app.spage", "com.samsung.android.spay", "com.sec.android.app.shealth",
                "com.sec.android.easyonehand", "com.sec.android.app.myfiles.dropbox", "com.dropbox.android",
                "com.samsung.android.app.sbrowseredge", "com.sec.everglades", "com.sec.everglades.update",
                "com.samsung.android.sdk.samsunglink", "com.sec.android.app.readershub",
                "com.sec.android.app.mediahub", "com.sec.android.app.music.SAMSUNG_MILK",
                "com.samsung.mdl.radio", "com.sec.yosemite.phone", "com.sec.android.fotaclient",
        };
        Collections.addAll(SAFE, s);
    }

    // ---- Trạng thái ----
    final Handler handler = new Handler(Looper.getMainLooper());
    final List<AppItem> all = new ArrayList<AppItem>();
    final List<AppItem> shown = new ArrayList<AppItem>();
    final Map<String, AppItem> byPkg = new HashMap<String, AppItem>();
    LruCache<String, Drawable> icons;
    SharedPreferences prefs;
    PackageManager pm;
    ActivityManager am;

    TextView summary;
    Spinner filterSp, sortSp;
    EditText search;
    ListView list;
    Button queueBtn;
    Adapter adapter;
    boolean loading;
    boolean refreshPending;

    // Hàng đợi xử lý các app "Không dùng"
    List<AppItem> queue;
    int queueIdx = -1;
    boolean queueWaitingReturn;

    static final String[] FILTERS = {
            "Tất cả", "Bạn tự cài", "Hệ thống", "Đang chạy (tốn RAM)", "Gợi ý: có thể tắt",
            "Nặng (>50MB hoặc >40MB RAM)", "Tự chạy khi bật máy", "Đã đánh dấu: Không dùng",
            "Đã đánh dấu: Giữ", "Chưa quyết định", "Đã tắt",
    };
    static final String[] SORTS = {"Sắp theo: Dung lượng", "Sắp theo: RAM", "Sắp theo: Tên", "Sắp theo: Gợi ý"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pm = getPackageManager();
        am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        prefs = getSharedPreferences("decisions", MODE_PRIVATE);
        icons = new LruCache<String, Drawable>(60);
        buildUi();
        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (queueWaitingReturn) {
            queueWaitingReturn = false;
            refreshPending = true;
            reload();
        } else if (!all.isEmpty()) {
            reload();
        }
    }

    int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    Button smallBtn(String t, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t);
        b.setTextSize(13);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return b;
    }

    void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(6), dp(4), dp(6), dp(4));

        summary = new TextView(this);
        summary.setTextSize(13);
        summary.setPadding(dp(4), dp(4), dp(4), dp(4));
        summary.setText("Đang đọc danh sách ứng dụng...");
        root.addView(summary);

        LinearLayout row1 = new LinearLayout(this);
        row1.addView(smallBtn("Giải phóng RAM", new View.OnClickListener() {
            public void onClick(View v) { freeRam(); }
        }));
        row1.addView(smallBtn("Dọn cache", new View.OnClickListener() {
            public void onClick(View v) { clearCache(); }
        }));
        row1.addView(smallBtn("Xuất danh sách", new View.OnClickListener() {
            public void onClick(View v) { exportReport(); }
        }));
        root.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        filterSp = new Spinner(this);
        filterSp.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, FILTERS));
        filterSp.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 3));
        sortSp = new Spinner(this);
        sortSp.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, SORTS));
        sortSp.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2));
        AdapterView.OnItemSelectedListener sel = new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { applyFilter(); }
            public void onNothingSelected(AdapterView<?> p) { }
        };
        filterSp.setOnItemSelectedListener(sel);
        sortSp.setOnItemSelectedListener(sel);
        row2.addView(filterSp);
        row2.addView(sortSp);
        root.addView(row2);

        search = new EditText(this);
        search.setHint("Tìm theo tên hoặc tên gói...");
        search.setSingleLine(true);
        search.setTextSize(14);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) { applyFilter(); }
        });
        root.addView(search);

        list = new ListView(this);
        list.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) { showDetail(shown.get(pos)); }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                openAppInfo(shown.get(pos).pkg);
                return true;
            }
        });
        root.addView(list);

        queueBtn = new Button(this);
        queueBtn.setText("Xử lý các app \"Không dùng\" (0)");
        queueBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startQueue(); }
        });
        root.addView(queueBtn);

        setContentView(root);
    }

    // ---------------- Đọc dữ liệu ----------------

    void reload() {
        if (loading) return;
        loading = true;
        new Thread(new Runnable() {
            public void run() {
                final List<AppItem> items = loadApps();
                handler.post(new Runnable() {
                    public void run() {
                        loading = false;
                        all.clear();
                        all.addAll(items);
                        byPkg.clear();
                        for (AppItem it : all) byPkg.put(it.pkg, it);
                        applyFilter();
                        requestSizes();
                        if (refreshPending) {
                            refreshPending = false;
                            continueQueue();
                        }
                    }
                });
            }
        }).start();
    }

    List<AppItem> loadApps() {
        List<AppItem> out = new ArrayList<AppItem>();
        Map<String, AppItem> old = new HashMap<String, AppItem>(byPkg);

        Set<String> boot = new HashSet<String>();
        try {
            List<ResolveInfo> r = pm.queryBroadcastReceivers(new Intent(Intent.ACTION_BOOT_COMPLETED), 0);
            if (r != null) for (ResolveInfo ri : r) boot.add(ri.activityInfo.packageName);
        } catch (Throwable ignored) { }

        Map<String, Integer> ram = readRam();

        List<PackageInfo> pkgs;
        try {
            pkgs = pm.getInstalledPackages(0);
        } catch (Throwable t) {
            pkgs = new ArrayList<PackageInfo>();
        }
        for (PackageInfo p : pkgs) {
            ApplicationInfo ai = p.applicationInfo;
            if (ai == null) continue;
            AppItem it = new AppItem();
            it.pkg = p.packageName;
            it.ai = ai;
            try {
                it.label = String.valueOf(ai.loadLabel(pm));
            } catch (Throwable t) {
                it.label = p.packageName;
            }
            it.version = p.versionName;
            it.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            it.updatedSystem = (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            it.enabled = ai.enabled;
            it.bootStart = boot.contains(it.pkg);
            it.installTime = p.firstInstallTime;
            it.updateTime = p.lastUpdateTime;
            try {
                if (ai.sourceDir != null) it.apkSize = new File(ai.sourceDir).length();
            } catch (Throwable ignored) { }
            Integer kb = ram.get(it.pkg);
            it.pssKb = kb == null ? 0 : kb;
            it.level = classify(it);
            it.decision = prefs.getInt(it.pkg, D_NONE);
            AppItem o = old.get(it.pkg);
            if (o != null) {
                it.totalSize = o.totalSize;
                it.cacheSize = o.cacheSize;
                it.dataSize = o.dataSize;
            }
            out.add(it);
        }
        return out;
    }

    Map<String, Integer> readRam() {
        Map<String, Integer> res = new HashMap<String, Integer>();
        Map<Integer, Set<String>> pidPkgs = new HashMap<Integer, Set<String>>();
        try {
            List<ActivityManager.RunningAppProcessInfo> procs = am.getRunningAppProcesses();
            if (procs != null) for (ActivityManager.RunningAppProcessInfo p : procs) {
                Set<String> s = pidPkgs.get(p.pid);
                if (s == null) { s = new HashSet<String>(); pidPkgs.put(p.pid, s); }
                if (p.pkgList != null) Collections.addAll(s, p.pkgList);
            }
        } catch (Throwable ignored) { }
        try {
            List<ActivityManager.RunningServiceInfo> svcs = am.getRunningServices(300);
            if (svcs != null) for (ActivityManager.RunningServiceInfo s : svcs) {
                if (s.pid <= 0) continue;
                Set<String> set = pidPkgs.get(s.pid);
                if (set == null) { set = new HashSet<String>(); pidPkgs.put(s.pid, set); }
                set.add(s.service.getPackageName());
            }
        } catch (Throwable ignored) { }
        if (pidPkgs.isEmpty()) return res;
        int[] pids = new int[pidPkgs.size()];
        int i = 0;
        for (Integer pid : pidPkgs.keySet()) pids[i++] = pid;
        try {
            Debug.MemoryInfo[] mi = am.getProcessMemoryInfo(pids);
            for (int k = 0; k < pids.length && k < mi.length; k++) {
                int pss = mi[k].getTotalPss();
                Set<String> s = pidPkgs.get(pids[k]);
                if (s == null || s.isEmpty()) continue;
                int share = pss / s.size();
                for (String pk : s) {
                    Integer cur = res.get(pk);
                    res.put(pk, (cur == null ? 0 : cur) + share);
                }
            }
        } catch (Throwable ignored) { }
        return res;
    }

    int classify(AppItem it) {
        String p = it.pkg;
        if (p.equals(getPackageName())) return LV_CRITICAL;
        if (CRITICAL.contains(p)) return LV_CRITICAL;
        for (String pre : CRITICAL_PREFIX) if (p.startsWith(pre)) return LV_CRITICAL;
        if (SAFE.contains(p)) return it.system ? LV_SAFE : LV_USER;
        for (String pre : SAFE_PREFIX) if (p.startsWith(pre)) return it.system ? LV_SAFE : LV_USER;
        return it.system ? LV_SYSTEM : LV_USER;
    }

    // Dung lượng thật (code + data + cache) qua API ẩn, chỉ có trên Android cũ (≤ 7.x).
    void requestSizes() {
        final Method m;
        try {
            m = pm.getClass().getMethod("getPackageSizeInfo", String.class, IPackageStatsObserver.class);
        } catch (Throwable t) {
            return;
        }
        final List<String> todo = new ArrayList<String>();
        for (AppItem it : all) todo.add(it.pkg);
        new Thread(new Runnable() {
            public void run() {
                for (String pkg : todo) {
                    try {
                        m.invoke(pm, pkg, new SizeObserver());
                    } catch (Throwable t) {
                        return;
                    }
                }
            }
        }).start();
    }

    final Runnable refreshList = new Runnable() {
        public void run() { applyFilter(); }
    };

    class SizeObserver extends IPackageStatsObserver.Stub {
        public void onGetStatsCompleted(final PackageStats ps, boolean ok) {
            if (!ok || ps == null) return;
            handler.post(new Runnable() {
                public void run() {
                    AppItem it = byPkg.get(ps.packageName);
                    if (it == null) return;
                    long ext = 0;
                    try {
                        ext = ps.externalCodeSize + ps.externalDataSize + ps.externalCacheSize
                                + ps.externalMediaSize + ps.externalObbSize;
                    } catch (Throwable ignored) { }
                    it.cacheSize = ps.cacheSize + ps.externalCacheSize;
                    it.dataSize = ps.dataSize;
                    it.totalSize = ps.codeSize + ps.dataSize + ps.cacheSize + ext;
                    handler.removeCallbacks(refreshList);
                    handler.postDelayed(refreshList, 400);
                }
            });
        }
    }

    // ---------------- Lọc, sắp xếp, hiển thị ----------------

    void applyFilter() {
        if (filterSp == null) return;
        int f = filterSp.getSelectedItemPosition();
        int s = sortSp.getSelectedItemPosition();
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        int removeCount = 0;
        for (AppItem it : all) {
            if (it.decision == D_REMOVE && it.enabled) removeCount++;
            if (q.length() > 0 && !it.label.toLowerCase(Locale.getDefault()).contains(q)
                    && !it.pkg.toLowerCase(Locale.US).contains(q)) continue;
            boolean ok;
            switch (f) {
                case 1: ok = !it.system; break;
                case 2: ok = it.system; break;
                case 3: ok = it.pssKb > 0; break;
                case 4: ok = it.level == LV_SAFE || (it.level == LV_USER && it.heavy()); break;
                case 5: ok = it.heavy(); break;
                case 6: ok = it.bootStart; break;
                case 7: ok = it.decision == D_REMOVE; break;
                case 8: ok = it.decision == D_KEEP; break;
                case 9: ok = it.decision == D_NONE; break;
                case 10: ok = !it.enabled; break;
                default: ok = true;
            }
            if (ok) shown.add(it);
        }
        Comparator<AppItem> c;
        switch (s) {
            case 1: c = new Comparator<AppItem>() {
                public int compare(AppItem a, AppItem b) { return b.pssKb - a.pssKb; }
            }; break;
            case 2: c = new Comparator<AppItem>() {
                public int compare(AppItem a, AppItem b) { return a.label.compareToIgnoreCase(b.label); }
            }; break;
            case 3: c = new Comparator<AppItem>() {
                public int compare(AppItem a, AppItem b) {
                    int ra = rank(a), rb = rank(b);
                    if (ra != rb) return ra - rb;
                    return Long.signum(b.bestSize() - a.bestSize());
                }
            }; break;
            default: c = new Comparator<AppItem>() {
                public int compare(AppItem a, AppItem b) { return Long.signum(b.bestSize() - a.bestSize()); }
            };
        }
        Collections.sort(shown, c);
        adapter.notifyDataSetChanged();
        queueBtn.setText("Xử lý các app \"Không dùng\" (" + removeCount + ")");
        updateSummary();
    }

    static int rank(AppItem a) {
        if (a.level == LV_SAFE) return 0;
        if (a.level == LV_USER) return a.heavy() ? 0 : 1;
        if (a.level == LV_SYSTEM) return 2;
        return 3;
    }

    void updateSummary() {
        int user = 0, sys = 0, running = 0, disabled = 0;
        for (AppItem it : all) {
            if (it.system) sys++; else user++;
            if (it.pssKb > 0) running++;
            if (!it.enabled) disabled++;
        }
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        String ram = "RAM trống: " + fmt(mi.availMem);
        if (Build.VERSION.SDK_INT >= 16) ram += " / " + fmt(mi.totalMem);
        summary.setText(ram + "   •   Bộ nhớ trống: " + fmt(freeStorage()) + " / " + fmt(totalStorage())
                + "\n" + all.size() + " app: " + user + " bạn cài, " + sys + " hệ thống, "
                + running + " đang chạy, " + disabled + " đã tắt. Đang hiện " + shown.size() + ".");
    }

    @SuppressWarnings("deprecation")
    static long freeStorage() {
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            if (Build.VERSION.SDK_INT >= 18) return st.getAvailableBytes();
            return (long) st.getAvailableBlocks() * st.getBlockSize();
        } catch (Throwable t) {
            return 0;
        }
    }

    @SuppressWarnings("deprecation")
    static long totalStorage() {
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            if (Build.VERSION.SDK_INT >= 18) return st.getTotalBytes();
            return (long) st.getBlockCount() * st.getBlockSize();
        } catch (Throwable t) {
            return 0;
        }
    }

    static String fmt(long b) {
        if (b < 0) return "?";
        if (b < 1024) return b + " B";
        if (b < 1024L * 1024) return String.format(Locale.US, "%.0f KB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(Locale.US, "%.2f GB", b / 1073741824.0);
    }

    static String levelText(AppItem it) {
        switch (it.level) {
            case LV_CRITICAL: return "Quan trọng – KHÔNG tắt";
            case LV_SAFE: return "Có thể tắt nếu không dùng";
            case LV_USER: return it.heavy() ? "Bạn cài – nặng, gỡ nếu không dùng" : "Bạn cài – gỡ nếu không dùng";
            default: return "Hệ thống – nên giữ nếu không chắc";
        }
    }

    static int levelColor(int lv) {
        switch (lv) {
            case LV_CRITICAL: return Color.rgb(198, 40, 40);
            case LV_SAFE: return Color.rgb(230, 115, 0);
            case LV_USER: return Color.rgb(21, 101, 192);
            default: return Color.rgb(97, 97, 97);
        }
    }

    class Adapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Object getItem(int p) { return shown.get(p); }
        public long getItemId(int p) { return p; }

        class Holder { ImageView icon; TextView title, sub, tag; }

        public View getView(int pos, View cv, ViewGroup parent) {
            Holder h;
            if (cv == null) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setPadding(dp(4), dp(6), dp(4), dp(6));
                row.setGravity(Gravity.CENTER_VERTICAL);
                h = new Holder();
                h.icon = new ImageView(MainActivity.this);
                h.icon.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
                row.addView(h.icon);
                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(8), 0, 0, 0);
                h.title = new TextView(MainActivity.this);
                h.title.setTextSize(15);
                h.title.setTypeface(Typeface.DEFAULT_BOLD);
                h.title.setTextColor(Color.BLACK);
                h.sub = new TextView(MainActivity.this);
                h.sub.setTextSize(12);
                h.tag = new TextView(MainActivity.this);
                h.tag.setTextSize(12);
                col.addView(h.title);
                col.addView(h.sub);
                col.addView(h.tag);
                row.addView(col);
                row.setTag(h);
                cv = row;
            } else {
                h = (Holder) cv.getTag();
            }
            AppItem it = shown.get(pos);
            String mark = it.decision == D_KEEP ? "✓ " : it.decision == D_REMOVE ? "✗ " : "";
            h.title.setText(mark + it.label + (it.enabled ? "" : "  (đã tắt)"));
            h.title.setTextColor(it.enabled ? Color.BLACK : Color.GRAY);
            StringBuilder sb = new StringBuilder();
            sb.append(it.system ? "Hệ thống" : "Bạn cài").append(" • ")
                    .append(it.totalSize >= 0 ? fmt(it.totalSize) : fmt(it.apkSize) + " (APK)");
            if (it.pssKb > 0) sb.append(" • RAM ").append(fmt(it.pssKb * 1024L));
            if (it.bootStart) sb.append(" • tự chạy khi bật máy");
            h.sub.setText(sb.toString());
            h.tag.setText(levelText(it));
            h.tag.setTextColor(levelColor(it.level));
            Drawable d = icons.get(it.pkg);
            if (d == null) {
                try {
                    d = it.ai.loadIcon(pm);
                    icons.put(it.pkg, d);
                } catch (Throwable t) {
                    d = null;
                }
            }
            h.icon.setImageDrawable(d);
            if (it.decision == D_REMOVE) cv.setBackgroundColor(Color.rgb(255, 235, 238));
            else if (it.decision == D_KEEP) cv.setBackgroundColor(Color.rgb(232, 245, 233));
            else cv.setBackgroundColor(Color.TRANSPARENT);
            return cv;
        }
    }

    // ---------------- Chi tiết và hành động ----------------

    void setDecision(AppItem it, int d) {
        it.decision = d;
        if (d == D_NONE) prefs.edit().remove(it.pkg).apply();
        else prefs.edit().putInt(it.pkg, d).apply();
        applyFilter();
    }

    void showDetail(final AppItem it) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));

        TextView info = new TextView(this);
        info.setTextSize(14);
        StringBuilder sb = new StringBuilder();
        sb.append("Gói: ").append(it.pkg).append('\n');
        if (it.version != null) sb.append("Phiên bản: ").append(it.version).append('\n');
        sb.append("Loại: ").append(it.system ? (it.updatedSystem ? "Hệ thống (đã cập nhật)" : "Hệ thống") : "Bạn tự cài").append('\n');
        sb.append("Trạng thái: ").append(it.enabled ? "Đang bật" : "Đã tắt").append('\n');
        sb.append("Dung lượng APK: ").append(fmt(it.apkSize)).append('\n');
        if (it.totalSize >= 0) {
            sb.append("Tổng dung lượng: ").append(fmt(it.totalSize))
                    .append(" (dữ liệu ").append(fmt(it.dataSize)).append(", cache ").append(fmt(it.cacheSize)).append(")\n");
        }
        sb.append("RAM đang dùng: ").append(it.pssKb > 0 ? fmt(it.pssKb * 1024L) : "không chạy").append('\n');
        sb.append("Tự chạy khi bật máy: ").append(it.bootStart ? "Có" : "Không").append('\n');
        sb.append("Quyền truy cập: ").append(permissionCount(it.pkg)).append('\n');
        sb.append("Cập nhật lần cuối: ").append(android.text.format.DateFormat.getDateFormat(this).format(it.updateTime)).append("\n\n");
        sb.append("Gợi ý: ").append(levelText(it)).append('\n');
        if (it.level == LV_CRITICAL) sb.append("Tắt app này có thể làm máy lỗi, treo, hoặc mất sóng.\n");
        else if (it.level == LV_SYSTEM) sb.append("App hệ thống không có trong danh sách gợi ý. Chỉ tắt nếu bạn biết nó làm gì.\n");
        else if (it.system) sb.append("App hệ thống không gỡ được, nhưng có thể TẮT trong trang thông tin app. Bật lại bất cứ lúc nào.\n");
        info.setText(sb.toString());
        box.addView(info);

        final AlertDialog[] dlg = new AlertDialog[1];
        box.addView(actionBtn("✓ Giữ lại", new Runnable() { public void run() { setDecision(it, D_KEEP); dlg[0].dismiss(); } }));
        box.addView(actionBtn("✗ Không dùng", new Runnable() {
            public void run() {
                if (it.level == LV_CRITICAL) {
                    Toast.makeText(MainActivity.this, "App quan trọng, không nên tắt. Đã bỏ qua.", Toast.LENGTH_LONG).show();
                    return;
                }
                setDecision(it, D_REMOVE);
                dlg[0].dismiss();
            }
        }));
        box.addView(actionBtn("↺ Bỏ đánh dấu", new Runnable() { public void run() { setDecision(it, D_NONE); dlg[0].dismiss(); } }));
        box.addView(actionBtn("Mở trang thông tin app (Tắt / Buộc dừng / Xóa cache)", new Runnable() {
            public void run() { openAppInfo(it.pkg); dlg[0].dismiss(); }
        }));
        if (!it.system) box.addView(actionBtn("Gỡ cài đặt", new Runnable() {
            public void run() { uninstall(it.pkg); dlg[0].dismiss(); }
        }));
        final Intent launch = pm.getLaunchIntentForPackage(it.pkg);
        if (launch != null && it.enabled) box.addView(actionBtn("Mở app", new Runnable() {
            public void run() {
                try { startActivity(launch); } catch (Throwable ignored) { }
                dlg[0].dismiss();
            }
        }));

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        dlg[0] = new AlertDialog.Builder(this).setTitle(it.label).setView(sv)
                .setNegativeButton("Đóng", null).create();
        dlg[0].show();
    }

    Button actionBtn(String t, final Runnable r) {
        Button b = new Button(this);
        b.setText(t);
        b.setTextSize(14);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { r.run(); } });
        return b;
    }

    String permissionCount(String pkg) {
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
            int n = pi.requestedPermissions == null ? 0 : pi.requestedPermissions.length;
            return n + " quyền";
        } catch (Throwable t) {
            return "?";
        }
    }

    void openAppInfo(String pkg) {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + pkg));
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "Không mở được trang thông tin app.", Toast.LENGTH_SHORT).show();
        }
    }

    void uninstall(String pkg) {
        try {
            startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)));
        } catch (Throwable t) {
            openAppInfo(pkg);
        }
    }

    // ---------------- Tối ưu ----------------

    void freeRam() {
        final ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(before);
        int n = 0;
        for (AppItem it : all) {
            if (it.pssKb <= 0 || it.level == LV_CRITICAL || it.decision == D_KEEP) continue;
            try {
                am.killBackgroundProcesses(it.pkg);
                n++;
            } catch (Throwable ignored) { }
        }
        final int killed = n;
        handler.postDelayed(new Runnable() {
            public void run() {
                ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(after);
                long gain = after.availMem - before.availMem;
                Toast.makeText(MainActivity.this, "Đã dừng nền " + killed + " app. RAM trống: "
                        + fmt(before.availMem) + " → " + fmt(after.availMem)
                        + (gain > 0 ? " (+" + fmt(gain) + ")" : "")
                        + "\nApp tự chạy lại sẽ tốn RAM lại. Muốn chặn hẳn thì TẮT app đó.", Toast.LENGTH_LONG).show();
                reload();
            }
        }, 1500);
    }

    void clearCache() {
        final long before = freeStorage();
        try {
            Class<?> obs = Class.forName("android.content.pm.IPackageDataObserver");
            Method m = pm.getClass().getMethod("freeStorageAndNotify", long.class, obs);
            m.invoke(pm, Long.MAX_VALUE, null);
        } catch (Throwable t) {
            Toast.makeText(this, "Máy này không cho dọn cache tự động. Hãy vào Cài đặt > Bộ nhớ > Dữ liệu đã lưu đệm.", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Đang dọn cache...", Toast.LENGTH_SHORT).show();
        handler.postDelayed(new Runnable() {
            public void run() {
                long after = freeStorage();
                long gain = after - before;
                Toast.makeText(MainActivity.this, "Bộ nhớ trống: " + fmt(before) + " → " + fmt(after)
                        + (gain > 0 ? " (+" + fmt(gain) + ")" : ""), Toast.LENGTH_LONG).show();
                for (AppItem it : all) it.totalSize = -1;
                reload();
            }
        }, 3000);
    }

    // ---------------- Xử lý hàng loạt app "Không dùng" ----------------

    void startQueue() {
        queue = new ArrayList<AppItem>();
        for (AppItem it : all) if (it.decision == D_REMOVE && it.enabled) queue.add(it);
        if (queue.isEmpty()) {
            Toast.makeText(this, "Chưa có app nào được đánh dấu \"Không dùng\". Chạm vào một app để đánh dấu.", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Xử lý " + queue.size() + " app")
                .setMessage("Mình sẽ mở lần lượt từng app:\n\n• App bạn cài: hiện hộp thoại Gỡ cài đặt.\n"
                        + "• App hệ thống: mở trang thông tin, bạn bấm nút \"Tắt\" (Disable).\n\n"
                        + "Xong mỗi app, bấm nút Quay lại để chuyển sang app tiếp theo.")
                .setPositiveButton("Bắt đầu", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { queueIdx = -1; nextInQueue(); }
                })
                .setNegativeButton("Hủy", null).show();
    }

    void continueQueue() {
        if (queue == null || queueIdx < 0) return;
        if (queueIdx + 1 >= queue.size()) {
            int done = 0;
            for (AppItem q : queue) {
                AppItem now = byPkg.get(q.pkg);
                if (now == null || !now.enabled) done++;
            }
            new AlertDialog.Builder(this).setTitle("Xong")
                    .setMessage("Đã gỡ hoặc tắt " + done + "/" + queue.size() + " app.")
                    .setPositiveButton("OK", null).show();
            queue = null;
            queueIdx = -1;
            return;
        }
        AppItem next = queue.get(queueIdx + 1);
        new AlertDialog.Builder(this).setTitle("App tiếp theo (" + (queueIdx + 2) + "/" + queue.size() + ")")
                .setMessage(next.label + "\n" + next.pkg)
                .setPositiveButton("Tiếp tục", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { nextInQueue(); }
                })
                .setNeutralButton("Bỏ qua", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { queueIdx++; continueQueue(); }
                })
                .setNegativeButton("Dừng", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { queue = null; queueIdx = -1; }
                }).show();
    }

    void nextInQueue() {
        queueIdx++;
        if (queue == null || queueIdx >= queue.size()) { continueQueue(); return; }
        AppItem it = queue.get(queueIdx);
        queueWaitingReturn = true;
        if (it.system) {
            Toast.makeText(this, "Bấm \"Tắt\" rồi quay lại", Toast.LENGTH_LONG).show();
            openAppInfo(it.pkg);
        } else {
            uninstall(it.pkg);
        }
    }

    // ---------------- Xuất danh sách ----------------

    void exportReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("DANH SÁCH APP – ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append(" (Android ").append(Build.VERSION.RELEASE).append(")\n\n");
        List<AppItem> sorted = new ArrayList<AppItem>(all);
        Collections.sort(sorted, new Comparator<AppItem>() {
            public int compare(AppItem a, AppItem b) { return Long.signum(b.bestSize() - a.bestSize()); }
        });
        String[] heads = {"KHÔNG DÙNG", "GIỮ LẠI", "CHƯA QUYẾT ĐỊNH"};
        int[] ds = {D_REMOVE, D_KEEP, D_NONE};
        for (int k = 0; k < 3; k++) {
            sb.append("== ").append(heads[k]).append(" ==\n");
            for (AppItem it : sorted) {
                if (it.decision != ds[k]) continue;
                sb.append("- ").append(it.label).append(" | ").append(it.pkg).append(" | ")
                        .append(it.system ? "hệ thống" : "bạn cài").append(" | ").append(fmt(it.bestSize()));
                if (it.pssKb > 0) sb.append(" | RAM ").append(fmt(it.pssKb * 1024L));
                if (!it.enabled) sb.append(" | đã tắt");
                sb.append('\n');
            }
            sb.append('\n');
        }
        sb.append("== LỆNH ADB (chạy trên máy tính, điện thoại bật Gỡ lỗi USB) ==\n");
        sb.append("# Tắt app (bật lại được bằng: adb shell pm enable <gói>)\n");
        for (AppItem it : sorted) {
            if (it.decision != D_REMOVE || it.level == LV_CRITICAL) continue;
            sb.append("adb shell pm disable-user --user 0 ").append(it.pkg).append('\n');
        }
        final String text = sb.toString();
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Danh sách app", text));
        } catch (Throwable ignored) { }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Danh sách app " + Build.MODEL);
        send.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(send, "Gửi danh sách (đã chép vào bộ nhớ tạm)"));
        } catch (Throwable t) {
            Toast.makeText(this, "Đã chép danh sách vào bộ nhớ tạm.", Toast.LENGTH_LONG).show();
        }
    }
}
