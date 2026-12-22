from __future__ import annotations

import json
import logging
import os
import random
import string
import threading
import time
from datetime import UTC, datetime, timedelta
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any
from urllib.parse import parse_qs, urlparse

import boto3

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [receiver-simulator] %(levelname)s %(message)s",
)
logger = logging.getLogger("receiver-simulator")

AWS_REGION = os.getenv("AWS_REGION", "us-east-1")
AWS_ENDPOINT_URL = os.getenv("AWS_ENDPOINT_URL", "http://localstack:4566")
PORT = int(os.getenv("SERVER_PORT", "8090"))
AUTO_ACK_CFDB = os.getenv("AUTO_ACK_CFDB", "true").lower() == "true"

RECEIVER_ISPB = "12345678"
PAYER_ISPB = "87654321"
DEFAULT_CREDITOR_CNPJ = "11222333000181"
DEFAULT_PAYER_CPF = "52998224725"

INBOUND_AUTH_REQ_Q = os.getenv("SQS_AUTH_REQUEST_INBOUND", "authorization-request-inbound")
INBOUND_CANCEL_REQ_Q = os.getenv("SQS_CANCEL_REQUEST_INBOUND", "cancellation-request-inbound")
INBOUND_AUTH_RESP_Q = os.getenv("SQS_AUTH_RESPONSE_INBOUND", "authorization-response-inbound")
OUTBOUND_AUTH_RESP_Q = os.getenv("SQS_AUTH_RESPONSE_OUTBOUND", "authorization-response-outbound")
OUTBOUND_CANCEL_REQ_Q = os.getenv("SQS_CANCEL_REQUEST_OUTBOUND", "cancellation-request-outbound")

_received_lock = threading.Lock()
_received_messages: list[dict[str, Any]] = []
_pending_j1_by_recurrence: dict[str, str] = {}


def _random_suffix(length: int) -> str:
    alphabet = string.ascii_uppercase + string.digits
    return "".join(random.choices(alphabet, k=length))


def _iso_now(delta_days: int = 0) -> str:
    dt = datetime.now(UTC) + timedelta(days=delta_days)
    return dt.strftime("%Y-%m-%dT%H:%M:%S.%f")[:-3] + "Z"


def _today_compact() -> str:
    return datetime.now(UTC).strftime("%Y%m%d")


def _sqs_client() -> Any:
    return boto3.client(
        "sqs",
        region_name=AWS_REGION,
        endpoint_url=AWS_ENDPOINT_URL,
        aws_access_key_id=os.getenv("AWS_ACCESS_KEY_ID", "test"),
        aws_secret_access_key=os.getenv("AWS_SECRET_ACCESS_KEY", "test"),
    )


def _send_sqs(sqs: Any, queue_name: str, payload: dict[str, Any]) -> dict[str, Any]:
    url = sqs.get_queue_url(QueueName=queue_name)["QueueUrl"]
    sqs.send_message(QueueUrl=url, MessageBody=json.dumps(payload))
    logger.info("Published stimulus to queue=%s payload=%s", queue_name, json.dumps(payload))
    return payload


def _build_default_auth_request(overrides: dict[str, Any]) -> dict[str, Any]:
    date_part = _today_compact()
    base: dict[str, Any] = {
        "messageId": f"M{RECEIVER_ISPB}{_random_suffix(23)}",
        "senderIspb": RECEIVER_ISPB,
        "recurrenceId": f"RR{RECEIVER_ISPB}{date_part}{_random_suffix(11)}",
        "requestId": f"SC{RECEIVER_ISPB}{date_part}{_random_suffix(11)}",
        "recurrenceType": "RCUR",
        "frequency": "MNTH",
        "firstCollectionDate": (datetime.now(UTC).date() + timedelta(days=15)).isoformat(),
        "mandatory": False,
        "amount": 89.90,
        "creditor": {
            "name": "StreamPlus Entretenimento S.A.",
            "document": DEFAULT_CREDITOR_CNPJ,
            "ispb": RECEIVER_ISPB,
        },
        "payer": {
            "document": DEFAULT_PAYER_CPF,
            "branch": "0001",
            "accountNumber": "987654",
            "ispb": PAYER_ISPB,
        },
        "contractNumber": f"CT-{_random_suffix(6)}",
        "description": "Assinatura Mensal",
        "recurrenceCreatedAt": _iso_now(),
        "requestCreatedAt": _iso_now(),
        "requestExpiresAt": _iso_now(delta_days=10),
    }
    base.update(overrides)
    return base


