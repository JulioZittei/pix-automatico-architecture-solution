FROM python:3.12-slim AS builder

RUN python3 -m venv /opt/venv \
    && /opt/venv/bin/pip install --no-cache-dir "boto3>=1.35.0" \
    && find /opt/venv/lib/python3.12/site-packages/botocore/data -mindepth 1 -maxdepth 1 -type d \
        ! -name "sqs" ! -name "sts" ! -name "iam" -exec rm -rf {} + \
    && /opt/venv/bin/pip uninstall -y pip setuptools >/dev/null 2>&1 || true \
    && find /opt/venv -type d -name "__pycache__" -exec rm -rf {} +

FROM python:3.12-slim AS runtime

RUN groupadd -g 10001 -r appuser \
    && useradd -u 10001 -r -g appuser -d /nonexistent -s /usr/sbin/nologin appuser

ENV PATH="/opt/venv/bin:${PATH}"
ENV PYTHONDONTWRITEBYTECODE=1
ENV PYTHONUNBUFFERED=1

WORKDIR /app

COPY --from=builder --chown=root:root --chmod=0555 /opt/venv /opt/venv
COPY --chown=root:root --chmod=0444 app.py /app/app.py

USER 10001:10001
EXPOSE 8090
ENTRYPOINT ["python3", "/app/app.py"]
