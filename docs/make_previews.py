from pathlib import Path
import json

OUT = Path(__file__).parent / "previews"
OUT.mkdir(parents=True, exist_ok=True)

CSS = """
:root {
  --blue:#0052D9; --blue-soft:#E8F1FF; --bg:#F3F5F8; --card:#ffffff;
  --ink:#1D2129; --ink2:#4E5969; --ink3:#86909C; --line:#E5E6EB;
  --green:#00A870; --warn:#D54941; --dark:#0F1B2D; --soft:#8FB4FF;
}
* { box-sizing:border-box; margin:0; padding:0; }
body { width:390px; background:var(--bg); color:var(--ink);
  font-family:-apple-system,BlinkMacSystemFont,"PingFang SC","Microsoft YaHei",sans-serif; overflow:hidden; }
.phone { position:relative; width:390px; background:var(--bg); }
.top { height:62px; background:#ffffff; padding:16px 18px; display:flex; align-items:center; border-bottom:.5px solid var(--line); }
.top .col { flex:1; }
.top h1 { font-size:20px; font-weight:600; }
.top p { font-size:12px; color:var(--ink3); margin-top:2px; }
.gear { width:34px; height:34px; border-radius:10px; display:flex; align-items:center; justify-content:center; color:var(--ink2); }
.content { padding:16px; height:calc(var(--h) - 132px); overflow:hidden; }
.card { background:var(--card); border-radius:14px; padding:16px; }
.avatar { width:44px; height:44px; border-radius:10px; background:var(--blue-soft); color:var(--blue);
  display:flex; align-items:center; justify-content:center; font-size:22px; font-weight:700; }
.row { display:flex; align-items:center; gap:10px; }
.muted { color:var(--ink3); font-size:12px; line-height:18px; }
.strong { font-weight:600; }
.chip { display:inline-flex; align-items:center; gap:5px; border-radius:20px; padding:4px 9px; background:rgba(255,255,255,.18); color:#ffffff; font-size:11px; }
.dot { width:6px; height:6px; border-radius:50%; background:var(--green); }
.btn { background:var(--blue); color:#ffffff; border:0; border-radius:8px; padding:10px 14px; font-size:13px; }
.btn-green { background:var(--green); }
.btn-ghost { background:#ffffff; color:var(--ink2); border:1px solid var(--line); border-radius:8px; padding:10px 14px; font-size:13px; }
.field { background:#F7F8FA; border:1px solid var(--line); border-radius:10px; padding:12px; color:var(--ink); font-size:13px; }
.bottom { position:absolute; top:calc(var(--h) - 70px); left:0; right:0; width:100%; height:70px; background:#ffffff; border-top:.5px solid var(--line); display:flex; }
.nav { flex:1; display:flex; flex-direction:column; align-items:center; justify-content:center; gap:3px; color:var(--ink3); font-size:12px; }
.nav.active { color:var(--blue); }
.nav .box { width:22px; height:22px; border-radius:7px; border:1.5px solid currentColor; display:flex; align-items:center; justify-content:center; font-size:12px; }
.wm { position:absolute; inset:0; pointer-events:none; z-index:30; overflow:hidden; }
.wm span { position:absolute; width:340px; transform:rotate(-27deg); color:rgba(255,255,255,.58);
  text-shadow:0 1px 5px rgba(15,27,45,.35); font-size:18px; font-weight:600; letter-spacing:1.5px; white-space:nowrap; }
.wm b { color:rgba(255,255,255,.82); }
.suggest { background:#F7F8FA; border-radius:10px; padding:12px; margin-top:8px; color:var(--ink2); font-size:13px; }
.file-row { background:#ffffff; border-radius:12px; padding:14px; display:flex; align-items:center; gap:10px; margin-bottom:8px; }
.icon { width:22px; height:22px; border-radius:7px; background:var(--blue-soft); color:var(--blue); display:flex; align-items:center; justify-content:center; font-size:13px; }
.step { display:flex; gap:9px; align-items:flex-start; }
.no { width:26px; height:26px; border-radius:7px; background:var(--blue-soft); color:var(--blue); display:flex; align-items:center; justify-content:center; font-size:11px; font-weight:700; }
.code { background:#1D2129; border-radius:10px; padding:12px; color:#E5E6EB; font-family:ui-monospace,Menlo,monospace; font-size:10.5px; line-height:17px; }
"""

NAV = [("对话","💬",0), ("文件","▤",1), ("语音","♪",2), ("部署","☁",3), ("我的","○",4)]

