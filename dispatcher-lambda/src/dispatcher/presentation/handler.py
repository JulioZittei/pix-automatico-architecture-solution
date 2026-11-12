from __future__ import annotations

import logging
import os
from typing import Any

import boto3

from dispatcher.application.dispatch_batch import DispatchBatchUseCase
from dispatcher.domain.routing_policy import RoutingPolicy
from dispatcher.infrastructure.dlq_publisher import BotoSqsDeadLetterPublisher
from dispatcher.infrastructure.firehose_publisher import BotoFirehoseAnalyticalPublisher
from dispatcher.infrastructure.sqs_publisher import BotoSqsOperationalPublisher

logging.getLogger().setLevel(logging.INFO)

_CACHED_USE_CASE: DispatchBatchUseCase | None = None


def reset_cached_use_case() -> None:
    global _CACHED_USE_CASE
    _CACHED_USE_CASE = None


def _get_or_create_use_case() -> DispatchBatchUseCase:
    global _CACHED_USE_CASE
    if _CACHED_USE_CASE is not None:
        return _CACHED_USE_CASE

    region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION", "us-east-1")
    endpoint_url = os.getenv("AWS_ENDPOINT_URL") or None

    sqs_client = boto3.client("sqs", region_name=region, endpoint_url=endpoint_url)
    firehose_client = boto3.client("firehose", region_name=region, endpoint_url=endpoint_url)

    response_queue = os.getenv("RESPONSE_OUTBOUND_QUEUE", "authorization-response-outbound")
    cancellation_queue = os.getenv("CANCELLATION_OUTBOUND_QUEUE", "cancellation-request-outbound")
    dlq_queue = os.getenv("AUTHORIZATION_DLQ_QUEUE", "authorization-dlq")
    firehose_stream = os.getenv("ANALYTICS_FIREHOSE_STREAM", "pix-authorizations-analytics-stream")

    _CACHED_USE_CASE = DispatchBatchUseCase(
        operational_publisher=BotoSqsOperationalPublisher(sqs_client),
        analytical_publisher=BotoFirehoseAnalyticalPublisher(firehose_client, firehose_stream),
        dlq_publisher=BotoSqsDeadLetterPublisher(sqs_client, dlq_queue),
        routing_policy=RoutingPolicy(
            response_outbound_queue=response_queue,
            cancellation_outbound_queue=cancellation_queue,
        ),
    )
    return _CACHED_USE_CASE


def lambda_handler(event: dict[str, Any], _context: Any) -> dict[str, list[dict[str, str]]]:
    records = event.get("Records") or []
    return _get_or_create_use_case().execute(records)

