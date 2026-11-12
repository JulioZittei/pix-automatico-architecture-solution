#!/usr/bin/env bash
set -euo pipefail

API_URL="${API_URL:-http://localhost:8080}"
SIM_URL="${SIM_URL:-http://localhost:8090}"
PAYER_DOC="52998224725"
CREDITOR_DOC="11222333000181"
TODAY_COMPACT=$(date -u +"%Y%m%d")
FIRST_DATE=$(python3 -c 'from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc).date() + timedelta(days=15)).isoformat())')

rand_alnum() {
  python3 -c "import random, string; print(''.join(random.choices(string.ascii_uppercase + string.digits, k=$1)))"
}

assert_eq() {
  local actual="$1"
  local expected="$2"
  local label="$3"
  if [ "${actual}" != "${expected}" ]; then
    echo "❌ Falha em '${label}': esperado='${expected}', obtido='${actual}'"
    exit 1
  fi
}

wait_for_status() {
  local rec_id="$1"
  local expected="$2"
  for _ in $(seq 1 30); do
    local current
    current=$(curl -s "${API_URL}/v1/authorizations/${rec_id}" | python3 -c "import sys, json; d=json.load(sys.stdin); print(d.get('status',''))" 2>/dev/null || true)
    if [ "${current}" = "${expected}" ]; then
      return 0
    fi
    sleep 1
  done
  echo "❌ Timeout waiting for ${rec_id} to reach status ${expected}"
  exit 1
}

echo "================================================================="
echo "🚀 PIX AUTOMÁTICO (PSP PAGADOR) — DEMONSTRAÇÃO E2E CQRS + OUTBOX"
echo "================================================================="

echo ""
echo "1️⃣  [Jornada 1] Recebedor envia Solicitação de Autorização via SQS inbound..."
J1_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
J1_REQ_ID="SC12345678${TODAY_COMPACT}$(rand_alnum 11)"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_REC_ID}\",\"requestId\":\"${J1_REQ_ID}\",\"amount\":119.90}" >/dev/null

wait_for_status "${J1_REC_ID}" "PENDING"
echo "   ✅ Autorização J1 criada como PENDING no DynamoDB (recurrenceId=${J1_REC_ID})"

echo ""
echo "2️⃣  [Consulta CQRS] Listando autorizações PENDING do pagador via query-service..."
PENDING_COUNT=$(curl -fsS "${API_URL}/v1/payers/${PAYER_DOC}/authorizations?status=PENDING" | python3 -c "import sys, json; print(len(json.load(sys.stdin)))")
echo "   ✅ Pagador possui ${PENDING_COUNT} autorização(ões) PENDING."

echo ""
echo "3️⃣  [Jornada 1] Pagador confirma autorização via POST /v1/authorizations/{id}/confirm (HTTP 200)..."
IDEM_J1_CONFIRM="idem-j1-confirm-$(rand_alnum 8)"
HTTP_CODE=$(curl -s -o /tmp/j1_confirm.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REC_ID}/confirm" \
  -H "Idempotency-Key: ${IDEM_J1_CONFIRM}" \
  -H "Content-Type: application/json" \
  -d '{"journey":1,"payerMunicipalityCode":"3550308"}')
assert_eq "${HTTP_CODE}" "200" "Confirmação J1 HTTP 200"
J1_CONFIRM_STATUS=$(python3 -c 'import json; print(json.load(open("/tmp/j1_confirm.json"))["status"])')
assert_eq "${J1_CONFIRM_STATUS}" "PENDING" "Confirmação enviada mantém PENDING até resposta do recebedor"
echo "   ✅ Confirmação J1 retornou HTTP ${HTTP_CODE} -> status=${J1_CONFIRM_STATUS} (aguardando recebedor)"

echo "   ⏳ Aguardando Dispatcher Lambda -> SQS outbound -> Simulador Recebedor -> resposta inbound (aceite)..."
wait_for_status "${J1_REC_ID}" "CONFIRMED"
echo "   ✅ Ciclo completo J1 concluído! PENDING -> (CFDB enviado) -> CONFIRMED após aceite do recebedor"

echo ""
echo "4️⃣  [Jornada 1 — Rejeição] Recebedor envia nova solicitação e Pagador rejeita via /reject (HTTP 200)..."
J1_REJ_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_REJ_REC_ID}\"}" >/dev/null
wait_for_status "${J1_REJ_REC_ID}" "PENDING"

REJ_CODE=$(curl -s -o /tmp/j1_rej.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REJ_REC_ID}/reject" \
  -H "Idempotency-Key: idem-rej-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d '{"journey":1,"rejectionReason":"AP13"}')
assert_eq "${REJ_CODE}" "200" "Rejeição J1 HTTP 200"
echo "   ✅ Rejeição retornou HTTP ${REJ_CODE} -> status=$(python3 -c 'import json; print(json.load(open("/tmp/j1_rej.json"))["status"])')"