def bottom(active):
    items = "".join(
        f"<div class='nav {'active' if i==active else ''}'><div class='box'>{glyph}</div><span>{label}</span></div>"
        for label, glyph, i in NAV
    )
    return f"<div class='bottom'>{items}</div>"

def watermark(height):
    return ""

def shell(title, subtitle, active, body, height):
    return f"""<!doctype html><html><head><meta charset='utf-8'><style>{CSS}</style></head>
<body><div class='phone' style='height:{height}px; --h:{height}px'>
  <div class='top'><div class='col'><h1>{title}</h1><p>{subtitle}</p></div><div class='gear'>⚙</div></div>
  {body}
  {bottom(active)}
  {watermark(height)}
</div></body></html>"""

chat_body = """
<div class='content' style='padding-top:86px;'>
  <div class='card'>
    <div style='font-size:22px; font-weight:600;'>今天想做什么？</div>
    <p class='muted' style='margin-top:6px;'>读写文件、抓网页、直接朗读。所有操作都在本机完成。</p>
    <div class='suggest'>读一下工作区里有什么文件</div>
    <div class='suggest'>帮我写一个 hello.txt，内容是今天的日期</div>
    <div class='suggest'>把这句话朗读出来：晚上好，今天辛苦了。</div>
  </div>
</div>
<div style='position:absolute; left:16px; right:16px; bottom:88px; display:flex; gap:8px; align-items:center;'>
  <div class='field' style='flex:1; height:46px; display:flex; align-items:center;'>输入消息…</div>
  <div style='width:46px; height:46px; border-radius:14px; background:var(--blue); color:#ffffff; display:flex; align-items:center; justify-content:center; font-size:20px;'>↑</div>
</div>
"""

files_body = """
<div class='content'>
  <div class='row' style='justify-content:space-between; margin-bottom:14px;'>
    <div><div style='font-size:17px; font-weight:600;'>工作区</div><p class='muted'>App 私有目录 · 可从手机导入文件</p></div>
    <button class='btn'>＋ 导入</button>
  </div>
  <div class='file-row'><div class='icon'>T</div><div style='flex:1;'><div>hello.txt</div><div class='muted'>21 B · 12-05 13:20</div></div>›</div>
  <div class='file-row'><div class='icon'>M</div><div style='flex:1;'><div>notes.md</div><div class='muted'>1.2 KB · 12-05 12:48</div></div>›</div>
  <div class='file-row'><div class='icon'>♪</div><div style='flex:1;'><div>speech.mp3</div><div class='muted'>8.6 KB · 12-05 12:30</div></div>›</div>
  <div class='file-row'><div class='icon'>▸</div><div style='flex:1;'><div>资料</div><div class='muted'>目录</div></div>›</div>
</div>
"""

voice_body = """
<div class='content'>
  <div class='card'>
    <div style='font-size:18px; font-weight:600;'>系统语音</div>
    <p class='muted' style='margin:4px 0 16px;'>用手机自带 TTS 朗读；退出页面也会在后台播放，通知栏可停止。</p>
    <div class='field' style='height:150px; line-height:22px;'>晚上好，今天辛苦了。</div>
    <div class='row' style='margin-top:14px;'>
      <span style='font-size:13px; color:var(--ink2);'>语速</span>
      <div style='flex:1; height:4px; border-radius:4px; background:var(--line); margin:0 10px;'><div style='width:50%; height:100%; background:var(--blue); border-radius:4px;'></div></div>
      <span style='font-size:12px; color:var(--ink3);'>1.0x</span>
    </div>
    <div class='row' style='margin-top:16px; gap:10px;'>
      <button class='btn' style='flex:1;'>▶ 朗读</button>
      <button class='btn-ghost' style='flex:1;'>停止</button>
    </div>
    <p class='muted' style='margin-top:8px;'>11 / 2000 字</p>
  </div>
</div>
"""

