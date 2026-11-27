package es.sintonia.inicio;

import android.content.*;
import android.content.pm.PackageManager;
import android.os.IBinder;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/** Optional car-library integration. Ordinary Android radios only use their installed applications. */
final class Vehicle {
    private final Context context;
    private final Runnable update;
    private Object car, restrictions, projection, listener;
    boolean restricted, restrictionKnown, projectionKnown;
    String provider;
    int state;
    Vehicle(Context c,Runnable callback){context=c;update=callback;}
    void start(){
        if(!context.getPackageManager().hasSystemFeature("android.hardware.type.automotive"))return;
        try {
            Class<?> api=Class.forName("android.car.Car");
            ServiceConnection connection=new ServiceConnection(){
                public void onServiceConnected(ComponentName name,IBinder binder){attach();}
                public void onServiceDisconnected(ComponentName name){clear();}
            };
            car=api.getMethod("createCar",Context.class,ServiceConnection.class).invoke(null,context,connection);
            if(car!=null)car.getClass().getMethod("connect").invoke(car);
        }catch(ReflectiveOperationException|RuntimeException ignored){clear();}
    }
    private Object proxy(Class<?> type,java.lang.reflect.InvocationHandler handler){
        return Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(obj,method,args)->{
            if(method.getDeclaringClass()==Object.class){
                if(method.getName().equals("hashCode"))return System.identityHashCode(obj);
                if(method.getName().equals("equals"))return obj==args[0];
                return type.getSimpleName();
            }
            return handler.invoke(obj,method,args);
        });
    }
    private void attach(){
        if(car==null)return;
        try {
            restrictions=car.getClass().getMethod("getCarManager",String.class).invoke(car,"uxrestriction");
            if(restrictions!=null){
                Class<?> type=Class.forName("android.car.drivingstate.CarUxRestrictionsManager$OnUxRestrictionsChangedListener");
                Object cb=proxy(type,(o,m,args)->{if(car!=null)setRestriction(args[0]);return null;});
                restrictions.getClass().getMethod("registerListener",type).invoke(restrictions,cb);
                setRestriction(restrictions.getClass().getMethod("getCurrentCarUxRestrictions").invoke(restrictions));
            }
        }catch(ReflectiveOperationException|RuntimeException ignored){}
        if(context.checkSelfPermission("android.car.permission.ACCESS_CAR_PROJECTION_STATUS")!=PackageManager.PERMISSION_GRANTED)return;
        try {
            projection=car.getClass().getMethod("getCarManager",String.class).invoke(car,"projection");
            if(projection==null)return;
            Class<?> type=Class.forName("android.car.CarProjectionManager$ProjectionStatusListener");
            listener=proxy(type,(o,m,a)->{
                if(car==null)return null;
                state=(Integer)a[0]; provider=(String)a[1];
                if(provider==null && a[2] instanceof java.util.List){
                    for(Object detail:(java.util.List<?>)a[2]){
                        if(((Integer)detail.getClass().getMethod("getState").invoke(detail))==state && state!=0){
                            String pkg=(String)detail.getClass().getMethod("getPackageName").invoke(detail);
                            if(provider!=null && !provider.equals(pkg)){provider=null;break;}
                            provider=pkg;
                        }
                    }
                }
                projectionKnown=true; update.run();return null;
            });
            projection.getClass().getMethod("registerProjectionStatusListener",type).invoke(projection,listener);
        }catch(ReflectiveOperationException|RuntimeException ignored){projectionKnown=false;}
    }
    private void setRestriction(Object value)throws ReflectiveOperationException{
        if(value==null)return;
        restricted=(Boolean)value.getClass().getMethod("isRequiresDistractionOptimization").invoke(value);
        restrictionKnown=true;update.run();
    }
    void stop(){
        try{if(restrictions!=null)restrictions.getClass().getMethod("unregisterListener").invoke(restrictions);}
        catch(ReflectiveOperationException|RuntimeException ignored){}
        try{if(projection!=null && listener!=null)for(Method m:projection.getClass().getMethods())
            if(m.getName().equals("unregisterProjectionStatusListener")){m.invoke(projection,listener);break;}}
        catch(ReflectiveOperationException|RuntimeException ignored){}
        try{if(car!=null)car.getClass().getMethod("disconnect").invoke(car);}
        catch(ReflectiveOperationException|RuntimeException ignored){}
        car=null;restrictions=null;projection=null;listener=null;clear();
    }
    private void clear(){projectionKnown=false;restrictionKnown=false;restricted=false;provider=null;state=0;update.run();}
}
