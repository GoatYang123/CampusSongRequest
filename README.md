# 校园点歌系统（Java 版） | Campus Song Request (Java)

## 完整功能已转移至[CampusServices](https://github.com/GoatYang123/CampusServices)
一个支持学生点歌、管理员审核、投票与播放记录的校园点歌系统。<br>
A campus song request system with student submissions, administrator review, voting, and playback history.

包含两个可独立使用的版本：<br>
Two editions are included and can be used independently:

| 版本 / Edition | 目录 / Directory | 适用场景 / Use case | 存储方式 / Storage |
| --- | --- | --- | --- |
| 本地 Java 程序版<br>Local Java CLI | `local-java/` | 课堂演示、单机运行<br>Classroom demos and standalone use | TXT 名单 + TSV 点歌记录<br>TXT roster + TSV song requests |
| 多人服务器 Web 版<br>Multi-user Web Server | `server/` | 手机/电脑浏览器、校园局域网或公网服务器<br>Mobile/desktop browsers, campus LAN, or public server | TXT 名单 + H2 数据库<br>TXT roster + H2 database |

## 一、功能概览 | Features

### 学生端 | Student Site

- 学生姓名登录，只有 TXT 名单内的姓名可以登录。<br>Students sign in by name; only names in the TXT roster are accepted.
- 姓名经过 NFKC 规范化后，以 SHA-256 / HMAC-SHA-256 生成哈希标识。<br>Names are normalized with NFKC and identified using SHA-256 / HMAC-SHA-256 hashes.
- 每位学生只能提交一首歌曲；退出、重启、换浏览器仍受限制。<br>Each student may submit only one song; the limit persists across sign-outs, restarts, and browsers.
- 提交歌曲名称、歌手、留言或祝福。<br>Students can submit a song title, artist, message, or dedication.
- 点歌须经管理员审核通过，才会出现在公开待播清单中。<br>Requests appear in the public upcoming playlist only after administrator approval.
- 查看公告、点歌规则、待播清单和播放历史。<br>Students can view announcements, request rules, the upcoming playlist, and playback history.
- 每首待播歌曲每人可投一票，再次点击可取消。<br>Each student can vote once per upcoming song and click again to withdraw the vote.
- 公共列表对学生姓名进行脱敏展示。<br>Student names are masked in public lists.
- 浅蓝、薰衣草紫与青色 WebGL 丝绸光带背景，支持鼠标交互、30 FPS 限制、后台暂停、减少动态效果设置及静态回退。<br>A pale-blue, lavender, and cyan WebGL silk-ribbon background supports pointer interaction, a 30 FPS cap, background-tab pausing, reduced-motion preferences, and a static fallback.
- 响应式页面，手机和电脑均可使用。<br>The responsive interface works on both mobile and desktop devices.

### 管理端 | Admin Console

- 管理员账号密码登录。<br>Administrators sign in with a username and password.
- 搜索、筛选点歌记录，查看完整学生姓名和留言。<br>Search and filter requests, and view full student names and messages.
- 审核通过或拒绝点歌，标记已播放、恢复待播放、删除记录。<br>Approve or reject requests, mark songs as played, restore them to upcoming, or delete records.
- 单个添加或删除学生，并同步更新 `students.txt`。<br>Add or remove individual students and synchronize changes to `students.txt`.
- 上传 UTF-8 TXT 批量添加学生，自动跳过已有及文件内重复姓名。<br>Upload a UTF-8 TXT file to add students in bulk, automatically skipping existing and duplicate names.
- 修改公告和点歌规则。<br>Edit announcements and song request rules.
- 全局开放或关闭点歌、投票。<br>Enable or disable song requests and voting globally.
- 查看最近 100 条操作日志。<br>View the 100 most recent activity log entries.

### 多人并发与数据安全 | Concurrency and Data Security

- “一人一次”由数据库 `student_hash UNIQUE` 唯一约束强制执行，不依赖浏览器缓存。<br>The one-request-per-student rule is enforced by the database `student_hash UNIQUE` constraint, not browser storage.
- 投票由 `(song_id, student_hash)` 联合主键防重复。<br>The `(song_id, student_hash)` composite primary key prevents duplicate votes.
- 使用服务端 `HttpSession`，登录时更换 Session。<br>Server-side `HttpSession` is used, with session rotation on sign-in.
- 写操作需要 CSRF Token；Session Cookie 默认 `HttpOnly`、`SameSite=Strict`。<br>Write operations require a CSRF token; session cookies default to `HttpOnly` and `SameSite=Strict`.
- 数据库记录持久化，服务重启不会丢失。<br>Database records persist across service restarts.
- 服务器版默认使用 HMAC-SHA-256 和独立密钥，避免直接枚举常见姓名哈希。<br>The server edition uses HMAC-SHA-256 with a separate secret to prevent direct enumeration of common name hashes.

