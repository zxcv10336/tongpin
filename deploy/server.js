// 同频 · 自建后端（零依赖，Node 18+）
// 用途：不想用 Cloudflare / Supabase 时，把这一个文件丢到任何一台机器（VPS、NAS、树莓派、Termux）上跑。
//   PORT=8787 TOKEN=你的口令 node server.js
// App 里后端选「Worker」，地址填 http://你的IP:8787 ，口令填 TOKEN。
// 服务端只保存 {room, id, t, k, d}，其中 d 是已加密的密文，看不到任何内容。

const http = require('http');
const fs = require('fs');
const path = require('path');

const PORT = parseInt(process.env.PORT || '8787', 10);
const TOKEN = process.env.TOKEN || '';
const FILE = process.env.DATA || path.join(__dirname, 'data.json');

let db = { seq: 0, events: [] };
try {
  db = JSON.parse(fs.readFileSync(FILE, 'utf8'));
} catch (e) {
  db = { seq: 0, events: [] };
}

let dirty = false;
setInterval(() => {
  if (!dirty) return;
  dirty = false;
  fs.writeFile(FILE, JSON.stringify(db), () => {});
}, 1000);

function json(res, code, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(code, {
    'Content-Type': 'application/json; charset=utf-8',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': '*',
    'Access-Control-Allow-Methods': 'GET,POST,OPTIONS'
  });
  res.end(body);
}

function auth(req, url) {
  if (!TOKEN) return true;
  const h = req.headers['authorization'] || '';
  const t = url.searchParams.get('token') || '';
  return h === 'Bearer ' + TOKEN || t === TOKEN;
}

function readBody(req) {
  return new Promise((resolve) => {
    let buf = '';
    req.on('data', (c) => {
      buf += c;
      if (buf.length > 8 * 1024 * 1024) req.destroy();
    });
    req.on('end', () => resolve(buf));
  });
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://x');
  if (req.method === 'OPTIONS') return json(res, 200, { ok: true });

  if (url.pathname === '/' || url.pathname === '/health') {
    return json(res, 200, { ok: true, events: db.events.length, seq: db.seq });
  }

  if (!auth(req, url)) return json(res, 401, { error: 'bad token' });

  if (url.pathname === '/events' && req.method === 'GET') {
    const room = url.searchParams.get('room') || '';
    const since = parseInt(url.searchParams.get('since') || '0', 10);
    if (!room) return json(res, 400, { error: 'room required' });
    const list = db.events.filter((e) => e.room === room && e.seq > since).slice(0, 500);
    return json(res, 200, {
      events: list.map((e) => ({ seq: e.seq, id: e.id, t: e.t, k: e.k, d: e.d })),
      now: list.length ? list[list.length - 1].seq : since
    });
  }

  if (url.pathname === '/events' && req.method === 'POST') {
    let body;
    try {
      body = JSON.parse(await readBody(req));
    } catch (e) {
      return json(res, 400, { error: 'bad json' });
    }
    const room = body.room;
    const events = Array.isArray(body.events) ? body.events : [];
    if (!room) return json(res, 400, { error: 'room required' });
    let n = 0;
    for (const ev of events) {
      if (!ev || !ev.id && !ev.t) continue;
      if (db.events.some((x) => x.id === ev.id)) continue;
      db.seq += 1;
      db.events.push({ seq: db.seq, room, id: ev.id, t: ev.t || Date.now(), k: ev.k || '', d: ev.d || '' });
      n += 1;
    }
    dirty = true;
    return json(res, 200, { ok: true, n });
  }

  return json(res, 404, { error: 'not found' });
});

server.listen(PORT, () => {
  console.log('同频后端已启动: http://0.0.0.0:' + PORT + (TOKEN ? '  (需要口令)' : '  (无口令)'));
});
