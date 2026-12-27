import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// 16 px atlas sprites. Seared brick is supplied by the installed TConstruct resource pack.
public class Textures {
    static BufferedImage tile;
    static File output;
    static void rect(int x,int y,int w,int h,int color) {
        for(int i=x;i<x+w;i++) for(int j=y;j<y+h;j++) tile.setRGB(i,j,color);
    }
    static void save(String name) throws Exception {
        ImageIO.write(tile,"png",new File(output,name+".png"));
    }
    public static void main(String[] args) throws Exception {
        output = new File(args[0]);
        output.mkdirs();
        tile = new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<16;y+=8) {
            rect(0,y,16,8,0x35323e);
            rect(0,y,16,1,0xe7e5df);
            rect(0,y+1,16,5,0xa6a7b2);
            rect(0,y+1,16,1,0xcacbd0);
            rect(0,y+5,16,2,0x747782);
            for(int x:new int[]{1,13}) {
                rect(x,y+2,2,3,0x51525f);
                rect(x,y+2,1,1,0xe5e5e9);
            }
            rect(7,y,2,8,0x595665);
            rect(8,y+1,1,6,0x858695);
        }
        save("steel");
        int[][] palettes = {
          {0x251f29,0x40394a,0x51485e,0x746777},
          {0x20134b,0x51319b,0x9875fa,0xd3cdff},
          {0x8c1f11,0xe35313,0xffac20,0xffed86},
          {0x521535,0xad2044,0xfa5554,0xffbd83},
          {0x633023,0xb85a30,0xed9746,0xffcf78}};
        for(int i=0;i<palettes.length;i++) {
            int[] p=palettes[i];
            for(int y=0;y<16;y++) for(int x=0;x<16;x++) {
                int band=(y+((x/3)%2))%6;
                rect(x,y,1,1,p[band==0 ? 0 : band==1 || band==5 ? 1 : band==2 ? 3 : 2]);
            }
            save(new String[]{"cold","fluix","molten","warning","copper"}[i]);
        }
    }
}
