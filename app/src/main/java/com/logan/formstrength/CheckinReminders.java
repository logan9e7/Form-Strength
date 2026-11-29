package com.logan.formstrength;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.*;
import org.json.*;

/** Optional local-time daily check-ins, independent from water/movement reminders. */
final class CheckinReminders {
    static final String[] SLOTS={"morning","evening","night"};
    private static final String[] TIMES={"07:30","18:00","21:00"};
    private static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("checkin_schedule",Context.MODE_PRIVATE);}
    static int index(String kind){for(int i=0;i<SLOTS.length;i++)if(("checkin_"+SLOTS[i]).equals(kind))return i;throw new IllegalArgumentException("Unknown check-in.");}
    static JSONObject config(Context c){try{JSONObject d=new JSONObject();for(int i=0;i<SLOTS.length;i++)d.put(SLOTS[i],new JSONObject().put("enabled",prefs(c).getBoolean(SLOTS[i],false)).put("time",prefs(c).getString(SLOTS[i]+"Time",TIMES[i])));return d;}catch(JSONException e){throw new IllegalStateException(e);}}
    static boolean anyEnabled(Context c){for(String slot:SLOTS)if(prefs(c).getBoolean(slot,false))return true;return false;}
    static JSONObject validate(String raw)throws JSONException{
        LocalStore.require(raw!=null&&raw.length()<=1000,"Invalid schedule.");JSONObject input=new JSONObject(raw),out=new JSONObject();
        for(String slot:SLOTS){JSONObject d=input.getJSONObject(slot);String time=LocalStore.text(d,"time",5,true);LocalStore.require(time.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]"),"Use a valid local time.");LocalStore.require(d.get("enabled") instanceof Boolean,"Choose whether the reminder is on.");out.put(slot,new JSONObject().put("enabled",d.getBoolean("enabled")).put("time",time));}return out;
    }
    static void configure(Context c,String raw)throws JSONException{JSONObject d=validate(raw);android.content.SharedPreferences.Editor edit=prefs(c).edit();for(String slot:SLOTS){JSONObject v=d.getJSONObject(slot);edit.putBoolean(slot,v.getBoolean("enabled")).putString(slot+"Time",v.getString("time"));}if(!edit.commit())throw new IllegalStateException("Could not save the schedule.");reschedule(c);}
    static long nextTime(String time,long now,ZoneId zone){ZonedDateTime current=Instant.ofEpochMilli(now).atZone(zone),candidate=current.toLocalDate().atTime(LocalTime.parse(time)).atZone(zone);if(candidate.toInstant().toEpochMilli()<=now)candidate=current.toLocalDate().plusDays(1).atTime(LocalTime.parse(time)).atZone(zone);return candidate.toInstant().toEpochMilli();}
    private static PendingIntent alarm(Context c,String kind,boolean snooze){return PendingIntent.getBroadcast(c,(snooze?1800:1600)+index(kind),new Intent(c,ReminderReceiver.class).setAction(ReminderScheduler.ALARM).putExtra("kind",kind),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void reschedule(Context c){for(String slot:SLOTS)schedule(c,"checkin_"+slot);}
    static void schedule(Context c,String kind){int i=index(kind);AlarmManager a=c.getSystemService(AlarmManager.class);if(a==null)return;a.cancel(alarm(c,kind,false));if(prefs(c).getBoolean(SLOTS[i],false))a.setWindow(AlarmManager.RTC_WAKEUP,nextTime(prefs(c).getString(SLOTS[i]+"Time",TIMES[i]),System.currentTimeMillis(),ZoneId.systemDefault()),15*60*1000L,alarm(c,kind,false));else{a.cancel(alarm(c,kind,true));NotificationManager m=c.getSystemService(NotificationManager.class);if(m!=null)m.cancel(1700+i);}}
    static void snooze(Context c,String kind){int i=index(kind);if(!prefs(c).getBoolean(SLOTS[i],false))return;AlarmManager a=c.getSystemService(AlarmManager.class);if(a!=null)a.setWindow(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+15*60*1000L,5*60*1000L,alarm(c,kind,true));NotificationManager m=c.getSystemService(NotificationManager.class);if(m!=null)m.cancel(1700+i);}
    static void deliver(Context c,String kind)throws JSONException{
        int i=index(kind);String slot=SLOTS[i];if(!prefs(c).getBoolean(slot,false))return;NotificationManager m=c.getSystemService(NotificationManager.class);if(m==null||!m.areNotificationsEnabled()||(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED))return;
        String today=LocalDate.now().toString();try(LocalStore store=new LocalStore(c)){JSONArray logs=store.request("/api/logs","GET","").getJSONArray("logs");for(int n=0;n<logs.length();n++){JSONObject log=logs.getJSONObject(n);if(today.equals(log.optString("day"))&&log.optJSONObject("checkinSlots")!=null&&log.getJSONObject("checkinSlots").optBoolean(slot,false))return;}}
        NotificationChannel channel=new NotificationChannel("fs_checkins","Daily check-ins",NotificationManager.IMPORTANCE_DEFAULT);channel.setDescription("Optional morning, evening and night review. Follows system Do Not Disturb.");m.createNotificationChannel(channel);
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("openCheckin",true);
        PendingIntent content=PendingIntent.getActivity(c,1900+i,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent snooze=PendingIntent.getBroadcast(c,2000+i,new Intent(c,ReminderReceiver.class).setAction(ReminderScheduler.ALARM).putExtra("kind",kind).putExtra("snoozeCheckin",true),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=new Notification.Builder(c,"fs_checkins").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(slot.substring(0,1).toUpperCase()+slot.substring(1)+" check-in").setContentText("Review today’s habits and measurements when it suits you.").setContentIntent(content).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(null,"Snooze 15 min",snooze).build());
        try{m.notify(1700+i,b.build());}catch(SecurityException ignored){}
    }
}