echo ""
echo "5️⃣  [Jornada 2 — QR Code] POST /v1/authorizations (201), retry idempotente (201), releitura e /confirm (200)..."
J2_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
J2_IDEM_SCAN_1="idem-j2-scan1-$(rand_alnum 8)"
QR_BODY_V1=$(cat <<EOF
{
  "journey": 2,
  "recurrenceId": "${J2_REC_ID}",
  "recurrenceType": "RCUR",
  "frequency": "MNTH",
  "firstCollectionDate": "${FIRST_DATE}",
  "amount": 49.90,
  "creditor": {"name": "Academia Fit", "document": "${CREDITOR_DOC}", "ispb": "12345678"},
  "payer": {"document": "${PAYER_DOC}", "branch": "0001", "accountNumber": "987654", "ispb": "87654321"},
  "contractNumber": "CT-J2-001",
  "description": "Plano Básico"
}
EOF
)

SCAN1_CODE=$(curl -s -D /tmp/j2_h1.txt -o /tmp/j2_b1.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "Idempotency-Key: ${J2_IDEM_SCAN_1}" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V1}")
assert_eq "${SCAN1_CODE}" "201" "1ª leitura QR Code J2 HTTP 201"
echo "   ✅ 1ª leitura QR Code J2: HTTP ${SCAN1_CODE} (status=PENDING, valor=49.90)"

RETRY_CODE=$(curl -s -D /tmp/j2_h_retry.txt -o /tmp/j2_b_retry.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "Idempotency-Key: ${J2_IDEM_SCAN_1}" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V1}")
assert_eq "${RETRY_CODE}" "201" "Retry QR Code J2 HTTP 201"
REPLAY_FLAG=$(grep -i "X-Idempotent-Replay" /tmp/j2_h_retry.txt | awk '{print $2}' | tr -d '\r')
echo "   ✅ Retry idempotente (mesmo Idempotency-Key + mesmo payload): HTTP ${RETRY_CODE} (X-Idempotent-Replay=${REPLAY_FLAG})"

QR_BODY_V2=$(echo "${QR_BODY_V1}" | sed 's/49.90/79.90/g' | sed 's/Plano Básico/Plano Gold/g')
CONFLICT_HASH_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "Idempotency-Key: ${J2_IDEM_SCAN_1}" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V2}")
assert_eq "${CONFLICT_HASH_CODE}" "422" "Conflito de payloadHash HTTP 422"
echo "   ✅ Mesmo Idempotency-Key com payload divergente bloqueado: HTTP ${CONFLICT_HASH_CODE} (esperado 422)"

SCAN2_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "Idempotency-Key: idem-j2-scan2-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V2}")
assert_eq "${SCAN2_CODE}" "201" "Releitura QR Code J2 HTTP 201"
UPDATED_AMOUNT=$(curl -fsS "${API_URL}/v1/authorizations/${J2_REC_ID}" | python3 -c "import sys, json; print(json.load(sys.stdin)['amount'])")
echo "   ✅ Nova leitura QR Code (PENDING) atualizou recorrência: HTTP ${SCAN2_CODE}, novo valor=${UPDATED_AMOUNT}"

J2_CONF_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J2_REC_ID}/confirm" \
  -H "Idempotency-Key: idem-j2-conf-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d '{"journey":2,"payerMunicipalityCode":"3550308"}')
assert_eq "${J2_CONF_CODE}" "200" "Confirmação J2 HTTP 200"
wait_for_status "${J2_REC_ID}" "CONFIRMED"
echo "   ✅ Efetivação J2 via /confirm: HTTP ${J2_CONF_CODE} -> CONFIRMED após resposta do recebedor"

SCAN3_CONFLICT=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "Idempotency-Key: idem-j2-scan3-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V2}")
assert_eq "${SCAN3_CONFLICT}" "409" "Leitura após CONFIRMED HTTP 409"
echo "   ✅ Leitura QR Code após CONFIRMED bloqueada com HTTP ${SCAN3_CONFLICT} (esperado 409)"

echo ""
echo "6️⃣  [Jornada 3 & Cancelamentos] Jornada 3 + Cancelamento Pagador idempotente (200/200/404) + Cancelamento Recebedor..."
J3_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
QR_J3=$(echo "${QR_BODY_V1}" | sed 's/"journey": 2/"journey": 3/g' | sed "s/${J2_REC_ID}/${J3_REC_ID}/g")
curl -fsS -X POST "${API_URL}/v1/authorizations" \
  -H "Idempotency-Key: idem-j3-scan-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "${QR_J3}" >/dev/null
curl -fsS -X POST "${API_URL}/v1/authorizations/${J3_REC_ID}/confirm" \
  -H "Idempotency-Key: idem-j3-conf-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d '{"journey":3,"payerMunicipalityCode":"3304557"}' >/dev/null
wait_for_status "${J3_REC_ID}" "CONFIRMED"
echo "   ✅ Jornada 3 confirmada pelo recebedor (recurrenceId=${J3_REC_ID})"

