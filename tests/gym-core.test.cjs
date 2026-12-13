const assert=require('node:assert/strict');const Gym=require('../app/src/main/assets/gym-core.js');
const session={id:'gym-push',name:'Push day',exercises:[{name:'Bench press',sets:3,reps:'8–12',weightKg:20,restSeconds:90,notes:'Controlled reps'}]};
assert.equal(Gym.validate([session])[0].exercises[0].weightKg,20);assert.match(Gym.dose(session.exercises[0]),/3 × 8–12.*20 kg.*90s/);
assert.throws(()=>Gym.validate([session,session]));assert.throws(()=>Gym.validate([{...session,id:'../bad'}]));assert.throws(()=>Gym.validate([{...session,exercises:[]}]))
for(const field of [{sets:0},{sets:true},{weightKg:true},{sets:1.5},{weightKg:-1},{restSeconds:601},{reps:''}])assert.throws(()=>Gym.validate([{...session,exercises:[{...session.exercises[0],...field}]}]));
console.log('Custom gym session validation and prescription formatting passed; native storage checks run separately.');
