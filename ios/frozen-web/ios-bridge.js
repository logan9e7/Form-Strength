/* Native iOS adapter. Android's bridge and assets remain untouched. */
(function(){
'use strict';
function call(op,extra={}){const raw=prompt('form-strength',JSON.stringify({op,...extra}));if(!raw)throw Error('iPhone storage is unavailable.');const r=JSON.parse(raw);if(r.error)throw Error(r.error);return r;}
const post=(op,extra={})=>window.webkit.messageHandlers.native.postMessage({op,...extra});
let records,error;try{records=IOSRecords.create({read:()=>call('read').value,write:value=>call('write',{value})});}catch(e){error=e;}
window.AndroidStore={
 request(path,method,body){try{if(error)throw error;return JSON.stringify(records.request(path,method,body));}catch(e){return JSON.stringify({error:e.message});}},
 connectionStatus:()=>JSON.stringify(call('status')),
 exportBackup:value=>post('export',{value}),importBackup:()=>post('import'),exit(){},
 connectHealth:()=>post('connectHealth'),healthSettings:()=>post('healthSettings'),readHealth:(day,id)=>post('readHealth',{day,id}),
 checkinSchedule:()=>JSON.stringify(call('checkinSchedule')),configureCheckins:value=>post('configureCheckins',{value}),
 consumeLaunchDestination:()=>call('destination').value,
 reminderStatus:()=>JSON.stringify(call('reminderStatus')),
 configureReminders:(water,walk,windup)=>post('reminders',{water,walk,windup})
};
window.onIOSImport=event=>{
 if(!confirm('Import this backup? Existing records and your completed profile will be kept.'))return;
 try{if(error)throw error;window.onNativeStatus({message:records.importBackup(event.value),reload:true});}
 catch(e){window.onNativeStatus({message:'Import failed: '+e.message,reload:false});}
};
// randomUUID is not exposed on all file origins. Never use Math.random for IDs.
if(!crypto.randomUUID)crypto.randomUUID=()=>{const a=crypto.getRandomValues(new Uint8Array(16));a[6]=(a[6]&15)|64;a[8]=(a[8]&63)|128;return [...a].map((n,i)=>([4,6,8,10].includes(i)?'-':'')+n.toString(16).padStart(2,'0')).join('')};
document.addEventListener('DOMContentLoaded',()=>{
 const unavailable=['configureGemini','askGemini','captureMeal'];
 const rename=()=>{
  for(const id of unavailable){const e=document.getElementById(id);if(e&&!e.disabled)e.disabled=true;}

  for(const id of ['healthBadge','healthMessage','homeSyncState','hubDeviceStatus','connectHealth']){const e=document.getElementById(id);if(!e)continue;let t=e.textContent.replaceAll('Health Connect','Apple Health').replace('Android 14+ required','Apple Health unavailable').replace('Access granted','Access requested').replace('No readings shared. Sync your fitness app, then retry.','No data shared, or read access is off. Check the Health app.');if(t!==e.textContent)e.textContent=t;}
 };
 const observer=new MutationObserver(rename);observer.observe(document.body,{subtree:true,childList:true,characterData:true,attributes:true,attributeFilter:['disabled']});rename();
 for(const id of unavailable){const e=document.getElementById(id);if(e){e.disabled=true;e.title='Optional Gemini and meal photos are not available in this iOS build.';}}
 for(const id of ['geminiConnectionStatus','cameraStatus']){const e=document.getElementById(id);if(e)e.textContent='Not available in this iOS build. Offline meal estimates work.';}
 document.getElementById('healthMessage').insertAdjacentHTML('afterend','<p class="micro">iOS keeps read-permission decisions private. “Access requested” means the permission screen completed; it does not confirm access. Empty readings may mean no data or declined access. Total energy requires both active and resting energy; distance is walking/running distance.</p>');
});
})();
