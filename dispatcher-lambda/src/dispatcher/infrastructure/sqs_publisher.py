from __future__ import annotations

from typing import Any


class BotoSqsOperationalPublisher:
    def __init__(self, sqs_client: Any) -> None:
        self._sqs_client = sqs_client
        self._queue_urls: dict[str, str] = {}

    def publish(self, queue_name: str, payload: str) -> None:
        queue_url = self._resolve_queue_url(queue_name)
        self._sqs_client.send_message(QueueUrl=queue_url, MessageBody=payload)

    def _resolve_queue_url(self, queue_name: str) -> str:
        cached = self._queue_urls.get(queue_name)
        if cached is not None:
            return cached
        url: str = self._sqs_client.get_queue_url(QueueName=queue_name)["QueueUrl"]
        self._queue_urls[queue_name] = url
        return url

