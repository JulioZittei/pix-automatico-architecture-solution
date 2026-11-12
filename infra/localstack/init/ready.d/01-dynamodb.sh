#!/usr/bin/env bash
set -euo pipefail

echo "[init-01] Creating DynamoDB tables..."

awslocal dynamodb create-table \
  --table-name pix-authorizations-state \
  --attribute-definitions \
    AttributeName=recurrenceUuid,AttributeType=S \
    AttributeName=recurrenceId,AttributeType=S \
    AttributeName=payerDocument,AttributeType=S \
    AttributeName=gsiStatusSortKey,AttributeType=S \
    AttributeName=status,AttributeType=S \
    AttributeName=requestExpiresAtEpochMillis,AttributeType=N \
  --key-schema \
    AttributeName=recurrenceUuid,KeyType=HASH \
    AttributeName=recurrenceId,KeyType=RANGE \
  --global-secondary-indexes '[
    {
      "IndexName": "gsi-payer-status",
      "KeySchema": [
        {"AttributeName": "payerDocument", "KeyType": "HASH"},
        {"AttributeName": "gsiStatusSortKey", "KeyType": "RANGE"}
      ],
      "Projection": {"ProjectionType": "ALL"}
    },
    {
      "IndexName": "gsi-status-expiration",
      "KeySchema": [
        {"AttributeName": "status", "KeyType": "HASH"},
        {"AttributeName": "requestExpiresAtEpochMillis", "KeyType": "RANGE"}
      ],
      "Projection": {"ProjectionType": "ALL"}
    }
  ]' \
  --billing-mode PAY_PER_REQUEST >/dev/null

awslocal dynamodb create-table \
  --table-name pix-authorization-events \
  --attribute-definitions \
    AttributeName=recurrenceUuid,AttributeType=S \
    AttributeName=idempotencyKey,AttributeType=S \
  --key-schema \
    AttributeName=recurrenceUuid,KeyType=HASH \
    AttributeName=idempotencyKey,KeyType=RANGE \
  --stream-specification StreamEnabled=true,StreamViewType=NEW_IMAGE \
  --billing-mode PAY_PER_REQUEST >/dev/null

awslocal dynamodb wait table-exists --table-name pix-authorizations-state
awslocal dynamodb wait table-exists --table-name pix-authorization-events

awslocal dynamodb update-time-to-live \
  --table-name pix-authorization-events \
  --time-to-live-specification "Enabled=true,AttributeName=ttl" >/dev/null

echo "[init-01] DynamoDB tables ACTIVE with Streams and 7-day TTL enabled."
