import os, sqlite3, secrets, hashlib, hmac, time, json, re
from datetime import datetime, timezone
from contextlib import contextmanager
from fastapi import FastAPI, HTTPException, Depends, Header
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

DB_PATH=os.getenv('COSMIC_DB','cosmic.db')
ADMIN_USERNAME=os.getenv('COSMIC_ADMIN_USERNAME','admin')
ADMIN_PASSWORD=os.getenv('COSMIC_ADMIN_PASSWORD','CHANGE_THIS_NOW')
TRIAL_SECONDS=3600
app=FastAPI(title='Cosmic Proxy Generator API', version='1.0.0')
app.add_middleware(CORSMiddleware, allow_origins=os.getenv('COSMIC_CORS_ORIGINS','*').split(','), allow_credentials=False, allow_methods=['GET','POST','PATCH','DELETE'], allow_headers=['*'])

def now(): return int(time.time())
def stamp(ts): return datetime.fromtimestamp(ts, timezone.utc).isoformat()
def connect():
    c=sqlite3.connect(DB_PATH, timeout=20); c.row_factory=sqlite3.Row; c.execute('PRAGMA foreign_keys=ON'); return c
@contextmanager
def db():
    c=connect()
    try: yield c; c.commit()
    finally: c.close()
def hash_password(p,salt=None):
    salt=salt or secrets.token_hex(16); digest=hashlib.pbkdf2_hmac('sha256',p.encode(),bytes.fromhex(salt),240000).hex(); return salt,digest
def verify_password(p,salt,digest): return hmac.compare_digest(hash_password(p,salt)[1],digest)
def init():
    with db() as c:
        c.executescript('''CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY,username TEXT UNIQUE NOT NULL,salt TEXT NOT NULL,password_hash TEXT NOT NULL,role TEXT NOT NULL DEFAULT 'user',status TEXT NOT NULL DEFAULT 'active',plan_id INTEGER,access_until INTEGER NOT NULL DEFAULT 0,trial_started INTEGER,created_at INTEGER NOT NULL,last_login INTEGER);
        CREATE TABLE IF NOT EXISTS plans(id INTEGER PRIMARY KEY,name TEXT UNIQUE NOT NULL,duration_seconds INTEGER NOT NULL,description TEXT DEFAULT '',active INTEGER NOT NULL DEFAULT 1,created_at INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS access_codes(id INTEGER PRIMARY KEY,code_hash TEXT UNIQUE NOT NULL,plan_id INTEGER NOT NULL,created_at INTEGER NOT NULL,redeemed_by INTEGER,redeemed_at INTEGER,active INTEGER NOT NULL DEFAULT 1,FOREIGN KEY(plan_id) REFERENCES plans(id),FOREIGN KEY(redeemed_by) REFERENCES users(id));
        CREATE TABLE IF NOT EXISTS sessions(token_hash TEXT PRIMARY KEY,user_id INTEGER NOT NULL,expires_at INTEGER NOT NULL,FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE);
        CREATE TABLE IF NOT EXISTS audit(id INTEGER PRIMARY KEY,actor_id INTEGER,action TEXT NOT NULL,detail TEXT NOT NULL,created_at INTEGER NOT NULL);
        ''')
        salt,digest=hash_password(ADMIN_PASSWORD)
        row=c.execute('SELECT id FROM users WHERE username=?',(ADMIN_USERNAME,)).fetchone()
        if not row: c.execute('INSERT INTO users(username,salt,password_hash,role,status,access_until,created_at) VALUES(?,?,? ,\'admin\',\'active\',?,?)',(ADMIN_USERNAME,salt,digest,2**62,now()))
        if not c.execute('SELECT id FROM plans LIMIT 1').fetchone():
            c.execute('INSERT INTO plans(name,duration_seconds,description,created_at) VALUES(?,?,?,?)',('Starter 30 days',30*86400,'Example plan; edit or replace in admin panel',now()))
init()
class Credentials(BaseModel): username:str=Field(min_length=3,max_length=40); password:str=Field(min_length=8,max_length=128)
class PlanIn(BaseModel): name:str=Field(min_length=2,max_length=60); duration_seconds:int=Field(gt=0,le=31536000); description:str=''
class CodeIn(BaseModel): plan_id:int; quantity:int=Field(default=1,ge=1,le=100)
class UserUpdate(BaseModel): status:str|None=None; plan_id:int|None=None; access_until:int|None=None
class RedeemIn(BaseModel): code:str=Field(min_length=8,max_length=100)

def audit(c,actor,action,detail): c.execute('INSERT INTO audit(actor_id,action,detail,created_at) VALUES(?,?,?,?)',(actor,action,detail,now()))
def get_user(c,uid):
    r=c.execute('SELECT u.*,p.name plan_name FROM users u LEFT JOIN plans p ON p.id=u.plan_id WHERE u.id=?',(uid,)).fetchone()
    if not r: raise HTTPException(401,'Account not found')
    return dict(r)
