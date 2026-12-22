#!/usr/bin/env bash
set -euo pipefail

API_URL="${API_URL:-http://localhost:8080}"
SIM_URL="${SIM_URL:-http://localhost:8090}"
PAYER_DOC="52998224725"
CREDITOR_DOC="11222333000181"
TODAY_COMPACT=$(date -u +"%Y%m%d")
FIRST_DATE=$(python3 -c 'from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc).date() + timedelta(days=15)).isoformat())')
FINAL_DATE=$(python3 -c 'from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc).date() + timedelta(days=380)).isoformat())')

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
  local prod_type="${3:-PIX_AUTOMATICO}"
  local req_id="${4:-}"
  local url="${API_URL}/v1/authorizations/${rec_id}"
  if [ -n "${req_id}" ]; then
    url="${url}?requestId=${req_id}"
  fi
  for _ in $(seq 1 30); do
    local current
    current=$(curl -s -H "X-Product-Type: ${prod_type}" "${url}" | python3 -c "import sys, json; d=json.load(sys.stdin); print(d.get('status',''))" 2>/dev/null || true)
    if [ "${current}" = "${expected}" ]; then
      return 0
    fi
    sleep 1
  done
  echo "❌ Timeout waiting for ${rec_id} (${prod_type} req=${req_id}) to reach status ${expected}"
  exit 1
}

echo "================================================================="
echo "🚀 PIX AUTOMÁTICO & OUTROS PRODUTOS — DEMONSTRAÇÃO E2E CQRS+OUTBOX"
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
PENDING_COUNT=$(curl -fsS -H "X-Product-Type: PIX_AUTOMATICO" "${API_URL}/v1/payers/${PAYER_DOC}/authorizations?status=PENDING" | python3 -c "import sys, json; print(len(json.load(sys.stdin)))")
echo "   ✅ Pagador possui ${PENDING_COUNT} autorização(ões) PIX_AUTOMATICO PENDING."

echo ""
echo "3️⃣  [Jornada 1] Pagador confirma autorização via POST /v1/authorizations/{id}/confirm com requestId obrigatório (HTTP 200)..."
IDEM_J1_CONFIRM="idem-j1-confirm-$(rand_alnum 8)"
HTTP_CODE=$(curl -s -o /tmp/j1_confirm.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REC_ID}/confirm" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: ${IDEM_J1_CONFIRM}" \
  -H "Content-Type: application/json" \
  -d "{\"requestId\":\"${J1_REQ_ID}\",\"journey\":1,\"payerMunicipalityCode\":\"3550308\"}")
assert_eq "${HTTP_CODE}" "200" "Confirmação J1 HTTP 200"
J1_CONFIRM_STATUS=$(python3 -c 'import json; print(json.load(open("/tmp/j1_confirm.json"))["status"])')
assert_eq "${J1_CONFIRM_STATUS}" "PENDING" "Confirmação enviada mantém PENDING até resposta do recebedor"
echo "   ✅ Confirmação J1 retornou HTTP ${HTTP_CODE} -> status=${J1_CONFIRM_STATUS} (requestId=${J1_REQ_ID}, aguardando recebedor)"

echo "   ⏳ Aguardando Dispatcher Lambda -> SQS outbound -> Simulador Recebedor -> resposta inbound (aceite)..."
wait_for_status "${J1_REC_ID}" "CONFIRMED"
echo "   ✅ Ciclo completo J1 concluído! PENDING -> (CFDB enviado) -> CONFIRMED após aceite do recebedor"

echo ""
echo "4️⃣  [Jornada 1 — Rejeição & Substituição de Solicitação] Rejeição via /reject + regra de 1 solicitação J1 por vez..."
J1_REJ_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
J1_REJ_REQ_ID="SC12345678${TODAY_COMPACT}$(rand_alnum 11)"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_REJ_REC_ID}\",\"requestId\":\"${J1_REJ_REQ_ID}\"}" >/dev/null
wait_for_status "${J1_REJ_REC_ID}" "PENDING"