> **注意 | Note：**按需求，当前学生端只有姓名、没有密码，因此只能验证“姓名在名单内”，不能证明操作者就是该学生本人。若用于严格身份认证场景，应继续接入学校统一身份认证、微信身份或独立验证码。<br>
> The student site currently uses names without passwords. It verifies roster membership, not the person's identity. For strict authentication, integrate school single sign-on, WeChat identity, or a dedicated verification-code flow.

## 二、本地 Java 程序版 | Local Java CLI Edition

### 环境 | Requirements

安装 JDK 17 或更高版本，无需 Maven、数据库或其他依赖。<br>
Install JDK 17 or later. Maven, a database, and other dependencies are not required.

### 运行 | Run

Windows：双击 `run.bat`，或在该目录执行：<br>
Windows: double-click `run.bat`, or run the following in this directory:

```bat
run.bat
```

macOS / Linux：

```bash
chmod +x run.sh
./run.sh
```

首次编译后进入姓名登录界面。示例名单中的 `张三`、`李四`、`王五` 等可以登录。<br>
After the first build, the name sign-in screen opens. Sample roster names such as `张三`, `李四`, and `王五` can sign in.

自定义名单和数据文件：<br>
To use custom roster and data files:

```bash
java -cp out CampusMelodyCli --students=/path/students.txt --data=/path/songs.tsv
```

### 本地版功能 | Local Edition Features

1. 提交点歌。<br>Submit song requests.
2. 查看待播清单。<br>View the upcoming playlist.
3. 查看播放历史。<br>View playback history.
4. 修改播放状态（用于本地管理演示）。<br>Change playback status for local administration demos.
5. 退出学生登录。<br>Sign out of the student session.

点歌记录保存在 `local-java/data/songs.tsv`，文本字段使用 Base64 包装，避免制表符和换行破坏记录。删除该文件会清空本地记录，请先备份。<br>
Requests are stored in `local-java/data/songs.tsv`. Text fields are wrapped in Base64 so tabs and line breaks do not corrupt records. Deleting this file clears local records; back it up first.

## 三、多人服务器 Web 版：本地启动 | Multi-user Web Server: Local Setup

### 1. 环境 | Requirements

- JDK 17+。
- 不需要预装 Maven：项目内的 `mvnw` / `mvnw.cmd` 会下载 Maven。<br>Maven does not need to be preinstalled; the included `mvnw` / `mvnw.cmd` wrapper downloads it.
- 不需要安装数据库：H2 数据库文件由程序自动创建。<br>No database installation is required; the application creates the H2 database file automatically.

### 2. 修改名单 | Edit the Roster

编辑 `server/students.txt`，每行一个学生姓名，使用 UTF-8 编码：<br>
Edit `server/students.txt` in UTF-8, with one student name per line:

```text
张三
李四
王五
```

空行和以 `#` 开头的行会忽略。名单文件修改后，程序会在下一次访问时自动重新加载。规范化后重复的姓名应在名单中去除。<br>
Blank lines and lines beginning with `#` are ignored. The roster reloads automatically on the next request after changes. Remove names that become duplicates after normalization.

也可以在管理后台的“学生管理”中直接增删学生，或上传 TXT 批量添加。批量导入会跳过已有姓名和文件内重复姓名，保留其他新姓名；单个文件最大 1 MB、最多 5,000 行。<br>
You can also add or remove students in the admin console, or upload a TXT roster. Bulk import skips existing and in-file duplicate names while retaining other new names. Each file may be at most 1 MB and 5,000 lines.

### 3. 启动 | Start

Windows：<br>
Windows:

```bat
cd server
mvnw.cmd spring-boot:run
```

macOS / Linux：

```bash
cd server
chmod +x mvnw
./mvnw spring-boot:run
```

浏览器访问：<br>
Open in a browser:

- 学生端 / Student site：`http://localhost:7100/`
- 管理端 / Admin console：`http://localhost:7100/admin.html`

本地默认管理员：`admin` / `admin123`。**部署到服务器前必须修改。**<br>
Local default administrator: `admin` / `admin123`. **Change these credentials before deploying to a server.**

也可以构建可独立运行的 JAR：<br>
You can also build a standalone JAR:

```bash
./mvnw clean package
java -jar target/campus-melody.jar
```

Windows 使用 `mvnw.cmd clean package`。<br>
On Windows, use `mvnw.cmd clean package`.

### 4. 可选预览启动器 | Optional Preview Launcher

