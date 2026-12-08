package com.nothinglauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

public class DotClockView extends View {
    static final String[][] F = {
        {"01110","10001","10011","10101","11001","10001","01110"},
        {"00100","01100","00100","00100","00100","00100","01110"},
        {"01110","10001","00001","00010","00100","01000","11111"},
        {"11110","00001","00001","01110","00001","00001","11110"},
        {"00010","00110","01010","10010","11111","00010","00010"},
        {"11111","10000","11110","00001","00001","10001","01110"},
        {"00110","01000","10000","11110","10001","10001","01110"},
        {"11111","00001","00010","00100","01000","01000","01000"},
        {"01110","10001","10001","01110","10001","10001","01110"},
        {"01110","10001","10001","01111","00001","00010","01100"}
    };

    int[] d = new int[4];
    Paint on = new Paint(Paint.ANTI_ALIAS_FLAG);
    Paint red = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DotClockView(Context c) {
        super(c);
        on.setColor(0xFFF2F2F2);
        red.setColor(0xFFD71921);
    }

    public void setTime(int h, int m) {
        d[0] = h / 10; d[1] = h % 10; d[2] = m / 10; d[3] = m % 10;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cell = Math.min(getWidth() / 11f, getHeight() / 17f);
        float s = cell * 0.82f;
        for (int r = 0; r < 2; r++) {
            for (int k = 0; k < 2; k++) {
                int idx = r * 2 + k;
                int x0 = k * 6;
                int y0 = r * 10;
                for (int y = 0; y < 7; y++) {
                    for (int x = 0; x < 5; x++) {
                        if (F[d[idx]][y].charAt(x) == '1') {
                            float l = (x0 + x) * cell;
                            float t = (y0 + y) * cell;
                            c.drawRect(l, t, l + s, t + s, on);
                        }
                    }
                }
            }
        }
        c.drawRect(4 * cell, 8 * cell, 4 * cell + s, 8 * cell + s, red);
        c.drawRect(6 * cell, 8 * cell, 6 * cell + s, 8 * cell + s, red);
    }
}
