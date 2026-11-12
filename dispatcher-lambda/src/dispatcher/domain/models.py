from __future__ import annotations

from dataclasses import dataclass
from enum import StrEnum


class Destination(StrEnum):
    AUTHORIZATION_RESPONSE_OUTBOUND = "AUTHORIZATION_RESPONSE_OUTBOUND"
    CANCELLATION_REQUEST_OUTBOUND = "CANCELLATION_REQUEST_OUTBOUND"
    NONE = "NONE"


@dataclass(frozen=True, slots=True)
class OutboxEvent:
    sequence_number: str
    event_id: str
    event_type: str
    recurrence_id: str
    recurrence_uuid: str
    idempotency_key: str
    outbound_destination: Destination
    outbound_payload: str | None
    response_snapshot: str | None
    created_at: str
    state_snapshot: str | None = None

    def __post_init__(self) -> None:
        if self.outbound_destination != Destination.NONE and not self.outbound_payload:
            raise ValueError(
                f"outbound_payload is required when destination is {self.outbound_destination}"
            )

