"""Exercise packaged WebView pages with a simulated, asynchronous Android bridge."""
from pathlib import Path
from playwright.sync_api import sync_playwright

repo = Path(__file__).resolve().parents[1]
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler
from functools import partial
from threading import Thread
server = ThreadingHTTPServer(("127.0.0.1",0),partial(SimpleHTTPRequestHandler,directory=repo/"assets"))
Thread(target=server.serve_forever,daemon=True).start()
bridge = """
window.fixture = {
  paired:false,guard:true,ip:'192.168.1.24',fingerprint:'AE831FC7E406AC33',code:'349370',
  mode:'kids',limit:60,used:1080000,left:2520000,bonus:0,start:420,end:1200,reason:'',
  wd:{start:420,end:1200,limit:60},we:{start:540,end:1260,limit:90},
  apps:['YouTube Kids','Disney+','Netflix','PBS Kids'].map((name,i)=>({name,id:'pkg'+i,allow:true}))
}
window.log=[]
window.Device={call:(id,s)=>{
 const q=JSON.parse(s)
 log.push(q)
 let d=fixture
 if(q.op==='info')d={ip:d.paired?d.ip:'',remote:false}
 if(q.op==='recover')d={error:'No pair'}
 if(q.op==='pair')fixture.paired=true
 if(q.op==='mode')fixture.mode=q.value
 if(q.op==='bonus')fixture.bonus+=q.minutes
 if(q.op==="request")fixture.requested=true
 if(q.op==='allow')fixture.apps.find(a=>a.id===q.id).allow=q.value
 setTimeout(()=>receive(id,JSON.parse(JSON.stringify(d))),10)
}}
"""
def test(p):
    browser=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
    errors=[]
    for kind in ['phone','tv']:
        tv=kind=='tv'
        page=browser.new_page(viewport=dict(width=1280,height=720) if tv else dict(width=390,height=844))
        page.set_default_timeout(3000)
        page.on('pageerror',lambda e:errors.append(e))
        page.on('console',lambda e:print(e.text) if e.type=='error' else None)
        page.add_init_script(bridge)
        page.goto(f'http://127.0.0.1:{server.server_port}/{kind}.html')
        def snap(tag):
            page.wait_for_timeout(250)
            assert page.evaluate('document.documentElement.scrollWidth<=innerWidth')
            page.screenshot(path=str(repo/'build'/f'{kind}-{tag}.png'))
        def click(action):
            page.locator(f'[data-action="{action}"]').first.click()
            page.wait_for_timeout(50)
        snap('setup')
        if tv:
            assert page.evaluate('document.activeElement.id')=='access'
            page.evaluate('fixture.paired=true;update()')
            snap('home')
            page.keyboard.press('ArrowRight')
            page.keyboard.press('Enter')
            assert page.evaluate("log.some(q=>q.op==='open'&&q.id==='pkg1')")
            page.keyboard.press('ArrowUp')
            page.keyboard.press('Enter')
            page.wait_for_selector('text=Request sent')
            page.evaluate("fixture.reason='Bedtime';update()")
            page.wait_for_selector('text=Good night',state="visible")
            assert not page.locator('.card').count()
        else:
            page.fill('#ip','192.168.1.24')
            click('probe')
            page.fill('#code','349370')
            click('pair')
            snap('home')
            click('mode')
            page.wait_for_selector('text=Resume')
            click('extra')
            click('bonus')
            assert page.evaluate('fixture.bonus')==5
            click('apps')
            click('allow')
            assert not page.evaluate('fixture.apps[0].allow')
            click('calendar')
            snap('schedule')
            page.fill('#wdend','06:00')
            click('save')
            assert not page.evaluate("log.some(q=>q.op==='schedule')")
            page.fill('#wdend','19:30')
            click('save')
            assert page.evaluate("log.some(q=>q.op==='schedule'&&q.wd.end===1170)")
            click('remote')
            click('remoteBegin')
            page.fill('#remoteCode','A123B4')
            click('remoteFinish')
            snap('remote')
            page.locator('[data-key="166"]').click()
            assert page.evaluate("log.some(q=>q.op==='key'&&q.key===166)")
            page.set_viewport_size(dict(width=320,height=640))
            click('today')
            snap('small')
    assert not errors,errors
    browser.close()
    print('Phone and TV interface checks passed')

with sync_playwright() as p:
    test(p)
