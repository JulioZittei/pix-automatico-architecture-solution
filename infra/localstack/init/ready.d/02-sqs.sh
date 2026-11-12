#!/usr/bin/env bash
set -euo pipefail

echo "[init-02] Creating SQS queues..."

QUEUES=(
  "authorization-request-inbound-dlq"
  "cancellation-request-inbound-dlq"
  "authorization-response-inbound-dlq"
  "authorization-request-inbound"
  "cancellation-request-inbound"
  "authorization-response-inbound"
  "authorization-response-outbound"
  "cancellation-request-outbound"
  "authorization-dlq"
)

for queue in "${QUEUES[@]}"; do
  awslocal sqs create-queue --queue-name "${queue}" >/dev/null
  echo "[init-02] Created queue: ${queue}"
done

echo "[init-02] All SQS queues ready."

