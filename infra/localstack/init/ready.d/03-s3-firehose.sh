#!/usr/bin/env bash
set -euo pipefail

echo "[init-03] Creating S3 Data Lake bucket and Kinesis Firehose delivery stream..."

awslocal s3 mb s3://pix-automatico-analytics-lake >/dev/null

FIREHOSE_ROLE_ARN=$(awslocal iam create-role \
  --role-name pix-firehose-role \
  --assume-role-policy-document '{"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":{"Service":"firehose.amazonaws.com"},"Action":"sts:AssumeRole"}]}' \
  --query 'Role.Arn' --output text)

awslocal firehose create-delivery-stream \
  --delivery-stream-name pix-authorizations-analytics-stream \
  --delivery-stream-type DirectPut \
  --extended-s3-destination-configuration "{
    \"RoleARN\": \"${FIREHOSE_ROLE_ARN}\",
    \"BucketARN\": \"arn:aws:s3:::pix-automatico-analytics-lake\",
    \"Prefix\": \"events/!{timestamp:yyyy/MM/dd}/\",
    \"ErrorOutputPrefix\": \"errors/!{firehose:error-output-type}/!{timestamp:yyyy/MM/dd}/\",
    \"BufferingHints\": {\"SizeInMBs\": 1, \"IntervalInSeconds\": 1}
  }" >/dev/null

echo "[init-03] S3 bucket and Firehose stream ready."

