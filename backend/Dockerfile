FROM python:3.12-slim-bookworm

ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1 PIP_NO_CACHE_DIR=1 \
    HOME=/home/app OCR_MODEL_DIR=/opt/ocr-models OCR_PRELOAD=true

RUN apt-get update && apt-get install -y --no-install-recommends \
        ca-certificates libgl1 libglib2.0-0 libgomp1 \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home --uid 10001 app \
    && install -d -o app -g app /opt/ocr-models /app /app/uploads/covers

WORKDIR /app
COPY requirements.txt .
RUN pip install --index-url https://download.pytorch.org/whl/cpu \
        'torch==2.10.0+cpu' 'torchvision==0.25.0+cpu' \
    && case "$(uname -m)" in \
        aarch64|arm64) pip install --no-deps \
            --index-url https://www.paddlepaddle.org.cn/packages/stable/cpu/ 'paddlepaddle==3.3.1' ;; \
    esac \
    && pip install -r requirements.txt

USER app
# Changes to templates or static files do not download the models again.
COPY --chown=app:app manage.py ./
COPY --chown=app:app bookstore_project/ bookstore_project/
COPY --chown=app:app ocr/ ocr/
COPY --chown=app:app store/ store/
RUN python manage.py prepare_ocr_models
COPY --chown=app:app . .
RUN python manage.py collectstatic --noinput

EXPOSE 8000
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s \
    CMD ["python", "-c", "from urllib.request import urlopen; urlopen('http://127.0.0.1:8000/api/v1/health', timeout=3).close()"]
# One worker: each worker would load its own copy of the OCR models. Threads serve the pages.
CMD ["sh", "-c", "python manage.py init_bookstore_schema && python manage.py migrate --noinput && if [ \"$TEST_ACCOUNTS_ENABLED\" = true ]; then python manage.py create_test_accounts; fi && exec gunicorn bookstore_project.wsgi:application --bind 0.0.0.0:${PORT:-8000} --workers 1 --worker-class gthread --threads 8 --timeout 180 --access-logfile -"]
