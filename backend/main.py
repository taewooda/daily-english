import os
import re
import sqlite3
import hashlib
from datetime import date, datetime
from typing import Optional
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
import feedparser
import httpx
from apscheduler.schedulers.background import BackgroundScheduler
from apscheduler.triggers.cron import CronTrigger
DB_PATH = "/workspace/data/app.db"
def get_db():
    os.makedirs(os.path.dirname(DB_PATH), exist_ok=True)
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn
def init_db():
    with get_db() as conn:
        conn.execute("""CREATE TABLE IF NOT EXISTS study_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            english TEXT NOT NULL,
            korean TEXT NOT NULL,
            category TEXT NOT NULL DEFAULT '일상',
            is_saved INTEGER NOT NULL DEFAULT 0,
            learned_on TEXT,
            created_at TEXT DEFAULT CURRENT_TIMESTAMP
        )""")
        columns = {row[1] for row in conn.execute("PRAGMA table_info(study_items)").fetchall()}
        if "word" not in columns:
            conn.execute("ALTER TABLE study_items ADD COLUMN word TEXT NOT NULL DEFAULT ''")
        if "meaning" not in columns:
            conn.execute("ALTER TABLE study_items ADD COLUMN meaning TEXT NOT NULL DEFAULT ''")
        if "example_sentence" not in columns:
            conn.execute("ALTER TABLE study_items ADD COLUMN example_sentence TEXT NOT NULL DEFAULT ''")
        if "reviewed_at" not in columns:
            conn.execute("ALTER TABLE study_items ADD COLUMN reviewed_at TEXT")
        conn.execute("UPDATE study_items SET reviewed_at = COALESCE(reviewed_at, created_at, CURRENT_TIMESTAMP)")
        conn.execute("""CREATE TABLE IF NOT EXISTS curation_sources (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            source_name TEXT NOT NULL,
            source_type TEXT NOT NULL,
            description TEXT NOT NULL,
            access_note TEXT NOT NULL,
            reviewed_at TEXT DEFAULT CURRENT_TIMESTAMP
        )""")
        source_count = conn.execute("SELECT COUNT(*) FROM curation_sources").fetchone()[0]
        if source_count == 0:
            conn.executemany(
                "INSERT INTO curation_sources (source_name, source_type, description, access_note) VALUES (?, ?, ?, ?)",
                [
                    ("영화·드라마 대사 큐레이션", "대사 맥락", "장면별 반복 표현과 반응 문장을 모아, 상황·뉘앙스·재사용 가능성을 함께 검토하는 편집 목록이에요.", "저작권 보호 대사는 원문을 대량 제공하지 않고, 학습용으로 정리한 짧은 표현만 반영해요."),
                    ("미국 대화·팟캐스트 큐레이션", "실제 발화", "일상 대화와 인터뷰에서 반복되는 연결 표현·완곡한 반응·구어체 조합을 검토하는 목록이에요.", "일시적인 말버릇보다 여러 상황에서 다시 쓸 수 있는 표현을 우선해요."),
                    ("공개 온라인 대화 흐름", "온라인 문화", "미국 온라인 대화에서 떠오르는 표현을 후보로 모아 뜻·사용 맥락·지속성을 따로 판정하는 목록이에요.", "비속어·공격적 표현·짧은 밈은 학습 카드에 바로 넣지 않아요."),
                ],
            )
        count = conn.execute("SELECT COUNT(*) FROM study_items").fetchone()[0]
        if count == 0:
            conn.executemany(
                "INSERT INTO study_items (english, korean, category, is_saved, word, meaning, example_sentence) VALUES (?, ?, ?, ?, ?, ?, ?)",
                [
                    ("Small steps every day lead to big results.", "매일의 작은 걸음이 큰 결과로 이어져요.", "동기부여", 1, "step", "걸음, 단계", "Take one small step today."),
                    ("Could you say that one more time?", "한 번 더 말씀해 주시겠어요?", "회화", 0, "repeat", "반복하다", "Please repeat the question slowly."),
                    ("I am getting better little by little.", "나는 조금씩 더 나아지고 있어.", "동기부여", 1, "little by little", "조금씩", "Little by little, you will feel more confident."),
                ],
            )
        else:
            conn.execute("UPDATE study_items SET word = 'step', meaning = '걸음, 단계', example_sentence = 'Take one small step today.' WHERE english = 'Small steps every day lead to big results.' AND word = ''")
            conn.execute("UPDATE study_items SET word = 'repeat', meaning = '반복하다', example_sentence = 'Please repeat the question slowly.' WHERE english = 'Could you say that one more time?' AND word = ''")
            conn.execute("UPDATE study_items SET word = 'little by little', meaning = '조금씩', example_sentence = 'Little by little, you will feel more confident.' WHERE english = 'I am getting better little by little.' AND word = ''")

