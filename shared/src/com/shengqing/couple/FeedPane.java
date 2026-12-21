package com.shengqing.couple;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

public class FeedPane {

    final MainActivity a;
    final boolean ro;

    public FeedPane(MainActivity a, boolean ro) {
        this.a = a;
        this.ro = ro;
    }

    public View build() {
        Context c = a;
        ScrollView sv = new ScrollView(c);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.col(c);
        root.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 24));
        sv.addView(root);

        LinearLayout head = Ui.row(c);
        head.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 10));
        TextView title = Ui.tv(c, "时光", 23, Ui.TX, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(title);
        head.addView(Ui.tv(c, a.st.notes.size() + " 条", 11, Ui.SUB, false));
        root.addView(head);

        // 输入卡（管理端只读，不显示）
        if (!ro) {
        LinearLayout box = Ui.col(c);
        box.setBackground(Ui.box(c, Ui.CARD, 20));
        int p = Ui.dp(c, 14);
        box.setPadding(p, p, p, p);
        box.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 14));

        final EditText input = Ui.edit(c, "想对 TA 说点什么…", true);
        input.setText(a.draftNote);
        input.setSelection(a.draftNote.length());
        input.setMinLines(3);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int cn, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int cn) {
                a.draftNote = s.toString();
            }
            public void afterTextChanged(Editable s) {}
        });
        box.addView(input);

        if (a.pendingImg != null) {
            LinearLayout ir = Ui.row(c);
            ir.setPadding(0, Ui.dp(c, 10), 0, 0);
            ImageView iv = new ImageView(c);
            Bitmap bm = BitmapFactory.decodeByteArray(a.pendingImg, 0, a.pendingImg.length);
            iv.setImageBitmap(bm);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(c, 68), Ui.dp(c, 68));
            iv.setLayoutParams(ip);
            iv.setClipToOutline(false);
            ir.addView(iv);
            TextView x = Ui.chip(c, "× 移除", Ui.CARD2, Ui.SUB);
            LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(-2, -2);
            xp.setMargins(Ui.dp(c, 12), 0, 0, 0);
            x.setLayoutParams(xp);
            x.setOnClickListener(v -> {
                a.pendingImg = null;
                a.render();
            });
            ir.addView(x);
            box.addView(ir);
        }

        LinearLayout act = Ui.row(c);
        act.setPadding(0, Ui.dp(c, 12), 0, 0);
        TextView photo = Ui.ghost(c, "＋ 照片");
        photo.setOnClickListener(v -> a.pickImage());
        act.addView(photo);
        View spacer = new View(c);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        act.addView(spacer);
        TextView send = Ui.chip(c, "发送", Ui.ACC, 0xFF2A0F17);
        act.addView(send);
        box.addView(act);
        root.addView(box);

        send.setOnClickListener(v -> {
            String txt = input.getText().toString().trim();
            byte[] img = a.pendingImg;
            if (txt.length() == 0 && img == null) {
                a.toast("写一句，或者选张照片");
                return;
            }
            a.draftNote = "";
            a.pendingImg = null;
            a.emitNote(txt, img);
        });
        }

        // 列表
        if (a.st.notes.isEmpty()) {
            LinearLayout e = Ui.card(c);
            e.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 0));
            e.addView(Ui.tv(c, "这里会是你们的流水账：一句话、一张照片、一个下午。", 13, Ui.SUB, false));
            root.addView(e);
        }

        int limit = Math.min(40, a.st.notes.size());
        for (int i = 0; i < limit; i++) {
            root.addView(noteCard(c, a.st.notes.get(i)));
        }

        return sv;
    }

    private LinearLayout noteCard(Context c, Store.Ev ev) {
        LinearLayout card = Ui.col(c);
        card.setBackground(Ui.box(c, Ui.CARD, 20));
        int p = Ui.dp(c, 15);
        card.setPadding(p, p, p, p);
        card.setLayoutParams(Ui.lp(c, -1, -2, 18, 0, 18, 12));

        String dev = "";
        String txt = "";
        String img = "";
        try {
            JSONObject o = new JSONObject(ev.d);
            dev = o.optString("dev");
            txt = o.optString("x", "");
            img = o.optString("img", "");
        } catch (Exception ignored) {
        }

        LinearLayout top = Ui.row(c);
        TextView dot = Ui.tv(c, "●", 9, Ui.ACC, false);
        float hue = Math.abs(dev.hashCode()) % 360;
        dot.setTextColor(android.graphics.Color.HSVToColor(new float[]{hue, 0.45f, 1f}));
        top.addView(dot);
        TextView nm = Ui.tv(c, a.st.nameOf(dev), 12, Ui.TX, true);
        nm.setPadding(Ui.dp(c, 6), 0, 0, 0);
        nm.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(nm);
        top.addView(Ui.tv(c, Fmt.ago(ev.t) + " · " + Fmt.hm(ev.t), 9, 0xFF5B5266, false));
        card.addView(top);

        if (txt.length() > 0) {
            TextView body = Ui.tv(c, txt, 14, Ui.TX, false);
            body.setPadding(0, Ui.dp(c, 8), 0, 0);
            body.setTextIsSelectable(true);
            card.addView(body);
        }

        if (img.length() > 0) {
            ImageView iv = new ImageView(c);
            Bitmap bm = decode(ev.id, img);
            if (bm != null) {
                iv.setImageBitmap(bm);
                iv.setAdjustViewBounds(true);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, Ui.dp(c, 10), 0, 0);
                iv.setLayoutParams(lp);
                card.addView(iv);
            }
        }

        if (!ro) {
            card.setOnLongClickListener(v -> {
                confirmDelete(c, ev);
                return true;
            });
        }
        return card;
    }

    private Bitmap decode(String id, String b64) {
        Bitmap cached = a.imgCache.get(id);
        if (cached != null) return cached;
        try {
            byte[] raw = Base64.decode(b64, Base64.NO_WRAP);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            Bitmap bm = BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
            if (bm != null) a.imgCache.put(id, bm);
            return bm;
        } catch (Exception e) {
            return null;
        }
    }

    private void confirmDelete(Context c, Store.Ev ev) {
        AlertDialog.Builder b = new AlertDialog.Builder(c);
        b.setTitle("删掉这条记录？");
        b.setMessage("两个人那边都会一起消失。");
        b.setPositiveButton("删掉", (d, w) -> {
            try {
                JSONObject o = new JSONObject();
                o.put("id", ev.id);
                a.write("del", o);
                a.toast("已删除");
            } catch (Exception ignored) {
            }
        });
        b.setNegativeButton("留着", null);
        b.show();
    }
}