def _build_default_cancellation(overrides: dict[str, Any]) -> dict[str, Any]:
    date_part = _today_compact()
    base: dict[str, Any] = {
        "messageId": f"M{RECEIVER_ISPB}{_random_suffix(23)}",
        "senderIspb": RECEIVER_ISPB,
        "cancellationId": f"IC{RECEIVER_ISPB}{date_part}{_random_suffix(11)}",
        "recurrenceId": overrides.get("recurrenceId", ""),
        "cancellationReason": "SLCR",
        "canceler": {"document": DEFAULT_CREDITOR_CNPJ},
        "canceledAt": _iso_now(),
    }
    base.update(overrides)
    return base


def _build_default_ack(overrides: dict[str, Any]) -> dict[str, Any]:
    date_part = _today_compact()
    base: dict[str, Any] = {
        "messageId": f"M{RECEIVER_ISPB}{_random_suffix(23)}",
        "senderIspb": RECEIVER_ISPB,
        "statusInformationId": f"IS{RECEIVER_ISPB}{date_part}{_random_suffix(11)}",
        "originalMessageReferenceId": overrides.get("originalMessageReferenceId", ""),
        "recurrenceId": overrides.get("recurrenceId", ""),
        "accepted": True,
    }
    base.update(overrides)
    return base


def _poll_outbound_loop() -> None:
    sqs = _sqs_client()
    queues = [OUTBOUND_AUTH_RESP_Q, OUTBOUND_CANCEL_REQ_Q]
    while True:
        for queue_name in queues:
            try:
                url = sqs.get_queue_url(QueueName=queue_name)["QueueUrl"]
                resp = sqs.receive_message(
                    QueueUrl=url,
                    MaxNumberOfMessages=10,
                    WaitTimeSeconds=1,
                )
                for msg in resp.get("Messages", []):
                    body_raw = msg["Body"]
                    parsed = json.loads(body_raw)
                    record = {
                        "queue": queue_name,
                        "receivedAt": _iso_now(),
                        "payload": parsed,
                    }
                    with _received_lock:
                        _received_messages.append(record)
                        rec_id = parsed.get("recurrenceId", "")
                        orig_ref = parsed.get("originalMessageReferenceId", "")
                        if (
                            queue_name == OUTBOUND_AUTH_RESP_Q
                            and parsed.get("accepted") is True
                            and parsed.get("mandateStatus") == "PDNG"
                            and orig_ref.startswith("SC")
                        ):
                            _pending_j1_by_recurrence[rec_id] = orig_ref
                        if (
                            queue_name == OUTBOUND_AUTH_RESP_Q
                            and parsed.get("accepted") is False
                            and _pending_j1_by_recurrence.get(rec_id) == orig_ref
                        ):
                            _pending_j1_by_recurrence.pop(rec_id, None)
                    logger.info(
                        "Consumed outbound message from queue=%s recurrenceId=%s mandateStatus=%s",
                        queue_name,
                        parsed.get("recurrenceId"),
                        parsed.get("mandateStatus"),
                    )
                    if (
                        AUTO_ACK_CFDB
                        and queue_name == OUTBOUND_AUTH_RESP_Q
                        and parsed.get("accepted") is True
                        and parsed.get("mandateStatus") == "CFDB"
                    ):
                        rec_id = parsed.get("recurrenceId", "")
                        ack_payload = _build_default_ack(
                            {
                                "recurrenceId": rec_id,
                                "originalMessageReferenceId": parsed.get("statusInformationId", ""),
                            }
                        )
                        _send_sqs(sqs, INBOUND_AUTH_RESP_Q, ack_payload)
                        with _received_lock:
                            pending_j1_req_id = _pending_j1_by_recurrence.pop(rec_id, None)
                        if pending_j1_req_id and parsed.get("journey") in (2, 3, 4):
                            auto_cancel_payload = _build_default_cancellation(
                                {
                                    "recurrenceId": rec_id,
                                    "requestId": pending_j1_req_id,
                                    "cancellationReason": "SLCR",
                                }
                            )
                            logger.info(
                                "Auto-canceling pending Journey 1 requestId=%s after QR Code activation recurrenceId=%s",
                                pending_j1_req_id,
                                rec_id,
                            )
                            _send_sqs(sqs, INBOUND_CANCEL_REQ_Q, auto_cancel_payload)
                    if (
                        AUTO_ACK_CFDB
                        and queue_name == OUTBOUND_CANCEL_REQ_Q
                        and parsed.get("cancellationId")
                    ):
                        cancel_ack_payload = _build_default_ack(
                            {
                                "recurrenceId": parsed.get("recurrenceId", ""),
                                "originalMessageReferenceId": parsed.get("cancellationId", ""),
                            }
                        )
                        _send_sqs(sqs, INBOUND_AUTH_RESP_Q, cancel_ack_payload)
                    sqs.delete_message(QueueUrl=url, ReceiptHandle=msg["ReceiptHandle"])
            except Exception as exc:
                logger.warning("Polling queue=%s transient error=%s", queue_name, exc)
                time.sleep(2)


