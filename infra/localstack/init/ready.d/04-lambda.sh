#!/usr/bin/env bash
set -euo pipefail

echo "[init-04] Packaging and deploying Python Dispatcher Lambda..."

python3 - <<'PY'
import os
import zipfile

src_root = "/opt/dispatcher-src"
zip_path = "/tmp/dispatcher-lambda.zip"

with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
    for folder, _, files in os.walk(src_root):
        if "__pycache__" in folder:
            continue
        for filename in files:
            if not filename.endswith(".py"):
                continue
            full_path = os.path.join(folder, filename)
            rel_path = os.path.relpath(full_path, src_root)
            zf.write(full_path, rel_path)
PY

LAMBDA_ROLE_ARN=$(awslocal iam create-role \
  --role-name pix-dispatcher-lambda-role \
  --assume-role-policy-document '{"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":{"Service":"lambda.amazonaws.com"},"Action":"sts:AssumeRole"}]}' \
  --query 'Role.Arn' --output text)

awslocal lambda create-function \
  --function-name pix-authorization-dispatcher \
  --runtime python3.12 \
  --role "${LAMBDA_ROLE_ARN}" \
  --handler dispatcher.presentation.handler.lambda_handler \
  --zip-file fileb:///tmp/dispatcher-lambda.zip \
  --timeout 30 \
  --environment "Variables={RESPONSE_OUTBOUND_QUEUE=authorization-response-outbound,CANCELLATION_OUTBOUND_QUEUE=cancellation-request-outbound,AUTHORIZATION_DLQ_QUEUE=authorization-dlq,ANALYTICS_FIREHOSE_STREAM=pix-authorizations-analytics-stream}" >/dev/null

awslocal lambda wait function-active-v2 --function-name pix-authorization-dispatcher

STREAM_ARN=$(awslocal dynamodb describe-table \
  --table-name pix-authorization-events \
  --query 'Table.LatestStreamArn' --output text)

for _ in $(seq 1 20); do
  STREAM_STATUS=$(awslocal dynamodbstreams describe-stream \
    --stream-arn "${STREAM_ARN}" \
    --query 'StreamDescription.StreamStatus' --output text 2>/dev/null || echo "CREATING")
  if [ "${STREAM_STATUS}" = "ENABLED" ]; then
    break
  fi
  sleep 1
done

awslocal lambda create-event-source-mapping \
  --function-name pix-authorization-dispatcher \
  --event-source-arn "${STREAM_ARN}" \
  --batch-size 100 \
  --starting-position TRIM_HORIZON \
  --function-response-types ReportBatchItemFailures >/dev/null

touch /tmp/localstack-init-ready
echo "[init-04] Dispatcher Lambda and DynamoDB Stream event-source-mapping ACTIVE."