BBC_RSS = "https://podcasts.files.bbci.co.uk/p02pc9x6.rss"
VOA_RSS = "https://learningenglish.voanews.com/api/zqrbvqrdq"

scheduler = BackgroundScheduler()

def clean_html(text: str) -> str:
    text = re.sub(r'<[^>]+>', '', text)
    text = re.sub(r'\s+', ' ', text)
    return text.strip()

def extract_expressions(text: str, max_items: int = 5) -> list[dict]:
    expressions = []
    sentences = re.split(r'[.!?]+', text)
    for sent in sentences:
        sent = sent.strip()
        if 20 <= len(sent) <= 200:
            words = re.findall(r'\b[a-zA-Z]{4,15}\b', sent.lower())
            if words:
                key_word = max(words, key=len)
                meaning = f"({key_word}) 핵심 표현"
                expressions.append({
                    "english": sent,
                    "korean": "",
                    "category": "자동 수집",
                    "word": key_word,
                    "meaning": meaning,
                    "example_sentence": sent
                })
        if len(expressions) >= max_items:
            break
    return expressions

def content_hash(english: str) -> str:
    return hashlib.md5(english.lower().strip().encode()).hexdigest()[:16]

async def fetch_bbc():
    try:
        async with httpx.AsyncClient(timeout=30.0) as client:
            resp = await client.get(BBC_RSS)
            feed = feedparser.parse(resp.text)
        items = []
        for entry in feed.entries[:3]:
            title = entry.get('title', '')
            summary = clean_html(entry.get('summary', ''))
            text = f"{title}. {summary}"
            for expr in extract_expressions(text, 3):
                expr['source'] = 'BBC 6 Minute English'
                expr['source_url'] = entry.get('link', '')
                items.append(expr)
        return items
    except Exception as e:
        print(f"BBC fetch error: {e}")
        return []

async def fetch_voa():
    try:
        async with httpx.AsyncClient(timeout=30.0) as client:
            resp = await client.get(VOA_RSS)
            feed = feedparser.parse(resp.text)
        items = []
        for entry in feed.entries[:3]:
            title = entry.get('title', '')
            summary = clean_html(entry.get('summary', ''))
            text = f"{title}. {summary}"
            for expr in extract_expressions(text, 3):
                expr['source'] = 'VOA Learning English'
                expr['source_url'] = entry.get('link', '')
                items.append(expr)
        return items
    except Exception as e:
        print(f"VOA fetch error: {e}")
        return []

def save_items(items: list[dict]):
    if not items:
        return 0
    with get_db() as conn:
        saved = 0
        for item in items:
            ch = content_hash(item['english'])
            exists = conn.execute("SELECT 1 FROM study_items WHERE word = ? AND meaning = ?", (item['word'], item['meaning'])).fetchone()
            if exists:
                continue
            conn.execute("""INSERT INTO study_items (english, korean, category, word, meaning, example_sentence)
                           VALUES (?, ?, ?, ?, ?, ?)""",
                        (item['english'], item['korean'], item['category'], item['word'], item['meaning'], item['example_sentence']))
            conn.execute("""INSERT OR IGNORE INTO curation_sources (source_name, source_type, description, access_note)
                           VALUES (?, ?, ?, ?)""",
                        (item['source'], '자동 수집', f"자동 크롤링: {item['source']}", item['source_url']))
            saved += 1
        return saved

async def daily_crawl_job():
    print(f"[{datetime.now()}] Starting daily crawl...")
    bbc_items = await fetch_bbc()
    voa_items = await fetch_voa()
    all_items = bbc_items + voa_items
    saved = save_items(all_items)
    print(f"[{datetime.now()}] Crawl complete. Saved {saved} new items from {len(all_items)} candidates.")

