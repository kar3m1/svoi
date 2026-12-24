const C='svoi-4',F=['./','manifest.webmanifest','icon-192.png','icon-512.png','icon-mask.png','icon-180.png','config.json'];
addEventListener('install',e=>{skipWaiting();e.waitUntil(caches.open(C).then(c=>c.addAll(F)))});
addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C).map(x=>caches.delete(x)))).then(()=>clients.claim())));
addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET'||u.origin!==location.origin)return;
 e.respondWith(fetch(e.request).then(r=>{if(r.ok){const c=r.clone();e.waitUntil(caches.open(C).then(x=>x.put(e.request.mode==='navigate'?'./':e.request,c)))}return r}).catch(()=>caches.match(e.request.mode==='navigate'?'./':e.request)))});
addEventListener('push',e=>e.waitUntil((async()=>{let d={};try{d=e.data.json()}catch{}
 const w=await clients.matchAll({type:'window'}),apple=/iPhone|iPad|Macintosh.*Safari/.test(navigator.userAgent)&&!/Chrome/.test(navigator.userAgent);
 if(!apple&&w.some(c=>c.visibilityState==='visible'))return;
 await registration.showNotification(String(d.t||'Свои').slice(0,60),{body:String(d.b||'').slice(0,240),icon:'icon-192.png',tag:String(d.c||'svoi'),renotify:true,data:{c:String(d.c||'')}})})()));
addEventListener('notificationclick',e=>{e.notification.close();const c=e.notification.data?.c;e.waitUntil(clients.matchAll({type:'window'}).then(async w=>{if(w[0]){w[0].postMessage({go:c});return w[0].focus()}return clients.openWindow('./#chat-'+c)}))});
