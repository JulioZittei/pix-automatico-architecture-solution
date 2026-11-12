from __future__ import annotations

import json
from typing import Any

from dispatcher.domain.models import OutboxEvent


class BotoFirehoseAnalyticalPublisher:
    def __init__(self, firehose_client: Any, delivery_stream_name: str) -> None:
        self._firehose_client = firehose_client
        self._delivery_stream_name = delivery_stream_name

    def publish_analytical_event(self, event: OutboxEvent) -> None:
        partition_date = event.created_at[:10].replace("-", "/")
        envelope: dict[str, Any] = _flatten_state_snapshot(event.state_snapshot)
        envelope.update(
            {
                "eventType": event.event_type,
                "eventId": event.event_id,
                "recurrenceId": event.recurrence_id,
                "recurrenceUuid": event.recurrence_uuid,
                "idempotencyKey": event.idempotency_key,
                "outboundDestination": event.outbound_destination.value,
                "createdAt": event.created_at,
                "partitionDate": partition_date,
                "outboundMessage": event.outbound_payload,
            }
        )
        line = (json.dumps(envelope, separators=(",", ":")) + "\n").encode("utf-8")
        self._firehose_client.put_record(
            DeliveryStreamName=self._delivery_stream_name,
            Record={"Data": line},
        )


def _flatten_state_snapshot(raw: str | None) -> dict[str, Any]:
    if raw is None:
        return {}
    try:
        parsed = json.loads(raw)
    except json.JSONDecodeError:
        return {}
    if not isinstance(parsed, dict):
        return {}
    return parsed

