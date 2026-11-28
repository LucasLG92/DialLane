package es.sintonia.inicio;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.*;
import android.net.*;
import android.net.wifi.WifiManager;
import android.os.Build;

final class DeviceState {
    final Context context;
    final Runnable connectivity, clock;
    final BroadcastReceiver receiver=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            String action = i.getAction();
            if (Intent.ACTION_TIME_TICK.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) clock.run();
            else connectivity.run();
        }
    };
    DeviceState(Context c,Runnable connectivity,Runnable clock){context=c;this.connectivity=connectivity;this.clock=clock;}
    void start(){
        IntentFilter f=new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
        f.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        f.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(Intent.ACTION_TIME_TICK);f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,f,Context.RECEIVER_EXPORTED);
        else context.registerReceiver(receiver,f);
    }
    void stop(){context.unregisterReceiver(receiver);}
    enum Wifi {
        OFF(R.string.ui_wifi_off,R.string.quick_off), IDLE(R.string.ui_wifi_idle,R.string.quick_no_network),
        LOCAL(R.string.ui_wifi_local,R.string.quick_local), ONLINE(R.string.ui_wifi_online,R.string.quick_online);
        final int label, shortLabel;
        Wifi(int label,int shortLabel){this.label=label;this.shortLabel=shortLabel;}
    }

    Wifi wifi(){
        WifiManager wifi=context.getApplicationContext().getSystemService(WifiManager.class);
        if(wifi==null || !wifi.isWifiEnabled())return Wifi.OFF;
        ConnectivityManager manager=context.getSystemService(ConnectivityManager.class);
        if(manager==null)return Wifi.IDLE;
        Wifi state=Wifi.IDLE;
        for(Network network:manager.getAllNetworks()){
            NetworkCapabilities c=manager.getNetworkCapabilities(network);
            if(c!=null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)){
                if(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))return Wifi.ONLINE;
                state=Wifi.LOCAL;
            }
        }
        return state;
    }
    Boolean bluetooth(){
        try{
            BluetoothManager m=context.getSystemService(BluetoothManager.class);
            BluetoothAdapter a=m==null?null:m.getAdapter();
            return a==null?null:a.isEnabled();
        }catch(SecurityException denied){return null;}
    }
}