已安装 Node.js 时，可使用：<br>
If Node.js is installed, run:

```bash
npm run dev -- --host 0.0.0.0 --port 7100
```

该命令先构建 JAR，再启动同一个 Java 服务，并非另写一套 Node 后端。<br>
This command builds the JAR and starts the same Java service; it does not create a separate Node.js backend.

## 四、部署到服务器 | Server Deployment

### 方案 A：直接部署 JAR | Option A: Deploy the JAR Directly

1. 在服务器安装 JDK 17+，开放安全组/防火墙中的 TCP `7100` 端口。<br>Install JDK 17+ on the server and open TCP port `7100` in the security group/firewall.
2. 上传 `server/target/campus-melody.jar` 和 `students.txt`。<br>Upload `server/target/campus-melody.jar` and `students.txt`.
3. 准备持久化目录并设置环境变量：<br>Prepare the persistent directory and set environment variables:

```bash
mkdir -p /opt/campus-melody/data
cp campus-melody.jar /opt/campus-melody/
cp students.txt /opt/campus-melody/
cd /opt/campus-melody

export CAMPUS_ADMIN_USERNAME=admin
export CAMPUS_ADMIN_PASSWORD='替换为足够长的随机密码 / replace-with-a-long-random-password'
export CAMPUS_STUDENTS_FILE=/opt/campus-melody/students.txt
export CAMPUS_DATA_DIR=/opt/campus-melody/data
export SERVER_PORT=7100
export SERVER_ADDRESS=0.0.0.0

java -jar campus-melody.jar
```

建议使用 `systemd` 或 Supervisor 守护进程，并配置日志轮转。学生名单、数据库和 `data/hash-secret.key` 都应定期备份。<br>
Use `systemd` or Supervisor to keep the service running and configure log rotation. Back up the student roster, database, and `data/hash-secret.key` regularly.

### 方案 B：Docker Compose（推荐） | Option B: Docker Compose (Recommended)

服务器安装 Docker 与 Docker Compose 后：<br>
After installing Docker and Docker Compose on the server:

```bash
cd server
export CAMPUS_ADMIN_PASSWORD='替换为足够长的随机密码 / replace-with-a-long-random-password'
docker compose up --build -d
```

访问 `http://服务器IP:7100/`。Compose 使用命名卷 `campus-data` 保存数据库与哈希密钥，并只读挂载 `students.txt`。<br>
Visit `http://SERVER_IP:7100/`. Compose stores the database and hash secret in the named volume `campus-data` and mounts `students.txt` as read-only.

查看日志：<br>
View logs:

```bash
docker compose logs -f
```

停止服务（数据卷默认保留）：<br>
Stop the service (the data volume is retained by default):

```bash
docker compose down
```

不要使用 `docker compose down -v`，除非已经备份并确定要删除全部点歌数据。<br>
Do not use `docker compose down -v` unless you have a backup and intend to delete all song request data.

### 环境变量 | Environment Variables

| 变量 / Variable | 默认值 / Default | 用途 / Purpose |
| --- | --- | --- |
| `SERVER_PORT` | `7100` | 服务监听端口<br>Server listening port |
| `SERVER_ADDRESS` | `0.0.0.0` | 监听地址，允许多机访问<br>Listening address for access from other machines |
| `CAMPUS_STUDENTS_FILE` | `./students.txt` | UTF-8 学生名单路径<br>Path to the UTF-8 student roster |
| `CAMPUS_DATA_DIR` | `./data` | 数据库与自动密钥目录<br>Directory for the database and generated secret |
| `CAMPUS_ADMIN_USERNAME` | `admin` | 管理员账号<br>Administrator username |
| `CAMPUS_ADMIN_PASSWORD` | `admin123` | 管理员密码，生产必须修改<br>Administrator password; must be changed in production |
| `CAMPUS_HASH_SECRET` | 空 / Empty | 可选，至少 32 字符的 HMAC 密钥<br>Optional HMAC secret of at least 32 characters |
| `SESSION_COOKIE_SECURE` | `false` | HTTPS 部署时设为 `true`<br>Set to `true` for HTTPS deployments |
| `CAMPUS_DB_PASSWORD` | 空 / Empty | 嵌入式 H2 数据库密码<br>Embedded H2 database password |

未设置 `CAMPUS_HASH_SECRET` 时，程序会在数据目录自动生成随机 `hash-secret.key`。无论使用哪种方式，**密钥生成后必须保持不变并妥善备份**。更换密钥会改变所有学生哈希，使已有点歌和投票记录无法与新登录会话对应。<br>
If `CAMPUS_HASH_SECRET` is not set, the application generates a random `hash-secret.key` in the data directory. **Keep this secret unchanged and back it up securely.** Rotating it changes every student hash, preventing existing requests and votes from matching new sign-in sessions.

