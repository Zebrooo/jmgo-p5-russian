package org.jmgo.remote;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

/** The QR link for the phone, or the reason the remote is not available right now. */
public final class PhoneRemoteActivity extends Activity {
    private static final int QR_SIZE = 480;

    private ImageView qrView;
    private TextView titleView;
    private TextView detailView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.rgb(16, 20, 24));
        root.setPadding(64, 40, 64, 40);

        titleView = text(34, Color.WHITE);
        qrView = new ImageView(this);
        detailView = text(22, Color.rgb(170, 184, 199));

        LinearLayout.LayoutParams wrap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wrap.setMargins(0, 16, 0, 16);
        root.addView(titleView, wrap);
        root.addView(qrView, new LinearLayout.LayoutParams(QR_SIZE, QR_SIZE));
        root.addView(detailView, wrap);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        String url = RemoteSettings.url(this);
        if (!PhoneRemoteHost.isRunning()) {
            show("Пульт с телефона не запущен",
                    "Он работает внутри сервиса «Русский голосовой ввод».\n"
                            + "Перезагрузите проектор; если не поможет — сервис выключен.", null);
        } else if (url == null) {
            show("Нет подключения к Wi-Fi",
                    "Подключите проектор к домашней сети и откройте этот экран снова.", null);
        } else {
            show("Наведите камеру телефона на код",
                    "Телефон должен быть в той же сети Wi-Fi.\n" + url, url);
        }
    }

    private void show(String title, String detail, String url) {
        titleView.setText(title);
        detailView.setText(detail);
        Bitmap code = url == null ? null : qr(url);
        qrView.setImageBitmap(code);
        qrView.setVisibility(code == null ? View.GONE : View.VISIBLE);
    }

    private TextView text(int sizeSp, int color) {
        TextView view = new TextView(this);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private static Bitmap qr(String content) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, QR_SIZE, QR_SIZE);
            int[] pixels = new int[QR_SIZE * QR_SIZE];
            for (int y = 0; y < QR_SIZE; y++) {
                for (int x = 0; x < QR_SIZE; x++) {
                    pixels[y * QR_SIZE + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
            return Bitmap.createBitmap(pixels, QR_SIZE, QR_SIZE, Bitmap.Config.RGB_565);
        } catch (WriterException e) {
            return null;
        }
    }
}
