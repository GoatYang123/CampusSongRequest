INSERT INTO app_settings (id, site_name, site_description, announcement, rules, requests_open, votes_open, updated_at)
SELECT 1,
    'HBIC校园点歌网站',
    'Share a song and a story with our campus.
用旋律连接彼此，让心意被整个校园听见。',
    'Welcome to HBIC Campus Song Request. Share a song and a story with our campus.\n欢迎来到HBIC校园点歌网站。把喜欢的旋律留在校园，也把心意说给那个人听。',
    '1. Sign in with your real name exactly as it appears on the student roster. / 学生须使用名单内的真实姓名登录。\n2. Each student may submit one song. / 每位学生仅可提交一首歌曲，请认真选择。\n3. Songs appear in Up Next only after administrator approval. / 歌曲经管理员审核通过后才会进入待播清单。\n4. Songs and messages must be appropriate for campus radio. / 歌曲与留言应健康文明，适合校园广播。\n5. You may vote once for each approved song; select again to cancel. / 每首待播歌曲每人可投一票，再次点击可取消。\n6. The station determines the final broadcast order. / 实际播放顺序由广播站根据安排确定。',
    TRUE,
    TRUE,
    CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM app_settings WHERE id = 1);
