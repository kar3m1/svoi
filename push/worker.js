// Пересыльщик уведомлений для «Свои». Ничего не хранит. Текст внутри уже зашифрован для получателя.
const HOSTS = [/^fcm\.googleapis\.com$/, /\.push\.services\.mozilla\.com$/, /\.push\.apple\.com$/, /\.notify\.windows\.com$/];
// Адрес приложения: только ему разрешено пользоваться пересыльщиком
const APP = 'https://kar3m1.github.io';

export default {
  async fetch(req) {
    const cors = { 'Access-Control-Allow-Origin': APP, 'Access-Control-Allow-Headers': 'x-endpoint,x-auth', 'Access-Control-Allow-Methods': 'POST', 'Access-Control-Max-Age': '86400', Vary: 'Origin' };
    const say = s => new Response(null, { status: s, headers: cors });
    if (req.headers.get('Origin') !== APP) return say(403);
    if (req.method === 'OPTIONS') return say(204);
    if (req.method !== 'POST') return say(405);
    let u;
    try { u = new URL(req.headers.get('x-endpoint')); } catch { return say(400); }
    if (u.protocol !== 'https:' || u.port || !HOSTS.some(h => h.test(u.hostname))) return say(400);
    const auth = req.headers.get('x-auth') || '';
    if (!auth.startsWith('vapid ')) return say(400);
    const body = await req.arrayBuffer();
    if (!body.byteLength || body.byteLength > 4096) return say(413);
    try {
      const r = await fetch(u, { method: 'POST', redirect: 'manual', body, headers: { Authorization: auth, TTL: '86400', Urgency: 'high', 'Content-Encoding': 'aes128gcm', 'Content-Type': 'application/octet-stream' } });
      return say(r.status >= 200 && r.status < 600 ? r.status : 502);
    } catch { return say(502); }
  },
};
