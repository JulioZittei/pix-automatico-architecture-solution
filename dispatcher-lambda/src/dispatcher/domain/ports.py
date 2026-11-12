from __future__ import annotations

from typing import Any, Protocol

from dispatcher.domain.models import OutboxEvent


class OperationalPublisher(Protocol):
    def publish(self, queue_name: str, payload: str) -> None: ...


class AnalyticalPublisher(Protocol):
    def publish_analytical_event(self, event: OutboxEvent) -> None: ...


class DeadLetterPublisher(Protocol):
    def send_to_dlq(self, raw_record: dict[str, Any], error_message: str) -> None: ...