REJ_CODE=$(curl -s -o /tmp/j1_rej.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REJ_REC_ID}/reject" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-rej-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"requestId\":\"${J1_REJ_REQ_ID}\",\"journey\":1,\"rejectionReason\":\"AP13\"}")
assert_eq "${REJ_CODE}" "200" "Rejeição J1 HTTP 200"
echo "   ✅ Rejeição retornou HTTP ${REJ_CODE} -> status=$(python3 -c 'import json; print(json.load(open("/tmp/j1_rej.json"))["status"])')"

J1_SWAP_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
J1_SWAP_REQ_1="SC12345678${TODAY_COMPACT}$(rand_alnum 11)"
J1_SWAP_REQ_2="SC12345678${TODAY_COMPACT}$(rand_alnum 11)"
J1_SWAP_REQ_3="SC12345678${TODAY_COMPACT}$(rand_alnum 11)"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_SWAP_REC_ID}\",\"requestId\":\"${J1_SWAP_REQ_1}\"}" >/dev/null
wait_for_status "${J1_SWAP_REC_ID}" "PENDING"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_SWAP_REC_ID}\",\"requestId\":\"${J1_SWAP_REQ_2}\"}" >/dev/null
sleep 2
ACTIVE_SWAP_REQ=$(curl -fsS -H "X-Product-Type: PIX_AUTOMATICO" "${API_URL}/v1/authorizations/${J1_SWAP_REC_ID}" | python3 -c "import sys, json; print(json.load(sys.stdin)['requestId'])")
assert_eq "${ACTIVE_SWAP_REQ}" "${J1_SWAP_REQ_1}" "2ª solicitação J1 rejeitada com AM05 enquanto 1ª está PENDING"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/cancellation-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_SWAP_REC_ID}\",\"requestId\":\"${J1_SWAP_REQ_1}\",\"cancellationReason\":\"SLCR\"}" >/dev/null
wait_for_status "${J1_SWAP_REC_ID}" "CANCELED" "PIX_AUTOMATICO" "${J1_SWAP_REQ_1}"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_SWAP_REC_ID}\",\"requestId\":\"${J1_SWAP_REQ_3}\"}" >/dev/null
wait_for_status "${J1_SWAP_REC_ID}" "PENDING" "PIX_AUTOMATICO" "${J1_SWAP_REQ_3}"
echo "   ✅ Substituição J1 validada: ${J1_SWAP_REQ_1} cancelada pelo recebedor (histórico preservado) e ${J1_SWAP_REQ_3} aceita como nova PENDING!"

echo ""
echo "5️⃣  [Jornada 2 — QR Code] Leitura com geração de IS..., rotação atômica de linha única e /confirm..."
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
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: ${J2_IDEM_SCAN_1}" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V1}")
assert_eq "${SCAN1_CODE}" "201" "1ª leitura QR Code J2 HTTP 201"
J2_IS_1=$(python3 -c 'import json; print(json.load(open("/tmp/j2_b1.json"))["requestId"])')
echo "   ✅ 1ª leitura QR Code J2: HTTP ${SCAN1_CODE} (status=PENDING, requestId=${J2_IS_1}, valor=49.90)"

RETRY_CODE=$(curl -s -D /tmp/j2_h_retry.txt -o /tmp/j2_b_retry.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: ${J2_IDEM_SCAN_1}" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V1}")
assert_eq "${RETRY_CODE}" "201" "Retry QR Code J2 HTTP 201"
REPLAY_FLAG=$(grep -i "X-Idempotent-Replay" /tmp/j2_h_retry.txt | awk '{print $2}' | tr -d '\r')
echo "   ✅ Retry idempotente (mesmo Idempotency-Key + mesmo payload): HTTP ${RETRY_CODE} (X-Idempotent-Replay=${REPLAY_FLAG})"

