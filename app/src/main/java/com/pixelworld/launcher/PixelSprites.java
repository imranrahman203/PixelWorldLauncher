package com.pixelworld.launcher;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

public final class PixelSprites {
    public static final String[] HERO_IDLE = {
            "...RRRRR....",
            "..RRRRRRRRR.",
            "..BBSSKSK...",
            ".BSBSSSSSS..",
            ".BSBBSSKKK..",
            "..BBSSSSS...",
            "...RRBRRR...",
            "..RRRBRRBR..",
            ".RRRRBBBBBR.",
            ".SSBRBYBYBS.",
            ".SSBBBBBBBS.",
            "...BBB.BBB..",
            "..BBB...BBB.",
            ".BBBB...BBBB"
    };

    public static final String[] HERO_RUN1 = {
            "...RRRRR....",
            "..RRRRRRRRR.",
            "..BBSSKSK...",
            ".BSBSSSSSS..",
            ".BSBBSSKKK..",
            "..BBSSSSS...",
            "..RRRBRRR...",
            ".SSRRBRRBS..",
            "..RRRBBBBBR.",
            "...BBBYBYB..",
            "..BBBBBBBBB.",
            ".BBBB...BBB.",
            ".BBB.....BB.",
            "............"
    };

    public static final String[] HERO_RUN2 = {
            "...RRRRR....",
            "..RRRRRRRRR.",
            "..BBSSKSK...",
            ".BSBSSSSSS..",
            ".BSBBSSKKK..",
            "..BBSSSSS...",
            "...RRBRRRS..",
            "..RRRBRRBS..",
            "..RRRBBBB...",
            "...BBBYBY...",
            "...BBBBBB...",
            "...BBB.BB...",
            "...BB..BBB..",
            "..BBB...BBB."
    };

    public static final String[] HERO_JUMP = {
            "..........SS",
            "...RRRRR..SS",
            "..RRRRRRRRR.",
            "..BBSSKSK...",
            ".BSBSSSSSS..",
            ".BSBBSSKKK..",
            "..RRRBRRR...",
            ".SSRRBBBBBR.",
            "...RBBYBYB..",
            "..BBBBBBBB..",
            ".BBBB..BBBB.",
            ".BBB....BBB.",
            "............",
            "............"
    };

    public static final String[] HEART = {
            ".rr.rr.",
            "rrrrwrr",
            "rrrrrrr",
            "rrrrrrr",
            ".rrrrr.",
            "..rrr..",
            "...r..."
    };

    public static final String[] MUSHROOM_1UP = {
            "..GGGGGG..",
            ".GGWWGGWW.",
            "GGWWWWGGWW",
            "GWWGGGGWWG",
            "GGGGGGGGGG",
            "..SSSSSS..",
            "..SKSSKS..",
            "..SSSSSS..",
            "...SSSS..."
    };

    public static final String[] STAR = {
            "....Y....",
            "....Y....",
            "...YYY...",
            "YYYYYYYYY",
            ".YYKYKYY.",
            "..YYYYY..",
            ".YY...YY.",
            "YY.....YY"
    };

    public static final int COL_BLUE = Color.parseColor("#1F4FB8");
    public static final int COL_SKIN = Color.parseColor("#F7C28E");
    public static final int COL_DARK = Color.parseColor("#2B1B12");
    public static final int COL_GOLD = Color.parseColor("#FBD000");

    public static void drawHero(Canvas c, Paint p, String[] grid, float x, float y, float scale, boolean flipX, int tunicColor) {
        int rows = grid.length;
        int cols = grid[0].length();
        for (int r = 0; r < rows; r++) {
            String row = grid[r];
            for (int col = 0; col < cols; col++) {
                char ch = row.charAt(col);
                int color = 0;
                switch (ch) {
                    case 'R': color = tunicColor; break;
                    case 'B': color = COL_BLUE; break;
                    case 'S': color = COL_SKIN; break;
                    case 'K': color = COL_DARK; break;
                    case 'Y': color = COL_GOLD; break;
                    default: continue;
                }
                int dc = flipX ? (cols - 1 - col) : col;
                p.setColor(color);
                float px = x + dc * scale;
                float py = y + r * scale;
                c.drawRect(px, py, px + scale, py + scale, p);
            }
        }
    }

    public static void drawHeart(Canvas c, Paint p, float x, float y, float scale, boolean filled) {
        int fill = filled ? Color.parseColor("#FF3B5C") : Color.parseColor("#66404A");
        int hi = Color.parseColor("#FFD6DE");
        for (int r = 0; r < HEART.length; r++) {
            String row = HEART[r];
            for (int col = 0; col < row.length(); col++) {
                char ch = row.charAt(col);
                if (ch == '.') continue;
                p.setColor(ch == 'w' && filled ? hi : fill);
                c.drawRect(x + col * scale, y + r * scale, x + (col + 1) * scale, y + (r + 1) * scale, p);
            }
        }
    }

    public static void drawMushroom(Canvas c, Paint p, float x, float y, float scale) {
        for (int r = 0; r < MUSHROOM_1UP.length; r++) {
            String row = MUSHROOM_1UP[r];
            for (int col = 0; col < row.length(); col++) {
                char ch = row.charAt(col);
                int color;
                switch (ch) {
                    case 'G': color = Color.parseColor("#2CC93A"); break;
                    case 'W': color = Color.WHITE; break;
                    case 'S': color = Color.parseColor("#F7D4A8"); break;
                    case 'K': color = Color.parseColor("#111111"); break;
                    default: continue;
                }
                p.setColor(color);
                c.drawRect(x + col * scale, y + r * scale, x + (col + 1) * scale, y + (r + 1) * scale, p);
            }
        }
    }

    public static void drawStar(Canvas c, Paint p, float x, float y, float scale, boolean flash) {
        int body = flash ? Color.parseColor("#FFF7A8") : Color.parseColor("#FBD000");
        int eye = Color.parseColor("#111111");
        for (int r = 0; r < STAR.length; r++) {
            String row = STAR[r];
            for (int col = 0; col < row.length(); col++) {
                char ch = row.charAt(col);
                if (ch == '.') continue;
                p.setColor(ch == 'K' ? eye : body);
                c.drawRect(x + col * scale, y + r * scale, x + (col + 1) * scale, y + (r + 1) * scale, p);
            }
        }
    }
}