deploy_body = """
<div class='content' style='padding-bottom:86px;'>
  <div class='card' style='background:var(--dark); color:#ffffff; margin-bottom:10px;'>
    <div class='row' style='justify-content:space-between;'><div style='font-size:19px; font-weight:600;'>部署概览</div><div class='chip'><span class='dot'></span>已连接</div></div>
    <p style='font-size:12px; color:#B8C2D1; margin-top:6px; line-height:18px;'>账号和积分放到你的服务器。默认 400 分，管理员能改，普通账号只读。</p>
    <div class='row' style='margin-top:12px;'><div style='font-size:28px; font-weight:700;'>400</div><div style='font-size:12px; color:#B8C2D1; padding-top:8px;'>积分</div></div>
  </div>
  <div class='card' style='margin-bottom:10px;'>
    <div class='step'><div class='no'>01</div><div><div class='strong'>在服务器执行命令</div><div class='muted'>Linux、Node.js 18+；脚本会装成 systemd 服务</div></div></div>
    <div class='code' style='margin-top:10px;'>curl -fsSL https://raw.githubusercontent.com/cvcxx000/agent-app/main/server/install.sh | sudo bash -s -- --port 8787 --credits 400</div>
  </div>
  <div class='card' style='margin-bottom:10px;'>
    <div class='step'><div class='no'>02</div><div><div class='strong'>连接服务器</div><div class='muted'>公网地址形如 http://1.2.3.4:8787</div></div></div>
    <div class='field' style='margin-top:10px;'>http://127.0.0.1:8787</div>
    <div class='row' style='margin-top:10px; gap:8px;'><button class='btn' style='flex:1;'>测试连接</button><button class='btn-ghost' style='flex:1;'>只保存</button></div>
    <p style='font-size:12px; color:var(--green); margin-top:8px;'>连接成功 · v1.1.0 · 1 个账号 · 默认 400 分</p>
  </div>
  <div class='card'>
    <div class='step'><div class='no'>03</div><div><div class='strong'>管理员权限</div><div class='muted'>只有 admin 能改默认积分和账号积分</div></div></div>
    <div class='file-row' style='margin-top:10px;'><div class='avatar' style='width:36px; height:36px; font-size:16px;'>A</div><div style='flex:1;'><div>admin@local</div><div class='muted'>admin · 400 分</div></div></div>
    <div class='field' style='margin-top:10px;'>新账号默认积分：400</div>
    <button class='btn btn-green' style='width:100%; margin-top:10px;'>保存默认积分</button>
    <div class='row' style='margin-top:10px; gap:8px;'>
      <div class='field' style='flex:1.4;'>账号邮箱</div>
      <div class='field' style='flex:.6;'>积分</div>
    </div>
    <button class='btn-ghost' style='width:100%; margin-top:10px;'>设置这个账号的积分</button>
  </div>
</div>
"""

me_body = """
<div class='content'>
  <div class='card' style='margin-bottom:12px;'>
    <div class='row'>
      <div class='avatar'>A</div>
      <div><div style='font-size:16px; font-weight:600;'>admin@local</div><div class='muted'>云端账号 · 管理员</div></div>
    </div>
    <div class='row' style='margin-top:16px;'><div style='font-size:30px; font-weight:700;'>400</div><div class='muted' style='padding-top:8px;'>积分</div><div style='flex:1;'></div><div class='muted'>1 分 = 1000 tokens</div></div>
  </div>
  <div class='card' style='padding:0;'>
    <div class='field' style='border:0; border-radius:0; border-bottom:.5px solid var(--line);'>模型　 gpt-4o-mini</div>
    <div class='field' style='border:0; border-radius:0; border-bottom:.5px solid var(--line);'>接口　 https://api.openai.com/v1</div>
    <div class='field' style='border:0; border-radius:0; border-bottom:.5px solid var(--line);'>密钥　 已配置</div>
    <div class='field' style='border:0; border-radius:0; border-bottom:.5px solid var(--line);'>服务端　 http://127.0.0.1:8787</div>
    <div class='field' style='border:0; border-radius:0;'>默认积分　 400 分</div>
  </div>
  <div class='card' style='background:#F7F8FA; margin-top:12px;'>
    <p class='muted'>账号和积分在服务器记账。默认积分由管理员改；普通账号只能看自己的积分，服务端会拒绝越权修改。</p>
  </div>
</div>
"""

pages = [
    ("chat", "Agent", "gpt-4o-mini", 0, chat_body, 720),
    ("files", "工作区", "本机工作区", 1, files_body, 560),
    ("voice", "系统语音", "后台播放", 2, voice_body, 580),
    ("deploy", "部署", "后端与管理员", 3, deploy_body, 1120),
    ("me", "我的", "云端账号 · 管理员", 4, me_body, 720),
]

heights = {}
for slug, title, subtitle, active, body, height in pages:
    (OUT / f"{slug}.html").write_text(shell(title, subtitle, active, body, height), encoding="utf-8")
    heights[slug] = height
(OUT / "heights.json").write_text(json.dumps(heights), encoding="utf-8")
print("wrote", len(pages), "previews")
