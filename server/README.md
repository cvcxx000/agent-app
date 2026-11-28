# Agent Server

轻量账号与积分服务，Node.js 18+，无第三方依赖，JSON 文件存储。

默认每个新账号 **400 积分**。管理员可以改默认积分、改任意账号积分；普通账号只能看自己的积分，不能改。

## 一键部署

Ubuntu / Debian：

```bash
curl -fsSL https://deb.nodesource.com/setup_20.x | sudo bash -
sudo apt-get install -y nodejs
curl -fsSL https://raw.githubusercontent.com/cvcxx000/agent-app/main/server/install.sh | sudo bash -s -- --port 8787 --credits 400
```

装完会创建 systemd 服务 `agent-server`，并输出健康检查地址。

指定管理员密码（可选，推荐）：

```bash
curl -fsSL https://raw.githubusercontent.com/cvcxx000/agent-app/main/server/install.sh | sudo bash -s -- --port 8787 --credits 400 --admin-pass '你的密码'
```

不指定密码时，服务保持未初始化，打开 App「部署」页设置管理员密码和初始积分。

## 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/health` | 健康检查、是否已初始化、默认积分 |
| POST | `/api/setup` | 首次初始化管理员 |
| POST | `/api/register` | 注册普通账号 |
| POST | `/api/login` | 登录，返回 token |
| GET | `/api/me` | 当前账号与积分 |
| POST | `/api/usage` | 扣积分，1 分 = 1000 token |
| GET | `/api/admin/users` | 管理员看账号列表 |
| POST | `/api/admin/credits` | 管理员改指定账号积分 |
| POST | `/api/admin/config` | 管理员改默认积分 |

除健康检查、初始化、注册、登录外，都要 `Authorization: Bearer <token>`。

## 运维

```bash
sudo systemctl status agent-server
sudo journalctl -u agent-server -f
sudo systemctl restart agent-server
```

数据在 `/opt/agent-server/data/db.json`，备份这个文件即可。
