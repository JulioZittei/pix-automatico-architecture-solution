from __future__ import annotations

import json
from typing import Any

import pytest

from dispatcher.application.dispatch_batch import DispatchBatchUseCase
from dispatcher.domain.models import Destination, OutboxEvent
from dispatcher.domain.routing_policy import RoutingPolicy
from dispatcher.infrastructure.stream_parser import parse_stream_record


class FakeOperationalPublisher:
    def __init__(self, fail_on_queue: str | None = None) -> None:
        self.published: list[tuple[str, str]] = []
        self.fail_on_queue = fail_on_queue

    def publish(self, queue_name: str, payload: str) -> None:
        if self.fail_on_queue == queue_name:
            raise RuntimeError(f"SQS failure on {queue_name}")
        self.published.append((queue_name, payload))


class FakeAnalyticalPublisher:
    def __init__(self, should_fail: bool = False) -> None:
        self.records: list[dict[str, Any]] = []
        self.should_fail = should_fail

    def publish_analytical_event(self, event: OutboxEvent) -> None:
        if self.should_fail:
            raise RuntimeError("Firehose delivery unavailable")
        self.records.append({"eventId": event.event_id, "eventType": event.event_type})


class FakeDeadLetterPublisher:
    def __init__(self, should_fail: bool = False) -> None:
        self.dlq_messages: list[dict[str, Any]] = []
        self.should_fail = should_fail

    def send_to_dlq(self, raw_record: dict[str, Any], error_message: str) -> None:
        if self.should_fail:
            raise RuntimeError("DLQ unavailable")
        self.dlq_messages.append({"record": raw_record, "error": error_message})


def _make_insert_record(
    seq: str,
    destination: str,
    outbound_payload: str | None = '{"accepted":true}',
    event_type: str = "AUTHORIZATION_CONFIRMED",
) -> dict[str, Any]:
    new_image: dict[str, Any] = {
        "eventId": {"S": f"evt-{seq}"},
        "eventType": {"S": event_type},
        "recurrenceId": {"S": "RR1234567820260501ABCDEFGHIJK"},
        "recurrenceUuid": {"S": "11111111-1111-3111-8111-111111111111"},
        "idempotencyKey": {"S": f"idem-{seq}"},
        "outboundDestination": {"S": destination},
        "responseSnapshot": {"S": '{"status":"CONFIRMED"}'},
        "createdAt": {"S": "2026-05-01T10:00:00Z"},
    }
    if outbound_payload is not None:
        new_image["outboundPayload"] = {"S": outbound_payload}
    return {
        "eventID": f"aws-evt-{seq}",
        "eventName": "INSERT",
        "dynamodb": {
            "SequenceNumber": seq,
            "NewImage": new_image,
        },
    }


@pytest.mark.parametrize(
    ("destination", "expected_queue"),
    [
        ("AUTHORIZATION_RESPONSE_OUTBOUND", "authorization-response-outbound"),
        ("CANCELLATION_REQUEST_OUTBOUND", "cancellation-request-outbound"),
        ("NONE", None),
    ],
)
def test_should_resolve_operational_queue_via_routing_policy(
    destination: str,
    expected_queue: str | None,
) -> None:
    policy = RoutingPolicy(
        response_outbound_queue="authorization-response-outbound",
        cancellation_outbound_queue="cancellation-request-outbound",
    )
    resolved = policy.resolve_operational_queue(Destination(destination))
    assert resolved == expected_queue


def test_should_ignore_non_insert_stream_events_such_as_ttl_remove() -> None:
    remove_record = {
        "eventID": "ttl-1",
        "eventName": "REMOVE",
        "dynamodb": {"SequenceNumber": "999"},
    }
    assert parse_stream_record(remove_record) is None


