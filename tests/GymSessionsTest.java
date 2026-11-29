package com.logan.formstrength;
import org.json.*;
public final class GymSessionsTest{
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  JSONObject exercise=new JSONObject().put("name","Bench press").put("sets",3).put("reps","8–12").put("restSeconds",90).put("weightKg",20);
  JSONObject session=new JSONObject().put("id","gym-push").put("name","Push day").put("exercises",new JSONArray().put(exercise));
  JSONArray valid=LocalStore.gymSessions(new JSONArray().put(session));check(valid.getJSONObject(0).getJSONArray("exercises").getJSONObject(0).getDouble("weightKg")==20);
  try{LocalStore.gymSessions(new JSONArray().put(session).put(session));throw new AssertionError();}catch(IllegalArgumentException expected){}
  exercise.put("sets",1.5);try{LocalStore.gymSessions(new JSONArray().put(session));throw new AssertionError();}catch(IllegalArgumentException expected){}exercise.put("sets",3);
  JSONObject log=LocalStore.log(new JSONObject().put("day","2026-11-29").put("session","gym-push").put("routineName","Push day"));check(log.getString("session").equals("gym-push"));check(log.getString("routineName").equals("Push day"));
  JSONObject previous=new JSONObject().put("name","Keep").put("gymSessions",new JSONArray().put(session));JSONObject second=new JSONObject(session.toString()).put("id","gym-pull").put("name","Pull day");JSONObject merged=LocalStore.mergeHabitDefinitions(previous,new JSONObject().put("gymSessions",new JSONArray().put(second)));check(merged.getJSONArray("gymSessions").length()==2);check(merged.getString("name").equals("Keep"));
  System.out.println("Passed gym prescriptions, duplicate/bounds validation, history metadata and imported session preservation.");
 }
}
