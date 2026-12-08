from __future__ import annotations
import os, re, uuid, json, shutil, subprocess, asyncio
from pathlib import Path
from typing import Optional, Literal
import httpx
from fastapi import FastAPI, UploadFile, File, Form, Header, HTTPException
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field

APP = FastAPI(title="HOANG SUB API", version="0.2.0")
DATA = Path(os.getenv("DATA_DIR", "./data")).resolve(); DATA.mkdir(parents=True, exist_ok=True)
MAX_MB = int(os.getenv("MAX_UPLOAD_MB", "1024"))
JOBS: dict[str, dict] = {}


def auth(authorization: Optional[str]):
    expected = os.getenv("APP_API_TOKEN", "").strip()
    if not expected or expected == "replace-with-a-long-random-token":
        raise HTTPException(503, "Backend is not secured: set a unique APP_API_TOKEN before use")
    if authorization != f"Bearer {expected}":
        raise HTTPException(401, "Invalid app token")


def ffmpeg(*args: str):
    p = subprocess.run(["ffmpeg", "-y", *args], capture_output=True, text=True)
    if p.returncode:
        raise HTTPException(500, "FFmpeg failed: " + p.stderr[-1800:])


def srt_time(seconds: float) -> str:
    ms = max(0, round(seconds * 1000)); h, ms = divmod(ms, 3600000); m, ms = divmod(ms, 60000); s, ms = divmod(ms, 1000)
    return f"{h:02}:{m:02}:{s:02},{ms:03}"


def parse_srt(text: str):
    text = text.lstrip('\ufeff').replace('\r\n','\n').replace('\r','\n').strip()
    blocks = re.split(r'\n\s*\n', text)
    out=[]
    for b in blocks:
        lines=b.splitlines(); ti=next((i for i,x in enumerate(lines) if '-->' in x),None)
        if ti is None: continue
        mt=re.search(r'(\d{2}:\d{2}:\d{2}[,.]\d{3})\s*-->\s*(\d{2}:\d{2}:\d{2}[,.]\d{3})',lines[ti])
        if not mt: continue
        out.append({'index':len(out)+1,'start':mt.group(1).replace('.',','),'end':mt.group(2).replace('.',','),'text':'\n'.join(lines[ti+1:]).strip()})
    return out


def serialize_srt(cues):
    return '\n\n'.join(f"{i}\n{c['start']} --> {c['end']}\n{c['text'].strip()}" for i,c in enumerate(cues,1)) + ('\n' if cues else '')


class TranslateRequest(BaseModel):
    cues: list[dict]
    source_language: str = "auto"
    target_language: str = "Vietnamese"

class TTSRequest(BaseModel):
    text: str = Field(min_length=1, max_length=5000)
    provider: Literal['elevenlabs','vbee'] = 'elevenlabs'
    voice_id: Optional[str] = None
    speed: float = Field(default=1.0, ge=0.7, le=1.2)

class RenderRequest(BaseModel):
    video_id: str
    cues: list[dict] = []
    # Optional full-length dubbed audio imported from CapCut/another editor.
    audio_id: Optional[str] = None
    audio_start_ms: int = Field(default=0, ge=0, le=86400000)
    provider: Literal['elevenlabs','vbee'] = 'elevenlabs'
    voice_id: Optional[str] = None
    original_audio_volume: float = Field(default=0.15, ge=0, le=1)
    translated_audio_volume: float = Field(default=1.0, ge=0, le=2)
    output_resolution: Literal['original','720p','1080p'] = 'original'

@APP.get('/health')
def health():
    return {'ok':True,'service':'HOANG SUB API','version':'0.2.0','ffmpeg':shutil.which('ffmpeg') is not None}

@APP.post('/api/upload')
async def upload(file: UploadFile=File(...), authorization: Optional[str]=Header(default=None)):
    auth(authorization)
    suffix=Path(file.filename or 'upload.bin').suffix[:12] or '.bin'
    fid=uuid.uuid4().hex; path=DATA/f'{fid}{suffix}'
    size=0
    with path.open('wb') as dst:
        while chunk:=await file.read(1024*1024):
            size+=len(chunk)
            if size > MAX_MB*1024*1024:
                path.unlink(missing_ok=True); raise HTTPException(413,'Upload exceeds configured limit')
            dst.write(chunk)
    return {'file_id':fid,'filename':file.filename,'size':size}

