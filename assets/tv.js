let state={},settings=false,last='',busy=false
function render(){
 const d=state
 const setup=!d.paired||settings
 const head=`<header class="row between">${brand}<div class="row">${d.paired&&!d.guard?'Protection offline':d.paired&&d.mode==='off'?'Kids mode off':''}
 ${d.paired?`<button id="settings">${icon(settings?'left':'settings')}${settings?'Go back':'TV setup'}</button>`:'Family TV'}</div></header>`
 const cat='<img class="cat" alt="" src="cosmo.svg">'
 let body
 if(setup){
  body=`<section class="setup">${cat}
  <div class="eyebrow">${d.paired?'Your connection':'Welcome aboard'}</div>
  <h1>${d.paired?'Phone paired':'Link your phone'}</h1>
  <p>${d.problem?esc(d.problem):!d.ip?'Join the same home Wi-Fi as your phone.':d.paired?'Use the parent app to manage viewing hours, apps and extra time.':'Open KidsControl on your Android phone. Enter the TV address and compare the TV ID before sharing the code.'}</p>
  <div class="pair"><div>TV address<span>${esc(d.ip||'Offline')}</span></div>
  ${d.paired?'':'<div>Pairing code<span class="code">'+esc(d.code)+'</span></div>'}</div>
  <div class="finger">TV ID &nbsp; ${fingerprint(d.fingerprint)}</div></section>
  <div class="row between footer"><div><h2>${d.guard?'Protection connected':'Enable protection'}</h2>
  <p>${d.guard?'KidsControl can check the foreground app and time.':'Allow KidsControl in Accessibility to check app names and time.'}</p></div>
  <button id="access">${icon('shield')} Accessibility</button></div>`
 }else{
  const off=d.mode==='off',blocked=!!d.reason
  const title=blocked?d.reason:off?'Ready to explore?':d.left<60000?'Last minute!':duration(d.left)+' left'
  const sub=off?'Your parent can start Kids mode from their phone.':blocked?
   (d.reason==='Before viewing hours'?'Come back at '+time(d.start)+'.':d.reason==='Bedtime'?'Good night. See you tomorrow!':'Take a break or ask a parent for more time.'):
   'Pick a favorite to watch until '+time(d.end)+'.'
  body=`<section class="hero">${cat}<div class="eyebrow">${blocked?'Break time':off?'Welcome back':'Today’s watch time'}</div>
  <h1 class="${title.length>14?'long':''}">${esc(title)}</h1><p>${sub}</p></section>
  <div class="row between section"><h2>${blocked?'Time for a little adventure offline':'Your apps'}</h2>
  ${!off?'<button id="request" class="primary">'+icon(d.requested?'check':'plus')+(d.requested?'Request sent':'Ask for time')+'</button>':''}</div>
  ${blocked?'<p>Your parent can check your request in KidsControl.</p>':d.apps.length?
    '<div class="grid">'+d.apps.map(a=>`<button class="card" data-app="${esc(a.id)}" id="app-${esc(a.id)}">${tile(a)}<span class="ellipsis">${esc(a.name)}</span></button>`).join('')+'</div>':
    '<p>Ask your parent to choose apps on their phone.</p>'}
  ${!d.guard?'<p class="hint">Open TV setup to enable protection. Other apps are not restricted yet.</p>':''}`
 }
 const html=head+body
 if(last===html)return
 last=html
 const old=document.activeElement.id
 root.innerHTML=html
 const focus=document.getElementById(old)||document.querySelector('.card, #access')||document.getElementById('request')||document.querySelector('button')
 if(focus)focus.focus({preventScroll:true})
}
async function update(op='state',args={}){
 if(busy && op==='state')return
 busy=true
 const d=await call(op,args)
 busy=false
 if(d.error)return notice(d.error)
 if(d.apps){
  const missing=!args.icons&&d.apps.some(a=>!icons.has(a.id)&&!(state.apps||[]).some(old=>old.id===a.id))
  state=d;cache(d);render()
  if(missing)wake()
 }
}
root.onclick=e=>{
 const b=e.target.closest('button')
 if(!b)return
 if(b.id==='settings'){settings=!settings;render();scrollTo(0,0)}
 if(b.id==='request'&&!state.requested)update('request')
 if(b.id==='access')update('settings')
 if(b.dataset.app)update('open',{id:b.dataset.app})
}
function nav(key){
 const b=document.activeElement
 if(key==='Enter'){if(b)b.click();return}
 const buttons=Array.from(document.querySelectorAll('button'))
 const center=el=>{const r=el.getBoundingClientRect();return [r.left+r.width/2,r.top+r.height/2]}
 const [x,y]=center(b)
 let best=null,score=Infinity
 for(const el of buttons){
  const [xx,yy]=center(el),dx=xx-x,dy=yy-y
  const dist={Left:-dx,Right:dx,Up:-dy,Down:dy}[key]
  const cross=Math.abs(['Left','Right'].includes(key)?dy:dx)
  if(dist>8 && (cross<12 || ['Up','Down'].includes(key)) && dist+cross*.26<score){
   best=el;score=dist+cross*.26
  }
 }
 if(best){best.focus({preventScroll:true});best.scrollIntoView({block:'center'})}
}
document.onkeydown=e=>{if(e.key.startsWith('Arrow')||e.key==='Enter'){e.preventDefault();nav(e.key.replace('Arrow',''))}}
function back(){if(settings){settings=false;render();return true}return false}
function wake(){update('state',{icons:true})}
wake()
setInterval(()=>{if(!document.hidden)update()},1500)
