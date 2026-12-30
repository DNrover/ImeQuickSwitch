package com.imequickswitch.app;

import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private TextView currentImeText;
    private TextView permStatusBadge;
    private Button copyCmdBtn;
    private TextView sectionTitle;
    private LinearLayout imeListContainer;

    private List<ImeManagerHelper.ImeEntry> installedImes = new ArrayList<>();
    private List<String> selectedIds = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadData();
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private GradientDrawable roundedBox(int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) {
            d.setStroke(dp(1), strokeColor);
        }
        return d;
    }

    private void buildUi() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(getColor(R.color.bg_page));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(28));

        scrollView.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getInsets(WindowInsets.Type.statusBars()).top;
            int bottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            root.setPadding(dp(18), top + dp(18), dp(18), bottom + dp(28));
            return insets;
        });

        // Title
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(getColor(R.color.text_primary));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("在手机右上角下拉控制中心点击「切换输入法」圆形开关，即可按顺序快速轮流切换。");
        subtitle.setTextSize(13);
        subtitle.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(4);
        subLp.bottomMargin = dp(16);
        root.addView(subtitle, subLp);

        // Status Card
        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setBackground(roundedBox(getColor(R.color.bg_card), getColor(R.color.border_card), 16));
        statusCard.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout statusTop = new LinearLayout(this);
        statusTop.setOrientation(LinearLayout.HORIZONTAL);
        statusTop.setGravity(Gravity.CENTER_VERTICAL);

        currentImeText = new TextView(this);
        currentImeText.setTextSize(15);
        currentImeText.setTypeface(Typeface.DEFAULT_BOLD);
        currentImeText.setTextColor(getColor(R.color.text_primary));
        LinearLayout.LayoutParams curLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        statusTop.addView(currentImeText, curLp);

        permStatusBadge = new TextView(this);
        permStatusBadge.setTextSize(12);
        permStatusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        permStatusBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        statusTop.addView(permStatusBadge);
        statusCard.addView(statusTop);

        copyCmdBtn = createSecondaryButton("复制 ADB 授权命令");
        copyCmdBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("adb_grant", ImeManagerHelper.ADB_GRANT_CMD));
                Toast.makeText(this, "已复制 ADB 授权命令", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        copyLp.topMargin = dp(10);
        statusCard.addView(copyCmdBtn, copyLp);

        // Action Buttons Row
        LinearLayout actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(12);

        Button addTileBtn = createPrimaryButton("添加到控制中心");
        addTileBtn.setOnClickListener(v -> requestAddQsTile());
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1Lp.rightMargin = dp(8);
        actionsRow.addView(addTileBtn, b1Lp);

        Button testSwitchBtn = createSecondaryButton("立即切换一次");
        testSwitchBtn.setOnClickListener(v -> {
            ImeManagerHelper.SwitchResult res = ImeManagerHelper.switchToNextIme(this);
            Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show();
            reloadData();
        });
        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actionsRow.addView(testSwitchBtn, b2Lp);

        statusCard.addView(actionsRow, actLp);
        root.addView(statusCard);

        // Section Title
        sectionTitle = new TextView(this);
        sectionTitle.setTextSize(14);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secLp.topMargin = dp(20);
        secLp.bottomMargin = dp(10);
        root.addView(sectionTitle, secLp);

        // IME List Container
        imeListContainer = new LinearLayout(this);
        imeListContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(imeListContainer);

        // Footer Tip
        TextView tip = new TextView(this);
        tip.setText("使用提示：\n1. 勾选 2 个及以上输入法，可通过右侧 ↑ / ↓ 调整轮换顺序。\n2. 下拉右上角控制中心，点击「切换输入法」图标即可循环切换，长按图标可快速回到本页面。");
        tip.setTextSize(12);
        tip.setLineSpacing(dp(3), 1f);
        tip.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = dp(14);
        root.addView(tip, tipLp);

        scrollView.addView(root);
        setContentView(scrollView);
    }

    private Button createPrimaryButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(getColor(R.color.accent_text));
        btn.setBackground(roundedBox(getColor(R.color.accent), 0, 12));
        btn.setPadding(dp(12), dp(10), dp(12), dp(10));
        btn.setMinimumHeight(dp(42));
        btn.setStateListAnimator(null);
        return btn;
    }

    private Button createSecondaryButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(getColor(R.color.text_primary));
        btn.setBackground(roundedBox(getColor(R.color.chip_bg), getColor(R.color.border_card), 12));
        btn.setPadding(dp(12), dp(10), dp(12), dp(10));
        btn.setMinimumHeight(dp(42));
        btn.setStateListAnimator(null);
        return btn;
    }

    private void requestAddQsTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            StatusBarManager sbm = getSystemService(StatusBarManager.class);
            if (sbm != null) {
                sbm.requestAddTileService(
                        new ComponentName(this, ImeSwitchTileService.class),
                        getString(R.string.tile_label),
                        Icon.createWithResource(this, R.drawable.ic_qs_ime),
                        getMainExecutor(),
                        resultCode -> {
                            String msg;
                            if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                                msg = "已添加到控制中心！";
                            } else if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                                msg = "控制中心中已存在「切换输入法」开关";
                            } else {
                                msg = "请在右上角下拉控制中心 → 点击编辑图标手动添加「切换输入法」";
                            }
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                        });
                return;
            }
        }
        Toast.makeText(this, "请在右上角下拉控制中心 → 点击编辑图标手动添加「切换输入法」", Toast.LENGTH_LONG).show();
    }

    private void reloadData() {
        installedImes = ImeManagerHelper.getInstalledImes(this);
        selectedIds = new ArrayList<>(ImeManagerHelper.getSelectedImeIds(this));
        String currentId = ImeManagerHelper.getCurrentImeId(this);
        boolean hasPerm = ImeManagerHelper.hasWriteSecureSettings(this);

        currentImeText.setText("当前输入法：" + ImeManagerHelper.getImeDisplayName(this, currentId));

        if (hasPerm) {
            permStatusBadge.setText("已授权");
            permStatusBadge.setTextColor(getColor(R.color.status_ok_text));
            permStatusBadge.setBackground(roundedBox(getColor(R.color.status_ok_bg), 0, 999));
            copyCmdBtn.setVisibility(View.GONE);
        } else {
            permStatusBadge.setText("未授权");
            permStatusBadge.setTextColor(getColor(R.color.status_warn_text));
            permStatusBadge.setBackground(roundedBox(getColor(R.color.status_warn_bg), 0, 999));
            copyCmdBtn.setVisibility(View.VISIBLE);
        }

        sectionTitle.setText("轮流切换的输入法（已选 " + selectedIds.size() + " 个，按顺序循环）");
        renderImeList(currentId);
        ImeManagerHelper.requestTileRefresh(this);
    }

    private void renderImeList(String currentId) {
        imeListContainer.removeAllViews();
        Map<String, ImeManagerHelper.ImeEntry> byId = new HashMap<>();
        for (ImeManagerHelper.ImeEntry e : installedImes) {
            byId.put(e.id, e);
        }

        // First render selected IMEs in exact rotation order
        for (int i = 0; i < selectedIds.size(); i++) {
            ImeManagerHelper.ImeEntry entry = byId.get(selectedIds.get(i));
            if (entry != null) {
                imeListContainer.addView(createImeRow(entry, true, i, currentId));
            }
        }

        // Then render unselected installed IMEs
        for (ImeManagerHelper.ImeEntry entry : installedImes) {
            if (!selectedIds.contains(entry.id)) {
                imeListContainer.addView(createImeRow(entry, false, -1, currentId));
            }
        }
    }

    private View createImeRow(ImeManagerHelper.ImeEntry entry, boolean selected, int orderIndex, String currentId) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(roundedBox(
                selected ? getColor(R.color.bg_card_selected) : getColor(R.color.bg_card),
                selected ? getColor(R.color.border_selected) : getColor(R.color.border_card),
                14));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        card.setLayoutParams(cardLp);

        CheckBox cb = new CheckBox(this);
        cb.setChecked(selected);
        cb.setClickable(false);
        cb.setFocusable(false);
        card.addView(cb);

        ImageView iconView = new ImageView(this);
        if (entry.icon != null) {
            iconView.setImageDrawable(entry.icon);
        }
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        iconLp.leftMargin = dp(6);
        iconLp.rightMargin = dp(12);
        card.addView(iconView, iconLp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);

        TextView nameTv = new TextView(this);
        String prefix = selected ? ("#" + (orderIndex + 1) + "  ") : "";
        nameTv.setText(prefix + entry.label);
        nameTv.setTextSize(15);
        nameTv.setTypeface(Typeface.DEFAULT_BOLD);
        nameTv.setTextColor(getColor(R.color.text_primary));
        nameTv.setSingleLine(true);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(nameTv);

        TextView metaTv = new TextView(this);
        boolean isCurrent = entry.id.equals(currentId);
        String statusStr = isCurrent ? "当前使用" : (entry.enabled ? "已启用" : "未启用（切换时自动启用）");
        metaTv.setText(statusStr + " · " + entry.packageName);
        metaTv.setTextSize(12);
        metaTv.setTextColor(isCurrent ? getColor(R.color.accent) : getColor(R.color.text_secondary));
        metaTv.setSingleLine(true);
        metaTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(metaTv);

        card.addView(textCol, colLp);

        if (selected && selectedIds.size() > 1) {
            LinearLayout moveBox = new LinearLayout(this);
            moveBox.setOrientation(LinearLayout.HORIZONTAL);

            if (orderIndex > 0) {
                TextView upBtn = createOrderBtn("↑");
                upBtn.setOnClickListener(v -> moveSelected(orderIndex, orderIndex - 1));
                moveBox.addView(upBtn);
            }
            if (orderIndex < selectedIds.size() - 1) {
                TextView downBtn = createOrderBtn("↓");
                downBtn.setOnClickListener(v -> moveSelected(orderIndex, orderIndex + 1));
                moveBox.addView(downBtn);
            }
            card.addView(moveBox);
        }

        card.setOnClickListener(v -> toggleIme(entry.id));
        return card;
    }

    private TextView createOrderBtn(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(16);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(getColor(R.color.text_primary));
        tv.setBackground(roundedBox(getColor(R.color.chip_bg), getColor(R.color.border_card), 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32));
        lp.leftMargin = dp(4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void toggleIme(String imeId) {
        if (selectedIds.contains(imeId)) {
            selectedIds.remove(imeId);
        } else {
            selectedIds.add(imeId);
        }
        ImeManagerHelper.saveSelectedImeIds(this, selectedIds);
        reloadData();
    }

    private void moveSelected(int from, int to) {
        if (from < 0 || to < 0 || from >= selectedIds.size() || to >= selectedIds.size()) return;
        String id = selectedIds.remove(from);
        selectedIds.add(to, id);
        ImeManagerHelper.saveSelectedImeIds(this, selectedIds);
        reloadData();
    }
}
