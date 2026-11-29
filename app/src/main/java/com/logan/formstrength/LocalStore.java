package com.logan.formstrength;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

/** App-private SQLite. No network, analytics, accounts or cloud backup. */
final class LocalStore extends SQLiteOpenHelper {
    LocalStore(Context context) { super(context, "form_strength.db", null, 5); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE daily_logs (day TEXT PRIMARY KEY NOT NULL, payload TEXT NOT NULL)");
        db.execSQL("CREATE TABLE calorie_entries (id TEXT PRIMARY KEY NOT NULL, day TEXT NOT NULL, payload TEXT NOT NULL)");
        db.execSQL("CREATE INDEX food_day ON calorie_entries(day)");
        createPreferences(db);
        createActivities(db);
        createHealthCache(db);
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if(oldVersion<2)createPreferences(db);
        if(oldVersion<3)createActivities(db);
        if(oldVersion<4)createHealthCache(db);
        if(oldVersion<5)createActivityIndex(db);
    }
    private static void createHealthCache(SQLiteDatabase db){db.execSQL("CREATE TABLE IF NOT EXISTS health_snapshots (id TEXT PRIMARY KEY NOT NULL, payload TEXT NOT NULL)");}
    private static void createActivities(SQLiteDatabase db){db.execSQL("CREATE TABLE IF NOT EXISTS activity_entries (id TEXT PRIMARY KEY NOT NULL, day TEXT NOT NULL, payload TEXT NOT NULL)");createActivityIndex(db);}
    private static void createActivityIndex(SQLiteDatabase db){db.execSQL("CREATE INDEX IF NOT EXISTS activity_day ON activity_entries(day)");}
    static final int MAX_SAVED_FOODS=1000;
    private static void createPreferences(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS preferences (id TEXT PRIMARY KEY NOT NULL, payload TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS saved_foods (id TEXT PRIMARY KEY NOT NULL, payload TEXT NOT NULL)");
    }
    static JSONObject activity(JSONObject data) throws JSONException {
        JSONObject p=new JSONObject().put("id",foodId(data)).put("day",day(data)).put("name",text(data,"name",120,true));
        double minutes=number(data,"minutes",0.1,720),met=number(data,"met",1,30),kg=number(data,"weightKg",30,250);
        p.put("minutes",minutes).put("met",met).put("weightKg",kg).put("activeCalories",Math.round((met-1)*3.5*kg/200*minutes)).put("grossCalories",Math.round(met*3.5*kg/200*minutes));
        p.put("additional",Boolean.TRUE.equals(data.opt("additional")));p.put("description",text(data,"description",240,false)).put("code",text(data,"code",20,false)).put("source","Adult Compendium 2024 · MET estimate");return p;
    }
    private void putActivity(SQLiteDatabase db,JSONObject p,int conflict) throws JSONException {
        ContentValues v=new ContentValues();v.put("id",p.getString("id"));v.put("day",p.getString("day"));v.put("payload",p.toString());insertRecord(db,"activity_entries","id",p.getString("id"),v,conflict);
    }
    static JSONArray gymSessions(JSONArray input)throws JSONException {
        require(input.length()<=12,"Keep up to 12 gym sessions.");JSONArray clean=new JSONArray();Set<String> seen=new HashSet<>();
        for(int i=0;i<input.length();i++){
            JSONObject r=input.getJSONObject(i);String id=foodId(r);require(id.matches("gym-[a-zA-Z0-9-]{1,70}")&&seen.add(id),"Invalid or duplicate gym session ID.");
            JSONArray list=r.getJSONArray("exercises");require(list.length()>0&&list.length()<=20,"Choose 1–20 exercises.");JSONArray exercises=new JSONArray();
            for(int j=0;j<list.length();j++){JSONObject e=list.getJSONObject(j);double sets=number(e,"sets",1,10),rest=number(e,"restSeconds",0,600);require(sets==Math.rint(sets)&&rest==Math.rint(rest),"Use whole sets and rest seconds.");JSONObject v=new JSONObject().put("name",text(e,"name",80,true)).put("sets",sets).put("reps",text(e,"reps",40,true)).put("restSeconds",rest).put("notes",text(e,"notes",120,false));if(e.has("weightKg")&&!e.isNull("weightKg")&&!"".equals(e.optString("weightKg")))v.put("weightKg",number(e,"weightKg",0,500));exercises.put(v);}
            clean.put(new JSONObject().put("id",id).put("name",text(r,"name",80,true)).put("archived",Boolean.TRUE.equals(r.opt("archived"))).put("exercises",exercises));
        }return clean;
    }
    static JSONObject profile(JSONObject data) throws JSONException {
        JSONObject p=new JSONObject();p.put("name",text(data,"name",40,false));
        String[] keys={"height","startingWeight","startingWaist","goalWeight","waterGoalMl","proteinGoalG"};
        double[] mins={80,30,40,30,0,0},maxes={250,250,200,250,10000,500};
        for(int i=0;i<keys.length;i++){String k=keys[i];if(data.has(k)&&!data.isNull(k)&&!"".equals(data.optString(k)))p.put(k,number(data,k,mins[i],maxes[i]));}
        if(data.has("age")&&!data.isNull("age")&&!"".equals(data.optString("age"))){double age=number(data,"age",18,100);require(age==Math.rint(age),"Use a whole age.");p.put("age",age);}
        if(data.has("goalMonths")&&!data.isNull("goalMonths")&&!"".equals(data.optString("goalMonths"))){double months=number(data,"goalMonths",1,36);require(months==Math.rint(months),"Use whole months.");p.put("goalMonths",months);}
        for(String key:new String[]{"sex","goalMode","equipment"})if(data.has(key)&&!data.isNull(key)){String value=text(data,key,20,true);require(value.matches(key.equals("sex")?"female|male|unspecified":key.equals("goalMode")?"lose|maintain|gain":"bodyweight|dumbbells|gym"),"Check "+key+".");p.put(key,value);}
        for(String key:new String[]{"cuisine","supplements"})if(data.has(key)&&!data.isNull(key))p.put(key,text(data,key,key.equals("cuisine")?80:120,false));
        if(data.has("onboardingVersion")&&!data.isNull("onboardingVersion")){double version=number(data,"onboardingVersion",1,1);p.put("onboardingVersion",version);}
        if(data.has("habitDefinitions")){
            JSONArray defs=data.getJSONArray("habitDefinitions");require(defs.length()<=24,"Keep up to 24 habits.");JSONArray clean=new JSONArray();Set<String> ids=new HashSet<>();
            for(int i=0;i<defs.length();i++){JSONObject h=defs.getJSONObject(i);String id=foodId(h);require(id.matches("workout|posture|walk|protein|vegetables|sugarFree|proteinShake|habit-[a-zA-Z0-9-]{1,70}"),"Invalid habit ID.");require(ids.add(id),"Duplicate habit ID.");clean.put(new JSONObject().put("id",id).put("label",text(h,"label",40,true)).put("archived",Boolean.TRUE.equals(h.opt("archived"))));}p.put("habitDefinitions",clean);
        }
        if(data.has("gymSessions"))p.put("gymSessions",gymSessions(data.getJSONArray("gymSessions")));
        p.put("completed",Boolean.TRUE.equals(data.opt("completed")));return p;
    }
    static JSONObject savedFood(JSONObject data) throws JSONException {
        JSONObject copy=new JSONObject(data.toString()).put("day","2000-01-01").put("meal","Snacks");
        JSONObject p=food(copy);p.remove("day");p.remove("meal");
        p.put("favorite",Boolean.TRUE.equals(data.opt("favorite")));
        if(data.has("priceINR")&&!data.isNull("priceINR")&&!"".equals(data.optString("priceINR")))p.put("priceINR",number(data,"priceINR",0.01,10000));return p;
    }
    static void require(boolean condition, String message) { if (!condition) throw new IllegalArgumentException(message); }
    static String text(JSONObject data, String key, int max, boolean required) {
        Object raw=data.opt(key);
        require(raw==null || raw==JSONObject.NULL || raw instanceof String, "Check " + key + ".");
        String value=data.optString(key, "").trim();
        require(value.length()<=max && (!required || !value.isEmpty()), "Check " + key + ".");
        return value;
    }
    static String day(JSONObject data) {
        String value=text(data,"day",10,true);
        require(value.matches("\\d{4}-\\d{2}-\\d{2}"),"Choose a valid date.");
        SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd",Locale.US);format.setLenient(false);
        try { require(format.format(format.parse(value)).equals(value),"Choose a valid date."); }
        catch(java.text.ParseException e){throw new IllegalArgumentException("Choose a valid date.");}
        return value;
    }
    static double number(JSONObject data,String key,double min,double max) {
        Object raw=data.opt(key);
        require(raw instanceof Number || raw instanceof String,"Check "+key+".");
        require(!(raw instanceof String) || !((String)raw).trim().isEmpty(),"Check "+key+".");
        double n=data.optDouble(key,Double.NaN);
        require(!Double.isNaN(n) && !Double.isInfinite(n) && n>=min && n<=max,"Check "+key+".");
        return n;
    }
    static String foodId(JSONObject data){String id=text(data,"id",80,true);require(id.matches("[a-zA-Z0-9-]{1,80}"),"Invalid food entry ID.");return id;}
    static JSONObject log(JSONObject data) throws JSONException {
        JSONObject p=new JSONObject();p.put("day",day(data));
        String[] keys={"weight","waist","steps","sleep","waterMl"};double[] mins={30,40,0,0,0},maxes={250,200,100000,24,20000};
        for(int i=0;i<keys.length;i++){String k=keys[i];if(data.has(k)&&!data.isNull(k)&&!"".equals(data.optString(k)))p.put(k,number(data,k,mins[i],maxes[i]));}
        for(String key:new String[]{"workoutActiveSeconds","workoutBreakSeconds"})if(data.has(key)&&!data.isNull(key)){double seconds=number(data,key,0,86400);require(seconds==Math.rint(seconds),"Use whole workout seconds.");p.put(key,seconds);}
        String[] checks={"workout","posture","walk","protein","vegetables","sugarFree","proteinShake"};
        for(String k:checks)p.put(k,Boolean.TRUE.equals(data.opt(k)));
        String session=text(data,"session",80,false);if(!session.matches("[ABC]|gym-[a-zA-Z0-9-]{1,70}"))session="A";if(data.has("routineName")){String name=text(data,"routineName",80,false);if(!name.isEmpty())p.put("routineName",name);}
        if(data.has("customHabits")){JSONObject custom=data.getJSONObject("customHabits");require(custom.length()<=24,"Too many custom habits.");JSONObject clean=new JSONObject();java.util.Iterator<String> it=custom.keys();while(it.hasNext()){String k=it.next();require(k.matches("habit-[a-zA-Z0-9-]{1,70}")&&custom.get(k) instanceof Boolean,"Invalid custom habit.");clean.put(k,custom.getBoolean(k));}p.put("customHabits",clean);}
        if(data.has("checkinSlots")){JSONObject v=data.getJSONObject("checkinSlots"),clean=new JSONObject();for(String k:new String[]{"morning","evening","night"})if(v.has(k)){require(v.get(k) instanceof Boolean,"Invalid check-in status.");clean.put(k,v.getBoolean(k));}p.put("checkinSlots",clean);}
        p.put("session",session);p.put("notes",text(data,"notes",1500,false));return p;
    }
    static JSONObject patchLog(JSONObject existing,JSONObject change) throws JSONException {
        JSONObject merged=new JSONObject(existing.toString());merged.put("day",day(change));
        if(change.has("waterDelta")){double delta=number(change,"waterDelta",1,2000);merged.put("waterMl",existing.optDouble("waterMl",0)+delta);}
        if(change.has("toggle")){String key=text(change,"toggle",20,true);require(key.matches("sugarFree|proteinShake|workout|posture|walk|protein|vegetables"),"Unknown habit.");merged.put(key,!existing.optBoolean(key,false));}
        require(change.has("waterDelta")||change.has("toggle"),"Choose an action.");return log(merged);
    }
    static JSONObject food(JSONObject data) throws JSONException {
        JSONObject p=new JSONObject();p.put("id",foodId(data));p.put("day",day(data));
        p.put("name",text(data,"name",120,true));p.put("portion",text(data,"portion",100,true));
        String meal=text(data,"meal",12,true);require(meal.matches("Breakfast|Lunch|Dinner|Snacks"),"Choose a valid meal.");p.put("meal",meal);
        double c=number(data,"calories",0,10000),s=number(data,"servings",0.01,100);require(c*s<=20000,"Check calories and servings.");p.put("calories",c);p.put("servings",s);
        if(data.has("proteinG")&&!data.isNull("proteinG")&&!"".equals(data.optString("proteinG"))){double protein=number(data,"proteinG",0,1000);require(protein*s<=1000,"Check protein and servings.");p.put("proteinG",protein);}
        if(Boolean.TRUE.equals(data.opt("estimated"))){
            p.put("estimated",true);p.put("estimateBasis",text(data,"estimateBasis",500,false));
            JSONArray components=data.optJSONArray("components");if(components!=null){require(components.length()<=20,"Too many foods in one meal.");JSONArray clean=new JSONArray();for(int i=0;i<components.length();i++){JSONObject component=components.getJSONObject(i);clean.put(new JSONObject().put("label",text(component,"label",180,true)).put("calories",number(component,"calories",0,20000)).put("source",text(component,"source",120,true)));}p.put("components",clean);}
        }
        if(Boolean.TRUE.equals(data.opt("aiEstimated"))){p.put("estimated",true);p.put("aiEstimated",true);p.put("aiModel",text(data,"aiModel",80,false));p.put("aiAssumptions",text(data,"aiAssumptions",1000,false));}
        return p;
    }
    private void putLog(SQLiteDatabase db,JSONObject p,int conflict) throws JSONException{
        ContentValues v=new ContentValues();v.put("day",p.getString("day"));v.put("payload",p.toString());insertRecord(db,"daily_logs","day",p.getString("day"),v,conflict);
    }
    private void putFood(SQLiteDatabase db,JSONObject p,int conflict) throws JSONException{
        ContentValues v=new ContentValues();v.put("id",p.getString("id"));v.put("day",p.getString("day"));v.put("payload",p.toString());insertRecord(db,"calorie_entries","id",p.getString("id"),v,conflict);
    }
    synchronized JSONArray all(String table) throws JSONException{
        require(table.equals("daily_logs")||table.equals("calorie_entries")||table.equals("saved_foods")||table.equals("activity_entries"),"Invalid records.");
        JSONArray rows=new JSONArray();try(Cursor c=getReadableDatabase().query(table,new String[]{"payload"},null,null,null,null,table.equals("daily_logs")?"day ASC":table.equals("saved_foods")?"id ASC":"day ASC,id ASC")){while(c.moveToNext())rows.put(new JSONObject(c.getString(0)));}return rows;
    }
    static JSONObject mergeHealth(JSONObject previous,JSONObject incoming)throws JSONException{
        JSONObject merged=new JSONObject(incoming.toString());JSONObject metrics=merged.getJSONObject("metrics"),old=previous.optJSONObject("metrics");
        for(String key:new String[]{"active","total","steps","distance","sleep"}){JSONObject m=metrics.getJSONObject(key);if("error".equals(m.optString("state"))&&old!=null){JSONObject last=old.optJSONObject(key);if(last!=null&&!last.isNull("value")){m.put("value",last.getDouble("value")).put("cached",true).put("observedAt",last.optString("observedAt")).put("sources",last.optJSONArray("sources"));}}}
        return merged;
    }
    synchronized JSONObject cacheHealth(JSONObject snapshot)throws JSONException{
        String id=snapshot.getString("zone")+"/"+day(snapshot);JSONObject old=new JSONObject();SQLiteDatabase db=getWritableDatabase();try(Cursor c=db.query("health_snapshots",new String[]{"payload"},"id=?",new String[]{id},null,null,null)){if(c.moveToFirst())old=new JSONObject(c.getString(0));}
        JSONObject merged=mergeHealth(old,snapshot);putPayload(db,"health_snapshots",id,merged,SQLiteDatabase.CONFLICT_REPLACE);return merged;
    }
    synchronized void clearHealthCache(){getWritableDatabase().delete("health_snapshots",null,null);}
    synchronized JSONArray healthSnapshots(JSONObject permissions)throws JSONException{
        JSONArray rows=new JSONArray();java.util.ArrayList<String> ids=new java.util.ArrayList<>();java.util.ArrayList<JSONObject> updates=new java.util.ArrayList<>();SQLiteDatabase db=getWritableDatabase();
        try(Cursor c=db.query("health_snapshots",new String[]{"id","payload"},null,null,null,null,"id ASC")){while(c.moveToNext()){JSONObject p=new JSONObject(c.getString(1)),metrics=p.getJSONObject("metrics");boolean changed=false;
            for(String key:new String[]{"active","total","steps","distance","sleep"})if(!permissions.optBoolean(key,false)){JSONObject old=metrics.optJSONObject(key);if(old==null||!"permission_denied".equals(old.optString("state"))||!old.isNull("value")){metrics.put(key,new JSONObject().put("state","permission_denied").put("value",JSONObject.NULL).put("sources",new JSONArray()).put("message","Read permission is off."));changed=true;}}
            if(changed){ids.add(c.getString(0));updates.add(p);}rows.put(p);
        }}
        if(!updates.isEmpty()){db.beginTransaction();try{for(int i=0;i<updates.size();i++)putPayload(db,"health_snapshots",ids.get(i),updates.get(i),SQLiteDatabase.CONFLICT_REPLACE);db.setTransactionSuccessful();}finally{db.endTransaction();}}
        return rows;
    }
    synchronized JSONObject request(String path,String method,String body) throws JSONException{
        if(path.equals("/api/activities")){
            if(method.equals("GET"))return new JSONObject().put("entries",all("activity_entries"));
            require(body!=null&&body.length()<=20000,"Activity entry too large.");JSONObject d=new JSONObject(body);SQLiteDatabase db=getWritableDatabase();
            if(method.equals("DELETE")){db.delete("activity_entries","id=?",new String[]{foodId(d)});return new JSONObject().put("ok",true);}
            require(method.equals("POST"),"Invalid operation.");JSONArray input=d.getJSONArray("entries");require(input.length()>0&&input.length()<=10,"Choose 1–10 activities.");JSONArray clean=new JSONArray();for(int i=0;i<input.length();i++)clean.put(activity(input.getJSONObject(i)));
            db.beginTransaction();try{for(int i=0;i<clean.length();i++)putActivity(db,clean.getJSONObject(i),SQLiteDatabase.CONFLICT_REPLACE);db.setTransactionSuccessful();}finally{db.endTransaction();}
            return new JSONObject().put("entries",clean);
        }
        if(path.equals("/api/profile")) {
            if(method.equals("GET"))return new JSONObject().put("profile",getProfile());
            require(method.equals("PUT"),"Invalid operation.");require(body!=null&&body.length()<=131072,"Profile too large.");
            JSONObject input=new JSONObject(body),previous=getProfile();
            for(String key:new String[]{"age","sex","goalMode","goalMonths","cuisine","equipment","supplements","onboardingVersion","habitDefinitions","gymSessions"})if(!input.has(key)&&previous.has(key))input.put(key,previous.get(key));
            JSONObject p=profile(input);putPayload(getWritableDatabase(),"preferences","profile",p,SQLiteDatabase.CONFLICT_REPLACE);return new JSONObject().put("profile",p);
        }
        if(path.equals("/api/saved-foods")) {
            if(method.equals("GET"))return new JSONObject().put("foods",all("saved_foods"));
            require(body!=null&&body.length()<=20000,"Entry too large.");JSONObject d=new JSONObject(body);
            if(method.equals("DELETE")){getWritableDatabase().delete("saved_foods","id=?",new String[]{foodId(d)});return new JSONObject().put("ok",true);}
            require(method.equals("PUT"),"Invalid operation.");SQLiteDatabase db=getWritableDatabase();
            // Older library editors do not expose cost; preserve it unless explicitly cleared.
            if(!d.has("priceINR"))try(Cursor c=db.query("saved_foods",new String[]{"payload"},"id=?",new String[]{foodId(d)},null,null,null,"1")){if(c.moveToFirst()){JSONObject old=new JSONObject(c.getString(0));if(old.has("priceINR"))d.put("priceINR",old.get("priceINR"));}}
            JSONObject p=savedFood(d);db.beginTransaction();try{
                requireSavedFoodCapacity(rowCount(db,"saved_foods"),savedFoodExists(db,p.getString("id"))?0:1);
                putPayload(db,"saved_foods",p.getString("id"),p,SQLiteDatabase.CONFLICT_REPLACE);db.setTransactionSuccessful();
            }finally{db.endTransaction();}return new JSONObject().put("entry",p);
        }
        boolean isLog=path.equals("/api/logs");require(isLog||path.equals("/api/foods"),"Unknown operation.");
        if(method.equals("GET"))return new JSONObject().put(isLog?"logs":"entries",all(isLog?"daily_logs":"calorie_entries"));
        require(body!=null&&body.length()<=20000,"Entry is too large.");JSONObject data=new JSONObject(body);SQLiteDatabase db=getWritableDatabase();
        if(method.equals("DELETE")){if(isLog)db.delete("daily_logs","day=?",new String[]{day(data)});else db.delete("calorie_entries","id=?",new String[]{foodId(data)});return new JSONObject().put("ok",true);}
        if(isLog&&method.equals("PATCH")){
            JSONObject current=new JSONObject();String date=day(data);
            try(Cursor c=db.query("daily_logs",new String[]{"payload"},"day=?",new String[]{date},null,null,null)){if(c.moveToFirst())current=new JSONObject(c.getString(0));}
            JSONObject patched=patchLog(current,data);putLog(db,patched,SQLiteDatabase.CONFLICT_REPLACE);return new JSONObject().put("entry",patched);
        }
        require(method.equals("PUT"),"Invalid operation.");
        if(isLog)try(Cursor c=db.query("daily_logs",new String[]{"payload"},"day=?",new String[]{day(data)},null,null,null,"1")){if(c.moveToFirst()){JSONObject old=new JSONObject(c.getString(0));for(String key:new String[]{"workoutActiveSeconds","workoutBreakSeconds","customHabits","checkinSlots","routineName"})if(!data.has(key)&&old.has(key))data.put(key,old.get(key));}}
        JSONObject p=isLog?log(data):food(data);
        if(isLog)putLog(db,p,SQLiteDatabase.CONFLICT_REPLACE);else putFood(db,p,SQLiteDatabase.CONFLICT_REPLACE);
        return new JSONObject().put("ok",true).put("entry",p);
    }
    /** Notification actions share the same transaction as their bounded receipt. */
    synchronized boolean applyReminderAction(String kind,String token,String date)throws JSONException{
        require(kind.equals("water")||kind.equals("walk"),"Unknown reminder action.");
        require(token!=null&&token.matches("[0-9]{10,17}-"+kind),"Invalid reminder action.");
        String target=day(new JSONObject().put("day",date)),receipt="reminder-action-"+token;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
            try(Cursor c=db.query("preferences",new String[]{"id"},"id=?",new String[]{receipt},null,null,null,"1")){if(c.moveToFirst())return false;}
            JSONObject current=new JSONObject().put("day",target);
            try(Cursor c=db.query("daily_logs",new String[]{"payload"},"day=?",new String[]{target},null,null,null)){if(c.moveToFirst())current=new JSONObject(c.getString(0));}
            if(kind.equals("water"))current.put("waterMl",Math.min(20000,current.optDouble("waterMl",0)+250));else current.put("walk",true);
            putLog(db,log(current),SQLiteDatabase.CONFLICT_REPLACE);
            putPayload(db,"preferences",receipt,new JSONObject().put("day",target).put("kind",kind),SQLiteDatabase.CONFLICT_ABORT);
            db.execSQL("DELETE FROM preferences WHERE id IN (SELECT id FROM preferences WHERE id LIKE 'reminder-action-%' ORDER BY id DESC LIMIT -1 OFFSET 256)");
            db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
    private void putPayload(SQLiteDatabase db,String table,String id,JSONObject p,int conflict){
        ContentValues v=new ContentValues();v.put("id",id);v.put("payload",p.toString());
        insertRecord(db,table,"id",id,v,conflict);
    }
    private static void insertRecord(SQLiteDatabase db,String table,String key,String id,ContentValues values,int conflict){
        long inserted=db.insertWithOnConflict(table,null,values,conflict);
        // IGNORE may legitimately skip an existing ID; every other failed insert must
        // abort the surrounding transaction instead of reporting a partial success.
        if(inserted==-1){boolean duplicate=false;if(conflict==SQLiteDatabase.CONFLICT_IGNORE)try(Cursor c=db.query(table,new String[]{key},key+"=?",new String[]{id},null,null,null,"1")){duplicate=c.moveToFirst();}require(duplicate,"Could not save record.");}
    }
    private JSONObject getProfile() throws JSONException {
        try(Cursor c=getReadableDatabase().query("preferences",new String[]{"payload"},"id=?",new String[]{"profile"},null,null,null)) {return c.moveToFirst()?new JSONObject(c.getString(0)):new JSONObject();}
    }
    static JSONObject validateBackup(String raw) throws JSONException{
        require(raw!=null,"Choose a backup file.");require(raw.length()<=5*1024*1024&&raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=5*1024*1024,"Backup is too large (maximum 5 MB).");JSONObject root=new JSONObject(raw);
        JSONArray logs=root.optJSONArray("logs"),foods=root.optJSONArray("foodEntries");require(logs!=null&&foods!=null,"Choose a Form & Strength JSON export with check-ins and food entries.");
        require(logs.length()<=5000&&foods.length()<=10000,"Backup has too many entries.");
        JSONArray validLogs=new JSONArray(),validFoods=new JSONArray();for(int i=0;i<logs.length();i++)validLogs.put(log(logs.getJSONObject(i)));for(int i=0;i<foods.length();i++)validFoods.put(food(foods.getJSONObject(i)));
        JSONObject valid=new JSONObject().put("logs",validLogs).put("foodEntries",validFoods);
        if(root.has("profile")){require(root.optJSONObject("profile")!=null,"Invalid profile.");valid.put("profile",profile(root.getJSONObject("profile")));}
        if(root.has("savedFoods")){JSONArray foodsSaved=root.optJSONArray("savedFoods");require(foodsSaved!=null&&foodsSaved.length()<=MAX_SAVED_FOODS,"Invalid saved foods.");JSONArray clean=new JSONArray();for(int i=0;i<foodsSaved.length();i++)clean.put(savedFood(foodsSaved.getJSONObject(i)));valid.put("savedFoods",clean);}
        if(root.has("activityEntries")){JSONArray entries=root.optJSONArray("activityEntries");require(entries!=null&&entries.length()<=10000,"Invalid activity entries.");JSONArray clean=new JSONArray();for(int i=0;i<entries.length();i++)clean.put(activity(entries.getJSONObject(i)));valid.put("activityEntries",clean);}
        return valid;
    }
    // Count rows/IDs in SQL rather than parsing all stored JSON payloads merely to count them.
    private static long rowCount(SQLiteDatabase db,String table){
        require(table.equals("daily_logs")||table.equals("calorie_entries")||table.equals("saved_foods")||table.equals("activity_entries"),"Invalid records.");
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM "+table,null)){require(c.moveToFirst(),"Could not count records.");return c.getLong(0);}
    }
    private static long recordCount(SQLiteDatabase db){return rowCount(db,"daily_logs")+rowCount(db,"calorie_entries")+rowCount(db,"saved_foods")+rowCount(db,"activity_entries");}
    private static boolean savedFoodExists(SQLiteDatabase db,String id){
        try(Cursor c=db.query("saved_foods",new String[]{"id"},"id=?",new String[]{id},null,null,null,"1")){return c.moveToFirst();}
    }
    private static int newSavedFoodCount(SQLiteDatabase db,JSONArray incoming)throws JSONException{
        // Probe only incoming unique IDs through the primary key. A grandfathered
        // overfull table must not require materializing every stored ID to restore.
        Set<String> seen=new HashSet<>();int added=0;
        for(int i=0;i<incoming.length();i++){String id=foodId(incoming.getJSONObject(i));if(seen.add(id)&&!savedFoodExists(db,id))added++;}return added;
    }
    static int newSavedFoodCount(JSONArray incoming,Set<String> existing)throws JSONException{
        Set<String> added=new HashSet<>();for(int i=0;i<incoming.length();i++){String id=foodId(incoming.getJSONObject(i));if(!existing.contains(id))added.add(id);}return added.size();
    }
    static void requireSavedFoodCapacity(long existing,int additions){
        require(existing>=0&&additions>=0,"Invalid saved food count.");
        // Grandfather old over-limit databases: edits and duplicate-only restores still work.
        require(additions==0||existing<=MAX_SAVED_FOODS-additions,"My foods is full (1000 foods). Remove saved foods before adding or importing new ones.");
    }
    static JSONObject mergeHabitDefinitions(JSONObject previous,JSONObject incoming)throws JSONException{
        JSONObject merged=new JSONObject(previous.toString());
        for(String key:new String[]{"habitDefinitions","gymSessions"}){
            JSONArray added=incoming.optJSONArray(key);if(added==null)continue;JSONArray old=previous.optJSONArray(key),defs=old==null?new JSONArray():new JSONArray(old.toString());Set<String> ids=new HashSet<>();for(int i=0;i<defs.length();i++)ids.add(defs.getJSONObject(i).getString("id"));
            for(int i=0;i<added.length();i++){JSONObject h=added.getJSONObject(i);if(ids.add(h.getString("id")))defs.put(h);}require(defs.length()<=(key.equals("gymSessions")?12:24),"Import would exceed the saved habit/session capacity. No records were changed.");merged.put(key,defs);
        }return merged;
    }
    synchronized String importBackup(JSONObject backup) throws JSONException{
        SQLiteDatabase db=getWritableDatabase();long added;db.beginTransaction();try{
            long before=recordCount(db);
            JSONArray saved=backup.optJSONArray("savedFoods");require(!backup.has("savedFoods")||saved!=null,"Invalid saved foods.");
            if(saved!=null)requireSavedFoodCapacity(rowCount(db,"saved_foods"),newSavedFoodCount(db,saved));
            // Preflight is inside this same transaction and before all writes, so overflow
            // rejects the entire restore (including check-ins/profile), not a partial subset.
            JSONArray logs=backup.getJSONArray("logs"),foods=backup.getJSONArray("foodEntries");
            for(int i=0;i<logs.length();i++)putLog(db,logs.getJSONObject(i),SQLiteDatabase.CONFLICT_IGNORE);
            for(int i=0;i<foods.length();i++)putFood(db,foods.getJSONObject(i),SQLiteDatabase.CONFLICT_IGNORE);
            if(saved!=null)for(int i=0;i<saved.length();i++){JSONObject p=saved.getJSONObject(i);putPayload(db,"saved_foods",p.getString("id"),p,SQLiteDatabase.CONFLICT_IGNORE);}
            if(backup.has("profile")){JSONObject previous=getProfile(),incoming=backup.getJSONObject("profile");JSONObject merged=mergeHabitDefinitions(previous,incoming);if(!previous.optBoolean("completed",false)){JSONObject selected=new JSONObject(incoming.toString());for(String key:new String[]{"habitDefinitions","gymSessions"})if(merged.has(key))selected.put(key,merged.get(key));merged=selected;}putPayload(db,"preferences","profile",merged,SQLiteDatabase.CONFLICT_REPLACE);}
            if(backup.has("activityEntries")){JSONArray entries=backup.getJSONArray("activityEntries");for(int i=0;i<entries.length();i++)putActivity(db,entries.getJSONObject(i),SQLiteDatabase.CONFLICT_IGNORE);}
            added=recordCount(db)-before;db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return "Imported "+added+" new entries. Existing entries were kept. Saved foods were merged; an existing completed profile was kept.";
    }
}
