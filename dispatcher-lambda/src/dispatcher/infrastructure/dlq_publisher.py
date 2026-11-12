from __future__ import annotations

import json
from typing import Any


class BotoSqsDeadLetterPublisher:
    def __init__(self, sqs_client: Any, dlq_queue_name: str) -> None:
        self._sqs_client = sqs_client
        self._dlq_queue_name = dlq_queue_name
        self._dlq_url: str | None = None

    def send_to_dlq(self, raw_record: dict[str, Any], error_message: str) -> None:
        if self._dlq_url is None:
            self._dlq_url = self._sqs_client.get_queue_url(QueueName=self._dlq_queue_name)[
                "QueueUrl"
            ]
        envelope = json.dumps({"error": error_message, "rawRecord": raw_record})
        self._sqs_client.send_message(QueueUrl=self._dlq_url, MessageBody=envelope)

