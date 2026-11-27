package es.sintonia.inicio;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A small rendering of the home layout in each palette, including both halves of automatic mode. */
final class ThemePreview extends View {
    private final String mode;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent;

    ThemePreview(Context context,String mode,int accent){
        super(context);
        this.mode=mode;
        this.accent=accent;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        int w=getWidth(),h=getHeight();
        if(mode.equals("Automático")){
            palette(c,w,h,true,false);
            c.save();
            c.clipRect(w*.5f,0,w,h);
            palette(c,w,h,false,false);
            c.restore();
        }else{
            palette(c,w,h,mode.equals("Claro"),mode.equals("OLED"));
        }
    }

    private void palette(Canvas c,int w,int h,boolean light,boolean oled){
        int bg=light?0xffe8e4db:oled?0xff000000:0xff252a2a;
        int rail=light?0xff343939:oled?0xff111313:0xff151919;
        int ink=light?0xff464b47:0xffd1d6d1;
        int soft=Design.mix(bg,ink,.35f);
        int color=Design.mix(accent,light?0xff42645f:0xffbbdfd5,light?.14f:.72f);
        c.drawColor(bg);
        float railW=w*.115f;
        box(c,0,0,railW,h,0,rail);
        float dot=Math.max(1,Math.min(h*.032f,railW*.16f));
        paint.setColor(0xffc9d2cc);
        for(int i=0;i<3;i++)c.drawCircle(railW*.5f,h*(.30f+i*.19f),dot,paint);
        float x=w*.18f,side=Math.min(h*.41f,w*.22f),y=h*.20f;
        box(c,x,y,x+side,y+side,side*.13f,color);
        float tx=x+side+w*.045f;
        box(c,tx,h*.29f,w*.65f,h*.37f,h*.028f,ink);
        box(c,tx,h*.43f,w*.60f,h*.48f,h*.02f,soft);
        float controlY=h*.76f,r=Math.min(w*.03f,h*.068f);
        paint.setColor(soft);
        c.drawCircle(w*.28f,controlY,r,paint);
        c.drawCircle(w*.57f,controlY,r,paint);
        box(c,w*.36f,controlY-r*1.2f,w*.49f,controlY+r*1.2f,r*1.2f,color);
        box(c,w*.71f,h*.1f,w*.716f,h*.9f,0,soft);
        for(int i=0;i<3;i++){
            float cy=h*(.22f+i*.24f);
            box(c,w*.76f,cy,w*.815f,cy+h*.12f,h*.018f,i==0?color:soft);
            box(c,w*.84f,cy+h*.035f,w*.94f,cy+h*.086f,h*.018f,soft);
        }
    }

    private void box(Canvas c,float x,float y,float right,float bottom,float radius,int color){
        paint.setColor(color);
        c.drawRoundRect(x,y,right,bottom,radius,radius,paint);
    }
}