@APP.post('/api/transcribe/{file_id}')
def transcribe(file_id: str, authorization: Optional[str]=Header(default=None), language: Optional[str]=None):
    auth(authorization)
    matches=list(DATA.glob(file_id+'.*'))
    if not matches: raise HTTPException(404,'Uploaded media not found')
    try:
        from faster_whisper import WhisperModel
        model=WhisperModel(os.getenv('WHISPER_MODEL','small'),device=os.getenv('WHISPER_DEVICE','cpu'),compute_type=os.getenv('WHISPER_COMPUTE_TYPE','int8'))
        segments, info=model.transcribe(str(matches[0]),language=language or None,beam_size=5,vad_filter=True)
        cues=[{'index':i,'start':srt_time(x.start),'end':srt_time(x.end),'text':x.text.strip()} for i,x in enumerate(segments,1)]
        return {'language':info.language,'language_probability':info.language_probability,'cues':cues,'srt':serialize_srt(cues)}
    except ImportError: raise HTTPException(503,'Install faster-whisper on the backend')

@APP.post('/api/translate')
async def translate(req: TranslateRequest, authorization: Optional[str]=Header(default=None)):
    auth(authorization)
    key=os.getenv('OPENAI_API_KEY'); base=os.getenv('OPENAI_BASE_URL','https://api.openai.com/v1').rstrip('/')
    if not key: raise HTTPException(503,'Translation provider is not configured on backend')
    prompt=('Translate each subtitle into '+req.target_language+'. Source language: '+req.source_language+'. '
            'Keep meaning, tone and names. Return exactly '+str(len(req.cues))+' translated strings in original order. '
            'Keep each subtitle concise for dubbing. Do not add explanations. Return a JSON object exactly like {\"translations\":[...]} with one string per input.\nSUBTITLES:\n'+json.dumps([c.get('text','') for c in req.cues],ensure_ascii=False))
    async with httpx.AsyncClient(timeout=180) as client:
        r=await client.post(base+'/chat/completions',headers={'Authorization':f'Bearer {key}'},json={'model':os.getenv('OPENAI_TRANSLATION_MODEL','gpt-4.1-mini'),'messages':[{'role':'user','content':prompt}],'temperature':0.2,'response_format':{'type':'json_object'}})
        if r.is_error: raise HTTPException(r.status_code,'Translation provider error: '+r.text[:1000])
        raw=r.json()['choices'][0]['message']['content']
    try:
        parsed=json.loads(raw)
        vals=parsed.get('translations') if isinstance(parsed,dict) else parsed
        if not isinstance(vals,list) or len(vals)!=len(req.cues): raise ValueError('Wrong translation count')
    except Exception as e: raise HTTPException(502,'Invalid translation response: '+str(e))
    return {'cues':[dict(c,text=str(vals[i])) for i,c in enumerate(req.cues)]}

async def eleven_tts(text: str, voice: str, speed: float, dest: Path):
    key=os.getenv('ELEVENLABS_API_KEY'); voice=voice or os.getenv('ELEVENLABS_DEFAULT_VOICE_ID','')
    if not key or not voice: raise HTTPException(503,'Configure ELEVENLABS_API_KEY and ELEVENLABS_DEFAULT_VOICE_ID')
    url=f'https://api.elevenlabs.io/v1/text-to-speech/{voice}?output_format=mp3_44100_128'
    payload={'text':text,'model_id':os.getenv('ELEVENLABS_MODEL_ID','eleven_multilingual_v2'),'voice_settings':{'speed':speed}}
    async with httpx.AsyncClient(timeout=180) as c:
        r=await c.post(url,headers={'xi-api-key':key,'Content-Type':'application/json'},json=payload)
        if r.is_error: raise HTTPException(r.status_code,'ElevenLabs error: '+r.text[:1000])
        dest.write_bytes(r.content)

