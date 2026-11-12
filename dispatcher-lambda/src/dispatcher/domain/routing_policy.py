from __future__ import annotations

from dataclasses import dataclass

from dispatcher.domain.models import Destination


@dataclass(frozen=True, slots=True)
class RoutingPolicy:
    response_outbound_queue: str = "authorization-response-outbound"
    cancellation_outbound_queue: str = "cancellation-request-outbound"

    def resolve_operational_queue(self, destination: Destination) -> str | None:
        if destination == Destination.AUTHORIZATION_RESPONSE_OUTBOUND:
            return self.response_outbound_queue
        if destination == Destination.CANCELLATION_REQUEST_OUTBOUND:
            return self.cancellation_outbound_queue
        return None

