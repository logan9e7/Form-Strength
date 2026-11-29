const assert=require('node:assert/strict');const Gym=require('../app/src/main/assets/gym-core.js');
const session={id:'gym-push',name:'Push day',exercises:[{name:'Bench press',sets:3,reps:'8–12',weightKg:20,restSeconds:90,notes:'Controlled reps'}]};
assert.equal(Gym.validate([session])[0].exercises[0].weightKg,20);assert.match(Gym.dose(session.exercises[0]),/3 × 8–12.*20 kg.*90s/);
assert.throws(()=>Gym.validate([session,session]));assert.throws(()=>Gym.validate([{...session,id:'../bad'}]));assert.throws(()=>Gym.validate([{...session,exercises:[]}]))
for(const field of [{sets:0},{sets:true},{weightKg:true},{sets:1.5},{weightKg:-1},{restSeconds:601},{reps:''}])assert.throws(()=>Gym.validate([{...session,exercises:[{...session.exercises[0],...field}]}]));
const {create}=require('../ios/FormStrength/store.js');let raw='';let db=create({read:()=>raw,write:s=>raw=s});const request=(path,method='GET',body)=>db.request('/api/'+path,method,body?JSON.stringify(body):'');
request('profile','PUT',{name:'Keep',gymSessions:[session]});request('profile','PUT',{name:'Keep',completed:true,waterGoalMl:2500});assert.equal(request('profile').profile.gymSessions[0].name,'Push day');
request('logs','PUT',{day:'2026-11-29',session:session.id,routineName:session.name,workout:true});request('logs','PUT',{day:'2026-11-29',session:session.id,waterMl:500});assert.equal(request('logs').logs[0].routineName,'Push day');
db=create({read:()=>raw,write:s=>raw=s});assert.equal(db.request('/api/logs').logs[0].session,'gym-push');
const backup={formatVersion:3,logs:[],foodEntries:[],profile:{name:'Incoming',completed:true,gymSessions:[{...session,id:'gym-pull',name:'Pull day'}]}};db.importBackup(JSON.stringify(backup));assert.equal(db.request('/api/profile').profile.gymSessions.length,2);assert.equal(db.request('/api/profile').profile.name,'Keep');
let incomplete='';const fresh=create({read:()=>incomplete,write:s=>incomplete=s});fresh.request('/api/profile','PUT',JSON.stringify({gymSessions:[session]}));fresh.importBackup(JSON.stringify(backup));assert.equal(fresh.request('/api/profile').profile.gymSessions.length,2);
const old=raw;assert.throws(()=>db.importBackup(JSON.stringify({...backup,profile:{gymSessions:[{...session,exercises:[]}]}})));assert.equal(raw,old);
console.log('Custom gym sessions: validation, prescribed fields, edit preservation, history/restart and atomic backup merge passed');