PAYER_CANCEL_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REC_ID}/cancel" \
  -H "Idempotency-Key: idem-cancel-payer-1-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"cancellationReason\":\"SLDB\",\"cancelerDocument\":\"${PAYER_DOC}\"}")
assert_eq "${PAYER_CANCEL_CODE}" "200" "1º Cancelamento Pagador HTTP 200"
echo "   ✅ 1º Cancelamento pelo Pagador (SLDB) em ${J1_REC_ID}: HTTP ${PAYER_CANCEL_CODE}"

PAYER_CANCEL_AGAIN_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REC_ID}/cancel" \
  -H "Idempotency-Key: idem-cancel-payer-2-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"cancellationReason\":\"SLDB\",\"cancelerDocument\":\"${PAYER_DOC}\"}")
assert_eq "${PAYER_CANCEL_AGAIN_CODE}" "200" "2º Cancelamento Pagador já CANCELED HTTP 200"
echo "   ✅ 2º Cancelamento em autorização já CANCELED (novo Idempotency-Key): HTTP ${PAYER_CANCEL_AGAIN_CODE} (idempotente)"

MISSING_REC_ID="RR12345678${TODAY_COMPACT}MISSING0001"
CANCEL_MISSING_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${MISSING_REC_ID}/cancel" \
  -H "Idempotency-Key: idem-cancel-missing-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"cancellationReason\":\"SLDB\",\"cancelerDocument\":\"${PAYER_DOC}\"}")
assert_eq "${CANCEL_MISSING_CODE}" "404" "Cancelamento inexistente HTTP 404"
echo "   ✅ Cancelamento de autorização inexistente retornou HTTP ${CANCEL_MISSING_CODE} (esperado 404)"

curl -fsS -X POST "${SIM_URL}/simulator/stimuli/cancellation-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J3_REC_ID}\",\"cancellationReason\":\"SLCR\"}" >/dev/null
wait_for_status "${J3_REC_ID}" "CANCELED"
echo "   ✅ Cancelamento pelo Recebedor (SLCR) via SQS inbound processado em ${J3_REC_ID} -> status=CANCELED"

echo ""
echo "7️⃣  [Job Agendado de Expiração] Solicitação PENDING com requestExpiresAt curto expirando automaticamente..."
J1_EXP_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
SHORT_EXPIRES_AT=$(python3 -c 'from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(seconds=3)).strftime("%Y-%m-%dT%H:%M:%S.%f")[:-3] + "Z")')
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_EXP_REC_ID}\",\"requestExpiresAt\":\"${SHORT_EXPIRES_AT}\"}" >/dev/null
wait_for_status "${J1_EXP_REC_ID}" "EXPIRED"
echo "   ✅ Job agendado do command-service expirou automaticamente ${J1_EXP_REC_ID} -> status=EXPIRED!"

echo ""
echo "8️⃣  [Verificação Outbox -> Dispatcher Lambda -> SQS Outbound & S3 Data Lake]..."
sleep 3
OUTBOUND_TOTAL=$(curl -fsS "${SIM_URL}/simulator/received-messages" | python3 -c "import sys, json; print(json.load(sys.stdin)['count'])")
echo "   ✅ Simulador do PSP Recebedor consumiu ${OUTBOUND_TOTAL} mensagens das filas SQS de saída!"

S3_FILES=$(docker exec pix-localstack awslocal s3 ls s3://pix-automatico-analytics-lake/events/ --recursive | wc -l | tr -d ' ')
echo "   ✅ Data Lake S3 (via Kinesis Firehose) contém ${S3_FILES} arquivo(s) JSON particionado(s) por ano/mes/dia!"

echo ""
echo "9️⃣  [Data Mesh] História completa de ${J1_REC_ID} no S3 (uma linha por evento, colunas do estado achatadas)..."
sleep 5
docker exec pix-localstack sh -c 'for k in $(awslocal s3 ls s3://pix-automatico-analytics-lake/events/ --recursive | awk "{print \$4}"); do awslocal s3 cp s3://pix-automatico-analytics-lake/$k - ; done' \
  | python3 -c "
import sys, json
rows = [json.loads(l) for l in sys.stdin if l.strip()]
rows = sorted((r for r in rows if r.get('recurrenceId') == '${J1_REC_ID}'), key=lambda r: r['createdAt'])
for r in rows:
    print('   ', r['createdAt'], '|', r['eventType'], '| status =', r.get('status'))
assert any(r['eventType'] == 'AUTHORIZATION_CONFIRMED' for r in rows), 'AUTHORIZATION_CONFIRMED ausente'
assert any(r['eventType'] == 'CANCELLATION_ACKNOWLEDGED_BY_RECEIVER' for r in rows), 'ACK de cancelamento ausente'
"

echo ""
echo "🎉 DEMO CONCLUÍDA COM SUCESSO DE PONTA A PONTA!"
