const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const PORT = Number(process.env.PORT || 8787);
const DATA_DIR = process.env.DATA_DIR || path.join(process.cwd(), 'data');
const DEFAULT_CREDITS = Number(process.env.DEFAULT_CREDITS || 400);
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD || '';
const ADMIN_EMAIL = process.env.ADMIN_EMAIL || 'admin@local';
const VERSION = '1.0.0';

fs.mkdirSync(DATA_DIR, { recursive: true });
const DB_FILE = path.join(DATA_DIR, 'db.json');

let db = {
  initialized: false,
  defaultCredits: DEFAULT_CREDITS,
  users: [],
  tokens: {},
};

function load() {
  if (fs.existsSync(DB_FILE)) {
    try { db = JSON.parse(fs.readFileSync(DB_FILE, 'utf8')); } catch (e) { console.error('db read failed', e); }
  }
  db.users = db.users || [];
  db.tokens = db.tokens || {};
  if (!db.defaultCredits) db.defaultCredits = DEFAULT_CREDITS;
}
function save() {
  const tmp = DB_FILE + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(db, null, 2));
  fs.renameSync(tmp, DB_FILE);
}
function hash(password, salt) {
  return crypto.scryptSync(String(password), salt, 32).toString('hex');
}
function newToken() {
  return crypto.randomBytes(32).toString('hex');
}
function userByToken(req) {
  const auth = req.headers['authorization'] || '';
  const token = auth.startsWith('Bearer ') ? auth.slice(7) : '';
  const email = db.tokens[token];
  if (!email) return null;
  return db.users.find(u => u.email === email) || null;
}
function publicUser(u) {
  return { email: u.email, credits: u.credits, role: u.role, createdAt: u.createdAt };
}
function json(res, code, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(code, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type, Authorization',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
  });
  res.end(body);
}
function readBody(req) {
  return new Promise((resolve, reject) => {
    let raw = '';
    req.on('data', chunk => {
      raw += chunk;
      if (raw.length > 1_000_000) { reject(new Error('body too large')); req.destroy(); }
    });
    req.on('end', () => {
      if (!raw) return resolve({});
      try { resolve(JSON.parse(raw)); } catch (e) { reject(new Error('invalid json')); }
    });
    req.on('error', reject);
  });
}
function createUser(email, password, role, credits) {
  const salt = crypto.randomBytes(16).toString('hex');
  const user = {
    email: email.trim().toLowerCase(),
    salt,
    passwordHash: hash(password, salt),
    credits,
    role,
    createdAt: new Date().toISOString(),
  };
  db.users.push(user);
  return user;
}
function issue(user) {
  const token = newToken();
  db.tokens[token] = user.email;
  save();
  return { token, user: publicUser(user) };
}
function adminOnly(req, res) {
  const user = userByToken(req);
  if (!user) { json(res, 401, { ok: false, error: '未登录' }); return null; }
  if (user.role !== 'admin') { json(res, 403, { ok: false, error: '只有管理员可以修改' }); return null; }
  return user;
}
function initFromEnv() {
  if (db.initialized || !ADMIN_PASSWORD) return;
  createUser(ADMIN_EMAIL, ADMIN_PASSWORD, 'admin', db.defaultCredits);
  db.initialized = true;
  save();
  console.log(`admin initialized: ${ADMIN_EMAIL}`);
}