def start_scheduler():
    scheduler.add_job(
        lambda: __import__('asyncio').run(daily_crawl_job()),
        CronTrigger(hour=3, minute=0),
        id='daily_crawl',
        replace_existing=True
    )
    scheduler.start()
    print("Scheduler started - daily crawl at 03:00")

from contextlib import asynccontextmanager

@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    start_scheduler()
    yield
    scheduler.shutdown()

app = FastAPI(lifespan=lifespan)
class StudyItemInput(BaseModel):
    english: str = Field(min_length=2, max_length=240)
    korean: str = Field(min_length=2, max_length=240)
    category: str = Field(default="나의 문장", min_length=1, max_length=30)
    word: str = Field(min_length=1, max_length=80)
    meaning: str = Field(min_length=1, max_length=160)
    example_sentence: str = Field(min_length=2, max_length=240)
@app.get("/api/health")
def health():
    return {"ok": True}
@app.get("/api/items")
def get_items():
    with get_db() as conn:
        rows = conn.execute("SELECT * FROM study_items ORDER BY is_saved DESC, id DESC").fetchall()
    return [dict(row) for row in rows]
@app.patch("/api/items/refresh")
def refresh_items_for_current_use():
    with get_db() as conn:
        conn.execute("UPDATE study_items SET reviewed_at = CURRENT_TIMESTAMP")
        rows = conn.execute("SELECT * FROM study_items ORDER BY is_saved DESC, id DESC").fetchall()
    return [dict(row) for row in rows]
@app.post("/api/items")
def create_item(item: StudyItemInput):
    with get_db() as conn:
        cursor = conn.execute(
            "INSERT INTO study_items (english, korean, category, word, meaning, example_sentence) VALUES (?, ?, ?, ?, ?, ?)",
            (item.english.strip(), item.korean.strip(), item.category.strip(), item.word.strip(), item.meaning.strip(), item.example_sentence.strip()),
        )
        row = conn.execute("SELECT * FROM study_items WHERE id = ?", (cursor.lastrowid,)).fetchone()
    return dict(row)
@app.patch("/api/items/{item_id}/save")
def toggle_saved(item_id: int):
    with get_db() as conn:
        found = conn.execute("SELECT is_saved FROM study_items WHERE id = ?", (item_id,)).fetchone()
        if not found:
            raise HTTPException(status_code=404, detail="문장을 찾을 수 없어요.")
        conn.execute("UPDATE study_items SET is_saved = ? WHERE id = ?", (0 if found[0] else 1, item_id))
        row = conn.execute("SELECT * FROM study_items WHERE id = ?", (item_id,)).fetchone()
    return dict(row)
@app.patch("/api/items/{item_id}/learn")
def mark_learned(item_id: int):
    with get_db() as conn:
        found = conn.execute("SELECT id FROM study_items WHERE id = ?", (item_id,)).fetchone()
        if not found:
            raise HTTPException(status_code=404, detail="문장을 찾을 수 없어요.")
        conn.execute("UPDATE study_items SET learned_on = ? WHERE id = ?", (date.today().isoformat(), item_id))
        row = conn.execute("SELECT * FROM study_items WHERE id = ?", (item_id,)).fetchone()
    return dict(row)
@app.delete("/api/items/{item_id}")
def delete_item(item_id: int):
    with get_db() as conn:
        cursor = conn.execute("DELETE FROM study_items WHERE id = ?", (item_id,))
        if cursor.rowcount == 0:
            raise HTTPException(status_code=404, detail="문장을 찾을 수 없어요.")
    return {"ok": True}

@app.get("/api/curation-sources")
def get_curation_sources():
    with get_db() as conn:
        rows = conn.execute("SELECT * FROM curation_sources ORDER BY id ASC").fetchall()
    return [dict(row) for row in rows]

@app.post("/api/admin/crawl-now")
async def trigger_crawl_now():
    await daily_crawl_job()
    with get_db() as conn:
        rows = conn.execute("SELECT * FROM study_items ORDER BY id DESC LIMIT 10").fetchall()
    return {"ok": True, "recent": [dict(r) for r in rows]}