QR_BODY_V2=$(echo "${QR_BODY_V1}" | sed 's/49.90/79.90/g' | sed 's/Plano Básico/Plano Gold/g')
CONFLICT_HASH_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: ${J2_IDEM_SCAN_1}" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V2}")
assert_eq "${CONFLICT_HASH_CODE}" "422" "Conflito de payloadHash HTTP 422"
echo "   ✅ Mesmo Idempotency-Key com payload divergente bloqueado: HTTP ${CONFLICT_HASH_CODE} (esperado 422)"

SCAN2_CODE=$(curl -s -o /tmp/j2_b2.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-j2-scan2-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V2}")
assert_eq "${SCAN2_CODE}" "201" "Releitura QR Code J2 HTTP 201"
J2_IS_2=$(python3 -c 'import json; print(json.load(open("/tmp/j2_b2.json"))["requestId"])')
OLD_IS_CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "X-Product-Type: PIX_AUTOMATICO" "${API_URL}/v1/authorizations/${J2_REC_ID}?requestId=${J2_IS_1}")
assert_eq "${OLD_IS_CODE}" "404" "Linha antiga IS removida (linha única para QR Code)"
UPDATED_AMOUNT=$(curl -fsS -H "X-Product-Type: PIX_AUTOMATICO" "${API_URL}/v1/authorizations/${J2_REC_ID}" | python3 -c "import sys, json; print(json.load(sys.stdin)['amount'])")
echo "   ✅ Releitura QR Code rotacionou Sort Key (${J2_IS_1} -> ${J2_IS_2}, linha única garantida) e novo valor=${UPDATED_AMOUNT}"

J2_CONF_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J2_REC_ID}/confirm" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-j2-conf-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"requestId\":\"${J2_IS_2}\",\"journey\":2,\"payerMunicipalityCode\":\"3550308\"}")
assert_eq "${J2_CONF_CODE}" "200" "Confirmação J2 HTTP 200"
wait_for_status "${J2_REC_ID}" "CONFIRMED"
echo "   ✅ Efetivação J2 via /confirm: HTTP ${J2_CONF_CODE} -> CONFIRMED após resposta do recebedor"

SCAN3_CONFLICT=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-j2-scan3-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "${QR_BODY_V2}")
assert_eq "${SCAN3_CONFLICT}" "409" "Leitura após CONFIRMED HTTP 409"
echo "   ✅ Leitura QR Code após CONFIRMED bloqueada com HTTP ${SCAN3_CONFLICT} (esperado 409)"

echo ""
echo "6️⃣  [Jornada 1 Pendente + Ativação por QR Code J3 & Cancelamentos] Cancelamento automático da J1 pendente pelo recebedor..."
J3_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
J3_PENDING_J1_REQ="SC12345678${TODAY_COMPACT}$(rand_alnum 11)"
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J3_REC_ID}\",\"requestId\":\"${J3_PENDING_J1_REQ}\"}" >/dev/null
wait_for_status "${J3_REC_ID}" "PENDING" "PIX_AUTOMATICO" "${J3_PENDING_J1_REQ}"

QR_J3=$(echo "${QR_BODY_V1}" | sed 's/"journey": 2/"journey": 3/g' | sed "s/${J2_REC_ID}/${J3_REC_ID}/g")
curl -fsS -o /tmp/j3_scan.json -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-j3-scan-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "${QR_J3}"
J3_IS_ID=$(python3 -c 'import json; print(json.load(open("/tmp/j3_scan.json"))["requestId"])')
curl -fsS -X POST "${API_URL}/v1/authorizations/${J3_REC_ID}/confirm" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-j3-conf-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"requestId\":\"${J3_IS_ID}\",\"journey\":3,\"payerMunicipalityCode\":\"3304557\"}" >/dev/null
wait_for_status "${J3_REC_ID}" "CONFIRMED" "PIX_AUTOMATICO" "${J3_IS_ID}"
wait_for_status "${J3_REC_ID}" "CANCELED" "PIX_AUTOMATICO" "${J3_PENDING_J1_REQ}"
echo "   ✅ Jornada 3 (${J3_IS_ID}) CONFIRMED e solicitação J1 pendente (${J3_PENDING_J1_REQ}) cancelada automaticamente pelo recebedor!"

