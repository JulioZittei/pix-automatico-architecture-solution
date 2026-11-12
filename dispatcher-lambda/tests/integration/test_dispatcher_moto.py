from __future__ import annotations

import json
import os
from typing import Any

import boto3
from moto import mock_aws

from dispatcher.presentation.handler import lambda_handler, reset_cached_use_case


@mock_aws
def test_should_dispatch_end_to_end_to_sqs_firehose_s3_and_dlq_with_moto() -> None:
    os.environ["AWS_DEFAULT_REGION"] = "us-east-1"
    os.environ.pop("AWS_ENDPOINT_URL", None)
    os.environ["RESPONSE_OUTBOUND_QUEUE"] = "authorization-response-outbound"
    os.environ["CANCELLATION_OUTBOUND_QUEUE"] = "cancellation-request-outbound"
    os.environ["AUTHORIZATION_DLQ_QUEUE"] = "authorization-dlq"
    os.environ["ANALYTICS_FIREHOSE_STREAM"] = "pix-authorizations-analytics-stream"
    reset_cached_use_case()

    sqs = boto3.client("sqs", region_name="us-east-1")
    resp_q_url = sqs.create_queue(QueueName="authorization-response-outbound")["QueueUrl"]
    canc_q_url = sqs.create_queue(QueueName="cancellation-request-outbound")["QueueUrl"]
    dlq_url = sqs.create_queue(QueueName="authorization-dlq")["QueueUrl"]

    s3 = boto3.client("s3", region_name="us-east-1")
    bucket_name = "pix-automatico-analytics-lake"
    s3.create_bucket(Bucket=bucket_name)

    iam = boto3.client("iam", region_name="us-east-1")
    role_arn = iam.create_role(
        RoleName="firehose-role",
        AssumeRolePolicyDocument='{"Version":"2012-10-17","Statement":[]}',
    )["Role"]["Arn"]

    firehose = boto3.client("firehose", region_name="us-east-1")
    firehose.create_delivery_stream(
        DeliveryStreamName="pix-authorizations-analytics-stream",
        DeliveryStreamType="DirectPut",
        ExtendedS3DestinationConfiguration={
            "RoleARN": role_arn,
            "BucketARN": f"arn:aws:s3:::{bucket_name}",
            "Prefix": "events/!{timestamp:yyyy/MM/dd}/",
            "ErrorOutputPrefix": "errors/",
        },
    )

    stream_event: dict[str, Any] = {
        "Records": [
            {
                "eventID": "e1",
                "eventName": "INSERT",
                "dynamodb": {
                    "SequenceNumber": "5001",
                    "NewImage": {
                        "eventId": {"S": "evt-5001"},
                        "eventType": {"S": "AUTHORIZATION_CONFIRMED"},
                        "recurrenceId": {"S": "RR1234567820260501ABCDEFGHIJK"},
                        "recurrenceUuid": {"S": "11111111-1111-3111-8111-111111111111"},
                        "idempotencyKey": {"S": "idem-5001"},
                        "outboundDestination": {"S": "AUTHORIZATION_RESPONSE_OUTBOUND"},
                        "outboundPayload": {
                            "S": json.dumps({"mandateStatus": "CFDB", "accepted": True})
                        },
                        "responseSnapshot": {"S": json.dumps({"status": "CONFIRMED"})},
                        "createdAt": {"S": "2026-05-01T12:30:00Z"},
                    },
                },
            },
            {
                "eventID": "e2",
                "eventName": "INSERT",
                "dynamodb": {
                    "SequenceNumber": "5002",
                    "NewImage": {
                        "eventId": {"S": "evt-5002"},
                        "eventType": {"S": "AUTHORIZATION_CANCELED_BY_PAYER"},
                        "recurrenceId": {"S": "RR1234567820260501ABCDEFGHIJK"},
                        "recurrenceUuid": {"S": "11111111-1111-3111-8111-111111111111"},
                        "idempotencyKey": {"S": "idem-5002"},
                        "outboundDestination": {"S": "CANCELLATION_REQUEST_OUTBOUND"},
                        "outboundPayload": {"S": json.dumps({"cancellationReason": "SLDB"})},
                        "createdAt": {"S": "2026-05-01T13:00:00Z"},
                    },
                },
            },
            {
                "eventID": "e3-broken",
                "eventName": "INSERT",
                "dynamodb": {
                    "SequenceNumber": "5003",
                    "NewImage": {
                        "eventId": {"S": "evt-5003"},
                        "eventType": {"S": "BROKEN"},
                        "recurrenceId": {"S": "RR1234567820260501ABCDEFGHIJK"},
                        "recurrenceUuid": {"S": "11111111-1111-3111-8111-111111111111"},
                        "idempotencyKey": {"S": "idem-5003"},
                        "outboundDestination": {"S": "AUTHORIZATION_RESPONSE_OUTBOUND"},
                        "createdAt": {"S": "2026-05-01T13:05:00Z"},
                    },
                },
            },
        ]
    }

    response = lambda_handler(stream_event, None)
    assert response == {"batchItemFailures": [{"itemIdentifier": "5003"}]}

    resp_msgs = sqs.receive_message(QueueUrl=resp_q_url, MaxNumberOfMessages=10).get("Messages", [])
    assert len(resp_msgs) == 1
    assert json.loads(resp_msgs[0]["Body"])["mandateStatus"] == "CFDB"

    canc_msgs = sqs.receive_message(QueueUrl=canc_q_url, MaxNumberOfMessages=10).get("Messages", [])
    assert len(canc_msgs) == 1
    assert json.loads(canc_msgs[0]["Body"])["cancellationReason"] == "SLDB"

    dlq_msgs = sqs.receive_message(QueueUrl=dlq_url, MaxNumberOfMessages=10).get("Messages", [])
    assert len(dlq_msgs) == 1

    s3_objects = s3.list_objects_v2(Bucket=bucket_name).get("Contents", [])
    assert len(s3_objects) >= 1