### HTTPS 与 Nginx | HTTPS and Nginx

`deploy/nginx.conf.example` 提供了反向代理示例：<br>
`deploy/nginx.conf.example` provides a reverse-proxy example:

1. 将域名、证书路径改为实际值。<br>Replace the domain and certificate paths with your actual values.
2. Nginx 将 HTTPS 请求转发到 `127.0.0.1:7100`。<br>Nginx forwards HTTPS requests to `127.0.0.1:7100`.
3. 设置 `SESSION_COOKIE_SECURE=true` 并重启 Java 服务。<br>Set `SESSION_COOKIE_SECURE=true` and restart the Java service.
4. 服务器防火墙只需公开 `80/443`，不要再向公网暴露 `7100`。<br>Only ports `80/443` need to be public; do not expose port `7100` to the internet.

## 五、数据与规则说明 | Data and Rule Details

- H2 文件数据库位于 `data/campus-melody.mv.db`。<br>The H2 file database is stored at `data/campus-melody.mv.db`.
- 当前限制是“每名学生整个数据周期内一首”，不是“每天一首”。<br>The current limit is one song per student for the entire data lifecycle, not one song per day.
- 管理员删除某条点歌后，对应唯一约束随之删除，该学生可以重新点歌。<br>When an administrator deletes a request, its unique constraint is removed and that student can submit again.
- 标记已播放不会释放点歌次数。<br>Marking a song as played does not release the student's submission slot.
- 当前版本适合一个 Java 服务实例同时处理多名用户；不要让多个实例同时写同一个 H2 文件。若要多实例水平扩展，应改用 MySQL/PostgreSQL，并保留现有唯一约束。<br>This version supports many concurrent users on one Java service instance. Do not let multiple instances write to the same H2 file. For horizontal scaling, migrate to MySQL/PostgreSQL and preserve the existing unique constraints.
- 备份时同时保存数据库、名单和哈希密钥；不要只备份程序 JAR。<br>Back up the database, roster, and hash secret together; do not back up only the application JAR.

## 六、测试 | Testing

服务器版包含单元测试和集成测试，覆盖：<br>
The server edition includes unit and integration tests covering:

- 名单外学生拒绝登录。<br>Rejection of students who are not on the roster.
- 一人仅可提交一次，退出再登录仍不可重复。<br>One submission per student, including after signing out and back in.
- 投票与取消投票。<br>Voting and vote withdrawal.
- 学生无法访问管理接口。<br>Prevention of student access to admin APIs.
- 点歌审核前、拒绝后不公开展示，审核通过后进入待播清单。<br>Requests remain private before approval and after rejection, and enter the upcoming playlist after approval.
- TXT 批量添加、已有及文件内重复姓名跳过、异常导入不产生部分写入。<br>TXT bulk import, duplicate skipping, and prevention of partial writes after import errors.
- 写操作的 CSRF 校验。<br>CSRF validation for write operations.
- 12 个线程同时用同一学生哈希提交，数据库仍只产生一条记录。<br>Twelve threads submitting the same student hash concurrently still produce only one database record.

执行：<br>
Run:

```bash
./mvnw test
```

Windows：

```bat
mvnw.cmd test
```

## 七、主要目录 | Project Structure

```text
CampusSongRequest/
├── local-java/
│   ├── src/CampusMelodyCli.java   # 本地控制台完整程序 / Complete local CLI application
│   ├── students.txt               # 本地版名单 / Local edition roster
│   ├── run.bat / run.sh
├── server/
│   ├── src/main/java/campus/melody/
│   │   ├── service/               # 登录、哈希、点歌、投票业务 / Sign-in, hashing, requests, and voting
│   │   ├── repository/            # JDBC 数据访问 / JDBC data access
│   │   └── web/                   # REST API、会话与 CSRF / REST APIs, sessions, and CSRF
│   ├── src/main/resources/
│   │   ├── schema.sql             # 唯一约束与数据表 / Unique constraints and tables
│   │   └── static/                # 学生端、后台、背景、CSS、JS / Student site, admin, background, CSS, and JS
│   ├── src/test/                  # 自动化测试 / Automated tests
│   ├── Dockerfile
│   ├── docker-compose.yml
│   └── deploy/nginx.conf.example
└── README.md
```

功能参考 / Feature reference：[gwjcfls/Campus-Melody-Link](https://github.com/gwjcfls/Campus-Melody-Link)。<br>
本项目为 Java 独立实现，并非将原 PHP 项目逐行翻译。<br>
This project is an independent Java implementation, not a line-by-line translation of the original PHP project.