class SimulatorHandler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        parsed_url = urlparse(self.path)
        if parsed_url.path == "/health":
            self._write_json(200, {"status": "UP"})
            return
        if parsed_url.path == "/simulator/received-messages":
            query = parse_qs(parsed_url.query)
            rec_filter = query.get("recurrenceId", [None])[0]
            with _received_lock:
                items = [
                    m
                    for m in _received_messages
                    if rec_filter is None or m["payload"].get("recurrenceId") == rec_filter
                ]
            self._write_json(200, {"count": len(items), "messages": items})
            return
        self._write_json(404, {"error": "Not found"})

    def do_POST(self) -> None:
        length = int(self.headers.get("Content-Length", "0"))
        raw_body = self.rfile.read(length).decode("utf-8") if length > 0 else "{}"
        overrides = json.loads(raw_body) if raw_body.strip() else {}
        sqs = _sqs_client()

        if self.path == "/simulator/stimuli/authorization-request":
            sent = _send_sqs(sqs, INBOUND_AUTH_REQ_Q, _build_default_auth_request(overrides))
            with _received_lock:
                rec_id = sent.get("recurrenceId", "")
                req_id = sent.get("requestId", "")
                if rec_id and req_id and rec_id not in _pending_j1_by_recurrence:
                    _pending_j1_by_recurrence[rec_id] = req_id
            self._write_json(201, sent)
            return
        if self.path == "/simulator/stimuli/cancellation-request":
            sent = _send_sqs(sqs, INBOUND_CANCEL_REQ_Q, _build_default_cancellation(overrides))
            with _received_lock:
                rec_id = sent.get("recurrenceId", "")
                target_req_id = sent.get("requestId")
                if rec_id and (not target_req_id or _pending_j1_by_recurrence.get(rec_id) == target_req_id):
                    _pending_j1_by_recurrence.pop(rec_id, None)
            self._write_json(201, sent)
            return
        if self.path == "/simulator/stimuli/authorization-ack":
            sent = _send_sqs(sqs, INBOUND_AUTH_RESP_Q, _build_default_ack(overrides))
            self._write_json(201, sent)
            return
        self._write_json(404, {"error": "Not found"})

    def log_message(self, format_str: str, *args: Any) -> None:
        return

    def _write_json(self, status: int, body: dict[str, Any]) -> None:
        encoded = json.dumps(body).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(encoded)))
        self.end_headers()
        self.wfile.write(encoded)


def main() -> None:
    poller = threading.Thread(target=_poll_outbound_loop, daemon=True)
    poller.start()
    server = ThreadingHTTPServer(("0.0.0.0", PORT), SimulatorHandler)
    logger.info("Receiver PSP Simulator listening on port %d", PORT)
    server.serve_forever()


if __name__ == "__main__":
    main()