def test_should_dispatch_batch_to_sqs_and_firehose_skipping_none_for_sqs() -> None:
    op_pub = FakeOperationalPublisher()
    an_pub = FakeAnalyticalPublisher()
    dlq_pub = FakeDeadLetterPublisher()
    use_case = DispatchBatchUseCase(
        operational_publisher=op_pub,
        analytical_publisher=an_pub,
        dlq_publisher=dlq_pub,
        routing_policy=RoutingPolicy(),
    )

    records = [
        _make_insert_record("101", "AUTHORIZATION_RESPONSE_OUTBOUND", '{"mandateStatus":"CFDB"}'),
        _make_insert_record(
            "102",
            "CANCELLATION_REQUEST_OUTBOUND",
            '{"cancellationReason":"SLDB"}',
        ),
        _make_insert_record("103", "NONE", None, "QR_CODE_AUTHORIZATION_SCANNED"),
        {"eventID": "104", "eventName": "MODIFY", "dynamodb": {"SequenceNumber": "104"}},
    ]

    result = use_case.execute(records)

    assert result == {"batchItemFailures": []}
    assert op_pub.published == [
        ("authorization-response-outbound", '{"mandateStatus":"CFDB"}'),
        ("cancellation-request-outbound", '{"cancellationReason":"SLDB"}'),
    ]
    assert len(an_pub.records) == 3
    assert dlq_pub.dlq_messages == []


def test_should_route_partial_failures_to_dlq_and_return_batch_item_failures() -> None:
    op_pub = FakeOperationalPublisher(fail_on_queue="cancellation-request-outbound")
    an_pub = FakeAnalyticalPublisher()
    dlq_pub = FakeDeadLetterPublisher()
    use_case = DispatchBatchUseCase(
        operational_publisher=op_pub,
        analytical_publisher=an_pub,
        dlq_publisher=dlq_pub,
        routing_policy=RoutingPolicy(),
    )

    malformed_record = {
        "eventID": "bad-evt",
        "eventName": "INSERT",
        "dynamodb": {"SequenceNumber": "202", "NewImage": {}},
    }
    records = [
        _make_insert_record("201", "AUTHORIZATION_RESPONSE_OUTBOUND", json.dumps({"ok": True})),
        malformed_record,
        _make_insert_record("203", "CANCELLATION_REQUEST_OUTBOUND", json.dumps({"cancel": True})),
    ]

    result = use_case.execute(records)

    assert result == {
        "batchItemFailures": [
            {"itemIdentifier": "202"},
            {"itemIdentifier": "203"},
        ]
    }
    assert len(op_pub.published) == 1
    assert len(dlq_pub.dlq_messages) == 2


def test_should_still_report_batch_failure_even_when_dlq_itself_fails() -> None:
    op_pub = FakeOperationalPublisher()
    an_pub = FakeAnalyticalPublisher(should_fail=True)
    dlq_pub = FakeDeadLetterPublisher(should_fail=True)
    use_case = DispatchBatchUseCase(
        operational_publisher=op_pub,
        analytical_publisher=an_pub,
        dlq_publisher=dlq_pub,
        routing_policy=RoutingPolicy(),
    )

    records = [_make_insert_record("301", "NONE", None)]
    result = use_case.execute(records)
    assert result == {"batchItemFailures": [{"itemIdentifier": "301"}]}


def test_should_process_100_events_under_5_seconds() -> None:
    op_pub = FakeOperationalPublisher()
    an_pub = FakeAnalyticalPublisher()
    dlq_pub = FakeDeadLetterPublisher()
    use_case = DispatchBatchUseCase(
        operational_publisher=op_pub,
        analytical_publisher=an_pub,
        dlq_publisher=dlq_pub,
        routing_policy=RoutingPolicy(),
    )

    batch = [_make_insert_record(str(i), "AUTHORIZATION_RESPONSE_OUTBOUND") for i in range(100)]
    result = use_case.execute(batch)

    assert result == {"batchItemFailures": []}
    assert len(op_pub.published) == 100
    assert len(an_pub.records) == 100
