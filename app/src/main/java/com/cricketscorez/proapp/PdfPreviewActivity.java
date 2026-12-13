package com.cricketscorez.proapp;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;

/** অ্যাপের ভেতরে PDF দেখা (প্রতিটি পৃষ্ঠা ছবি হিসেবে) + Share। */
public class PdfPreviewActivity extends Activity {

    public static final String EXTRA_PATH = "pdf_path";
    public static final String EXTRA_TITLE = "pdf_title";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final String path = getIntent().getStringExtra(EXTRA_PATH);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (path == null) { finish(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#E2E8F0"));

        // header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackgroundResource(R.drawable.bg_header_light);
        hdr.setPadding(dp(12), dp(10), dp(14), dp(10));
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_ui_arrow_left);
        back.setColorFilter(Color.parseColor("#0F172A"));
        back.setBackgroundResource(R.drawable.bg_action_edit);
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setOnClickListener(v -> finish());
        hdr.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, dp(8), 0);
        TextView t = new TextView(this);
        t.setText("Preview");
        t.setTextSize(19);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextColor(Color.parseColor("#0F172A"));
        col.addView(t);
        TextView st = new TextView(this);
        st.setText(title == null ? "" : title);
        st.setTextSize(12);
        st.setTextColor(Color.parseColor("#64748B"));
        st.setSingleLine(true);
        st.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(st);
        hdr.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView share = new TextView(this);
        share.setText("Share");
        share.setTextSize(13);
        share.setTypeface(null, Typeface.BOLD);
        share.setTextColor(Color.WHITE);
        share.setGravity(Gravity.CENTER);
        share.setBackgroundResource(R.drawable.bg_btn_primary_pill);
        share.setPadding(dp(16), 0, dp(16), 0);
        UiIcons.setStart(share, R.drawable.ic_ui_share, Color.WHITE, 14, 6);
        share.setOnClickListener(v -> share(new File(path)));
        hdr.addView(share, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        root.addView(hdr);

        LinearLayout pages = new LinearLayout(this);
        pages.setOrientation(LinearLayout.VERTICAL);
        pages.setPadding(dp(10), dp(12), dp(10), dp(20));
        ScrollView sv = new ScrollView(this);
        sv.addView(pages);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        int width = getResources().getDisplayMetrics().widthPixels - dp(20);
        try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(new File(path), ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer r = new PdfRenderer(fd)) {
            for (int i = 0; i < r.getPageCount(); i++) {
                try (PdfRenderer.Page p = r.openPage(i)) {
                    int w = Math.min(width * 2, 1600);   // স্পষ্ট লেখার জন্য বড় করে আঁকা
                    int h = (int) (w * (p.getHeight() / (float) p.getWidth()));
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    bmp.eraseColor(Color.WHITE);
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    ImageView iv = new ImageView(this);
                    iv.setImageBitmap(bmp);
                    iv.setAdjustViewBounds(true);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    GradientDrawable sh = new GradientDrawable();
                    sh.setColor(Color.WHITE);
                    iv.setBackground(sh);
                    iv.setElevation(dp(2));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (i > 0) lp.topMargin = dp(12);
                    pages.addView(iv, lp);
                    TextView num = new TextView(this);
                    num.setText("Page " + (i + 1) + " of " + r.getPageCount());
                    num.setTextSize(11);
                    num.setTextColor(Color.parseColor("#64748B"));
                    num.setGravity(Gravity.CENTER);
                    num.setPadding(0, dp(6), 0, 0);
                    pages.addView(num, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't render PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void share(File f) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/pdf");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share schedule"));
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't share: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
