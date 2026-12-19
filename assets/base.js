const root=document.querySelector('#app'), toast=document.querySelector('#toast')
const paths={
 today:'M3 10 12 3 21 10V20H15V14H9V20H3Z',
 apps:'M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z',
 clock:'M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12M12 6V12L16 14',
 calendar:'M5 5H19Q21 5 21 7V19Q21 21 19 21H5Q3 21 3 19V7Q3 5 5 5M3 10H21M8 3V7M16 3V7M8 15H10M14 15H16',
 remote:'M8 2H16Q19 2 19 5V19Q19 22 16 22H8Q5 22 5 19V5Q5 2 8 2M15 9A3 3 0 1 1 9 9A3 3 0 1 1 15 9M10 16H14',
 tv:'M4 4H20Q22 4 22 6V16Q22 18 20 18H4Q2 18 2 16V6Q2 4 4 4M8 21H16',
 pause:'M8 5V19M16 5V19', play:'M6 4V20L19 12Z',plus:'M5 12H19M12 5V19',
 right:'M9 6L15 12L9 18',up:'M6 15L12 9L18 15',left:'M15 6L9 12L15 18',down:'M6 9L12 15L18 9',
 back:'M9 5L3 11L9 17M3 11H15Q21 11 21 19',
 check:'M4 12L10 18L20 6',close:'M6 6L18 18M6 18L18 6',power:'M12 2V12M6 5A9 9 0 1 0 18 5',
 mute:'M3 9H7L12 5V19L7 15H3ZM16 10L21 15M16 15L21 10',
 minus:'M5 12H19',media:'M3 5L12 12L3 19ZM16 5V19M21 5V19',
 settings:'M3 7H6M12 7H21M3 17H12M18 17H21M12 7A3 3 0 1 1 6 7A3 3 0 1 1 12 7M18 17A3 3 0 1 1 12 17A3 3 0 1 1 18 17',
 shield:'M12 2L21 6V11Q21 18 12 22Q3 18 3 11V6ZM8 12L11 15L16 9',
}
const icon=name=>`<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${name==='pause'?3:1.9}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${paths[name]}"/></svg>`
const brand='<div class="brand"><i class="logo"></i>KidsControl</div>'
const esc=x=>String(x).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;')
const duration=ms=>{
 const m=Math.ceil(ms/60000)
 return m<60?m+' min':Math.floor(m/60)+'h'+(m%60?' '+m%60+'m':'')
}
const time=m=>((Math.floor(m/60)%12)||12)+':'+String(m%60).padStart(2,'0')+(m%1440>=720?' pm':' am')
const fingerprint=f=>f?esc(f.match(/.{1,4}/g).join(' ')):'…'
const icons=new Map()
function cache(d){for(const a of d.apps||[])if(a.icon)icons.set(a.id,a.icon)}
function tile(a){
 return icons.has(a.id)?`<img alt="" class="appicon" src="data:image/png;base64,${icons.get(a.id)}">`:`<span class="appicon">${esc(a.name[0])}</span>`
}
let seq=0,timer
const pending=new Map()
function call(op,args={}){
 return new Promise(resolve=>{
  pending.set(++seq,resolve)
  Device.call(seq,JSON.stringify({op,...args}))
 })
}
function receive(id,d){const fn=pending.get(id);pending.delete(id);if(fn)fn(d)}
function notice(text){
 toast.textContent=text;clearTimeout(timer)
 timer=setTimeout(()=>toast.textContent='',2300)
}
