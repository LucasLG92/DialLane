package es.sintonia.qa;
import android.app.Instrumentation;
import android.os.Bundle;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.util.Xml;
import android.util.Base64;
import org.xmlpull.v1.XmlSerializer;
import java.io.ByteArrayOutputStream;
public final class Tree extends Instrumentation {
    private String volume;
    public void onCreate(Bundle args){super.onCreate(args);volume=args.getString("volume");start();}
    public void onStart(){
        Bundle res=new Bundle();
        try{
            if(volume!=null){
                android.media.AudioManager audio=getContext().getSystemService(android.media.AudioManager.class);
                audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC,Integer.parseInt(volume),0);
            }
            android.app.UiAutomation automation=getUiAutomation();
            AccessibilityNodeInfo node=null;
            for(int i=0;i<12 && node==null;i++){android.os.SystemClock.sleep(80);node=automation.getRootInActiveWindow();}
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            XmlSerializer xml=Xml.newSerializer();xml.setOutput(out,"UTF-8");
            if(node!=null)dump(node,xml);else xml.startTag(null,"empty").endTag(null,"empty");
            xml.flush();res.putString("tree",Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP));
        }catch(Exception issue){res.putString("error",issue.toString());}
        finish(-1,res);
    }
    static String str(CharSequence s){return s==null?"":s.toString();}
    static void dump(AccessibilityNodeInfo n,XmlSerializer w)throws Exception{
        w.startTag(null,"node");
        w.attribute(null,"text",str(n.getText()));w.attribute(null,"content-desc",str(n.getContentDescription()));
        w.attribute(null,"class",str(n.getClassName()));w.attribute(null,"enabled",""+n.isEnabled());
        w.attribute(null,"clickable",""+n.isClickable());w.attribute(null,"selected",""+n.isSelected());
        AccessibilityNodeInfo.RangeInfo range=n.getRangeInfo();
        if(range!=null)w.attribute(null,"range-current",Float.toString(range.getCurrent()));
        Rect r=new Rect();n.getBoundsInScreen(r);w.attribute(null,"bounds",r.toShortString());
        for(int j=0;j<n.getChildCount();j++){AccessibilityNodeInfo c=n.getChild(j);if(c!=null && c.isVisibleToUser())dump(c,w);}
        w.endTag(null,"node");
    }
}
