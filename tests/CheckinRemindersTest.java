package com.logan.formstrength;
import org.json.*;
import java.time.*;
public final class CheckinRemindersTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  JSONObject config=new JSONObject();for(String k:CheckinReminders.SLOTS)config.put(k,new JSONObject().put("enabled",false).put("time","07:30"));check(CheckinReminders.validate(config.toString()).length()==3);
  config.getJSONObject("night").put("time","24:00");try{CheckinReminders.validate(config.toString());throw new AssertionError();}catch(IllegalArgumentException expected){}
  ZoneId zone=ZoneId.of("Asia/Kolkata");long now=ZonedDateTime.of(2026,11,29,8,0,0,0,zone).toInstant().toEpochMilli();long next=CheckinReminders.nextTime("07:30",now,zone);check(Instant.ofEpochMilli(next).atZone(zone).toLocalDate().equals(LocalDate.of(2026,11,30)));
  ZoneId dst=ZoneId.of("America/New_York");long before=ZonedDateTime.of(2026,3,7,23,0,0,0,dst).toInstant().toEpochMilli();check(CheckinReminders.nextTime("02:30",before,dst)>before);
  JSONObject defs=new JSONObject().put("name","Test").put("completed",true).put("habitDefinitions",new JSONArray().put(new JSONObject().put("id","habit-read").put("label","Read 15 min").put("archived",false)));
  check(LocalStore.profile(defs).getJSONArray("habitDefinitions").length()==1);
  defs.getJSONArray("habitDefinitions").put(new JSONObject().put("id","habit-read").put("label","Duplicate"));try{LocalStore.profile(defs);throw new AssertionError();}catch(IllegalArgumentException expected){}
  JSONObject log=new JSONObject().put("day","2026-11-29").put("customHabits",new JSONObject().put("habit-read",true)).put("checkinSlots",new JSONObject().put("morning",true));JSONObject valid=LocalStore.log(log);check(valid.getJSONObject("customHabits").getBoolean("habit-read"));check(valid.getJSONObject("checkinSlots").getBoolean("morning"));
  log.getJSONObject("customHabits").put("bad-id",true);try{LocalStore.log(log);throw new AssertionError();}catch(IllegalArgumentException expected){}
  JSONObject previous=new JSONObject().put("name","Keep me").put("completed",true).put("habitDefinitions",new JSONArray().put(new JSONObject().put("id","habit-existing").put("label","Existing")));
  JSONObject incoming=new JSONObject().put("name","Replace me").put("habitDefinitions",new JSONArray().put(new JSONObject().put("id","habit-imported").put("label","Imported")));
  JSONObject merged=LocalStore.mergeHabitDefinitions(previous,incoming);check(merged.getString("name").equals("Keep me"));check(merged.getJSONArray("habitDefinitions").length()==2);
  System.out.println("Passed custom habit IDs/profile definitions, check-in status and local-time/DST scheduling validation.");
 }
}
