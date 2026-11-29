/* Shared custom-session validation and prescription formatting. No calorie inference. */
(function(root){
 'use strict';
 const fail=m=>{throw Error(m)};
 const text=(v,max,required=false)=>{if(v==null&&!required)return'';if(typeof v!=='string'||v.trim().length>max||(required&&!v.trim()))fail('Check the exercise or session name.');return v.trim();};
 const integer=(v,min,max)=>{const n=Number(v);if(!['number','string'].includes(typeof v)||String(v).trim()===''||!Number.isInteger(n)||n<min||n>max)fail('Check sets and rest time.');return n;};
 function validate(input){if(!Array.isArray(input)||input.length>12)fail('Keep up to 12 sessions, including archived sessions.');const seen=new Set();return input.map(s=>{if(!s||typeof s!=='object'||!/^gym-[a-zA-Z0-9-]{1,70}$/.test(s.id)||seen.has(s.id))fail('Invalid or duplicate session ID.');seen.add(s.id);if(!Array.isArray(s.exercises)||!s.exercises.length||s.exercises.length>20)fail('Choose 1–20 exercises per session.');return{id:s.id,name:text(s.name,80,true),archived:s.archived===true,exercises:s.exercises.map(e=>{if(!e||typeof e!=='object')fail('Invalid exercise.');const p={name:text(e.name,80,true),sets:integer(e.sets,1,10),reps:text(e.reps,40,true),restSeconds:integer(e.restSeconds,0,600),notes:text(e.notes,120)};if(e.weightKg!=null&&e.weightKg!==''){const w=Number(e.weightKg);if(!['number','string'].includes(typeof e.weightKg)||!Number.isFinite(w)||w<0||w>500)fail('Check the exercise weight.');p.weightKg=w;}return p;})};});}
 function dose(e){return e.sets+' × '+e.reps+(e.weightKg!=null?' · '+e.weightKg+' kg':'')+' · rest '+e.restSeconds+'s'+(e.notes?' · '+e.notes:'');}
 const api={validate,dose};if(typeof module==='object'&&module.exports)module.exports=api;else root.GymCore=api;
})(globalThis);
