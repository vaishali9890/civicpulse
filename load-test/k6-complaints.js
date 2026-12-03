import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 20,
  duration: '30s',
  thresholds: { http_req_duration: ['p(95)<500'], http_req_failed: ['rate<0.01'] },
};

const BASE = __ENV.BASE || 'http://localhost:8080';

export default function () {
  const list = http.get(`${BASE}/api/complaints`);
  check(list, { 'list 200': r => r.status === 200 });
  const stats = http.get(`${BASE}/api/complaints/stats`);   // served from Redis cache
  check(stats, { 'stats 200': r => r.status === 200 });
  const near = http.get(`${BASE}/api/complaints/nearby?lat=17.385&lng=78.4867&radius=2000`);
  check(near, { 'nearby 200': r => r.status === 200 });
  sleep(1);
}
