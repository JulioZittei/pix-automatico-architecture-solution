from __future__ import annotations

from typing import Any

from dispatcher.domain.models import Destination, OutboxEvent


def extract_item_identifier(raw_record: dict[str, Any]) -> str:
    ddb_block = raw_record.get("dynamodb") or {}
    seq = ddb_block.get("SequenceNumber")
    if isinstance(seq, str) and seq:
        return seq
    event_id = raw_record.get("eventID")
    if isinstance(event_id, str) and event_id:
        return event_id
    return "unknown"


def parse_stream_record(raw_record: dict[str, Any]) -> OutboxEvent | None:
    if raw_record.get("eventName") != "INSERT":
        return None

    ddb_block = raw_record.get("dynamodb")
    if not isinstance(ddb_block, dict):
        raise ValueError("Missing dynamodb section in stream record")

    new_image = ddb_block.get("NewImage")
    if not isinstance(new_image, dict) or not new_image:
        raise ValueError("Missing NewImage in INSERT stream record")

    return OutboxEvent(
        sequence_number=extract_item_identifier(raw_record),
        event_id=_require_string(new_image, "eventId"),
        event_type=_require_string(new_image, "eventType"),
        recurrence_id=_require_string(new_image, "recurrenceId"),
        recurrence_uuid=_require_string(new_image, "recurrenceUuid"),
        idempotency_key=_require_string(new_image, "idempotencyKey"),
        outbound_destination=Destination(_require_string(new_image, "outboundDestination")),
        outbound_payload=_optional_string(new_image, "outboundPayload"),
        response_snapshot=_optional_string(new_image, "responseSnapshot"),
        created_at=_require_string(new_image, "createdAt"),
        state_snapshot=_optional_string(new_image, "stateSnapshot"),
    )


def _require_string(image: dict[str, Any], key: str) -> str:
    value = _optional_string(image, key)
    if value is None or not value.strip():
        raise ValueError(f"Required stream attribute '{key}' is missing")
    return value


def _optional_string(image: dict[str, Any], key: str) -> str | None:
    attr = image.get(key)
    if not isinstance(attr, dict):
        return None
    raw = attr.get("S")
    if isinstance(raw, str):
        return raw
    return None