async def vbee_tts(text: str, voice: str, speed: float, dest: Path):
    # Vbee's current API supports synchronous TTS at POST /v1/tts.
    # App ID + Bearer token are issued in the Vbee developer console.
    app_id=os.getenv('VBEE_APP_ID'); token=os.getenv('VBEE_TOKEN')
    base=os.getenv('VBEE_API_BASE','https://api.vbee.vn').rstrip('/')
    voice_code=voice or os.getenv('VBEE_DEFAULT_VOICE','')
    if not app_id or not token or not voice_code:
        raise HTTPException(503,'Configure VBEE_APP_ID, VBEE_TOKEN and VBEE_DEFAULT_VOICE')
    if len(text) > 300:
        raise HTTPException(400,'Vbee synchronous TTS supports short text (up to 300 characters); split the subtitle segment or use batch TTS')
    headers={'Content-Type':'application/json','Authorization':f'Bearer {token}','App-Id':app_id}
    payload={'mode':'sync','text':text,'voice_code':voice_code,'output_format':'mp3','speed':speed}
    async with httpx.AsyncClient(timeout=180,follow_redirects=True) as c:
        r=await c.post(base+'/v1/tts',headers=headers,json=payload)
        if r.is_error:
            raise HTTPException(r.status_code,'Vbee error: '+r.text[:1000])
        ctype=r.headers.get('content-type','').lower()
        if 'audio' in ctype or 'octet-stream' in ctype or r.content[:3] == b'ID3':
            dest.write_bytes(r.content); return
        # Some deployments wrap audio or return a temporary URL in JSON.
        try: data=r.json()
        except Exception: raise HTTPException(502,'Vbee returned an unsupported response format')
        audio_url=data.get('audioLink') or data.get('audio_url') or data.get('result_url') or data.get('url')
        if audio_url:
            audio=await c.get(audio_url)
            if audio.is_error: raise HTTPException(audio.status_code,'Could not download Vbee audio')
            dest.write_bytes(audio.content); return
        encoded=data.get('audio_base64') or data.get('audio')
        if encoded:
            import base64
            try: dest.write_bytes(base64.b64decode(encoded))
            except Exception: raise HTTPException(502,'Vbee returned invalid base64 audio')
            return
        raise HTTPException(502,'Vbee response did not contain audio bytes, audioLink or audio_base64')

@APP.post('/api/tts')
async def tts(req:TTSRequest, authorization:Optional[str]=Header(default=None)):
    auth(authorization); aid=uuid.uuid4().hex; out=DATA/f'{aid}.mp3'
    if req.provider=='elevenlabs': await eleven_tts(req.text,req.voice_id or '',req.speed,out)
    else: await vbee_tts(req.text,req.voice_id or '',req.speed,out)
    return {'audio_id':aid,'download_url':f'/api/audio/{aid}.mp3'}

@APP.get('/api/audio/{audio_name}')
def audio(audio_name:str, authorization:Optional[str]=Header(default=None)):
    auth(authorization)
    mt=re.fullmatch(r'([a-f0-9]{32})\.(mp3|wav)',audio_name)
    if not mt: raise HTTPException(400,'Invalid audio id or format')
    aid,fmt=mt.groups(); source=DATA/f'{aid}.mp3'; target=DATA/audio_name
    if fmt=='mp3':
        if not source.exists(): raise HTTPException(404,'Audio not found')
        return FileResponse(source,media_type='audio/mpeg',filename=audio_name)
    if not target.exists():
        if not source.exists(): raise HTTPException(404,'Audio not found')
        ffmpeg('-i',str(source),'-vn','-c:a','pcm_s16le','-ar','44100','-ac','2',str(target))
    return FileResponse(target,media_type='audio/wav',filename=audio_name)

