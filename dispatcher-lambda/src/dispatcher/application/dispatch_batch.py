from __future__ import annotations

import logging
from typing import Any

from dispatcher.domain.models import OutboxEvent
from dispatcher.domain.ports import (
    AnalyticalPublisher,
    DeadLetterPublisher,
    OperationalPublisher,
)
from dispatcher.domain.routing_policy import RoutingPolicy
from dispatcher.infrastructure.stream_parser import extract_item_identifier, parse_stream_record

logger = logging.getLogger(__name__)


class DispatchBatchUseCase:
    def __init__(
        self,
        operational_publisher: OperationalPublisher,
        analytical_publisher: AnalyticalPublisher,
        dlq_publisher: DeadLetterPublisher,
        routing_policy: RoutingPolicy,
    ) -> None:
        self._operational_publisher = operational_publisher
        self._analytical_publisher = analytical_publisher
        self._dlq_publisher = dlq_publisher
        self._routing_policy = routing_policy

    def execute(self, records: list[dict[str, Any]]) -> dict[str, list[dict[str, str]]]:
        failures: list[dict[str, str]] = []
        for raw_record in records:
            failure_id = self._process_single_record(raw_record)
            if failure_id is not None:
                failures.append({"itemIdentifier": failure_id})
        return {"batchItemFailures": failures}

    def _process_single_record(self, raw_record: dict[str, Any]) -> str | None:
        try:
            event = parse_stream_record(raw_record)
            if event is None:
                return None
            self._dispatch_event(event)
            return None
        except Exception as exc:
            item_id = extract_item_identifier(raw_record)
            logger.exception(
                "Failed dispatching outbox stream record itemIdentifier=%s error=%s",
                item_id,
                exc,
            )
            self._safe_send_to_dlq(raw_record, str(exc))
            return item_id

    def _dispatch_event(self, event: OutboxEvent) -> None:
        queue_name = self._routing_policy.resolve_operational_queue(event.outbound_destination)
        if queue_name is not None and event.outbound_payload is not None:
            self._operational_publisher.publish(queue_name, event.outbound_payload)
        self._analytical_publisher.publish_analytical_event(event)
        logger.info(
            "Dispatched outbox event eventId=%s eventType=%s "
            "recurrenceUuid=%s idempotencyKey=%s queue=%s",
            event.event_id,
            event.event_type,
            event.recurrence_uuid,
            event.idempotency_key,
            queue_name or "NONE",
        )

    def _safe_send_to_dlq(self, raw_record: dict[str, Any], error_message: str) -> None:
        try:
            self._dlq_publisher.send_to_dlq(raw_record, error_message)
        except Exception as dlq_exc:
            logger.error("Failed forwarding poison record to DLQ error=%s", dlq_exc)
