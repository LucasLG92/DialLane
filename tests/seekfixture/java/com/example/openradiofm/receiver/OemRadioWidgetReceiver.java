package com.example.openradiofm.receiver;

import android.content.*;
import com.example.openradiofm.service.RadioMediaService;

public class OemRadioWidgetReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(RadioMediaService.instance!=null)
            RadioMediaService.instance.seek("customize/radio/seek_up".equals(intent.getAction())?1:-1);
    }
}
