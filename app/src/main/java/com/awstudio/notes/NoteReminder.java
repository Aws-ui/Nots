package com.awstudio.notes;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;

public class NoteReminder extends BroadcastReceiver {
    static final String ACTION="com.awstudio.notes.REMINDER";
    static PendingIntent pending(Context c,String id) {
        Intent i=new Intent(c,NoteReminder.class).setAction(ACTION).setData(android.net.Uri.parse("awnotes://reminder/"+android.net.Uri.encode(id)));
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c,String id,long when) {
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p=pending(c,id);a.cancel(p);
        if(when>System.currentTimeMillis())a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);
    }
    @Override public void onReceive(Context c,Intent i){
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())){
            try{
                JSONArray arr=new JSONArray(c.getSharedPreferences("aw_notes_v1",0).getString("notes","[]"));
                for(int x=0;x<arr.length();x++){JSONObject n=arr.getJSONObject(x);schedule(c,n.getString("id"),n.optLong("reminder",0));}
            }catch(Exception ignored){}
            return;
        }
        if(!ACTION.equals(i.getAction()))return;
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("note_reminders","Note reminders",NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b;
        if(Build.VERSION.SDK_INT>=26)b=new Notification.Builder(c,"note_reminders");else b=new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle("AW Notes reminder").setContentText("You have a note to review.").setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE);
        nm.notify(i.getDataString()==null?1:i.getDataString().hashCode(),b.build());
    }
}
