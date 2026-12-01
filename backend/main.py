import datetime as dt
import os

import bcrypt
import jwt
from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from pydantic import BaseModel, EmailStr, Field

from db import get_conn

JWT_SECRET = os.environ["JWT_SECRET"]
JWT_DAYS = 30

app = FastAPI(title="Ernify API")
app.add_middleware(CORSMiddleware, allow_origins=[], allow_methods=["*"], allow_headers=["*"])
bearer = HTTPBearer()


# ---------- helpers ----------

def get_db():
    conn = get_conn()
    try:
        yield conn
    finally:
        conn.close()


def make_token(user_id: int) -> str:
    now = dt.datetime.now(dt.timezone.utc)
    payload = {"sub": str(user_id), "iat": now, "exp": now + dt.timedelta(days=JWT_DAYS)}
    return jwt.encode(payload, JWT_SECRET, algorithm="HS256")


def current_user_id(creds: HTTPAuthorizationCredentials = Depends(bearer)) -> int:
    try:
        payload = jwt.decode(creds.credentials, JWT_SECRET, algorithms=["HS256"])
        return int(payload["sub"])
    except (jwt.PyJWTError, KeyError, ValueError):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "Сессия истекла, войдите снова")


# ---------- schemas ----------

class RegisterIn(BaseModel):
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)
    display_name: str = Field(min_length=2, max_length=40)


class LoginIn(BaseModel):
    email: EmailStr
    password: str = Field(max_length=128)


class TokenOut(BaseModel):
    access_token: str
    token_type: str = "bearer"


class ProfileIn(BaseModel):
    display_name: str | None = Field(default=None, min_length=2, max_length=40)
    avatar_url: str | None = Field(default=None, max_length=500)
    language: str | None = Field(default=None, pattern="^(ru|en)$")
    description_language: str | None = Field(default=None, pattern="^(ru|en)$")
    quality: str | None = Field(default=None, pattern="^(auto|hd|sd)$")


class ItemIn(BaseModel):
    item_id: str = Field(min_length=1, max_length=120)
    title: str = Field(min_length=1, max_length=255)
    media_type: str = Field(max_length=20)
    poster_url: str | None = Field(default=None, max_length=500)
    year: str | None = Field(default=None, max_length=8)
    rating: float = 0


class HistoryIn(BaseModel):
    item: ItemIn
    progress_sec: int = Field(default=0, ge=0)


# ---------- auth ----------

@app.post("/auth/register", response_model=TokenOut, status_code=201)
def register(body: RegisterIn, conn=Depends(get_db)):
    pw_hash = bcrypt.hashpw(body.password.encode(), bcrypt.gensalt()).decode()
    with conn.cursor() as cur:
        cur.execute("SELECT id FROM users WHERE email = %s", (body.email.lower(),))
        if cur.fetchone():
            raise HTTPException(status.HTTP_409_CONFLICT, "Этот email уже зарегистрирован")
        cur.execute(
            "INSERT INTO users (email, password_hash, display_name) VALUES (%s, %s, %s)",
            (body.email.lower(), pw_hash, body.display_name),
        )
        user_id = cur.lastrowid
    return TokenOut(access_token=make_token(user_id))


@app.post("/auth/login", response_model=TokenOut)
def login(body: LoginIn, conn=Depends(get_db)):
    with conn.cursor() as cur:
        cur.execute("SELECT id, password_hash FROM users WHERE email = %s", (body.email.lower(),))
        row = cur.fetchone()
    if not row or not bcrypt.checkpw(body.password.encode(), row["password_hash"].encode()):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "Неверный email или пароль")
    return TokenOut(access_token=make_token(row["id"]))


# ---------- profile ----------

PROFILE_FIELDS = ("display_name", "avatar_url", "language", "description_language", "quality")


@app.get("/me")
def get_me(user_id: int = Depends(current_user_id), conn=Depends(get_db)):
    with conn.cursor() as cur:
        cur.execute(
            "SELECT email, display_name, avatar_url, language, description_language, quality, created_at "
            "FROM users WHERE id = %s", (user_id,))
        row = cur.fetchone()
        cur.execute("SELECT COUNT(*) AS n FROM favorites WHERE user_id = %s", (user_id,))
        fav = cur.fetchone()["n"]
        cur.execute("SELECT COUNT(*) AS n FROM history WHERE user_id = %s", (user_id,))
        seen = cur.fetchone()["n"]
    if not row:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Пользователь не найден")
    row["created_at"] = row["created_at"].isoformat()
    return {**row, "favorites_count": fav, "history_count": seen}


@app.patch("/me")
def update_me(body: ProfileIn, user_id: int = Depends(current_user_id), conn=Depends(get_db)):
    # Только поля из белого списка попадают в SQL, значения передаются параметрами
    changes = {k: getattr(body, k) for k in PROFILE_FIELDS if getattr(body, k) is not None}
    if changes:
        assignments = ", ".join(f"{col} = %s" for col in changes)
        with conn.cursor() as cur:
            cur.execute(f"UPDATE users SET {assignments} WHERE id = %s", (*changes.values(), user_id))
    return {"ok": True}


# ---------- favorites ----------

@app.get("/favorites")
def list_favorites(user_id: int = Depends(current_user_id), conn=Depends(get_db)):
    with conn.cursor() as cur:
        cur.execute(
            "SELECT item_id, title, media_type, poster_url, year, rating FROM favorites "
            "WHERE user_id = %s ORDER BY added_at DESC", (user_id,))
        return cur.fetchall()


@app.post("/favorites", status_code=201)
def add_favorite(body: ItemIn, user_id: int = Depends(current_user_id), conn=Depends(get_db)):
    with conn.cursor() as cur:
        cur.execute(
            "INSERT INTO favorites (user_id, item_id, title, media_type, poster_url, year, rating) "
            "VALUES (%s, %s, %s, %s, %s, %s, %s) "
            "ON DUPLICATE KEY UPDATE added_at = CURRENT_TIMESTAMP",
            (user_id, body.item_id, body.title, body.media_type, body.poster_url, body.year, body.rating))
    return {"ok": True}


@app.delete("/favorites/{item_id}")
def remove_favorite(item_id: str, user_id: int = Depends(current_user_id), conn=Depends(get_db)):
    with conn.cursor() as cur:
        cur.execute("DELETE FROM favorites WHERE user_id = %s AND item_id = %s", (user_id, item_id))
    return {"ok": True}


# ---------- history ----------

@app.get("/history")
def list_history(user_id: int = Depends(current_user_id), conn=Depends(get_db)):
    with conn.cursor() as cur:
        cur.execute(
            "SELECT item_id, title, media_type, poster_url, progress_sec, watched_at FROM history "
            "WHERE user_id = %s ORDER BY watched_at DESC LIMIT 100", (user_id,))
        rows = cur.fetchall()
    for r in rows:
        r["watched_at"] = r["watched_at"].isoformat()
    return rows


@app.post("/history", status_code=201)
def add_history(body: HistoryIn, user_id: int = Depends(current_user_id), conn=Depends(get_db)):
    i = body.item
    with conn.cursor() as cur:
        cur.execute(
            "INSERT INTO history (user_id, item_id, title, media_type, poster_url, progress_sec) "
            "VALUES (%s, %s, %s, %s, %s, %s) "
            "ON DUPLICATE KEY UPDATE progress_sec = VALUES(progress_sec), title = VALUES(title), "
            "poster_url = VALUES(poster_url)",
            (user_id, i.item_id, i.title, i.media_type, i.poster_url, body.progress_sec))
    return {"ok": True}


@app.get("/health")
def health():
    return {"ok": True}
