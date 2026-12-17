"""Create a disposable CI env without printing any secrets."""
from pathlib import Path
import secrets
import base64
p=Path(".env")
if p.exists():
    raise SystemExit("Refusing to overwrite existing .env")
key=lambda: base64.b64encode(secrets.token_bytes(32)).decode()
values=dict(DATABASE_USER="specguard", DATABASE_PASSWORD=secrets.token_hex(24),
    RABBIT_USER="specguard",RABBIT_PASSWORD=secrets.token_hex(24),JWT_SECRET=key(),
    SECRET_ENCRYPTION_KEY=key(),SECURE_COOKIES="false",CORS_ORIGINS="http://localhost:5173",
    PROJECT_CREATOR_EMAILS="ci-lead@example.test",BOOTSTRAP_ADMIN_EMAIL="ci-admin@example.test",
    BOOTSTRAP_ADMIN_PASSWORD=secrets.token_hex(24),WORKER_ENABLED="true",
    PASSWORD_RESET_URL="http://localhost:5173/reset-password",MAIL_FROM="")
with p.open("x",encoding="utf-8") as f:
    f.write("\n".join(f"{k}={v}" for k,v in values.items())+"\n")
p.chmod(0o600)
print("Disposable CI configuration created.")
