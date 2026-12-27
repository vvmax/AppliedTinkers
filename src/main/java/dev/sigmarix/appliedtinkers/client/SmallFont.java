package dev.sigmarix.appliedtinkers.client;

import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

/** Small Russian GUI labels for the 1x scale where vanilla halves Unicode sprites. */
final class SmallFont {
    private static final String LETTERS="АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ0123456789 /%–-XME";
    // Seven rows, five bits per row. Render whole labels in a single batch.
    private static final String[] ROWS={
        "0e11111f111111","1f10101e11111e","1e11111e11111e","1f101010101010",
        "07090909091f11","1f10101e10101f","0a001f101e101f","1515150e151515",
        "1e01010e01011e","11111315191111","0a041113151911","11121418141211",
        "07090909090911","111b1515111111","1111111f111111","0e11111111110e",
        "1f111111111111","1e11111e101010","0f10101010100f","1f040404040404",
        "1111110f01010e","040e1515150e04","11110a040a1111","12121212121f01",
        "1111110f010101","1515151515151f","15151515151f01","1810080e09090e",
        "1111111d15151d","1010101e11111e","1e01010f01011e","1215151d151512",
        "0f11110f050911","0e11131519110e","040c040404040e","0e11010204081f",
        "1e01010e01011e","02060a121f0202","1f10101e01011e","0e10101e11110e",
        "1f010204080808","0e11110e11110e","0e11110f01010e","00000000000000",
        "01010204081010","19190204081313","0000001f000000","0000000e000000",
        "11110a040a1111","111b1515111111","1f10101e10101f"
    };
    static boolean supports(String text) {
        for (int i=0;i<text.length();i++) if (LETTERS.indexOf(Character.toUpperCase(text.charAt(i)))<0) return false;
        return text.length()<=27;
    }
    static void draw(String text,int x,int y,int color) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        Tessellator t=Tessellator.instance;
        t.startDrawingQuads();
        t.setColorOpaque_I(color);
        for (int i=0; i<text.length(); i++) {
            String glyph=ROWS[LETTERS.indexOf(Character.toUpperCase(text.charAt(i)))];
            for (int row=0; row<7; row++) {
                int bits=16*Character.digit(glyph.charAt(row*2),16)+Character.digit(glyph.charAt(row*2+1),16);
                for (int col=0; col<5; col++) if ((bits & (16>>col))!=0) {
                    int a=x+6*i+col, b=y+row;
                    t.addVertex(a,b+1,0); t.addVertex(a+1,b+1,0);
                    t.addVertex(a+1,b,0); t.addVertex(a,b,0);
                }
            }
        }
        t.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1,1,1,1);
    }
}