PAYER_CANCEL_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REC_ID}/cancel" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-cancel-payer-1-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"cancellationReason\":\"SLDB\",\"cancelerDocument\":\"${PAYER_DOC}\"}")
assert_eq "${PAYER_CANCEL_CODE}" "200" "1º Cancelamento Pagador HTTP 200"
echo "   ✅ 1º Cancelamento pelo Pagador (SLDB) em ${J1_REC_ID}: HTTP ${PAYER_CANCEL_CODE}"

PAYER_CANCEL_AGAIN_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${J1_REC_ID}/cancel" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
  -H "Idempotency-Key: idem-cancel-payer-2-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{\"cancellationReason\":\"SLDB\",\"cancelerDocument\":\"${PAYER_DOC}\"}")
assert_eq "${PAYER_CANCEL_AGAIN_CODE}" "200" "2º Cancelamento Pagador já CANCELED HTTP 200"
echo "   ✅ 2º Cancelamento em autorização já CANCELED (novo Idempotency-Key): HTTP ${PAYER_CANCEL_AGAIN_CODE} (idempotente)"

MISSING_REC_ID="RR12345678${TODAY_COMPACT}MISSING0001"
CANCEL_MISSING_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations/${MISSING_REC_ID}/cancel" \
  -H "X-Product-Type: PIX_AUTOMATICO" \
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
echo "7️⃣  [Outros Produtos Internos do Banco — SEGURO, EMPRESTIMO, DDA] Consentimento já nasce ativo (CONFIRMED)..."
SEG_REC_ID="SEG-${TODAY_COMPACT}-$(rand_alnum 6)"
SEG_CODE=$(curl -s -o /tmp/seg_create.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: SEGURO" \
  -H "Idempotency-Key: idem-seg-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{
    \"recurrenceId\": \"${SEG_REC_ID}\",
    \"recurrenceType\": \"RCUR\",
    \"frequency\": \"MNTH\",
    \"firstCollectionDate\": \"${FIRST_DATE}\",
    \"finalCollectionDate\": \"${FINAL_DATE}\",
    \"amount\": 189.90,
    \"creditor\": {\"name\": \"Seguradora AnyBank\", \"document\": \"${CREDITOR_DOC}\"},
    \"payer\": {\"document\": \"${PAYER_DOC}\", \"branch\": \"0001\", \"accountNumber\": \"987654\"},
    \"contractNumber\": \"APOLICE-SEG-001\",
    \"description\": \"Seguro Residencial\"
  }")
assert_eq "${SEG_CODE}" "201" "Criação SEGURO HTTP 201"
SEG_STATUS=$(python3 -c 'import json; print(json.load(open("/tmp/seg_create.json"))["status"])')
assert_eq "${SEG_STATUS}" "CONFIRMED" "SEGURO já nasce CONFIRMED"
echo "   ✅ Consentimento SEGURO criado já ativo: HTTP ${SEG_CODE} (recurrenceId=${SEG_REC_ID}, status=${SEG_STATUS})"

EMP_REC_ID="EMP-${TODAY_COMPACT}-$(rand_alnum 6)"
EMP_CODE=$(curl -s -o /tmp/emp_create.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: EMPRESTIMO" \
  -H "Idempotency-Key: idem-emp-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{
    \"recurrenceId\": \"${EMP_REC_ID}\",
    \"recurrenceType\": \"RCUR\",
    \"frequency\": \"MNTH\",
    \"firstCollectionDate\": \"${FIRST_DATE}\",
    \"finalCollectionDate\": \"${FINAL_DATE}\",
    \"amount\": 650.00,
    \"creditor\": {\"name\": \"AnyBank Credito\", \"document\": \"${CREDITOR_DOC}\"},
    \"payer\": {\"document\": \"${PAYER_DOC}\", \"branch\": \"0001\", \"accountNumber\": \"987654\"},
    \"contractNumber\": \"CONTR-EMP-001\"
  }")
assert_eq "${EMP_CODE}" "201" "Criação EMPRESTIMO HTTP 201"
EMP_STATUS=$(python3 -c 'import json; print(json.load(open("/tmp/emp_create.json"))["status"])')
assert_eq "${EMP_STATUS}" "CONFIRMED" "EMPRESTIMO já nasce CONFIRMED"
echo "   ✅ Consentimento EMPRESTIMO criado já ativo: HTTP ${EMP_CODE} (recurrenceId=${EMP_REC_ID}, status=${EMP_STATUS})"

DDA_REC_ID="DDA-${TODAY_COMPACT}-$(rand_alnum 6)"
DDA_CODE=$(curl -s -o /tmp/dda_create.json -w "%{http_code}" \
  -X POST "${API_URL}/v1/authorizations" \
  -H "X-Product-Type: DDA" \
  -H "Idempotency-Key: idem-dda-$(rand_alnum 8)" \
  -H "Content-Type: application/json" \
  -d "{
    \"recurrenceId\": \"${DDA_REC_ID}\",
    \"recurrenceType\": \"RCUR\",
    \"frequency\": \"MNTH\",
    \"firstCollectionDate\": \"${FIRST_DATE}\",
    \"creditor\": {\"name\": \"Concessionaria Energia\", \"document\": \"${CREDITOR_DOC}\"},
    \"payer\": {\"document\": \"${PAYER_DOC}\", \"branch\": \"0001\", \"accountNumber\": \"987654\"}
  }")
assert_eq "${DDA_CODE}" "201" "Criação DDA HTTP 201"
DDA_STATUS=$(python3 -c 'import json; print(json.load(open("/tmp/dda_create.json"))["status"])')
assert_eq "${DDA_STATUS}" "CONFIRMED" "DDA já nasce CONFIRMED"
echo "   ✅ Consentimento DDA criado já ativo: HTTP ${DDA_CODE} (recurrenceId=${DDA_REC_ID}, status=${DDA_STATUS})"

echo ""
echo "8️⃣  [Job Agendado de Expiração] Solicitação PENDING com requestExpiresAt curto expirando automaticamente..."
J1_EXP_REC_ID="RR12345678${TODAY_COMPACT}$(rand_alnum 11)"
SHORT_EXPIRES_AT=$(python3 -c 'from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(seconds=3)).strftime("%Y-%m-%dT%H:%M:%S.%f")[:-3] + "Z")')
curl -fsS -X POST "${SIM_URL}/simulator/stimuli/authorization-request" \
  -H "Content-Type: application/json" \
  -d "{\"recurrenceId\":\"${J1_EXP_REC_ID}\",\"requestExpiresAt\":\"${SHORT_EXPIRES_AT}\"}" >/dev/null
wait_for_status "${J1_EXP_REC_ID}" "EXPIRED"
echo "   ✅ Job agendado do command-service expirou automaticamente ${J1_EXP_REC_ID} -> status=EXPIRED!"

echo ""
echo "9️⃣  [Verificação Outbox -> Dispatcher Lambda -> SQS Outbound & S3 Data Lake]..."
sleep 3
OUTBOUND_TOTAL=$(curl -fsS "${SIM_URL}/simulator/received-messages" | python3 -c "import sys, json; print(json.load(sys.stdin)['count'])")
echo "   ✅ Simulador do PSP Recebedor consumiu ${OUTBOUND_TOTAL} mensagens das filas SQS de saída!"

S3_FILES=$(docker exec pix-localstack awslocal s3 ls s3://pix-automatico-analytics-lake/events/ --recursive | wc -l | tr -d ' ')
echo "   ✅ Data Lake S3 (via Kinesis Firehose) contém ${S3_FILES} arquivo(s) JSON particionado(s) por ano/mes/dia!"

echo ""
echo "🔟  [Data Mesh] História completa de ${J1_REC_ID} no S3 (uma linha por evento, colunas do estado achatadas)..."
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
