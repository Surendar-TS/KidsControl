let device={},data=null,page='today',sheet='',online=false,busy=false,remoteCode=false
const pages={today:'Today',apps:'Apps',calendar:'Schedule',remote:'Remote'}
const button=(action,text,cls='',extra='')=>`<button data-action="${action}" class="${cls}" ${extra}>${text}</button>`
const key=(code,symbol,label,cls='')=>button('key',paths[symbol]?icon(symbol):symbol,cls,`data-key="${code}" aria-label="${label}"`)
const title=(heading,desc)=>`<div class="top"><h1>${heading}</h1><p>${desc}</p></div>`
const addr=()=>`<label>TV address<input inputmode="url" id="ip" autocomplete="off" placeholder="192.168.1.24" value="${esc(device.ip)}"></label>`
function pairing(f=''){
 root.className='pairing'
 root.innerHTML=`${brand}
 <section class="hero intro"><img src="cosmo.svg" alt=""><h1>${f?'Check the TV ID':'Meet your TV co-pilot'}</h1></section>
 <div class="panel">
 ${f?`<p>Compare this ID with the one on your TV. Enter the pairing code only if they match.</p>
  <div class="id">${fingerprint(f)}</div>
  <label>Six-digit pairing code<input id="code" placeholder="000000" inputmode="numeric" maxlength="6" autocomplete="off"></label>
  ${button('pair','IDs match · Pair phone','primary full')}${button('cancel','Go back','full')}`:
 `<h2>Connect your TV</h2><p style="margin-top:8px">Open KidsControl on Google TV. Keep both devices on the same home Wi-Fi.</p>
 ${addr()}${button('probe','Find my TV '+icon('right'),'primary full')}`}
 </div>
 <p style="text-align:center;margin:20px 10px 0">Private to your home · No account needed</p>`
}
function listing(apps,manage=false){
 return `<div class="panel list">${apps.map(a=>button(manage?'allow':'open',
  tile(a)+`<div class="fill"><b class="ellipsis">${esc(a.name)}</b><small>${manage?a.allow?'Allowed':'Blocked in Kids mode':data.watching===a.name?'On TV now':'Open on TV'}</small></div>`+
  (manage?`<i class="switch ${a.allow?'on':''}"></i>`:`<i class="play">${icon('play')}</i>`),
  'item',`data-id="${esc(a.id)}" ${manage?'role="switch" aria-checked="'+a.allow+'"':''}`)).join('')}</div>`
}
function today(d){
 const paused=d.mode==='paused',off=d.mode==='off',allowed=d.apps.filter(a=>a.allow)
 const status=!online?'Offline':!d.guard?'Unprotected':off?'Kids mode off':paused?'Paused':'Kids mode on'
 return `<div class="row between status"><div class="row">${icon('tv')} Lumio TV</div><span class="${off||!online||!d.guard?'warn':''}">${status}</span></div>
 <div class="hero"><img src="cosmo.svg" alt="">
 <div class="eyebrow">Time left today</div>
 <h1>${duration(d.left)}</h1>
 <p>${esc(d.reason||('Until '+time(d.end)))}</p>
 <div class="progress"><div style="width:${Math.min(100,d.used/Math.max(1,(d.limit+d.bonus)*60000)*100)}%"></div></div>
 <div class="row between"><small>${duration(Math.floor(d.used/60000)*60000)} used</small><small>${duration(d.limit*60000)} limit${d.bonus?' + '+d.bonus+' min':''}</small></div>
 </div>
 <div class="actions">${button('mode',icon(paused||off?'play':'pause')+(off?'Start Kids mode':paused?'Resume':'Pause TV'),'primary',`data-mode="${off||paused?'kids':'paused'}"`)}
 ${button('extra',icon('plus')+'Extra time','soft')}</div>
 ${d.requested?`<div class="banner"><b>More time requested</b><div class="row between">${button('extra','Grant time')}${button('dismiss','Dismiss')}</div></div>`:''}
 ${d.watching?`<div class="panel row between" style="margin-top:16px"><div class="fill"><small>On TV now</small><h2 class="ellipsis">${esc(d.watching)}</h2></div>${button('home','Exit app','soft')}</div>`:''}
 <div class="row between section"><h2>Allowed apps</h2>${button('apps','Manage '+icon('right'))}</div>
 ${allowed.length?listing(allowed):`<div class="panel"><p>Choose the apps your child can watch. Kids mode blocks other launchable apps.</p>${button('apps','Choose apps','full soft')}</div>`}
 <div class="row between section"><h2>Viewing hours</h2>${button('calendar','Edit '+icon('right'))}</div>
 <div class="panel row">${icon('clock')} Today · ${time(d.start)} – ${time(d.end)}</div>
 ${!off?button('stop','End Kids mode','full'):''}`
}
const hhmm=m=>String(Math.floor(m/60)).padStart(2,'0')+':'+String(m%60).padStart(2,'0')
function schedule(d){
 return title('Schedule','Uses the TV clock. Daily minutes reset at midnight. Extra time stops at bedtime.')+
 ['wd','we'].map(p=>`<div class="panel schedule">
 <h2>${p==='wd'?'Weekdays':'Weekends'}</h2>
 <div class="row">${['start','end'].map(k=>`<label>${k==='start'?'Start time':'Bedtime'}<input id="${p+k}" type="time" value="${hhmm(d[p][k])}"></label>`).join('')}</div>
 <label>Daily limit in minutes<input type="number" min="0" max="1440" inputmode="numeric" id="${p}limit" value="${d[p].limit}"></label></div>`).join('')+
 button('save','Save schedule','primary full')
}
function remote(){
 return title('Remote','Lumio TV · '+esc(device.ip))+
 (device.remote?`
 <div class="keys">${key(4,'back','Back')}${key(3,'today','Home')}${key(26,'power','Toggle power','red')}</div>
 <div class="pad"><i></i>${key(19,'up','Up')}<i></i>${key(21,'left','Left')}${key(23,'OK','Select','primary')}${key(22,'right','Right')}<i></i>${key(20,'down','Down')}<i></i></div>
 <div class="keys">
 <div class="stack">${key(24,'plus','Volume up')}<small>Volume</small>${key(25,'minus','Volume down')}</div>
 <div class="stack">${key(85,'media','Play or pause')}${key(164,'mute','Mute')}</div>
 <div class="stack">${key(166,'up','Channel up')}<small>Channel</small>${key(167,'down','Channel down')}</div></div>
 ${button('home',icon('tv')+' Return to KidsControl','full soft')}
 <p style="margin-top:12px">Power toggles standby. Channel keys require a compatible live TV source.</p>`:
 `<div class="panel"><h2>Pair the remote</h2><p style="margin:12px 0">Use the Android TV Remote Service on your TV to control power, volume, channels and navigation. This uses a separate TV code.</p>
 ${remoteCode?'<label>Remote code<input id="remoteCode" maxlength="6" placeholder="A1B2C3" autocapitalize="characters"></label>'+button('remoteFinish','Confirm code','full primary'):''}
 ${button('remoteBegin',remoteCode?'Get another code':'Show code on TV',remoteCode?'full':'primary full')}</div>`)
}
function modal(){
 if(!sheet)return ''
 let content=''
 if(sheet==='extra')content=`<p>Add minutes for today. Bedtime stays at ${time(data.end)}. If paused, resume separately.</p>
 <div class="actions">${[5,10,15,30].map(m=>button('bonus','+ '+m+' min','soft',`data-min="${m}"`)).join('')}</div>
 <label>Custom minutes<input type="number" id="minutes" min="1" max="120" placeholder="1–120"></label>
 ${button('bonus','Add time','primary full')}`
 if(sheet==='settings')content=`<p>KidsControl · ${esc(device.ip)}</p>
 <p>With Accessibility enabled, the TV monitors foreground app names and time. Settings and system surfaces remain accessible. Set up content filters inside each streaming app.</p>
 ${addr()}${button('move','Update TV address','full soft')}
 ${device.remote?button('relink','Pair remote again','full'):''}
 ${button('unlink','Disconnect phone','full danger')}`
 if(sheet==='stop'||sheet==='unlink')content=`<p>App and time limits will stop. ${sheet==='unlink'?'This also removes your KidsControl connection. Remove the separate Google remote pairing in TV settings if needed.':''}</p>
 ${button(sheet==='stop'?'mode':'unpair','Confirm','danger full','data-mode="off"')}`
 return `<div class="overlay"><section class="sheet"><div class="row between"><h2>${{extra:'Extra time',settings:'TV settings',stop:'End Kids mode?',unlink:'Disconnect phone?'}[sheet]}</h2>${button('close',icon('close'),'round','aria-label="Close"')}</div>${content}</section></div>`
}
function render(){
 if(!data)return
 root.className=''
 let body=''
 if(page==='today')body=today(data)
 if(page==='calendar')body=schedule(data)
 if(page==='remote')body=remote()
 if(page==='apps')body=title('App access','Only selected apps can open in Kids mode. Use each app’s own child profile for age ratings.')+
   `<div class="row between section"><h2>${data.apps.filter(a=>a.allow).length} allowed</h2>${button('refresh','Refresh')}</div>`+
   (data.apps.length?listing(data.apps,true):'<p>No apps found. Install a TV app and refresh.</p>')
 root.innerHTML=`<header class="row between">${brand}${button('settings',icon('settings'),'round','aria-label="TV settings"')}</header>
 ${!online?'<div class="banner">TV offline · Showing last update</div>':!data.guard?'<div class="banner"><b>Protection is off</b><p>Enable KidsControl in TV Accessibility settings to enforce limits.</p></div>':''}
 ${body}<nav>${Object.keys(pages).map(p=>button(p,'<i>'+icon(p)+'</i>'+pages[p],p===page?'active':'')).join('')}</nav>${modal()}`
}
const value=id=>document.getElementById(id).value.trim()
function go(p){toast.textContent='';page=p;sheet='';render();scrollTo(0,0)}
function back(){
 if(sheet){sheet='';render();return true}
 if(page!=='today'){go('today');return true}
 if(!data&&document.querySelector('#code')){pairing();return true}
 return false
}
async function sync(op='state',args={},quiet=false){
 if(busy && quiet)return
 busy=true
 const d=await call(op,args)
 busy=false
 if(d.error){
  if(!quiet)notice(d.error)
  if(op==='state' || !data && op==='move'){
   online=false
   if(!data){
    root.innerHTML=brand+title('TV offline','Wake your TV and open KidsControl. Check both devices are on the same Wi-Fi.')+addr()+button('move','Reconnect','full primary')+
     (device.remote?button('standby','Toggle TV power','full soft'):'')
   }else if(!sheet && page==='today')render()
  }
  return
 }
 online=true
 cache(d)
 data=d
 if(!quiet)sheet=''
 if(!quiet || (page==='today'&&!sheet))render()
 if(op==='schedule')notice('Schedule saved')
 if(op==='bonus')notice('Extra time added')
 if(op==='open')notice('Launch requested')
}
root.onclick=async e=>{
 const b=e.target.closest('button')
 if(!b || b.disabled)return
 const act=b.dataset.action
 if(pages[act]){go(act);return}
 if(['extra','settings','stop','unlink','close'].includes(act)){sheet=act==='close'?'':act;render();return}
 if(act==='cancel'){pairing();return}
 if(act==='refresh')return sync('state',{icons:true})
 if(act==='allow')return sync('allow',{id:b.dataset.id,value:b.getAttribute('aria-checked')!=='true'})
 if(act==='open')return sync('open',{id:b.dataset.id})
 if(act==='mode')return sync('mode',{value:b.dataset.mode})
 if(act==='home'||act==='dismiss')return sync(act)
 if(act==='bonus'){
  const minutes=Number(b.dataset.min||value('minutes'))
  if(!Number.isInteger(minutes)||minutes<1||minutes>120)return notice('Choose 1–120 minutes')
  b.disabled=true
  await sync('bonus',{minutes})
  b.disabled=false
  return
 }
 if(act==='save'){
  let q={}
  for(const p of ['wd','we']){
   const mins=k=>{const [h,m]=value(p+k).split(':').map(Number);return h*60+m}
   const start=mins('start'),end=mins('end'),limit=Number(value(p+'limit'))
   if(!(start<end))return notice('Set bedtime after the start time.')
   if(!value(p+'limit') || !Number.isInteger(limit)||limit<0||limit>1440)return notice('Enter a daily limit of 0–1440 minutes.')
   q[p]={start,end,limit}
  }
  return sync('schedule',q)
 }
 if(act==='key'||act==='standby'){
  const r=await call('key',{key:Number(b.dataset.key||26)})
  if(r.error)notice(r.error)
  return
 }
 if(act==='relink'){sheet='';device.remote=false;go('remote');return}
 let args={icons:true}
 if(act==='probe'||act==='move')args.ip=value('ip')
 if(act==='pair'||act==='remoteFinish'){
  args.code=value(act==='pair'?'code':'remoteCode')
  if(args.code.length!==6)return notice('Enter all six characters.')
 }
 b.disabled=true
 const r=await call(act,args)
 b.disabled=false
 if(r.error){
  if(act==='pair' && r.error.startsWith('No response')){
   const result=await call('recover',{icons:true})
   if(!result.error){device=await call('info');data=result;cache(data);online=true;go('today');return}
  }
  return notice(r.error)
 }
 if(act==='probe'){pairing(r.fingerprint);return}
 if(act==='remoteBegin'){remoteCode=true;render();return}
 if(act==='remoteFinish'){device.remote=true;remoteCode=false;render();return}
 if(act==='unpair'){data=null;device={ip:''};sheet='';page='today';pairing();return}
 device=await call('info')
 online=true;data=r;cache(r);go('today')
}
async function boot(){
 root.innerHTML=brand+'<p class="top">Checking your connection…</p>'
 device=await call('info')
 if(device.ip)return sync('state',{icons:true})
 const recovery=await call('recover',{icons:true})
 if(!recovery.error){device=await call('info');data=recovery;cache(data);online=true;render()}
 else pairing()
}
function wake(){if(device.ip&&!sheet&&page==='today')sync('state',{icons:true},true)}
boot()
setInterval(()=>{if(!document.hidden&&data&&!sheet&&page==='today')sync('state',{},true)},5000)
