import WS from 'ws';import {execFileSync} from 'child_process';import fs from 'fs';const z=ms=>new Promise(r=>setTimeout(r,ms));
const conn=async port=>{let t;for(let i=0;i<20&&!t;i++){t=await fetch(`http://127.0.0.1:${port}/json`).then(r=>r.json()).then(l=>l.find(x=>x.url.includes('/svoi/'))).catch(()=>0);if(!t)await z(1500)}const ws=new WS(t.webSocketDebuggerUrl);await new Promise(r=>ws.on('open',r));let n=0;const w={};ws.on('message',d=>{const m=JSON.parse(d);w[m.id]?.(m)});const send=(method,params={})=>{const id=++n;return new Promise((k,no)=>{setTimeout(()=>no(Error('нет ответа')),25000);w[id]=m=>k(m.result);ws.send(JSON.stringify({id,method,params}))})};
return{ev:async x=>{const r=await send('Runtime.evaluate',{expression:`(async()=>{const q=s=>document.querySelector(s),w=ms=>new Promise(r=>setTimeout(r,ms));${x}})()`,awaitPromise:true,returnByValue:true,userGesture:true});return r.exceptionDetails?'EXC '+r.exceptionDetails.exception?.description:r.result.value},shot:async f=>fs.writeFileSync('out/'+f,Buffer.from((await send('Page.captureScreenshot')).data,'base64'))}};
const step=async(t,f)=>console.log(t+':',JSON.stringify(await f().catch(e=>'FAIL '+e.message)));
const A=await conn(9301),B=await conn(9302),reg=n=>`q('.who2 button').click();q('#wn').value='${n}';q('#wm').value='test@example.com';q('dialog .pri').click();await w(500);q('dialog .pri').click();await w(800);`;
await step('env',()=>A.ev(`return [navigator.userAgent,!!SvoiDesk,typeof require,Notification.permission,document.visibilityState]`));
const inv=await A.ev(reg('Аня')+`q('#new').click();await w(300);q('#cn').value='Проверка EXE';q('dialog .pri').click();await w(600);const i=q('#iv').value;[...document.querySelectorAll('dialog button')].at(-1).click();return i`);
await step('join',()=>B.ev(reg('Борис')+`q('#join').click();await w(300);q('#cc').value=${JSON.stringify(inv)};q('dialog .pri').click();await w(5000);return [q('#st').textContent,q('#net').textContent]`));
const say=t=>B.ev(`q('#text').value='${t}';q('#send').requestSubmit();await w(4000);return JSON.parse(localStorage.svoi).out.length`);
await step('message',async()=>[await say('Привет с ПК'),await A.ev(`return q('#log').textContent`)]);
await step('mic',()=>A.ev(`const s=await navigator.mediaDevices.getUserMedia({audio:true});s.getTracks().forEach(t=>t.stop());return 'ok'`));
await A.shot('1.png');
await A.ev(`self.NN=[];const O=Notification;self.Notification=class extends O{constructor(t,o){super(t,o);self.last=this;this.onshow=()=>NN.push('shown');this.onerror=()=>NN.push('error');NN.push(t+'|'+o.body)}};return 1`);
await step('close window',async()=>execFileSync('powershell',['-c','(Get-Process -Id (Get-NetTCPConnection -LocalPort 9301 -State Listen).OwningProcess).CloseMainWindow()'])+'');await z(2500);
await step('closed to tray',()=>A.ev(`return document.visibilityState`));
await z(60000);await step('notify in tray',async()=>[await say('Ты тут?'),await A.ev(`return NN`)]);
await step('click opens',()=>A.ev(`last.onclick();await w(1500);return [document.visibilityState,q('#tt').textContent]`));
await step('sessions/device',()=>A.ev(`q('#set').click();await w(200);[...document.querySelectorAll('.menu button')].find(b=>/ессии|essions|esije/.test(b.textContent)).click();await w(500);return q('#ses').textContent`));process.exit()