load();
initFromEnv();

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host || 'localhost'}`);
  const method = req.method;
  if (method === 'OPTIONS') return json(res, 204, {});

  try {
    if (method === 'GET' && url.pathname === '/api/health') {
      return json(res, 200, {
        ok: true,
        version: VERSION,
        initialized: db.initialized,
        defaultCredits: db.defaultCredits,
        users: db.users.length,
      });
    }

    if (method === 'POST' && url.pathname === '/api/setup') {
      const body = await readBody(req);
      if (db.initialized) return json(res, 409, { ok: false, error: '已经初始化过了' });
      const password = String(body.adminPassword || '').trim();
      if (password.length < 6) return json(res, 400, { ok: false, error: '管理员密码至少 6 位' });
      const credits = Number.isFinite(Number(body.defaultCredits)) ? Math.max(0, Math.floor(Number(body.defaultCredits))) : 400;
      db.defaultCredits = credits;
      const admin = createUser(String(body.adminEmail || ADMIN_EMAIL), password, 'admin', credits);
      db.initialized = true;
      save();
      return json(res, 200, { ok: true, ...issue(admin) });
    }

    if (method === 'POST' && url.pathname === '/api/register') {
      const body = await readBody(req);
      if (!db.initialized) return json(res, 409, { ok: false, error: '服务还没初始化' });
      const email = String(body.email || '').trim().toLowerCase();
      const password = String(body.password || '');
      if (!email || !email.includes('@')) return json(res, 400, { ok: false, error: '邮箱格式不对' });
      if (password.length < 6) return json(res, 400, { ok: false, error: '密码至少 6 位' });
      if (db.users.some(u => u.email === email)) return json(res, 409, { ok: false, error: '账号已存在' });
      const user = createUser(email, password, 'user', db.defaultCredits);
      return json(res, 200, { ok: true, ...issue(user) });
    }

    if (method === 'POST' && url.pathname === '/api/login') {
      const body = await readBody(req);
      const email = String(body.email || '').trim().toLowerCase();
      const password = String(body.password || '');
      const user = db.users.find(u => u.email === email);
      if (!user || hash(password, user.salt) !== user.passwordHash) {
        return json(res, 401, { ok: false, error: '账号或密码不对' });
      }
      return json(res, 200, { ok: true, ...issue(user) });
    }

    if (method === 'GET' && url.pathname === '/api/me') {
      const user = userByToken(req);
      if (!user) return json(res, 401, { ok: false, error: '未登录' });
      return json(res, 200, { ok: true, user: publicUser(user) });
    }

    if (method === 'POST' && url.pathname === '/api/usage') {
      const user = userByToken(req);
      if (!user) return json(res, 401, { ok: false, error: '未登录' });
      const body = await readBody(req);
      const tokens = Math.max(0, Math.floor(Number(body.tokens || 0)));
      const cost = Math.max(1, Math.ceil(tokens / 1000));
      if (user.credits < cost) return json(res, 402, { ok: false, error: '积分不足', credits: user.credits, cost });
      user.credits -= cost;
      save();
      return json(res, 200, { ok: true, credits: user.credits, cost });
    }

    if (method === 'GET' && url.pathname === '/api/admin/users') {
      const admin = adminOnly(req, res);
      if (!admin) return;
      return json(res, 200, { ok: true, users: db.users.map(publicUser), defaultCredits: db.defaultCredits });
    }

    if (method === 'POST' && url.pathname === '/api/admin/credits') {
      const admin = adminOnly(req, res);
      if (!admin) return;
      const body = await readBody(req);
      const email = String(body.email || '').trim().toLowerCase();
      const credits = Math.max(0, Math.floor(Number(body.credits || 0)));
      const target = db.users.find(u => u.email === email);
      if (!target) return json(res, 404, { ok: false, error: '账号不存在' });
      target.credits = credits;
      save();
      return json(res, 200, { ok: true, user: publicUser(target) });
    }

    if (method === 'POST' && url.pathname === '/api/admin/config') {
      const admin = adminOnly(req, res);
      if (!admin) return;
      const body = await readBody(req);
      const credits = Math.max(0, Math.floor(Number(body.defaultCredits || 0)));
      db.defaultCredits = credits;
      save();
      return json(res, 200, { ok: true, defaultCredits: db.defaultCredits });
    }

    return json(res, 404, { ok: false, error: '接口不存在' });
  } catch (e) {
    return json(res, 400, { ok: false, error: e.message || '请求失败' });
  }
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`agent-server listening on :${PORT}`);
  console.log(`health: http://127.0.0.1:${PORT}/api/health`);
});