def auth(authorization:str|None=Header(default=None)):
    if not authorization or not authorization.startswith('Bearer '): raise HTTPException(401,'Login required')
    token=authorization[7:]
    with db() as c:
        s=c.execute('SELECT user_id,expires_at FROM sessions WHERE token_hash=?',(hashlib.sha256(token.encode()).hexdigest(),)).fetchone()
        if not s or s['expires_at']<now(): raise HTTPException(401,'Session expired')
        u=get_user(c,s['user_id'])
        if u['status']!='active': raise HTTPException(403,'Account disabled')
        return u
def admin(u=Depends(auth)):
    if u['role']!='admin': raise HTTPException(403,'Admin only')
    return u
def public_user(u):
    active=u['role']=='admin' or u['access_until']>now()
    return {'id':u['id'],'username':u['username'],'role':u['role'],'status':u['status'],'plan':u['plan_name'],'access_until':u['access_until'],'access_active':active,'trial_started':u['trial_started'],'created_at':u['created_at']}
def issue_session(c,uid):
    token=secrets.token_urlsafe(40); c.execute('INSERT INTO sessions(token_hash,user_id,expires_at) VALUES(?,?,?)',(hashlib.sha256(token.encode()).hexdigest(),uid,now()+30*86400)); return token
@app.get('/health')
def health(): return {'ok':True,'service':'Cosmic Proxy Generator API'}
@app.post('/auth/register')
def register(x:Credentials):
    username=x.username.strip().lower()
    if not re.fullmatch(r'[a-z0-9_.-]{3,40}',username): raise HTTPException(400,'Use 3-40 letters, numbers, dots, underscores or hyphens')
    salt,digest=hash_password(x.password); t=now()
    with db() as c:
        try: c.execute('INSERT INTO users(username,salt,password_hash,trial_started,access_until,created_at,last_login) VALUES(?,?,?,?,?,?,?)',(username,salt,digest,t,t+TRIAL_SECONDS,t,t))
        except sqlite3.IntegrityError: raise HTTPException(409,'Username already exists')
        uid=c.execute('SELECT id FROM users WHERE username=?',(username,)).fetchone()['id']; audit(c,uid,'register','Created account with one-time 1-hour trial'); token=issue_session(c,uid); u=get_user(c,uid)
    return {'token':token,'user':public_user(u)}
@app.post('/auth/login')
def login(x:Credentials):
    with db() as c:
        r=c.execute('SELECT * FROM users WHERE username=?',(x.username.strip().lower(),)).fetchone()
        if not r or not verify_password(x.password,r['salt'],r['password_hash']): raise HTTPException(401,'Invalid username or password')
        if r['status']!='active': raise HTTPException(403,'Account disabled')
        c.execute('UPDATE users SET last_login=? WHERE id=?',(now(),r['id'])); token=issue_session(c,r['id']); u=get_user(c,r['id'])
    return {'token':token,'user':public_user(u)}
@app.get('/auth/me')
def me(u=Depends(auth)): return public_user(u)
@app.post('/auth/logout')
def logout(authorization:str|None=Header(default=None),u=Depends(auth)):
    token=authorization[7:]
    with db() as c: c.execute('DELETE FROM sessions WHERE token_hash=?',(hashlib.sha256(token.encode()).hexdigest(),))
    return {'ok':True}
@app.post('/access/redeem')
def redeem(x:RedeemIn,u=Depends(auth)):
    code_hash=hashlib.sha256(x.code.strip().upper().encode()).hexdigest()
    with db() as c:
        r=c.execute('SELECT * FROM access_codes WHERE code_hash=? AND active=1 AND redeemed_by IS NULL',(code_hash,)).fetchone()
        if not r: raise HTTPException(400,'Invalid, inactive or already-used access code')
        p=c.execute('SELECT * FROM plans WHERE id=? AND active=1',(r['plan_id'],)).fetchone()
        if not p: raise HTTPException(400,'Plan unavailable')
        current=get_user(c,u['id']); until=max(now(),current['access_until'])+p['duration_seconds']
        c.execute('UPDATE users SET plan_id=?,access_until=? WHERE id=?',(p['id'],until,u['id'])); c.execute('UPDATE access_codes SET redeemed_by=?,redeemed_at=? WHERE id=?',(u['id'],now(),r['id'])); audit(c,u['id'],'redeem_code',f"Plan {p['name']} until {until}"); updated=get_user(c,u['id'])
    return public_user(updated)
@app.get('/plans')
def plans(u=Depends(auth)):
    with db() as c: return [dict(r) for r in c.execute('SELECT id,name,duration_seconds,description FROM plans WHERE active=1 ORDER BY id')]
