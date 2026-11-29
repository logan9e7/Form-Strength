/* iOS local-record service. Native writes replace one protected file atomically. */
(function(root){
'use strict';
const Gym=typeof module==='object'&&module.exports?require('../../app/src/main/assets/gym-core.js'):root.GymCore;
const tables={'/api/logs':['logs','logs','day'],'/api/foods':['foodEntries','entries','id'],'/api/saved-foods':['savedFoods','foods','id'],'/api/activities':['activityEntries','entries','id']};
const habits=['workout','posture','walk','protein','vegetables','sugarFree','proteinShake'];
const limits={logs:5000,foodEntries:10000,savedFoods:1000,activityEntries:10000};
const fail=m=>{throw Error(m)}, own=(o,k)=>Object.prototype.hasOwnProperty.call(o,k);
const obj=o=>o&&typeof o==='object'&&!Array.isArray(o)||fail('Invalid record.');
function text(o,k,max,required=false){const v=o[k]??'';if(typeof v!=='string'||v.length>max||(required&&!v.trim()))fail('Check '+k+'.');return v.trim();}
function num(o,k,min,max){const v=o[k];if(!['number','string'].includes(typeof v)||String(v).trim()==='')fail('Check '+k+'.');const n=Number(v);if(!Number.isFinite(n)||n<min||n>max)fail('Check '+k+'.');return n;}
function day(o){const d=text(o,'day',10,true);if(!/^\d{4}-\d{2}-\d{2}$/.test(d)||!Number.isFinite(Date.parse(d))||new Date(d).toISOString().slice(0,10)!==d)fail('Choose a valid date.');return d;}
function id(o){const v=text(o,'id',80,true);if(!/^[a-zA-Z0-9-]+$/.test(v))fail('Invalid record ID.');return v;}
function optional(out,o,ranges){for(const[k,a,b]of ranges)if(o[k]!=null&&o[k]!=='')out[k]=num(o,k,a,b);}
function validate(key,o){obj(o);let p={};
 if(key==='profile'){
  p={name:text(o,'name',40),completed:o.completed===true};optional(p,o,[['height',80,250],['startingWeight',30,250],['startingWaist',40,200],['goalWeight',30,250],['waterGoalMl',0,10000],['proteinGoalG',0,500],['age',18,100],['goalMonths',1,36],['onboardingVersion',1,1]]);
  for(const k of ['age','goalMonths'])if(p[k]!=null&&!Number.isInteger(p[k]))fail('Use whole '+k+'.');
  for(const[k,values]of Object.entries({sex:['female','male','unspecified'],goalMode:['lose','maintain','gain'],equipment:['bodyweight','dumbbells','gym']}))if(o[k]!=null){if(!values.includes(o[k]))fail('Check '+k+'.');p[k]=o[k];}
  if(o.habitDefinitions!=null){if(!Array.isArray(o.habitDefinitions)||o.habitDefinitions.length>24)fail('Keep up to 24 habits.');const seen=new Set();p.habitDefinitions=o.habitDefinitions.map(h=>{const key=id(h);if(!habits.includes(key)&&!/^habit-[a-zA-Z0-9-]{1,70}$/.test(key))fail('Invalid habit ID.');if(seen.has(key))fail('Duplicate habit ID.');seen.add(key);return{id:key,label:text(h,'label',40,true),archived:h.archived===true}});}
  if(o.gymSessions!=null)p.gymSessions=Gym.validate(o.gymSessions);
  for(const[k,n]of [['cuisine',80],['supplements',120]])if(o[k]!=null)p[k]=text(o,k,n);return p;
 }
 if(key==='logs'){
  p={day:day(o),notes:text(o,'notes',1500),session:['A','B','C'].includes(o.session)||/^gym-[a-zA-Z0-9-]{1,70}$/.test(o.session)?o.session:'A'};
  if(o.routineName!=null&&o.routineName!=='')p.routineName=text(o,'routineName',80);
  optional(p,o,[['weight',30,250],['waist',40,200],['steps',0,100000],['sleep',0,24],['waterMl',0,20000],['workoutActiveSeconds',0,86400],['workoutBreakSeconds',0,86400]]);
  for(const k of ['workoutActiveSeconds','workoutBreakSeconds'])if(p[k]!=null&&!Number.isInteger(p[k]))fail('Use whole seconds.');if(o.checkinSlots!=null){obj(o.checkinSlots);p.checkinSlots={};for(const k of ['morning','evening','night'])if(own(o.checkinSlots,k)){if(typeof o.checkinSlots[k]!=='boolean')fail('Invalid check-in status.');p.checkinSlots[k]=o.checkinSlots[k];}}for(const k of habits)p[k]=o[k]===true;if(o.customHabits!=null){obj(o.customHabits);if(Object.keys(o.customHabits).length>24)fail('Too many habits.');p.customHabits={};for(const[k,v]of Object.entries(o.customHabits)){if(!/^habit-[a-zA-Z0-9-]{1,70}$/.test(k)||typeof v!=='boolean')fail('Invalid custom habit.');p.customHabits[k]=v;}}return p;
 }
 p={id:id(o),name:text(o,'name',120,true)};if(key!=='savedFoods')p.day=day(o);
 if(key==='activityEntries'){
  for(const[k,a,b]of [['minutes',.1,720],['met',1,30],['weightKg',30,250]])p[k]=num(o,k,a,b);
  p.activeCalories=Math.round((p.met-1)*3.5*p.weightKg/200*p.minutes);p.grossCalories=Math.round(p.met*3.5*p.weightKg/200*p.minutes);
  return {...p,additional:o.additional===true,description:text(o,'description',240),code:text(o,'code',20),source:'Adult Compendium 2024 · MET estimate'};
 }
 p.portion=text(o,'portion',100,true);p.calories=num(o,'calories',0,10000);p.servings=num(o,'servings',.01,100);if(p.calories*p.servings>20000)fail('Check calories and servings.');optional(p,o,[['proteinG',0,1000]]);if((p.proteinG||0)*p.servings>1000)fail('Check protein and servings.');
 if(key==='foodEntries'){if(!['Breakfast','Lunch','Dinner','Snacks'].includes(o.meal))fail('Choose a valid meal.');p.meal=o.meal;}else{p.favorite=o.favorite===true;optional(p,o,[['priceINR',.01,10000]]);}
 if(o.estimated===true||o.aiEstimated===true){p.estimated=true;p.estimateBasis=text(o,'estimateBasis',500);if(o.components!=null){if(!Array.isArray(o.components)||o.components.length>20)fail('Invalid components.');p.components=o.components.map(c=>({label:text(c,'label',180,true),calories:num(c,'calories',0,20000),source:text(c,'source',120,true)}));}}
 if(o.aiEstimated===true)Object.assign(p,{aiEstimated:true,aiModel:text(o,'aiModel',80),aiAssumptions:text(o,'aiAssumptions',1000)});return p;
}
function create(io){
 const raw=io.read();let state=raw?JSON.parse(raw):{schemaVersion:1,profile:{},logs:[],foodEntries:[],savedFoods:[],activityEntries:[]};
 if(state.schemaVersion!==1||!state.profile||Object.keys(limits).some(k=>!Array.isArray(state[k])))fail('Local records could not be read. Restore a backup before continuing.');
 for(const[key,max]of Object.entries(limits)){if(state[key].length>max)fail('Local record capacity exceeded.');state[key]=state[key].map(e=>validate(key,e));}
 if(Object.keys(state.profile).length)state.profile=validate('profile',state.profile);
 const commit=next=>{io.write(JSON.stringify(next));state=next};
 const copy=()=>JSON.parse(JSON.stringify(state));
 function request(path,method='GET',body=''){
  if(path==='/api/health-snapshots'){if(method==='GET')return{entries:[]};if(method==='DELETE')return{ok:true};fail('Invalid operation.');}
  if(path==='/api/profile'){
   if(method==='GET')return{profile:state.profile};if(method!=='PUT')fail('Invalid operation.');if(body.length>131072)fail('Profile too large.');const d=JSON.parse(body);obj(d);for(const k of ['age','sex','goalMode','goalMonths','cuisine','equipment','supplements','onboardingVersion','habitDefinitions','gymSessions'])if(!own(d,k)&&own(state.profile,k))d[k]=state.profile[k];const p=validate('profile',d),next=copy();next.profile=p;commit(next);return{profile:p};
  }
  const route=tables[path];if(!route)fail('Unknown operation.');const[key,out,pk]=route;if(method==='GET')return{[out]:state[key]};if(body.length>20000)fail('Entry too large.');const d=JSON.parse(body);obj(d);const next=copy();
  if(method==='DELETE'){const value=pk==='day'?day(d):id(d);next[key]=next[key].filter(e=>e[pk]!==value);commit(next);return{ok:true};}
  let input=[d];if(key==='activityEntries'){if(method!=='POST'||!Array.isArray(d.entries)||d.entries.length<1||d.entries.length>10)fail('Choose 1–10 activities.');input=d.entries;}else if(method==='PATCH'&&key==='logs'){
   const date=day(d),old=next.logs.find(e=>e.day===date)||{day:date};const p={...old};if(own(d,'waterDelta'))p.waterMl=(old.waterMl||0)+num(d,'waterDelta',1,2000);if(own(d,'toggle')){if(!habits.includes(d.toggle))fail('Unknown habit.');p[d.toggle]=!old[d.toggle];}if(!own(d,'waterDelta')&&!own(d,'toggle'))fail('Choose an action.');input=[p];
  }else if(method!=='PUT')fail('Invalid operation.');
  const entries=input.map(e=>{const old=next[key].find(x=>x[pk]===e[pk])||{};for(const k of key==='logs'?['workoutActiveSeconds','workoutBreakSeconds','customHabits','checkinSlots','routineName']:key==='savedFoods'?['priceINR']:[])if(!own(e,k)&&own(old,k))e[k]=old[k];return validate(key,e)});
  for(const e of entries){next[key]=next[key].filter(x=>x[pk]!==e[pk]);next[key].push(e);}if(next[key].length>limits[key])fail('Record capacity reached. Export a backup and remove old records.');next[key].sort((a,b)=>String(a[pk]).localeCompare(String(b[pk])));commit(next);return key==='activityEntries'?{entries}:{entry:entries[0],ok:true};
 }
 function importBackup(raw){if(new TextEncoder().encode(raw).length>5*1024*1024)fail('Backup exceeds 5 MB.');const b=JSON.parse(raw);obj(b);if(![1,2,3].includes(b.formatVersion))fail('Unsupported backup format.');const next=copy();let added=0;
  for(const[key,max]of Object.entries(limits)){if(b[key]==null&&key!=='logs'&&key!=='foodEntries')continue;if(!Array.isArray(b[key])||b[key].length>max)fail('Invalid '+key+'.');const pk=key==='logs'?'day':'id';const clean=b[key].map(e=>validate(key,e));const seen=new Set(next[key].map(e=>e[pk]));for(const e of clean)if(!seen.has(e[pk])){next[key].push(e);seen.add(e[pk]);added++;}if(next[key].length>max)fail('Too many '+key+'.');}
  if(b.profile!=null){const p=validate('profile',b.profile),previous=next.profile,selected=previous.completed?{...previous}:{...p};for(const key of ['habitDefinitions','gymSessions'])if(previous[key]||p[key]){const defs=[...(previous[key]||[])],seen=new Set(defs.map(h=>h.id));for(const h of p[key]||[])if(!seen.has(h.id)){defs.push(h);seen.add(h.id);}if(defs.length>(key==='gymSessions'?12:24))fail('Import exceeds habit/session capacity. No records were changed.');selected[key]=defs;}next.profile=selected;}commit(next);return'Imported '+added+' new entries. Existing entries were kept.';
 }
 return{request,importBackup};
}
const api={create,validate};if(typeof module==='object'&&module.exports)module.exports=api;else root.IOSRecords=api;
})(globalThis);
