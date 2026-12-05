# Cosmic API

Persistent FastAPI + SQLite backend for account access, one-time 1-hour trial, manual plan assignment, redeemable access codes, user management, and audit logs.

## Run locally

```bash
python -m venv .venv
source .venv/bin/activate  # Windows: .venv\\Scripts\\activate
pip install -r requirements.txt
export COSMIC_ADMIN_USERNAME=admin
export COSMIC_ADMIN_PASSWORD='replace-with-a-long-password'
uvicorn main:app --host 0.0.0.0 --port 8000
```

Use HTTPS in production. Keep `/data/cosmic.db` on a persistent volume and back it up. Do not expose the API over plain HTTP on the public internet. The first startup creates the admin account from environment variables; change the default password before deployment. Swagger docs are at `/docs` during development.

The admin can create plans, generate one-time access codes, assign/revoke/extend user access, disable accounts, and review audit events. The trial is assigned once at account creation and is not reissued on login. A production deployment should add rate limiting, HTTPS termination, database backups, monitoring, and an admin password rotation workflow.
