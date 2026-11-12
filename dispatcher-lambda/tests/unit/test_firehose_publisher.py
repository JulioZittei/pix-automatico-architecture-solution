from __future__ import annotations

import json
from typing import Any

from dispatcher.domain.models import Destination, OutboxEvent
from dispatcher.infrastructure.firehose_publisher import BotoFirehoseAnalyticalPublisher
from dispatcher.infrastructure.stream_parser import parse_stream_record


class _FakeFirehose:
    def __init__(self) -> None:
        self.records: list[dict[str, Any]] = []

    def put_record(self, DeliveryStreamName: str, Record: dict[str, bytes]) -> None:  # noqa: N803
        self.records.append(json.loads(Record["Data"].decode("utf-8")))


def _event(state_snapshot: str | None) -> OutboxEvent:
    return OutboxEvent(
        sequence_number="1",
        event_id="evt-1",
        event_type="AUTHORIZATION_CONFIRMED",
        recurrence_id="RR1234567820260501ABCDEFGHIJK",
        recurrence_uuid="11111111-1111-3111-8111-111111111111",
        idempotency_key="idem-1",
        outbound_destination=Destination.NONE,
        outbound_payload=None,
        response_snapshot="{}",
        created_at="2026-05-01T10:00:00Z",
        state_snapshot=state_snapshot,
    )


def test_should_flatten_state_snapshot_columns_next_to_event_name() -> None:
    firehose = _FakeFirehose()
    snapshot = json.dumps({"status": "CONFIRMED", "creditorName": "Streaming", "amount": 10.5})

    BotoFirehoseAnalyticalPublisher(firehose, "stream").publish_analytical_event(_event(snapshot))

    row = firehose.records[0]
    assert row["eventType"] == "AUTHORIZATION_CONFIRMED"
    assert row["status"] == "CONFIRMED"
    assert row["creditorName"] == "Streaming"
    assert row["partitionDate"] == "2026/05/01"
    assert "stateSnapshot" not in row


def test_should_publish_event_columns_even_when_snapshot_is_missing_or_invalid() -> None:
    firehose = _FakeFirehose()
    publisher = BotoFirehoseAnalyticalPublisher(firehose, "stream")

    publisher.publish_analytical_event(_event(None))
    publisher.publish_analytical_event(_event("not-json"))
    publisher.publish_analytical_event(_event("[1,2]"))

    assert all(row["eventType"] == "AUTHORIZATION_CONFIRMED" for row in firehose.records)
    assert all("status" not in row for row in firehose.records)


def test_should_parse_state_snapshot_from_stream_record() -> None:
    record = {
        "eventName": "INSERT",
        "eventID": "x",
        "dynamodb": {
            "SequenceNumber": "9",
            "NewImage": {
                "eventId": {"S": "e"},
                "eventType": {"S": "T"},
                "recurrenceId": {"S": "R"},
                "recurrenceUuid": {"S": "U"},
                "idempotencyKey": {"S": "K"},
                "outboundDestination": {"S": "NONE"},
                "stateSnapshot": {"S": '{"status":"PENDING"}'},
                "createdAt": {"S": "2026-05-01T10:00:00Z"},
            },
        },
    }
    parsed = parse_stream_record(record)
    assert parsed is not None
    assert parsed.state_snapshot == '{"status":"PENDING"}'
