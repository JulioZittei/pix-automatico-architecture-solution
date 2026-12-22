import http from 'k6/http';
import { check } from 'k6';

export const options = {
  scenarios: {
    cqrs_rest_workload: {
      executor: 'constant-vus',
      vus: 10,
      duration: '15s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<300'],
  },
};

const BASE_URL = __ENV.API_URL || 'http://localhost:8080';
const PAYER_DOC = '52998224725';
const CREDITOR_DOC = '11222333000181';

function randomAlnum(len) {
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789';
  let out = '';
  for (let i = 0; i < len; i++) {
    out += chars.charAt(Math.floor(Math.random() * chars.length));
  }
  return out;
}

export default function () {
  const suffix = randomAlnum(11);
  const recurrenceId = `RR1234567820260501${suffix}`;
  const idemScan = `k6-scan-${__VU}-${__ITER}-${randomAlnum(6)}`;

  const qrPayload = JSON.stringify({
    journey: 2,
    recurrenceId: recurrenceId,
    recurrenceType: 'RCUR',
    frequency: 'MNTH',
    firstCollectionDate: '2026-12-15',
    amount: 39.9,
    creditor: {
      name: 'LoadTest SaaS',
      document: CREDITOR_DOC,
      ispb: '12345678',
    },
    payer: {
      document: PAYER_DOC,
      branch: '0001',
      accountNumber: '123456',
      ispb: '87654321',
    },
    contractNumber: `CT-${suffix}`,
  });

  const scanRes = http.post(`${BASE_URL}/v1/authorizations`, qrPayload, {
    headers: {
      'Content-Type': 'application/json',
      'X-Product-Type': 'PIX_AUTOMATICO',
      'Idempotency-Key': idemScan,
    },
  });
  check(scanRes, {
    'POST /v1/authorizations status is 201': (r) => r.status === 201,
  });

  const retryRes = http.post(`${BASE_URL}/v1/authorizations`, qrPayload, {
    headers: {
      'Content-Type': 'application/json',
      'X-Product-Type': 'PIX_AUTOMATICO',
      'Idempotency-Key': idemScan,
    },
  });
  check(retryRes, {
    'Idempotent retry status is 201': (r) => r.status === 201,
  });

  const getRes = http.get(`${BASE_URL}/v1/authorizations/${recurrenceId}`, {
    headers: {
      'X-Product-Type': 'PIX_AUTOMATICO',
    },
  });
  check(getRes, {
    'GET detail status is 200': (r) => r.status === 200,
  });
}
