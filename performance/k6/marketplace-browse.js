import http from 'k6/http';
import {check, sleep} from 'k6';

const baseUrl = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  scenarios: {
    public_browse: {
      executor: 'ramping-vus',
      stages: [
        {duration: '10s', target: 10},
        {duration: '30s', target: 30},
        {duration: '10s', target: 0},
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
  },
};

/**
 * Simulates a marketplace visitor checking health and browsing filtered listing pages.
 */
export default function marketplaceBrowseScenario() {
  const health = http.get(`${baseUrl}/actuator/health`);
  check(health, {'health endpoint is available': (response) => response.status === 200});

  const listings = http.get(
    `${baseUrl}/api/listings?city=Damascus&page=0&size=20`,
  );
  check(listings, {
    'listing search succeeds': (response) => response.status === 200,
    'listing search returns JSON': (response) =>
      response.headers['Content-Type']?.includes('application/json'),
  });

  sleep(1);
}