@app.get('/admin/overview')
def overview(a=Depends(admin)):
    with db() as c:
        return {'users':c.execute("SELECT COUNT(*) FROM users WHERE role='user'").fetchone()[0],'active_access':c.execute("SELECT COUNT(*) FROM users WHERE role='user' AND status='active' AND access_until> ?",(now(),)).fetchone()[0],'expired':c.execute("SELECT COUNT(*) FROM users WHERE role='user' AND access_until<=?",(now(),)).fetchone()[0],'unused_codes':c.execute('SELECT COUNT(*) FROM access_codes WHERE active=1 AND redeemed_by IS NULL').fetchone()[0],'plans':c.execute('SELECT COUNT(*) FROM plans WHERE active=1').fetchone()[0]}
@app.get('/admin/users')
def users(a=Depends(admin),q:str=''):
    with db() as c:
        rows=c.execute("SELECT u.*,p.name plan_name FROM users u LEFT JOIN plans p ON p.id=u.plan_id WHERE u.role='user' AND username LIKE ? ORDER BY created_at DESC LIMIT 500",('%'+q+'%',)).fetchall()
        return [public_user(dict(r)) for r in rows]
@app.patch('/admin/users/{uid}')
def update_user(uid:int,x:UserUpdate,a=Depends(admin)):
    allowed={'active','disabled'}
    with db() as c:
        u=get_user(c,uid); fields=[]; vals=[]
        if x.status is not None:
            if x.status not in allowed: raise HTTPException(400,'status must be active or disabled')
            fields.append('status=?'); vals.append(x.status)
        if x.plan_id is not None:
            if not c.execute('SELECT id FROM plans WHERE id=?',(x.plan_id,)).fetchone(): raise HTTPException(404,'Plan not found')
            fields.append('plan_id=?'); vals.append(x.plan_id)
        if x.access_until is not None: fields.append('access_until=?'); vals.append(x.access_until)
        if not fields: raise HTTPException(400,'No changes supplied')
        vals.append(uid); c.execute('UPDATE users SET '+','.join(fields)+' WHERE id=?',vals); audit(c,a['id'],'update_user',f'user={uid} changes={x.model_dump(exclude_none=True)}'); return public_user(get_user(c,uid))
@app.get('/admin/plans')
def admin_plans(a=Depends(admin)):
    with db() as c: return [dict(r) for r in c.execute('SELECT * FROM plans ORDER BY id DESC')]
@app.post('/admin/plans')
def create_plan(x:PlanIn,a=Depends(admin)):
    with db() as c:
        try: cur=c.execute('INSERT INTO plans(name,duration_seconds,description,created_at) VALUES(?,?,?,?)',(x.name,x.duration_seconds,x.description,now()))
        except sqlite3.IntegrityError: raise HTTPException(409,'Plan name already exists')
        audit(c,a['id'],'create_plan',x.name); return {'id':cur.lastrowid,**x.model_dump(),'active':1}
@app.patch('/admin/plans/{pid}')
def toggle_plan(pid:int,active:bool,a=Depends(admin)):
    with db() as c:
        if not c.execute('UPDATE plans SET active=? WHERE id=?',(int(active),pid)).rowcount: raise HTTPException(404,'Plan not found')
        audit(c,a['id'],'toggle_plan',f'{pid} active={active}'); return {'ok':True}
@app.post('/admin/codes')
def create_codes(x:CodeIn,a=Depends(admin)):
    with db() as c:
        if not c.execute('SELECT id FROM plans WHERE id=? AND active=1',(x.plan_id,)).fetchone(): raise HTTPException(404,'Active plan not found')
        codes=[]
        for _ in range(x.quantity):
            code='COS-'+secrets.token_hex(8).upper(); codes.append(code); c.execute('INSERT INTO access_codes(code_hash,plan_id,created_at) VALUES(?,?,?)',(hashlib.sha256(code.encode()).hexdigest(),x.plan_id,now()))
        audit(c,a['id'],'create_codes',f'plan={x.plan_id} quantity={x.quantity}'); return {'codes':codes}
@app.get('/admin/codes')
def list_codes(a=Depends(admin)):
    with db() as c: return [dict(r) for r in c.execute('SELECT ac.id,p.name plan,ac.created_at,ac.redeemed_by,ac.redeemed_at,ac.active FROM access_codes ac JOIN plans p ON p.id=ac.plan_id ORDER BY ac.id DESC LIMIT 500')]
@app.patch('/admin/codes/{cid}')
def toggle_code(cid:int,active:bool,a=Depends(admin)):
    with db() as c:
        if not c.execute('UPDATE access_codes SET active=? WHERE id=?',(int(active),cid)).rowcount: raise HTTPException(404,'Code not found')
        audit(c,a['id'],'toggle_code',f'{cid} active={active}'); return {'ok':True}
@app.get('/admin/audit')
def audit_logs(a=Depends(admin)):
    with db() as c: return [dict(r) for r in c.execute('SELECT * FROM audit ORDER BY id DESC LIMIT 300')]
