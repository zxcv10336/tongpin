// 同频 · Cloudflare Worker 后端（配 D1 数据库，免费额度足够两个人用一辈子）
// 部署：
//   1. npm i -g wrangler && wrangler login
//   2. wrangler d1 create tongpin           → 把返回的 database_id 填进 wrangler.toml
//   3. wrangler d1 execute tongpin --remote --file=schema.sql
//   4. 可选：wrangler secret put TOKEN      → 与 App 里「口令」一致
//   5. wrangler deploy                      → 得到 https://tongpin.xxx.workers.dev
// App 里后端选「Worker」，地址填上面那个域名。

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const cors = {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Headers': '*',
      'Access-Control-Allow-Methods': 'GET,POST,OPTIONS'
    };
    const j = (o, s = 200) => new Response(JSON.stringify(o), {
      status: s,
      headers: { ...cors, 'Content-Type': 'application/json' }
    });

    if (request.method === 'OPTIONS') return new Response(null, { headers: cors });

    if (url.pathname === '/' || url.pathname === '/health') {
      return new Response('tongpin ok', { headers: cors });
    }

    if (env.TOKEN) {
      const h = request.headers.get('authorization') || '';
      const t = url.searchParams.get('token') || '';
      if (h !== 'Bearer ' + env.TOKEN && t !== env.TOKEN) return j({ error: 'bad token' }, 401);
    }

    if (url.pathname === '/events' && request.method === 'GET') {
      const room = url.searchParams.get('room') || '';
      const since = parseInt(url.searchParams.get('since') || '0', 10);
      if (!room) return j({ error: 'room required' }, 400);
      const { results } = await env.DB.prepare(
        'SELECT seq,id,t,k,d FROM ev WHERE room=? AND seq>? ORDER BY seq ASC LIMIT 500'
      ).bind(room, since).all();
      const now = results.length ? results[results.length - 1].seq : since;
      return j({ events: results, now });
    }

    if (url.pathname === '/events' && request.method === 'POST') {
      let body;
      try {
        body = await request.json();
      } catch (e) {
        return j({ error: 'bad json' }, 400);
      }
      const room = body.room;
      const events = Array.isArray(body.events) ? body.events : [];
      if (!room) return j({ error: 'room required' }, 400);
      const stmt = env.DB.prepare('INSERT OR IGNORE INTO ev(room,id,t,k,d) VALUES(?,?,?,?,?)');
      const batch = events.map((e) => stmt.bind(room, e.id, e.t || Date.now(), e.k || '', e.d || ''));
      if (batch.length) await env.DB.batch(batch);
      return j({ ok: true, n: batch.length });
    }

    return j({ error: 'not found' }, 404);
  }
};
