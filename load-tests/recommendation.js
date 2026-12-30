import http from 'k6/http';
import {check} from 'k6';

const target = __ENV.TARGET || 'blogs';
const baseUrl = __ENV.BASE_URL || 'http://127.0.0.1:8080';
const apiPath = __ENV.API_PATH

export const options = {
    thresholds: { checks: ['rate==1'] },
    scenarios: {
        popularBlogs: {
            executor: 'constant-arrival-rate',
            rate: 10,
            timeUnit: '1s',
            duration: __ENV.DURATION || '60s',
            preAllocatedVUs: 20,
        },
    },
};

export default function (){
    const response = http.get(
        `${baseUrl}${apiPath}`
    );

    check(response, {
        'HTTP 상태가 200': (res) => res.status === 200,
    });
}
