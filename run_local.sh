#!/bin/sh
# Run the whole app on this computer: ./run_local.sh   (another port: PORT=8001 ./run_local.sh)
# The first run downloads the libraries and OCR models; later runs start in seconds.
set -e
cd "$(dirname "$0")"
PORT="${PORT:-8000}"

if [ ! -f .env ]; then
    cp .env.example .env
    echo "Created .env with settings for a local database"
fi

if [ ! -x .venv/bin/python ]; then
    for candidate in python3.12 python3.11 python3.10 python3 python3.9; do
        if "$candidate" -c 'import sys; sys.exit(not (3, 9) <= sys.version_info < (3, 13))' 2>/dev/null; then
            python="$candidate"
            break
        fi
    done
    if [ -z "$python" ]; then
        echo "Install Python 3.12 first (3.9 to 3.12 work; the OCR libraries do not support newer ones)." >&2
        exit 1
    fi
    "$python" -m venv .venv
fi
if ! cmp -s backend/requirements.txt .venv/requirements.installed; then
    echo "Installing libraries (about 2 GB, only when requirements.txt changes)..."
    .venv/bin/python -m pip install --quiet --upgrade pip
    .venv/bin/python -m pip install --quiet -r backend/requirements.txt
    cp backend/requirements.txt .venv/requirements.installed
fi

manage() { (cd backend && ../.venv/bin/python -W ignore manage.py "$@"); }

# Only a local database is set up here. A shared one (Supabase) is used as it is.
if grep -Eq '^DB_URL=.*(localhost|127\.0\.0\.1)' .env; then
    if ! docker info >/dev/null 2>&1; then
        echo "Start Docker Desktop first; the local database runs in it." >&2
        exit 1
    fi
    docker compose up -d --wait db
    manage init_bookstore_schema
    manage migrate --verbosity 0
    manage load_sample_books
    manage create_test_accounts
fi

manage prepare_ocr_models
echo "Open http://localhost:$PORT/books"
manage runserver "127.0.0.1:$PORT"
