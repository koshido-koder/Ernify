# Точка входа для cPanel "Setup Python App" (Passenger работает по WSGI, FastAPI — ASGI)
from a2wsgi import ASGIMiddleware
from main import app

application = ASGIMiddleware(app)