@APP.post('/api/render')
async def render(req:RenderRequest, authorization:Optional[str]=Header(default=None)):
    auth(authorization)
    vids=list(DATA.glob(req.video_id+'.*'))
    if not vids: raise HTTPException(404,'Video not found')
    job=uuid.uuid4().hex; work=DATA/job; work.mkdir(); output=DATA/f'{job}.mp4'
    try:
        # Either overlay one imported CapCut/MP3/WAV narration track, or
        # synthesize every translated subtitle and position it at its SRT start.
        parts=[]
        if req.audio_id:
            audio_matches=list(DATA.glob(req.audio_id+'.*'))
            if not audio_matches: raise HTTPException(404,'Imported audio not found')
            parts.append((audio_matches[0], req.audio_start_ms))
        else:
            for i,cue in enumerate(req.cues):
                if not cue.get('text','').strip(): continue
                a=work/f'voice_{i}.mp3'
                if req.provider=='elevenlabs': await eleven_tts(cue['text'],req.voice_id or '',1.0,a)
                else: await vbee_tts(cue['text'],req.voice_id or '',1.0,a)
                def ms(t):
                    mt=re.fullmatch(r'(\d{2}):(\d{2}):(\d{2})[,.](\d{3})',t)
                    if not mt: raise HTTPException(400,'Invalid SRT timestamp: '+str(t))
                    h,m,sec,milli=map(int,mt.groups())
                    return ((h*3600+m*60+sec)*1000+milli)
                delay=max(0,ms(cue['start']))
                parts.append((a,delay))
        if not parts: raise HTTPException(400,'Provide translated subtitle cues or an imported audio_id')
        args=['-i',str(vids[0])]
        for a,_ in parts: args += ['-i',str(a)]
        filters=[]
        labels=[]
        for n,(_,delay) in enumerate(parts,1):
            label=f'v{n}'; filters.append(f'[{n}:a]adelay={delay}|{delay},volume={req.translated_audio_volume}[{label}]'); labels.append(f'[{label}]')
        filters.append(''.join(labels)+f'amix=inputs={len(labels)}:normalize=0[dub]')
        probe=subprocess.run(['ffprobe','-v','error','-select_streams','a:0','-show_entries','stream=index','-of','csv=p=0',str(vids[0])],capture_output=True,text=True)
        has_original_audio=bool(probe.stdout.strip())
        if has_original_audio:
            filters.append(f'[0:a]volume={req.original_audio_volume}[orig]')
            filters.append('[orig][dub]amix=inputs=2:duration=first:dropout_transition=2[aout]')
        else:
            filters.append('[dub]anull[aout]')
        vf=[]
        if req.output_resolution=='720p': vf=['-vf','scale=-2:720']
        elif req.output_resolution=='1080p': vf=['-vf','scale=-2:1080']
        args += ['-filter_complex',';'.join(filters),'-map','0:v:0','-map','[aout]',*vf,'-c:v','libx264','-preset','veryfast','-crf','23','-c:a','aac','-b:a','192k',str(output)]
        ffmpeg(*args)
        return {'job_id':job,'status':'completed','download_url':f'/api/video/{job}.mp4','note':'Original audio is mixed at configured volume; this does not isolate speech from background music.' if has_original_audio else 'Source had no audio; translated speech was added.'}
    finally: shutil.rmtree(work,ignore_errors=True)

@APP.get('/api/video/{video_name}')
def video(video_name:str,authorization:Optional[str]=Header(default=None)):
    auth(authorization)
    if not re.fullmatch(r'[a-f0-9]{32}\.mp4',video_name): raise HTTPException(400,'Invalid video id')
    p=DATA/video_name
    if not p.exists(): raise HTTPException(404,'Video not found')
    return FileResponse(p,media_type='video/mp4',filename=video_name)

@APP.post('/api/export-srt')
def export_srt(req:TranslateRequest,authorization:Optional[str]=Header(default=None)):
    auth(authorization)
    out=DATA/f'{uuid.uuid4().hex}.srt'; out.write_text(serialize_srt(req.cues),encoding='utf-8-sig')
    return FileResponse(out,media_type='application/x-subrip',filename='hoang-sub.srt')
