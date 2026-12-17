package com.googlefit.tester;
import android.app.*;
public class NotificationService extends Service {
 public android.os.IBinder onBind(android.content.Intent i){return null;}
 public void onCreate(){
 getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("test","Test",2));
 startForeground(12,new Notification.Builder(this,"test").setSmallIcon(android.R.drawable.ic_dialog_info).build());
 android.util.Log.i("DFTest","service started");
 }
 public void onDestroy(){android.util.Log.i("DFTest","service stopped");}
}
